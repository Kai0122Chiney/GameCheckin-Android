package com.local.gamecheckin;

import android.app.*;
import android.content.*;

/** Optional local alert. Tapping opens the assistant and never starts automation. */
final class InterruptionNotice {
    static final String CHANNEL="task-interruption";
    static final int ID=832;
    static boolean enabled(Context c){return Store.prefs(c).getBoolean("interruption_notice",false);}
    static void channel(Context c){NotificationChannel channel=new NotificationChannel(CHANNEL,"任务中断提醒",NotificationManager.IMPORTANCE_DEFAULT);channel.setDescription("签到需要你处理时提醒");c.getSystemService(NotificationManager.class).createNotificationChannel(channel);}
    static boolean allowed(Context c){NotificationManager m=c.getSystemService(NotificationManager.class);if(!Reminder.permission(c)||m==null||!m.areNotificationsEnabled())return false;NotificationChannel channel=m.getNotificationChannel(CHANNEL);return channel==null||channel.getImportance()!=NotificationManager.IMPORTANCE_NONE;}
    static void enable(Context c){channel(c);if(!allowed(c))throw new IllegalStateException("请允许任务中断提醒通知");Store.prefs(c).edit().putBoolean("interruption_notice",true).apply();}
    static void dismiss(Context c){c.getSystemService(NotificationManager.class).cancel(ID);}
    static void disable(Context c){Store.prefs(c).edit().putBoolean("interruption_notice",false).apply();dismiss(c);}
    static Notification build(Context c){
        Intent open=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("from_interruption",true);
        PendingIntent tap=PendingIntent.getActivity(c,ID,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_notification).setColor(0xff117869).setContentTitle("签到需要你处理").setContentText("任务已暂停。请检查屏幕提示，处理后返回助手继续。").setStyle(new Notification.BigTextStyle().bigText("任务已暂停。请检查屏幕上的提示，处理后返回助手点击“继续剩余签到”。")).setContentIntent(tap).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).setCategory(Notification.CATEGORY_STATUS).build();
    }
    static void show(Context c){if(!enabled(c)||!allowed(c)||TaskContinuation.remaining(c).length==0)return;try{channel(c);c.getSystemService(NotificationManager.class).notify(ID,build(c));}catch(RuntimeException e){Store.log(c,"中断提醒未发送，请在助手查看任务状态");}}
    static void sync(Context c){if(!enabled(c)||TaskContinuation.remaining(c).length==0)dismiss(c);}
}
