package com.local.gamecheckin;

/** A system shade is a bounded pause, independent from message-app recovery. */
final class SystemPause {
    static final String VIVO_NETWORK="com.mobile.iroaming";
    static boolean network(String pkg){return VIVO_NETWORK.equals(pkg);}
    static boolean candidate(Exception e){return e instanceof Unavailable&&!((Unavailable)e).starting&&("com.android.systemui".equals(((Unavailable)e).foreground)||network(((Unavailable)e).foreground));}
    interface Surface {boolean allowed(String pkg);}
    static boolean await(String expected,String own,RunRecovery.Foreground foreground,Waiter.Guard guard,Waiter.Clock clock)throws Exception{
        return await(expected,own,foreground,guard,clock,pkg->"com.android.systemui".equals(pkg));
    }
    static boolean await(String expected,String own,RunRecovery.Foreground foreground,Waiter.Guard guard,Waiter.Clock clock,Surface surface)throws Exception{
        long end=clock.now()+45000,stable=-1;String previous="";
        for(;;){
            guard.check();if(clock.now()>end)return false;String shown=foreground.read();guard.check();long now=clock.now();if(now>end)return false;
            if(RunRecovery.call(shown))throw new Exception("检测到来电或通话，请处理后重新签到");
            if(RunPolicy.anchor(shown,expected,own)){
                if(!shown.equals(previous)){stable=clock.now();previous=shown;}
                if(clock.now()-stable>=750)return true;
            }else{
                stable=-1;previous="";
                if(!shown.isEmpty()&&!shown.equals("com.android.systemui")&&(!network(shown)||!surface.allowed(shown)))return false;
            }
            if(clock.now()>=end)return false;
            clock.sleep(Math.min(250,end-clock.now()));
        }
    }
}
