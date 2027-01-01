package com.local.gamecheckin;
import java.util.*;

/** Return from a notification mis-tap without reading or clicking the other app. */
final class RunRecovery {
    static final Set<String> MESSAGES=new HashSet<>(Arrays.asList("com.tencent.mm","com.tencent.mobileqq","com.tencent.tim","com.tencent.wework","com.alibaba.android.rimet","com.ss.android.lark","com.whatsapp","org.telegram.messenger","org.thoughtcrime.securesms","com.microsoft.teams"));
    static boolean surface(String pkg){return "com.android.systemui".equals(pkg)||MESSAGES.contains(pkg)||RunPolicy.launcher(pkg);}
    static boolean candidate(Exception e){return e instanceof Unavailable&&!((Unavailable)e).starting&&surface(((Unavailable)e).foreground);}
    static boolean call(String pkg){String p=pkg==null?"":pkg.toLowerCase(Locale.ROOT);return p.contains("incall")||p.contains("dialer")||p.equals("com.android.server.telecom")||p.equals("com.android.phone")||p.equals("com.vivo.contacts");}
    interface Foreground{String read();}
    interface Return{void assistant(String from)throws Exception;}
    static boolean await(String expected,String own,String initial,Foreground foreground,Return bringBack,Waiter.Guard guard,Waiter.Clock clock)throws Exception{
        if(!surface(initial))return false;
        long start=clock.now(),end=start+12000,stable=-1;String previous="";boolean requested=false;
        while(true){
            guard.check();String shown=foreground.read();if(call(shown))throw new Exception("检测到来电或通话，请处理后重新签到");
            if(RunPolicy.anchor(shown,expected,own)){
                if(!shown.equals(previous)){stable=clock.now();previous=shown;}
                if(clock.now()-stable>=500)return true;
            }else{
                stable=-1;previous="";
                if(!shown.isEmpty()&&!shown.equals(initial)&&!shown.equals("com.android.systemui"))return false;
                if(!requested&&MESSAGES.contains(shown)&&shown.equals(initial)&&clock.now()-start>=4000){guard.check();bringBack.assistant(shown);requested=true;}
            }
            if(clock.now()>=end)return false;
            clock.sleep(250);
        }
    }
}
