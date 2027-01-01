package com.local.gamecheckin;
import android.content.Context;
import android.os.Build;
import org.json.JSONObject;
import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

final class LogArchive {
    static File create(Context context,boolean privacy)throws Exception{
        CheckinService service=CheckinService.current;if(CheckinService.running()!=null)throw new Exception("请先停止或等待签到结束，再分享诊断包");
        File directory=new File(context.getCacheDir(),"exports");if(!directory.exists()&&!directory.mkdirs())throw new IOException("无法创建诊断包目录");
        JSONObject info=new JSONObject();info.put("version",context.getPackageManager().getPackageInfo(context.getPackageName(),0).versionName);info.put("generated_at",ZonedDateTime.now(ZoneId.of("Asia/Shanghai")).toString());info.put("manufacturer",Build.MANUFACTURER);info.put("model",Build.MODEL);info.put("android",Build.VERSION.RELEASE);info.put("sdk",Build.VERSION.SDK_INT);info.put("device_timezone",ZoneId.systemDefault().toString());info.put("density",context.getResources().getDisplayMetrics().density);info.put("font_scale",context.getResources().getConfiguration().fontScale);info.put("overlay_permission",android.provider.Settings.canDrawOverlays(context));info.put("accessibility_connected",service!=null);
        for(String game:Store.GAMES){info.put(game,Store.result(context,game));info.put(game+"_selected",Store.selected(context,game));info.put(game+"_identity",Store.identity(context,game));info.put(game+"_app",Versions.info(context,game));}
        info.put("interruption_notice",InterruptionNotice.enabled(context));info.put("last_task",Store.lastTask(context));info.put("checkin_calendar",CheckinHistory.export(context));
        info.put("process_exits",ProcessDiagnostics.recent(context));
        info.put("ocr_runtime",SceneOcr.RUNTIME_VERSION);
        info.put("privacy_mode",privacy?"redacted-v1":"original");
        info.put("reminder_enabled",Reminder.enabled(context));info.put("reminder_verify",Reminder.includeVerification(context));info.put("reminder_time",Reminder.time(context));info.put("notifications_allowed",Reminder.allowed(context));info.put("reminder_next",Store.prefs(context).getLong("reminder_next",0));
        info.put("access_state",CheckinService.accessState(context));
        AccessHealth.export(context,info);
        info.put("background_restricted",CheckinService.restricted(context));
        info.put("reminder_prefer_exact",Reminder.exactPreferred(context));
        info.put("reminder_exact_allowed",Reminder.exactAllowed(context));
        for(String key:new String[]{"reminder_exact","reminder_checked","reminder_outcome","reminder_last_day"})
            if(Store.prefs(context).contains(key))info.put(key,Store.prefs(context).getAll().get(key));
        byte[] source;try(InputStream in=context.getAssets().open("diagnostics-source.zip");ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buffer=new byte[8192];int length;while((length=in.read(buffer))!=-1)out.write(buffer,0,length);source=out.toByteArray();}
        String name="checkin-diagnostics-"+LocalDateTime.now(ZoneId.of("Asia/Shanghai")).format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))+"-"+UUID.randomUUID().toString().substring(0,6)+".zip";File result=new File(directory,name);
        String metadata=info.toString(2),log=Store.prefs(context).getString("log","");
        PrivacyExport filter=privacy?new PrivacyExport(info,source):null;
        if(filter!=null){metadata=filter.json(info);log=filter.log(log);}
        DiagnosticZip.build(new File(context.getFilesDir(),"runs"),result,metadata,log,source,DiagnosticZip.LIMIT,filter);
        File[] old=directory.listFiles();if(old!=null){Arrays.sort(old,Comparator.comparingLong(File::lastModified).reversed());for(int i=3;i<old.length;i++)if(old[i].isFile()&&old[i].getCanonicalFile().getParentFile().equals(directory.getCanonicalFile())&&old[i].getName().matches("checkin-diagnostics-[0-9-]+[a-f0-9]+\\.zip"))old[i].delete();}
        return result;
    }
}
