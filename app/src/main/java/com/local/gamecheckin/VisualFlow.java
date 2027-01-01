package com.local.gamecheckin;
import java.util.*;import java.util.regex.*;
/** Conservative screenshot backend for the same identity/receipt/submit policy. */
final class VisualFlow {
    static final class NativeReady extends Exception{final Frame frame;final boolean identityVerified;NativeReady(Frame f,boolean identity){frame=f;identityVerified=identity;}}
    final PhoneDevice d;final String game,role,server,uid;final boolean verifyOnly,discoverOnly,previous,handoff;final Waiter.Clock clock;final long deadline;final UiActions actions;boolean submitted,identity,queried;int backActions,roleActions;
    VisualFlow(PhoneDevice d,String game,boolean verify,boolean discover,boolean identity,Waiter.Clock clock,long deadline){this(d,game,verify,discover,identity,clock,deadline,true);}
    VisualFlow(PhoneDevice d,String game,boolean verify,boolean discover,boolean identity,Waiter.Clock clock,long deadline,boolean handoff){this.d=d;this.game=game;this.verifyOnly=verify;discoverOnly=discover;this.identity=identity;this.clock=clock;this.deadline=deadline;this.handoff=handoff;actions=new UiActions(d,clock);role=d.roles.get(game);server=d.bindingServer(game);uid=d.bindingUid(game);submitted=d.wasSubmitted(game);previous=d.wasConfirmed(game);}
    void guard()throws Exception{d.checkpoint();if(clock.now()>=deadline)throw new GameFlow.NavigationNotReady("截图签到检查超时，请稍后核验");}
    ScreenText header(PageEvidence page){ScreenText found=null;if(role==null||role.isEmpty())return null;for(ScreenText t:page.words)if(t.confidence>=.98&&t.bounds.top<page.height*.34&&(t.text.equals(Frame.norm(role))||Store.mihoyo(game)&&t.text.matches(Pattern.quote(Frame.norm(role))+"\\d{1,2}级"+Pattern.quote(server)))){if(found!=null)return null;found=t;}return found;}
    ScreenText choice(PageEvidence page){
        if(!page.gameProven||page.state!=PageEvidence.State.ROLE||role==null||role.isEmpty())return null;ScreenText found=null;
        for(ScreenText name:page.words)if(name.confidence>=.98&&(name.text.equals(Frame.norm(role))||Store.mihoyo(game)&&name.text.matches(Pattern.quote(Frame.norm(role))+"\\d{1,2}级.*"))){
            boolean region=server.isEmpty()||Store.mihoyo(game)&&name.text.endsWith(server),identifier=uid.isEmpty();int identifiers=0;double rowBottom=name.bounds.bottom+name.bounds.height()*4.0;
            for(ScreenText peer:page.words)if(peer.confidence>=.98&&peer.bounds.top>=name.bounds.top-name.bounds.height()*.3&&peer.bounds.bottom<=rowBottom){region|=peer.text.equals(server)||peer.text.equals("角色区服："+server)||peer.text.matches(Pattern.quote(server)+"[·.。]\\d{1,2}级");if(peer.text.matches("(?:玩家)?UID[：:]?\\d{5,}")){identifiers++;identifier|=peer.text.equals("UID"+uid)||peer.text.equals("玩家UID："+uid);}}
            if(region&&identifier&&(uid.isEmpty()||identifiers==1)){if(found!=null)return null;found=name;}
        }return found;
    }
    ScreenText day(PageEvidence page,int before)throws Exception{
        if(page.state!=PageEvidence.State.SIGNIN||header(page)==null||page.count(d.date)!=before)return null;int next=RewardDay.next(d.date,before);ScreenText target=null;int labelCount=0;
        for(ScreenText t:page.words)if(t.confidence>=.98&&t.bounds.top>page.height*.3){Matcher match=Pattern.compile("(?:×?\\d+)?第(\\d{1,2})天").matcher(t.text);if(!match.matches())continue;int number=Integer.parseInt(match.group(1));if(number<1||number>31)continue;labelCount++;if(number==next){if(target!=null)return null;target=t;}}
        return labelCount>=2?target:null;
    }
    void back()throws Exception{if(++backActions>3)throw new GameFlow.NavigationNotReady("截图页面返回未响应，请手动关闭提示后继续");guard();d.back();}
    boolean tap(Frame f,ScreenText t,PhoneDevice.VisualTarget target,UiActions.Submission save)throws Exception{if(t==null)throw new GameFlow.NavigationNotReady("截图中的目标文字不唯一或身份尚未确认");guard();boolean sent=d.tapVisual(f,t,game,target,save);if(sent)actions.moving=0;else{if(++actions.moving>=4)throw new GameFlow.NavigationNotReady("截图目标持续变化，请稍后重试");d.service.log("等待截图目标稳定");clock.sleep(250);}return sent;}
    void run(Frame frame,PageEvidence page)throws Exception{
        if(discoverOnly)throw new GameFlow.NavigationNotReady("网页控件不可读，暂不能完整读取角色，请重新打开社区后再绑定");
        int before=-1;boolean inspect=true,rolePicked=false;long stage=clock.now(),openingSince=-1,roleSince=-1;String unclaimedProof="";int unclaimedReads=0;
        for(int step=0;step<18;step++){
            guard();if(!page.gameProven||page.state==PageEvidence.State.BLOCKED)throw new GameFlow.NavigationNotReady("截图页面身份或弹窗无法确认，请手动检查后继续");
            if(page.state==PageEvidence.State.ROLE){if(rolePicked){if(clock.now()-stage>=10000)throw new GameFlow.NavigationNotReady("角色选择尚未关闭，请手动确认后继续");clock.sleep(1000);step--;}else{ScreenText selected=choice(page);if(tap(frame,selected,e->choice(e),null)){identity=true;inspect=true;rolePicked=true;stage=clock.now();}}}
            else if(page.state==PageEvidence.State.SIGNIN){
                if(header(page)==null)throw new GameFlow.NavigationNotReady("截图角色不可读或与绑定不符，请重新读取角色");
                if(!identity){
                    if(page.identity(role,server,uid))identity=true;
                    else{if(roleActions>0){if(clock.now()-roleSince>=30000)throw new GameFlow.NavigationNotReady("截图角色列表加载超时");clock.sleep(1000);step--;}else if(tap(frame,header(page),e->e.state==PageEvidence.State.SIGNIN?header(e):null,null)){roleActions++;roleSince=clock.now();}}
                }
                if(identity){
                    if(inspect){if(openingSince>=0){if(clock.now()-openingSince>=30000)throw new GameFlow.NavigationNotReady("截图领取记录加载超时");clock.sleep(1000);step--;}else{ScreenText record=page.unique("领取记录");if(tap(frame,record,e->e.state==PageEvidence.State.SIGNIN&&header(e)!=null?e.unique("领取记录"):null,null)){stage=clock.now();openingSince=stage;}}}
                    else{
                        if(submitted)throw new GameFlow.Pending("已有领取提交，今日官方记录尚未确认；本轮不再次领取",false);
                        if(previous)throw new GameFlow.NavigationNotReady("保留此前成功记录，请稍后核验");
                        if(verifyOnly){Store.save(d.service,game,d.date,role,"unclaimed","今日暂无官方领取记录",frame.evidence);return;}
                        if(!queried||before<0)throw new GameFlow.NavigationNotReady("今日官方记录尚未完整核验");final int count=before;final Frame evidence=frame;
                        if(tap(frame,day(page,count),e->clock.now()<deadline?day(e,count):null,()->{guard();if(submitted||d.wasSubmitted(game)||d.wasConfirmed(game))throw new Exception("已有领取依据，停止重复点击");d.submitted(game,evidence);submitted=true;})){inspect=true;stage=clock.now();d.service.log(Store.label(game)+"：领取已提交，复查官方记录");}
                    }
                }
            }else if(page.state==PageEvidence.State.RECEIPT){openingSince=-1;
                if(!identity){back();inspect=true;}
                else{String state;
                    try{state=page.receipt(d.date);}catch(Exception loading){if(clock.now()-stage>=30000)throw new GameFlow.NavigationNotReady("截图中的官方领取记录尚未完整加载");clock.sleep(1000);state=null;}
                    if(state!=null){if(state.equals("success")){guard();Store.save(d.service,game,d.date,role,"success","官方今日领取记录已确认（截图核验）",frame.evidence);return;}
                        if(state.equals("pending"))throw new GameFlow.Pending();StringBuilder proof=new StringBuilder();for(ScreenText word:page.words)if(word.text.matches("\\d{4}[-/].*")||word.text.contains("暂无")||word.text.contains("还没有任何奖品"))proof.append(word.text).append('|');
                        String currentProof=proof.toString();if(currentProof.isEmpty())throw new GameFlow.NavigationNotReady("官方记录尚不能证明今日未领取");if(!currentProof.equals(unclaimedProof)){unclaimedProof=currentProof;unclaimedReads=0;}
                        if(++unclaimedReads>=2){queried=true;back();inspect=false;before=-1;}else clock.sleep(1000);}
                }
            }else if(page.state==PageEvidence.State.SUCCESS){back();inspect=true;}
            else{if(clock.now()-stage>=15000)throw new GameFlow.NavigationNotReady("截图页面内容仍未就绪，请稍后核验");clock.sleep(1000);}
            guard();frame=actions.dismissKuroUpdate(d.snapshot(game+"-visual-check"),()->d.snapshot(game+"-visual-update-closed"));
            frame=actions.dismissReminder(frame,()->d.snapshot(game+"-visual-reminder-closed"),live->live.has(PageEvidence.title(game)));
            if(handoff&&!PageObserver.emptyWeb(frame,true))throw new NativeReady(frame,identity);page=d.screenEvidence(frame,game,true);if(page==null)throw new GameFlow.NavigationNotReady("截图文字组件暂不可用，请稍后核验");
            if(page.state==PageEvidence.State.SIGNIN&&queried&&!inspect)before=page.count(d.date);
        }throw new GameFlow.NavigationNotReady("截图核验步骤已达上限，请稍后重试");
    }
}
