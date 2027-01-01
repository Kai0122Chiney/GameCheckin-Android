package com.local.gamecheckin;
import java.util.*;

/** Bounded recovery of identified native home headers, never of arbitrary pages. */
final class HomeScroll {
    static final int KURO=1,SKLAND=2,MIHOYO=3;
    static final String MI_GAME="com.mihoyo.hyperion:id/mHomeTabItemTvTitle",MI_TOOL="com.mihoyo.hyperion:id/navigatorItemTv";
    final PhoneDevice d;final Waiter.Clock clock;final UiActions actions;
    int moves;long since=-1;Integer previous;boolean settled;
    HomeScroll(PhoneDevice d,Waiter.Clock clock,UiActions actions){this.d=d;this.clock=clock;this.actions=actions;}
    static boolean id(Frame f,String value){return !f.find(null,value,true).isEmpty();}
    static boolean safe(Frame f,String pkg){
        if(!pkg.equals(f.pkg)||f.sensitive()||f.agreement())return false;
        for(Frame.Node n:f.nodes)if(f.visible(n)&&(n.id.endsWith(":id/webViewContainer")||n.id.equals("com.kurogame.kjq:id/drawer_recycler")||n.text.equals("我知道了")||n.text.equals("请选择角色")||n.text.contains("签到成功")||n.text.contains("本月已累计签到")))return false;
        return true;
    }
    static Frame.Node kuroTop(Frame f){List<Frame.Node> found=f.find("回到顶部","com.kurogame.kjq:id/text",true);return found.size()==1?found.get(0):null;}
    static Frame.Node mihoyoTop(Frame f){
        List<Frame.Node> labels=f.find("回顶部","com.mihoyo.hyperion:id/mHomeTabRadioBtnTvName",true);
        if(labels.size()!=1||labels.get(0).rect.top<f.height*.8)return null;
        for(Frame.Node n=labels.get(0);n!=null;n=n.parent)if(n.id.equals("com.mihoyo.hyperion:id/mHomePageRbHome")&&n.clickable)return labels.get(0);
        return null;
    }
    static boolean kuro(Frame f){
        if(!safe(f,"com.kurogame.kjq"))return false;
        List<Frame.Node> icons=f.find(null,"com.kurogame.kjq:id/game_icon",true);
        return icons.size()==1&&icons.get(0).rect.top<f.height*.2&&(kuroTop(f)!=null||id(f,"com.kurogame.kjq:id/recyclerView"));
    }
    static boolean skland(Frame f){
        if(!safe(f,"com.hypergryph.skland")||(!id(f,"com.hypergryph.skland:id/mainChrome")&&!id(f,"com.hypergryph.skland:id/containerPageRoot")))return false;
        List<Frame.Node> boards=f.find("版区",null,true);if(boards.size()!=1||boards.get(0).rect.bottom>f.height*.16)return false;
        // The game's category row becomes pinned directly below the main tabs;
        // the expanded game-icon and tools rows are then above the viewport.
        Set<String> titles=new HashSet<>(Arrays.asList("论坛","官方","攻略","互助","同人"));
        for(Frame.Node anchor:f.find("论坛",null,true))if(anchor.rect.top>boards.get(0).rect.bottom&&anchor.rect.top-boards.get(0).rect.bottom<f.height*.07&&anchor.rect.bottom<f.height*.23){
            Set<String> peers=new HashSet<>();for(Frame.Node n:f.nodes)if(f.visible(n)&&titles.contains(n.text)&&Math.abs(n.rect.bottom-anchor.rect.bottom)<Math.max(anchor.rect.height(),f.height*.01))peers.add(n.text);
            if(peers.size()>=3)return true;
        }return false;
    }
    static boolean mihoyo(Frame f){
        if(!safe(f,"com.mihoyo.hyperion")||!id(f,"com.mihoyo.hyperion:id/mHomeAcRoot"))return false;
        // MiHoYo keeps stale tool bounds in the accessibility tree when the
        // visual header collapses. Its native Home -> Back-to-top state wins.
        if(mihoyoTop(f)!=null)return true;
        if(f.find(null,MI_GAME,true).isEmpty()||!f.find(null,MI_TOOL,true).isEmpty())return false;
        for(Frame.Node n:f.find(null,MI_TOOL,false))if(n.rect.width()>0&&n.rect.left>=0&&n.rect.right<=f.width&&n.rect.bottom<=0)return true;
        List<Frame.Node> tabs=f.find(null,"com.mihoyo.hyperion:id/mTabLayoutTabTvTitle",true);
        for(Frame.Node anchor:tabs)if(anchor.rect.top>=0&&anchor.rect.bottom<f.height*.25){
            Set<String> peers=new HashSet<>();for(Frame.Node n:tabs)if(!n.text.isEmpty()&&Math.abs(n.rect.top-anchor.rect.top)<Math.max(anchor.rect.height()*.7,f.height*.01))peers.add(n.text);
            if(peers.size()>=2)return true;
        }return false;
    }
    static boolean collapsed(Frame f,int surface){return surface==KURO?kuro(f):surface==SKLAND?skland(f):surface==MIHOYO&&mihoyo(f);}
    static int signature(Frame f){
        // Transient content/geometry hash; no post text is logged or persisted.
        int value=1;for(Frame.Node n:f.nodes)if(f.visible(n)&&n.rect.top>f.height*.23&&n.rect.bottom<f.height*.9&&(!n.text.isEmpty()||!n.id.isEmpty()))value=31*value+Objects.hash(n.text,n.id,n.rect.left,n.rect.top,n.rect.right,n.rect.bottom);
        return value;
    }
    boolean restore(Frame f,int surface)throws Exception{
        if(!collapsed(f,surface)){since=-1;previous=null;settled=false;return false;}d.checkpoint();int current=signature(f);
        if(since<0)since=clock.now();
        if(moves>=4||clock.now()-since>=18000)throw new GameFlow.NavigationNotReady("社区首页恢复失败，请手动回到顶部后重试");
        if(previous!=null&&previous==current){
            if(settled)throw new GameFlow.NavigationNotReady("社区首页恢复无响应，请手动回到顶部后重试");
            settled=true;clock.sleep(700);d.checkpoint();return true;
        }
        Frame.Node top=surface==KURO?kuroTop(f):surface==MIHOYO?mihoyoTop(f):null;
        d.service.log("返回社区顶部，恢复签到入口 "+(moves+1)+"/4");
        boolean sent=top!=null?actions.tap(f,top,live->collapsed(live,surface)?surface==KURO?kuroTop(live):mihoyoTop(live):null):pull(f,surface);
        if(sent){moves++;previous=current;settled=false;clock.sleep(450);}else clock.sleep(250);return true;
    }
    private boolean pull(Frame f,int surface)throws Exception{
        // Re-read before a recovery swipe. A popup or a changed native header
        // must not inherit a gesture authorized for the earlier feed page.
        Frame live=d.snapshot("home-scroll-check");if(!collapsed(live,surface))return false;
        d.checkpoint();d.swipe(live.width*.5,live.height*.42,live.width*.5,live.height*.84);return true;
    }
}
