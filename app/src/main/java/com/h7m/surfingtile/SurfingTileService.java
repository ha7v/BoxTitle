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

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 磁贴服务
 * 
 * 架构特点：
 * 1. 职责分离：UI 更新、业务逻辑、数据访问分离
 * 2. 线程安全：使用 AtomicInteger 和同步机制
 * 3. 可测试性：依赖注入，易于 mock
 * 4. 可维护性：代码结构清晰，易于理解和修改
 * 5. 性能优化：配置缓存，减少 I/O 操作
 * 6. 预测性 UI：点击后立即更新 UI，提供即时反馈
 */
public class SurfingTileService extends TileService {
    
    private static final String TAG = "SurfingTileService";
    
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
    
    // 更新序列号，用于避免过时更新的竞态条件
    private final AtomicInteger updateSequence = new AtomicInteger(0);
    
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
        int sequence = updateSequence.incrementAndGet();
        updateTileToRealState(false, sequence);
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
                // 生成新的序列号
                final int sequence = updateSequence.incrementAndGet();
                logInfo("Processing single click (seq: " + sequence + ")...");
                
                // 立即进行预测性 UI 更新（在后台线程开始前）
                // 这样用户能获得即时反馈
                ClickHandler.ClickResult predictedResult = clickHandler.predictSingleClickResult();
                long predictiveDelay = config.getPredictiveDelay();
                
                if (predictiveDelay > 0) {
                    mainHandler.postDelayed(() -> 
                        updateTilePredictively(predictedResult, sequence), 
                        predictiveDelay
                    );
                } else {
                    // 立即更新，无延迟
                    mainHandler.post(() -> 
                        updateTilePredictively(predictedResult, sequence)
                    );
                }
                
                // 执行业务逻辑
                ClickHandler.ClickResult result = clickHandler.handleSingleClick();
                
                // 振动反馈
                if (result.getTargetState() == TileState.COMPLETELY_OFF || 
                    result.getTargetState() == TileState.PROXY_MODE) {
                    mainHandler.post(() -> 
                        vibrationHelper.vibrate(config.getVibrationDuration())
                    );
                }
                
                // 验证真实状态
                mainHandler.postDelayed(() -> 
                    updateTileToRealState(true, sequence), 
                    config.getVerificationDelay()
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
                // 生成新的序列号
                final int sequence = updateSequence.incrementAndGet();
                logInfo("Processing double click (seq: " + sequence + ")...");
                
                // 立即进行预测性 UI 更新
                ClickHandler.ClickResult predictedResult = clickHandler.predictDoubleClickResult();
                
                if (!predictedResult.isSuccess()) {
                    logWarning("Double click ignored in current state");
                    return;
                }
                
                long predictiveDelay = config.getPredictiveDelay();
                if (predictiveDelay > 0) {
                    mainHandler.postDelayed(() -> 
                        updateTilePredictively(predictedResult, sequence), 
                        predictiveDelay
                    );
                } else {
                    // 立即更新，无延迟
                    mainHandler.post(() -> 
                        updateTilePredictively(predictedResult, sequence)
                    );
                }
                
                // 执行业务逻辑
                ClickHandler.ClickResult result = clickHandler.handleDoubleClick();
                
                // 振动反馈
                if (result.getTargetState() == TileState.COMPLETELY_OFF) {
                    mainHandler.post(() -> 
                        vibrationHelper.vibrate(config.getVibrationDuration())
                    );
                }
                
                // 验证真实状态
                mainHandler.postDelayed(() -> 
                    updateTileToRealState(true, sequence), 
                    config.getVerificationDelay()
                );
                
            } catch (Exception e) {
                logError("Error handling double click", e);
            }
        });
    }
    
    /**
     * 预测性更新磁贴 UI
     * 在后台操作完成前先更新 UI，提供即时反馈
     * @param result 预测的结果
     * @param sequence 更新序列号
     */
    private void updateTilePredictively(@NonNull ClickHandler.ClickResult result, int sequence) {
        if (tileUpdater == null) return;
        
        // 检查序列号，如果已过期则跳过
        if (sequence < updateSequence.get()) {
            logDebug("Skipping outdated predictive update (seq: " + sequence + ")");
            return;
        }
        
        logDebug("Predictive UI update (seq: " + sequence + "): " + result.getTargetState() + " - " + result.getLabel());
        tileUpdater.updateTile(result.getTargetState(), result.getLabel());
    }
    
    /**
     * 更新磁贴到真实状态
     * @param isVerification 是否是验证更新
     * @param sequence 更新序列号
     */
    private void updateTileToRealState(boolean isVerification, int sequence) {
        updateTileToRealState(isVerification, sequence, 1);
    }
    
    /**
     * 更新磁贴到真实状态（支持多次验证）
     * @param isVerification 是否是验证更新
     * @param sequence 更新序列号
     * @param attemptCount 当前尝试次数
     */
    private void updateTileToRealState(boolean isVerification, int sequence, int attemptCount) {
        backgroundExecutor.execute(() -> {
            try {
                if (tileUpdater == null) return;
                
                // 检查序列号，如果已过期则跳过
                if (sequence < updateSequence.get()) {
                    logDebug("Skipping outdated verification (seq: " + sequence + ", attempt: " + attemptCount + ")");
                    return;
                }
                
                String logPrefix = isVerification 
                    ? "Verifying real state (seq: " + sequence + ", attempt " + attemptCount + ")..." 
                    : "Updating to real state (seq: " + sequence + ")...";
                logDebug(logPrefix);
                
                // 获取真实状态
                TileState realState = repository.getCurrentState();
                ProxyNode realNode = null;
                
                // 所有非 OFF 状态都需要获取节点信息
                if (realState != TileState.COMPLETELY_OFF) {
                    realNode = repository.getCurrentNode();
                }
                
                // 确定显示标签
                String label;
                if (realNode != null) {
                    label = realNode.getName();
                } else if (realState == TileState.COMPLETELY_OFF) {
                    label = realState.getDefaultLabel();
                } else {
                    // 无法获取节点但服务在运行，使用默认标签
                    label = "Unknown";
                }
                
                logInfo("Real state (seq: " + sequence + "): " + realState + " - " + label);
                
                // 更新 UI
                final String finalLabel = label;
                final TileState finalState = realState;
                mainHandler.post(() -> {
                    // 再次检查序列号
                    if (sequence >= updateSequence.get()) {
                        tileUpdater.updateTile(finalState, finalLabel);
                    } else {
                        logDebug("Skipping outdated UI update (seq: " + sequence + ")");
                    }
                });
                
                // 二次验证逻辑：如果是第一次验证且状态不是 OFF，进行第二次验证
                if (isVerification && attemptCount == 1 && realState != TileState.COMPLETELY_OFF) {
                    long secondVerificationDelay = config.getVerificationDelay() + config.getSecondVerificationDelay();
                    logDebug("Scheduling second verification in " + secondVerificationDelay + "ms");
                    
                    mainHandler.postDelayed(() -> 
                        updateTileToRealState(true, sequence, 2), 
                        secondVerificationDelay
                    );
                }
                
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
