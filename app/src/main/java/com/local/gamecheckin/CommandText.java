package com.local.gamecheckin;
/** Whole-command normalization shared by both local OCR engines. */
final class CommandText {
    static String command(String raw){String value=Frame.norm(raw);int left=0,right=value.length();while(left<right&&decoration(value.charAt(left)))left++;while(right>left&&decoration(value.charAt(right-1)))right--;return value.substring(left,right);}
    private static boolean decoration(char c){return "|｜.。·•,，、+＋-－—_[]【】()（）*＊✦✧◇◆\"“”'‘’".indexOf(c)>=0;}
}
