package com.local.gamecheckin;

/** Poll only readiness; page identity and reward checks still run afterward. */
final class Waiter {
    interface Probe {boolean ready()throws Exception;}
    interface Guard {void check()throws Exception;}
    interface Clock {long now();void sleep(long ms)throws Exception;}
    static final Clock REAL=new Clock(){public long now(){return System.nanoTime()/1000000;}public void sleep(long ms)throws Exception{Thread.sleep(ms);}};
    static boolean until(long timeout,long stable,long interval,Probe probe,Guard guard)throws Exception{return until(timeout,stable,interval,probe,guard,REAL);}
    static boolean until(long timeout,long stable,long interval,Probe probe,Guard guard,Clock clock)throws Exception{
        long end=clock.now()+timeout,since=-1;
        while(true){
            guard.check();long observed=clock.now();
            if(observed>end)return false;
            boolean ready=probe.ready();guard.check();long now=clock.now();
            // A slow read is part of the budget. It must not authorize a late
            // action or count its own duration as a stable foreground period.
            if(now>end)return false;
            if(ready){if(since<0)since=now;if(now-since>=stable)return true;}else since=-1;
            if(now>=end)return false;clock.sleep(Math.min(interval,end-now));
        }
    }
}
