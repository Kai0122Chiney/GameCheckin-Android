package com.local.gamecheckin;

import android.content.*;
import android.graphics.*;
import android.os.*;
import android.system.OsConstants;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import org.json.*;

/** Bounds binding, native initialization and inference outside the check-in process. */
final class OcrClient implements AutoCloseable {
    final Context context;final BooleanSupplier cancelled;final Consumer<String> log;final Intent target;
    final HandlerThread replies=new HandlerThread("ocr-replies");
    final CompletableFuture<Messenger> connected=new CompletableFuture<>();
    volatile CompletableFuture<Bundle> pending;volatile String token;volatile Messenger remote;volatile boolean closed;volatile int workerPid;boolean bound;
    final Messenger receiver;
    final ServiceConnection connection=new ServiceConnection(){
        public void onServiceConnected(ComponentName name,IBinder binder){if(closed)return;remote=new Messenger(binder);connected.complete(remote);}
        public void onServiceDisconnected(ComponentName name){failed("文字识别进程已退出");}
        public void onBindingDied(ComponentName name){failed("文字识别连接已失效");}
        public void onNullBinding(ComponentName name){failed("文字识别进程未就绪");}
    };
    OcrClient(Context context,BooleanSupplier cancelled,Consumer<String> log){this(context,cancelled,log,new Intent(context,OcrWorkerService.class));}
    OcrClient(Context context,BooleanSupplier cancelled,Consumer<String> log,Intent target){
        this.context=context;this.cancelled=cancelled;this.log=log;this.target=target;replies.start();
        receiver=new Messenger(new Handler(replies.getLooper(),message->{
            Bundle body=message.getData();String id=body.getString("token");CompletableFuture<Bundle> call=pending;
            if(closed||id==null||!id.equals(token)||call==null)return true;
            if(message.what==OcrWorkerService.PHASE){workerPid=body.getInt("pid");log.accept(body.getInt("phase")==1?"OCR阶段：初始化新引擎（独立进程）":"OCR阶段：初始化完成，开始识别；运行库"+body.getString("runtime","unknown"));}
            else if(message.what==OcrWorkerService.RESULT)call.complete(body);
            else if(message.what==OcrWorkerService.FAILURE)call.completeExceptionally(new IOException("文字识别进程失败（"+body.getString("error","unknown")+"）"));
            return true;
        }));
    }
    void failed(String reason){IOException error=new IOException(reason);connected.completeExceptionally(error);CompletableFuture<Bundle> call=pending;if(call!=null)call.completeExceptionally(error);}
    void check(long end)throws IOException{if(closed||cancelled.getAsBoolean()||Thread.currentThread().isInterrupted())throw new IOException("文字识别已取消");if(System.nanoTime()>=end)throw new IOException("文字识别连接、初始化或推理超时");}
    <T>T await(CompletableFuture<T> future,long end)throws Exception{
        for(;;){check(end);try{T value=future.get(Math.max(1,Math.min(TimeUnit.MILLISECONDS.toNanos(50),end-System.nanoTime())),TimeUnit.NANOSECONDS);check(end);return value;}catch(TimeoutException retry){}catch(ExecutionException e){Throwable cause=e.getCause();throw cause instanceof Exception?(Exception)cause:new IOException("文字识别进程异常",cause);}}
    }
    ScreenText line(Bitmap image,Rect area)throws Exception{List<ScreenText> words=call(image,area,false,4000);if(words.size()!=1)throw new IOException("文字识别返回数量异常");return words.get(0);}
    List<ScreenText> scan(Bitmap image)throws Exception{return call(image,null,true,8000);}
    synchronized List<ScreenText> call(Bitmap image,Rect area,boolean scan,long budgetMs)throws Exception{
        if(Looper.myLooper()==Looper.getMainLooper())throw new IllegalStateException("文字识别必须在后台线程执行");
        long started=System.nanoTime(),end=started+TimeUnit.MILLISECONDS.toNanos(budgetMs);check(end);log.accept("OCR阶段：开始"+(scan?"截图定位":"局部精读")+"，预算"+budgetMs+"ms");
        if(image==null||(long)image.getWidth()*image.getHeight()>16000000)throw new IOException("截图尺寸不可用");
        SharedMemory memory=null;Bitmap converted=null;ByteBuffer mapped=null;boolean completed=false;
        token=UUID.randomUUID().toString();pending=new CompletableFuture<>();
        try{
            if(!bound){log.accept("OCR阶段：连接独立识别进程");bound=context.bindService(target,connection,Context.BIND_AUTO_CREATE);if(!bound)throw new IOException("无法连接文字识别进程");}
            Messenger endpoint=await(connected,end);
            Bitmap input=image;if(image.getConfig()!=Bitmap.Config.ARGB_8888){converted=image.copy(Bitmap.Config.ARGB_8888,false);input=converted;}
            memory=SharedMemory.create("checkin-ocr",input.getByteCount());mapped=memory.mapReadWrite();input.copyPixelsToBuffer(mapped);SharedMemory.unmap(mapped);mapped=null;
            if(!memory.setProtect(OsConstants.PROT_READ))throw new IOException("无法保护识别截图");check(end);
            Bundle body=new Bundle();body.putString("token",token);body.putParcelable("pixels",memory);body.putInt("width",input.getWidth());body.putInt("height",input.getHeight());body.putInt("bytes",input.getByteCount());body.putParcelable("area",area);body.putBoolean("scan",scan);body.putLong("budget_ms",Math.max(1,TimeUnit.NANOSECONDS.toMillis(end-System.nanoTime())));
            Message request=Message.obtain(null,OcrWorkerService.RUN);request.setData(body);request.replyTo=receiver;endpoint.send(request);
            Bundle result=await(pending,end);JSONArray items=new JSONArray(result.getString("words","[]"));if(items.length()>96)throw new IOException("识别返回文字过多");List<ScreenText> words=new ArrayList<>();
            for(int i=0;i<items.length();i++){JSONObject item=items.getJSONObject(i);Rect r=new Rect(item.getInt("l"),item.getInt("t"),item.getInt("r"),item.getInt("b"));double confidence=item.getDouble("confidence");if(r.left<0||r.top<0||r.right>image.getWidth()||r.bottom>image.getHeight()||r.width()<=0||r.height()<=0||!Double.isFinite(confidence)||confidence<0||confidence>1)throw new IOException("识别返回位置异常");words.add(new ScreenText(item.getString("text"),confidence,r));}
            check(end);completed=true;log.accept("OCR阶段：新引擎完成，耗时"+TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-started)+"ms");return words;
        }finally{
            if(mapped!=null)SharedMemory.unmap(mapped);if(memory!=null)memory.close();if(converted!=null)converted.recycle();
            if(!completed)close();pending=null;token=null;
        }
    }
    public void close(){
        if(closed)return;closed=true;Messenger endpoint=remote;String id=token;
        if(endpoint!=null&&id!=null)try{Message abort=Message.obtain(null,OcrWorkerService.ABORT);Bundle b=new Bundle();b.putString("token",id);abort.setData(b);endpoint.send(abort);}catch(RemoteException ignored){}
        if(bound){try{context.unbindService(connection);}catch(IllegalArgumentException ignored){}bound=false;}
        failed("文字识别已关闭");replies.quitSafely();
    }
}
