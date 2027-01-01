package com.local.gamecheckin;
import java.util.*;
/** Visible official-page identity only; feed text and cached adjacent pages are ignored. */
final class CommunityPage {
    static boolean mihoyoMoving(Frame f){
        List<Frame.Node> panels=f.find(null,"com.mihoyo.hyperion:id/mGoldenPart",true);
        if(panels.isEmpty())return false;
        // These are complete game pages, not an independently scrolled tool
        // row. A partly visible neighbour cannot authorize a tool or a swipe.
        if(panels.size()!=1)return true;Frame.Node panel=panels.get(0);
        return Math.abs(panel.rect.left)>2||Math.abs(panel.rect.right-f.width)>2;
    }
    static boolean text(Frame f,String value){return !f.find(value,null,true).isEmpty();}
    static boolean tool(Frame f,String value,String id){List<Frame.Node> found=f.find(value,id,true);return found.size()==1&&found.get(0).rect.top<f.height*.45;}
    static boolean row(Frame f,String a,String b){
        List<Frame.Node> first=f.find(a,null,true),second=f.find(b,null,true);
        return first.size()==1&&second.size()==1&&first.get(0).rect.top<f.height*.45
                &&Math.abs(first.get(0).rect.top-second.get(0).rect.top)<Math.max(first.get(0).rect.height(),second.get(0).rect.height())*.8;
    }
    static String current(Frame f){
        Set<String> found=new HashSet<>();
        if("com.kurogame.kjq".equals(f.pkg)){
            if(text(f,"《战双帕弥什》每日签到")||tool(f,"每日补给","com.kurogame.kjq:id/tv_wiki"))found.add(Store.PGR);
            if(text(f,"《鸣潮》每日签到工具")||tool(f,"签到奖励","com.kurogame.kjq:id/tv_wiki"))found.add(Store.WW);
        }else if("com.mihoyo.hyperion".equals(f.pkg)){
            if(mihoyoMoving(f))return null;
            for(MihoyoGame g:MihoyoGame.values())if(text(f,g.title)||tool(f,g.boardMarker,"com.mihoyo.hyperion:id/mTabLayoutTabTvTitle"))found.add(g.key);
        }else if("com.hypergryph.skland".equals(f.pkg)){
            if(text(f,"《明日方舟：终末地》每日签到工具")||text(f,"每日签到")&&text(f,"游戏数据"))found.add(Store.EF);
            if(text(f,"签到福利")&&(text(f,"工具箱")||text(f,"集成战略")||row(f,"签到福利","卫戍战绩")&&row(f,"签到福利","卫戍攻略"))||text(f,"角色区服：")&&text(f,"本月已累计签到"))found.add(Store.AK);
        }
        return found.size()==1?found.iterator().next():null;
    }
}
