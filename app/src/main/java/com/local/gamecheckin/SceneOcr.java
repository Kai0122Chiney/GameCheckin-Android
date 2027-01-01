package com.local.gamecheckin;
import android.content.Context;
import android.graphics.*;
import ai.onnxruntime.*;
import java.io.*;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import org.json.JSONArray;

/** Pinned, offline PP-OCRv6 tiny. All inference stays on the automation worker. */
final class SceneOcr implements AutoCloseable {
    static final String RUNTIME_VERSION="1.25.1";
    final Context context;final BooleanSupplier cancelled;OrtEnvironment env;OrtSession detector,recognizer;String[] characters;volatile boolean closed;
    final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"scene-ocr-timeout");t.setDaemon(true);return t;});
    SceneOcr(Context c,BooleanSupplier stop){context=c;cancelled=stop;}
    void check(long deadline)throws IOException{if(closed||cancelled.getAsBoolean()||Thread.currentThread().isInterrupted())throw new IOException("已停止执行");if(System.nanoTime()>deadline)throw new IOException("截图文字识别超时，请稍后重试");}
    private File model(String name,String sha)throws Exception{
        File dir=new File(context.getFilesDir(),"scene-ocr/v6");if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("文字模型目录不可用");File file=new File(dir,name);
        if(!file.isFile()||!LocalOcr.hash(file).equals(sha)){
            File temp=new File(dir,name+".tmp");try(InputStream in=context.getAssets().open("scene-ocr/"+name);OutputStream out=new FileOutputStream(temp)){byte[] b=new byte[16384];int n;while((n=in.read(b))>0)out.write(b,0,n);}
            if(!LocalOcr.hash(temp).equals(sha)){temp.delete();throw new IOException("文字模型校验失败");}if(!temp.renameTo(file))throw new IOException("文字模型保存失败");
        }return file;
    }
    synchronized void init()throws Exception{
        if(android.os.Looper.myLooper()==android.os.Looper.getMainLooper())throw new IllegalStateException("文字识别必须在后台线程执行");if(recognizer!=null)return;check(Long.MAX_VALUE);env=OrtEnvironment.getEnvironment();env.setTelemetry(false);
        try(OrtSession.SessionOptions options=new OrtSession.SessionOptions()){
            options.setIntraOpNumThreads(2);options.setInterOpNumThreads(1);options.setMemoryPatternOptimization(false);options.setCPUArenaAllocator(false);
            detector=env.createSession(model("det.onnx","193bab7a04fca699a6c82e6abb5b81bdb28177f0abd4062552b04908dafb19f8").getAbsolutePath(),options);
            recognizer=env.createSession(model("rec.onnx","9ef676d6ed3c88256a2d92c640c44f25b0c40947e111b14b8be8f594091563e6").getAbsolutePath(),options);
            byte[] data;try(InputStream in=context.getAssets().open("scene-ocr/characters.json");ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))>0)out.write(buffer,0,n);data=out.toByteArray();}
            java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");StringBuilder hash=new StringBuilder();for(byte b:digest.digest(data))hash.append(String.format(Locale.ROOT,"%02x",b&255));
            if(!hash.toString().equals("fb8ae793546672bc8abd04b11d19e1c381b1ca2be4fe6ef070d7ace97b19ca7d"))throw new IOException("文字字典校验失败");
            JSONArray a=new JSONArray(new String(data,StandardCharsets.UTF_8));if(a.length()!=6906)throw new IOException("文字字典大小异常");characters=new String[a.length()];for(int i=0;i<a.length();i++)characters[i]=a.getString(i);
        }catch(Exception|Error failure){closeSessions();throw failure;}
    }
    private OrtSession.Result run(OrtSession session,float[] values,int h,int w,long deadline)throws Exception{
        check(deadline);
        try(OnnxTensor input=OnnxTensor.createTensor(env,FloatBuffer.wrap(values),new long[]{1,3,h,w});OrtSession.RunOptions options=new OrtSession.RunOptions()){
            // A timer owns only this run's options; it cannot cancel a later call.
            final Object lock=new Object();final boolean[] active={true};ScheduledFuture<?> timeout=timer.scheduleAtFixedRate(()->{synchronized(lock){if(active[0]&&(closed||cancelled.getAsBoolean()||System.nanoTime()>deadline))try{options.setTerminate(true);}catch(OrtException ignored){}}},20,20,TimeUnit.MILLISECONDS);
            OrtSession.Result result=null;try{result=session.run(Collections.singletonMap("x",input),options);check(deadline);return result;}catch(Exception|Error e){if(result!=null)result.close();throw e;}finally{timeout.cancel(false);synchronized(lock){active[0]=false;}}
        }
    }
    static float[] pixels(Bitmap image,boolean detect,int paddedWidth){
        int w=image.getWidth(),h=image.getHeight(),plane=paddedWidth*h;int[] pixels=new int[w*h];image.getPixels(pixels,0,w,0,0,w,h);float[] values=new float[plane*3];float[] means={.485f,.456f,.406f},std={.229f,.224f,.225f};
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){int c=pixels[y*w+x],at=y*paddedWidth+x;for(int k=0;k<3;k++){int value=c>>(k*8)&255;values[k*plane+at]=detect?(value/255f-means[k])/std[k]:value/127.5f-1;}}return values;
    }
    ScreenText line(Bitmap image,Rect area)throws Exception{long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(4);init();return line(image,area,deadline);}
    ScreenText line(Bitmap image,Rect area,long deadline)throws Exception{
        check(deadline);if(image==null||area.left<0||area.top<0||area.right>image.getWidth()||area.bottom>image.getHeight()||area.width()<8||area.height()<8)throw new IOException("文字识别区域不可读");
        int resized=Math.max(8,Math.min(1536,(int)Math.ceil(area.width()*48.0/area.height()))),width=Math.max(160,(resized+7)/8*8);
        Bitmap crop=Bitmap.createBitmap(image,area.left,area.top,area.width(),area.height()),scaled=null;
        try{scaled=Bitmap.createScaledBitmap(crop,resized,48,true);float[] input=pixels(scaled,false,width);
            try(OrtSession.Result result=run(recognizer,input,48,width,deadline)){
                OnnxTensor output=(OnnxTensor)result.get(0);long[] shape=output.getInfo().getShape();if(shape.length!=3||shape[0]!=1||shape[2]!=characters.length||shape[1]>1024)throw new IOException("文字模型输出异常");FloatBuffer probabilities=output.getFloatBuffer();StringBuilder text=new StringBuilder();double score=0;int count=0,prior=0;
                for(int step=0;step<shape[1];step++){int best=0;float value=-Float.MAX_VALUE;for(int k=0;k<characters.length;k++){float v=probabilities.get();if(!Float.isFinite(v))throw new IOException("文字模型数值异常");if(v>value){best=k;value=v;}}if(best!=0&&best!=prior){text.append(characters[best]);score+=value;count++;}prior=best;}
                return new ScreenText(text.toString(),count==0?0:score/count,new Rect(area));
            }
        }finally{if(scaled!=null&&scaled!=crop)scaled.recycle();if(crop!=image)crop.recycle();}
    }
    List<ScreenText> scan(Bitmap image)throws Exception{
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);init();check(deadline);if(image==null||(long)image.getWidth()*image.getHeight()>16000000)throw new IOException("截图尺寸不可用");
        double scale=Math.min(1,1280.0/Math.max(image.getWidth(),image.getHeight()));int w=Math.max(32,(int)Math.round(image.getWidth()*scale/32)*32),h=Math.max(32,(int)Math.round(image.getHeight()*scale/32)*32);
        Bitmap small=Bitmap.createScaledBitmap(image,w,h,true);float[] input;try{input=pixels(small,true,w);}finally{if(small!=image)small.recycle();}
        float[] map;try(OrtSession.Result result=run(detector,input,h,w,deadline)){
            OnnxTensor tensor=(OnnxTensor)result.get(0);long[] shape=tensor.getInfo().getShape();if(shape.length!=4||shape[0]!=1||shape[1]!=1||shape[2]!=h||shape[3]!=w)throw new IOException("文字检测输出异常");map=new float[w*h];tensor.getFloatBuffer().get(map);
        }
        List<Rect> boxes=boxes(map,w,h,image.getWidth(),image.getHeight(),deadline);if(boxes.size()>96)throw new IOException("截图文字过多，请回到签到页面后重试");List<ScreenText> result=new ArrayList<>();
        for(Rect box:boxes){check(deadline);ScreenText text=refine(image,box,deadline);if(text.confidence>=.85&&!text.text.isEmpty())result.add(text);}return result;
    }
    ScreenText refine(Bitmap image,Rect box,long deadline)throws Exception{
        ScreenText best=line(image,box,deadline);if(best.confidence>=.98)return best;
        // Thin outlined glyphs are sensitive to the detector's sampling phase.
        // Retry bounded padding, independent of the word we hope to recognize.
        int x=Math.max(1,Math.round(box.height()*.07f)),y=Math.max(1,Math.round(box.height()*.08f));
        Rect padded=new Rect(Math.max(0,box.left-x),Math.max(0,box.top-y),Math.min(image.getWidth(),box.right+x),Math.min(image.getHeight(),box.bottom+y));
        ScreenText extra=line(image,padded,deadline);if(extra.confidence>best.confidence)best=extra;if(best.confidence>=.98)return best;
        Rect inset=new Rect(box.left,box.top+Math.max(1,y/2),box.right,box.bottom-Math.max(1,y/2));if(inset.height()>=8){extra=line(image,inset,deadline);if(extra.confidence>best.confidence)best=extra;}return new ScreenText(best.text,best.confidence,new Rect(box));
    }
    List<Rect> boxes(float[] map,int w,int h,int originalWidth,int originalHeight,long deadline)throws Exception{
        boolean[] seen=new boolean[map.length];int[] queue=new int[map.length];List<Rect> boxes=new ArrayList<>();int components=0;
        for(int at=0;at<map.length;at++){
            if(at%8192==0)check(deadline);if(seen[at]||map[at]<=.2f)continue;if(++components>3000)throw new IOException("文字检测候选过多");
            int head=0,tail=1;queue[0]=at;seen[at]=true;int l=at%w,r=l,t=at/w,b=t;
            while(head<tail){int q=queue[head++],x=q%w,y=q/w;l=Math.min(l,x);r=Math.max(r,x);t=Math.min(t,y);b=Math.max(b,y);
                for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++){int xx=x+dx,yy=y+dy;if(xx<0||xx>=w||yy<0||yy>=h)continue;int n=yy*w+xx;if(!seen[n]&&map[n]>.2f){seen[n]=true;queue[tail++]=n;}}
            }
            int bw=r-l+1,bh=b-t+1;if(bw<4||bh<4)continue;double sum=0;for(int y=t;y<=b;y++)for(int x=l;x<=r;x++)sum+=map[y*w+x];if(sum/(bw*bh)<.4)continue;
            double pad=bw*bh*1.4/(2*(bw+bh));Rect box=new Rect(Math.max(0,(int)((l-pad)*originalWidth/w)),Math.max(0,(int)((t-pad)*originalHeight/h)),Math.min(originalWidth,(int)Math.ceil((r+1+pad)*originalWidth/w)),Math.min(originalHeight,(int)Math.ceil((b+1+pad)*originalHeight/h)));
            if(box.width()>=8&&box.height()>=8)boxes.add(box);
        }boxes.sort(Comparator.comparingInt((Rect r)->r.top).thenComparingInt(r->r.left));return boxes;
    }
    private void closeSessions(){if(detector!=null)try{detector.close();}catch(OrtException ignored){}if(recognizer!=null)try{recognizer.close();}catch(OrtException ignored){}detector=null;recognizer=null;characters=null;}
    public void close(){closed=true;timer.shutdownNow();closeSessions();}
}
