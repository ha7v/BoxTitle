package com.h7m.surfingtile.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Shell 命令执行结果
 * 不可变对象
 */
public final class CommandResult {
    private final int exitCode;
    private final String stdout;
    private final String stderr;
    private final long executionTimeMs;

    public CommandResult(int exitCode, @Nullable String stdout, @Nullable String stderr, long executionTimeMs) {
        this.exitCode = exitCode;
        this.stdout = stdout != null ? stdout : "";
        this.stderr = stderr != null ? stderr : "";
        this.executionTimeMs = executionTimeMs;
    }

    public int getExitCode() {
        return exitCode;
    }

    @NonNull
    public String getStdout() {
        return stdout;
    }

    @NonNull
    public String getStderr() {
        return stderr;
    }

    public long getExecutionTimeMs() {
        return executionTimeMs;
    }

    public boolean isSuccess() {
        return exitCode == 0;
    }

    @NonNull
    public String getOutput() {
        return stdout.trim();
    }

    @Override
    @NonNull
    public String toString() {
        return "CommandResult{exitCode=" + exitCode + 
               ", executionTime=" + executionTimeMs + "ms" +
               ", stdout='" + stdout.substring(0, Math.min(50, stdout.length())) + "...'}";
    }
}
