package com.local.gamecheckin;
import android.content.*;

public class ReminderReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent intent){if(!Reminder.ACTION.equals(intent.getAction()))return;try{Reminder.fire(c,intent.getLongExtra("scheduled_at",0));}catch(Exception e){Store.log(c,"每日提醒未完成："+e.getMessage());}}
}
