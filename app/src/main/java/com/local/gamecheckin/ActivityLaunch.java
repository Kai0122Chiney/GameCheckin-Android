package com.local.gamecheckin;

import android.app.ActivityOptions;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;

/** Explicit opt-in required for PendingIntent activity launches on Android 14+.
 * Only used for the three known official Apps and this assistant's own Activity.
 * The bound accessibility service remains subject to the platform's BAL checks.
 */
final class ActivityLaunch {
    static void start(Context context,Intent intent)throws Exception{
        String target=intent.getComponent()==null?intent.getPackage():intent.getComponent().getPackageName();
        if(!Store.officialPackage(target)&&!context.getPackageName().equals(target))throw new Exception("拒绝打开非签到目标 App");
        ActivityOptions creator=ActivityOptions.makeBasic(),sender=ActivityOptions.makeBasic();
        if(Build.VERSION.SDK_INT>=35)creator.setPendingIntentCreatorBackgroundActivityStartMode(Build.VERSION.SDK_INT>=36?ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS:ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
        if(Build.VERSION.SDK_INT>=34)sender.setPendingIntentBackgroundActivityStartMode(Build.VERSION.SDK_INT>=36?ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS:ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
        int request=target.equals(context.getPackageName())?3:target.equals("com.kurogame.kjq")?1:target.equals("com.mihoyo.hyperion")?4:2;
        PendingIntent pending=PendingIntent.getActivity(context,request,intent,PendingIntent.FLAG_CANCEL_CURRENT|PendingIntent.FLAG_IMMUTABLE,creator.toBundle());
        pending.send(context,0,null,null,null,null,sender.toBundle());
    }
}
