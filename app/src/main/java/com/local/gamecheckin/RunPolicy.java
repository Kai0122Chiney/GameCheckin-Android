package com.local.gamecheckin;
final class RunPolicy {
    enum Failure {GAME,COMMUNITY,STOP}
    static boolean canLeave(String current,String expected){return expected!=null&&expected.equals(current)&&Store.officialPackage(current);}
    static boolean launcher(String pkg){return "app.lawnchair".equals(pkg)||pkg!=null&&pkg.toLowerCase(java.util.Locale.ROOT).contains("launcher");}
    static boolean anchor(String pkg,String expected,String assistant){return pkg!=null&&!pkg.isEmpty()&&(pkg.equals(expected)||pkg.equals(assistant)||launcher(pkg));}
    // This is a system launch-consent surface observed in the supplied vivo video.
    // Never accept a user app or arbitrary permission screen as a launch gate.
    static boolean launchGate(String pkg){return "com.vivo.appfilter".equals(pkg);}
    static Failure failure(Exception error,String current,String expected,String assistant){
        Unavailable u=error instanceof Unavailable?(Unavailable)error:null;
        if(u!=null&&!u.foreground.isEmpty()&&!anchor(u.foreground,expected,assistant)&&!(u.starting&&launchGate(u.foreground)))return Failure.STOP;
        if(anchor(current,expected,assistant))return u!=null&&u.starting?Failure.COMMUNITY:Failure.GAME;
        if(u!=null&&u.starting&&launchGate(current)&&current.equals(u.foreground))return Failure.COMMUNITY;
        return Failure.STOP;
    }
    static String result(boolean cancelled,boolean incomplete){return cancelled?"stopped":incomplete?"incomplete":"finished";}
    static boolean keepOpen(String current,String next,boolean succeeded,boolean cancelled){return succeeded&&!cancelled&&next!=null&&Store.pkg(current).equals(Store.pkg(next));}
}
