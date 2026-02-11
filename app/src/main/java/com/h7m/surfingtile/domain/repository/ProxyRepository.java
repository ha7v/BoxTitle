package com.h7m.surfingtile.domain.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h7m.surfingtile.domain.model.ProxyNode;
import com.h7m.surfingtile.domain.model.TileState;

/**
 * 代理服务仓库接口
 * 定义所有与代理服务交互的操作
 */
public interface ProxyRepository {

    /**
     * 检查服务是否完全关闭
     * 
     * @return true 如果服务已关闭
     */
    boolean isServiceOff();

    /**
     * 获取当前代理节点
     * 
     * @return 当前节点，如果获取失败返回 null
     */
    @Nullable
    ProxyNode getCurrentNode();

    /**
     * 设置代理节点
     * 
     * @param node 要设置的节点
     * @return true 如果设置成功
     */
    boolean setNode(@NonNull ProxyNode node);

    /**
     * 开启代理服务
     * 
     * @return true 如果开启成功
     */
    boolean turnOnService();

    /**
     * 关闭代理服务
     * 
     * @return true 如果关闭成功
     */
    boolean turnOffService();

    /**
     * 获取当前磁贴状态
     * 
     * @return 当前状态
     */
    @NonNull
    TileState getCurrentState();

    /**
     * 保存当前磁贴状态（显式状态持久化）
     * 
     * @param state 要保存的状态
     */
    void saveCurrentState(@NonNull TileState state);

    /**
     * 保存最后使用的节点
     * 
     * @param node 节点
     */
    void saveLastUsedNode(@NonNull ProxyNode node);

    /**
     * 获取最后使用的节点
     * 
     * @return 最后使用的节点
     */
    @NonNull
    ProxyNode getLastUsedNode();
}
