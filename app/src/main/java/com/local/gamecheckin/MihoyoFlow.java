package com.local.gamecheckin;
import java.util.*;
import java.util.regex.*;
import android.graphics.Rect;

/** Shared MiHoYo navigation, identity, official-record and single-submit workflow. */
final class MihoyoFlow {
    static final String TITLE="米游社原神每日签到";
    static final String GAME_TAB="com.mihoyo.hyperion:id/mHomeTabItemTvTitle",TOOL="com.mihoyo.hyperion:id/navigatorItemTv";
    static final Pattern HEADER=Pattern.compile("(.+?)(\\d{1,2})级(天空岛|世界树)");
    static final Pattern ROLE_UID=Pattern.compile("UID\\s*([0-9]{5,})"),ROLE_SERVER=Pattern.compile("(天空岛|世界树)[.·。]\\d{1,2}级");
    final PhoneDevice d;final boolean verifyOnly,discoverOnly,previousConfirmed;final String role,game;final MihoyoGame profile;final Waiter.Clock clock;final UiActions actions;final HomeScroll homeScroll;final long deadline;final PageObserver observer;
    boolean identityChecked,submitted;int backs,communityResets;
    MihoyoFlow(PhoneDevice d,boolean verify,boolean discover){this(d,Store.GS,verify,discover,Waiter.REAL);}
    MihoyoFlow(PhoneDevice d,boolean verify,boolean discover,Waiter.Clock clock){this(d,Store.GS,verify,discover,clock);}
    MihoyoFlow(PhoneDevice d,String game,boolean verify,boolean discover){this(d,game,verify,discover,Waiter.REAL);}
    MihoyoFlow(PhoneDevice d,String game,boolean verify,boolean discover,Waiter.Clock clock){this.d=d;this.game=game;profile=MihoyoGame.of(game);verifyOnly=verify;discoverOnly=discover;this.clock=clock;actions=new UiActions(d,clock);homeScroll=new HomeScroll(d,clock,actions);role=d.roles.get(game);submitted=d.wasSubmitted(game);previousConfirmed=d.wasConfirmed(game);deadline=clock.now()+240000;observer=new PageObserver(d,game,clock,deadline);}
    void log(String s){d.service.log(profile.name+"："+s);}
    Frame rawFrame(String tag)throws Exception{d.checkpoint();if(clock.now()>deadline)throw new GameFlow.PageNotReady("米游社页面检查超时，请稍后重试");Frame f=d.snapshot(game+"-"+tag);if(f.sensitive()||f.agreement())throw new Exception("请手动处理登录、安全验证或官方协议后重试");return f;}
    Frame frame(String tag)throws Exception{Frame f=actions.dismissReminder(rawFrame(tag),()->rawFrame("prompt-closed"),live->monthly(live,profile));return observer.ready(f,()->{if(clock.now()>deadline)throw new GameFlow.PageNotReady("米游社页面检查超时");return actions.dismissReminder(d.observe(game+"-web-controls"),()->rawFrame("prompt-closed"),live->monthly(live,profile));});}
    static boolean record(Frame f,MihoyoGame profile){return f.has(profile.title)&&f.find("领取记录",null,true).size()==1;}
    static Frame.Node header(Frame f,MihoyoGame profile){List<Frame.Node> found=new ArrayList<>();for(Frame.Node n:f.nodes)if(f.visible(n)&&profile.header.matcher(Frame.norm(n.text)).matches())found.add(n);return found.size()==1?found.get(0):null;}
    static boolean monthly(Frame f,MihoyoGame profile){return f.has(profile.title)&&header(f,profile)!=null&&f.has("月已累计签到")&&!f.has("请选择角色")&&!record(f,profile)&&!f.has("签到成功");}
    static List<RoleChoice> roles(Frame f,MihoyoGame profile){
        LinkedHashMap<String,RoleChoice> out=new LinkedHashMap<>();if(!f.has(profile.title)||!f.has("请选择角色"))return new ArrayList<>();
        for(Frame.Node marker:f.nodes){Matcher m=ROLE_UID.matcher(marker.text);if(!f.visible(marker)||!m.matches())continue;
            for(Frame.Node row=marker.parent;row!=null;row=row.parent){List<String> names=new ArrayList<>();String server="";int uids=0;
                for(Frame.Node n:row.descendants()){String value=n.text;if(ROLE_UID.matcher(value).matches())uids++;else if(profile.server.matcher(value).matches())server=profile.server.matcher(value).replaceAll("$1");else if(!value.isEmpty()&&!value.equals("请选择角色")&&!value.equals("绑定其他角色"))names.add(value);}
                if(uids==1&&!server.isEmpty()&&names.size()==1&&f.visible(row)&&row.rect.width()<f.width*.95&&row.rect.height()<f.height*.3){RoleChoice r=new RoleChoice(names.get(0),server,m.group(1),row);out.put(r.key(),r);break;}
                if(uids>1)break;
            }
        }return new ArrayList<>(out.values());
    }
    static Frame.Node control(Frame f,boolean receipt,MihoyoGame profile)throws Exception{
        Frame.Node name=header(f,profile);if(name==null)throw new Exception("米游社角色标签不可读");List<Frame.Node> candidates=new ArrayList<>();double h=name.rect.height();
        // Some Android 16 WebViews report every page element as non-clickable.
        // Restrict fallback targets to this confirmed game's header geometry.
        for(Frame.Node n:f.nodes)if(onScreen(f,n)&&n.rect.height()>=h*.4&&n.rect.height()<=h*1.4&&n.rect.width()>=h*.4&&n.rect.width()<=h*1.4&&Math.abs(n.rect.top+n.rect.bottom-name.rect.top-name.rect.bottom)<h*.6){
            if(receipt?n.rect.left>f.width*.72:n.text.isEmpty()&&n.desc.isEmpty()&&n.rect.left>=name.rect.right&&n.rect.left-name.rect.right<h*.8)candidates.add(n);
        }
        candidates.sort(Comparator.comparingInt(n->n.rect.left));if(candidates.size()!=(receipt?2:1))throw new Exception(receipt?"领取记录入口结构已变化":"角色切换入口结构已变化");return candidates.get(0);
    }
    static boolean onScreen(Frame f,Frame.Node n){return f.visible(n)&&n.rect.left>=0&&n.rect.top>=0&&n.rect.right<=f.width&&n.rect.bottom<=f.height;}
    void verifyHeader(Frame f)throws Exception{Frame.Node n=header(f,profile);if(n==null&&identityChecked&&f.has(profile.title)&&f.has("月已累计签到")&&!f.has("请选择角色")){for(Frame.Node item:f.nodes)if(profile.header.matcher(Frame.norm(item.text)).matches()){Matcher known=profile.header.matcher(Frame.norm(item.text));known.matches();if(!known.group(1).equals(Frame.norm(role))||!known.group(3).equals(d.bindingServer(game)))throw new Exception("页面角色已变化，请重新读取角色");}return;}Matcher m=n==null?null:profile.header.matcher(Frame.norm(n.text));if(!identityChecked||m==null||!m.matches()||!m.group(1).equals(Frame.norm(role))||!m.group(3).equals(d.bindingServer(game)))throw new Exception("米游社页面角色与绑定不符，请重新读取角色");}
    static int count(Frame f,String date,MihoyoGame profile)throws Exception{
        List<Frame.Node> labels=new ArrayList<>();Pattern combined=Pattern.compile("(\\d{1,2})月已累计签到(\\d{1,2})天");
        for(Frame.Node n:f.nodes)if(f.visible(n)&&(n.normalizedText().matches("\\d{1,2}月已累计签到")||combined.matcher(n.normalizedText()).matches()))labels.add(n);
        if(labels.size()!=1)throw new Exception("累计签到尚未加载");Frame.Node label=labels.get(0);String text=label.normalizedText();Matcher joined=combined.matcher(text);int month=Integer.parseInt(text.substring(0,text.indexOf('月')));
        if(month!=java.time.LocalDate.parse(date).getMonthValue())throw new Exception("签到页月份不符");
        if(joined.matches())return RewardDay.count(date,Integer.parseInt(joined.group(2)));
        List<Frame.Node> digits=new ArrayList<>();for(Frame.Node n:f.nodes)if(f.visible(n)&&n.text.matches("\\d{1,2}")&&n.rect.left>=label.rect.right-2&&n.rect.left-label.rect.right<label.rect.height()*2&&Math.abs(n.rect.top+n.rect.bottom-label.rect.top-label.rect.bottom)<label.rect.height()*.7)digits.add(n);
        if(digits.size()!=1)throw new Exception("累计天数不可读");return RewardDay.count(date,Integer.parseInt(digits.get(0).text));
    }
    static boolean readRecord(Frame f,String date,MihoyoGame profile)throws Exception{
        if(!record(f,profile))throw new GameFlow.PageNotReady("领取记录未打开");List<String> dates=new ArrayList<>();Frame.Node scope=null;boolean empty=false;
        for(Frame.Node candidate=f.find("领取记录",null,true).get(0).parent;candidate!=null;candidate=candidate.parent){boolean context=false,blank=false;for(Frame.Node n:candidate.descendants())if(f.visible(n)){if(n.text.contains("奖励发放会有一定延迟")&&n.text.contains("游戏内邮件"))context=true;if(n.text.contains("还没有任何奖品"))blank=true;}if(context||blank){scope=candidate;empty=blank;break;}}
        if(scope==null)throw new GameFlow.PageNotReady("官方领取记录内容仍未加载");
        for(Frame.Node n:scope.descendants())if(f.visible(n)){String day=ReceiptDate.day(n.text,true);if(day!=null)dates.add(day);}
        if(dates.isEmpty()){if(empty)return false;throw new GameFlow.PageNotReady("领取记录日期仍未加载或格式已变化");}
        for(String value:dates){if(value.compareTo(date)>0)throw new Exception("领取记录出现未来日期");}
        return dates.contains(date);
    }
    Frame waitRecord()throws Exception{
        int reminders=actions.reminderDismissals;boolean reopened=false;
        for(long end=clock.now()+35000;clock.now()<end;){Frame f=frame("record");
            if(clock.now()>=end)break;
            if(actions.reminderDismissals>reminders&&monthly(f,profile)){
                if(actions.reminderDismissals>reminders+1)throw new GameFlow.NavigationNotReady("签到提醒反复遮挡领取记录，请稍后重试");
                if(!reopened){verifyHeader(f);log("提醒已关闭，重新打开领取记录");if(requestRecord(f,end))reopened=true;else continue;}
            }
            try{readRecord(f,d.date,profile);return f;}catch(GameFlow.PageNotReady loading){clock.sleep(1400);}
        }throw new GameFlow.PageNotReady("领取记录加载超时");
    }
    boolean requestRecord(Frame f)throws Exception{return requestRecord(f,Long.MAX_VALUE);}
    boolean requestRecord(Frame f,long until)throws Exception{
        verifyHeader(f);final String expected=header(f,profile).normalizedText();
        return actions.tap(f,control(f,true,profile),live->clock.now()<until&&monthly(live,profile)&&!UiActions.reminderShown(live)&&header(live,profile).normalizedText().equals(expected)?control(live,true,profile):null);
    }
    Frame openRecord(Frame f)throws Exception{
        if(header(f,profile)==null)f=navigate();verifyHeader(f);log("查询今日记录");
        while(true){if(requestRecord(f))return waitRecord();f=navigate();verifyHeader(f);}
    }
    static String laneState(List<Frame.Node> labels){StringBuilder s=new StringBuilder();for(Frame.Node n:labels)s.append(n.text).append('@').append(n.rect.left).append(':').append(n.rect.right).append(';');return s.toString();}
    void scrollLane(Frame f,List<Frame.Node> labels,boolean right,boolean games)throws Exception{
        if(CommunityPage.mihoyoMoving(f))throw new GameFlow.NavigationNotReady("游戏频道仍在切换，请稍后重试");
        List<Frame.Node> shown=new ArrayList<>();for(Frame.Node n:labels)if(f.visible(n)&&n.rect.height()>0)shown.add(n);if(shown.isEmpty())throw new Exception("模块栏尚未加载");
        double top=shown.get(0).rect.top,bottom=shown.get(0).rect.bottom;for(Frame.Node n:shown)if(Math.abs(n.rect.top-top)>shown.get(0).rect.height())throw new Exception("模块栏结构不明确，停止滑动");
        double end=f.width*.93;if(games){List<Frame.Node> settings=f.find(null,"com.mihoyo.hyperion:id/mHomeChannelSetting",true);if(settings.size()==1)end=Math.min(end,settings.get(0).rect.left-f.width*.02);}
        double start=f.width*.08,y=(top+bottom)/2;if(end-start<f.width*.25)throw new Exception("模块栏可滑动范围不足");
        boolean partial=MihoyoLane.edge(f,games?profile.name:"签到福利",games?GAME_TAB:TOOL,games)!=0;
        double travel=partial?Math.min(f.width*.16,(end-start)*.35):end-start;
        if(partial)log("微调入口位置");d.swipe(right?start:end,y,right?start+travel:end-travel,y);
    }
    Frame.Node successClose(Frame f){
        if(!f.has(profile.title))return null;List<Frame.Node> titles=new ArrayList<>();for(Frame.Node n:f.nodes)if(f.visible(n)&&n.normalizedText().matches("(?:今日)?签到成功[！!]?"))titles.add(n);
        List<Frame.Node> bodies=f.find("奖励将通过邮件发放",null,true);if(titles.size()!=1||bodies.size()!=1)return null;
        Frame.Node title=titles.get(0),body=bodies.get(0);if(body.rect.top<title.rect.bottom)return null;
        List<Frame.Node> closes=new ArrayList<>();for(Frame.Node n:f.nodes)if(onScreen(f,n)&&n.children.isEmpty()&&n.text.isEmpty()&&n.desc.isEmpty()&&n.rect.width()>f.width*.03&&n.rect.width()<f.width*.1&&n.rect.height()>f.width*.03&&n.rect.height()<f.width*.1&&Math.abs(n.rect.width()-n.rect.height())<f.width*.02&&Math.abs((n.rect.left+n.rect.right)/2f-f.width/2f)<f.width*.06&&n.rect.top>body.rect.bottom&&n.rect.bottom<f.height*.85)closes.add(n);
        if(closes.size()!=1)return null;for(Frame.Node scope=title.parent;scope!=null;scope=scope.parent){List<Frame.Node> nodes=scope.descendants();if(nodes.contains(body)&&nodes.contains(closes.get(0)))return closes.get(0);}return null;
    }
    void closeDialog(Frame f,String title)throws Exception{
        if(title.equals("签到成功")){Frame.Node close=successClose(f);if(close!=null){log("关闭成功提示");actions.tap(f,close,this::successClose);return;}}
        List<Frame.Node> labels=f.find(title,null,true);if(labels.size()!=1){d.back();return;}Frame.Node marker=labels.get(0);
        for(Frame.Node scope=marker.parent;scope!=null;scope=scope.parent){if(scope.rect.width()>f.width*.95||scope.rect.height()>f.height*.9)break;List<Frame.Node> closes=new ArrayList<>();for(Frame.Node n:scope.descendants())if(onScreen(f,n)&&n.children.isEmpty()&&n.text.isEmpty()&&n.desc.isEmpty()&&n.rect.width()>f.width*.02&&n.rect.width()<f.width*.1&&n.rect.height()>f.width*.02&&n.rect.height()<f.width*.1)closes.add(n);if(closes.size()==1){d.tap(f,closes.get(0));return;}}
        log("返回并重新定位签到页");d.back();
    }
    static boolean gameBoard(Frame f,MihoyoGame profile){
        return !CommunityPage.mihoyoMoving(f)&&f.find(profile.name,GAME_TAB,true).size()==1&&f.find(profile.boardMarker,"com.mihoyo.hyperion:id/mTabLayoutTabTvTitle",true).size()==1;
    }
    static boolean gameContext(Frame f,MihoyoGame profile){
        if(CommunityPage.mihoyoMoving(f))return false;
        if(gameBoard(f,profile))return true;for(MihoyoGame other:MihoyoGame.values())if(other!=profile&&gameBoard(f,other))return false;
        Frame.Node tab=MihoyoLane.target(f,profile.name,GAME_TAB,true);return tab!=null&&selectedTab(tab);
    }
    static boolean selectedTab(Frame.Node tab){
        for(Frame.Node n=tab;n!=null;n=n.parent){if(n.selected)return true;if(n!=tab&&n.children.size()>2)break;}
        return false;
    }
    static boolean scrolledHeader(Frame f,MihoyoGame profile){
        // A placeholder or offscreen horizontal animation is not a scroll.
        boolean known=false;for(Frame.Node n:f.nodes)if(profile.header.matcher(Frame.norm(n.text)).matches()){
            known=true;if(n.rect.left>=0&&n.rect.right<=f.width&&n.rect.bottom<=0)return true;
        }
        if(known||f.has("请在此绑定"))return false;
        for(Frame.Node n:f.nodes)if(f.visible(n)&&n.normalizedText().matches("\\d{1,2}月已累计签到(?:\\d{1,2}天)?")&&n.rect.top<f.height*.19)return true;
        return false;
    }
    void recoverPage()throws Exception{
        d.checkpoint();
        if(backs<3){backs++;log("返回定位签到入口 "+backs+"/3");d.back();return;}
        if(communityResets++==0){log("重新打开社区首页");d.reopenCommunity(game);return;}
        throw new GameFlow.NavigationNotReady("米游社入口恢复未完成，请稍后重试");
    }
    static boolean loadingWeb(Frame f,MihoyoGame profile){
        if(f.find(null,"com.mihoyo.hyperion:id/webViewContainer",true).isEmpty())return false;
        for(Frame.Node n:f.nodes)if(f.visible(n)){
            String text=Frame.norm(n.text),desc=Frame.norm(n.desc);
            if(!desc.isEmpty()||!text.isEmpty()&&!text.equals(profile.title)&&!text.equals("加载中")&&!text.equals("正在加载")&&!text.equals("网络连接错误"))return false;
        }
        return true;
    }
    static boolean loadingHome(Frame f){
        for(Frame.Node n:f.nodes)if(f.visible(n)&&(n.id.equals("com.mihoyo.hyperion:id/mCommonPageStatusViewLoading")||n.id.equals("com.mihoyo.hyperion:id/mGlobalLoadingPbLoading")))return true;
        return false;
    }
    static boolean networkError(Frame f){
        if(f.find(null,"com.mihoyo.hyperion:id/webViewContainer",true).isEmpty()||!f.has("网页无法打开"))return false;
        for(Frame.Node n:f.nodes)if(f.visible(n)&&n.text.startsWith("net::ERR_"))return true;return false;
    }
    List<Frame.Node> toolScope(Frame f){List<Frame.Node> out=new ArrayList<>();for(Frame.Node n:f.find(null,TOOL,true))if(TextControls.inside(f,n)&&n.rect.width()>f.width*.035&&n.rect.height()>f.height*.008&&n.rect.top<f.height*.5)out.add(n);return out;}
    Frame.Node checkinTool(Frame f)throws Exception{
        Frame.Node nativeEntry=MihoyoLane.target(f,"签到福利",TOOL,false);if(nativeEntry!=null)return nativeEntry;
        // A clipped or duplicate readable label must keep the existing reveal policy.
        if(!gameContext(f,profile)||!f.find("签到福利",TOOL,true).isEmpty())return null;
        return TextControls.find(d,f,"签到福利",toolScope(f),8,false,true);
    }
    Frame.Node liveCheckinTool(Frame f,Frame.Node before){
        if(!gameContext(f,profile))return null;Frame.Node nativeEntry=MihoyoLane.target(f,"签到福利",TOOL,false);if(nativeEntry!=null)return nativeEntry;
        if(!f.find("签到福利",TOOL,true).isEmpty())return null;return TextControls.live(f,"签到福利",toolScope(f),before);
    }
    Frame navigate()throws Exception{
        long waiting=-1,nextWaitLog=0,homeWaiting=-1,nextHomeLog=0,nextSelect=0,movingSince=-1,entryAt=-1,errorSince=-1;int dialogActions=0,entryActions=0,selectActions=0;MihoyoLane.Scan gameScan=new MihoyoLane.Scan(),toolScan=new MihoyoLane.Scan();
        for(;;){Frame f=frame("navigate");
            Frame.Node promotion=MihoyoLane.promotionClose(f);if(promotion!=null){if(++dialogActions>2)throw new GameFlow.NavigationNotReady("社区推广弹窗重复出现");log("关闭社区推广提示");actions.tap(f,promotion,MihoyoLane::promotionClose);continue;}
            List<Frame.Node> mode=f.find(null,"com.mihoyo.hyperion:id/tv_dialog_i_know",true);if(f.has("未成年人模式")&&mode.size()==1){log("关闭模式提示");d.tap(f,mode.get(0));continue;}
            if(monthly(f,profile))return f;
            if(f.has(profile.title)&&f.has("请选择角色")){if(identityChecked)throw new Exception("角色界面意外变化");return f;}
            if(record(f,profile)||f.has("签到成功")){if(++dialogActions>2){recoverPage();dialogActions=0;}else closeDialog(f,record(f,profile)?"领取记录":"签到成功");continue;}
            if(f.has(profile.title)&&f.has("月已累计签到")&&header(f,profile)==null){
                if(scrolledHeader(f,profile)){log("回到签到页顶部");d.swipe(f,false);}else{if(waiting<0)waiting=clock.now();if(clock.now()-waiting>=60000)throw new GameFlow.PageNotReady("角色信息加载超时，请稍后重试");clock.sleep(1000);}continue;
            }
            if(actions.dismissAd(f))continue;
            if(CommunityPage.mihoyoMoving(f)){
                if(movingSince<0)movingSince=clock.now();if(clock.now()-movingSince>=8000)throw new GameFlow.NavigationNotReady("游戏频道位置持续变化，请松开页面后重试");
                log("等待游戏频道位置稳定");clock.sleep(500);continue;
            }movingSince=-1;
            if(networkError(f)){
                if(errorSince<0){errorSince=clock.now();log("签到网页网络连接异常，等待恢复后重试");}
                if(clock.now()-errorSince<10000){clock.sleep(1000);continue;}
                log("签到网页网络连接异常，返回入口重试");recoverPage();errorSince=-1;waiting=-1;entryAt=-1;continue;
            }errorSince=-1;
            if(entryAt>=0&&clock.now()-entryAt<3000&&!loadingWeb(f,profile)){clock.sleep(1000);continue;}
            List<Frame.Node> gameLabels=f.find(null,GAME_TAB,true);Frame.Node tab=MihoyoLane.target(f,profile.name,GAME_TAB,true);
            boolean gameSelected=tab!=null&&gameContext(f,profile);
            if(homeScroll.restore(f,HomeScroll.MIHOYO))continue;
            // Feed loading must not block a usable, identified game's tools. A generic
            // tool with unknown game identity is never sufficient to approve a click.
            if(loadingHome(f)&&!(gameSelected&&!f.find(null,TOOL,true).isEmpty())){
                if(homeWaiting<0)homeWaiting=clock.now();
                if(clock.now()-homeWaiting>=60000)throw new GameFlow.PageNotReady("社区首页加载超时，请检查网络后重试");
                if(clock.now()>=nextHomeLog){log("社区首页仍在加载（"+(clock.now()-homeWaiting)/1000+"秒 / 最多60秒）");nextHomeLog=clock.now()+12000;}
                clock.sleep(1400);continue;
            }
            if(tab!=null&&!gameSelected){
                if(clock.now()<nextSelect){clock.sleep(1000);continue;}
                if(selectActions>=3)throw new GameFlow.NavigationNotReady("游戏频道切换未响应，请检查社区页面后重试");
                log("选择"+profile.name+"社区");if(actions.tap(f,tab,live->MihoyoLane.target(live,profile.name,GAME_TAB,true))){selectActions++;nextSelect=clock.now()+3000;}
                continue;
            }
            if(tab==null&&!gameLabels.isEmpty()){log("查找"+profile.name+"频道");scrollLane(f,gameLabels,gameScan.next(f,gameLabels,profile.name,GAME_TAB),true);continue;}
            if(gameSelected){
                Frame.Node entry=checkinTool(f);
                if(entry!=null){if(entryActions>=3)throw new GameFlow.NavigationNotReady("签到入口未响应，请稍后重试");log("进入游戏签到");if(!actions.tap(f,entry,live->liveCheckinTool(live,entry)))continue;entryActions++;waiting=clock.now();entryAt=waiting;continue;}
                List<Frame.Node> tools=f.find(null,TOOL,true);if(!tools.isEmpty()){log("查找签到福利");scrollLane(f,tools,toolScan.next(f,tools,"签到福利",TOOL),false);continue;}
            }
            if(waiting<0)waiting=clock.now();
            if(loadingWeb(f,profile)){if(clock.now()-waiting>=60000)throw new GameFlow.PageNotReady("签到网页加载超过一分钟，请稍后重试");if(clock.now()>=nextWaitLog){log("签到页仍在加载（"+(clock.now()-waiting)/1000+"秒 / 最多60秒）");nextWaitLog=clock.now()+12000;}clock.sleep(1400);continue;}
            if(clock.now()-waiting<3000){clock.sleep(1000);continue;}recoverPage();waiting=-1;
        }
    }
    Frame openRoles(Frame f)throws Exception{
        long end=clock.now()+30000,nextTap=0;int attempts=0;boolean recovered=false;
        for(;;){
            if(f.has(profile.title)&&f.has("请选择角色"))return actions.waitRoles(f,()->frame("role-loading"),live->live.has(profile.title)&&live.has("请选择角色"),live->roles(live,profile));
            if(clock.now()>=end)throw new GameFlow.PageNotReady("米游社角色列表加载超时，请稍后重试");
            if(monthly(f,profile)){
                if(attempts>=2&&clock.now()>=nextTap){
                    if(recovered)throw new GameFlow.NavigationNotReady("米游社角色入口未响应，请稍后重试");
                    recovered=true;recoverPage();f=navigate();attempts=0;nextTap=0;continue;
                }
                if(attempts<2&&clock.now()>=nextTap){log(discoverOnly?"读取官方角色":"核对当前角色");
                    final String expected=header(f,profile).normalizedText();
                    if(!actions.tap(f,control(f,false,profile),live->monthly(live,profile)&&!UiActions.reminderShown(live)&&header(live,profile).normalizedText().equals(expected)?control(live,false,profile):null)){f=frame("identity-stable");continue;}
                    attempts++;nextTap=clock.now()+3000;
                }
            }else if(!f.has("请选择角色")){f=navigate();continue;}
            clock.sleep(1000);f=frame("roles");
        }
    }
    Frame identity(Frame f)throws Exception{
        Frame panel=openRoles(f);List<RoleChoice> values=roles(panel,profile);
        if(discoverOnly){d.candidates(game,values);throw new GameFlow.RolesFound();}
        if(role==null||role.isEmpty()||d.bindingServer(game).isEmpty()||d.bindingUid(game).isEmpty())throw new Exception("请先在首页读取并绑定米游社角色");
        for(;;){RoleChoice selected=RoleChoice.match(values,role,d.bindingServer(game),d.bindingUid(game));if(actions.tap(panel,selected.node,live->RoleChoice.match(roles(live,profile),role,d.bindingServer(game),d.bindingUid(game)).node))break;panel=frame("role-stable");values=roles(panel,profile);if(values.isEmpty())throw new GameFlow.PageNotReady("米游社角色列表正在变化，请稍后重试");}
        identityChecked=true;f=navigate();verifyHeader(f);return f;
    }
    Frame.Node expansion(Frame f){
        double below=f.height;List<Frame.Node> recommendations=f.find("推荐内容",null,false);if(profile==MihoyoGame.ZENLESS){if(recommendations.size()!=1||recommendations.get(0).rect.top<=0)return null;below=recommendations.get(0).rect.top;}
        List<Frame.Node> found=new ArrayList<>();for(Frame.Node n:f.find(profile.expand,null,true))if(onScreen(f,n)&&n.rect.top<below&&n.rect.width()>f.width*.3&&n.rect.height()<f.height*.1)found.add(n);return found.size()==1?found.get(0):null;
    }
    Frame.Node claim(Frame f,int day)throws Exception{
        if(day!=RewardDay.next(d.date,count(f,d.date,profile)))throw new Exception("奖励天数与累计签到不符");
        List<Frame.Node> found=new ArrayList<>();Pattern p=Pattern.compile("(?:×?\\d+)?第"+day+"天");
        for(Frame.Node n:f.nodes)if(f.visible(n)&&p.matcher(Frame.norm(n.text)).matches()){for(Frame.Node row=n;row!=null;row=row.parent)if(onScreen(f,row)&&row.rect.width()>f.width*.12&&row.rect.width()<f.width*.3&&row.rect.height()>f.height*.06&&row.rect.height()<f.height*.25&&row.rect.height()>row.rect.width()*.8&&row.rect.height()<row.rect.width()*2.5){if(!found.contains(row))found.add(row);break;}}
        if(found.size()!=1)throw new Exception("当天奖励卡片未定位，请分享日志");Frame.Node card=found.get(0);Rect r=card.rect;
        double[] mark=profile==MihoyoGame.GENSHIN?d.template(f,"genshin-claim-dot.png",new double[]{Math.max(0,(r.right-r.width()*.25)/f.width),Math.max(0,(r.top-r.width()*.15)/f.height),Math.min(1,(r.right+r.width()*.18)/f.width),Math.min(1,(r.top+r.width()*.22)/f.height)},18):null;
        if(mark==null||Math.abs(mark[0]-r.right)>r.width()*.12||Math.abs(mark[1]-r.top)>r.width()*.12)log("按累计天数定位下一天奖励，尝试领取一次");return RewardTarget.card(f,f.nodes,day);
    }
    void success(Frame f)throws Exception{d.checkpoint();Store.save(d.service,game,d.date,role,"success","官方今日领取记录已确认",f.evidence);log("已确认今日签到");}
    void runNative()throws Exception{
        d.launch(game);Frame f=identity(navigate()),receipt=openRecord(f);if(readRecord(receipt,d.date,profile)){success(receipt);closeDialog(receipt,"领取记录");return;}
        closeDialog(receipt,"领取记录");f=navigate();verifyHeader(f);
        if(submitted)throw new GameFlow.Pending("领取操作已开始，官方记录尚未更新；下次只复查",false);
        if(previousConfirmed)throw new Exception("本轮尚未查到今日记录，保留此前成功结果");
        if(verifyOnly){Store.save(d.service,game,d.date,role,"unclaimed","今日暂无官方领取记录",receipt.evidence);log("今日尚未签到");return;}
        int day=RewardDay.next(d.date,count(f,d.date,profile));Frame.Node card=null;for(int i=0;i<4;i++){try{card=claim(f,day);break;}catch(Exception missing){if(missing.getMessage().contains("标记")||i==3)throw missing;Frame.Node expand=expansion(f);if(expand!=null)actions.tap(f,expand,this::expansion);else d.swipe(f,true);f=frame("reward");verifyHeader(f);}}
        for(int attempt=0;;attempt++){final Frame before=f;
            if(actions.claim(f,card,live->{if(!monthly(live,profile)||UiActions.reminderShown(live))return null;verifyHeader(live);if(count(live,d.date,profile)!=day-1)return null;return RewardTarget.card(live,live.nodes,day);},()->{d.checkpoint();if(submitted||previousConfirmed)throw new Exception("已有领取依据，停止重复点击");d.submitted(game,before);submitted=true;log("领取今日奖励");}))break;
            if(attempt>=3)throw new GameFlow.NavigationNotReady("奖励卡片持续移动");f=frame("claim-stable");verifyHeader(f);if(count(f,d.date,profile)!=day-1)throw new GameFlow.PageNotReady("累计天数变化，请先核验记录");card=claim(f,day);
        }
        for(long end=clock.now()+45000;clock.now()<end;){f=frame("claim-response");if(f.has("签到成功")){closeDialog(f,"签到成功");break;}if(monthly(f,profile)&&count(f,d.date,profile)==day)break;clock.sleep(1500);}
        f=navigate();verifyHeader(f);receipt=openRecord(f);if(readRecord(receipt,d.date,profile)){success(receipt);closeDialog(receipt,"领取记录");return;}throw new GameFlow.Pending("领取操作已开始，等待官方今日记录更新",false);
    }

    void run()throws Exception{
        for(int attempts=0;attempts<3;attempts++)try{runNative();return;}
        catch(PageObserver.Restart restart){identityChecked=false;submitted|=d.wasSubmitted(game);log("社区已重开，重新核验角色与记录");}
        catch(PageObserver.VisualPage visual){try{new VisualFlow(d,game,verifyOnly,discoverOnly,identityChecked,clock,deadline).run(visual.frame,visual.evidence);return;}catch(VisualFlow.NativeReady restored){identityChecked=false;submitted|=d.wasSubmitted(game);}}
        throw new GameFlow.NavigationNotReady("页面读取多次切换，请稍后重试");
    }
    static boolean record(Frame f){return record(f,MihoyoGame.GENSHIN);}
    static Frame.Node header(Frame f){return header(f,MihoyoGame.GENSHIN);}
    static boolean monthly(Frame f){return monthly(f,MihoyoGame.GENSHIN);}
    static List<RoleChoice> roles(Frame f){return roles(f,MihoyoGame.GENSHIN);}
    static Frame.Node control(Frame f,boolean receipt)throws Exception{return control(f,receipt,MihoyoGame.GENSHIN);}
    static int count(Frame f,String date)throws Exception{return count(f,date,MihoyoGame.GENSHIN);}
    static boolean readRecord(Frame f,String date)throws Exception{return readRecord(f,date,MihoyoGame.GENSHIN);}
    static boolean genshinBoard(Frame f){return gameBoard(f,MihoyoGame.GENSHIN);}
    static boolean scrolledHeader(Frame f){return scrolledHeader(f,MihoyoGame.GENSHIN);}
    static boolean loadingWeb(Frame f){return loadingWeb(f,MihoyoGame.GENSHIN);}
}
