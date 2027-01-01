package com.local.gamecheckin;
import java.util.*;

/** Finite horizontal scanning; native trees can clip offscreen rectangles backwards. */
final class MihoyoLane {
    static double end(Frame f,boolean games){double end=f.width;if(games){List<Frame.Node> settings=f.find(null,"com.mihoyo.hyperion:id/mHomeChannelSetting",true);if(settings.size()==1)end=Math.min(end,settings.get(0).rect.left);}return end;}
    static Frame.Node target(Frame f,String text,String id,boolean games){
        List<Frame.Node> nodes=f.find(text,id,false);if(!games)nodes.removeIf(n->!f.visible(n));if(nodes.size()!=1)return null;Frame.Node n=nodes.get(0);
        return f.visible(n)&&n.rect.left>=0&&n.rect.right<=end(f,games)&&n.rect.top>=0&&n.rect.bottom<=f.height&&n.rect.width()>=n.rect.height()*.5?n:null;
    }
    // A narrow clipped label is evidence of direction, never a click target.
    static int edge(Frame f,String text,String id,boolean games){
        List<Frame.Node> found=f.find(text,id,false);if(!games)found.removeIf(n->!f.visible(n));if(found.size()!=1)return 0;Frame.Node n=found.get(0);
        if(!f.visible(n)||n.rect.top<0||n.rect.bottom>f.height||target(f,text,id,games)!=null)return 0;
        double limit=end(f,games),margin=Math.max(4,n.rect.height()*.06);
        if(n.rect.left<limit&&n.rect.right>=limit-margin)return 1;
        if(n.rect.left<=margin&&n.rect.right>0)return -1;
        return 0;
    }
    static Frame.Node promotionClose(Frame f){
        if(!"com.mihoyo.hyperion".equals(f.pkg)||f.sensitive()||f.agreement())return null;
        List<Frame.Node> images=f.find(null,"com.mihoyo.hyperion:id/popupIv",true),closes=f.find(null,"com.mihoyo.hyperion:id/closeIv",true),panels=f.find(null,"com.mihoyo.hyperion:id/popupLayout",true);
        if(images.size()!=1||closes.size()!=1||panels.size()!=1)return null;Frame.Node image=images.get(0),close=closes.get(0);
        if(!close.clickable||!image.clickable||close.rect.top<image.rect.bottom||close.rect.left<image.rect.left||close.rect.right>image.rect.right||close.rect.width()>f.width*.12||close.rect.height()>f.width*.12)return null;
        return panels.get(0).descendants().contains(close)&&panels.get(0).descendants().contains(image)?close:null;
    }
    static final class Scan {
        int moves,turns,stagnant;boolean right=true;String previous="";
        boolean next(Frame f,List<Frame.Node> labels,String text,String id)throws Exception{
            if(moves++>=12)throw new GameFlow.NavigationNotReady("未找到"+text+"，请在米游社显示该入口后重试");
            int edge=edge(f,text,id,id.equals(MihoyoFlow.GAME_TAB));if(edge!=0){right=edge<0;stagnant=0;previous="";return right;}
            if(moves==1){List<Frame.Node> hidden=f.find(text,id,false);if(hidden.size()==1){Frame.Node n=hidden.get(0);if(n.rect.right<=0||n.rect.left<=0&&n.rect.right<=n.rect.left)right=true;else if(n.rect.left>=n.rect.right||n.rect.right>end(f,id.equals(MihoyoFlow.GAME_TAB)))right=false;}}
            StringBuilder state=new StringBuilder();for(Frame.Node n:labels)if(f.visible(n))state.append(n.text).append('@').append(n.rect.left).append(':').append(n.rect.right).append(';');String current=state.toString();
            stagnant=current.equals(previous)?stagnant+1:0;previous=current;
            if(stagnant>=2){if(turns++>=1)throw new GameFlow.NavigationNotReady("未找到"+text+"，已检查模块栏两端");right=!right;stagnant=0;previous="";}
            return right;
        }
    }
}
