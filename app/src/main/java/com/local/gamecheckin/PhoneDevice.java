package com.local.gamecheckin;
import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.app.KeyguardManager;
import android.content.Intent;
import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.os.Build;
import android.view.Display;
import android.view.accessibility.AccessibilityNodeInfo;
import android.util.Xml;
import org.xmlpull.v1.XmlSerializer;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

final class PhoneDevice {
    final RunOrder runOrder=new RunOrder();
    LocalOcr localOcr;OcrClient sceneOcr;boolean sceneUnavailable;Frame textFrame;final Map<String,String> readTextCache=new HashMap<>();
    final CheckinService service;final String date;final File directory;String pkg;int count;Frame previous;final Handler main=new Handler(Looper.getMainLooper());
    final Map<String,String> roles=new HashMap<>();
    String bindingServer(String game){return Store.prefs(service).getString(game+"_server","");}
    String bindingUid(String game){return Store.prefs(service).getString(game+"_uid","");}
    String bindingIdentity(String game){return Store.identity(service,game);}
    List<String> confirmHistory(String game,String identity,Set<String> issued)throws Exception{
        checkpoint();
        return CheckinHistory.confirmIssued(service,game,identity,date,issued);
    }
    void candidates(String game,List<RoleChoice> choices)throws Exception{org.json.JSONArray a=new org.json.JSONArray();for(RoleChoice r:choices){org.json.JSONObject o=new org.json.JSONObject();o.put("name",r.name);o.put("server",r.server);o.put("uid",r.uid);a.put(o);}Store.prefs(service).edit().putString(game+"_candidates",a.toString()).putString("role_request",game).apply();}
    PhoneDevice(CheckinService service)throws Exception{this.service=service;Versions.observe(service);date=Store.today();for(String game:Store.GAMES)roles.put(game,Store.role(service,game));directory=new File(service.getFilesDir(),"runs/"+date+"-"+System.currentTimeMillis());if(!directory.mkdirs())throw new Exception("无法创建本地记录");Store.beginRun(directory);prune();}
    private void prune(){File[] dirs=directory.getParentFile().listFiles();if(dirs==null)return;Arrays.sort(dirs,Comparator.comparing(File::getName));for(int i=0;i<dirs.length;i++)if(dirs[i].isDirectory()&&dirs[i].getName().matches("\\d{4}-\\d{2}-\\d{2}-\\d+")&&!dirs[i].equals(directory)&&(i<dirs.length-20||dirs[i].lastModified()<System.currentTimeMillis()-7L*86400000))remove(dirs[i]);}
    private void remove(File f){File[] children=f.listFiles();if(children!=null)for(File child:children)remove(child);f.delete();}
    void checkpoint()throws Exception{if(service.cancelled.get())throw new Exception("已停止执行");if(!Store.today().equals(date))throw new Exception("运行期间跨过午夜，请重新开始");if(service.getSystemService(KeyguardManager.class).isKeyguardLocked())throw new Exception("手机已锁屏，请解锁后重新开始");if(talking())throw new Exception("检测到来电或通话，请处理后重新签到");}
    boolean talking(){android.media.AudioManager audio=service.getSystemService(android.media.AudioManager.class);return audio!=null&&audio.getMode()!=android.media.AudioManager.MODE_NORMAL;}
    String foreground(){AccessibilityNodeInfo root=ActiveRoot.read(service);if(root==null)return "";String value=String.valueOf(root.getPackageName());root.recycle();return value;}
    void ui(Runnable action)throws Exception{CompletableFuture<Boolean> done=new CompletableFuture<>();main.post(()->{if(done.isDone())return;try{action.run();done.complete(true);}catch(Exception e){done.completeExceptionally(e);}});try{done.get(5,TimeUnit.SECONDS);}catch(Exception e){done.cancel(false);throw e;}}
    void overlay(boolean hidden)throws Exception{ui(()->service.overlay.hidden(hidden));Thread.sleep(120);}
    boolean wasSubmitted(String game){org.json.JSONObject r=Store.result(service,game);return r.optString("date").equals(date)&&r.optString("role").equals(roles.get(game))&&r.optString("identity").equals(Store.identity(service,game))&&java.util.Arrays.asList("submitted","pending").contains(r.optString("status"));}
    boolean wasConfirmed(String game){return Store.confirmed(service,game);}
    void submitted(String game,Frame f){Store.save(service,game,date,roles.get(game),"submitted","领取操作已开始，等待官方记录核验",f.evidence);org.json.JSONObject r=Store.result(service,game);if(!r.optString("status").equals("submitted")||!r.optString("date").equals(date)||!r.optString("role").equals(roles.get(game))||!r.optString("identity").equals(Store.identity(service,game))||!Store.prefs(service).edit().putString(game+"_result",r.toString()).commit())throw new IllegalStateException("无法保存领取状态，已停止点击");}
    boolean launchReady(String target,String origin)throws Exception{
        checkpoint();String shown=foreground();if(target.equals(shown))return true;
        if(RunPolicy.launchGate(shown))throw Unavailable.start("系统拦截社区启动，请手动允许后重试",shown);
        if(!shown.isEmpty()&&!RunPolicy.anchor(shown,origin,service.getPackageName()))throw new Unavailable("启动期间已切换到其他应用，停止操作",shown);
        return false;
    }
    void startCommunity(Intent intent,String target,String origin,boolean fallback)throws Exception{
        try{ui(()->{try{if(foreground().isEmpty())throw new Unavailable("当前前台暂时无法读取，未启动社区","");if(!launchReady(target,origin)){if(fallback)ActivityLaunch.start(service,intent);else service.startActivity(intent);}}catch(Exception e){throw new RuntimeException(e);}});}
        catch(Exception e){checkpoint();Throwable cause=e;while(cause.getCause()!=null)cause=cause.getCause();if(cause instanceof Unavailable)throw (Unavailable)cause;throw Unavailable.start("系统未允许打开官方社区："+cause.getClass().getSimpleName(),foreground());}
    }
    boolean awaitLaunch(String target,String origin,long timeout)throws Exception{
        return LaunchWait.await(target,origin,service.getPackageName(),timeout,this::foreground,visible->{
            if(visible)service.log("等待系统启动授权，请手动选择“始终打开”（最多20秒）");
            overlay(visible);
        },this::checkpoint,Waiter.REAL);
    }
    void launch(String game)throws Exception{
        checkpoint();String origin=pkg==null?Store.pkg(game):pkg,target=Store.pkg(game);
        String shown=foreground();if(!shown.isEmpty()&&!RunPolicy.anchor(shown,origin,service.getPackageName())&&!target.equals(shown))throw new Unavailable("已切换到其他应用，停止启动社区",shown);
        pkg=target;if(previous!=null)previous.release();previous=null;
        try{
            Intent intent=service.getPackageManager().getLaunchIntentForPackage(pkg);if(intent==null)throw Unavailable.start("请先安装并登录对应的官方社区 App",foreground());
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            service.log("正在打开 "+Store.label(game));ui(()->{service.overlay.show();service.overlay.hidden(false);service.overlay.text("打开官方社区");});Thread.sleep(350);
            if(pkg.equals(foreground())){service.log("复用当前官方社区，重新识别游戏页面");return;}
            startCommunity(intent,target,origin,false);
            if(!awaitLaunch(target,origin,3000)){
                service.log("直接启动未完成，尝试系统启动入口");
                startCommunity(intent,target,origin,true);
                if(!awaitLaunch(target,origin,7000))throw Unavailable.start("目标 App 未进入前台",foreground());
            }
            checkpoint();
        }catch(Unavailable failure){
            // A blocked handoff can leave the previous official app in front.
            if(failure.starting&&!target.equals(origin)&&origin.equals(failure.foreground)
                    &&Store.officialPackage(origin)&&origin.equals(foreground()))pkg=origin;
            throw failure;
        }
    }
    RunPolicy.Failure continuation(Exception failure)throws Exception{
        checkpoint();String shown=foreground();
        if(shown.isEmpty()){
            Waiter.until(2000,0,250,()->!foreground().isEmpty(),this::checkpoint);shown=foreground();
        }
        RunPolicy.Failure scope=RunPolicy.failure(failure,shown,pkg,service.getPackageName());
        if(scope!=RunPolicy.Failure.STOP&&RunPolicy.launchGate(shown)){
            final String gate=shown;
            // Only return home from the exact system launch gate caused by this attempt.
            ui(()->{try{checkpoint();if(!gate.equals(foreground()))throw new Exception("启动提示已切换，停止恢复");if(!service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME))throw new Exception("无法退出系统启动提示");}catch(Exception e){throw new RuntimeException(e);}});
            if(!Waiter.until(2500,0,250,()->{String now=foreground();return now.equals(service.getPackageName())||RunPolicy.launcher(now);},this::checkpoint))return RunPolicy.Failure.STOP;
        }
        checkpoint();return scope;
    }
    boolean waitSystemSurface()throws Exception{
        checkpoint();service.log("等待系统面板收起，可切换网络或开启录屏（最多45秒）");
        return SystemPause.await(pkg,service.getPackageName(),this::foreground,this::checkpoint,Waiter.REAL,this::systemPauseAllowed);
    }
    boolean systemPauseAllowed(String shown){
        if("com.android.systemui".equals(shown))return true;if(!SystemPause.network(shown))return false;
        try{int flags=service.getPackageManager().getApplicationInfo(shown,0).flags;return (flags&(android.content.pm.ApplicationInfo.FLAG_SYSTEM|android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))!=0;}
        catch(android.content.pm.PackageManager.NameNotFoundException|SecurityException unavailable){return false;}
    }
    boolean recoverForeground(Exception error)throws Exception{
        checkpoint();if(!RunRecovery.candidate(error))return false;String initial=((Unavailable)error).foreground;
        service.log("界面被打断，暂停操作并尝试恢复（最多12秒）");
        // Keep the Stop control available; never capture a chat/call screen.
        return RunRecovery.await(pkg,service.getPackageName(),initial,this::foreground,from->ui(()->{
            try{checkpoint();if(!from.equals(foreground()))return;Intent back=new Intent(service,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);ActivityLaunch.start(service,back);}catch(Exception e){throw new RuntimeException(e);}
        }),this::checkpoint,Waiter.REAL);
    }
    void reopenCommunity(String game)throws Exception{
        checkpoint();String expected=Store.pkg(game);if(!expected.equals(pkg)||!expected.equals(foreground()))throw new Unavailable("社区已离开前台，停止恢复",foreground());
        Intent intent=service.getPackageManager().getLaunchIntentForPackage(expected);if(intent==null)throw new Exception("官方社区启动入口不可用");
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);
        ui(()->{try{checkpoint();validateScreen(expected);checkpoint();ActivityLaunch.start(service,intent);}catch(Exception e){throw new RuntimeException(e);}});
        if(!Waiter.until(7000,400,150,()->expected.equals(foreground()),this::checkpoint))throw new Unavailable("重新打开社区失败",foreground());
    }
    void refreshAccessibility()throws Exception{
        checkpoint();String expected=pkg;
        ui(()->{try{checkpoint();validateScreen(expected);checkpoint();ActiveRoot.from(service).reset();}catch(Exception e){throw new RuntimeException(e);}});
    }
    void leaveGame()throws Exception{
        checkpoint();
        if(service.detached||!RunPolicy.canLeave(foreground(),pkg))return;
        ui(()->{if(!service.cancelled.get()&&RunPolicy.canLeave(foreground(),pkg))service.returnDirect(this,pkg);});
        Waiter.until(1400,0,150,()->service.getPackageName().equals(foreground()),this::checkpoint);
    }
    String finishForeground()throws Exception{
        String shown=foreground();if(talking()||RunRecovery.call(shown))return "";if("com.android.systemui".equals(shown)){
            service.log("任务已停止，等待系统面板收起后返回助手（最多8秒）");overlay(true);
        }
        return FinishReturn.await(shown,pkg,service.getPackageName(),this::foreground,()->Store.today().equals(date)&&!service.getSystemService(KeyguardManager.class).isKeyguardLocked(),Waiter.REAL);
    }
    void failureEvidence(String game,Exception error){
        Bitmap image=null;AccessibilityNodeInfo info=null;
        try{
            org.json.JSONObject meta=new org.json.JSONObject();meta.put("time",java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Shanghai")).toString());meta.put("game",game);meta.put("message",String.valueOf(error.getMessage()));meta.put("foreground",foreground());
            try(FileOutputStream out=new FileOutputStream(new File(directory,game+"-error.json"))){out.write(meta.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));}
            if(CheckinService.current!=service||service.cancelled.get()||service.getSystemService(KeyguardManager.class).isKeyguardLocked())return;
            info=ActiveRoot.read(service);if(info==null)return;String shown=String.valueOf(info.getPackageName());
            if(!Store.officialPackage(shown)&&!shown.equals(service.getPackageName()))return;
            Frame f=new Frame();f.root=Frame.capture(info,null,0,new int[]{0});f.nodes=f.root.descendants();Rect bounds=new Rect();info.getBoundsInScreen(bounds);f.width=Math.max(1,bounds.right);f.height=Math.max(1,bounds.bottom);if(!validWindow(bounds)||f.sensitive()||f.agreement())return;
            try(FileOutputStream out=new FileOutputStream(new File(directory,game+"-error-screen.xml"))){XmlSerializer xml=Xml.newSerializer();xml.setOutput(out,"UTF-8");xml.startDocument("UTF-8",true);xml.startTag(null,"hierarchy");writeNode(xml,f.root);xml.endTag(null,"hierarchy");xml.endDocument();}
            overlay(true);try{image=capture(false,info.getWindowId());}finally{overlay(false);}
            if(!shown.equals(foreground()))return;validateScreen(shown);maskOutside(image,bounds);try(FileOutputStream out=new FileOutputStream(new File(directory,game+"-error-screen.png"))){image.compress(Bitmap.CompressFormat.PNG,100,out);}
        }catch(Exception e){service.log("故障截图未能保存："+e.getMessage());}
        finally{if(info!=null)info.recycle();if(image!=null&&!image.isRecycled())image.recycle();}
    }
    private boolean lastSplash;
    Frame snapshot(String tag)throws Exception{return snapshot(tag,true);}
    Frame observe(String tag)throws Exception{return snapshot(tag,false);}
    Frame snapshot(String tag,boolean pixels)throws Exception{
        long started=System.nanoTime();
        AccessibilityNodeInfo root=ActiveRoot.await(ActiveRoot.from(service),pkg,5000,this::checkpoint,Waiter.REAL);
        int windowId;Rect windowBounds=new Rect();Frame f=new Frame();
        try{windowId=root.getWindowId();f.windowId=windowId;root.getBoundsInScreen(windowBounds);
            for(android.view.accessibility.AccessibilityWindowInfo window:service.getWindows())try{if(window.getId()==windowId)window.getBoundsInScreen(windowBounds);}finally{window.recycle();}
            if(!validWindow(windowBounds))throw new Unavailable("官方窗口范围暂不可读，暂不截图",pkg);
            f.pkg=pkg;f.root=Frame.capture(root,null,0,new int[]{0});
        }finally{root.recycle();}
        try{
        f.nodes=f.root.descendants();checkpoint();
        f.width=Math.max(1,windowBounds.right);f.height=Math.max(1,windowBounds.bottom);if(f.privatePage()){boolean password=false;for(Frame.Node n:f.nodes)if(f.visible(n)&&n.text.equals("[密码输入]"))password=true;service.log("安全检查拒绝：登录标记="+f.login()+"，可见密码框="+password+"，步骤="+tag);throw new Exception("登录或安全验证页面，请在官方 App 中手动处理后重试");}
        if(f.agreement())throw new Exception("请手动阅读并确认官方协议后重试");
        // Read only the control tree during a manual decision or a repeated passive splash.
        boolean splash=tag.endsWith("-navigate")&&GameFlow.passiveKuroSplash(f);
        if(f.manualMakeup()||splash&&lastSplash) pixels=false;
        lastSplash=splash;
        long treeDone=System.nanoTime();if(pixels){overlay(true);try{f.image=capture(false,windowId);}finally{overlay(false);}f.width=f.image.getWidth();f.height=f.image.getHeight();}
        if(pixels&&isBlank(f.image)&&Build.VERSION.SDK_INT>=34){
            Thread.sleep(400);Bitmap alternative;overlay(true);try{alternative=capture(true,windowId);}finally{overlay(false);}
            // Window captures have their own origin. Reconstruct the display
            // coordinates used by the accessibility tree before matching.
            try{if(!isBlank(alternative)&&windowBounds.width()==alternative.getWidth()&&windowBounds.height()==alternative.getHeight()){
                Bitmap full=Bitmap.createBitmap(f.width,f.height,Bitmap.Config.ARGB_8888);
                try{new Canvas(full).drawBitmap(alternative,windowBounds.left,windowBounds.top,null);}catch(RuntimeException error){full.recycle();throw error;}
                f.image.recycle();f.image=full;
            }}finally{alternative.recycle();}
        }
        long captureDone=System.nanoTime();validateScreen(pkg,f.manualMakeup());if(pixels)maskOutside(f.image,windowBounds);f.observedAt=System.nanoTime()/1000000;
        Frame older=previous;previous=f;
        String stem=String.format(java.util.Locale.ROOT,"%03d-%s",++count,tag);File png=new File(directory,stem+".png");boolean reused=false;
        try{if(pixels)reused=EvidencePng.save(f.image,older,png);}finally{if(older!=null)older.release();}f.evidence=new File(directory,stem+(pixels?".png":".xml")).getAbsolutePath();
        try(FileOutputStream stream=new FileOutputStream(new File(directory,stem+".xml"))){XmlSerializer xml=Xml.newSerializer();xml.setOutput(stream,"UTF-8");xml.startDocument("UTF-8",true);xml.startTag(null,"hierarchy");writeNode(xml,f.root);xml.endTag(null,"hierarchy");xml.endDocument();}
        org.json.JSONObject info=new org.json.JSONObject();info.put("time",java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Shanghai")).toString());info.put("tag",tag);info.put("package",pkg);info.put("window_id",windowId);info.put("width",f.width);info.put("height",f.height);info.put("date",date);info.put("version",AppVersion.name(service));info.put("official_app",Versions.info(service,pkg.equals(Store.pkg(Store.GS))?Store.GS:pkg.equals(Store.pkg(Store.WW))?Store.WW:Store.AK));
        info.put("tree_ms",(treeDone-started)/1000000);info.put("capture_ms",(captureDone-treeDone)/1000000);info.put("archive_ms",(System.nanoTime()-captureDone)/1000000);
        info.put("image_reused",reused);
        info.put("pixels_captured",pixels);info.put("observed_elapsed_ms",f.observedAt);
        try(FileOutputStream stream=new FileOutputStream(new File(directory,stem+".json"))){stream.write(info.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));}
        runOrder.inspect(f);return f;
        }catch(Exception|Error failure){if(previous==f)previous=null;f.release();throw failure;}
    }
    void attachImage(Frame f)throws Exception{
        if(f.image!=null)return;checkpoint();validateScreen(pkg);AccessibilityNodeInfo root=ActiveRoot.read(service);if(root==null)throw new Unavailable("截图前页面暂时不可读","");Rect bounds=new Rect();
        try{if(root.getWindowId()!=f.windowId||!pkg.equals(String.valueOf(root.getPackageName())))throw new GameFlow.NavigationNotReady("窗口已变化，请重新定位");root.getBoundsInScreen(bounds);for(android.view.accessibility.AccessibilityWindowInfo window:service.getWindows())try{if(window.getId()==f.windowId)window.getBoundsInScreen(bounds);}finally{window.recycle();}if(!validWindow(bounds))throw new GameFlow.NavigationNotReady("官方窗口范围暂不可读，暂不截图");}finally{root.recycle();}
        overlay(true);try{f.image=capture(false,f.windowId);}finally{overlay(false);}validateScreen(pkg);maskOutside(f.image,bounds);f.width=f.image.getWidth();f.height=f.image.getHeight();f.observedAt=System.nanoTime()/1000000;
        if(f.evidence!=null&&f.evidence.endsWith(".xml")){File target=new File(f.evidence.substring(0,f.evidence.length()-4)+".png");EvidencePng.save(f.image,null,target);f.evidence=target.getAbsolutePath();}
    }
    PageEvidence screenEvidence(Frame f,String game,boolean known)throws Exception{
        if(sceneUnavailable)return null;attachImage(f);if(isBlank(f.image))throw new PageObserver.BlankScreenshot();
        try{if(sceneOcr==null)sceneOcr=new OcrClient(service,()->service.cancelled.get()||Thread.currentThread().isInterrupted(),service::log);long started=System.nanoTime();PageEvidence evidence=new PageEvidence(game,sceneOcr.scan(f.image),f.width,f.height,known);checkpoint();service.log("截图文字定位："+evidence.describe()+"（"+(System.nanoTime()-started)/1000000+" ms）");return evidence;}
        catch(LinkageError|OutOfMemoryError unavailable){disableScene();checkpoint();service.log("截图文字组件暂不可用，等待网页控件恢复");return null;}
        catch(Exception unavailable){disableScene();checkpoint();service.log("截图文字组件暂不可用（"+unavailable.getMessage()+"），等待网页控件恢复");return null;}
    }
    void disableScene(){sceneUnavailable=true;if(sceneOcr!=null)sceneOcr.close();sceneOcr=null;}
    void awaitPageChange(long ms)throws Exception{checkpoint();long start=System.nanoTime()/1000000;synchronized(service.pageSignal){service.pageSignal.wait(ms);}long elapsed=System.nanoTime()/1000000-start;if(elapsed<Math.min(150,ms))Thread.sleep(Math.min(150,ms)-elapsed);checkpoint();}
    Bitmap capture(boolean window,int windowId)throws Exception{
        checkpoint();
        CompletableFuture<Bitmap> future=new CompletableFuture<>();
        AccessibilityService.TakeScreenshotCallback callback=new AccessibilityService.TakeScreenshotCallback(){
            public void onSuccess(AccessibilityService.ScreenshotResult result){Bitmap hardware=null,copy=null;try{checkpoint();hardware=Bitmap.wrapHardwareBuffer(result.getHardwareBuffer(),result.getColorSpace());if(hardware==null)throw new Exception("截图缓冲区无法转换");copy=hardware.copy(Bitmap.Config.ARGB_8888,true);if(copy==null)throw new Exception("截图转换失败");if(!future.complete(copy))copy.recycle();}catch(Exception e){future.completeExceptionally(e);}finally{if(hardware!=null)hardware.recycle();result.getHardwareBuffer().close();}}
            public void onFailure(int error){future.completeExceptionally(new Exception("系统截图失败（"+error+"），请保持手机解锁"));}
        };
        main.post(()->{try{checkpoint();if(future.isDone())return;if(window&&Build.VERSION.SDK_INT>=34)service.takeScreenshotOfWindow(windowId,service.worker,callback);else service.takeScreenshot(Display.DEFAULT_DISPLAY,service.worker,callback);}catch(Exception e){future.completeExceptionally(e);}});
        try{return future.get(12,TimeUnit.SECONDS);}catch(Exception e){future.cancel(false);throw e;}
    }
    static boolean isBlank(Bitmap bitmap){int lit=0,total=0;for(int y=0;y<bitmap.getHeight();y+=Math.max(1,bitmap.getHeight()/60))for(int x=0;x<bitmap.getWidth();x+=Math.max(1,bitmap.getWidth()/40)){int p=bitmap.getPixel(x,y);total++;if(Color.red(p)>8||Color.green(p)>8||Color.blue(p)>8)lit++;}return lit<total*.005;}
    static boolean validWindow(Rect bounds){return bounds!=null&&bounds.width()>0&&bounds.height()>0&&bounds.right>0&&bounds.bottom>0;}
    static void maskOutside(Bitmap image,Rect bounds){if(bounds.width()<=0||bounds.height()<=0)return;Canvas canvas=new Canvas(image);Paint paint=new Paint();paint.setColor(Color.BLACK);int w=image.getWidth(),h=image.getHeight();canvas.drawRect(0,0,w,Math.max(0,bounds.top),paint);canvas.drawRect(0,Math.min(h,bounds.bottom),w,h,paint);canvas.drawRect(0,0,Math.max(0,bounds.left),h,paint);canvas.drawRect(Math.min(w,bounds.right),0,w,h,paint);}
    void validateScreen(String expected)throws Exception{validateScreen(expected,false);}
    private void validateScreen(String expected,boolean waitingForUser)throws Exception{AccessibilityNodeInfo root=Looper.myLooper()==Looper.getMainLooper()?ActiveRoot.read(service):ActiveRoot.await(ActiveRoot.from(service),expected,2000,this::checkpoint,Waiter.REAL);if(root==null)throw new Unavailable("当前页面暂时无法读取，停止点击","");try{String shown=String.valueOf(root.getPackageName());if(!shown.equals(expected))throw new Unavailable("读取期间目标 App 离开前台",shown);Frame f=Frame.safetyFrame(root,service.getResources().getDisplayMetrics().widthPixels,service.getResources().getDisplayMetrics().heightPixels);if(!waitingForUser&&f.manualMakeup())throw new GameFlow.NavigationNotReady("请关闭补签窗口后核验今日记录");if(f.privatePage()||f.agreement())throw new Exception("页面变为登录、安全验证或官方协议，请手动处理后重试");}finally{root.recycle();}}
    private void writeNode(XmlSerializer xml,Frame.Node n)throws Exception{xml.startTag(null,"node");xml.attribute(null,"text",n.text);xml.attribute(null,"content-desc",n.desc);xml.attribute(null,"resource-id",n.id);xml.attribute(null,"bounds","["+n.rect.left+","+n.rect.top+"]["+n.rect.right+","+n.rect.bottom+"]");xml.attribute(null,"clickable",String.valueOf(n.clickable));xml.attribute(null,"selected",String.valueOf(n.selected));for(Frame.Node child:n.children)writeNode(xml,child);xml.endTag(null,"node");}
    void tap(double x,double y)throws Exception{gesture(x,y,x,y,70);}
    void tap(Frame f,Frame.Node n)throws Exception{Rect r=f.clickRect(n);if(r.width()<=0||r.height()<=0||r.left>=f.width||r.top>=f.height)throw new Exception("目标按钮不在屏幕内");tap((Math.max(0,r.left)+Math.min(f.width,r.right))/2.0,(Math.max(0,r.top)+Math.min(f.height,r.bottom))/2.0);}
    interface Target {Frame.Node locate(Frame live)throws Exception;}
    interface VisualTarget{ScreenText locate(PageEvidence live)throws Exception;}
    boolean tapVisual(Frame before,ScreenText wanted,String game,VisualTarget resolver,UiActions.Submission save)throws Exception{
        checkpoint();long epoch=service.contentEpoch;Frame fresh=snapshot(game+"-visual-target");if(service.contentEpoch!=epoch)return false;PageEvidence page=screenEvidence(fresh,game,true);
        if(page==null)throw new GameFlow.NavigationNotReady("截图文字组件暂不可用，请稍后核验");if(page.state==PageEvidence.State.BLOCKED||!page.gameProven)return false;ScreenText current=resolver.locate(page);if(current==null||current.confidence<.95||!LocalOcr.command(current.text).equals(LocalOcr.command(wanted.text)))return false;
        Rect a=wanted.bounds,b=current.bounds,intersection=new Rect(a);if(!intersection.intersect(b)||intersection.width()*(double)intersection.height()<Math.min(a.width()*(double)a.height(),b.width()*(double)b.height())*.8)return false;
        final long captured=fresh.observedAt;return gesture((b.left+b.right)/2.0,(b.top+b.bottom)/2.0,(b.left+b.right)/2.0,(b.top+b.bottom)/2.0,70,()->{
            checkpoint();if(service.contentEpoch!=epoch||System.nanoTime()/1000000-captured>2500)return false;AccessibilityNodeInfo root=ActiveRoot.read(service);if(root==null)return false;
            try{if(root.getWindowId()!=fresh.windowId||!pkg.equals(String.valueOf(root.getPackageName())))return false;Frame safe=Frame.safetyFrame(root,fresh.width,fresh.height);if(safe.sensitive()||safe.agreement())return false;}finally{root.recycle();}
            if(save!=null)save.save();checkpoint();return true;
        });
    }
    boolean tapStable(Frame f,Frame.Node n)throws Exception{return tapStable(f,n,null);}
    boolean tapStable(Frame f,Frame.Node n,Target resolver)throws Exception{
        Rect r=f.clickRect(n);if(!f.visible(n)||r.width()<=0||r.height()<=0)throw new Exception("目标按钮不在屏幕内");
        return gesture((Math.max(0,r.left)+Math.min(f.width,r.right))/2.0,(Math.max(0,r.top)+Math.min(f.height,r.bottom))/2.0,(Math.max(0,r.left)+Math.min(f.width,r.right))/2.0,(Math.max(0,r.top)+Math.min(f.height,r.bottom))/2.0,70,()->{
            AccessibilityNodeInfo root=ActiveRoot.read(service);if(root==null)return false;
            try{if(!pkg.equals(String.valueOf(root.getPackageName())))throw new Unavailable("App 已离开前台，停止点击",String.valueOf(root.getPackageName()));Frame live=new Frame();live.pkg=pkg;live.width=f.width;live.height=f.height;live.root=Frame.capture(root,null,0,new int[]{0});live.nodes=live.root.descendants();return !live.sensitive()&&!live.agreement()&&(resolver==null?live.targetStillAt(f,n):live.targetStillAt(f,n,resolver.locate(live)));}finally{root.recycle();}
        });
    }
    void text(Frame f,String value,String id)throws Exception{List<Frame.Node> matches=f.find(value,id,true);if(matches.size()!=1)throw new Exception("未找到唯一的“"+value+"”入口");tap(f,matches.get(0));}
    private boolean awaitAction(CompletableFuture<Boolean> done)throws Exception{try{return done.get(5,TimeUnit.SECONDS);}catch(ExecutionException e){Throwable cause=e.getCause();if(cause instanceof Exception)throw (Exception)cause;throw e;}catch(TimeoutException e){done.cancel(false);throw new Exception("操作响应超时，请稍后核验当前页面",e);}catch(Exception e){done.cancel(false);throw e;}}
    void back()throws Exception{checkpoint();if(!pkg.equals(foreground()))throw new Exception("App 已离开前台");CompletableFuture<Boolean> done=new CompletableFuture<>();main.post(()->{try{checkpoint();if(done.isDone())return;if(!pkg.equals(foreground()))throw new Exception("App 已离开前台");done.complete(service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK));}catch(Exception e){done.completeExceptionally(e);}});if(!awaitAction(done))throw new Exception("系统返回未完成");Thread.sleep(1000);}
    void swipe(Frame f,boolean up)throws Exception{gesture(f.width*.5,f.height*(up?.84:.35),f.width*.5,f.height*(up?.38:.85),500);}
    void swipe(double x1,double y1,double x2,double y2)throws Exception{gesture(x1,y1,x2,y2,450);}
    private void gesture(double x1,double y1,double x2,double y2,long duration)throws Exception{
        gesture(x1,y1,x2,y2,duration,null);
    }
    private boolean gesture(double x1,double y1,double x2,double y2,long duration,Waiter.Probe stable)throws Exception{
        checkpoint();if(!pkg.equals(foreground()))throw new Unavailable("App 已离开前台，停止点击",foreground());overlay(true);
        try{
            Path p=new Path();p.moveTo((float)x1,(float)y1);if(x1!=x2||y1!=y2)p.lineTo((float)x2,(float)y2);
            GestureDescription gesture=new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p,0,duration)).build();CompletableFuture<Boolean> done=new CompletableFuture<>();
            main.post(()->{try{
                checkpoint();if(!pkg.equals(foreground()))throw new Unavailable("App 已离开前台，停止点击",foreground());
                if(stable!=null){if(!stable.ready()){done.complete(false);return;}}else validateScreen(pkg);
                checkpoint();if(done.isDone())return;
                boolean accepted=service.dispatchGesture(gesture,new AccessibilityService.GestureResultCallback(){public void onCompleted(GestureDescription g){done.complete(true);}public void onCancelled(GestureDescription g){done.completeExceptionally(new Exception("模拟点击已中断"));}},main);
                if(!accepted)done.completeExceptionally(new Exception("模拟点击未受理"));
                else service.log(String.format(java.util.Locale.ROOT,x1==x2&&y1==y2?"点击 %.0f, %.0f":"滑动 %.0f, %.0f",x1,y1));
            }catch(Exception e){done.completeExceptionally(e);}});
            boolean dispatched=awaitAction(done);
            if(!dispatched)return false;Thread.sleep(stable==null?1000:350);checkpoint();return true;
        }finally{overlay(false);}
    }
    double[] template(Frame f,String name,double[] region,double threshold)throws Exception{attachImage(f);if(f.image==null)throw new Exception("页面截图已过期，请重新识别");if(isBlank(f.image))throw new PageObserver.BlankScreenshot("系统截图为黑屏，无法识别图片按钮；请运行兼容性自检。MuMu 的截图能力与手机可能不同");String key=name+Arrays.toString(region)+threshold;if(f.matches.containsKey(key)){double[] p=f.matches.get(key);return p==null?null:p.clone();}long started=System.nanoTime();double[] p=TemplateMatcher.match(service,f,name,region,threshold);f.matches.put(key,p);service.log("图片识别耗时："+name+" "+(System.nanoTime()-started)/1000000+" ms");return p==null?null:p.clone();}
    String readText(Frame f,Frame.Node n)throws Exception{return readText(f,n,"领取记录",true);}
    String readText(Frame f,Frame.Node n,String expected,boolean trim)throws Exception{
        attachImage(f);checkpoint();if(f!=textFrame){textFrame=f;readTextCache.clear();}Rect r=n.rect;String key=r.left+":"+r.top+":"+r.right+":"+r.bottom+"|"+expected+"|"+trim;
        if(readTextCache.containsKey(key))return readTextCache.get(key);
        long started=System.nanoTime(),end=started+TimeUnit.SECONDS.toNanos(9);LocalOcr.Read result=null;
        try{if(!sceneUnavailable){if(sceneOcr==null)sceneOcr=new OcrClient(service,()->service.cancelled.get()||Thread.currentThread().isInterrupted(),service::log);int x=trim?Math.round(r.width()*.16f):0,y=trim?Math.round(r.height()*.12f):0;Rect area=new Rect(r.left+x,r.top+y,r.left+x+r.width()-(trim?Math.round(r.width()*.32f):0),r.top+y+r.height()-(trim?Math.round(r.height()*.24f):0));ScreenText read=sceneOcr.line(f.image,area);String text=CommandText.command(read.text);if(text.equals(Frame.norm(expected))&&read.confidence>=.95)result=new LocalOcr.Read(text,(int)Math.round(read.confidence*100));}}
        catch(OutOfMemoryError unavailable){disableScene();checkpoint();}
        catch(LinkageError unavailable){disableScene();checkpoint();service.log("截图文字组件暂不可用，使用本地备用识别");}
        catch(Exception unavailable){disableScene();checkpoint();service.log("截图文字精读暂不可用（"+unavailable.getMessage()+"），本轮使用备用识别");}
        if(result==null){if(localOcr==null)localOcr=new LocalOcr(service,()->service.cancelled.get()||Thread.currentThread().isInterrupted());try{result=localOcr.read(f.image,r,expected,trim,end);}catch(LinkageError unsupported){throw new GameFlow.NavigationNotReady("本地文字识别组件不可用，请分享日志");}}
        checkpoint();String text=result.confidence>=70&&result.text.equals(Frame.norm(expected))?result.text:"";
        service.log("本地文字识别："+(text.isEmpty()?"未识别":"已识别")+expected+"（"+(System.nanoTime()-started)/1000000+" ms"+(text.isEmpty()?"，置信度 "+result.confidence+(result.text.equals(Frame.norm(expected))?"，低于门槛":"，完整文字不匹配"):"")+"）");readTextCache.put(key,text);return text;
    }
    void close(){if(sceneOcr!=null)sceneOcr.close();sceneOcr=null;if(localOcr!=null)localOcr.close();localOcr=null;textFrame=null;readTextCache.clear();if(previous!=null)previous.release();previous=null;}
}
