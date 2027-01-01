package com.local.gamecheckin;
import android.content.*;

public class ReminderRescheduleReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent intent){String action=intent.getAction();if(!android.app.AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED.equals(action)&&!Intent.ACTION_BOOT_COMPLETED.equals(action)&&!Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)&&!Intent.ACTION_TIME_CHANGED.equals(action)&&!Intent.ACTION_TIMEZONE_CHANGED.equals(action))return;Store.initializeSelection(c);if(!Reminder.enabled(c))return;try{Reminder.sync(c);}catch(Exception e){Store.log(c,"恢复每日提醒失败："+e.getMessage());}}
}
