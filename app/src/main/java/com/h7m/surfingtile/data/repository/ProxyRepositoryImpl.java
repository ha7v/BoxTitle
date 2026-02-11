package com.h7m.surfingtile.data.repository;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h7m.surfingtile.data.config.AppConfig;
import com.h7m.surfingtile.data.executor.ShellCommandExecutor;
import com.h7m.surfingtile.domain.model.CommandResult;
import com.h7m.surfingtile.domain.model.ProxyNode;
import com.h7m.surfingtile.domain.model.TileState;
import com.h7m.surfingtile.domain.repository.ProxyRepository;

/**
 * 代理服务仓库实现
 * 负责与底层 Shell 命令和配置交互
 */
public class ProxyRepositoryImpl implements ProxyRepository {

    private static final String TAG = "ProxyRepository";
    private static final String PREFS_NAME = "ClashTilePrefs";
    private static final String KEY_LAST_NODE = "clash_last_node";
    private static final String KEY_CURRENT_STATE = "tile_current_state";

    private final ShellCommandExecutor executor;
    private final AppConfig config;
    private final SharedPreferences prefs;

    public ProxyRepositoryImpl(@NonNull Context context,
            @NonNull ShellCommandExecutor executor,
            @NonNull AppConfig config) {
        this.executor = executor;
        this.config = config;
        this.prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    @Override
    public boolean isServiceOff() {
        CommandResult result = executor.executeRootCommand(config.getCmdCheckOn());
        boolean isOn = result.isSuccess();
        boolean isOff = !isOn;
        logDebug("Service status check: " + (isOn ? "running" : "stopped") + " (exit code: " + result.getExitCode()
                + ")");
        return isOff;
    }

    @Override
    @Nullable
    public ProxyNode getCurrentNode() {
        CommandResult result = executor.executeRootCommand(config.getCmdGetNode());
        if (result.isSuccess() && !result.getOutput().isEmpty()) {
            String nodeName = result.getOutput();
            logDebug("Current node: " + nodeName);
            return new ProxyNode(nodeName);
        }
        logWarning("Failed to get current node");
        return null;
    }

    @Override
    public boolean setNode(@NonNull ProxyNode node) {
        String nodeName = node.getName();
        String jsonEscaped = nodeName.replace("\"", "\\\"");
        String command = config.getCmdSetNode().replace("${node_name}", jsonEscaped);

        CommandResult result = executor.executeRootCommand(command);
        boolean success = result.isSuccess();

        if (success) {
            logInfo("Node set to: " + nodeName);
        } else {
            logWarning("Failed to set node: " + nodeName);
        }

        return success;
    }

    @Override
    public boolean turnOnService() {
        logInfo("Turning on service...");
        CommandResult result = executor.executeRootCommand(config.getCmdTurnOn());
        boolean success = result.isSuccess();

        if (success) {
            logInfo("Service turned on successfully");
        } else {
            logWarning("Failed to turn on service");
        }

        return success;
    }

    @Override
    public boolean turnOffService() {
        logInfo("Turning off service...");
        CommandResult result = executor.executeRootCommand(config.getCmdTurnOff());
        boolean success = result.isSuccess();

        if (success) {
            logInfo("Service turned off successfully");
        } else {
            logWarning("Failed to turn off service");
        }

        return success;
    }

    @Override
    @NonNull
    public TileState getCurrentState() {
        // 1. 检查服务实际运行状态（硬性事实，最高优先级）
        if (isServiceOff()) {
            saveCurrentState(TileState.COMPLETELY_OFF);
            return TileState.COMPLETELY_OFF;
        }

        // 2. 服务在运行，优先使用显式保存的状态
        TileState savedState = getSavedState();
        if (savedState != null && savedState != TileState.COMPLETELY_OFF) {
            return savedState;
        }

        // 3. 回退：从当前节点推断状态（仅用于首次启动/迁移/异常恢复）
        TileState inferredState = inferStateFromNode();
        saveCurrentState(inferredState);
        logDebug("State inferred from node (migration/recovery): " + inferredState);
        return inferredState;
    }

    @Override
    public void saveCurrentState(@NonNull TileState state) {
        prefs.edit().putString(KEY_CURRENT_STATE, state.name()).apply();
        logDebug("Saved current state: " + state);
    }

    /**
     * 读取显式保存的状态
     * 
     * @return 保存的状态，如果没有保存则返回 null
     */
    @Nullable
    private TileState getSavedState() {
        String stateName = prefs.getString(KEY_CURRENT_STATE, null);
        if (stateName == null)
            return null;
        try {
            return TileState.valueOf(stateName);
        } catch (IllegalArgumentException e) {
            logWarning("Invalid saved state: " + stateName);
            return null;
        }
    }

    /**
     * 从当前节点名推断状态（回退逻辑，仅用于迁移/恢复）
     */
    @NonNull
    private TileState inferStateFromNode() {
        ProxyNode currentNode = getCurrentNode();
        if (currentNode == null) {
            return TileState.COMPLETELY_OFF;
        }
        String nodeName = currentNode.getName();
        if (config.getNodeAdblock().equals(nodeName)) {
            return TileState.ADBLOCK_MODE;
        } else if (config.getNodeLoadBalance().equals(nodeName)) {
            return TileState.LOAD_BALANCE_MODE;
        } else {
            return TileState.PROXY_MODE;
        }
    }

    @Override
    public void saveLastUsedNode(@NonNull ProxyNode node) {
        String nodeName = node.getName();
        // 防护：拒绝保存特殊节点名作为上次使用的节点
        if (config.getNodeAdblock().equals(nodeName) ||
                config.getNodeLoadBalance().equals(nodeName)) {
            logWarning("Refusing to save special node as lastUsedNode: " + nodeName);
            return;
        }
        prefs.edit().putString(KEY_LAST_NODE, nodeName).apply();
        logDebug("Saved last used node: " + nodeName);
    }

    @Override
    @NonNull
    public ProxyNode getLastUsedNode() {
        String nodeName = prefs.getString(KEY_LAST_NODE, config.getDefaultNode());
        // 防护：如果保存的是特殊节点名，回退到默认节点
        if (config.getNodeAdblock().equals(nodeName) ||
                config.getNodeLoadBalance().equals(nodeName)) {
            logWarning("Last used node is a special node (" + nodeName + "), falling back to default");
            nodeName = config.getDefaultNode();
        }
        logDebug("Retrieved last used node: " + nodeName);
        return new ProxyNode(nodeName);
    }

    // 日志辅助方法
    private void logDebug(String message) {
        if (config.isLoggingEnabled()) {
            Log.d(TAG, message);
        }
    }

    private void logInfo(String message) {
        if (config.isLoggingEnabled()) {
            Log.i(TAG, message);
        }
    }

    private void logWarning(String message) {
        Log.w(TAG, message);
    }
}
