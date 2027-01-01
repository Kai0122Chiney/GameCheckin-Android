package com.local.gamecheckin;

/** Wait for a launched app. System consent always remains a human action. */
final class LaunchWait {
    interface Foreground {String read()throws Exception;}
    interface Notice {void consent(boolean shown)throws Exception;}
    static boolean await(String target,String origin,String assistant,long timeout,Foreground foreground,Notice notice,Waiter.Guard guard,Waiter.Clock clock)throws Exception{
        long end=clock.now()+timeout,ready=-1,gateLeft=-1;boolean consent=false;
        try{
            for(;;){
                guard.check();String shown=foreground.read();long now=clock.now();guard.check();
                if(target.equals(shown)){
                    if(ready<0)ready=now;if(now-ready>=400)return true;
                }else{
                    ready=-1;
                    if(RunPolicy.launchGate(shown)){
                        gateLeft=-1;
                        if(!consent){consent=true;end=now+20000;notice.consent(true);}
                    }else if(!shown.isEmpty()){
                        if(!RunPolicy.anchor(shown,origin,assistant))throw new Unavailable("启动期间已切换到其他应用，停止操作",shown);
                        // Allow the system's closing animation before deciding consent was declined.
                        if(consent){if(gateLeft<0)gateLeft=now;if(now-gateLeft>=1500)throw Unavailable.start("未允许打开官方社区，本轮跳过",shown);}
                    }
                }
                if(now>=end){if(consent)throw Unavailable.start("启动授权等待超时，请在系统提示中允许打开后重试",shown);return false;}
                clock.sleep(Math.min(150,end-now));
            }
        }finally{if(consent)notice.consent(false);}
    }
}
