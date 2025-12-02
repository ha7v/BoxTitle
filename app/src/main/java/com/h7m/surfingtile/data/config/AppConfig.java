package com.h7m.surfingtile.data.config;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceManager;

/**
 * 应用配置管理器
 * 集中管理所有配置项，提供缓存机制
 * 线程安全
 */
public class AppConfig {
    
    // 配置键常量
    private static final String KEY_DOUBLE_CLICK_TIME = "timer_duration";
    private static final String KEY_PREDICTIVE_DELAY = "predictive_delay";
    private static final String KEY_SERVICE_STARTUP_DELAY = "service_startup_delay";
    private static final String KEY_VERIFICATION_DELAY = "verification_delay";
    private static final String KEY_SECOND_VERIFICATION_DELAY = "second_verification_delay";
    private static final String KEY_VIBRATION_DURATION = "vibration_duration";
    private static final String KEY_NODE_ADBLOCK = "node_adblock";
    private static final String KEY_NODE_LOAD_BALANCE = "node_load_balance";
    private static final String KEY_DEFAULT_NODE = "default_node";
    private static final String KEY_LOGGING_ENABLED = "enable_logging";
    private static final String KEY_LONG_PRESS_PACKAGE = "pref_key_long_press_package";
    
    // 命令配置键
    private static final String KEY_CMD_CHECK_ON = "command_check_on";
    private static final String KEY_CMD_TURN_ON = "command_turn_on";
    private static final String KEY_CMD_TURN_OFF = "command_turn_off";
    private static final String KEY_CMD_GET_NODE = "command_get_node";
    private static final String KEY_CMD_SET_NODE = "command_set_node";
    
    // 默认值
    private static final long DEFAULT_DOUBLE_CLICK_TIME = 400;
    private static final long DEFAULT_PREDICTIVE_DELAY = 0;  // 立即更新，无延迟
    private static final long DEFAULT_SERVICE_STARTUP_DELAY = 600;  // 与 XML 保持一致
    private static final long DEFAULT_VERIFICATION_DELAY = 800;  // 与 XML 保持一致
    private static final long DEFAULT_SECOND_VERIFICATION_DELAY = 400;  // 与 XML 保持一致
    private static final long DEFAULT_VIBRATION_DURATION = 3;
    private static final String DEFAULT_NODE_ADBLOCK = "国内直连";
    private static final String DEFAULT_NODE_LOAD_BALANCE = "下载负载均衡";
    private static final String DEFAULT_NODE = "自动选择";
    
    private final SharedPreferences prefs;
    
    // 缓存配置值，避免频繁读取 SharedPreferences
    private volatile ConfigCache cache;
    
    public AppConfig(@NonNull Context context) {
        this.prefs = PreferenceManager.getDefaultSharedPreferences(context);
        reloadCache();
    }
    
    /**
     * 重新加载配置缓存
     * 在设置更改后调用
     */
    public synchronized void reloadCache() {
        cache = new ConfigCache(
            getLongValue(KEY_DOUBLE_CLICK_TIME, DEFAULT_DOUBLE_CLICK_TIME),
            getLongValue(KEY_PREDICTIVE_DELAY, DEFAULT_PREDICTIVE_DELAY),
            getLongValue(KEY_SERVICE_STARTUP_DELAY, DEFAULT_SERVICE_STARTUP_DELAY),
            getLongValue(KEY_VERIFICATION_DELAY, DEFAULT_VERIFICATION_DELAY),
            getLongValue(KEY_SECOND_VERIFICATION_DELAY, DEFAULT_SECOND_VERIFICATION_DELAY),
            getLongValue(KEY_VIBRATION_DURATION, DEFAULT_VIBRATION_DURATION),
            prefs.getString(KEY_NODE_ADBLOCK, DEFAULT_NODE_ADBLOCK),
            prefs.getString(KEY_NODE_LOAD_BALANCE, DEFAULT_NODE_LOAD_BALANCE),
            prefs.getString(KEY_DEFAULT_NODE, DEFAULT_NODE),
            prefs.getBoolean(KEY_LOGGING_ENABLED, false),
            prefs.getString(KEY_LONG_PRESS_PACKAGE, ""),
            prefs.getString(KEY_CMD_CHECK_ON, ""),
            prefs.getString(KEY_CMD_TURN_ON, ""),
            prefs.getString(KEY_CMD_TURN_OFF, ""),
            prefs.getString(KEY_CMD_GET_NODE, ""),
            prefs.getString(KEY_CMD_SET_NODE, "")
        );
    }
    
    private long getLongValue(String key, long defaultValue) {
        try {
            return Long.parseLong(prefs.getString(key, String.valueOf(defaultValue)));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
    
    // Getter 方法
    public long getDoubleClickTime() { return cache.doubleClickTime; }
    public long getPredictiveDelay() { return cache.predictiveDelay; }
    public long getServiceStartupDelay() { return cache.serviceStartupDelay; }
    public long getVerificationDelay() { return cache.verificationDelay; }
    public long getSecondVerificationDelay() { return cache.secondVerificationDelay; }
    public long getVibrationDuration() { return cache.vibrationDuration; }
    public String getNodeAdblock() { return cache.nodeAdblock; }
    public String getNodeLoadBalance() { return cache.nodeLoadBalance; }
    public String getDefaultNode() { return cache.defaultNode; }
    public boolean isLoggingEnabled() { return cache.loggingEnabled; }
    public String getLongPressPackage() { return cache.longPressPackage; }
    public String getCmdCheckOn() { return cache.cmdCheckOn; }
    public String getCmdTurnOn() { return cache.cmdTurnOn; }
    public String getCmdTurnOff() { return cache.cmdTurnOff; }
    public String getCmdGetNode() { return cache.cmdGetNode; }
    public String getCmdSetNode() { return cache.cmdSetNode; }
    
    /**
     * 配置缓存内部类
     * 不可变对象，线程安全
     */
    private static class ConfigCache {
        final long doubleClickTime;
        final long predictiveDelay;
        final long serviceStartupDelay;
        final long verificationDelay;
        final long secondVerificationDelay;
        final long vibrationDuration;
        final String nodeAdblock;
        final String nodeLoadBalance;
        final String defaultNode;
        final boolean loggingEnabled;
        final String longPressPackage;
        final String cmdCheckOn;
        final String cmdTurnOn;
        final String cmdTurnOff;
        final String cmdGetNode;
        final String cmdSetNode;
        
        ConfigCache(long doubleClickTime, long predictiveDelay, long serviceStartupDelay, 
                   long verificationDelay, long secondVerificationDelay, long vibrationDuration,
                   String nodeAdblock, String nodeLoadBalance, String defaultNode,
                   boolean loggingEnabled, String longPressPackage,
                   String cmdCheckOn, String cmdTurnOn, String cmdTurnOff,
                   String cmdGetNode, String cmdSetNode) {
            this.doubleClickTime = doubleClickTime;
            this.predictiveDelay = predictiveDelay;
            this.serviceStartupDelay = serviceStartupDelay;
            this.verificationDelay = verificationDelay;
            this.secondVerificationDelay = secondVerificationDelay;
            this.vibrationDuration = vibrationDuration;
            this.nodeAdblock = nodeAdblock;
            this.nodeLoadBalance = nodeLoadBalance;
            this.defaultNode = defaultNode;
            this.loggingEnabled = loggingEnabled;
            this.longPressPackage = longPressPackage;
            this.cmdCheckOn = cmdCheckOn;
            this.cmdTurnOn = cmdTurnOn;
            this.cmdTurnOff = cmdTurnOff;
            this.cmdGetNode = cmdGetNode;
            this.cmdSetNode = cmdSetNode;
        }
    }
}
