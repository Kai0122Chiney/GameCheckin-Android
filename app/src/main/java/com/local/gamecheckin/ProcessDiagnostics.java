package com.local.gamecheckin;
import android.app.*;import android.content.Context;import org.json.*;
/** Only this application's exit metadata; no foreign processes or native memory dumps. */
final class ProcessDiagnostics {
    static JSONArray recent(Context context){JSONArray result=new JSONArray();try{
        for(ApplicationExitInfo exit:context.getSystemService(ActivityManager.class).getHistoricalProcessExitReasons(context.getPackageName(),0,8)){
            if(!exit.getProcessName().equals(context.getPackageName())&&!exit.getProcessName().equals(context.getPackageName()+":ocr"))continue;
            JSONObject item=new JSONObject();item.put("process",exit.getProcessName());item.put("timestamp",exit.getTimestamp());item.put("reason",exit.getReason());item.put("status",exit.getStatus());item.put("pss_kb",exit.getPss());item.put("rss_kb",exit.getRss());result.put(item);
        }
    }catch(Exception ignored){}return result;}
}
