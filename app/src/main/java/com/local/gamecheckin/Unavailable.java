package com.local.gamecheckin;
final class Unavailable extends Exception {
    final String foreground;final boolean starting;
    Unavailable(String message,String foreground){this(message,foreground,false);}
    private Unavailable(String message,String foreground,boolean starting){super(message+"（当前："+foreground+"）");this.foreground=foreground;this.starting=starting;}
    static Unavailable start(String message,String foreground){return new Unavailable(message,foreground,true);}
    boolean launcher(){return RunPolicy.launcher(foreground);}
}
