package com.h7m.surfingtile.presentation.tile;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 双击检测器
 * 线程安全的双击检测实现
 */
public class DoubleClickDetector {
    
    private final Handler handler;
    private final long doubleClickTimeWindow;
    private final AtomicInteger clickCount;
    private Runnable pendingSingleClickTask;
    
    public DoubleClickDetector(long doubleClickTimeWindow) {
        this.handler = new Handler(Looper.getMainLooper());
        this.doubleClickTimeWindow = doubleClickTimeWindow;
        this.clickCount = new AtomicInteger(0);
    }
    
    /**
     * 处理点击事件
     * @param listener 点击监听器
     */
    public void onClick(@NonNull ClickListener listener) {
        int count = clickCount.incrementAndGet();
        
        if (count == 1) {
            // 第一次点击，等待可能的第二次点击
            pendingSingleClickTask = () -> {
                listener.onSingleClick();
                clickCount.set(0);
            };
            handler.postDelayed(pendingSingleClickTask, doubleClickTimeWindow);
        } else if (count == 2) {
            // 第二次点击，取消单击任务，执行双击
            if (pendingSingleClickTask != null) {
                handler.removeCallbacks(pendingSingleClickTask);
            }
            listener.onDoubleClick();
            clickCount.set(0);
        }
    }
    
    /**
     * 清理资源
     */
    public void cleanup() {
        handler.removeCallbacksAndMessages(null);
        clickCount.set(0);
    }
    
    /**
     * 点击监听器接口
     */
    public interface ClickListener {
        void onSingleClick();
        void onDoubleClick();
    }
}
