package com.local.gamecheckin;
import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.os.Build;
import java.util.*;

/** Read only the active app window; never fall back to a visible background app. */
final class ActiveRoot {
    interface Window {boolean activeApp();AccessibilityNodeInfo root();void close();}
    interface Source {AccessibilityNodeInfo active();List<Window> windows();void reset();}
    static Source from(AccessibilityService service){return new Source(){
        public AccessibilityNodeInfo active(){return Build.VERSION.SDK_INT>=33?service.getRootInActiveWindow(0):service.getRootInActiveWindow();}
        public void reset(){if(Build.VERSION.SDK_INT>=33)service.clearCache();}
        public List<Window> windows(){List<Window> out=new ArrayList<>();for(AccessibilityWindowInfo w:service.getWindows())out.add(new Window(){
            public boolean activeApp(){return w.isActive()&&w.getType()==AccessibilityWindowInfo.TYPE_APPLICATION;}
            public AccessibilityNodeInfo root(){return Build.VERSION.SDK_INT>=33?w.getRoot(0):w.getRoot();}
            public void close(){w.recycle();}
        });return out;}
    };}
    static AccessibilityNodeInfo read(AccessibilityService service){return read(from(service));}
    static AccessibilityNodeInfo read(Source source){
        AccessibilityNodeInfo root=source.active();if(root!=null)return root;
        List<Window> windows=source.windows();Window chosen=null;int active=0;
        try{for(Window w:windows)if(w.activeApp()){chosen=w;active++;}return active==1?chosen.root():null;}
        finally{for(Window w:windows)w.close();}
    }
    static AccessibilityNodeInfo await(Source source,String expected,long timeout,Waiter.Guard guard,Waiter.Clock clock)throws Exception{
        long end=clock.now()+timeout;boolean reset=false;
        for(;;){
            guard.check();AccessibilityNodeInfo root=read(source);
            if(root!=null){try{guard.check();String shown=String.valueOf(root.getPackageName());if(!expected.equals(shown))throw new Unavailable("当前窗口已切换，停止操作",shown);}catch(Exception e){root.recycle();throw e;}return root;}
            if(clock.now()>=end)throw new Unavailable("无障碍页面暂时无法读取，请稍后重试","");
            if(!reset){source.reset();reset=true;}
            long remaining=end-clock.now();if(remaining>0)clock.sleep(Math.min(250,remaining));
        }
    }
}
