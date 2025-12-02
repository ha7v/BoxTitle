package com.h7m.surfingtile.util;

import android.content.Context;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;

import androidx.annotation.NonNull;

/**
 * 振动辅助类
 * 封装振动功能
 */
public class VibrationHelper {
    
    private final Vibrator vibrator;
    
    public VibrationHelper(@NonNull Context context) {
        this.vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
    }
    
    /**
     * 执行振动
     * @param durationMs 振动时长（毫秒）
     */
    public void vibrate(long durationMs) {
        if (durationMs <= 0 || vibrator == null || !vibrator.hasVibrator()) {
            return;
        }
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE));
        } else {
            //noinspection deprecation
            vibrator.vibrate(durationMs);
        }
    }
}
