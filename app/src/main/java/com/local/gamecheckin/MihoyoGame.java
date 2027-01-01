package com.local.gamecheckin;
import java.util.regex.Pattern;

/** Explicit official-page identity. Shared navigation never guesses a game from position. */
enum MihoyoGame {
    GENSHIN(Store.GS,"原神","米游社原神每日签到","观测枢","天空岛|世界树","查看全部奖励"),
    ZENLESS(Store.ZZ,"绝区零","【绝区零】每日签到","咖啡馆","新艾利都","VIEW MORE");
    final String key,name,title,boardMarker,expand;final Pattern header,server;
    MihoyoGame(String key,String name,String title,String board,String servers,String expand){this.expand=expand;this.key=key;this.name=name;this.title=title;boardMarker=board;header=Pattern.compile("(.+?)(\\d{1,2})级("+servers+")");server=Pattern.compile("("+servers+")[.·。]\\d{1,2}级");}
    static MihoyoGame of(String key){for(MihoyoGame g:values())if(g.key.equals(key))return g;throw new IllegalArgumentException("Unknown MiHoYo game");}
}
