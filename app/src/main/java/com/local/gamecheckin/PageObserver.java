package com.local.gamecheckin;
import java.util.*;
/** Common bounded observation: native first, then independent screenshot evidence. */
final class PageObserver {
    interface Frames{Frame read()throws Exception;}
    static final class Restart extends Exception{}
    static final class BlankScreenshot extends GameFlow.NavigationNotReady{
        BlankScreenshot(){this("系统截图为黑屏，无法读取页面文字");}
        BlankScreenshot(String message){super(message);}
    }
    static final class VisualPage extends Exception{final Frame frame;final PageEvidence evidence;final boolean handoff;VisualPage(Frame f,PageEvidence e){this(f,e,true);}VisualPage(Frame f,PageEvidence e,boolean handoff){frame=f;evidence=e;this.handoff=handoff;}}
    final PhoneDevice d;final String game;final Waiter.Clock clock;final long deadline;boolean known;int restarts,resets;
    PageObserver(PhoneDevice d,String game,Waiter.Clock c,long deadline){this.d=d;this.game=game;clock=c;this.deadline=deadline;}
    static boolean emptyWeb(Frame f,boolean known){
        if(f.pkg==null||!Store.officialPackage(f.pkg)||f.sensitive()||f.agreement())return false;boolean wrapper=false;
        for(Frame.Node n:f.nodes)if(f.visible(n)&&(n.id.equals("com.kurogame.kjq:id/webView")||n.id.equals("com.mihoyo.hyperion:id/webViewContainer")||n.id.equals("com.hypergryph.skland:id/webView"))&&n.rect.width()>f.width*.5&&n.rect.height()>f.height*.4)wrapper=true;
        if(!wrapper)return false;
        for(Frame.Node n:f.nodes)if(f.visible(n)&&(!n.text.isEmpty()||!n.desc.isEmpty())){String s=n.normalizedText();if(!n.desc.isEmpty()||!Arrays.asList("签到奖励","每日补给","每日签到",PageEvidence.title(Store.WW),PageEvidence.title(Store.PGR),PageEvidence.title(Store.EF),PageEvidence.title(Store.GS),PageEvidence.title(Store.ZZ)).contains(s))return false;}
        return true;
    }
    long acquired(Frame f){return f.observedAt>=0?f.observedAt:clock.now();}
    Frame ready(Frame first,Frames frames)throws Exception{
        Frame f=first;long waiting=-1,nextLog=0,nextScan=0;boolean reportedBlank=false;
        for(;;){
            d.checkpoint();long now=clock.now(),observed=acquired(f);if(now>deadline)throw new GameFlow.NavigationNotReady("本游戏检查超时，请稍后重试");String current=CommunityPage.current(f);if(game.equals(current))known=true;
            boolean empty=emptyWeb(f,known);if(waiting<0&&!empty)return f;if(waiting<0){waiting=observed;nextLog=now;nextScan=now;}
            // Classification uses acquisition time. Disk encoding cannot turn
            // an in-budget ready observation into a network timeout.
            if(!empty&&observed-waiting<=60000&&now<=deadline)return f;
            if(observed-waiting>=60000||empty&&now-waiting>=60000||now>=deadline){
                if(known&&restarts==0&&now<deadline){d.service.log("网页控件未就绪，重新打开社区一次");d.reopenCommunity(game);d.checkpoint();restarts++;throw new Restart();}
                throw new GameFlow.NavigationNotReady("网页控件仍无法读取，请退出社区后重新打开再试");
            }
            if(resets<=restarts){d.refreshAccessibility();d.checkpoint();resets++;}
            if(now>=nextScan){
                PageEvidence evidence=null;
                try{evidence=d.screenEvidence(f,game,known);}
                catch(BlankScreenshot blank){
                    if(!reportedBlank){d.service.log("截图暂不可读，继续等待官方网页控件");reportedBlank=true;}
                }
                d.checkpoint();if(evidence!=null){if(evidence.state==PageEvidence.State.BLOCKED)throw new GameFlow.NavigationNotReady("页面出现登录、安全验证或授权，请手动处理后继续");if(evidence.gameProven){known=true;if(evidence.state!=PageEvidence.State.UNKNOWN)throw new VisualPage(f,evidence);}}
                nextScan=clock.now()+8000;
            }
            if(clock.now()>=deadline)throw new GameFlow.NavigationNotReady("本游戏检查超时，请稍后重试");
            if(now>=nextLog){d.service.log(Store.label(game)+"：等待网页控件就绪");nextLog=now+12000;}
            long remaining=60000-(clock.now()-waiting);if(remaining>0){if(clock==Waiter.REAL)d.awaitPageChange(Math.min(1000,remaining));else clock.sleep(Math.min(1000,remaining));}d.checkpoint();f=frames.read();
        }
    }
}
