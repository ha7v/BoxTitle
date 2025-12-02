package com.h7m.surfingtile.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * 代理节点数据模型
 * 不可变对象，线程安全
 */
public final class ProxyNode {
    private final String name;
    private final long timestamp;

    public ProxyNode(@NonNull String name) {
        this(name, System.currentTimeMillis());
    }

    public ProxyNode(@NonNull String name, long timestamp) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Node name cannot be null or empty");
        }
        this.name = name.trim();
        this.timestamp = timestamp;
    }

    @NonNull
    public String getName() {
        return name;
    }

    public long getTimestamp() {
        return timestamp;
    }

    @Override
    public boolean equals(@Nullable Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof ProxyNode)) return false;
        ProxyNode other = (ProxyNode) obj;
        return name.equals(other.name);
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }

    @Override
    @NonNull
    public String toString() {
        return "ProxyNode{name='" + name + "', timestamp=" + timestamp + '}';
    }
}
