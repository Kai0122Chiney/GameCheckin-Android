package com.local.gamecheckin;
import java.util.*;

/** A bounded next-day probe, only after identity and today's receipt are checked. */
final class RewardTarget {
    static Frame.Node card(Frame f,List<Frame.Node> scope,int day)throws Exception{
        List<Frame.Node> labels=new ArrayList<>();for(Frame.Node n:scope)if(f.visible(n)&&n.normalizedText().matches("(?:×?\\d+)?第"+day+"天"))labels.add(n);
        if(labels.size()!=1)throw new Exception("下一天奖励不唯一或尚未显示");
        for(Frame.Node p=labels.get(0);p!=null;p=p.parent){android.graphics.Rect r=p.rect;
            if(r.width()>f.width*.1&&r.width()<f.width*.33&&r.height()>r.width()*.75&&r.height()<r.width()*2.6&&r.left>=0&&r.top>=0&&r.right<=f.width&&r.bottom<=f.height){
                int days=0;for(Frame.Node n:p.descendants()){if(n.normalizedText().matches("(?:×?\\d+)?第\\d+天"))days++;String s=n.normalizedText()+n.normalizedDesc();if(s.contains("已领取")||s.contains("已签到")||s.equals("已领"))throw new Exception("奖励已领取，停止点击");}
                if(days!=1)throw new Exception("奖励卡片包含多个天数");return p;
            }
        }throw new Exception("奖励卡片范围异常或未完整显示");
    }
    static Frame.Node label(Frame.Node card,int day)throws Exception{for(Frame.Node n:card.descendants())if(n.normalizedText().equals("第"+day+"天"))return n;throw new Exception("奖励天数标签不可读");}
    static boolean completedRing(Frame f,Frame.Node card){
        if(f.image==null)return false;android.graphics.Rect r=card.rect;if(r.left<0||r.top<0||r.right>f.width||r.bottom>f.height)return false;
        int hits=0;for(int i=0;i<12;i++){double a=Math.toRadians(15+30*i),c=Math.cos(a),s=Math.sin(a),ring=0;
            for(double radius=.22;radius<=.271;radius+=.01)ring=Math.max(ring,luma(f,r,.5+radius*c,.49+radius*s));
            if(ring>190&&ring-Math.max(luma(f,r,.5+.16*c,.49+.16*s),luma(f,r,.5+.34*c,.49+.34*s))>35)hits++;
        }return hits>=8;
    }
    private static double luma(Frame f,android.graphics.Rect r,double x,double y){int xx=(int)Math.round(r.left+r.width()*x),yy=(int)Math.round(r.top+r.width()*y);if(xx<0||yy<0||xx>=f.width||yy>=f.height)return 0;int p=f.image.getPixel(xx,yy);return (((p>>16)&255)+((p>>8)&255)+(p&255))/3.0;}
    static void endfieldProbe(Frame f,int before,Frame.Node target)throws Exception{
        if(completedRing(f,target))throw new Exception("目标奖励已有领取勾选标记");
        if(before>0&&!completedRing(f,card(f,f.nodes,before)))throw new Exception("累计签到与上一天领取标记不一致");
    }
}
