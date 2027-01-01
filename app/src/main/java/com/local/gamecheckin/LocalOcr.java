package com.local.gamecheckin;

import android.content.Context;
import android.graphics.*;
import com.googlecode.tesseract.android.TessBaseAPI;
import java.io.*;
import java.security.MessageDigest;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;

/** Bundled offline OCR. Only small, structurally validated controls are read. */
final class LocalOcr implements AutoCloseable {
    static final String MODEL_SHA="a5fcb6f0db1e1d6d8522f39db4e848f05984669172e584e8d76b6b3141e1f730";
    static final class Read {final String text;final int confidence;Read(String t,int c){text=t;confidence=c;}}
    final Context context;final BooleanSupplier cancelled;TessBaseAPI engine;long deadline=Long.MAX_VALUE;final Object stopLock=new Object();boolean recognizing;long recognitionGeneration;
    final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"local-ocr-timeout");t.setDaemon(true);return t;});
    LocalOcr(Context c,BooleanSupplier stop){context=c;cancelled=stop;}
    static String command(String raw){return CommandText.command(raw);}
    static String hash(File f)throws Exception{MessageDigest md=MessageDigest.getInstance("SHA-256");try(InputStream in=new FileInputStream(f)){byte[] b=new byte[16384];int n;while((n=in.read(b))>0)md.update(b,0,n);}StringBuilder s=new StringBuilder();for(byte b:md.digest())s.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return s.toString();}
    void init()throws Exception{
        if(engine!=null)return;File dir=new File(context.getFilesDir(),"local-ocr/tessdata"),model=new File(dir,"chi_sim.traineddata");
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("本地文字识别目录无法创建");
        if(!model.isFile()||!hash(model).equals(MODEL_SHA)){
            File temp=new File(dir,"chi_sim.tmp");try(InputStream in=context.getAssets().open("ocr/chi_sim.traineddata");OutputStream out=new FileOutputStream(temp)){byte[] b=new byte[16384];int n;while((n=in.read(b))>0)out.write(b,0,n);}
            if(!hash(temp).equals(MODEL_SHA)){temp.delete();throw new IOException("本地文字模型校验失败");}
            if(!temp.renameTo(model))throw new IOException("本地文字模型无法保存");
        }
        engine=new TessBaseAPI(values->{if((cancelled.getAsBoolean()||System.nanoTime()>deadline)&&engine!=null)engine.stop();});
        if(!engine.init(dir.getParent(),"chi_sim",TessBaseAPI.OEM_LSTM_ONLY)){engine.recycle();engine=null;throw new IOException("本地文字识别初始化失败");}
        engine.setPageSegMode(7); // Single line; never scan the feed or account page.
    }
    Read read(Bitmap image,Rect area)throws Exception{return read(image,area,"领取记录",true);}
    Read read(Bitmap image,Rect area,String expected,boolean trim)throws Exception{
        return read(image,area,expected,trim,Long.MAX_VALUE);
    }
    Read read(Bitmap image,Rect area,String expected,boolean trim,long outerDeadline)throws Exception{
        if(image==null||area.left<0||area.top<0||area.right>image.getWidth()||area.bottom>image.getHeight()||area.width()<20||area.height()<12)throw new IOException("文字识别区域不可读");
        if(cancelled.getAsBoolean())throw new IOException("已停止执行");init();Read best=new Read("",0);
        // Remove the decorative border and normalize glyph size, independent of activity art.
        float insetX=trim?.16f:0,insetY=trim?.12f:0;
        int x=area.left+Math.round(area.width()*insetX),y=area.top+Math.round(area.height()*insetY),w=area.width()-Math.round(area.width()*insetX*2),h=area.height()-Math.round(area.height()*insetY*2);
        Bitmap crop=Bitmap.createBitmap(image,x,y,w,h),scaled=Bitmap.createScaledBitmap(crop,Math.max(30,Math.round(w*80f/h)),80,true);
        final long readDeadline=Math.min(outerDeadline,System.nanoTime()+TimeUnit.SECONDS.toNanos(9));
        try{for(int pass=0;pass<4;pass++){
            if(cancelled.getAsBoolean())throw new IOException("已停止执行");
            Bitmap input=scaled;ScheduledFuture<?> timeout=null;
            try{
                if(pass==1){input=Bitmap.createBitmap(scaled.getWidth()+40,scaled.getHeight()+24,Bitmap.Config.ARGB_8888);input.eraseColor(Color.WHITE);int[] px=contrast(scaled);input.setPixels(px,0,scaled.getWidth(),20,12,scaled.getWidth(),scaled.getHeight());}
                if(pass==2)input=resampled(image,area,trim);
                // Only difficult controls reach the opposite-polarity retry.
                if(pass==3){Bitmap sampled=resampled(image,area,trim);try{input=inverted(sampled);}finally{sampled.recycle();}}
                long remaining=readDeadline-System.nanoTime();if(remaining<=0)throw new IOException("本地文字识别超时，请重试或分享日志");
                long budget=Math.min(remaining,TimeUnit.SECONDS.toNanos(3));deadline=System.nanoTime()+budget;
                final long generation;synchronized(stopLock){recognizing=true;generation=++recognitionGeneration;}
                timeout=timer.schedule(()->{synchronized(stopLock){if(recognizing&&recognitionGeneration==generation)engine.stop();}},budget,TimeUnit.NANOSECONDS);
                engine.setPageSegMode(!trim&&pass==2?13:7);engine.setImage(input);String raw=engine.getUTF8Text();
                if(cancelled.getAsBoolean())throw new IOException("已停止执行");
                if(System.nanoTime()>deadline)throw new IOException("本地文字识别超时，请重试或分享日志");
                int score=engine.meanConfidence();String text=command(raw);Read result=new Read(text,score);if(score>best.confidence)best=result;
                if(text.equals(Frame.norm(expected))&&score>=70)return result;
            }finally{if(timeout!=null)timeout.cancel(false);synchronized(stopLock){recognizing=false;}engine.clear();if(input!=scaled)input.recycle();}
        }return best;}finally{if(scaled!=crop&&scaled!=image)scaled.recycle();if(crop!=image)crop.recycle();}
    }
    private Bitmap inverted(Bitmap image){
        int w=image.getWidth(),h=image.getHeight();int[] pixels=new int[w*h];image.getPixels(pixels,0,w,0,0,w,h);
        for(int i=0;i<pixels.length;i++){int c=pixels[i];pixels[i]=Color.rgb(255-Color.red(c),255-Color.green(c),255-Color.blue(c));}
        Bitmap result=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);result.setPixels(pixels,0,w,0,0,w,h);return result;
    }
    private int[] contrast(Bitmap image){
        int[] pixels=new int[image.getWidth()*image.getHeight()];image.getPixels(pixels,0,image.getWidth(),0,0,image.getWidth(),image.getHeight());
        // Infer foreground from this control's luminance distribution. No
        // activity-specific RGB threshold, for either decorated or plain text.
        int[] histogram=new int[256];long sum=0;for(int i=0;i<pixels.length;i++){int c=pixels[i],v=(299*Color.red(c)+587*Color.green(c)+114*Color.blue(c))/1000;pixels[i]=v;histogram[v]++;sum+=v;}
        int threshold=127,count=0;long partial=0;double best=-1;
        for(int i=0;i<256;i++){count+=histogram[i];partial+=(long)i*histogram[i];if(count==0)continue;if(count==pixels.length)break;double delta=partial/(double)count-(sum-partial)/(double)(pixels.length-count),variance=(double)count*(pixels.length-count)*delta*delta;if(variance>best){best=variance;threshold=i;}}
        int dark=0;for(int v:pixels)if(v<=threshold)dark++;boolean darkInk=dark<=pixels.length/2;
        for(int i=0;i<pixels.length;i++)pixels[i]=(pixels[i]<=threshold)==darkInk?Color.BLACK:Color.WHITE;return pixels;
    }
    private Bitmap resampled(Bitmap image,Rect r,boolean trim){
        // A second sampling phase smooths thin outlines without lowering confidence.
        Bitmap whole=Bitmap.createBitmap(image,r.left,r.top,r.width(),r.height()),small=null,part=null,result=null;
        try{small=Bitmap.createScaledBitmap(whole,Math.round(r.width()*.75f),Math.round(r.height()*.75f),true);int x=trim?Math.round(small.getWidth()*.16f):0,y=trim?Math.round(small.getHeight()*.12f):0;part=Bitmap.createBitmap(small,x,y,small.getWidth()-(trim?Math.round(small.getWidth()*.32f):0),small.getHeight()-(trim?Math.round(small.getHeight()*.24f):0));result=Bitmap.createScaledBitmap(part,Math.max(30,Math.round(part.getWidth()*80f/part.getHeight())),80,true);return result;}
        finally{if(part!=null&&part!=result&&part!=small)part.recycle();if(small!=null&&small!=result&&small!=whole)small.recycle();if(whole!=result&&whole!=image)whole.recycle();}
    }
    @Override public void close(){timer.shutdownNow();if(engine!=null){engine.recycle();engine=null;}}
}
