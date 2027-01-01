package com.local.gamecheckin;

import android.app.*;
import android.content.Intent;
import android.graphics.*;
import android.os.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Non-exported local worker. Native failure cannot kill the accessibility service. */
public class OcrWorkerService extends Service {
    static final int RUN=1,ABORT=2,PHASE=3,RESULT=4,FAILURE=5;
    final Handler main=new Handler(Looper.getMainLooper());final ExecutorService jobs=Executors.newSingleThreadExecutor();
    SceneOcr engine;volatile String active;volatile boolean stopping;Messenger endpoint;
    @Override public void onCreate(){super.onCreate();endpoint=new Messenger(new Handler(Looper.getMainLooper(),message->{
        Bundle body=message.getData();body.setClassLoader(SharedMemory.class.getClassLoader());String id=body.getString("token");
        if(message.what==ABORT){if(id!=null&&id.equals(active))terminate();return true;}
        if(message.what!=RUN)return true;
        if(id==null||id.length()>80||message.replyTo==null||active!=null||stopping){release(body);reply(message.replyTo,FAILURE,id,"busy",null);return true;}
        active=id;Messenger receiver=message.replyTo;body.putParcelable("reply",receiver);
        long budget=Math.min(9000,Math.max(1,body.getLong("budget_ms",1)));
        // Independent main-thread watchdog covers native initialization as well as inference.
        main.postDelayed(()->{if(id.equals(active))terminate();},budget+1000);
        jobs.execute(()->{try{if(engine==null)phase(body,1);JSONArray words=recognize(body);if(!stopping)reply(receiver,RESULT,id,null,words);}catch(Exception|LinkageError|OutOfMemoryError error){reply(receiver,FAILURE,id,error.getClass().getSimpleName(),null);}finally{release(body);if(id.equals(active))active=null;}});
        return true;
    }));}
    protected JSONArray recognize(Bundle request)throws Exception{
        int w=request.getInt("width"),h=request.getInt("height");if(w<=0||h<=0||(long)w*h>16000000)throw new IllegalArgumentException("Invalid dimensions");
        SharedMemory memory=request.getParcelable("pixels");if(memory==null||memory.getSize()!=request.getInt("bytes"))throw new IllegalArgumentException("Missing pixels");
        Bitmap image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);ByteBuffer mapped=null;
        try{
            if(image.getByteCount()!=memory.getSize())throw new IllegalArgumentException("Invalid pixel stride");mapped=memory.mapReadOnly();image.copyPixelsFromBuffer(mapped);SharedMemory.unmap(mapped);mapped=null;
            if(engine==null){engine=new SceneOcr(this,()->stopping||Thread.currentThread().isInterrupted());engine.init();phase(request,2);}
            List<ScreenText> words=request.getBoolean("scan")?engine.scan(image):Collections.singletonList(engine.line(image,request.getParcelable("area")));
            JSONArray result=new JSONArray();for(ScreenText t:words){JSONObject value=new JSONObject();value.put("text",t.text);value.put("confidence",t.confidence);value.put("l",t.bounds.left);value.put("t",t.bounds.top);value.put("r",t.bounds.right);value.put("b",t.bounds.bottom);result.put(value);}return result;
        }finally{if(mapped!=null)SharedMemory.unmap(mapped);image.recycle();}
    }
    static void release(Bundle body){SharedMemory memory=body.getParcelable("pixels");if(memory!=null)memory.close();}
    static void phase(Bundle request,int phase){Messenger receiver=request.getParcelable("reply");try{Message message=Message.obtain(null,PHASE);Bundle body=new Bundle();body.putString("token",request.getString("token"));body.putInt("phase",phase);body.putInt("pid",android.os.Process.myPid());body.putString("runtime",SceneOcr.RUNTIME_VERSION);message.setData(body);receiver.send(message);}catch(RemoteException ignored){}}
    static void reply(Messenger receiver,int type,String id,String error,JSONArray words){if(receiver==null)return;try{Message response=Message.obtain(null,type);Bundle b=new Bundle();b.putString("token",id);b.putInt("phase",1);if(error!=null)b.putString("error",error);if(words!=null)b.putString("words",words.toString());response.setData(b);receiver.send(response);}catch(RemoteException ignored){}}
    void terminate(){stopping=true;if(Application.getProcessName().equals(getPackageName()+":ocr"))android.os.Process.killProcess(android.os.Process.myPid());else stopSelf();}
    @Override public IBinder onBind(Intent intent){return endpoint.getBinder();}
    @Override public boolean onUnbind(Intent intent){terminate();return false;}
    @Override public void onDestroy(){stopping=true;jobs.shutdownNow();super.onDestroy();}
}
