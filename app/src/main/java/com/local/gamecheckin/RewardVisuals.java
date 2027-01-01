package com.local.gamecheckin;
import android.graphics.Rect;

/** PGR's active reward uses an outline even when its small badge has not rendered. */
final class RewardVisuals {
    static boolean pgrOutline(Frame f,Rect card){
        if(f.image==null||card.width()<f.width*.12||card.width()>f.width*.3||card.height()<card.width()||card.height()>card.width()*2||card.left<0||card.top<0||card.right>f.width||card.bottom>f.height)return false;
        // Future cards have a red bottom ribbon too: inspect top and both sides
        // of the image area, never the day caption or reward illustration.
        return band(f,card,0)>=.65&&band(f,card,1)>=.65&&band(f,card,2)>=.65;
    }
    private static double band(Frame f,Rect r,int side){
        int hits=0,total=17,margin=Math.max(2,(int)Math.round(r.width()*.025));
        for(int i=0;i<total;i++){
            double t=.12+.76*i/(total-1.0);boolean red=false;
            for(int offset=-1;offset<=margin;offset++){
                int x=side==0?(int)Math.round(r.left+r.width()*t):side==1?r.left+offset:r.right-1-offset;
                int y=side==0?r.top+offset:(int)Math.round(r.top+r.height()*(.08+.58*i/(total-1.0)));
                if(x<0||y<0||x>=f.width||y>=f.height)continue;
                int pixel=f.image.getPixel(x,y),rr=(pixel>>16)&255,g=(pixel>>8)&255,b=pixel&255;
                if(rr>=180&&rr-g>=55&&rr-b>=30){red=true;break;}
            }
            if(red)hits++;
        }
        return hits/(double)total;
    }
}
