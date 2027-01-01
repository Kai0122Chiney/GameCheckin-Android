package com.local.gamecheckin;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

final class TemplateMatcher {
    static double[] match(Context c,Frame frame,String name,double[] region,double threshold)throws Exception{
        boolean icon=name.equals("endfield-icon.png")||name.equals("arknights-icon.png");
        return prepared(c,frame,name,region,threshold,icon?new double[]{1,.75,.9,1.15,1.3,1.5,1.7,1.9}:new double[]{1});
    }
    static double[] atScale(Context c,Frame frame,String name,double[] region,double threshold,double scale)throws Exception{return prepared(c,frame,name,region,threshold,new double[]{scale});}
    static double[] prepared(Context c,Frame frame,String name,double[] region,double threshold,double[] scales)throws Exception{
        if(frame.image==null||frame.width<=0||frame.height<=0)throw new Exception("页面截图已过期，请重新识别");
        if(region==null||region.length!=4)throw new Exception("图片识别范围无效");
        for(double value:region)if(!Double.isFinite(value)||value<0||value>1)throw new Exception("图片识别范围无效");
        if(region[2]<=region[0]||region[3]<=region[1])return null;
        Bitmap raw=null,normalized=null,roi=null,src=null;
        try{
            try(java.io.InputStream stream=c.getAssets().open("templates/"+name)){raw=BitmapFactory.decodeStream(stream);}if(raw==null)throw new Exception("缺少识别模板");
            double ratio=frame.width/900.0;int rh=(int)Math.round(frame.height/ratio);
            normalized=frame.matchImage;if(normalized==null){normalized=Bitmap.createScaledBitmap(frame.image,900,rh,true);frame.matchImage=normalized;}
            int bx=(int)Math.round(region[0]*900),by=(int)Math.round(region[1]*rh),bw=(int)Math.round((region[2]-region[0])*900),bh=(int)Math.round((region[3]-region[1])*rh);if(bw<2||bh<2)return null;
            bw=Math.min(bw,900-bx);bh=Math.min(bh,rh-by);if(bw<2||bh<2)return null;
            roi=Bitmap.createBitmap(normalized,bx,by,bw,bh);src=Bitmap.createScaledBitmap(roi,Math.max(1,bw/2),Math.max(1,bh/2),true);
            // Decode, normalize, crop and read pixels once for all icon sizes.
            int sw=src.getWidth(),sh=src.getHeight();int[] pixels=new int[sw*sh];src.getPixels(pixels,0,sw,0,0,sw,sh);
            java.util.List<double[]> matches=new java.util.ArrayList<>();double[] best=null;
            for(double scale:scales){double[] p=search(c,raw,pixels,sw,sh,bx,by,ratio,threshold,scale);if(p!=null){matches.add(p);if(best==null||p[2]<best[2])best=p;}}
            if(best==null)return null;for(double[] p:matches)if(Math.hypot(p[0]-best[0],p[1]-best[1])>frame.width*.04&&p[2]<best[2]+4)return null;return best;
        }finally{if(src!=null&&src!=roi)src.recycle();if(roi!=null&&roi!=normalized)roi.recycle();if(raw!=null)raw.recycle();}
    }
    static double[] search(Context c,Bitmap raw,int[] s,int sw,int sh,int bx,int by,double ratio,double threshold,double scale)throws Exception{
        Bitmap ref=Bitmap.createScaledBitmap(raw,Math.max(1,(int)Math.round(raw.getWidth()*scale/2)),Math.max(1,(int)Math.round(raw.getHeight()*scale/2)),true);
        int tw=ref.getWidth(),th=ref.getHeight(),ow=sw-tw+1,oh=sh-th+1;
        try{
        double[] result=null;
        if(ow>0&&oh>0){
            int[] t=new int[tw*th];ref.getPixels(t,0,tw,0,0,tw,th);
            float[] scores=new float[ow*oh];double best=Double.MAX_VALUE;int bestX=0,bestY=0;
            int[] offsets=new int[63],sample=new int[63];for(int j=0;j<7;j++)for(int i=0;i<9;i++){int k=j*9+i,yy=j*(th-1)/6,xx=i*(tw-1)/8;offsets[k]=yy*sw+xx;sample[k]=t[yy*tw+xx];}
            for(int y=0;y<oh;y++)for(int x=0;x<ow;x++){
                if(x==0&&y%16==0&&(Thread.currentThread().isInterrupted()||(c instanceof CheckinService&&((CheckinService)c).cancelled.get())))throw new Exception("已停止执行");
                double score=0;int origin=y*sw+x;for(int k=0;k<63;k++)score+=difference(s[origin+offsets[k]],sample[k]);
                score/=63;scores[y*ow+x]=(float)score;if(score<best){best=score;bestX=x;bestY=y;}
            }
            double error=Double.MAX_VALUE;int foundX=bestX,foundY=bestY;
            for(int y=Math.max(0,bestY-2);y<=Math.min(oh-1,bestY+2);y++)for(int x=Math.max(0,bestX-2);x<=Math.min(ow-1,bestX+2);x++){
                double score=0;for(int j=0;j<th;j++)for(int i=0;i<tw;i++)score+=difference(s[(y+j)*sw+x+i],t[j*tw+i]);score/=tw*th;
                if(score<error){error=score;foundX=x;foundY=y;}
            }
            double second=Double.MAX_VALUE;for(int y=0;y<oh;y++)for(int x=0;x<ow;x++)if(Math.abs(y-foundY)>th||Math.abs(x-foundX)>tw)second=Math.min(second,scores[y*ow+x]);
            if(error<=threshold&&second>=error+4)result=new double[]{(bx+2*foundX+tw)*ratio,(by+2*foundY+th)*ratio,error};
        }
        return result;
        }finally{if(ref!=raw)ref.recycle();}
    }
    private static double difference(int a,int b){return (Math.abs(((a>>16)&255)-((b>>16)&255))+Math.abs(((a>>8)&255)-((b>>8)&255))+Math.abs((a&255)-(b&255)))/3.0;}
}
