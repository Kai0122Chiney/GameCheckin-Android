package com.local.gamecheckin;
import java.util.*;
/** Per-run choice from a confirmed current community page; never changes task scope. */
final class RunOrder {
    static final class Switch extends Exception{final String game;Switch(String game){super("优先处理当前游戏");this.game=game;}}
    final Set<String> inspected=new HashSet<>();String requested;String[] remaining=new String[0];
    void configure(String[] games,String requested,boolean roles){this.requested=requested;remaining=roles?new String[0]:games.clone();}
    void inspect(Frame f)throws Switch{
        if(remaining.length<2||requested==null||inspected.contains(Store.pkg(requested))||!Store.pkg(requested).equals(f.pkg)||f.sensitive()||f.agreement())return;
        String current=CommunityPage.current(f);if(current==null)return;inspected.add(Store.pkg(requested));
        if(!current.equals(requested)&&Arrays.asList(remaining).contains(current)&&Store.pkg(current).equals(Store.pkg(requested)))throw new Switch(current);
    }
}
