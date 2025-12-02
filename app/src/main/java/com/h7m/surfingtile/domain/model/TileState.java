package com.h7m.surfingtile.domain.model;

/**
 * 磁贴状态枚举
 * 使用枚举而不是字符串，提供类型安全
 */
public enum TileState {
    /** 完全关闭 */
    COMPLETELY_OFF("Surfing OFF", false),
    
    /** 仅去广告模式（使用节点自身名称） */
    ADBLOCK_MODE("", false),
    
    /** 代理模式 */
    PROXY_MODE("Proxy", true),
    
    /** 负载均衡模式 */
    LOAD_BALANCE_MODE("Load Balance", true);

    private final String defaultLabel;
    private final boolean isActive;

    TileState(String defaultLabel, boolean isActive) {
        this.defaultLabel = defaultLabel;
        this.isActive = isActive;
    }

    public String getDefaultLabel() {
        return defaultLabel;
    }

    public boolean isActive() {
        return isActive;
    }
}
