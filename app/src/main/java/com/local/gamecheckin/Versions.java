package com.local.gamecheckin;
import android.content.Context;
import android.content.pm.PackageInfo;
import org.json.JSONObject;

final class Versions {
    // Release-owned support baseline. A user's successful run never changes it.
    static String supportedName(String game){return Store.pkg(game).equals(Store.pkg(Store.GS))?"2.117.0":Store.kuro(game)?"4.0.0":"2.8.0";}
    static long supportedCode(String game){return Store.pkg(game).equals(Store.pkg(Store.GS))?2117000L:Store.kuro(game)?40000L:200800074L;}
    static String supported(String game){return Store.communityName(game)+" "+supportedName(game);}
    static boolean differsFromSupported(String game,JSONObject installed){return !installed.optString("name").isEmpty()&&(!supportedName(game).equals(installed.optString("name"))||supportedCode(game)!=installed.optLong("code"));}
    static boolean differsFromSupported(Context c,String game){return differsFromSupported(game,info(c,game));}
    static String installedLabel(String game,JSONObject installed){String name=installed.optString("name");return name.isEmpty()?"未安装或无法读取":name+(name.equals(supportedName(game))&&differsFromSupported(game,installed)?" · 构建不同":"");}
    static JSONObject info(Context c,String game){JSONObject r=new JSONObject();try{PackageInfo p=c.getPackageManager().getPackageInfo(Store.pkg(game),0);r.put("package",Store.pkg(game));r.put("name",p.versionName);r.put("code",p.getLongVersionCode());r.put("updated_at",p.lastUpdateTime);r.put("fingerprint",p.versionName+"/"+p.getLongVersionCode()+"/"+p.lastUpdateTime);}catch(Exception ignored){}return r;}
    static String fingerprint(Context c,String game){return info(c,game).optString("fingerprint","missing");}
    static void observe(Context c){for(String game:Store.COMMUNITIES){String key=Store.pkg(game),now=fingerprint(c,game),old=Store.prefs(c).getString(key+"_observed","");android.content.SharedPreferences.Editor e=Store.prefs(c).edit();if(!old.isEmpty()&&!now.equals(old)){e.putString(key+"_changed",now).putString(key+"_previous",old);Store.log(c,Store.communityName(game)+"版本变化："+old+" → "+now);}e.putString(key+"_observed",now).apply();}}
    static boolean changed(Context c,String game){String old=Store.prefs(c).getString(game+"_verified_version",""),now=fingerprint(c,game);return (!old.isEmpty()&&!old.equals(now))||(now.equals(Store.prefs(c).getString(Store.pkg(game)+"_changed",""))&&!now.equals(old));}
    static String hint(Context c,String game){JSONObject v=info(c,game);String name=v.optString("name");return Store.communityName(game)+" "+(name.isEmpty()?"未安装":name)+(changed(c,game)?" · 版本变化，需重新核验":"");}
    static String current(Context c,String game){JSONObject v=info(c,game);String name=v.optString("name");return Store.communityName(game)+" "+(name.isEmpty()?"未安装":name+" · 版本代码 "+v.optLong("code"));}
    static String communityWarning(Context c,String game){
        return differsFromSupported(c,game)?"安装版本与支持版本不同，可能不兼容。卡住或流程错乱时，请分享日志。":"";
    }
}
