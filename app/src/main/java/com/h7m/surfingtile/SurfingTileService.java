// SurfingTileService.java (With Customizable Predictive Delay)
package com.h7m.surfingtile;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.util.Log;
import androidx.preference.PreferenceManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SurfingTileService extends TileService {
    private static final String TAG = "SurfingTileService";

    // --- SharedPreferences Keys ---
    private static final String PREFS_NAME_LEGACY = "ClashTilePrefs";
    private static final String KEY_LAST_NODE = "clash_last_node";
    private static final String PREF_KEY_LOGGING_ENABLED = "enable_logging";


    private final ExecutorService backgroundExecutor = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());

    // --- 用户可自定义的设置 ---
    private long predictiveDelay; // 新增：用于存储预测性UI更新的延迟
    private long doubleClickTimeDelta;
    private long vibrationDuration;
    private String nodeAdblockOnly;
    private String nodeLoadBalance;
    private String defaultNode;
    private boolean loggingEnabled;

    // --- 用户可自定义的Shell命令 ---
    private String commandCheckOff;
    private String commandTurnOn;
    private String commandTurnOff;
    private String commandGetNode;
    private String commandSetNode;

    private int clickCount = 0;
    private Runnable singleClickRunnable;

    private enum TileStatus {
        COMPLETELY_OFF,
        ADBLOCK_MODE,
        PROXY_MODE,
        LOAD_BALANCE_MODE
    }

    private void loadPreferences() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        logAndBroadcast("D", "--- Loading preferences ---");

        loggingEnabled = prefs.getBoolean(PREF_KEY_LOGGING_ENABLED, false);

        try {
            doubleClickTimeDelta = Long.parseLong(prefs.getString("timer_duration", "400"));
            // MODIFIED: Added predictive_delay loading
            predictiveDelay = Long.parseLong(prefs.getString("predictive_delay", "100"));
            vibrationDuration = Long.parseLong(prefs.getString("vibration_duration", "3"));
        } catch (NumberFormatException e) {
            logAndBroadcast("W", "Failed to parse custom timer/duration settings, using defaults.");
            doubleClickTimeDelta = 400;
            // MODIFIED: Added safe default for predictive_delay
            predictiveDelay = 100;
            vibrationDuration = 3;
        }
        nodeAdblockOnly = prefs.getString("node_adblock", "国内直连");
        nodeLoadBalance = prefs.getString("node_load_balance", "下载负载均衡");
        defaultNode = prefs.getString("default_node", "自动选择");

        commandCheckOff = prefs.getString("command_check_off", "'/data/adb/box/scripts/box.service status | grep -q \"已关闭\"'");
        commandTurnOn = prefs.getString("command_turn_on", "'/data/adb/box/scripts/box.service start'");
        commandTurnOff = prefs.getString("command_turn_off", "'/data/adb/box/scripts/box.service stop'");
        commandGetNode = prefs.getString("command_get_node", "curl -s --max-time 1 \"http://127.0.0.1:9090/proxies/主要节点\" | grep -o '\"now\":\"[^\"]*\"' | sed 's/\"now\":\"\\(.*\\)\"/\\1/'");
        commandSetNode = prefs.getString("command_set_node", "curl -s -X PUT \"http://127.0.0.1:9090/proxies/主要节点\" -H \"Content-Type: application/json\" -d '{ \"name\": \"${node_name}\" }'");

        logAndBroadcast("D", "Logging Enabled: " + loggingEnabled);
        logAndBroadcast("D", "DoubleClickTimeDelta: " + doubleClickTimeDelta);
        logAndBroadcast("D", "PredictiveDelay: " + predictiveDelay); // MODIFIED: Added logging for the new value
        logAndBroadcast("D", "--------------------------");
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (backgroundExecutor != null) {
            backgroundExecutor.shutdownNow();
        }
        handler.removeCallbacksAndMessages(null);
        logAndBroadcast("D", "Service destroyed. Executor shutdown.");
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        loadPreferences();
        logAndBroadcast("I", "Tile is listening, updating state...");
        updateTileState(false);
    }

    @Override
    public void onClick() {
        super.onClick();
        clickCount++;
        if (clickCount == 1) {
            singleClickRunnable = () -> {
                logAndBroadcast("D", "Double-click timer expired. Executing SINGLE click.");
                handleSingleClick();
                clickCount = 0;
            };
            handler.postDelayed(singleClickRunnable, doubleClickTimeDelta);
        } else if (clickCount == 2) {
            logAndBroadcast("D", "Second click detected. Executing DOUBLE click.");
            if (singleClickRunnable != null) {
                handler.removeCallbacks(singleClickRunnable);
            }
            handleDoubleClick();
            clickCount = 0;
        }
    }

    private void handleSingleClick() {
        backgroundExecutor.execute(() -> {
            final TileStatus currentStatus = getCurrentTileStatus();
            final String currentNode = (currentStatus == TileStatus.PROXY_MODE) ? getCurrentClashNode() : null;
            logAndBroadcast("I", "Processing SINGLE CLICK. Current status is " + currentStatus + (currentNode != null ? " (" + currentNode + ")" : ""));

            TileStatus targetStatus;
            String targetLabel;
            Runnable backgroundAction;

            switch (currentStatus) {
                case COMPLETELY_OFF:
                    targetStatus = TileStatus.PROXY_MODE; targetLabel = getLastUsedNode(); backgroundAction = this::actionTurnOn; break;
                case ADBLOCK_MODE:
                    targetStatus = TileStatus.PROXY_MODE; targetLabel = getLastUsedNode(); backgroundAction = () -> setClashNode(getLastUsedNode()); break;
                case PROXY_MODE:
                    targetStatus = TileStatus.ADBLOCK_MODE; targetLabel = nodeAdblockOnly;
                    backgroundAction = () -> actionSwitchToAdBlock(currentNode); break;
                case LOAD_BALANCE_MODE:
                    targetStatus = TileStatus.ADBLOCK_MODE; targetLabel = nodeAdblockOnly; backgroundAction = () -> setClashNode(nodeAdblockOnly); break;
                default: return;
            }

            logAndBroadcast("I", "Single Click Decision: From " + currentStatus + " -> " + targetStatus + " (" + targetLabel + ")");
            // MODIFIED: Use postDelayed with the customizable value
            handler.postDelayed(() -> updateTilePredictively(targetStatus, targetLabel), predictiveDelay);
            backgroundAction.run();
            logAndBroadcast("D", "Background action finished. Scheduling verification.");
            handler.postDelayed(() -> updateTileState(true), 1200);
        });
    }

    private void handleDoubleClick() {
        backgroundExecutor.execute(() -> {
            final TileStatus currentStatus = getCurrentTileStatus();
            logAndBroadcast("I", "Processing DOUBLE CLICK. Current status is " + currentStatus);

            if (currentStatus != TileStatus.ADBLOCK_MODE && currentStatus != TileStatus.PROXY_MODE) {
                logAndBroadcast("W", "Double click ignored. Not in an applicable state: " + currentStatus);
                return;
            }

            TileStatus targetStatus;
            String targetLabel;
            Runnable backgroundAction;

            switch (currentStatus) {
                case ADBLOCK_MODE:
                    targetStatus = TileStatus.COMPLETELY_OFF; targetLabel = "Surfing OFF"; backgroundAction = this::actionTurnOff; break;
                case PROXY_MODE:
                    targetStatus = TileStatus.LOAD_BALANCE_MODE; targetLabel = nodeLoadBalance; backgroundAction = () -> setClashNode(nodeLoadBalance); break;
                default: return;
            }

            logAndBroadcast("I", "Double Click Decision: From " + currentStatus + " -> " + targetStatus + " (" + targetLabel + ")");
            // MODIFIED: Use postDelayed with the customizable value
            handler.postDelayed(() -> updateTilePredictively(targetStatus, targetLabel), predictiveDelay);
            backgroundAction.run();
            logAndBroadcast("D", "Background action finished. Scheduling verification.");
            handler.postDelayed(() -> updateTileState(true), 1200);
        });
    }

    private void actionTurnOn() {
        logAndBroadcast("I", "Action: [ON] Executing turn-on command.");
        executeRootCommand(commandTurnOn);
        handler.post(this::vibrate);
        try {
            logAndBroadcast("D", "Waiting 800ms for service to restart...");
            Thread.sleep(800);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        logAndBroadcast("I", "Action: [ON] Setting node to last used: " + getLastUsedNode());
        setClashNode(getLastUsedNode());
    }

    private void actionTurnOff() {
        logAndBroadcast("I", "Action: [OFF] Executing turn-off command.");
        executeRootCommand(commandTurnOff);
        handler.post(this::vibrate);
    }

    private void actionSwitchToAdBlock(String currentNode) {
        if (currentNode != null && !currentNode.equals(nodeAdblockOnly) && !currentNode.equals(nodeLoadBalance)) {
            saveLastUsedNode(currentNode);
        }
        logAndBroadcast("I", "Action: Switching to AdBlock mode.");
        setClashNode(nodeAdblockOnly);
    }

    private void updateTilePredictively(TileStatus targetStatus, String targetLabel) {
        final Tile qsTile = getQsTile();
        if (qsTile == null) return;
        logAndBroadcast("D", "Predictive UI Update: Target is " + targetStatus + ", Label: " + targetLabel);
        qsTile.setLabel(targetLabel);
        switch (targetStatus) {
            case COMPLETELY_OFF:
            case ADBLOCK_MODE:
                qsTile.setState(Tile.STATE_INACTIVE);
                qsTile.setIcon(targetStatus == TileStatus.ADBLOCK_MODE ? Icon.createWithResource(this, R.drawable.ic_adblock_only) : Icon.createWithResource(this, R.drawable.ic_surfing_off));
                break;
            case PROXY_MODE:
            case LOAD_BALANCE_MODE:
                qsTile.setState(Tile.STATE_ACTIVE);
                qsTile.setIcon(targetStatus == TileStatus.LOAD_BALANCE_MODE ? Icon.createWithResource(this, R.drawable.ic_load_balance) : Icon.createWithResource(this, R.drawable.ic_surfing_tile));
                break;
        }
        qsTile.updateTile();
    }

    private void updateTileState(boolean isVerification) {
        backgroundExecutor.execute(() -> {
            final Tile qsTile = getQsTile();
            if (qsTile == null) return;
            logAndBroadcast("D", isVerification ? "--- Verifying Real State ---" : "--- Updating Initial State ---");
            final TileStatus realStatus = getCurrentTileStatus();
            final String realNode = (realStatus == TileStatus.PROXY_MODE || realStatus == TileStatus.LOAD_BALANCE_MODE) ? getCurrentClashNode() : null;
            logAndBroadcast("I", "Verification Result: Real status is " + realStatus + (realNode != null ? " (" + realNode + ")" : ""));
            handler.post(() -> {
                String realLabel;
                int realState;
                Icon realIcon;
                switch (realStatus) {
                    case COMPLETELY_OFF:
                        realState = Tile.STATE_INACTIVE; realIcon = Icon.createWithResource(this, R.drawable.ic_surfing_off); realLabel = "Surfing OFF"; break;
                    case ADBLOCK_MODE:
                        realState = Tile.STATE_INACTIVE; realIcon = Icon.createWithResource(this, R.drawable.ic_adblock_only); realLabel = nodeAdblockOnly; break;
                    case PROXY_MODE:
                        realState = Tile.STATE_ACTIVE; realIcon = Icon.createWithResource(this, R.drawable.ic_surfing_tile); realLabel = (realNode != null) ? realNode : "Proxy"; break;
                    case LOAD_BALANCE_MODE:
                        realState = Tile.STATE_ACTIVE; realIcon = Icon.createWithResource(this, R.drawable.ic_load_balance); realLabel = (realNode != null) ? realNode : nodeLoadBalance; break;
                    default: return;
                }
                if (isVerification && qsTile.getState() == realState && qsTile.getLabel().equals(realLabel)) {
                    logAndBroadcast("D", "Verification passed. UI is already correct.");
                    return;
                }
                logAndBroadcast("I", (isVerification ? "Correcting UI to real state: " : "Setting UI to real state: ") + realLabel);
                qsTile.setState(realState);
                qsTile.setIcon(realIcon);
                qsTile.setLabel(realLabel);
                qsTile.updateTile();
            });
        });
    }

    private void vibrate() {
        if (vibrationDuration <= 0) return;
        Vibrator vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (vibrator == null || !vibrator.hasVibrator()) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(vibrationDuration, VibrationEffect.DEFAULT_AMPLITUDE));
        } else {
            //noinspection deprecation
            vibrator.vibrate(vibrationDuration);
        }
    }

    private TileStatus getCurrentTileStatus() {
        logAndBroadcast("D", "Checking current tile status...");
        CommandResult checkOffResult = executeRootCommand(commandCheckOff);
        if (checkOffResult.exitCode == 0) {
            logAndBroadcast("D", "Status check: 'command_check_off' succeeded. Status is COMPLETELY_OFF.");
            return TileStatus.COMPLETELY_OFF;
        }
        logAndBroadcast("D", "Status check: 'command_check_off' failed. Getting current node...");
        String currentNode = getCurrentClashNode();
        if (currentNode == null) {
            logAndBroadcast("W", "Status check: Failed to get current node. Assuming COMPLETELY_OFF.");
            return TileStatus.COMPLETELY_OFF;
        }
        logAndBroadcast("D", "Status check: Current node is '" + currentNode + "'.");
        if (nodeAdblockOnly.equals(currentNode)) return TileStatus.ADBLOCK_MODE;
        if (nodeLoadBalance.equals(currentNode)) return TileStatus.LOAD_BALANCE_MODE;
        return TileStatus.PROXY_MODE;
    }

    private String getCurrentClashNode() {
        CommandResult result = executeRootCommand(commandGetNode);
        if (result.exitCode == 0 && result.stdout != null && !result.stdout.trim().isEmpty()) {
            return result.stdout.trim();
        }
        logAndBroadcast("W", "Failed to get current node from command.");
        return null;
    }

    private void setClashNode(String nodeName) {
        if (nodeName == null || nodeName.trim().isEmpty()) {
            logAndBroadcast("W", "Cannot set Clash node: nodeName is null or empty.");
            return;
        }
        String jsonEscapedNodeName = nodeName.replace("\"", "\\\"");
        String finalCommand = commandSetNode.replace("${node_name}", jsonEscapedNodeName);
        executeRootCommand(finalCommand);
    }

    private void saveLastUsedNode(String nodeName) {
        if (nodeName == null || nodeName.trim().isEmpty()) return;
        getSharedPreferences(PREFS_NAME_LEGACY, Context.MODE_PRIVATE).edit().putString(KEY_LAST_NODE, nodeName).apply();
        logAndBroadcast("D", "Saved last used node: " + nodeName);
    }

    private String getLastUsedNode() {
        String lastNode = getSharedPreferences(PREFS_NAME_LEGACY, Context.MODE_PRIVATE).getString(KEY_LAST_NODE, defaultNode);
        logAndBroadcast("D", "Retrieved last used node: " + lastNode);
        return lastNode;
    }

    private void logAndBroadcast(String level, String message) {
        if (!loggingEnabled) {
            if ("E".equalsIgnoreCase(level)) {
                Log.e(TAG, message);
            }
            return;
        }

        switch (level.toUpperCase()) {
            case "E": Log.e(TAG, message); break;
            case "W": Log.w(TAG, message); break;
            case "I": Log.i(TAG, message); break;
            default: Log.d(TAG, message); break;
        }
        Intent intent = new Intent(MainActivity.ACTION_LOG_BROADCAST);
        intent.putExtra(MainActivity.EXTRA_LOG_MESSAGE, "[" + level.toUpperCase() + "] " + message);
        sendBroadcast(intent);
    }

    private static class CommandResult {
        final int exitCode;
        final String stdout;
        final String stderr;
        CommandResult(int exitCode, String stdout, String stderr) { this.exitCode = exitCode; this.stdout = stdout; this.stderr = stderr; }
    }

    private CommandResult executeRootCommand(String command) {
        logAndBroadcast("D", "Executing command: " + command);
        Process process = null;
        StringBuilder output = new StringBuilder();
        int exitCode = -1;
        try {
            // Use ProcessBuilder to merge stderr into stdout preventing deadlocks
            ProcessBuilder pb = new ProcessBuilder("su", "-c", command);
            pb.redirectErrorStream(true);
            process = pb.start();

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line; 
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                }
            }
            exitCode = process.waitFor();
        } catch (IOException | InterruptedException e) {
            logAndBroadcast("E", "Exception executing command: " + e.getMessage());
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
        } finally {
            if (process != null) process.destroy();
        }

        String outputTrimmed = output.toString().trim();
        logAndBroadcast("D", "  -> Exit Code: " + exitCode);
        if (!outputTrimmed.isEmpty()) {
            logAndBroadcast("D", "  -> Output: " + outputTrimmed.replace("\n", " | "));
        }

        // Merged output is passed as stdout; stderr is empty since it's merged.
        return new CommandResult(exitCode, output.toString(), "");
    }
}