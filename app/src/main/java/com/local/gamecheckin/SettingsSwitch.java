package com.local.gamecheckin;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.widget.Switch;

/** Native switch semantics with opaque, theme-independent track and thumb art. */
final class SettingsSwitch extends Switch {
    SettingsSwitch(Context context,Appearance.Palette palette){
        super(context);setShowText(false);setSplitTrack(false);setThumbTintList(null);setTrackTintList(null);
        setSwitchMinWidth(dp(48));setSwitchPadding(0);setThumbTextPadding(0);setPadding(0,0,0,0);
        setMinimumWidth(dp(48));setMinimumHeight(dp(48));
        setTrackDrawable(new Art(palette,false));setThumbDrawable(new Art(palette,true));
    }
    private int dp(float value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private final class Art extends Drawable {
        final Appearance.Palette palette;final boolean thumb;final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);int alpha=255;
        Art(Appearance.Palette palette,boolean thumb){this.palette=palette;this.thumb=thumb;}
        @Override public int getIntrinsicWidth(){return dp(thumb?20:48);}
        @Override public int getIntrinsicHeight(){return dp(thumb?20:28);}
        @Override public boolean getPadding(Rect padding){padding.set(thumb?0:dp(4),0,thumb?0:dp(4),0);return !thumb;}
        @Override public boolean isStateful(){return true;}
        @Override protected boolean onStateChange(int[] state){invalidateSelf();return true;}
        boolean state(int value){for(int item:getState())if(item==value)return true;return false;}
        void color(int color){paint.setColor(color);paint.setAlpha(Color.alpha(color)*alpha/255);}
        @Override public void draw(Canvas canvas){
            Rect b=getBounds();boolean checked=state(android.R.attr.state_checked),enabled=state(android.R.attr.state_enabled);
            paint.setStyle(Paint.Style.FILL);
            if(thumb){
                color(!enabled?palette.disabled:checked?palette.onAccent:palette.muted);
                canvas.drawCircle(b.exactCenterX(),b.exactCenterY(),Math.min(dp(10),Math.min(b.width(),b.height())/2f),paint);return;
            }
            float border=dp(1.5f),inset=border/2;RectF track=new RectF(b.left+inset,b.top+inset,b.right-inset,b.bottom-inset);
            color(enabled&&checked?palette.accent:palette.disabledBg);canvas.drawRoundRect(track,track.height()/2,track.height()/2,paint);
            color(!enabled?palette.disabled:checked?palette.accent:palette.muted);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(border);
            canvas.drawRoundRect(track,track.height()/2,track.height()/2,paint);
        }
        @Override public void setAlpha(int value){alpha=Math.max(0,Math.min(255,value));invalidateSelf();}
        @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
}
