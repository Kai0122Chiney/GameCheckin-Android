package com.local.gamecheckin;

/** Shared moving-target policy; each community supplies its semantic locator. */
final class UiActions {
    final PhoneDevice d;final Waiter.Clock clock;int moving,reminderDismissals,teenDismissals,kuroUpdateDismissals,adSkips;
    UiActions(PhoneDevice d,Waiter.Clock clock){this.d=d;this.clock=clock;}
    boolean tap(Frame f,Frame.Node n,PhoneDevice.Target resolver)throws Exception{
        if(resolver==null?d.tapStable(f,n):d.tapStable(f,n,resolver)){moving=0;return true;}
        if(++moving>=4)throw new GameFlow.NavigationNotReady("入口仍在移动，请稍后重试");
        d.service.log("等待入口位置稳定");clock.sleep(250);return false;
    }
    boolean tap(Frame f,Frame.Node n)throws Exception{return tap(f,n,null);}
    interface Submission{void save()throws Exception;}
    boolean claim(Frame f,Frame.Node n,PhoneDevice.Target resolver,Submission submission)throws Exception{
        return tap(f,n,live->{Frame.Node current=resolver.locate(live);if(!live.targetStillAt(f,n,current))return null;submission.save();return current;});
    }
    static Frame.Node adSkip(Frame f){
        boolean kuro="com.kurogame.kjq".equals(f.pkg),skland="com.hypergryph.skland".equals(f.pkg),mihoyo="com.mihoyo.hyperion".equals(f.pkg);
        if((!kuro&&!skland&&!mihoyo)||f.sensitive()||f.agreement())return null;
        java.util.List<Frame.Node> found=new java.util.ArrayList<>();
        for(Frame.Node n:f.nodes){
            boolean known=kuro&&(n.id.equals("com.kurogame.kjq:id/skip")||n.id.equals("com.kurogame.kjq:id/jump"))||skland&&n.id.equals("com.hypergryph.skland:id/skipTv")||mihoyo&&n.id.equals("com.mihoyo.hyperion:id/tv_skip");
            boolean splash=kuro&&!f.find(null,"com.kurogame.kjq:id/iv_kuro_splash",true).isEmpty()&&!f.find(null,"com.kurogame.kjq:id/iv_kuro_splash_bottom",true).isEmpty();
            String text=n.normalizedText();if(!text.isEmpty()&&!text.matches("跳过[0-9sS秒()（）]*"))continue;
            if((known||splash&&!text.isEmpty())&&TextControls.inside(f,n)&&n.rect.top<f.height*.3&&n.rect.left>f.width*.5&&n.rect.width()<f.width*.5&&n.rect.height()<f.height*.15)found.add(n);
        }return found.size()==1?found.get(0):null;
    }
    static boolean adEnding(Frame.Node n){
        java.util.regex.Matcher count=java.util.regex.Pattern.compile("\\d+").matcher(n.normalizedText());
        if(!count.find())return false;try{return Integer.parseInt(count.group())<=1;}catch(NumberFormatException invalid){return true;}
    }
    static Frame.Node liveAdSkip(Frame f){Frame.Node n=adSkip(f);return n==null||adEnding(n)?null:n;}
    boolean dismissAd(Frame f)throws Exception{
        Frame.Node skip=adSkip(f);if(skip==null)return false;
        if(adEnding(skip)){d.service.log("等待开屏广告结束");clock.sleep(500);d.checkpoint();return true;}
        if(adSkips>=2)throw new GameFlow.NavigationNotReady("开屏广告未关闭，请手动处理后重试");
        if(tap(f,skip,UiActions::liveAdSkip)){adSkips++;d.service.log("跳过开屏广告");}return true;
    }
    static boolean sklandStartupCountdown(Frame f){
        if(!Store.pkg(Store.AK).equals(f.pkg)||f.sensitive()||f.agreement()
                ||f.find(null,"com.hypergryph.skland:id/action_bar_root",true).size()!=1)return false;
        Frame.Node countdown=null;
        for(Frame.Node node:f.nodes){
            if(!f.visible(node))continue;
            if(!node.normalizedDesc().isEmpty())return false;
            if(node.normalizedText().isEmpty())continue;
            if(countdown!=null||!node.id.isEmpty()||!node.normalizedText().matches("跳过[0-5]"))return false;
            countdown=node;
        }
        if(countdown==null||countdown.parent==null)return false;
        Frame.Node button=countdown.parent,overlay=button.parent;
        return button.id.isEmpty()&&button.clickable&&TextControls.inside(f,button)
                &&button.rect.left>f.width*.8&&button.rect.bottom<f.height*.15
                &&overlay!=null&&overlay.id.isEmpty()&&overlay.rect.width()>=f.width*.95
                &&overlay.rect.height()>=f.height*.95;
    }
    static Frame.Node kuroAdClose(Frame f){
        if(!"com.kurogame.kjq".equals(f.pkg)||f.sensitive()||f.agreement())return null;
        java.util.List<Frame.Node> close=f.find(null,"com.kurogame.kjq:id/close",true);
        if(close.size()!=1||f.find(null,"com.kurogame.kjq:id/rect_main",true).size()!=1||f.find(null,"com.kurogame.kjq:id/image",true).size()!=1||!TextControls.inside(f,close.get(0)))return null;
        return close.get(0);
    }
    static Frame.Node kuroCommunityClose(Frame f){
        if(!"com.kurogame.kjq".equals(f.pkg)||f.sensitive()||f.agreement())return null;
        java.util.List<Frame.Node> success=f.find("签到成功","com.kurogame.kjq:id/iv_success",true),coin=f.find("库洛币","com.kurogame.kjq:id/kuro_tv",true),shop=f.find("逛商城","com.kurogame.kjq:id/rl_shop",true),close=f.find(null,"com.kurogame.kjq:id/bt_close",true),panels=f.find(null,"com.kurogame.kjq:id/cl_alert",true);
        if(success.size()!=1||coin.size()!=1||shop.size()!=1||close.size()!=1||panels.size()!=1)return null;
        Frame.Node button=close.get(0),panel=panels.get(0);java.util.List<Frame.Node> nodes=panel.descendants();
        if(!nodes.contains(success.get(0))||!nodes.contains(coin.get(0))||!nodes.contains(shop.get(0))||!button.clickable||!TextControls.inside(f,button)||button.rect.top<panel.rect.bottom||button.rect.width()>f.width*.15)return null;
        return button;
    }
    private static final String TEEN_BODY="为了更好的保护未成年人的健康成长，监护人可主动选择开启库街区青少年模式。开启后部分功能将受到使用限制。";
    static Frame.Node teenNotice(Frame f){
        if(!"com.kurogame.kjq".equals(f.pkg)||f.sensitive()||f.agreement())return null;
        java.util.List<Frame.Node> title=f.find("青少年模式",null,true),body=f.find(TEEN_BODY,null,true),enable=f.find("开启青少年模式",null,true),ack=f.find("我知道了","com.kurogame.kjq:id/bt_agree",true);
        if(title.size()!=1||body.size()!=1||enable.size()!=1||ack.size()!=1)return null;
        Frame.Node a=ack.get(0);if(!a.clickable||a.rect.left<0||a.rect.right>f.width||a.rect.bottom>f.height||a.rect.top<=enable.get(0).rect.bottom||enable.get(0).rect.top<=body.get(0).rect.bottom||body.get(0).rect.top<=title.get(0).rect.bottom||a.rect.width()<f.width*.5)return null;
        for(Frame.Node scope=a.parent;scope!=null;scope=scope.parent){java.util.List<Frame.Node> children=scope.descendants();if(children.contains(title.get(0))&&children.contains(body.get(0))&&children.contains(enable.get(0)))return a;}
        return null;
    }
    boolean dismissTeen(Frame f)throws Exception{Frame.Node ack=teenNotice(f);if(ack==null)return false;if(teenDismissals>=2)throw new GameFlow.NavigationNotReady("模式提示重复弹出，请手动处理");if(tap(f,ack,UiActions::teenNotice)){teenDismissals++;d.service.log("关闭青少年模式提示，保持原模式设置");clock.sleep(350);}return true;}
    interface Frames{Frame read()throws Exception;}
    private static final String KURO="com.kurogame.kjq:id/";
    static boolean kuroUpdateShown(Frame f){
        if(!"com.kurogame.kjq".equals(f.pkg))return false;
        return !f.find(null,KURO+"btn_nodown",true).isEmpty()||!f.find(null,KURO+"btn_todowan",true).isEmpty()
                ||!f.find(null,KURO+"tv_verName",true).isEmpty()&&!f.find(null,KURO+"tv_context",true).isEmpty();
    }
    static boolean kuroUpdateRemaining(Frame f){
        if(!"com.kurogame.kjq".equals(f.pkg))return false;
        for(String id:new String[]{"btn_nodown","btn_todowan","tv_verName","tv_context"})if(!f.find(null,KURO+id,true).isEmpty())return true;
        return false;
    }
    static Frame.Node kuroUpdateLater(Frame f){
        if(!kuroUpdateShown(f)||f.sensitive()||f.agreement())return null;
        java.util.List<Frame.Node> later=f.find("暂不更新",KURO+"btn_nodown",true),now=f.find("立即更新",KURO+"btn_todowan",true),versions=f.find(null,KURO+"tv_verName",true),bodies=f.find(null,KURO+"tv_context",true);
        if(later.size()!=1||now.size()!=1||versions.size()!=1||bodies.size()!=1)return null;
        // Do not accept a second control with the same official ID but changed text.
        if(f.find(null,KURO+"btn_nodown",true).size()!=1||f.find(null,KURO+"btn_todowan",true).size()!=1)return null;
        Frame.Node a=later.get(0),b=now.get(0),v=versions.get(0),body=bodies.get(0);
        if(!a.clickable||!b.clickable||!a.normalizedText().equals("暂不更新")||!b.normalizedText().equals("立即更新")||!v.normalizedText().matches("\\d{1,4}(?:\\.\\d{1,4}){1,3}")||body.normalizedText().isEmpty())return null;
        if(v.rect.bottom>body.rect.top||body.rect.bottom>Math.min(a.rect.top,b.rect.top)||a.rect.right>b.rect.left||Math.abs(a.rect.top-b.rect.top)>=Math.min(a.rect.height(),b.rect.height())*.3)return null;
        for(Frame.Node scope=a.parent;scope!=null;scope=scope.parent){
            if(scope.rect.width()>f.width*.95||scope.rect.height()>f.height*.75)break;
            java.util.List<Frame.Node> nodes=scope.descendants();if(!nodes.contains(b)||!nodes.contains(v)||!nodes.contains(body))continue;
            if(scope.rect.left<0||scope.rect.top<0||scope.rect.right>f.width||scope.rect.bottom>f.height||scope.rect.width()<f.width*.5||scope.rect.height()<f.height*.15)continue;
            boolean inside=true;for(Frame.Node n:new Frame.Node[]{a,b,v,body})if(n.rect.width()<=0||n.rect.height()<=0||n.rect.left<scope.rect.left||n.rect.right>scope.rect.right||n.rect.top<scope.rect.top||n.rect.bottom>scope.rect.bottom)inside=false;
            if(inside)return a;
        }return null;
    }
    Frame dismissKuroUpdate(Frame f,Frames frames)throws Exception{
        if(!kuroUpdateShown(f))return f;
        if(kuroUpdateDismissals>=2)throw new GameFlow.NavigationNotReady("库街区更新提示反复出现，请手动处理后重试");
        long end=clock.now()+10000;
        for(;;){
            d.checkpoint();if(clock.now()>=end)throw new GameFlow.NavigationNotReady("库街区更新提示关闭超时，请手动处理后重试");
            Frame.Node later=kuroUpdateLater(f);if(later==null)throw new GameFlow.NavigationNotReady("库街区更新提示无法跳过，请手动处理后重试");
            if(tap(f,later,live->clock.now()<end?kuroUpdateLater(live):null))break;
            f=frames.read();d.checkpoint();if(clock.now()>=end)throw new GameFlow.NavigationNotReady("库街区更新提示关闭超时，请手动处理后重试");
            if(!"com.kurogame.kjq".equals(f.pkg)||f.sensitive()||f.agreement())throw new GameFlow.NavigationNotReady("库街区页面已变化，请手动处理后重试");
            if(!kuroUpdateRemaining(f))return f;
        }
        kuroUpdateDismissals++;d.service.log("暂不更新库街区，继续签到");
        for(;;){
            f=frames.read();d.checkpoint();if(clock.now()>=end)throw new GameFlow.NavigationNotReady("库街区更新提示关闭未响应，请手动处理后重试");
            if(!"com.kurogame.kjq".equals(f.pkg)||f.sensitive()||f.agreement())throw new GameFlow.NavigationNotReady("库街区页面已变化，请手动处理后重试");
            if(!kuroUpdateRemaining(f))return f;
            clock.sleep(Math.min(500,end-clock.now()));
        }
    }
    interface RolePage{boolean matches(Frame frame);}
    interface Roles{java.util.List<RoleChoice> read(Frame frame);}
    private static final String REMINDER_BODY="推荐开启签到提醒，开启后，将通过推送提醒您领取每日签到奖励";
    private static final String MIHOYO_REMINDER="开启签到提醒，每日奖励不再错过";
    static boolean reminderShown(Frame f){return !f.find("开启签到提醒",null,true).isEmpty()&&!f.find(REMINDER_BODY,null,true).isEmpty()||!f.find(MIHOYO_REMINDER,null,true).isEmpty();}
    static Frame.Node mihoyoReminderLater(Frame f){
        if(!"com.mihoyo.hyperion".equals(f.pkg))return null;
        java.util.List<Frame.Node> titles=f.find(MIHOYO_REMINDER,null,true),later=f.find("不用了",null,true),now=f.find("开启提醒",null,true);
        if(titles.size()!=1||later.size()!=1||now.size()!=1)return null;
        Frame.Node title=titles.get(0),a=later.get(0),b=now.get(0);
        if(title.rect.bottom>Math.min(a.rect.top,b.rect.top)||a.rect.right>b.rect.left||Math.abs(a.rect.top-b.rect.top)>=Math.min(a.rect.height(),b.rect.height())*.3)return null;
        for(Frame.Node scope=a.parent;scope!=null;scope=scope.parent){
            if(scope.rect.width()>f.width*.9||scope.rect.height()>f.height*.4)break;
            java.util.List<Frame.Node> nodes=scope.descendants();if(!nodes.contains(title)||!nodes.contains(b))continue;
            if(scope.rect.left<0||scope.rect.top<0||scope.rect.right>f.width||scope.rect.bottom>f.height||scope.rect.width()<f.width*.5||scope.rect.height()<f.height*.1)continue;
            boolean inside=true;for(Frame.Node n:new Frame.Node[]{title,a,b})if(n.rect.width()<=0||n.rect.height()<=0||n.rect.left<scope.rect.left||n.rect.right>scope.rect.right||n.rect.top<scope.rect.top||n.rect.bottom>scope.rect.bottom)inside=false;
            if(inside)return a;
        }return null;
    }
    static Frame.Node reminderLater(Frame f){
        if(f.sensitive()||f.agreement())return null;
        if(!f.find(MIHOYO_REMINDER,null,true).isEmpty()){
            if(!f.find("开启签到提醒",null,true).isEmpty()&&!f.find(REMINDER_BODY,null,true).isEmpty())return null;
            return mihoyoReminderLater(f);
        }
        java.util.List<Frame.Node> later=f.find("暂不开启",null,true),now=f.find("立即开启",null,true),titles=f.find("开启签到提醒",null,true),body=f.find(REMINDER_BODY,null,true);
        if(later.size()!=1||now.size()!=1||titles.size()!=1||body.size()!=1)return null;
        Frame.Node a=later.get(0),b=now.get(0),title=titles.get(0),explain=body.get(0);
        for(Frame.Node scope=a.parent;scope!=null;scope=scope.parent){
            if(scope.rect.width()>f.width*.9||scope.rect.height()>f.height*.45)break;
            java.util.List<Frame.Node> nodes=scope.descendants();
            if(nodes.contains(b)&&nodes.contains(title)&&nodes.contains(explain)&&f.visible(scope)&&scope.rect.left>=0&&scope.rect.top>=0&&scope.rect.right<=f.width&&scope.rect.bottom<=f.height&&scope.rect.width()>f.width*.5&&scope.rect.height()>f.height*.1
                    &&title.rect.bottom<=explain.rect.top&&explain.rect.bottom<=Math.min(a.rect.top,b.rect.top)&&a.rect.right<=b.rect.left&&Math.abs(a.rect.top-b.rect.top)<Math.min(a.rect.height(),b.rect.height())*.3)return a;
        }
        return null;
    }
    Frame dismissReminder(Frame f,Frames frames,RolePage context)throws Exception{
        if(!context.matches(f)||!reminderShown(f))return f;
        Frame.Node later=reminderLater(f);if(later==null)throw new GameFlow.NavigationNotReady("签到提醒按钮不明确，请分享日志");
        if(reminderDismissals>=2)throw new GameFlow.NavigationNotReady("签到提醒重复弹出，已停止点击，请分享日志");
        while(true){
            d.checkpoint();if(tap(f,later,live->context.matches(live)?reminderLater(live):null))break;
            f=frames.read();if(!reminderShown(f)||!context.matches(f))return f;later=reminderLater(f);if(later==null)throw new GameFlow.NavigationNotReady("签到提醒按钮结构已变化，请分享日志");
        }
        reminderDismissals++;d.service.log("暂不开启官方签到提醒，继续核验记录");
        for(long end=clock.now()+10000;;){
            f=frames.read();d.checkpoint();if(!reminderShown(f))return f;
            if(!context.matches(f)||clock.now()>=end)throw new GameFlow.NavigationNotReady("签到提醒关闭未响应，已停止点击，请分享日志");
            clock.sleep(500);
        }
    }
    Frame waitRoles(Frame f,Frames frames,RolePage page,Roles roles)throws Exception{
        long end=clock.now()+30000;boolean logged=false;
        for(;;){
            d.checkpoint();if(f.sensitive()||f.agreement())throw new Exception("请手动处理登录、安全验证或官方协议");
            if(!page.matches(f))throw new GameFlow.NavigationNotReady("角色窗口已变化，请稍后重试");
            if(!roles.read(f).isEmpty())return f;
            if(clock.now()>=end)throw new GameFlow.PageNotReady("角色列表持续加载或没有可识别角色，请检查官方社区绑定");
            if(!logged){d.service.log("等待角色列表加载");logged=true;}
            clock.sleep(1000);f=frames.read();
        }
    }
}
