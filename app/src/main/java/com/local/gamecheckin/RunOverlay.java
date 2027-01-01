package com.local.gamecheckin;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

/** Compact, non-focusable overlay; remains visible for background launches. */
final class RunOverlay {
    final CheckinService service;final WindowManager manager;LinearLayout view;TextView title,label;Button stop;ProgressBar spinner;
    RunOverlay(CheckinService s){service=s;manager=s.getSystemService(WindowManager.class);}
    int dp(float n){return Math.round(n*service.getResources().getDisplayMetrics().density);}
    GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    void show(){
        if(view!=null||!Settings.canDrawOverlays(service))return;
        view=new LinearLayout(service);view.setForceDarkAllowed(false);view.setPadding(dp(14),dp(11),dp(10),dp(11));view.setGravity(Gravity.CENTER_VERTICAL);view.setElevation(dp(5));
        spinner=new ProgressBar(service,null,android.R.attr.progressBarStyleSmall);LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(dp(20),dp(20));sp.setMarginEnd(dp(12));view.addView(spinner,sp);
        LinearLayout words=new LinearLayout(service);words.setOrientation(LinearLayout.VERTICAL);title=new TextView(service);title.setText("二游签到助手");title.setTextSize(14);title.setTypeface(null,android.graphics.Typeface.BOLD);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);words.addView(title);
        label=new TextView(service);label.setText("准备开始");label.setTextSize(12);label.setSingleLine(true);label.setEllipsize(android.text.TextUtils.TruncateAt.END);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(3);words.addView(label,lp);view.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        stop=new Button(service);stop.setText("停止");stop.setTextSize(12);stop.setAllCaps(false);stop.setMinWidth(0);stop.setMinimumWidth(0);stop.setMinHeight(dp(48));stop.setMinimumHeight(dp(48));stop.setGravity(Gravity.CENTER);stop.setIncludeFontPadding(false);stop.setPadding(0,0,0,0);stop.setStateListAnimator(null);stop.setOnClickListener(v->service.cancel("悬浮窗"));LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(dp(52),dp(48));bp.setMarginStart(dp(10));view.addView(stop,bp);
        int width=Math.min(dp(310),service.getResources().getDisplayMetrics().widthPixels-dp(32));WindowManager.LayoutParams p=new WindowManager.LayoutParams(width,WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,android.graphics.PixelFormat.TRANSLUCENT);p.gravity=Gravity.BOTTOM|Gravity.START;p.x=dp(16);p.y=dp(76);retheme();manager.addView(view,p);
    }
    void retheme(){if(view==null)return;Appearance.Palette p=Appearance.palette(service);view.setBackground(shape(p.surface,22));title.setTextColor(p.ink);label.setTextColor(p.muted);spinner.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(p.accent));stop.setTextColor(p.error);stop.setBackground(shape(p.errorBg,14));}
    void game(String game,boolean verify,boolean roles){if(title!=null)title.setText(OverlayText.title(game,verify,roles));text(roles?"读取角色列表":verify?"查询今日记录":"准备签到");}
    void text(String message){if(label!=null)label.setText(message);}
    void hidden(boolean hide){if(view!=null)view.setVisibility(hide?View.GONE:View.VISIBLE);}
    void remove(){if(view!=null){try{manager.removeView(view);}catch(Exception ignored){}view=null;label=null;title=null;stop=null;spinner=null;}}
}
