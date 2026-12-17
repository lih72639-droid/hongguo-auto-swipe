package com.dameng.autoplay;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** 自动上划工具的设置页面。 */
public class MainActivity extends Activity {
    private static final String PREFS = "settings";
    private static final String ENABLED = "enabled";
    private Switch enableSwitch;
    private TextView statusText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildPage();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (statusText != null) updateStatus();
    }

    private void buildPage() {
        int padding = dp(24);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(padding, dp(40), padding, padding);

        TextView title = new TextView(this);
        title.setText("红果自动上划  1.6");
        title.setTextSize(26);
        title.setTextColor(0xFF222222);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        TextView help = new TextView(this);
        help.setText("在系统无障碍设置里开启“红果自动上划”，再回到红果短剧。\n\n平时每 0.7 秒检测一次。连续两次看到续看提示后上划，约 1 秒内两次复查都看到提示才补划一次。");
        help.setTextSize(16);
        help.setTextColor(0xFF555555);
        help.setPadding(0, dp(20), 0, dp(18));
        root.addView(help, new LinearLayout.LayoutParams(-1, -2));

        enableSwitch = new Switch(this);
        enableSwitch.setText("启用自动上划");
        enableSwitch.setTextSize(18);
        enableSwitch.setChecked(getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(ENABLED, true));
        enableSwitch.setOnCheckedChangeListener((button, checked) ->
                getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(ENABLED, checked).apply());
        root.addView(enableSwitch, new LinearLayout.LayoutParams(-1, dp(56)));
        if(android.os.Build.VERSION.SDK_INT>=30){
            Switch visual=new Switch(this);
            visual.setText("截图识别竖屏左下、底部居中及横屏右上\n仅在本机处理，不保存截图");
            visual.setChecked(getSharedPreferences(PREFS,0).getBoolean("visual",true));
            visual.setOnCheckedChangeListener((v,on)->getSharedPreferences(PREFS,0).edit().putBoolean("visual",on).apply());
            root.addView(visual,new LinearLayout.LayoutParams(-1,-2));
        }

        Button permissionButton = new Button(this);
        permissionButton.setText("打开无障碍服务设置");
        permissionButton.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        root.addView(permissionButton, new LinearLayout.LayoutParams(-1, dp(52)));

        statusText = new TextView(this);
        statusText.setGravity(Gravity.CENTER_HORIZONTAL);
        statusText.setTextSize(15);
        statusText.setPadding(0, dp(18), 0, 0);
        root.addView(statusText, new LinearLayout.LayoutParams(-1, -2));
        android.widget.ScrollView page = new android.widget.ScrollView(this);
        page.addView(root);
        setContentView(page);
        updateStatus();
    }

    private void updateStatus() {
        boolean serviceEnabled = AutoSwipeAccessibilityService.connected;
        android.content.SharedPreferences p=getSharedPreferences(PREFS,0);
        String state=serviceEnabled?"无障碍服务已连接":isAccessibilityServiceEnabled()?"服务未连接，请关闭再开启无障碍服务":"请开启无障碍服务";
        statusText.setText(state+"\nAndroid "+android.os.Build.VERSION.RELEASE+(android.os.Build.VERSION.SDK_INT<30?"（仅文字识别）":"")+"\n最近检查  "+p.getString("state","尚未检测到红果")+"\n最近手势  "+p.getString("action","暂无"));
        statusText.removeCallbacks(refresh);
        statusText.postDelayed(refresh,1200);
        statusText.setTextColor(serviceEnabled ? 0xFF2E7D32 : 0xFFC62828);
    }
    private final Runnable refresh=this::updateStatus;
    @Override protected void onPause(){statusText.removeCallbacks(refresh);super.onPause();}

    private boolean isAccessibilityServiceEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        ComponentName expected = new ComponentName(this, AutoSwipeAccessibilityService.class);
        return !TextUtils.isEmpty(enabled) && enabled.toLowerCase().contains(expected.flattenToString().toLowerCase());
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
