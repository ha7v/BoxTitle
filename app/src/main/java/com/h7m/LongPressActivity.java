// LongPressActivity.java (Optimized and configurable version)
package com.h7m.surfingtile;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Toast;

import androidx.preference.PreferenceManager;

public class LongPressActivity extends Activity {

    // 使用在 XML 中定义的 Key 来读取设置
    private static final String PREF_KEY_LONG_PRESS_PACKAGE = "pref_key_long_press_package";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 1. 从 SharedPreferences 中读取用户设置的包名
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        String targetPackageName = prefs.getString(PREF_KEY_LONG_PRESS_PACKAGE, "").trim();

        // 2. 检查用户是否配置了包名
        if (targetPackageName.isEmpty()) {
            // 如果没有配置，则启动本应用的设置界面，并提示用户
            Toast.makeText(this, getString(R.string.long_press_not_configured_toast), Toast.LENGTH_LONG).show();
            Intent settingsIntent = new Intent(this, SettingsActivity.class);
            startActivity(settingsIntent);
        } else {
            // 如果配置了，则尝试启动目标应用
            PackageManager pm = getPackageManager();
            Intent launchIntent = pm.getLaunchIntentForPackage(targetPackageName);

            if (launchIntent != null) {
                // 成功找到应用，启动它
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(launchIntent);
            } else {
                // 未找到应用（未安装或包名错误），提示用户
                String message = getString(R.string.app_not_installed_toast, targetPackageName);
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            }
        }

        // 3. 无论结果如何，任务完成，立即销毁本 Activity
        finish();
    }
}