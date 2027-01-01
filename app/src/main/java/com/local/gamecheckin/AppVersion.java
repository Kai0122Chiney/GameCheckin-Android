package com.local.gamecheckin;
import android.content.Context;

/** The installed package is the single source for display and diagnostic versions. */
final class AppVersion {
    static String name(Context c){try{String value=c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName;return value==null?"未知":value;}catch(Exception e){return "未知";}}
    static String label(Context c){return name(c).replaceFirst("-.*$","");}
}
