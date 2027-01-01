package com.local.gamecheckin;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.accessibility.AccessibilityManager;
import android.accessibilityservice.AccessibilityServiceInfo;
import org.json.JSONObject;

/** Read-only observations. Never store the system list or another service's identity. */
final class AccessHealth {
    private static final long SHORT_MS=10000, WINDOW_MS=120000;
    static final String ON="已开启", OFF="未开启", UNKNOWN="状态未知";

    static String configured(Context c) {
        try {
            String list=Settings.Secure.getString(c.getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            ComponentName self=new ComponentName(c,CheckinService.class);
            if(list!=null)for(String item:list.split(":"))
                if(self.equals(ComponentName.unflattenFromString(item)))return ON;
            return OFF;
        } catch(RuntimeException denied){return UNKNOWN;}
    }

    static String listed(Context c) {
        try {
            AccessibilityManager manager=c.getSystemService(AccessibilityManager.class);
            ComponentName self=new ComponentName(c,CheckinService.class);
            for(AccessibilityServiceInfo info:manager.getEnabledAccessibilityServiceList(
                    AccessibilityServiceInfo.FEEDBACK_ALL_MASK)){
                if(info.getId()!=null&&self.equals(ComponentName.unflattenFromString(info.getId())))return ON;
            }
            return OFF;
        } catch(RuntimeException denied){return UNKNOWN;}
    }

    static String state(boolean connected,String configured,String listed) {
        if(connected)return "已就绪";
        if(ON.equals(configured))return "已开启，未连接";
        if(ON.equals(listed))return "系统状态不一致";
        return UNKNOWN.equals(configured)?"未连接":OFF;
    }

    static String state(Context c) {
        if(CheckinService.current!=null)return "已就绪";
        return state(false,configured(c),listed(c));
    }

    static String snapshot(Context c){
        return "开关="+configured(c)+"，服务列表="+listed(c);
    }

    static void record(Context c,long duration,long now){
        SharedPreferences p=Store.prefs(c);
        long gap=now-p.getLong("access_drop_at",0);
        int count=gap>=0&&gap<=WINDOW_MS?p.getInt("access_short_count",0):0;
        p.edit().putLong("access_drop_at",now).putLong("access_duration_ms",duration)
                .putInt("access_short_count",duration>=0&&duration<SHORT_MS?Math.min(99,count+1):0).apply();
    }

    static long connectedMs(CheckinService s){
        return s==null||s.connectedAt<0?-1:Math.max(0,SystemClock.elapsedRealtime()-s.connectedAt);
    }

    static boolean recent(Context c){
        long gap=System.currentTimeMillis()-Store.prefs(c).getLong("access_drop_at",0);
        return gap>=0&&gap<=WINDOW_MS;
    }

    static String hint(Context c,String state){
        if("已开启，未连接".equals(state))return "开关已开，服务还没连上。若持续未连接，请在系统设置里关闭后再开启一次。";
        if("系统状态不一致".equals(state)||"未连接".equals(state))return "暂时无法确认开关状态。请返回系统无障碍列表，检查本助手是否保持开启。";
        if(OFF.equals(state)&&recent(c)){
            SharedPreferences p=Store.prefs(c);
            long duration=p.getLong("access_duration_ms",-1);
            int count=p.getInt("access_short_count",0);
            String time=duration<0?"":duration<1000?"不到 1 秒":duration<60000?duration/1000+" 秒":duration/60000+" 分钟";
            return (count>=2?"连续 "+count+" 次连接不足 10 秒。":time.isEmpty()?"刚刚断开。":"上次连接持续"+time+"。")+
                    ("vivo".equalsIgnoreCase(android.os.Build.MANUFACTURER)
                        ?"请停留在助手约 15 秒，观察系统是否恢复连接。若仍未开启，再检查无障碍设置。"
                        :"当前开关已关闭。若非手动关闭，请检查系统权限管理，保留日志，无需反复开关。");
        }
        if(OFF.equals(state)&&"vivo".equalsIgnoreCase(android.os.Build.MANUFACTURER)
                &&Store.prefs(c).contains("access_drop_at"))return "返回助手后可等待约 15 秒。若未自动恢复，请检查系统无障碍开关。";
        long ms=connectedMs(CheckinService.current);
        if(ms>=0&&ms<SHORT_MS)return "已连接 "+ms/1000+" 秒。若曾自动关闭，可在此观察连接状态。";
        return (CheckinService.restricted(c)?"系统限制了后台运行。":"")+"频繁断开或漏提醒时，请检查自启动和后台耗电限制。";
    }

    static void export(Context c,JSONObject info)throws org.json.JSONException{
        info.put("access_switch",configured(c)).put("access_listed",listed(c))
                .put("access_connected_ms",connectedMs(CheckinService.current));
        SharedPreferences p=Store.prefs(c);
        if(p.contains("access_drop_at"))info.put("access_drop_at",p.getLong("access_drop_at",0))
                .put("access_duration_ms",p.getLong("access_duration_ms",-1))
                .put("access_short_count",p.getInt("access_short_count",0));
    }
}
