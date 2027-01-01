package com.local.gamecheckin;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import java.time.*;
import java.util.*;

/** Opt-in, local notification only. Never starts the signing workflow. */
final class Reminder {
    static final String CHANNEL="daily-checkin",ACTION="com.local.gamecheckin.DAILY_REMINDER";
    static final int ALARM_ID=830,NOTIFICATION_ID=831;
    static boolean enabled(Context c){return Store.prefs(c).getBoolean("reminder_enabled",false);}
    static int hour(Context c){return Math.max(0,Math.min(23,Store.prefs(c).getInt("reminder_hour",20)));}
    static int minute(Context c){return Math.max(0,Math.min(59,Store.prefs(c).getInt("reminder_minute",30)));}
    static String time(Context c){return String.format(Locale.ROOT,"%02d:%02d",hour(c),minute(c));}
    static boolean permission(Context c){return Build.VERSION.SDK_INT<33||c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED;}
    static boolean allowed(Context c){
        NotificationManager manager=c.getSystemService(NotificationManager.class);
        if(!permission(c)||manager==null||!manager.areNotificationsEnabled())return false;
        NotificationChannel channel=manager.getNotificationChannel(CHANNEL);
        return channel==null||channel.getImportance()!=NotificationManager.IMPORTANCE_NONE;
    }
    static void channel(Context c){NotificationChannel channel=new NotificationChannel(CHANNEL,"每日签到提醒",NotificationManager.IMPORTANCE_DEFAULT);channel.setDescription("由你设定的每日本地签到提醒");c.getSystemService(NotificationManager.class).createNotificationChannel(channel);}
    static Intent alarmIntent(Context c){return new Intent(c,ReminderReceiver.class).setAction(ACTION);}
    static PendingIntent alarm(Context c,int flags){return PendingIntent.getBroadcast(c,ALARM_ID,alarmIntent(c),flags|PendingIntent.FLAG_IMMUTABLE);}
    static final int EXACT_ID=832;
    static boolean exactAllowed(Context c){
        try{return Build.VERSION.SDK_INT<31||c.getSystemService(AlarmManager.class).canScheduleExactAlarms();}
        catch(RuntimeException unavailable){return false;}
    }
    static boolean exactPreferred(Context c){
        return Store.prefs(c).getBoolean("reminder_prefer_exact",true);
    }
    static void preferExact(Context c,boolean value){
        Store.prefs(c).edit().putBoolean("reminder_prefer_exact",value).apply();
        if(!value)cancel(c,EXACT_ID);
        if(enabled(c))sync(c);
    }
    static PendingIntent timer(Context c,int id,long at){
        return PendingIntent.getBroadcast(c,id,alarmIntent(c).putExtra("scheduled_at",at),
                PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    static void cancel(Context c,int id){
        PendingIntent p=PendingIntent.getBroadcast(c,id,alarmIntent(c),PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE);
        if(p!=null){c.getSystemService(AlarmManager.class).cancel(p);p.cancel();}
    }
    static void cancelAlarm(Context c){
        cancel(c,ALARM_ID);cancel(c,EXACT_ID);
        Store.prefs(c).edit().remove("reminder_next").remove("reminder_exact").apply();
    }
    static void dismiss(Context c){c.getSystemService(NotificationManager.class).cancel(NOTIFICATION_ID);}
    static boolean includeVerification(Context c){return Store.prefs(c).getBoolean("reminder_verify",false);}
    static void includeVerification(Context c,boolean value){Store.prefs(c).edit().putBoolean("reminder_verify",value).apply();refreshVisible(c);}
    static final class Plan {
        final List<String> checkin=new ArrayList<>(),verify=new ArrayList<>();
        boolean empty(){return checkin.isEmpty()&&verify.isEmpty();}
        String title(){return checkin.isEmpty()?"今天还有游戏待核验":verify.isEmpty()?"今天还有游戏待签到":"今日签到与核验提醒";}
        String text(){List<String> lines=new ArrayList<>();if(!checkin.isEmpty())lines.add("待签到："+names(checkin));if(!verify.isEmpty())lines.add("待核验："+names(verify));return String.join("；",lines);}
        static String names(List<String> games){List<String> names=new ArrayList<>();for(String g:games)names.add(OverlayText.name(g));return String.join("、",names);}
    }
    static Plan plan(Context c){
        Plan plan=new Plan();for(String game:Store.selectedGames(c)){
            if(Store.done(c,game))continue;org.json.JSONObject r=Store.result(c,game);
            boolean current=Store.today().equals(r.optString("date"))&&Store.role(c,game).equals(r.optString("role"))&&Store.identity(c,game).equals(r.optString("identity"));String state=current?r.optString("status"):"";
            if(state.equals("pending")||state.equals("submitted")||Store.confirmed(c,game)){if(includeVerification(c))plan.verify.add(game);}else plan.checkin.add(game);
        }return plan;
    }
    static List<String> unfinished(Context c){Plan p=plan(c);List<String> games=new ArrayList<>(p.checkin);games.addAll(p.verify);return games;}
    static void refreshVisible(Context c){
        if(!enabled(c)||!allowed(c)){dismiss(c);return;}Plan p=plan(c);if(p.empty()){dismiss(c);return;}
        try{NotificationManager manager=c.getSystemService(NotificationManager.class);for(android.service.notification.StatusBarNotification n:manager.getActiveNotifications())if(n.getId()==NOTIFICATION_ID){manager.notify(NOTIFICATION_ID,notification(c,p));break;}}catch(SecurityException e){dismiss(c);}
    }
    static void dismissIfComplete(Context c){refreshVisible(c);}
    static void disable(Context c){Store.prefs(c).edit().putBoolean("reminder_enabled",false).apply();cancelAlarm(c);dismiss(c);}
    static void enable(Context c){channel(c);if(!allowed(c))throw new IllegalStateException("请允许每日签到提醒通知");Store.prefs(c).edit().putBoolean("reminder_enabled",true).apply();try{schedule(c);}catch(RuntimeException e){disable(c);throw e;}}
    static void setTime(Context c,int hour,int minute){LocalTime.of(hour,minute);Store.prefs(c).edit().putInt("reminder_hour",hour).putInt("reminder_minute",minute).apply();schedule(c);}
    static void schedule(Context c){
        if(!enabled(c)){cancelAlarm(c);return;}
        long next=ReminderTime.next(System.currentTimeMillis(),ZoneId.systemDefault(),hour(c),minute(c));
        AlarmManager alarms=c.getSystemService(AlarmManager.class);
        // Keep a separate ordinary alarm if special access is revoked while the process is gone.
        boolean exact=exactPreferred(c)&&exactAllowed(c);
        try{
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,timer(c,ALARM_ID,next));
        }catch(RuntimeException e){
            Store.prefs(c).edit().remove("reminder_next").remove("reminder_exact").apply();
            Store.log(c,"每日提醒：普通定时失败 "+e.getClass().getSimpleName());
            throw e;
        }
        if(exact)try{
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,timer(c,EXACT_ID,next));
        }catch(RuntimeException denied){
            exact=false;Store.log(c,"每日提醒：精确定时不可用，改用普通定时");
        }
        if(!exact)cancel(c,EXACT_ID);
        SharedPreferences p=Store.prefs(c);
        boolean changed=next!=p.getLong("reminder_next",0)||exact!=p.getBoolean("reminder_exact",false);
        p.edit().putLong("reminder_next",next).putBoolean("reminder_exact",exact)
                .putString("reminder_zone",ZoneId.systemDefault().getId()).apply();
        if(changed)Store.log(c,"每日提醒：下次 "+Instant.ofEpochMilli(next).atZone(ZoneId.systemDefault()).toLocalDateTime()+(exact?" 精确":" 普通"));
    }
    static void sync(Context c){
        if(!enabled(c)){dismiss(c);return;}
        reconcile(c,0);
        refreshVisible(c);
    }
    static void fire(Context c,long expected){
        if(expected>0)reconcile(c,expected);
    }
    private static synchronized void reconcile(Context c,long expected){
        if(!enabled(c))return;
        SharedPreferences p=Store.prefs(c);
        long due=p.getLong("reminder_next",0),now=System.currentTimeMillis();
        boolean callback=expected>0;
        if(callback&&(expected!=due||expected>now))return;
        ZoneId zone=ZoneId.systemDefault();
        LocalDate day=Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
        boolean today=due>0&&Instant.ofEpochMilli(due).atZone(zone).toLocalDate().equals(day);
        long localTarget=day.atTime(hour(c),minute(c)).atZone(zone).toInstant().toEpochMilli();
        boolean movedZone=!zone.getId().equals(p.getString("reminder_zone",zone.getId()));
        boolean catchUp=!callback&&due>0&&due<=now&&(today&&!movedZone||now>=localTarget);
        try{
            if(callback&&(!today||movedZone&&now<localTarget)){Store.log(c,"每日提醒：丢弃跨日回调");return;}
            if(!callback&&!catchUp)return;
            if(day.toString().equals(p.getString("reminder_last_day","")))return;
            String source=callback?"定时触发":"恢复补查";
            if(!allowed(c)){record(c,source,"通知已关闭",now);return;}
            Plan plan=plan(c);
            if(plan.empty()){
                dismiss(c);record(c,source,Store.selectedGames(c).length==0?"未勾选游戏":"没有待提醒项目",now);
                return;
            }
            c.getSystemService(NotificationManager.class).notify(NOTIFICATION_ID,notification(c,plan,false));
            p.edit().putString("reminder_last_day",day.toString()).apply();
            record(c,source,"已提交通知",now);
        }catch(RuntimeException error){
            record(c,"提醒异常",error.getClass().getSimpleName(),now);
        }finally{
            schedule(c);
        }
    }
    private static void record(Context c,String source,String status,long now){
        String label=source+" · "+status;
        Store.prefs(c).edit().putString("reminder_outcome",label).putLong("reminder_checked",now).apply();
        Store.log(c,"每日提醒："+label);
    }
    static String status(Context c){
        if(!enabled(c))return "提醒未开启";
        if(!allowed(c))return "通知已关闭，请允许每日提醒";
        SharedPreferences p=Store.prefs(c);
        if(p.getLong("reminder_next",0)==0)return "未能设置提醒，请重新开启";
        String line=p.getBoolean("reminder_exact",false)?"精确提醒":"普通提醒，系统可能延迟";
        long at=p.getLong("reminder_checked",0);
        if(at>0)line+="\n"+java.time.format.DateTimeFormatter.ofPattern("M月d日 HH:mm",Locale.CHINA)
                .format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))+" "+p.getString("reminder_outcome","");
        return line;
    }
    static Notification notification(Context c,Plan plan){return notification(c,plan,true);}
    static Notification notification(Context c,Plan plan,boolean refresh){
        Intent open=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("from_reminder",true);
        PendingIntent tap=PendingIntent.getActivity(c,NOTIFICATION_ID,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_notification).setColor(0xff117869).setContentTitle(plan.title()).setContentText(plan.text()).setStyle(new Notification.BigTextStyle().bigText(plan.text()+"。点此打开二游签到助手。")).setContentIntent(tap).setAutoCancel(true).setOnlyAlertOnce(refresh).setVisibility(Notification.VISIBILITY_PRIVATE).setCategory(Notification.CATEGORY_REMINDER).build();
    }
}
