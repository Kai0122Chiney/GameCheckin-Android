package com.local.gamecheckin;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Vector dusk scene in the home panel. No network, bitmap allocation or animation. */
final class Twilight extends Drawable {
    private final boolean dark;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private Shader sky,haze,trail;
    private final float radius;
    Twilight(boolean dark,float radius){this.dark=dark;this.radius=radius;}
    @Override protected void onBoundsChange(Rect b){
        sky=new LinearGradient(0,0,0,190,dark?new int[]{0xff171d49,0xff45448e,0xff985d89}
                :new int[]{0xff35398d,0xff6962d6,0xffffadab},new float[]{0,.46f,1},Shader.TileMode.CLAMP);
        haze=new RadialGradient(267,84,95,dark?0x888f78ee:0x99ffcac3,0x00ffcdc8,Shader.TileMode.CLAMP);
        trail=new LinearGradient(0,0,58,-17,0xbbfff6e9,0x00ffffff,Shader.TileMode.CLAMP);
    }
    private void peak(Canvas c,int color,float... xy){
        path.reset();path.moveTo(0,190);
        for(int i=0;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);
        path.lineTo(340,190);path.close();paint.setColor(color);c.drawPath(path,paint);
    }
    private void star(Canvas c,float x,float y,float r){
        path.reset();path.moveTo(x,y-r);
        for(int i=1;i<=8;i++){
            double a=i*Math.PI/4;float l=i%2==0?r:r*.27f;
            path.lineTo(x+(float)Math.sin(a)*l*.8f,y-(float)Math.cos(a)*l);
        }
        paint.setColor(0xfffff6cb);c.drawPath(path,paint);
    }
    @Override public void draw(Canvas c){
        Rect b=getBounds();if(b.isEmpty())return;
        c.save();c.translate(b.left,b.top);
        path.reset();path.addRoundRect(0,0,b.width(),b.height(),radius,radius,Path.Direction.CW);c.clipPath(path);
        c.scale(b.width()/340f,b.height()/190f);
        paint.setShader(sky);c.drawRect(0,0,340,190,paint);
        paint.setShader(haze);c.drawRect(0,0,340,190,paint);paint.setShader(null);
        for(int i=1;i<49;i++){
            paint.setColor(i%2==0?0x78ffffff:0xccffffff);
            c.drawCircle(135+i*67%204,6+i*i*29%93,.4f+i%4*.14f,paint);
        }
        c.save();c.translate(177,39);paint.setShader(trail);paint.setStrokeWidth(1);c.drawLine(0,0,58,-17,paint);paint.setShader(null);c.restore();
        star(c,177,39,4);star(c,314,24,4);star(c,233,61,3);star(c,139,17,2);
        c.save();c.translate(272,51);c.scale(1,b.width()*190f/(340*b.height()));
        paint.setColor(0x18fff4cc);c.drawCircle(0,0,34,paint);c.drawCircle(0,0,27,paint);
        path.reset();path.moveTo(4,-19);path.cubicTo(-23,-26,-32,13,-6,19);path.cubicTo(5,22,14,17,18,8);
        path.cubicTo(-1,13,-10,-10,4,-19);paint.setColor(0xfffff4d3);c.drawPath(path,paint);star(c,9,-6,6);c.restore();
        peak(c,dark?0xff3d407f:0xff7165bf,0,88,30,97,80,108,160,113,222,97,251,84,266,92,309,66,340,80);
        peak(c,dark?0xff2b3163:0xff4e50a5,0,70,40,96,67,94,144,121,250,111,312,91,340,73);
        peak(c,dark?0xff171e42:0xff34397c,0,95,56,129,119,133,165,142,255,131,292,124,340,110);
        peak(c,dark?0xff101632:0xff24295e,0,120,42,142,104,148,185,154,267,146,340,128);
        for(int i=0;i<16;i++){
            float x=i*3.5f,y=121+i*1.5f,h=6+(i*7)%14;
            for(int side=0;side<2;side++){
                float px=side==0?x:340-x,py=side==0?y:y+8;
                path.reset();path.moveTo(px,py-h);path.lineTo(px-h*.29f,py+5);path.lineTo(px+h*.29f,py+5);
                c.drawPath(path,paint);
            }
        }
        c.restore();
    }
    @Override public void setAlpha(int a){}
    @Override public void setColorFilter(ColorFilter f){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
