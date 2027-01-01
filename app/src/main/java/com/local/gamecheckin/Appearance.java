package com.local.gamecheckin;
import android.content.Context;
import android.content.res.Configuration;

/** Local preference; does not change the device or official community themes. */
final class Appearance {
    static final String SYSTEM="system",LIGHT="light",DARK="dark";
    static String mode(Context c){try{String value=Store.prefs(c).getString("appearance",SYSTEM);return LIGHT.equals(value)||DARK.equals(value)?value:SYSTEM;}catch(RuntimeException invalid){return SYSTEM;}}
    static void set(Context c,String mode){if(!SYSTEM.equals(mode)&&!LIGHT.equals(mode)&&!DARK.equals(mode))throw new IllegalArgumentException("外观模式无效");Store.prefs(c).edit().putString("appearance",mode).apply();}
    static String label(Context c){String mode=mode(c);return mode.equals(DARK)?"深色":mode.equals(LIGHT)?"浅色":"跟随系统";}
    static boolean dark(Context c){String mode=mode(c);return mode.equals(DARK)||mode.equals(SYSTEM)&&(c.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;}
    static Palette palette(Context c){return new Palette(dark(c));}
    static final class Palette {
        final int calendarGreen,calendarRed,calendarYellow,calendarGray;
        final boolean dark;final int ink,muted,accent,primary,onPrimary,onAccent,soft,bg,surface,line,orange,warning,error,errorBg,disabled,disabledBg,ripple;
        int glyph(String game,boolean background){
            boolean gold=Store.GS.equals(game),mint=Store.WW.equals(game),rose=Store.PGR.equals(game),
                    blue=Store.AK.equals(game),orange=Store.ZZ.equals(game);
            if(background)return dark?(gold?0xff443645:mint?0xff163d40:rose?0xff472f43:blue?0xff223957:orange?0xff473328:soft)
                    :(gold?0xfffff2d3:mint?0xffdff6f3:rose?0xffffe7ee:blue?0xffe4efff:orange?0xffffebdf:soft);
            return dark?(gold?0xffffd888:mint?0xff78e4d7:rose?0xffffa9c2:blue?0xff99c8ff:orange?0xffffbb87:accent)
                    :(gold?0xff8a570c:mint?0xff146c68:rose?0xffa63462:blue?0xff2c59ab:orange?0xffa94b19:accent);
        }
        Palette(boolean dark){this.dark=dark;
            calendarGreen=dark?0xff18af68:0xff11854b;calendarRed=dark?0xffff6574:0xffcf3f50;calendarYellow=dark?0xffffe24c:0xffe2c400;calendarGray=dark?0xffd2d9e3:0xff8995a7;
            ink=dark?0xffedf0ff:0xff202440;muted=dark?0xffb1b8d3:0xff606981;
            accent=dark?0xffb5b6ff:0xff5149c6;primary=0xff564ecc;onPrimary=0xffffffff;onAccent=dark?0xff171943:0xffffffff;
            bg=dark?0xff10121f:0xfff3f5fc;surface=dark?0xff1c2033:0xffffffff;soft=dark?0xff32385a:0xffeeedff;line=dark?0xff32384e:0xffe8eaf4;
            orange=dark?0xffebbd75:0xffa46c24;warning=dark?0xff382e1e:0xfffcf2e3;error=dark?0xffffb4a9:0xffb53c3c;errorBg=dark?0xff3e2724:0xffffeeee;
            disabled=dark?0xff8c93b0:0xff949bb0;disabledBg=dark?0xff30364c:0xffedf0f9;ripple=dark?0x22bbbcff:0x224e49be;
        }
    }
}
