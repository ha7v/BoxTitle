package com.h7m.surfingtile.domain.usecase;

import androidx.annotation.NonNull;

import com.h7m.surfingtile.data.config.AppConfig;
import com.h7m.surfingtile.domain.model.ProxyNode;
import com.h7m.surfingtile.domain.model.TileState;
import com.h7m.surfingtile.domain.repository.ProxyRepository;

/**
 * 点击处理用例
 * 封装单击和双击的业务逻辑
 */
public class ClickHandler {
    
    private final ProxyRepository repository;
    private final AppConfig config;
    
    public ClickHandler(@NonNull ProxyRepository repository, @NonNull AppConfig config) {
        this.repository = repository;
        this.config = config;
    }
    
    /**
     * 处理单击事件
     * @return 目标状态和节点信息
     */
    @NonNull
    public ClickResult handleSingleClick() {
        TileState currentState = repository.getCurrentState();
        ProxyNode currentNode = (currentState == TileState.PROXY_MODE) 
            ? repository.getCurrentNode() 
            : null;
        
        switch (currentState) {
            case COMPLETELY_OFF:
                return handleOffToProxy();
                
            case ADBLOCK_MODE:
                return handleAdblockToProxy();
                
            case PROXY_MODE:
                return handleProxyToAdblock(currentNode);
                
            case LOAD_BALANCE_MODE:
                return handleLoadBalanceToAdblock();
                
            default:
                throw new IllegalStateException("Unknown state: " + currentState);
        }
    }
    
    /**
     * 处理双击事件
     * @return 目标状态和节点信息
     */
    @NonNull
    public ClickResult handleDoubleClick() {
        TileState currentState = repository.getCurrentState();
        
        switch (currentState) {
            case ADBLOCK_MODE:
                return handleAdblockToOff();
                
            case PROXY_MODE:
                return handleProxyToLoadBalance();
                
            default:
                // 其他状态不响应双击
                return new ClickResult(currentState, null, false);
        }
    }
    
    // === 单击状态转换 ===
    
    private ClickResult handleOffToProxy() {
        ProxyNode targetNode = repository.getLastUsedNode();
        boolean success = repository.turnOnService();
        
        if (success) {
            // 等待服务启动
            sleep(800);
            repository.setNode(targetNode);
        }
        
        return new ClickResult(TileState.PROXY_MODE, targetNode, success);
    }
    
    private ClickResult handleAdblockToProxy() {
        ProxyNode targetNode = repository.getLastUsedNode();
        boolean success = repository.setNode(targetNode);
        return new ClickResult(TileState.PROXY_MODE, targetNode, success);
    }
    
    private ClickResult handleProxyToAdblock(ProxyNode currentNode) {
        // 保存当前节点（如果不是特殊节点）
        if (currentNode != null && 
            !currentNode.getName().equals(config.getNodeAdblock()) &&
            !currentNode.getName().equals(config.getNodeLoadBalance())) {
            repository.saveLastUsedNode(currentNode);
        }
        
        ProxyNode adblockNode = new ProxyNode(config.getNodeAdblock());
        boolean success = repository.setNode(adblockNode);
        return new ClickResult(TileState.ADBLOCK_MODE, adblockNode, success);
    }
    
    private ClickResult handleLoadBalanceToAdblock() {
        ProxyNode adblockNode = new ProxyNode(config.getNodeAdblock());
        boolean success = repository.setNode(adblockNode);
        return new ClickResult(TileState.ADBLOCK_MODE, adblockNode, success);
    }
    
    // === 双击状态转换 ===
    
    private ClickResult handleAdblockToOff() {
        boolean success = repository.turnOffService();
        return new ClickResult(TileState.COMPLETELY_OFF, null, success);
    }
    
    private ClickResult handleProxyToLoadBalance() {
        ProxyNode loadBalanceNode = new ProxyNode(config.getNodeLoadBalance());
        boolean success = repository.setNode(loadBalanceNode);
        return new ClickResult(TileState.LOAD_BALANCE_MODE, loadBalanceNode, success);
    }
    
    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
    
    /**
     * 点击处理结果
     */
    public static class ClickResult {
        private final TileState targetState;
        private final ProxyNode targetNode;
        private final boolean success;
        
        public ClickResult(@NonNull TileState targetState, ProxyNode targetNode, boolean success) {
            this.targetState = targetState;
            this.targetNode = targetNode;
            this.success = success;
        }
        
        @NonNull
        public TileState getTargetState() {
            return targetState;
        }
        
        public ProxyNode getTargetNode() {
            return targetNode;
        }
        
        public boolean isSuccess() {
            return success;
        }
        
        @NonNull
        public String getLabel() {
            if (targetNode != null) {
                return targetNode.getName();
            }
            return targetState.getDefaultLabel();
        }
    }
}
