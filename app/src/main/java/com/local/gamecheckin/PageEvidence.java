package com.local.gamecheckin;
import android.graphics.Rect;
import java.util.*;import java.util.regex.*;
/** Typed screenshot evidence. Never inserted into the accessibility hierarchy. */
final class PageEvidence {
    enum State{SIGNIN,ROLE,RECEIPT,SUCCESS,UNKNOWN,BLOCKED}
    final String game;final List<ScreenText> words;final State state;final int width,height;final boolean gameProven;
    PageEvidence(String game,List<ScreenText> words,int width,int height,boolean known){this.game=game;this.words=Collections.unmodifiableList(new ArrayList<>(words));this.width=width;this.height=height;
        ScreenText heading=unique(title(game));boolean title=heading!=null&&heading.bounds.top<height*.22,wrong=false;for(String key:Store.GAMES)if(!key.equals(game)&&has(title(key)))wrong=true;
        gameProven=!wrong&&(title||game.equals(Store.AK)&&known&&contains("角色区服：")&&contains("本月已累计签到"));
        if(blocked())state=State.BLOCKED;else if(!gameProven)state=State.UNKNOWN;
        else if(has("请选择角色")||has("选择角色"))state=State.ROLE;
        else if(has("领取记录")&&(contains("游戏内邮件")||contains("奖励会有一定延迟")||has("暂无领取记录")||contains("还没有任何奖品")||has("奖励发放状态")||contains("奖励内容发放状态")))state=State.RECEIPT;
        else if(has("签到成功")||has("领取成功"))state=State.SUCCESS;
        else if(contains("月累计签到")||contains("月已累计签到")||contains("本月已累计签到"))state=State.SIGNIN;else state=State.UNKNOWN;
    }
    static String title(String game){if(game.equals(Store.WW))return "《鸣潮》每日签到工具";if(game.equals(Store.PGR))return "《战双帕弥什》每日签到";if(game.equals(Store.EF))return "《明日方舟：终末地》每日签到工具";if(game.equals(Store.GS))return "米游社原神每日签到";if(game.equals(Store.ZZ))return "【绝区零】每日签到";return "明日方舟每日签到";}
    boolean has(String value){return exact(value).size()==1;}
    List<ScreenText> exact(String value){List<ScreenText> out=new ArrayList<>();String key=CommandText.command(value);for(ScreenText t:words)if(t.confidence>=.95&&CommandText.command(t.text).equals(key))out.add(t);return out;}
    boolean contains(String value){String key=Frame.norm(value);for(ScreenText t:words)if(t.confidence>=.95&&t.text.contains(key))return true;return false;}
    boolean blocked(){for(String s:Arrays.asList("手机号登录","验证码登录","请输入手机号","请输入验证码","安全验证","滑动验证","同意并继续","开启权限","允许访问","隐私政策","立即更新","暂不更新","开启提醒","暂不开启","青少年模式","温馨提示","版本更新"))if(contains(s))return true;
        if(!gameProven||!has("请选择角色")&&!has("选择角色"))for(String s:Arrays.asList("确定","确认","取消","允许","同意","继续"))if(has(s))return true;return false;}
    ScreenText unique(String value){List<ScreenText> found=exact(value);return found.size()==1?found.get(0):null;}
    String describe(){switch(state){case SIGNIN:return "签到页";case ROLE:return "角色列表";case RECEIPT:return "领取记录";case SUCCESS:return "成功提示";case BLOCKED:return "需要手动处理";default:return "页面尚未就绪";}}
    boolean identity(String role,String server,String uid){
        if(!gameProven||role==null||role.isEmpty())return false;int names=0;boolean region=server==null||server.isEmpty()||Store.kuro(game)&&server.equals(Store.label(game)),identifier=uid==null||uid.isEmpty();
        for(ScreenText t:words)if(t.confidence>=.98&&t.bounds.top<height*.34){
            if(t.text.equals(Frame.norm(role))||Store.mihoyo(game)&&t.text.matches(Pattern.quote(Frame.norm(role))+"\\d{1,2}级"+Pattern.quote(Frame.norm(server))))names++;
            if(!region&&(t.text.equals(Frame.norm(server))||t.text.equals("角色区服："+Frame.norm(server))||Store.mihoyo(game)&&t.text.matches(".*\\d{1,2}级"+Pattern.quote(Frame.norm(server)))))region=true;
            if(!identifier&&(t.text.equals("UID"+uid)||t.text.equals("玩家UID："+uid)))identifier=true;
        }return names==1&&region&&identifier;
    }
    int count(String date)throws Exception{
        Integer count=null;int month=java.time.LocalDate.parse(date).getMonthValue();
        for(ScreenText t:words)if(t.confidence>=.98){Matcher a=Pattern.compile("(\\d{1,2})月(?:已)?累计签到(\\d{1,2})天").matcher(t.text),b=Pattern.compile("本月已累计签到(\\d{1,2})天").matcher(t.text);int n;
            if(a.matches()){if(Integer.parseInt(a.group(1))!=month)throw new Exception("签到页月份不符");n=Integer.parseInt(a.group(2));}else if(b.matches())n=Integer.parseInt(b.group(1));else continue;
            if(count!=null)throw new Exception("累计签到不唯一");count=RewardDay.count(date,n);
        }if(count==null)throw new Exception("截图累计天数不可读");return count;
    }
    // SKLand lists dates and categories as siblings, not nested rows.
    static final class AkRows {
        private final List<Rect> daily=new ArrayList<>(),events=new ArrayList<>();
        void add(String text,Rect box){
            if(text.equals("日常"))daily.add(box);
            if(text.equals("活动"))events.add(box);
        }
        private int aligned(List<Rect> labels,Rect date){
            int matches=0;
            for(Rect label:labels)if(label.right<=date.left&&date.height()>0&&label.height()>0
                    &&Math.abs(label.top+label.bottom-date.top-date.bottom)<Math.min(label.height(),date.height()))matches++;
            return matches;
        }
        boolean confirms(Rect date){
            if(daily.isEmpty()&&events.isEmpty())return true; // legacy receipt
            return aligned(daily,date)==1&&aligned(events,date)==0;
        }
    }
    String receipt(String date)throws Exception{
        if(state!=State.RECEIPT)throw new Exception("截图领取记录未确认");boolean today=false,dated=false,empty=contains("暂无")||contains("还没有任何奖品");String status="";
        AkRows ak=Store.AK.equals(game)?new AkRows():null;
        if(ak!=null)for(ScreenText word:words)if(word.text.equals("日常")||word.text.equals("活动")){
            if(word.confidence<.98)throw new Exception("签到类型置信不足");
            ak.add(word.text,word.bounds);
        }
        for(ScreenText t:words){boolean dateLike=t.text.matches(".*[0-9OoIl]{4}[-/—－.][0-9OoIl]{1,2}[-/—－.][0-9OoIl]{1,2}.*");if(dateLike&&t.confidence<.98)throw new Exception("记录日期置信不足");if(t.confidence<.98)continue;String value=t.text.replaceFirst("^(\\d{4}[-/]\\d{2}[-/]\\d{2})(\\d{2}:)","$1 $2");String day=ReceiptDate.day(value,Store.mihoyo(game));if(day==null){if(dateLike)throw new Exception("记录日期不完整");continue;}dated=true;if(day.compareTo(date)>0)throw new Exception("领取记录出现未来日期");if(!day.equals(date))continue;if(Store.kuro(game)&&value.length()!=19)throw new Exception("库街区今日记录缺少有效发放时间");today=true;
            if(ak!=null){if(ak.confirms(t.bounds))status="success";continue;}
            if(!Store.kuro(game))return "success";
            ScreenText matched=null;for(ScreenText s:words)if(s.confidence>=.98&&Arrays.asList("已发放","发送中","待发放").contains(s.text)&&Math.abs(s.bounds.top+s.bounds.bottom-t.bounds.top-t.bounds.bottom)<Math.max(t.bounds.height(),s.bounds.height())*1.6){if(matched!=null)throw new Exception("记录状态不唯一");matched=s;}
            if(matched==null)throw new Exception("今日记录状态不可读");String next=matched.text.equals("已发放")?"success":"pending";if(!status.isEmpty()&&!status.equals(next))throw new Exception("今日记录状态矛盾");status=next;
        }if(today&&!status.isEmpty())return status;
        if(ak!=null&&today)throw new Exception("未确认今日日常奖励记录");
        if(empty||dated&&!today)return "unclaimed";throw new Exception("官方记录内容尚未确认");
    }
}
