package com.local.gamecheckin;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;

/** Presentation only. Success always comes from the existing official-record checks. */
final class TaskFeedback {
    final String key,title,detail;
    final String[] games,states,reasons;
    final int confirmed;
    final boolean complete,terminal,interrupted,needsAction;

    private TaskFeedback(String key,String title,String detail,String[] games,String[] states,String[] reasons,int confirmed,boolean complete,boolean terminal,boolean interrupted,boolean needsAction){
        this.key=key;this.title=title;this.detail=detail;this.games=games;this.states=states;this.reasons=reasons;this.confirmed=confirmed;this.complete=complete;this.terminal=terminal;this.interrupted=interrupted;this.needsAction=needsAction;
    }
    static String hint(String status,String reason){
        if(status.equals("success"))return "";
        if(reason.contains("补签窗口"))return "请关闭补签窗口后核验今日记录";
        if(status.equals("pending"))return "奖励发放中，稍后核验";
        if(status.equals("submitted"))return "已提交领取，稍后核验";
        if(status.equals("unclaimed"))return "今日尚未领取，可再次签到";
        if(reason.contains("截图角色"))return "角色未能完整核对，请重新读取角色";
        if(reason.contains("截图文字")||reason.contains("截图页面")||reason.contains("截图中的"))return "页面文字未能完整核验，可重试或分享日志";
        if(reason.contains("网页控件"))return "网页控件无法读取，请退出社区后重新打开再试";
        if(reason.contains("已手动停止"))return "已手动停止，可再次签到";
        if(reason.contains("登录"))return "请在官方社区处理登录或验证后重试";
        if(reason.contains("库街区更新提示"))return "请在库街区处理更新提示后重试";
        if(reason.contains("协议")||reason.contains("授权")||reason.contains("弹窗")||reason.contains("需要你处理"))return "请检查屏幕弹窗，处理后继续剩余签到";
          if(reason.contains("首页恢复"))return "首页未能回到顶部，请手动回到顶部后重试";
          if(reason.contains("订阅"))return "未找到首页入口，请检查社区版区订阅后重试";
        if(reason.contains("游戏列表"))return "未找到游戏入口，请检查社区游戏列表后重试";
        if(reason.contains("图标栏"))return "图标栏尚未识别，请检查版区页面后重试";
        if(reason.contains("排序提示"))return "请关闭社区排序提示后重试";
        if(reason.contains("文字识别")||reason.contains("文字候选")||reason.contains("领取记录文字")||reason.contains("无效滑动"))return "页面文字未能识别，可重试或分享日志";
        if(reason.contains("加载")&&reason.contains("超"))return "页面加载超时，请检查网络后重试";
        if(reason.contains("网络")||reason.contains("加载")||reason.contains("网页"))return "页面未能加载，请检查网络后重试";
        if(reason.contains("频道切换")||reason.contains("入口未响应"))return "入口未响应，请检查社区页面后重试";
        if(reason.contains("黑屏")||reason.contains("截图"))return "截图读取失败，请到记录页自检";
        if(reason.contains("角色")||reason.contains("区服"))return "请检查绑定角色和区服";
        if(status.equals("stopped"))return "任务已停止，可再次签到";
        return "页面暂时无法识别，可重试或分享日志";
    }
    static String key(JSONObject task){return task.optString("started_at")+"|"+task.optString("ended_at")+"|"+task.optString("status")+"|"+task.optString("mode");}
    static TaskFeedback read(Context c){
        JSONObject task=Store.lastTask(c);String mode=task.optString("mode"),status=task.optString("status");
        if(!Store.today().equals(task.optString("date"))||(!mode.equals("checkin")&&!mode.equals("verify")))return null;
        JSONArray items=task.optJSONArray("games");ArrayList<String> games=new ArrayList<>(),states=new ArrayList<>(),reasons=new ArrayList<>();int count=0,pending=0;
        if(items!=null)for(int i=0;i<items.length();i++){
            String game=items.optString(i);if(!java.util.Arrays.asList(Store.GAMES).contains(game)||games.contains(game))continue;
            games.add(game);boolean done=Store.done(c,game);if(done)count++;
            JSONObject result=Store.result(c,game);boolean current=Store.today().equals(result.optString("date"))&&Store.identity(c,game).equals(result.optString("identity"));
            String state=current?result.optString("status"):"";
            if(!done&&state.equals("pending")&&Versions.fingerprint(c,game).equals(result.optString("app_version")))pending++;
            states.add(done?"已确认":state.equals("pending")?"发放中":state.equals("submitted")?"待核验":state.equals("failed")?"未完成":state.equals("unclaimed")?"未领取":status.equals("stopped")?"已停止":"待确认");
            reasons.add(done||state.equals("pending")||state.equals("submitted")?"":hint(state,current?result.optString("reason"):task.optString("reason")));
        }
        if(games.isEmpty())return null;
        boolean terminal=status.equals("running")||status.equals("finished")||status.equals("incomplete")||status.equals("stopped");
        boolean complete=(status.equals("finished")||status.equals("incomplete"))&&!games.isEmpty()&&count==games.size();
        String title=complete?(status.equals("incomplete")?"今日签到已完成":mode.equals("verify")?"核验完成":"签到完成"):status.equals("stopped")?"任务已停止":status.equals("running")?"上次任务中断":status.equals("incomplete")?"本次任务未完成":"仍有游戏待确认";
        String detail=count+" / "+games.size()+" 项"+(complete&&status.equals("incomplete")?"今日已确认":"已确认");
        if(complete&&status.equals("incomplete"))detail+=mode.equals("verify")?" · 上次复查未完成，保留今日成功记录":" · 本次流程有异常，今日成功记录已保留";
        boolean awaiting=terminal&&!status.equals("stopped")&&pending>0&&count+pending==games.size();
        if(awaiting){title=mode.equals("verify")?"记录核验结束":"签到已提交";detail+=" · "+pending+" 项奖励发放中";}
        else if(!complete)detail+=" · "+(status.equals("stopped")?"可再次签到":status.equals("running")?"可重新开始":"查看下方游戏状态");
        String reason=task.optString("reason");boolean interrupted=status.equals("running")||status.equals("stopped")&&!reason.isEmpty()&&!reason.equals("已手动停止");
        if(interrupted){title="签到被打断";detail=count+" / "+games.size()+" 项已确认 · "+(status.equals("running")?"上次运行未结束":reason)+"。可再次点击一键签到。";}
        boolean needsAction=TaskContinuation.remaining(c).length>0;
        if(needsAction){title="需要你处理";detail=count+" / "+games.size()+" 项已确认 · 自动操作已暂停。请检查屏幕提示，处理后点击“继续剩余签到”。";}
        return new TaskFeedback(key(task),title,detail,games.toArray(new String[0]),states.toArray(new String[0]),reasons.toArray(new String[0]),count,complete,terminal,interrupted,needsAction);
    }
}
