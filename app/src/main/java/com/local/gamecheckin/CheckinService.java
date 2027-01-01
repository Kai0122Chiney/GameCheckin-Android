package com.local.gamecheckin;
import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.content.Intent;
import android.app.KeyguardManager;
import android.widget.Toast;
import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class CheckinService extends AccessibilityService {
    public static volatile CheckinService current;
    RunOverlay overlay;
    volatile String progress="",stopReason="";volatile boolean needsAction;int recoveries,systemWaits;
    final AtomicBoolean busy=new AtomicBoolean(false),cancelled=new AtomicBoolean(false);
    // Screenshot callbacks must not share the blocking automation thread.
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    volatile long connectedAt=-1;
    volatile boolean detached;
    // Android may create a new instance before the old worker closes its files.
    private static final java.util.concurrent.atomic.AtomicReference<CheckinService> retiring=
            new java.util.concurrent.atomic.AtomicReference<>();
    static CheckinService running(){
        CheckinService old=retiring.get();
        if(old!=null&&old.busy.get())return old;
        CheckinService live=current;
        return live!=null&&live.busy.get()?live:null;
    }
    void releaseJob(){
        busy.set(false);
        retiring.compareAndSet(this,null);
    }
    boolean acquireJob(){
        return current==this&&!detached&&running()==null&&busy.compareAndSet(false,true);
    }
    static String accessState(android.content.Context c){return AccessHealth.state(c);}
    static boolean restricted(android.content.Context c){
        return c.getSystemService(android.app.ActivityManager.class).isBackgroundRestricted();
    }
    @Override protected void onServiceConnected(){
        Store.initializeSelection(this);
        if(overlay==null)overlay=new RunOverlay(this);
        CheckinService old=current;
        if(old!=null&&old!=this)old.disconnected("实例更换");
        connectedAt=android.os.SystemClock.elapsedRealtime();
        detached=false;
        current=this;
        Store.log(this,"无障碍服务已连接，"+AccessHealth.snapshot(this));
        if(Reminder.enabled(this))try{Reminder.sync(this);}catch(RuntimeException e){log("重连后恢复提醒失败");}
    }
    private void disconnected(String callback){
        if(current!=this)return;
        long duration=AccessHealth.connectedMs(this);
        boolean active=busy.get();
        detached=true;
        if(active){
            retiring.set(this);
            interruptRun("无障碍服务已断开，任务中断");
        }
        current=null;
        if(overlay!=null)overlay.remove();
        AccessHealth.record(this,duration,System.currentTimeMillis());
        Store.log(this,"无障碍服务已断开，"+callback+"，连接时长="+duration+"ms，任务中="+active+"，"+AccessHealth.snapshot(this));
    }
    @Override public boolean onUnbind(Intent intent){disconnected("解除绑定");return super.onUnbind(intent);}
    @Override public void onConfigurationChanged(android.content.res.Configuration config){super.onConfigurationChanged(config);if(overlay!=null)overlay.retheme();}
    final Object pageSignal=new Object();volatile long windowEpoch,contentEpoch;
    @Override public void onAccessibilityEvent(AccessibilityEvent event){if(!busy.get()||event==null||event.getPackageName()==null||!Store.officialPackage(event.getPackageName().toString()))return;contentEpoch++;if(event.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)windowEpoch++;synchronized(pageSignal){pageSignal.notifyAll();}}
    @Override public void onInterrupt(){if(busy.get()){interruptRun("无障碍服务暂时中断，请重新签到");log(stopReason);}}
    @Override public void onDestroy(){disconnected("服务销毁");worker.shutdownNow();super.onDestroy();}
    void log(String message){Store.log(this,message);if(busy.get()&&!message.startsWith("点击 ")&&!message.startsWith("图片识别耗时：")){progress=message;String shortText=OverlayText.stage(message);if(shortText!=null)main.post(()->{if(busy.get()&&overlay!=null)overlay.text(shortText);});}}
    void cancel(String source){if(!busy.get()||cancelled.getAndSet(true))return;stopReason="已手动停止";log("正在停止，当前读取结束后退出，来源="+source);}
    private void releasePages(){
        if(android.os.Build.VERSION.SDK_INT>=33&&current==this){
            try{clearCache();}catch(RuntimeException ignored){/* Service may have just unbound. */}
        }
    }
    void diagnose(){
        if(!acquireJob())return;
        if(getSystemService(KeyguardManager.class).isKeyguardLocked()){releaseJob();Toast.makeText(this,"请先解锁手机",Toast.LENGTH_LONG).show();return;}
        cancelled.set(false);stopReason="";recoveries=0;systemWaits=0;Store.resetDisplay(this);Store.task(this,"running",true,new String[0],"diagnostic");progress="正在检查截图与页面读取能力";
        new Thread(()->{PhoneDevice device=null;android.graphics.Bitmap image=null;boolean failed=false;
            try{device=new PhoneDevice(this);android.view.accessibility.AccessibilityNodeInfo root=ActiveRoot.read(this);if(root==null)throw new Exception("页面不可读取，请重新开启无障碍服务");int id;String pkg;android.graphics.Rect bounds=new android.graphics.Rect();try{id=root.getWindowId();pkg=String.valueOf(root.getPackageName());root.getBoundsInScreen(bounds);}finally{root.recycle();}if(!pkg.equals(getPackageName()))throw new Exception("请返回助手页面后再运行自检");device.checkpoint();image=device.capture(false,id);device.validateScreen(pkg);PhoneDevice.maskOutside(image,bounds);log("自检：Android "+android.os.Build.VERSION.RELEASE+"，截图 "+image.getWidth()+"×"+image.getHeight());if(PhoneDevice.isBlank(image)&&android.os.Build.VERSION.SDK_INT>=34){image.recycle();image=device.capture(true,id);device.validateScreen(pkg);}device.checkpoint();try(FileOutputStream out=new FileOutputStream(new File(device.directory,"diagnostic.png"))){image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);}if(PhoneDevice.isBlank(image))throw new Exception("系统返回黑屏截图，请分享诊断包排查");log("自检：截图可读取；官方签到流程仍需实际运行确认");}
            catch(Exception e){failed=true;log("自检失败："+e.getMessage());}
            finally{if(image!=null&&!image.isRecycled())image.recycle();if(device!=null)device.close();Store.task(this,RunPolicy.result(cancelled.get(),failed),true,new String[0],"diagnostic",stopReason);Store.endRun();releasePages();releaseJob();}
        },"checkin-diagnostic").start();
    }
    void startRun(boolean verify){startRun(verify,null);}
    void readRoles(String game){startRun(true,game);}
    void startRun(boolean verify,String discoverGame){startRun(verify,discoverGame,false);}
    void resumeRun(){startRun(TaskContinuation.verify(this),null,true);}
    private void startRun(boolean verify,String discoverGame,boolean continuing){
        if(!acquireJob()){Toast.makeText(this,"已有任务正在执行",Toast.LENGTH_SHORT).show();return;}
        final String[] games=continuing?TaskContinuation.remaining(this):discoverGame==null?(verify?Store.verificationGames(this):Store.selectedGames(this)):new String[]{discoverGame};
        if(games.length==0){releaseJob();Toast.makeText(this,continuing?"没有可继续的游戏，请重新选择后签到":verify&&discoverGame==null?"所选游戏今日均已确认，无需核验":"请至少勾选一款游戏",Toast.LENGTH_LONG).show();return;}
        if(discoverGame==null){for(String game:games)if(Store.role(this,game).isEmpty()){releaseJob();Toast.makeText(this,"请先在首页选择“"+Store.label(game)+"”的角色",Toast.LENGTH_LONG).show();return;}}
        if(getSystemService(KeyguardManager.class).isKeyguardLocked()){releaseJob();Toast.makeText(this,"请先解锁手机",Toast.LENGTH_LONG).show();return;}
        if(!android.provider.Settings.canDrawOverlays(this)){releaseJob();Toast.makeText(this,"请先开启悬浮窗权限，用于跨 App 切换和自动退出",Toast.LENGTH_LONG).show();return;}
        try{overlay.show();}catch(Exception e){overlay.remove();releaseJob();log("无法显示运行悬浮窗："+e.getMessage());Toast.makeText(this,"请检查悬浮窗权限后重试",Toast.LENGTH_LONG).show();return;}
        cancelled.set(false);stopReason="";needsAction=false;recoveries=0;systemWaits=0;Store.resetDisplay(this);InterruptionNotice.dismiss(this);if(!Store.startTask(this,verify,games,discoverGame==null?null:"roles",continuing)){overlay.remove();releaseJob();Toast.makeText(this,"无法保存任务进度，请检查存储空间",Toast.LENGTH_LONG).show();return;}new Thread(()->{
            PhoneDevice device=null;
            boolean incomplete=false;
            try{
                device=new PhoneDevice(this);log("开始检查 "+device.date+" 的游戏签到");log(discoverGame!=null?"本轮模式：读取角色，不领取签到奖励":verify?"本轮模式：重新核验官方今日记录":"本轮模式：日常签到，先查官方领取记录");
                incomplete=runGames(device,games,verify,discoverGame);

            }catch(Exception e){incomplete=true;log("无法开始："+e.getMessage());}
            finally{
                try{
                String finishForeground=device==null?getPackageName():device.finishForeground();String expected=device==null?null:device.pkg;boolean returnAllowed=returnAllowed(finishForeground,expected);final PhoneDevice finishedDevice=device;
                log("本次检查结束；所选游戏结果请看助手");Reminder.dismissIfComplete(this);
                CompletableFuture<Boolean> returned=new CompletableFuture<>();main.post(()->{if(returned.isDone())return;try{
                    returned.complete(returnAllowed&&returnDirect(finishedDevice,expected));
                }catch(Exception e){log("直接返回助手失败："+e.getMessage());returned.complete(false);}});
                try{boolean sentReturn=returned.get(5,TimeUnit.SECONDS);if(sentReturn&&current==this){
                    long end=android.os.SystemClock.elapsedRealtime()+1400;
                    while(android.os.SystemClock.elapsedRealtime()<end){
                        if(current!=this||getPackageName().equals(finishedDevice.foreground()))break;
                        Thread.sleep(175);
                    }
                }
                android.view.accessibility.AccessibilityNodeInfo root=ActiveRoot.read(this);String shown=root==null?"":String.valueOf(root.getPackageName());if(root!=null)root.recycle();
                    if(current==this&&getPackageName().equals(shown))log("已回到签到助手");
                    if(current==this&&returnAllowed&&RunPolicy.canLeave(shown,expected)&&!getSystemService(KeyguardManager.class).isKeyguardLocked()){
                        CompletableFuture<Boolean> home=new CompletableFuture<>();main.post(()->{if(home.isDone())return;try{home.complete(current==this&&finishHome(finishedDevice,expected));}catch(Exception e){home.completeExceptionally(e);}});
                        try{boolean sent=home.get(3,TimeUnit.SECONDS);log(sent?"系统未允许返回助手，已返回桌面":"当前页面已变化，保留当前界面");}catch(Exception e){home.cancel(false);throw e;}
                    }
                }catch(Exception e){returned.cancel(false);log("收尾处理："+e.getMessage());}
                }catch(Exception e){log("收尾异常："+e.getMessage());}
                finally{if(device!=null)device.close();Store.task(this,RunPolicy.result(cancelled.get(),incomplete),verify,games,discoverGame==null?null:"roles",stopReason,needsAction);Store.endRun();releasePages();if(needsAction)InterruptionNotice.show(this);CompletableFuture<Boolean> removed=new CompletableFuture<>();main.post(()->{try{if(overlay!=null)overlay.remove();}finally{releaseJob();removed.complete(true);}});try{removed.get(5,TimeUnit.SECONDS);}catch(Exception e){log("等待移除悬浮窗："+e.getMessage());}}
            }
        },"game-checkin").start();
    }
    void executeGame(PhoneDevice device,String game,boolean verify,boolean discover)throws Exception{
        if(Store.mihoyo(game))new MihoyoFlow(device,game,verify,discover).run();else new GameFlow(device,game,verify,discover).run();
    }
    void requestAttention(String reason){if(cancelled.get())return;needsAction=true;interruptRun(reason);}
    void interruptRun(String reason){if(stopReason.isEmpty())stopReason=reason==null||reason.isEmpty()?"任务意外中断，请重新签到":reason;cancelled.set(true);}
    boolean waitSystem(PhoneDevice device)throws Exception{return device.waitSystemSurface();}
    boolean recoverGame(PhoneDevice device,String game,Exception error)throws Exception{return device.recoverForeground(error);}
    boolean runGames(PhoneDevice device,String[] games,boolean verify,String discoverGame){
        games=games.clone();boolean incomplete=false;java.util.Map<String,String> blocked=new java.util.HashMap<>();java.util.Set<String> reordered=new java.util.HashSet<>();
        for(int index=0;index<games.length;index++){
            String game=games[index];
            try{device.checkpoint();}catch(Exception stop){interruptRun(stop.getMessage());log(stop.getMessage());break;}
            if(discoverGame==null&&!verify&&Store.done(this,game)){log(Store.label(game)+"：今天已确认成功，跳过");continue;}
            String blockedReason=blocked.get(Store.pkg(game));
            if(blockedReason!=null){incomplete=true;saveFailure(device,game,"本轮跳过："+blockedReason,discoverGame);log(Store.label(game)+"：社区启动受阻，本轮跳过");continue;}
            java.util.ArrayList<String> eligible=new java.util.ArrayList<>();for(int i=index;i<games.length;i++)if(verify||!Store.done(this,games[i]))eligible.add(games[i]);device.runOrder.configure(eligible.toArray(new String[0]),game,discoverGame!=null);
            boolean succeeded=false;int attempts=0,pauses=0;main.post(()->{if(overlay!=null)overlay.game(game,verify,discoverGame!=null);});
            try{for(;;){
                try{device.checkpoint();if(attempts>0&&discoverGame==null&&Store.done(this,game)){succeeded=true;log(Store.label(game)+"：已保留今日成功记录，继续下一项");break;}log(Versions.hint(this,game));if(Versions.changed(this,game))log("官方社区版本已变化，重新识别页面并核验官方记录");executeGame(device,game,verify,discoverGame!=null);succeeded=true;break;}
                catch(RunOrder.Switch prefer){
                    int at=-1;for(int i=index+1;i<games.length;i++)if(games[i].equals(prefer.game)&&Store.pkg(game).equals(Store.pkg(prefer.game)))at=i;
                    if(at>index&&reordered.add(Store.pkg(game))){games[at]=game;games[index]=prefer.game;index--;succeeded=true;log(Store.communityName(game)+"当前停留在"+Store.label(prefer.game)+"，优先执行");}
                    else{incomplete=true;saveFailure(device,game,"当前游戏排序无法确认",discoverGame);}break;
                }
                catch(GameFlow.RolesFound found){succeeded=true;log(found.getMessage());break;}
                catch(GameFlow.Pending pending){incomplete=true;succeeded=pending.confirmed;if(!Store.confirmed(this,game))Store.save(this,game,device.date,device.roles.get(game),pending.confirmed?"pending":"submitted",pending.getMessage(),device.previous==null?"":device.previous.evidence);log(Store.label(game)+"："+pending.getMessage());if(!pending.confirmed)device.failureEvidence(game,pending);break;}
                catch(Exception error){
                    String message=error.getMessage()==null?error.getClass().getSimpleName():error.getMessage();log(Store.label(game)+"："+(SystemPause.candidate(error)&&!cancelled.get()?"系统窗口暂时遮挡，等待处理完成":message));device.failureEvidence(game,error);
                    try(PrintWriter out=new PrintWriter(new File(device.directory,game+"-error.txt"))){error.printStackTrace(out);}catch(Exception ignored){}
                    if(error instanceof Unavailable&&RunRecovery.call(((Unavailable)error).foreground))interruptRun("检测到来电或通话，请处理后重新签到");
                    if(!cancelled.get()&&SystemPause.candidate(error)){
                        if(pauses<4&&systemWaits<8){pauses++;systemWaits++;try{if(waitSystem(device)){log(Store.label(game)+"：系统面板已收起，重新核验后继续");continue;}requestAttention("系统窗口尚未关闭或已切换页面，请处理后继续");}catch(Exception stop){interruptRun(stop.getMessage());}}
                        else requestAttention("系统面板多次打开，请处理后手动继续");
                    }
                    if(!cancelled.get()&&!SystemPause.candidate(error)&&RunRecovery.candidate(error)){
                        if(attempts<1&&recoveries<3){attempts++;recoveries++;try{if(recoverGame(device,game,error)){log(Store.label(game)+"：界面已恢复，重新查记录后继续");continue;}requestAttention("界面未能自动恢复，请检查屏幕提示");}catch(Exception stop){interruptRun(stop.getMessage());}}
                        else requestAttention("界面反复被打断，请处理后继续");
                    }
                    incomplete=true;
                    if(!cancelled.get())try{
                        RunPolicy.Failure scope=device.continuation(error);
                        if(scope==RunPolicy.Failure.STOP){requestAttention("页面暂时无法操作，请检查屏幕提示");log("无法恢复签到，停止剩余任务");}
                        else if(scope==RunPolicy.Failure.COMMUNITY){blocked.put(Store.pkg(game),message);log(Store.communityName(game)+"启动受阻，跳过该社区，继续其他社区");}
                        else log(Store.label(game)+"未完成，继续后续游戏");
                    }catch(Exception stop){interruptRun(stop.getMessage());log("停止后续任务："+stop.getMessage());}
                    saveFailure(device,game,message,discoverGame);break;
                }
            }}finally{String next=null;for(int i=index+1;i<games.length;i++)if(!blocked.containsKey(Store.pkg(games[i]))&&(discoverGame!=null||verify||!Store.done(this,games[i]))){next=games[i];break;}
                // On vivo, going Home can unbind accessibility immediately. Let launch()
                // hand off to another community, and let the finalizer return directly.
                if(next!=null&&!cancelled.get()&&!RunPolicy.keepOpen(game,next,succeeded,false)
                        &&Store.pkg(next).equals(Store.pkg(game))){
                    try{device.leaveGame();}catch(Exception exit){log("未能离开上一游戏页面："+exit.getMessage());}
                }
            }
        }
        return incomplete;
    }
    private void saveFailure(PhoneDevice device,String game,String message,String discoverGame){
        if(discoverGame==null&&!Store.confirmed(this,game))Store.save(this,game,device.date,device.roles.get(game),device.wasSubmitted(game)?"submitted":cancelled.get()?"stopped":"failed",message,device.previous==null?"":device.previous.evidence);
    }
    boolean returnAllowed(String foreground,String expected){return RunPolicy.anchor(foreground,expected,getPackageName());}
    boolean returnDirect(PhoneDevice device,String expected){
        if(device==null||current!=this||detached||!Store.today().equals(device.date)
                ||device.talking()||getSystemService(KeyguardManager.class).isKeyguardLocked())return false;
        String shown=device.foreground();
        if(getPackageName().equals(shown)||!returnAllowed(shown,expected))return false;
        startActivity(new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP));
        log("已请求直接返回助手");
        return true;
    }
    boolean finishHome(PhoneDevice device,String expected){
        if(device==null||device.talking()||!Store.today().equals(device.date)||getSystemService(KeyguardManager.class).isKeyguardLocked())return false;
        String shown=device.foreground();
        return !detached&&!shown.equals(getPackageName())&&returnAllowed(shown,expected)&&RunPolicy.canLeave(shown,expected)&&performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME);
    }
}
