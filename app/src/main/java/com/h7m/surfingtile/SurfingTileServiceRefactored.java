package com.h7m.surfingtile;

import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.service.quicksettings.TileService;
import android.util.Log;

import androidx.annotation.NonNull;

import com.h7m.surfingtile.data.config.AppConfig;
import com.h7m.surfingtile.data.executor.ShellCommandExecutor;
import com.h7m.surfingtile.data.repository.ProxyRepositoryImpl;
import com.h7m.surfingtile.domain.model.ProxyNode;
import com.h7m.surfingtile.domain.model.TileState;
import com.h7m.surfingtile.domain.repository.ProxyRepository;
import com.h7m.surfingtile.domain.usecase.ClickHandler;
import com.h7m.surfingtile.presentation.tile.DoubleClickDetector;
import com.h7m.surfingtile.presentation.tile.TileUpdater;
import com.h7m.surfingtile.util.VibrationHelper;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 重构后的磁贴服务
 * 
 * 改进点：
 * 1. 职责分离：UI 更新、业务逻辑、数据访问分离
 * 2. 线程安全：使用 AtomicInteger 和同步机制
 * 3. 可测试性：依赖注入，易于 mock
 * 4. 可维护性：代码结构清晰，易于理解和修改
 * 5. 性能优化：配置缓存，减少 I/O 操作
 */
public class SurfingTileServiceRefactored extends TileService {
    
    private static final String TAG = "SurfingTileService";
    private static final long VERIFICATION_DELAY_MS = 1200;
    
    // 依赖组件
    private AppConfig config;
    private ProxyRepository repository;
    private ClickHandler clickHandler;
    private DoubleClickDetector clickDetector;
    private TileUpdater tileUpdater;
    private VibrationHelper vibrationHelper;
    
    // 线程管理
    private ExecutorService backgroundExecutor;
    private Handler mainHandler;
    
    @Override
    public void onCreate() {
        super.onCreate();
        initializeDependencies();
    }
    
    /**
     * 初始化依赖
     * 使用简单的手动依赖注入
     * 在实际项目中可以使用 Hilt 或 Koin
     */
    private void initializeDependencies() {
        // 配置
        config = new AppConfig(this);
        
        // 数据层
        ShellCommandExecutor executor = new ShellCommandExecutor();
        repository = new ProxyRepositoryImpl(this, executor, config);
        
        // 业务逻辑层
        clickHandler = new ClickHandler(repository, config);
        
        // UI 层
        clickDetector = new DoubleClickDetector(config.getDoubleClickTime());
        vibrationHelper = new VibrationHelper(this);
        
        // 线程管理
        backgroundExecutor = Executors.newSingleThreadExecutor();
        mainHandler = new Handler(Looper.getMainLooper());
    }
    
    @Override
    public void onStartListening() {
        super.onStartListening();
        config.reloadCache(); // 重新加载配置
        
        if (getQsTile() != null) {
            tileUpdater = new TileUpdater(getQsTile(), 
                new TileUpdater.DefaultIconProvider(this));
        }
        
        logInfo("Tile is listening, updating state...");
        updateTileToRealState(false);
    }
    
    @Override
    public void onClick() {
        super.onClick();
        
        clickDetector.onClick(new DoubleClickDetector.ClickListener() {
            @Override
            public void onSingleClick() {
                logDebug("Single click detected");
                handleSingleClick();
            }
            
            @Override
            public void onDoubleClick() {
                logDebug("Double click detected");
                handleDoubleClick();
            }
        });
    }
    
    /**
     * 处理单击
     */
    private void handleSingleClick() {
        backgroundExecutor.execute(() -> {
            try {
                logInfo("Processing single click...");
                
                // 执行业务逻辑
                ClickHandler.ClickResult result = clickHandler.handleSingleClick();
                
                // 预测性 UI 更新
                mainHandler.postDelayed(() -> 
                    updateTilePredictively(result), 
                    config.getPredictiveDelay()
                );
                
                // 振动反馈
                if (result.getTargetState() == TileState.COMPLETELY_OFF || 
                    result.getTargetState() == TileState.PROXY_MODE) {
                    mainHandler.post(() -> 
                        vibrationHelper.vibrate(config.getVibrationDuration())
                    );
                }
                
                // 验证真实状态
                mainHandler.postDelayed(() -> 
                    updateTileToRealState(true), 
                    VERIFICATION_DELAY_MS
                );
                
            } catch (Exception e) {
                logError("Error handling single click", e);
            }
        });
    }
    
    /**
     * 处理双击
     */
    private void handleDoubleClick() {
        backgroundExecutor.execute(() -> {
            try {
                logInfo("Processing double click...");
                
                // 执行业务逻辑
                ClickHandler.ClickResult result = clickHandler.handleDoubleClick();
                
                if (!result.isSuccess()) {
                    logWarning("Double click ignored in current state");
                    return;
                }
                
                // 预测性 UI 更新
                mainHandler.postDelayed(() -> 
                    updateTilePredictively(result), 
                    config.getPredictiveDelay()
                );
                
                // 振动反馈
                if (result.getTargetState() == TileState.COMPLETELY_OFF) {
                    mainHandler.post(() -> 
                        vibrationHelper.vibrate(config.getVibrationDuration())
                    );
                }
                
                // 验证真实状态
                mainHandler.postDelayed(() -> 
                    updateTileToRealState(true), 
                    VERIFICATION_DELAY_MS
                );
                
            } catch (Exception e) {
                logError("Error handling double click", e);
            }
        });
    }
    
    /**
     * 预测性更新磁贴 UI
     * 在后台操作完成前先更新 UI，提供即时反馈
     */
    private void updateTilePredictively(@NonNull ClickHandler.ClickResult result) {
        if (tileUpdater == null) return;
        
        logDebug("Predictive UI update: " + result.getTargetState() + " - " + result.getLabel());
        tileUpdater.updateTile(result.getTargetState(), result.getLabel());
    }
    
    /**
     * 更新磁贴到真实状态
     * @param isVerification 是否是验证更新
     */
    private void updateTileToRealState(boolean isVerification) {
        backgroundExecutor.execute(() -> {
            try {
                if (tileUpdater == null) return;
                
                logDebug(isVerification ? "Verifying real state..." : "Updating to real state...");
                
                // 获取真实状态
                TileState realState = repository.getCurrentState();
                ProxyNode realNode = (realState == TileState.PROXY_MODE || 
                                     realState == TileState.LOAD_BALANCE_MODE) 
                    ? repository.getCurrentNode() 
                    : null;
                
                String label = realNode != null ? realNode.getName() : realState.getDefaultLabel();
                
                logInfo("Real state: " + realState + " - " + label);
                
                // 更新 UI
                mainHandler.post(() -> tileUpdater.updateTile(realState, label));
                
            } catch (Exception e) {
                logError("Error updating tile state", e);
            }
        });
    }
    
    @Override
    public void onDestroy() {
        super.onDestroy();
        cleanup();
    }
    
    /**
     * 清理资源
     */
    private void cleanup() {
        if (clickDetector != null) {
            clickDetector.cleanup();
        }
        
        if (mainHandler != null) {
            mainHandler.removeCallbacksAndMessages(null);
        }
        
        if (backgroundExecutor != null) {
            backgroundExecutor.shutdownNow();
        }
        
        logDebug("Service destroyed, resources cleaned up");
    }
    
    // === 日志方法 ===
    
    private void logDebug(String message) {
        if (config != null && config.isLoggingEnabled()) {
            Log.d(TAG, message);
            broadcastLog("D", message);
        }
    }
    
    private void logInfo(String message) {
        if (config != null && config.isLoggingEnabled()) {
            Log.i(TAG, message);
            broadcastLog("I", message);
        }
    }
    
    private void logWarning(String message) {
        Log.w(TAG, message);
        if (config != null && config.isLoggingEnabled()) {
            broadcastLog("W", message);
        }
    }
    
    private void logError(String message, Exception e) {
        Log.e(TAG, message, e);
        broadcastLog("E", message + ": " + e.getMessage());
    }
    
    private void broadcastLog(String level, String message) {
        Intent intent = new Intent(MainActivity.ACTION_LOG_BROADCAST);
        intent.putExtra(MainActivity.EXTRA_LOG_MESSAGE, "[" + level + "] " + message);
        sendBroadcast(intent);
    }
}
