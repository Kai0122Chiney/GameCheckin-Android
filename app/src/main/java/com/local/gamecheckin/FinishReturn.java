package com.local.gamecheckin;

/** After stopping, wait only for an already-open system shade to close. Never resume work. */
final class FinishReturn {
    interface Foreground{String read();}
    interface Safe{boolean unlockedAndSameDay();}
    static String await(String first,String expected,String own,Foreground foreground,Safe safe,Waiter.Clock clock)throws Exception{
        if(!"com.android.systemui".equals(first))return first;
        long end=clock.now()+8000;
        while(safe.unlockedAndSameDay()){
            String shown=foreground.read();
            if(RunPolicy.anchor(shown,expected,own))return shown;
            if(!shown.isEmpty()&&!"com.android.systemui".equals(shown)||clock.now()>=end)return "";
            clock.sleep(250);
        }return "";
    }
}
