package com.dameng.autoplay;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Path;
import android.os.*;
import android.view.accessibility.*;
import java.util.concurrent.*;

public class AutoSwipeAccessibilityService extends AccessibilityService {
    static boolean connected;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private boolean busy,active;
    private int generation,checks;
    private long started;
    private final SwipeGate gate=new SwipeGate();

    @Override protected void onServiceConnected(){
        prefs=getSharedPreferences("settings",MODE_PRIVATE);
        active=connected=true;
        main.removeCallbacks(tick);
        main.post(tick);
    }
    @Override public void onDestroy(){
        active=connected=false;
        main.removeCallbacksAndMessages(null);
        worker.shutdown();
        super.onDestroy();
    }
    @Override public void onInterrupt(){}
    @Override public void onAccessibilityEvent(AccessibilityEvent e){
        if(active && e.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) note("已收到红果界面通知");
    }
    private void note(String s){
        if(!s.equals(prefs.getString("state","")))prefs.edit().putString("state",s).apply();
    }
    private boolean allowed(){
        return active && prefs.getBoolean("enabled",true) && getSystemService(PowerManager.class).isInteractive()
            && !getSystemService(android.app.KeyguardManager.class).isKeyguardLocked();
    }
    private AccessibilityNodeInfo target(){
        if(!allowed())return null;
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root!=null && !"com.phoenix.read".equals(String.valueOf(root.getPackageName()))){root.recycle();return null;}
        return root;
    }
    private void collect(AccessibilityNodeInfo n,StringBuilder b,int depth){
        if(depth>45 || b.length()>24000)return;
        if(n.isVisibleToUser()){
            if(n.getText()!=null)b.append(n.getText());
            if(n.getContentDescription()!=null && !android.text.TextUtils.equals(n.getText(),n.getContentDescription()))b.append(n.getContentDescription());
        }
        for(int i=0;i<n.getChildCount();i++){
            AccessibilityNodeInfo c=n.getChild(i);
            if(c!=null){collect(c,b,depth+1);c.recycle();}
        }
    }
    private final Runnable tick=new Runnable(){
        public void run(){
            if(!active)return;
            main.postDelayed(this,gate.delay(SystemClock.elapsedRealtime()));
            if(busy){
                if(SystemClock.elapsedRealtime()-started<2500)return;
                generation++;
                busy=false;
                gate.interrupt();
                note("截图超时，已恢复检测");
            }
            AccessibilityNodeInfo root=target();
            if(root==null){gate.interrupt();return;}
            StringBuilder b=new StringBuilder();
            collect(root,b,0);
            root.recycle();
            String text=b.toString().replaceAll("[\\s　]+", "");
            if(Prompt.countdown(text)){result(false,"等待倒计时结束");return;}
            if(Prompt.text(text)){result(true,"文字");return;}
            if(Build.VERSION.SDK_INT>=30 && prefs.getBoolean("visual",true)) Screen.scan(AutoSwipeAccessibilityService.this);
            else result(false,"仅检查文字，未发现提示");
        }
    };
    private void result(boolean found,String source){
        busy=false;
        AccessibilityNodeInfo root=target();
        if(root==null){gate.interrupt();return;}
        root.recycle();
        int attempt=gate.check(found,SystemClock.elapsedRealtime());
        checks++;
        if(found || checks%5==1)note("本次服务已检查 "+checks+" 次，"+source+(found?"匹配":""));
        if(attempt==0)return;
        if(attempt==1){
            main.removeCallbacks(tick);
            main.postDelayed(tick,gate.delay(SystemClock.elapsedRealtime()));
        }
        String label=source+(attempt==1?"首次上划":"补划");
        android.util.DisplayMetrics m=new android.util.DisplayMetrics();
        getSystemService(android.view.WindowManager.class).getDefaultDisplay().getRealMetrics(m);
        Path path=new Path();
        float x=m.widthPixels*(attempt==1?.5f:.55f);
        path.moveTo(x,m.heightPixels*(attempt==1?.58f:.63f));
        path.lineTo(x,m.heightPixels*.16f);
        GestureDescription gesture=new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,290)).build();
        boolean accepted=dispatchGesture(gesture,new GestureResultCallback(){
            public void onCompleted(GestureDescription g){record(label+"，系统已执行");}
            public void onCancelled(GestureDescription g){record(label+"，手势被取消");}
        },main);
        if(!accepted)record(label+"，系统未接受手势");
    }
    private void record(String s){prefs.edit().putString("action",android.text.format.DateFormat.format("HH:mm:ss",System.currentTimeMillis())+"  "+s).apply();}

    // 仅在 Android 11 及以上加载截图接口。
    static class Screen implements TakeScreenshotCallback {
        final AutoSwipeAccessibilityService service;
        final int id;
        Screen(AutoSwipeAccessibilityService s){service=s;id=++s.generation;}
        static void scan(AutoSwipeAccessibilityService s){
            s.busy=true;
            s.started=SystemClock.elapsedRealtime();
            try{s.takeScreenshot(0,s.worker,new Screen(s));}
            catch(RuntimeException e){s.busy=false;s.gate.interrupt();s.note("截图不可用，请重新开启服务");}
        }
        public void onFailure(int code){service.main.post(()->{
            if(id!=service.generation || !service.active)return;
            service.busy=false;
            service.gate.interrupt();
            service.note("系统截图失败，错误码 "+code);
        });}
        public void onSuccess(ScreenshotResult r){
            int score;
            try(android.hardware.HardwareBuffer buffer=r.getHardwareBuffer()){
                Bitmap image=Bitmap.wrapHardwareBuffer(buffer,r.getColorSpace());
                if(image==null){onFailure(-1);return;}
                boolean portrait=image.getHeight()>image.getWidth();
                int w=portrait?image.getWidth():image.getWidth()/2;
                // 竖屏提示可能位于底部黑色区域上方，保留底部 45% 进行扫描。
                int h=portrait?image.getHeight()*45/100:image.getHeight()/3;
                Bitmap chip=Bitmap.createBitmap(image,portrait?0:w,portrait?image.getHeight()-h:0,w,h);
                Bitmap cpu=chip.copy(Bitmap.Config.ARGB_8888,false);
                image.recycle();chip.recycle();
                int[] pixels=new int[w*h];
                cpu.getPixels(pixels,0,w,0,0,w,h);
                cpu.recycle();
                score=Prompt.score(pixels,w,h,portrait);
            }catch(RuntimeException e){onFailure(-1);return;}
            service.main.post(()->{
                if(id!=service.generation || !service.active)return;
                service.busy=false;
                if(SystemClock.elapsedRealtime()-service.started>1500 || !service.prefs.getBoolean("visual",true)){
                    service.gate.interrupt();return;
                }
                int threshold=portraitScore(service, score);
                service.result(score>=threshold,score>=threshold?"图像":"文字和画面未匹配");
            });
        }
        private int portraitScore(AutoSwipeAccessibilityService s,int score){
            // 新版竖屏字体描边和底色对比度更低，模板分数会低于旧版字体。
            return s.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT?55:76;
        }
    }
}
