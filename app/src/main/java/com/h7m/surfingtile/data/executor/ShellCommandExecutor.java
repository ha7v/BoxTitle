package com.h7m.surfingtile.data.executor;

import androidx.annotation.NonNull;

import com.h7m.surfingtile.domain.model.CommandResult;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

/**
 * Shell 命令执行器
 * 负责执行 root 命令并返回结果
 * 单一职责：只负责命令执行
 */
public class ShellCommandExecutor {
    
    private static final int DEFAULT_TIMEOUT_MS = 5000;
    
    /**
     * 执行 root 命令
     * @param command 要执行的命令
     * @return 命令执行结果
     */
    @NonNull
    public CommandResult executeRootCommand(@NonNull String command) {
        return executeRootCommand(command, DEFAULT_TIMEOUT_MS);
    }

    /**
     * 执行 root 命令（带超时）
     * @param command 要执行的命令
     * @param timeoutMs 超时时间（毫秒）
     * @return 命令执行结果
     */
    @NonNull
    public CommandResult executeRootCommand(@NonNull String command, int timeoutMs) {
        long startTime = System.currentTimeMillis();
        Process process = null;
        StringBuilder output = new StringBuilder();
        int exitCode = -1;

        try {
            ProcessBuilder pb = new ProcessBuilder("su", "-c", command);
            pb.redirectErrorStream(true); // 合并 stderr 到 stdout，避免死锁
            process = pb.start();

            // 读取输出
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                    
                    // 检查超时
                    if (System.currentTimeMillis() - startTime > timeoutMs) {
                        process.destroy();
                        return new CommandResult(-1, output.toString(), "Timeout", 
                                System.currentTimeMillis() - startTime);
                    }
                }
            }

            exitCode = process.waitFor();
        } catch (IOException e) {
            return new CommandResult(-1, output.toString(), 
                    "IOException: " + e.getMessage(), 
                    System.currentTimeMillis() - startTime);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new CommandResult(-1, output.toString(), 
                    "Interrupted: " + e.getMessage(), 
                    System.currentTimeMillis() - startTime);
        } finally {
            if (process != null) {
                process.destroy();
            }
        }

        return new CommandResult(exitCode, output.toString(), "", 
                System.currentTimeMillis() - startTime);
    }
}
