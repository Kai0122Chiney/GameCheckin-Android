package com.local.gamecheckin;
import java.util.*;
import java.util.regex.*;

final class GameFlow {
    private static final Pattern KURO_RECEIPT_TIME=Pattern.compile("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}");
    private static final Set<String> KURO_RECEIPT_STATES=Set.of("已发放","发送中","待发放");
    static class RolesFound extends Exception{RolesFound(){super("已读取角色，请回到首页选择绑定角色");}}
    static class PageNotReady extends Exception{PageNotReady(String message){super(message);}}
    static class NavigationNotReady extends PageNotReady{NavigationNotReady(String message){super(message);}}
    static class WebContentRestart extends Exception{}
    static class Pending extends Exception{final boolean confirmed;Pending(){this("今日记录已存在，奖励正在发放；下次先复查记录",true);}Pending(String message,boolean confirmed){super(message);this.confirmed=confirmed;}}
    final PhoneDevice d;final String game,role,bindingIdentity;final boolean verifyOnly,previousConfirmed,discoverOnly;boolean roleVerified,submitted,identityChecked,kuroRoleExpected;String identityServer="";int identityAttempts,communityResets;long splashSince=-1,deadline,startupDeadline,loadingSince=-1,nextLoadingLog;final Waiter.Clock clock;final UiActions actions;final HomeScroll homeScroll;final PageObserver observer;Frame prefetched;
    GameFlow(PhoneDevice d,String game){this(d,game,false);}
    GameFlow(PhoneDevice d,String game,boolean verifyOnly){this(d,game,verifyOnly,false);}
    GameFlow(PhoneDevice d,String game,boolean verifyOnly,boolean discoverOnly){this(d,game,verifyOnly,discoverOnly,Waiter.REAL);}
    GameFlow(PhoneDevice d,String game,boolean verifyOnly,boolean discoverOnly,Waiter.Clock clock){this.clock=clock;actions=new UiActions(d,clock);homeScroll=new HomeScroll(d,clock,actions);this.discoverOnly=discoverOnly;this.d=d;this.game=game;this.verifyOnly=verifyOnly;role=d.roles.get(game);bindingIdentity=kuro()?d.bindingIdentity(game):"";submitted=d.wasSubmitted(game);previousConfirmed=d.wasConfirmed(game);deadline=clock.now()+240000;observer=new PageObserver(d,game,clock,deadline);}
    void log(String s){d.service.log(Store.label(game)+"："+s);}
    Frame rawFrame(String tag)throws Exception{if(clock.now()>deadline)throw new Exception("本游戏检查超时，请查看本地记录");if(prefetched!=null){Frame f=prefetched;prefetched=null;return f;}return d.snapshot(game+"-"+tag);}
    long nextSplashLog;int adSkips,communityNotices,webRestarts,webCacheResets;boolean kuroWebExpected;
    static boolean emptyKuroWeb(Frame f){
        if(!"com.kurogame.kjq".equals(f.pkg)||f.sensitive()||f.agreement())return false;
        List<Frame.Node> web=f.find(null,"com.kurogame.kjq:id/webView",true);
        if(web.size()!=1||f.find(null,"com.kurogame.kjq:id/top_frame",true).size()!=1||web.get(0).rect.width()<f.width*.5||web.get(0).rect.height()<f.height*.4)return false;
        for(Frame.Node n:f.nodes)if(f.visible(n)&&(!n.text.isEmpty()||!n.desc.isEmpty())){
            if(!n.id.equals("com.kurogame.kjq:id/tv_text")||!Arrays.asList("签到奖励","每日补给","《鸣潮》每日签到工具","《战双帕弥什》每日签到").contains(n.text)||!n.desc.isEmpty())return false;
        }return true;
    }
    Frame cleanFrame(Frame input)throws Exception{
        if(kuro()&&input.manualMakeup()){
            long until=Math.min(deadline,clock.now()+30000);
            log("等待你关闭补签窗口，最多30秒");
            while(input.manualMakeup()){
                d.checkpoint();
                if(clock.now()>=until)throw new NavigationNotReady("请关闭补签窗口后核验今日记录");
                clock.sleep(Math.min(1000,Math.max(1,until-clock.now())));
                d.checkpoint();
                input=d.observe(game+"-manual-wait");
                d.checkpoint();
                if(clock.now()>until)throw new NavigationNotReady("请关闭补签窗口后核验今日记录");
            }
        }
        Frame f=actions.dismissKuroUpdate(input,()->rawFrame("update-closed"));
        f=actions.dismissReminder(f,()->rawFrame("prompt-closed"),live->monthlyPage(live)&&(kuro()||end()||live.has("每日签到")&&live.has("角色区服：")));
        return f;
    }
    Frame frame(String tag)throws Exception{
        Frame f=cleanFrame(rawFrame(tag));
        observer.known|=kuroWebExpected;
        try{return observer.ready(f,()->{if(clock.now()>deadline)throw new NavigationNotReady("本游戏检查超时");return cleanFrame(d.observe(game+"-web-controls"));});}
        catch(PageObserver.Restart restart){throw new WebContentRestart();}
        finally{webRestarts=observer.restarts;webCacheResets=observer.resets;kuroWebExpected|=observer.known;}
    }
    void executeNative()throws Exception{if(kuro())wuthering();else if(end())endfield();else arknights();}
    void execute()throws Exception{
        for(int bridges=0;bridges<3;bridges++)try{executeNative();return;}
        catch(PageObserver.VisualPage visual){
            log("网页控件暂不可读，使用截图文字核验");
            try{new VisualFlow(d,game,verifyOnly,discoverOnly,identityChecked,clock,deadline,visual.handoff).run(visual.frame,visual.evidence);return;}
            catch(VisualFlow.NativeReady restored){prefetched=restored.frame;submitted|=d.wasSubmitted(game);identityChecked|=restored.identityVerified;roleVerified|=restored.identityVerified;log("网页控件已恢复，继续核验");}
        }throw new NavigationNotReady("页面读取多次切换，请稍后重试");
    }
    boolean ww(){return game.equals(Store.WW);}
    boolean kuro(){return Store.kuro(game);}
    boolean end(){return game.equals(Store.EF);}
    boolean emptyStartup(Frame f){
        if(clock.now()>=startupDeadline)return false;
        for(Frame.Node n:f.nodes)if(f.visible(n)&&(!Frame.norm(n.text).isEmpty()||!Frame.norm(n.desc).isEmpty()||n.id.equals("com.kurogame.kjq:id/skip")||n.id.equals("com.hypergryph.skland:id/skipTv")))return false;
        return true;
    }
    static boolean passiveKuroSplash(Frame f){
        if(!Store.pkg(Store.WW).equals(f.pkg)||f.find(null,"com.kurogame.kjq:id/iv_kuro_splash",true).isEmpty()
                ||f.find(null,"com.kurogame.kjq:id/iv_kuro_splash_bottom",true).isEmpty())return false;
        for(Frame.Node n:f.nodes)if(f.visible(n)&&(n.clickable||!n.text.isEmpty()||!n.desc.isEmpty()||n.id.equals("com.kurogame.kjq:id/skip")))return false;
        return true;
    }
    boolean waitEmptyStartup(Frame f)throws Exception{
        if(!kuro()&&UiActions.sklandStartupCountdown(f)){
            if(splashSince<0){splashSince=clock.now();log("等待森空岛开屏广告结束");}
            if(clock.now()-splashSince>=12000)
                throw Unavailable.start("森空岛开屏广告超过12秒仍未退出，本轮跳过该社区",Store.pkg(game));
            d.checkpoint();
            clock.sleep(1000);
            d.checkpoint();
            return true;
        }
        boolean splash=kuro()&&!f.find(null,"com.kurogame.kjq:id/iv_kuro_splash",true).isEmpty()&&!f.find(null,"com.kurogame.kjq:id/iv_kuro_splash_bottom",true).isEmpty();
        if(splash){for(Frame.Node n:f.nodes)if(f.visible(n)&&(n.id.equals("com.kurogame.kjq:id/skip")||Frame.norm(n.text).startsWith("跳过")))return false;
            if(splashSince<0)splashSince=clock.now();if(clock.now()-splashSince>=45000)throw Unavailable.start("库街区开屏持续加载超过45秒，本轮跳过该社区",Store.pkg(game));
        }else splashSince=-1;
        if(!splash&&!emptyStartup(f))return false;
        if(!splash||clock.now()>=nextSplashLog){log("等待官方社区加载");nextSplashLog=clock.now()+10000;}
        clock.sleep(1500);d.checkpoint();return true;
    }
    String heading(){return game.equals(Store.PGR)?"《战双帕弥什》每日签到":"《"+(ww()?"鸣潮":"明日方舟：终末地")+"》每日签到工具";}
    boolean handleAd(Frame f)throws Exception{
        return actions.dismissAd(f);
    }
    boolean closeCommunityNotice(Frame f)throws Exception{
        Frame.Node close=UiActions.kuroCommunityClose(f);if(close==null)return false;
        if(communityNotices>=2)throw new NavigationNotReady("社区签到提示反复出现，请手动关闭后重试");
        if(actions.tap(f,close,UiActions::kuroCommunityClose)){communityNotices++;log("关闭社区积分提示，继续游戏签到");}return true;
    }
    static final class KuroState {int actions,guides;long selectedAt=-1;boolean seeking,waiting;}
    static Frame.Node kuroName(Frame f,String name){
        List<Frame.Node> matches=new ArrayList<>();
        for(Frame.Node n:f.find(name,"com.kurogame.kjq:id/name",true))for(Frame.Node p=n.parent;p!=null;p=p.parent)if(p.id.equals("com.kurogame.kjq:id/drawer_recycler")){matches.add(n);break;}
        return matches.size()==1?matches.get(0):null;
    }
    boolean navigateKuroHome(Frame f,KuroState state)throws Exception{
        state.waiting=false;
        if(f.has(heading())||receipt(f)||successPage(f)||RoleChoice.panel(f))return false;
        boolean drawer=!f.find(null,"com.kurogame.kjq:id/drawer_recycler",true).isEmpty();
        if(drawer){
            if(state.selectedAt>=0&&clock.now()-state.selectedAt<3000){state.waiting=true;clock.sleep(1000);return true;}
            if(state.actions>=8)throw new NavigationNotReady("库街区游戏切换未响应，请检查首页后重试");
            if(!f.find(null,"com.kurogame.kjq:id/guild_drawer_recycler",true).isEmpty()){
                if(state.guides++>=1)throw new NavigationNotReady("请关闭库街区排序提示后重试");log("返回关闭排序教学");d.back();return true;
            }
            String name=ww()?"鸣潮":"战双帕弥什";Frame.Node target=kuroName(f,name);
            if(target==null)throw new NavigationNotReady("库街区未找到"+name+"游戏入口，请检查游戏列表后重试");
            log("按名称选择"+name);if(actions.tap(f,target,live->kuroName(live,name))){state.actions++;state.selectedAt=clock.now();state.seeking=false;kuroRoleExpected=false;}return true;
        }
        // Kuro retains plausible tool bounds when its header is visually
        // collapsed. The native Back-to-top state must win over cached tools.
        if(!state.seeking&&homeScroll.restore(f,HomeScroll.KURO)){state.waiting=true;return true;}
        if(kuroSupply(f,state.selectedAt>=0)!=null){state.selectedAt=-1;return false;}
        if(state.selectedAt>=0){if(clock.now()-state.selectedAt>=15000)throw new NavigationNotReady("库街区游戏切换后工具未加载，请检查网络后重试");}
        List<Frame.Node> icon=f.find(null,"com.kurogame.kjq:id/game_icon",true),top=f.find("回到顶部","com.kurogame.kjq:id/text",true);
        boolean collapsed=icon.size()==1&&icon.get(0).rect.top<f.height*.2;
        if(state.actions>=8&&(collapsed||!f.find(null,"com.kurogame.kjq:id/normal",true).isEmpty()))throw new NavigationNotReady("库街区游戏切换未响应，请检查首页后重试");
        if(collapsed){
            if(!state.seeking&&homeScroll.restore(f,HomeScroll.KURO)){state.waiting=true;return true;}
            if(!state.seeking&&top.size()==1){log("返回社区顶部");if(actions.tap(f,top.get(0))){state.actions++;}return true;}
            log("打开游戏列表");if(actions.tap(f,icon.get(0),live->{List<Frame.Node> found=live.find(null,"com.kurogame.kjq:id/game_icon",true);return found.size()==1?found.get(0):null;}))state.actions++;return true;
        }
        if(state.selectedAt>=0){state.waiting=true;clock.sleep(1000);return true;}
        for(Frame.Node n:f.find(null,"com.kurogame.kjq:id/normal",true))if(n.parent!=null&&n.parent.parent!=null&&n.parent.parent.id.equals("com.kurogame.kjq:id/recyclerView")&&n.rect.top<f.height*.2){
            // The native labels are images with no accessible game names. Reveal
            // the named drawer instead of assigning games to their ordinal positions.
            log("定位具名游戏列表");d.swipe(f,true);state.actions++;state.seeking=true;return true;
        }
        return false;
    }
    List<Frame.Node> kuroTools(Frame f){List<Frame.Node> out=new ArrayList<>();if(HomeScroll.kuro(f)&&HomeScroll.kuroTop(f)!=null)return out;for(Frame.Node n:f.find(null,"com.kurogame.kjq:id/tv_wiki",true))if(TextControls.inside(f,n)&&n.rect.top<f.height*.35&&n.rect.width()>f.width*.035&&n.rect.height()>f.height*.008)out.add(n);return out;}
    Frame.Node kuroSupply(Frame f,boolean ocr)throws Exception{return TextControls.find(d,f,ww()?"签到奖励":"每日补给",kuroTools(f),8,false,ocr);}
    void selectRole(Frame f)throws Exception{
        if(kuro()&&!ww()&&!kuroRoleExpected){log("角色列表缺少本轮战双入口依据，返回重新定位");d.back();return;}
        f=actions.waitRoles(f,()->frame("role-loading"),live->RoleChoice.panel(live)&&(!end()||live.has(heading())),live->RoleChoice.read(live,kuro()));
        List<RoleChoice> choices=RoleChoice.read(f,kuro());
        if(kuro()){
            // PGR's picker labels the server (e.g. 星火服), not the game.
            // Trust it only after entering this game's named supply page or
            // opening the role picker from its verified monthly heading.
            if(ww())choices.removeIf(r->!r.server.contains("鸣潮"));
            else choices.removeIf(r->r.server.contains("鸣潮"));
            if(choices.isEmpty()){log("当前角色列表属于另一款游戏，返回后切换游戏");d.back();return;}
        }
        if(discoverOnly){d.candidates(game,choices);throw new RolesFound();}
        if(role==null||role.isEmpty())throw new Exception("请在首页读取并选择角色");
        if(kuro()&&!d.bindingUid(game).isEmpty()&&choices.stream().allMatch(r->r.uid.isEmpty()))throw new Exception("库街区角色列表不提供 UID，无法核验手填 UID；请在首页重新读取并选择角色");
        RoleChoice r=RoleChoice.match(choices,role,d.bindingServer(game),d.bindingUid(game));log("选择绑定角色");if(!actions.tap(f,r.node,live->RoleChoice.match(RoleChoice.read(live,kuro()),role,d.bindingServer(game),d.bindingUid(game)).node))return;String confirm=f.find("确认",null,true).size()==1?"确认":f.find("确定",null,true).size()==1?"确定":"";if(!confirm.isEmpty()){Frame selected=frame("role-selected");d.text(selected,confirm,null);}identityServer=r.server;identityChecked=true;roleVerified=false;log("已匹配绑定角色与区服"+(r.uid.isEmpty()?"":"及 UID"));
    }
    boolean ensureIdentity(Frame f)throws Exception{
        if(!discoverOnly&&identityChecked)return false;
        if(++identityAttempts>3)throw new Exception("角色切换入口无法确认，已保存截图，请分享诊断包");
        log(discoverOnly?"读取官方角色":"核对当前角色");
        if(end()||game.equals(Store.AK)){Frame.Node control=roleSwitch(f);if(control!=null){log("按角色标签定位切换按钮");if(!actions.tap(f,control,live->monthlyPage(live)?roleSwitch(live):null))identityAttempts--;return true;}double[] point=d.template(f,end()?"endfield-role-switch.png":"arknights-role-switch.png",end()?new double[]{0,.1,.55,.85}:new double[]{0,.04,.9,.3},23);if(point==null){log("角色入口未定位，回到页面顶部后重试 "+identityAttempts+"/3");d.swipe(f,false);return true;}d.tap(point[0],point[1]);return true;}
        List<Frame.Node> names=role==null||role.isEmpty()?new ArrayList<>():f.find(role,null,true);
        if(names.size()==1){if(kuro())kuroRoleExpected=true;if(!actions.tap(f,names.get(0)))identityAttempts--;return true;}
        // In Kuro web pages the role is the first short text before the labelled
        // reminder. Limit this to the confirmed game's own monthly page.
        List<Frame.Node> reminders=f.find("签到提醒",null,true);if(kuro()&&f.has(heading())&&reminders.size()==1){Frame.Node reminder=reminders.get(0);List<Frame.Node> near=new ArrayList<>();for(Frame.Node n:f.nodes)if(f.visible(n)&&!n.text.isEmpty()&&n.text.length()<35&&n.rect.right<f.width*.65&&Math.abs(n.rect.top-reminder.rect.top)<f.height*.025)near.add(n);if(near.size()==1){kuroRoleExpected=true;d.tap(f,near.get(0));return true;}}
        if(kuro()){d.swipe(f,false);return true;}
        throw new Exception("角色切换入口尚未识别，请先在官方签到页打开角色列表后再点读取角色");
    }
    Frame.Node roleSwitch(Frame f){
        List<Frame.Node> names=new ArrayList<>();
        if(game.equals(Store.AK)){for(Frame.Node marker:f.nodes)if(f.visible(marker)&&marker.text.startsWith("角色区服：")&&marker.parent!=null)for(Frame.Node n:marker.parent.children)if(n!=marker&&!n.text.isEmpty()&&f.visible(n))names.add(n);}
        else if(end()&&f.has(heading())){List<Frame.Node> reminders=f.find("签到提醒",null,true);if(reminders.size()==1){Frame.Node reminder=reminders.get(0);for(Frame.Node n:f.nodes)if(f.visible(n)&&!n.text.isEmpty()&&n.rect.right<f.width*.65&&Math.abs(n.rect.top-reminder.rect.top)<f.height*.03)names.add(n);}}
        Set<Frame.Node> arrows=new LinkedHashSet<>();for(Frame.Node name:names)if(name.parent!=null)for(Frame.Node n:name.parent.children){double h=name.rect.height();if(n.text.isEmpty()&&n.desc.isEmpty()&&f.visible(n)&&n.rect.width()>=h*.35&&n.rect.width()<=h*1.6&&n.rect.height()>=h*.35&&n.rect.height()<=h*1.6&&n.rect.left>=name.rect.right-2&&n.rect.left-name.rect.right<=h*.8&&Math.abs((n.rect.top+n.rect.bottom)-(name.rect.top+name.rect.bottom))<h*.6)arrows.add(n);}
        return arrows.size()==1?arrows.iterator().next():null;
    }
    List<Frame.Node> kuroRecordCandidates(Frame f){
        List<Frame.Node> out=new ArrayList<>(),months=new ArrayList<>(),reminders=f.find("签到提醒",null,true);
        if(!kuro()||!monthlyPage(f)||reminders.size()!=1)return out;
        for(Frame.Node n:f.nodes)if(f.visible(n)&&n.normalizedText().matches("\\d{1,2}月累计签到.*"))months.add(n);
        if(months.size()!=1)return out;Frame.Node month=months.get(0),reminder=reminders.get(0);
        for(Frame.Node n:f.nodes){double w=n.rect.width(),h=n.rect.height();
            if(n.children.isEmpty()&&n.text.isEmpty()&&n.desc.isEmpty()&&f.visible(n)&&n.rect.left>=f.width*.4&&n.rect.right<=f.width&&n.rect.top>reminder.rect.bottom&&n.rect.bottom<month.rect.top&&month.rect.top-n.rect.bottom<f.height*.3&&w>=f.width*.15&&w<=f.width*.42&&h>=f.height*.015&&h<=f.height*.07&&w/h>2.2&&w/h<5.5)out.add(n);
        }return out;
    }
    List<Frame.Node> recordScope(Frame f){
        List<Frame.Node> scope=new ArrayList<>();if(!monthlyPage(f))return scope;
        if(!game.equals(Store.AK))scope.addAll(f.find("领取记录",null,true));
        if(kuro()){scope.addAll(kuroRecordCandidates(f));return scope;}
        if(!game.equals(Store.AK))return scope;
        // Event banners can move the whole account block. Stay between the
        // account's server row and the monthly counter, never inside event cards.
        List<Frame.Node> counters=f.find("本月已累计签到",null,true);
        if(counters.size()!=1)return scope;
        Frame.Node counter=counters.get(0),marker=null;
        for(Frame.Node n:f.nodes)if(f.visible(n)&&n.text.startsWith("角色区服：")){
            if(marker!=null)return scope;
            marker=n;
        }
        if(marker==null||marker.parent==null||marker.parent.parent==null
                ||marker.rect.bottom>=counter.rect.top)return scope;
        for(Frame.Node n:f.find("领取记录",null,true))
            if(TextControls.inside(f,n)&&n.rect.top>marker.rect.bottom&&n.rect.bottom<=counter.rect.top)scope.add(n);
        Set<Frame.Node> entries=new LinkedHashSet<>();
        for(Frame.Node n:marker.parent.parent.children){
            double w=n.rect.width(),h=n.rect.height();
            if(n.text.isEmpty()&&n.desc.isEmpty()&&TextControls.inside(f,n)
                    &&h>0&&w/h>2.2&&w/h<6&&w>f.width*.1&&w<f.width*.35
                    &&n.rect.top>marker.rect.bottom&&n.rect.bottom<=counter.rect.top)entries.add(n);
        }
        scope.addAll(entries);return scope;
    }
    Frame.Node recordEntry(Frame f)throws Exception{
        List<Frame.Node> scope=recordScope(f);
        Frame.Node text=TextControls.find(d,f,"领取记录",scope,4,kuro(),false);
        if(text!=null)return text;
        for(Frame.Node candidate:scope)if(TextControls.exact(candidate,"领取记录"))return null;
        if(end())return endfieldRecordIcon(f);
        Frame.Node structure=recordBesideHelp(f,scope);
        return structure!=null?structure:TextControls.find(d,f,"领取记录",scope,4,kuro(),true);
    }
    Frame.Node liveRecordEntry(Frame live,Frame.Node before){
        List<Frame.Node> scope=recordScope(live);
        Frame.Node text=TextControls.live(live,"领取记录",scope,before);return text!=null?text:end()?endfieldRecordIcon(live):null;
    }
    private static boolean recordHelpBeside(Frame.Node record,Frame.Node help){
        double h=record.rect.height();
        return help.clickable&&help.rect.height()>0&&help.rect.width()>=h*.8&&help.rect.width()<=h*1.5
                &&help.rect.left>=record.rect.right&&help.rect.left-record.rect.right<=h*.6
                &&Math.abs(help.rect.top-record.rect.top)<=h*.1&&Math.abs(help.rect.bottom-record.rect.bottom)<=h*.1;
    }
    Frame.Node recordBesideHelp(Frame f,List<Frame.Node> scope){
        if(end()||!Store.pkg(game).equals(f.pkg)||f.sensitive()||f.agreement()||scope.size()!=1)return null;
        List<Frame.Node> titles=f.find(kuro()?heading():"签到福利",null,true);
        titles.removeIf(n->!TextControls.inside(f,n)||n.rect.bottom>f.height*.22
                ||n.rect.width()>f.width*.8||n.rect.height()>f.height*.12);
        if(titles.size()!=1)return null;
        Frame.Node record=scope.get(0);
        if(!record.clickable||record.parent==null||TextControls.blanks(f,scope).size()!=1)return null;
        if(kuro()&&record.parent.children.size()!=2)return null;
        Frame.Node help=null;
        for(Frame.Node peer:record.parent.children)if(recordHelpBeside(record,peer)&&TextControls.inside(f,peer)){
            if(help!=null)return null;
            help=peer;
        }
        return help!=null&&TextControls.blanks(f,List.of(help)).size()==1?record:null;
    }
    Frame.Node endfieldRecordIcon(Frame f){
        if(!end()||!monthlyPage(f)||!f.has(heading()))return null;List<Frame.Node> labels=new ArrayList<>(),icons=new ArrayList<>();
        for(Frame.Node n:f.nodes)if(f.visible(n)&&n.normalizedText().matches("本月已累计签到\\d+天"))labels.add(n);if(labels.size()!=1)return null;Frame.Node label=labels.get(0);
        for(Frame.Node n:f.nodes){double w=n.rect.width(),h=n.rect.height();if(TextControls.inside(f,n)&&n.children.isEmpty()&&n.text.isEmpty()&&n.desc.isEmpty()&&w>f.width*.025&&w<f.width*.1&&h>w*.8&&h<w*1.2&&n.rect.left>f.width*.65&&Math.abs(n.rect.top+n.rect.bottom-label.rect.top-label.rect.bottom)<label.rect.height()*.8)icons.add(n);}
        if(icons.size()!=2)return null;icons.sort(Comparator.comparingInt(n->n.rect.left));return icons.get(0);
    }
    Frame prepareTextRecord(Frame f)throws Exception{
        int scrolls=0,looks=0;log("定位领取记录");
        for(;;){
            role(f);if(recordEntry(f)!=null)return f;
            boolean top=!f.find("签到提醒",null,true).isEmpty();if(game.equals(Store.AK))for(Frame.Node n:f.nodes)if(f.visible(n)&&n.text.startsWith("角色区服："))top=true;
            if(top){if(looks++>=1){PageEvidence scene=d.screenEvidence(f,game,true);if(scene!=null&&scene.state==PageEvidence.State.SIGNIN&&scene.unique("领取记录")!=null)throw new PageObserver.VisualPage(f,scene,false);throw new NavigationNotReady("领取记录文字未识别，入口可能变化，请分享日志");}log("等待领取记录文字加载");clock.sleep(1000);}
            else{if(scrolls++>=2)throw new NavigationNotReady("领取记录未定位，已停止无效滑动，请分享日志");log("回到签到页顶部 "+scrolls+"/2");d.swipe(f,false);}
            f=frame("record-locate");if(!monthlyPage(f))throw new NavigationNotReady("定位领取记录时页面已变化，请重新检查");
        }
    }
    void role(Frame f)throws Exception{
        if(role==null||role.isEmpty())throw new Exception("请在首页游戏卡片读取并选择角色");
        if(!f.find(role,null,false).isEmpty()){
            if(game.equals(Store.AK)){String expected=d.bindingServer(game);if(expected.isEmpty())expected=identityServer.isEmpty()?"官服":identityServer;if(!f.has("角色区服："+expected))throw new Exception("明日方舟区服与绑定不符");}
            roleVerified=true;return;
        }
        // A manual account/role switch must not inherit earlier verification.
        if(!f.find("签到提醒",null,true).isEmpty()){Frame.Node reminder=f.find("签到提醒",null,true).get(0);for(Frame.Node n:f.nodes)if(f.visible(n)&&!n.text.isEmpty()&&n.text.length()<35&&n.rect.left<f.width*.12&&n.rect.right<f.width*.65&&Math.abs(n.rect.top-reminder.rect.top)<f.height*.025&&!n.text.equals(role))throw new Exception("页面角色已变化，请重新读取并绑定角色");}
        if(game.equals(Store.AK)){for(Frame.Node marker:f.nodes)if(marker.text.startsWith("角色区服：")&&f.visible(marker))for(Frame.Node n:f.nodes)if(f.visible(n)&&n.rect.left==marker.rect.left&&n.rect.bottom<=marker.rect.top+2&&marker.rect.top-n.rect.bottom<f.height*.04&&!n.text.isEmpty()&&!n.text.equals(role))throw new Exception("页面角色已变化，请重新绑定角色");}
        // Some WebViews prune offscreen labels. A role verified on this same
        // game page remains valid while scrolling its monthly cards/receipt.
        if(roleVerified&&(receipt(f)||kuro()&&f.has(heading())||!kuro()&&f.has("本月已累计签到")))return;
        throw new Exception("游戏角色与配置不符或角色信息不可读，停止领取");
    }
    boolean receipt(Frame f){return kuro()?f.has("奖励内容发放状态")&&f.has("领取记录"):f.has("奖励会有一定延迟")&&f.has("游戏内邮件");}
    private String kuroReceiptState(Frame.Node timestamp){
        Frame.Node cursor=timestamp.parent;
        for(int level=0;level<4&&cursor!=null;level++,cursor=cursor.parent){
            int rowDates=0,states=0;
            String state="";
            for(Frame.Node child:cursor.descendants()){
                if(KURO_RECEIPT_TIME.matcher(child.text).matches())rowDates++;
                if(KURO_RECEIPT_STATES.contains(child.text)){states++;state=child.text;}
            }
            if(rowDates==1&&states==1)return state;
        }
        return "";
    }
    private void syncKuroHistory(Frame f,SortedMap<String,List<Frame.Node>> dates)throws Exception{
        String other=ww()?"《战双帕弥什》每日签到":"《鸣潮》每日签到工具";
        if(discoverOnly||!identityChecked||!Store.pkg(game).equals(f.pkg)||!f.has(heading())||f.has(other)
                ||f.find("领取记录",null,true).size()!=1||f.sensitive()||f.agreement())return;
        Set<String> issued=new TreeSet<>();
        for(Map.Entry<String,List<Frame.Node>> day:dates.headMap(d.date).entrySet()){
            if(day.getValue().stream().allMatch(n->KURO_RECEIPT_TIME.matcher(n.text).matches()
                    &&kuroReceiptState(n).equals("已发放")))issued.add(day.getKey());
        }
        if(!issued.isEmpty()){
            List<String> updated=d.confirmHistory(game,bindingIdentity,issued);
            if(!updated.isEmpty())log("已同步历史发放记录："+String.join("、",updated));
        }
    }
    boolean readReceipt(Frame f)throws Exception{
        if(!receipt(f))throw new Exception("未确认游戏奖励领取记录");role(f);
        SortedMap<String,List<Frame.Node>> dates=new TreeMap<>();for(Frame.Node n:f.nodes){String day=ReceiptDate.day(n.text,false);if(day!=null)dates.computeIfAbsent(day,k->new ArrayList<>()).add(n);}
        if(dates.isEmpty()){if(f.has("暂无"))return false;throw new Exception("领取记录没有可识别日期");}
        if(dates.lastKey().compareTo(d.date)>0)throw new Exception("领取记录日期异常");
        if(kuro())syncKuroHistory(f,dates);
        List<Frame.Node> today=dates.get(d.date);
        if(today==null)return false;
        if(game.equals(Store.AK)){
            PageEvidence.AkRows rows=new PageEvidence.AkRows();
            for(Frame.Node n:f.nodes)if(f.visible(n))rows.add(n.normalizedText(),n.rect);
            for(Frame.Node date:today)if(f.visible(date)&&rows.confirms(date.rect))return true;
            throw new NavigationNotReady("未确认明日方舟今日日常奖励记录，请稍后核验");
        }
        if(kuro()){
            int todayRows=0;
            boolean pending=false;
            for(Frame.Node n:today){
                if(!KURO_RECEIPT_TIME.matcher(n.text).matches())continue;
                todayRows++;
                String state=kuroReceiptState(n);
                if(state.isEmpty())throw new Exception("今天的记录存在，但发放状态不明确");
                pending|=!state.equals("已发放");
            }
            if(todayRows==0)throw new Exception("今日记录缺少有效的发放时间");
            if(pending)throw new Pending();
        }
        return true;
    }
    int count(Frame f)throws Exception{
        if(end()){for(Frame.Node n:f.nodes){Matcher m=Pattern.compile("本月已累计签到\\s*(\\d+)\\s*天").matcher(n.text);if(m.matches())return RewardDay.count(d.date,Integer.parseInt(m.group(1)));}throw new Exception("终末地累计签到不可读");}
        if(kuro()){for(Frame.Node n:f.nodes){Matcher m=Pattern.compile("(\\d+)月累计签到\\s*(\\d+)\\s*天").matcher(n.text);if(m.find()){if(Integer.parseInt(m.group(1))!=java.time.LocalDate.parse(d.date).getMonthValue())throw new Exception("签到页月份不符");return RewardDay.count(d.date,Integer.parseInt(m.group(2)));}}}
        else{List<Frame.Node> markers=f.find("本月已累计签到",null,false);if(markers.size()==1){Frame.Node marker=markers.get(0);List<Frame.Node> digits=new ArrayList<>();for(Frame.Node n:f.nodes)if(n.text.matches("\\d+")&&n.rect.left>=marker.rect.right-2&&n.rect.left<f.width*.65&&Math.abs(n.rect.top-marker.rect.top)<Math.max(6,f.height*6/1600))digits.add(n);digits.sort(Comparator.comparingInt(n->n.rect.left));StringBuilder value=new StringBuilder();for(Frame.Node n:digits)value.append(n.text);if(value.length()>0)return RewardDay.count(d.date,Integer.parseInt(value.toString()));}}
        throw new Exception("月累计签到无法读取，停止领取");
    }
    double[] recordRegion(){if(!end())throw new IllegalStateException("文字记录入口使用控件或 OCR 识别");return end()?new double[]{.65,.1,1,.85}:new double[]{0,.08,.85,.38};}
    String recordName(){if(!end())throw new IllegalStateException("文字记录入口使用控件或 OCR 识别");return "endfield-record.png";}
    Frame waitReceipt(Frame f)throws Exception{
        for(long end=clock.now()+45000;clock.now()<end;){if(receipt(f)){boolean dates=false;for(Frame.Node n:f.nodes)if(n.text.matches("\\d{4}-\\d{2}-\\d{2}( \\d{2}:\\d{2}:\\d{2})?")){dates=true;break;}if(dates||f.has("暂无"))return f;}log("等待领取记录加载");clock.sleep(1500);f=frame("record-loading");}
        throw new PageNotReady("领取记录仍未加载完成");
    }
    Frame openReceipt(Frame f)throws Exception{
        log("查询领取记录");
        boolean opened=false;for(int attempts=0;attempts<3&&!opened;attempts++){
            if(kuro()||game.equals(Store.AK))f=prepareTextRecord(f);else role(f);
            Frame.Node entry=recordEntry(f);
            if(entry!=null){
                boolean structured=recordBesideHelp(f,recordScope(f))==entry;
                opened=actions.tap(f,entry,live->structured?recordBesideHelp(live,recordScope(live)):liveRecordEntry(live,entry));
                if(!opened)f=frame("record-stable");
            }
            else if(end()){
                // This control is a gift pictogram, not text. Retain only the known
                // icon fallback when the monthly-row structure is unavailable.
                double[] point=d.template(f,recordName(),recordRegion(),26);if(point==null)throw new NavigationNotReady("领取记录图标未识别，请分享日志");d.tap(point[0],point[1]);opened=true;
            }
            else throw new NavigationNotReady("领取记录文字未识别，请分享日志");
        }
        if(!opened)throw new NavigationNotReady("领取记录入口持续移动，请稍后重试");
        for(long end=clock.now()+30000;clock.now()<end;){Frame next=frame("record");if(receipt(next))return waitReceipt(next);clock.sleep(1500);}throw new PageNotReady("领取记录未打开或仍在加载");
    }
    Frame closeReceipt(Frame f)throws Exception{
        closePopup(f,false);
        for(long end=clock.now()+15000;clock.now()<end;){Frame next=frame("record-closed");if(!receipt(next))return next;clock.sleep(1500);}
        throw new PageNotReady("领取记录关闭未响应，请稍后重试");
    }
    Frame.Node kuroPopupClose(Frame f,boolean success){
        if(!(success?successPage(f):receipt(f)))return null;
        List<Frame.Node> anchors=new ArrayList<>();for(Frame.Node n:f.nodes)if(f.visible(n)&&n.rect.width()<f.width*.75&&n.rect.height()<f.height*.1&&(success?n.text.startsWith("签到成功"):Frame.norm(n.text).equals("领取记录")))anchors.add(n);
        if(anchors.size()!=1)return null;
        Frame.Node branch=anchors.get(0);Set<Frame.Node> candidates=new LinkedHashSet<>();
        for(int level=0;branch.parent!=null&&level<5;level++,branch=branch.parent)for(Frame.Node n:branch.parent.children){double w=n.rect.width(),h=n.rect.height();if(n!=branch&&n.children.isEmpty()&&f.visible(n)&&n.text.isEmpty()&&n.desc.isEmpty()&&w>f.width*.045&&w<f.width*.15&&h>w*.85&&h<w*1.2&&Math.abs((n.rect.left+n.rect.right)/2.0-f.width*.5)<f.width*.08&&n.rect.top>f.height*.65&&n.rect.bottom<=f.height&&n.rect.top>=branch.rect.bottom-12&&n.rect.top-branch.rect.bottom<f.height*.08)candidates.add(n);}
        return candidates.size()==1?candidates.iterator().next():null;
    }
    Frame.Node popupClose(Frame f,boolean success){
        if(kuro())return kuroPopupClose(f,success);if(!(success?successPage(f):receipt(f)))return null;
        if(end()&&success){List<Frame.Node> buttons=f.find(null,"close-button",true);if(buttons.size()==1){Frame.Node n=buttons.get(0);if(n.rect.width()>f.width*.025&&n.rect.width()<f.width*.12&&n.rect.height()>n.rect.width()*.7&&n.rect.height()<n.rect.width()*1.3)return n;}}
        List<Frame.Node> anchors=new ArrayList<>();for(Frame.Node n:f.nodes)if(f.visible(n)&&(success?n.text.equals("明日签到可获得"):n.text.contains("奖励会有一定延迟")&&n.text.contains("游戏内邮件")))anchors.add(n);
        if(anchors.size()!=1)return null;
        for(Frame.Node scope=anchors.get(0).parent;scope!=null;scope=scope.parent){
            if(scope.rect.width()>f.width*.94||scope.rect.height()>f.height*.95)break;
            if(scope.rect.width()<f.width*.5||scope.rect.height()<f.height*.12)continue;
            List<Frame.Node> buttons=new ArrayList<>();for(Frame.Node n:scope.descendants()){double w=n.rect.width(),h=n.rect.height();if(f.visible(n)&&n.children.isEmpty()&&n.text.isEmpty()&&n.desc.isEmpty()&&w>f.width*.025&&w<f.width*.1&&h>w*.8&&h<w*1.2&&n.rect.left>scope.rect.left+scope.rect.width()*.75&&n.rect.top>=scope.rect.top&&n.rect.bottom<scope.rect.top+scope.rect.height()*.25)buttons.add(n);}
            if(buttons.size()>1)return null;if(buttons.size()==1)return buttons.get(0);
        }
        return null;
    }
    void closePopup(Frame f,boolean success)throws Exception{
        log(success?"关闭成功提示":"关闭领取记录");
        Frame.Node structural=popupClose(f,success);if(structural!=null){d.tap(f,structural);return;}
        List<Frame.Node> closes=f.find("关闭",null,true);
        if(closes.size()==1){d.tap(f,closes.get(0));return;}
        double[] point=d.template(f,end()?(success?"endfield-success-close.png":"endfield-record-close.png"):kuro()&&f.has("《战双帕弥什》每日签到")?(success?"punishing-success-close.png":"punishing-record-close.png"):kuro()?(success?"kuro-success-close.png":"kuro-record-close.png"):(success?"skland-success-close.png":"skland-record-close.png"),new double[]{0,.08,1,1},26);
        if(point!=null)d.tap(point[0],point[1]);else{log("图片关闭按钮未匹配，使用系统返回后重新定位");d.back();}
    }
    boolean monthlyPage(Frame f){if(end())return f.has(heading())&&f.has("本月已累计签到")&&!receipt(f)&&!f.has("签到成功");return kuro()?f.has(heading())&&!f.manualMakeup()&&!receipt(f)&&!f.has("签到成功"):f.has("本月已累计签到")&&!receipt(f)&&!f.has("明日签到可获得");}
    boolean successPage(Frame f){return kuro()?f.has("签到成功")&&f.has("游戏内")&&(f.has(heading())||!f.find(role,null,false).isEmpty()):f.has("明日签到可获得")&&f.has("本月已累计签到");}
    boolean loading(Frame f){
        if(receipt(f)||successPage(f))return false;
        if(!ww()&&(!f.find("版区",null,true).isEmpty()||arknightsBoard(f)))return false;
        if(kuro()&&!f.find(null,"com.kurogame.kjq:id/tv_wiki",true).isEmpty())return false;
        boolean heading=kuro()?(f.has(ww()?"签到奖励":"每日补给")||f.has(heading())):end()?f.has(heading()):f.has("签到福利");
        if(!heading||f.has(kuro()?"月累计签到":"本月已累计签到"))return false;
        int words=0;for(Frame.Node n:f.nodes)if(f.visible(n)&&(!n.text.isEmpty()||!n.desc.isEmpty()))words++;return words<=6;
    }
    boolean waitLoading(Frame f)throws Exception{
        if(!loading(f)){loadingSince=-1;return false;}
        long now=clock.now();if(loadingSince<0){loadingSince=now;nextLoadingLog=now;}
        if(now-loadingSince>=60000)throw new PageNotReady("签到页面持续加载超过一分钟，网络可能不稳定");
        if(now>=nextLoadingLog){log("等待签到页面加载（"+((now-loadingSince)/1000)+"秒），保留当前页面");nextLoadingLog=now+12000;}
        d.checkpoint();clock.sleep(1500);d.checkpoint();return true;
    }
    void leaveOtherGame(Frame f,String title)throws Exception{
        if(receipt(f))f=closeReceipt(f);
        if(!f.has(title)){prefetched=f;return;}
        for(int attempt=0;attempt<2;attempt++){
            Frame.Node back=f.pageBack(title);log("返回社区，切换游戏");
            if(back!=null)d.tap(f,back);else d.back();
            for(long end=clock.now()+4000;clock.now()<end;){
                f=frame("leaving-game");if(!f.has(title)){prefetched=f;return;}clock.sleep(500);
            }
        }
        if(communityResets++>=1)throw new NavigationNotReady("上一游戏页面无法退出，请稍后重试");
        log("网页返回未响应，重新打开社区首页");d.reopenCommunity(game);
        startupDeadline=clock.now()+10000;splashSince=-1;loadingSince=-1;identityChecked=false;roleVerified=false;kuroRoleExpected=false;identityAttempts=0;
    }
    void returnFromUnknown(int backs)throws Exception{if(backs>=4)throw new Exception("已返回四次，仍未找到游戏签到入口，请分享诊断包");log("当前为其他页面，返回上一层定位签到入口 "+(backs+1)+"/4");d.back();}
    Frame awaitClaim()throws Exception{
        Frame f=null;int i=0;for(long end=clock.now()+30000;clock.now()<end;i++){f=frame("after-claim-wait-"+i);if(receipt(f)||f.has("签到成功")||f.has("领取成功")||f.has("明日签到可获得"))return f;log("等待签到响应");clock.sleep(1500);}return f;
    }
    void markSubmitted(Frame f){submitted=true;d.submitted(game,f);log("领取操作已提交；后续仅复查官方记录");}
    void guardRepeat()throws Exception{if(submitted)throw new Pending("已有领取提交，今日官方记录尚未确认；本轮不再次领取，请稍后核验",false);if(previousConfirmed)throw new Exception("本轮尚未查到今日记录，保留此前成功结果，请稍后核验");}
    void verifiedUnclaimed(Frame f)throws Exception{guardRepeat();Store.save(d.service,game,d.date,role,"unclaimed","今日暂无官方领取记录，请点击一键签到领取",f.evidence);log("今日暂无领取记录；本轮只核验，不领取奖励");}
    void success(Frame f)throws Exception{d.checkpoint();Store.save(d.service,game,d.date,role,"success","当天游戏领取记录确认成功",f.evidence);log("已确认今天的游戏签到");}
    void run()throws Exception{
        for(int attempt=0;attempt<3;attempt++){
            try{d.launch(game);prefetched=null;startupDeadline=clock.now()+10000;splashSince=-1;loadingSince=-1;roleVerified=false;identityChecked=false;identityServer="";kuroRoleExpected=false;kuroWebExpected=false;identityAttempts=0;execute();return;}
            catch(WebContentRestart e){d.checkpoint();if(attempt>=2)throw new NavigationNotReady("网页控件恢复未完成，请重新打开社区后重试");log("社区已重开，重新定位并核对角色");continue;}
            catch(RunOrder.Switch prefer){throw prefer;}
            catch(Pending p){throw p;}
            catch(Unavailable e){if(e.launcher()&&attempt==0){log("App 返回桌面，等待后重开一次");clock.sleep(3000);continue;}throw e;}
            catch(Exception e){d.checkpoint();if(!submitted&&e instanceof PageNotReady&&!(e instanceof NavigationNotReady)&&attempt==0){log("网络页面未就绪，返回后重新打开一次");d.back();continue;}if(e instanceof NavigationNotReady||!submitted||attempt==2){if(submitted)throw new Pending("领取已提交，但记录核验未完成："+e.getMessage(),false);throw e;}log("领取后页面未就绪，重新打开只核验记录："+e.getMessage());d.back();}
        }
    }
    boolean rowHas(Frame f,String entry,String peer){
        List<Frame.Node> a=f.find(entry,null,true),b=f.find(peer,null,true);return a.size()==1&&b.size()==1&&Math.abs(a.get(0).rect.top-b.get(0).rect.top)<Math.max(a.get(0).rect.height(),b.get(0).rect.height())*.8;
    }
    boolean arknightsBoard(Frame f){
        return rowHas(f,"签到福利","历程报告")&&rowHas(f,"签到福利","集成战略")
                ||rowHas(f,"签到福利","工具箱")&&(rowHas(f,"签到福利","活动战绩")||rowHas(f,"签到福利","药剂模拟")||rowHas(f,"签到福利","更新福利")||rowHas(f,"签到福利","限时任务"))
                ||Store.pkg(Store.AK).equals(f.pkg)&&toolsEntry(f,"签到福利")!=null&&!endfieldBoard(f)
                &&rowHas(f,"签到福利","卫戍战绩")&&rowHas(f,"签到福利","卫戍攻略");
    }
    boolean endfieldBoard(Frame f){return rowHas(f,"每日签到","游戏数据");}
    Frame.Node toolsEntry(Frame f,String text){
        List<Frame.Node> tabs=f.find("版区",null,true),entries=f.find(text,null,true);if(tabs.size()!=1||entries.size()!=1)return null;
        Frame.Node tab=tabs.get(0),entry=entries.get(0);if(tab.rect.top>f.height*.16||entry.rect.top<tab.rect.bottom+f.height*.025||entry.rect.bottom>f.height*.42||entry.rect.width()>f.width*.3)return null;
        Set<String> peers=new HashSet<>();for(Frame.Node n:f.nodes)if(f.visible(n)&&!n.text.isEmpty()&&n.text.length()<=14&&n.rect.width()<f.width*.3&&Math.abs(n.rect.top-entry.rect.top)<entry.rect.height()*.7)peers.add(n.text);
        return peers.size()>=3?entry:null;
    }
    boolean toolsVisible(Frame f){for(String title:Arrays.asList("签到福利","每日签到","工具箱","游戏数据","限时任务","开拓日志","常驻计划","配队工具"))if(toolsEntry(f,title)!=null)return true;return false;}
    List<Frame.Node> boardToolScope(Frame f){
        List<Frame.Node> boards=f.find("版区",null,true),labels=new ArrayList<>(),scope=new ArrayList<>();if(boards.size()!=1||boards.get(0).rect.top>f.height*.16)return scope;
        Set<String> known=new HashSet<>(Arrays.asList("签到福利","每日签到","工具箱","游戏数据","限时任务","开拓日志","常驻计划","配队工具","养成计算器","集成战略"));
        Frame.Node anchor=null;
        for(Frame.Node n:f.nodes)if(TextControls.inside(f,n)&&!n.text.isEmpty()&&n.text.length()<=14&&n.rect.width()<f.width*.3&&n.rect.top>boards.get(0).rect.bottom+f.height*.025&&n.rect.bottom<f.height*.42){labels.add(n);if(known.contains(n.text)&&(anchor==null||n.rect.top<anchor.rect.top))anchor=n;}
        if(anchor==null)return scope;int peers=0;for(Frame.Node n:labels)if(Math.abs(n.rect.top-anchor.rect.top)<anchor.rect.height()*.7)peers++;if(peers<2)return scope;
        for(Frame.Node n:f.nodes)if(TextControls.inside(f,n)&&n.rect.width()>f.width*.035&&n.rect.width()<f.width*.3&&n.rect.height()>=anchor.rect.height()*.6&&n.rect.height()<=anchor.rect.height()*1.5&&Math.abs(n.rect.top-anchor.rect.top)<anchor.rect.height()*.7)scope.add(n);
        return scope;
    }
    Frame.Node boardCheckin(Frame f,BoardState state)throws Exception{
        String name=end()?"每日签到":"签到福利";Frame.Node nativeEntry=toolsEntry(f,name);if(nativeEntry!=null)return nativeEntry;
        if(!state.picked||(end()?arknightsBoard(f):endfieldBoard(f)))return null;
        return TextControls.find(d,f,name,boardToolScope(f),8,false,true);
    }
    Frame.Node liveBoardEntry(Frame f,Frame.Node before){
        if(end()?arknightsBoard(f):endfieldBoard(f))return null;Frame.Node nativeEntry=toolsEntry(f,end()?"每日签到":"签到福利");
        return nativeEntry!=null?nativeEntry:TextControls.live(f,end()?"每日签到":"签到福利",boardToolScope(f),before);
    }
    static final class BoardState {int tabs,icons,entries,scans;long lastAction=-1;boolean picked,waiting;}
    static List<Frame.Node> boardIcons(Frame f){
        List<Frame.Node> boards=f.find("版区",null,true),out=new ArrayList<>();if(boards.size()!=1||boards.get(0).rect.top>f.height*.16)return out;
        double bottom=f.height*.26;for(String s:Arrays.asList("签到福利","每日签到","工具箱","游戏数据","限时任务"))for(Frame.Node n:f.find(s,null,true))if(n.rect.top>boards.get(0).rect.bottom)bottom=Math.min(bottom,n.rect.top);
        for(Frame.Node n:f.nodes)if(f.visible(n)&&n.clickable&&n.rect.left>=0&&n.rect.right<=f.width&&n.rect.top>=boards.get(0).rect.bottom&&n.rect.bottom<=bottom&&n.rect.width()>=f.width*.035&&n.rect.width()<=f.width*.14&&n.rect.height()>=n.rect.width()*.8&&n.rect.height()<=n.rect.width()*1.25)out.add(n);
        if(out.isEmpty())return out;double top=out.stream().mapToInt(n->n.rect.top).min().getAsInt();out.removeIf(n->Math.abs(n.rect.top-top)>f.width*.025);out.sort(Comparator.comparingInt(n->n.rect.left));return out;
    }
    static Frame.Node boardIconAt(Frame f,double x,double y){
        Frame.Node match=null;for(Frame.Node n:boardIcons(f))if(n.rect.left<x&&x<n.rect.right&&n.rect.top<y&&y<n.rect.bottom){if(match!=null)return null;match=n;}return match;
    }
    void scanBoardIcons(Frame f,BoardState state)throws Exception{
        List<Frame.Node> row=boardIcons(f);if(row.isEmpty())throw new NavigationNotReady("游戏图标栏尚未识别，请检查版区页面后重试");
        if(state.scans>=4)throw new NavigationNotReady("未找到"+(end()?"终末地":"明日方舟")+"首页入口，请检查版区订阅或页面加载后重试");
        Frame.Node first=row.get(0);double y=(first.rect.top+first.rect.bottom)/2.0;boolean right=state.scans>=2;
        log("查找目标游戏图标");d.swipe(right?f.width*.08:f.width*.82,y,right?f.width*.82:f.width*.08,y);state.scans++;state.waiting=true;clock.sleep(700);
    }
    boolean waitBoardWeb(Frame f,BoardState state)throws Exception{
        if(state.entries==0||f.find(null,"com.hypergryph.skland:id/webViewContainer",true).isEmpty())return false;
        for(Frame.Node n:f.nodes)if(f.visible(n)){String text=Frame.norm(n.text),desc=Frame.norm(n.desc);if(!desc.isEmpty()||!text.isEmpty()&&!text.equals("网络连接错误")&&!text.equals("加载中")&&!text.equals("正在加载"))return false;}
        long now=clock.now();if(loadingSince<0){loadingSince=now;nextLoadingLog=now;}if(now-loadingSince>=60000)throw new PageNotReady("官方签到网页持续加载或网络错误超过一分钟，请稍后核验");
        if(now>=nextLoadingLog){log("等待官方签到网页加载，保留当前页面");nextLoadingLog=now+12000;}d.checkpoint();clock.sleep(1500);d.checkpoint();return true;
    }
    boolean boardWait(BoardState state)throws Exception{if(state.lastAction>=0&&clock.now()-state.lastAction<10000){state.waiting=true;clock.sleep(1000);return true;}return false;}
    boolean navigateBoard(Frame f,BoardState state)throws Exception{
        state.waiting=false;String entryName=end()?"每日签到":"签到福利";
        if(!toolsVisible(f)&&homeScroll.restore(f,HomeScroll.SKLAND)){state.waiting=true;return true;}
        boolean known=end()?endfieldBoard(f):arknightsBoard(f);Frame.Node entry=boardCheckin(f,state);
        if(known||state.picked&&entry!=null&&!(end()?arknightsBoard(f):endfieldBoard(f))){
            if(state.entries>0&&boardWait(state))return true;if(state.entries>=2)throw new NavigationNotReady("游戏签到入口未响应，请稍后重试");
            log("进入游戏签到入口");boolean sent=true;if(entry!=null)sent=actions.tap(f,entry,live->liveBoardEntry(live,entry));else d.text(f,entryName,null);if(sent){observer.known=true;state.entries++;state.lastAction=clock.now();}return true;
        }
        if(boardWait(state))return true;
        List<Frame.Node> boards=f.find("版区",null,true);if(boards.size()!=1)return false;
        if(!toolsVisible(f)&&!state.picked){
            if(state.tabs>0&&boardWait(state))return true;if(state.tabs++>=2)throw new NavigationNotReady("森空岛版区工具尚未加载");
            log("进入森空岛版区");d.tap(f,boards.get(0));state.lastAction=clock.now();return true;
        }
        if(state.icons>0&&boardWait(state))return true;if(state.icons>=2)throw new NavigationNotReady("游戏版区切换未完成，请稍后重试");
        List<Frame.Node> row=boardIcons(f);if(row.isEmpty())throw new NavigationNotReady("游戏图标栏尚未识别，请检查版区页面后重试");
        double top=row.get(0).rect.top,bottom=row.get(0).rect.bottom;for(Frame.Node n:row){top=Math.min(top,n.rect.top);bottom=Math.max(bottom,n.rect.bottom);}
        double[] icon=d.template(f,end()?"endfield-icon.png":"arknights-icon.png",new double[]{0,top/f.height,1,bottom/f.height},24);
        if(icon==null){scanBoardIcons(f,state);return true;}
        Frame.Node target=boardIconAt(f,icon[0],icon[1]);if(target==null)throw new NavigationNotReady("目标游戏图标位置不明确，请分享诊断包");
        log(end()?"切换终末地版区":"切换明日方舟版区");
        if(actions.tap(f,target,live->boardIconAt(live,icon[0],icon[1]))){state.icons++;state.picked=true;state.lastAction=clock.now();}return true;
    }
    Frame navigateEndfield()throws Exception{
        int unknown=0,backs=0;BoardState board=new BoardState();
        for(int step=0;step<24;step++){
            Frame f=frame("navigate");if(handleAd(f))continue;if(waitEmptyStartup(f)){step--;continue;}if(waitBoardWeb(f,board)){step--;continue;}
            if(f.has("未成年人模式")&&f.has("开启未成年人模式")){d.text(f,"我知道了",null);continue;}
            if(!f.has(heading())&&f.has("本月已累计签到")&&f.has("角色区服：")){leaveOtherGame(f,"角色区服：");continue;}
            if(RoleChoice.panel(f)){if(!f.has(heading()))throw new Exception("角色页游戏身份不符");selectRole(f);continue;}
            if(f.has(heading())){
                if(receipt(f)){if(discoverOnly){closePopup(f,false);continue;}role(f);if(!identityChecked){closePopup(f,false);continue;}f=waitReceipt(f);if(readReceipt(f)){success(f);return f;}if(verifyOnly){verifiedUnclaimed(f);return f;}closePopup(f,false);continue;}
                if(successPage(f)){closeSuccess(f);continue;}
                if(f.has("本月已累计签到")){if(ensureIdentity(f))continue;role(f);return f;}
                if(waitLoading(f)){step--;continue;}throw new PageNotReady("终末地签到内容尚未加载完成");
            }
            if(navigateBoard(f,board)){if(board.waiting)step--;continue;}
            if(++unknown%2==0)returnFromUnknown(backs++);else clock.sleep(1800);
        }throw new PageNotReady("终末地签到页面尚未就绪");
    }
    Frame.Node nextReward(Frame f,int before)throws Exception{
        if(!monthlyPage(f))throw new Exception("签到页面已变化");role(f);if(count(f)!=before)throw new Exception("累计签到已变化，请先核验记录");int day=RewardDay.next(d.date,before);
        return RewardTarget.card(f,kuro()?monthly(f).descendants():f.nodes,day);
    }
    boolean submitReward(Frame f,Frame.Node target,int before)throws Exception{
        guardRepeat();nextReward(f,before);
        return actions.claim(f,target,live->{Frame.Node card=nextReward(live,before);if(target.text.equals("领")){List<Frame.Node> marks=new ArrayList<>();for(Frame.Node n:card.descendants())if(n.text.equals("领")&&live.visible(n))marks.add(n);return marks.size()==1?marks.get(0):null;}return target.text.matches("第\\d+天")?RewardTarget.label(card,before+1):card;},()->{d.checkpoint();guardRepeat();markSubmitted(f);log("领取今日游戏奖励");});
    }
    void endfield()throws Exception{
        Frame f=navigateEndfield();if(receipt(f))return;Frame record=openReceipt(f);if(readReceipt(record)){success(record);return;}if(verifyOnly){verifiedUnclaimed(record);return;}f=closeReceipt(record);if(!monthlyPage(f))f=navigateEndfield();if(receipt(f))return;guardRepeat();role(f);int before=count(f);RewardDay.next(d.date,before);
        for(int i=0;i<8;i++){
            List<Frame.Node> targets=f.find("第"+(before+1)+"天",null,true);
            if(targets.size()==1){Frame.Node label=targets.get(0),card=nextReward(f,before);RewardTarget.endfieldProbe(f,before,card);log("按累计天数定位下一天奖励，尝试领取一次");if(!submitReward(f,label,before)){f=frame("claim-stable");continue;}f=awaitClaim();if(successPage(f))closeSuccess(f);f=navigateEndfield();if(receipt(f))return;record=openReceipt(f);if(!readReceipt(record))throw new Pending("终末地领取已提交，今日记录待更新",false);success(record);return;}
            List<Frame.Node> expand=f.find("查看全部奖励",null,true);if(expand.size()==1)d.tap(f,expand.get(0));else d.swipe(f,true);f=frame("monthly");role(f);
        }throw new Exception("终末地下一天奖励未找到");
    }
    Frame navigateArknights()throws Exception{
        Frame f=null;boolean ready=false;int loads=0,unknown=0,backs=0;BoardState board=new BoardState();
        for(int step=0;step<16;step++){
            f=frame("navigate");
            if(waitEmptyStartup(f)){step--;continue;}
            if(waitBoardWeb(f,board)){step--;continue;}
            if(f.has("《明日方舟：终末地》每日签到工具")){leaveOtherGame(f,"《明日方舟：终末地》每日签到工具");continue;}
            if(RoleChoice.panel(f)){selectRole(f);continue;}
            if(waitLoading(f)){loads++;step--;continue;}
            if(f.has("未成年人模式")&&f.has("开启未成年人模式")&&f.find("我知道了",null,true).size()==1){d.text(f,"我知道了",null);continue;}
            if(receipt(f)){if(discoverOnly||!identityChecked){closePopup(f,false);continue;}f=waitReceipt(f);if(readReceipt(f)){success(f);return f;}if(verifyOnly){verifiedUnclaimed(f);return f;}f=closeReceipt(f);}
            if(successPage(f)){log("关闭残留签到成功页，重新查询今日记录");closeSuccess(f);continue;}
            if(f.has("本月已累计签到")){if(ensureIdentity(f))continue;role(f);ready=true;break;}
            if(handleAd(f))continue;
            if(navigateBoard(f,board)){if(board.waiting)step--;continue;}
            if(++unknown%2==0){returnFromUnknown(backs++);}else clock.sleep(1800);
        }
        if(!ready){if(loads>0)throw new PageNotReady("森空岛签到页面仍未加载完成");throw new Exception("森空岛页面无法识别，已保存本地证据");}
        return f;
    }
    void arknights()throws Exception{
        Frame f=navigateArknights();if(receipt(f))return;
        Frame receipt=openReceipt(f);if(readReceipt(receipt)){success(receipt);return;}if(verifyOnly){verifiedUnclaimed(receipt);return;}guardRepeat();f=closeReceipt(receipt);if(!monthlyPage(f))f=navigateArknights();if(receipt(f))return;role(f);guardRepeat();
        int before=count(f);RewardDay.next(d.date,before);
        for(int attempt=0;;attempt++){Frame.Node card=nextReward(f,before);List<Frame.Node> claims=new ArrayList<>();for(Frame.Node n:card.descendants())if(n.text.equals("领")&&f.visible(n))claims.add(n);if(claims.size()>1)throw new Exception("领取标记不唯一");Frame.Node claim=claims.size()==1?claims.get(0):card;if(claims.isEmpty())log("按累计天数定位下一天奖励，尝试领取一次");if(submitReward(f,claim,before))break;if(attempt>=3)throw new NavigationNotReady("奖励卡片持续移动");f=frame("claim-stable");}
        f=awaitClaim();
        if(f.has("明日签到可获得")||f.has("签到成功")||f.has("领取成功")){closeSuccess(f);f=frame("success-closed");}
        if(!monthlyPage(f)&&!receipt(f))f=navigateArknights();if(receipt(f)){if(readReceipt(f)){success(f);return;}throw new Pending("领取后今日记录尚未更新",false);}receipt=openReceipt(f);if(!readReceipt(receipt))throw new Pending("领取后今日记录尚未更新，下次先查记录",false);success(receipt);
    }
    void closeSuccess(Frame f)throws Exception{closePopup(f,true);}
    Frame.Node monthly(Frame f)throws Exception{
        Frame.Node heading=null;for(Frame.Node n:f.nodes)if(n.text.matches(".*\\d+月累计签到.*")){if(heading!=null)throw new Exception("月签到区域不明确");heading=n;}
        if(heading==null)throw new Exception("没有月签到标题");
        for(Frame.Node p=heading.parent;p!=null;p=p.parent){boolean days=false,event=false;for(Frame.Node n:p.descendants()){days|=n.text.matches("第\\d+天");event|=n.text.contains("限时签到活动");}if(days){if(event)break;return p;}}
        throw new Exception("无法区分月签到与限时活动");
    }
    boolean pgrHighlighted(Frame f,Frame.Node wanted)throws Exception{
        if(!game.equals(Store.PGR)||!monthlyPage(f))return false;
        Set<Frame.Node> active=new LinkedHashSet<>();for(Frame.Node n:monthly(f).descendants())if(f.visible(n)&&n.text.matches("第\\d+天")&&n.parent!=null&&RewardVisuals.pgrOutline(f,n.parent.rect))active.add(n.parent);
        return active.size()==1&&active.contains(wanted);
    }
    boolean kuroClaimBadge(Frame f,Frame.Node card)throws Exception{
        android.graphics.Rect bounds=card.rect;
        double margin=f.width*40/900.0;
        double[] region={Math.max(0,bounds.left/(double)f.width),Math.max(0,(bounds.top-margin)/f.height),
                Math.min(1,(bounds.right+margin/2)/f.width),Math.min(1,bounds.bottom/(double)f.height)};
        try{
            return d.template(f,game.equals(Store.PGR)?"punishing-claim-badge.png":"kuro-claim-badge.png",region,28)!=null
                    ||pgrHighlighted(f,card);
        }catch(PageObserver.BlankScreenshot blank){
            return false;
        }
    }
    private boolean kuroNetworkFrame(Frame frame) {
        return Store.pkg(Store.WW).equals(frame.pkg) && !frame.sensitive() && !frame.agreement();
    }

    private Frame.Node kuroNetworkControl(Frame frame, String id, String text) {
        List<Frame.Node> nodes = frame.find(text, "com.kurogame.kjq:id/" + id, true);
        return nodes.size() == 1 && TextControls.inside(frame, nodes.get(0)) ? nodes.get(0) : null;
    }

    private boolean kuroWebNetworkError(Frame frame) {
        if (!kuroNetworkFrame(frame)
                || kuroNetworkControl(frame, "tv_text", ww() ? "签到奖励" : "每日补给") == null
                || frame.find("网页无法打开", null, true).size() != 1) return false;
        return frame.nodes.stream().anyMatch(node -> frame.visible(node)
                && node.normalizedText().matches("net::ERR_[A-Z0-9_]+"));
    }

    private boolean kuroHomeNetworkError(Frame frame) {
        Frame.Node error = kuroNetworkControl(frame, "error_tv", null);
        return kuroNetworkFrame(frame) && error != null
                && error.normalizedText().startsWith("网络出问题")
                && kuroNetworkControl(frame, "no_net_back", null) != null;
    }

    private Frame.Node kuroNetworkAction(Frame frame, boolean web) {
        if (web ? !kuroWebNetworkError(frame) : !kuroHomeNetworkError(frame)) return null;
        Frame.Node button = web ? kuroNetworkControl(frame, "btn_close", null)
                : kuroNetworkControl(frame, "rv_refresh", "重试");
        return button != null && button.clickable ? button : null;
    }

    private boolean kuroWebClosed, kuroHomeRetried;
    private boolean recoverKuroNetwork(Frame frame) throws Exception {
        boolean web = kuroWebNetworkError(frame);
        if (!web && !kuroHomeNetworkError(frame)) return false;
        String message = web ? "库街区签到网页网络连接失败" : "库街区社区网络连接失败";
        Frame.Node button = kuroNetworkAction(frame, web);
        if (button == null || (web ? kuroWebClosed : kuroHomeRetried)) {
            throw new NavigationNotReady(message + "，请检查网络后重试");
        }
        if (actions.tap(frame, button, live -> clock.now() < deadline ? kuroNetworkAction(live, web) : null)) {
            if (web) kuroWebClosed = true;
            else kuroHomeRetried = true;
            log(web ? "签到网页网络连接失败，关闭后重新定位入口" : "社区网络连接失败，重试一次");
            clock.sleep(2000);
            d.checkpoint();
        }
        return true;
    }

    Frame navigateWuthering()throws Exception{
        Frame f=null;boolean ready=false;int loads=0,unknown=0,backs=0,homeActions=0,rewardActions=0;KuroState navigation=new KuroState();
        for(int step=0;step<18;step++){
            f=frame("navigate");
            if(ww()&&f.has("《战双帕弥什》每日签到")||!ww()&&f.has("《鸣潮》每日签到工具")){kuroRoleExpected=false;leaveOtherGame(f,ww()?"《战双帕弥什》每日签到":"《鸣潮》每日签到工具");continue;}
            if(actions.dismissTeen(f))continue;
            if(closeCommunityNotice(f))continue;
            if(handleAd(f))continue;
            if(recoverKuroNetwork(f))continue;
            Frame.Node adClose=UiActions.kuroAdClose(f);
            if(adClose!=null){actions.tap(f,adClose,UiActions::kuroAdClose);continue;}
            if(waitEmptyStartup(f)){step--;continue;}
            if(waitLoading(f)){loads++;step--;continue;}
            if(navigateKuroHome(f,navigation)){if(navigation.waiting)step--;continue;}
            if(receipt(f)){if(discoverOnly||!identityChecked){closePopup(f,false);continue;}f=waitReceipt(f);if(readReceipt(f)){success(f);return f;}if(verifyOnly){verifiedUnclaimed(f);return f;}f=closeReceipt(f);}
            if(successPage(f)){log("关闭残留签到成功页，重新查询今日记录");closeSuccess(f);continue;}
            if(RoleChoice.panel(f)){selectRole(f);continue;}
            if(f.has(heading())){if(ensureIdentity(f))continue;role(f);f=prepareTextRecord(f);ready=true;break;}
            Frame.Node reward=kuroSupply(f,true);
            if(reward!=null){
                if(rewardActions>=3)throw new PageNotReady("签到奖励入口点击后页面仍未变化");
                if(!actions.tap(f,reward,live->TextControls.live(live,ww()?"签到奖励":"每日补给",kuroTools(live),reward))){continue;}
                rewardActions++;kuroRoleExpected=true;kuroWebExpected=true;log("进入游戏签到入口");continue;
            }
            List<Frame.Node> home=f.find("首页","com.kurogame.kjq:id/text",true);if(home.size()==1&&homeActions++<2){d.tap(f,home.get(0));continue;}
            if(step<4&&!f.has("首页")){log("等待开屏页面结束");clock.sleep(3000);continue;}
            if(++unknown%2==0){returnFromUnknown(backs++);}else clock.sleep(1800);
        }
        if(!ready){if(loads>0)throw new PageNotReady("库街区奖励页仍未加载完成");throw new Exception("库街区页面无法识别，已保存本地证据");}
        return f;
    }
    void wuthering()throws Exception{
        Frame f=navigateWuthering();if(receipt(f))return;
        Frame receipt=openReceipt(f);if(readReceipt(receipt)){success(receipt);return;}if(verifyOnly){verifiedUnclaimed(receipt);return;}f=closeReceipt(receipt);if(!monthlyPage(f))f=navigateWuthering();if(receipt(f))return;guardRepeat();int before=count(f);RewardDay.next(d.date,before);
        for(int step=0;step<9;step++){
            role(f);Frame.Node section=monthly(f);List<Frame.Node> nodes=section.descendants(),target=new ArrayList<>();int maxDay=0;Frame.Node expand=null;
            for(Frame.Node n:nodes){Matcher m=Pattern.compile("第(\\d+)天").matcher(n.text);if(m.matches())maxDay=Math.max(maxDay,Integer.parseInt(m.group(1)));if(n.text.equals("第"+(before+1)+"天")&&f.visible(n))target.add(n);if(n.text.equals("展开查看更多")&&f.visible(n))expand=n;}
            if(target.size()==1){Frame.Node label=target.get(0);if(label.parent==null)throw new Exception("奖励卡片结构异常");if(!kuroClaimBadge(f,label.parent)){nextReward(f,before);log("按累计天数定位下一天奖励，尝试领取一次");}if(!submitReward(f,label,before)){f=frame("claim-stable");continue;}f=awaitClaim();if(receipt(f)){if(readReceipt(f)){success(f);return;}throw new Exception("领取后记录待更新");}if(f.has("签到成功")||f.has("领取成功")){closeSuccess(f);f=frame("success-closed");}if(!monthlyPage(f))f=navigateWuthering();if(receipt(f))return;f=prepareTextRecord(f);receipt=openReceipt(f);if(!readReceipt(receipt))throw new Exception("今日领取记录尚未更新");success(receipt);return;}
            if(before+1>maxDay&&expand!=null)d.tap(f,expand);else d.swipe(f,true);f=frame("monthly");
        }
        throw new Exception("未找到下一个月签到奖励");
    }
}
