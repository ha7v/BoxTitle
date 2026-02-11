package com.h7m.surfingtile;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

import com.h7m.surfingtile.data.config.AppConfig;
import com.h7m.surfingtile.domain.model.ProxyNode;
import com.h7m.surfingtile.domain.model.TileState;
import com.h7m.surfingtile.domain.repository.ProxyRepository;
import com.h7m.surfingtile.domain.usecase.ClickHandler;

import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

/**
 * 单元测试示例
 * 演示如何测试重构后的代码
 */
public class ClickHandlerTest {

    @Mock
    private ProxyRepository mockRepository;

    @Mock
    private AppConfig mockConfig;

    private ClickHandler clickHandler;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);

        // 设置默认配置
        when(mockConfig.getNodeAdblock()).thenReturn("国内直连");
        when(mockConfig.getNodeLoadBalance()).thenReturn("负载均衡");
        when(mockConfig.getDefaultNode()).thenReturn("自动选择");

        clickHandler = new ClickHandler(mockRepository, mockConfig);
    }

    @Test
    public void testSingleClick_fromCompletelyOffToProxy() {
        // Arrange
        when(mockRepository.getCurrentState()).thenReturn(TileState.COMPLETELY_OFF);
        when(mockRepository.getLastUsedNode()).thenReturn(new ProxyNode("自动选择"));
        when(mockRepository.turnOnService()).thenReturn(true);
        when(mockRepository.setNode(any(ProxyNode.class))).thenReturn(true);

        // Act
        ClickHandler.ClickResult result = clickHandler.handleSingleClick();

        // Assert
        assertEquals(TileState.PROXY_MODE, result.getTargetState());
        assertEquals("自动选择", result.getLabel());
        assertTrue(result.isSuccess());

        // Verify interactions
        verify(mockRepository).turnOnService();
        verify(mockRepository).setNode(any(ProxyNode.class));
        verify(mockRepository).saveCurrentState(TileState.PROXY_MODE);
    }

    @Test
    public void testSingleClick_fromAdblockToProxy() {
        // Arrange
        when(mockRepository.getCurrentState()).thenReturn(TileState.ADBLOCK_MODE);
        when(mockRepository.getLastUsedNode()).thenReturn(new ProxyNode("香港节点"));
        when(mockRepository.setNode(any(ProxyNode.class))).thenReturn(true);

        // Act
        ClickHandler.ClickResult result = clickHandler.handleSingleClick();

        // Assert
        assertEquals(TileState.PROXY_MODE, result.getTargetState());
        assertEquals("香港节点", result.getLabel());
        assertTrue(result.isSuccess());

        verify(mockRepository).setNode(argThat(node -> node.getName().equals("香港节点")));
        verify(mockRepository).saveCurrentState(TileState.PROXY_MODE);
    }

    @Test
    public void testSingleClick_fromProxyToAdblock_savesCurrentNode() {
        // Arrange
        ProxyNode currentNode = new ProxyNode("美国节点");
        when(mockRepository.getCurrentState()).thenReturn(TileState.PROXY_MODE);
        when(mockRepository.getCurrentNode()).thenReturn(currentNode);
        when(mockRepository.setNode(any(ProxyNode.class))).thenReturn(true);

        // Act
        ClickHandler.ClickResult result = clickHandler.handleSingleClick();

        // Assert
        assertEquals(TileState.ADBLOCK_MODE, result.getTargetState());
        assertEquals("国内直连", result.getLabel());

        // Verify that current node was saved
        verify(mockRepository).saveLastUsedNode(currentNode);
        verify(mockRepository).setNode(argThat(node -> node.getName().equals("国内直连")));
        verify(mockRepository).saveCurrentState(TileState.ADBLOCK_MODE);
    }

    @Test
    public void testSingleClick_fromProxyToAdblock_doesNotSaveSpecialNodes() {
        // Arrange
        ProxyNode adblockNode = new ProxyNode("国内直连");
        when(mockRepository.getCurrentState()).thenReturn(TileState.PROXY_MODE);
        when(mockRepository.getCurrentNode()).thenReturn(adblockNode);
        when(mockRepository.setNode(any(ProxyNode.class))).thenReturn(true);

        // Act
        clickHandler.handleSingleClick();

        // Assert - should NOT save adblock node
        verify(mockRepository, never()).saveLastUsedNode(any(ProxyNode.class));
    }

    @Test
    public void testDoubleClick_fromAdblockToOff() {
        // Arrange
        when(mockRepository.getCurrentState()).thenReturn(TileState.ADBLOCK_MODE);
        when(mockRepository.turnOffService()).thenReturn(true);

        // Act
        ClickHandler.ClickResult result = clickHandler.handleDoubleClick();

        // Assert
        assertEquals(TileState.COMPLETELY_OFF, result.getTargetState());
        assertTrue(result.isSuccess());

        verify(mockRepository).turnOffService();
        verify(mockRepository).saveCurrentState(TileState.COMPLETELY_OFF);
    }

    @Test
    public void testDoubleClick_fromProxyToLoadBalance() {
        // Arrange
        when(mockRepository.getCurrentState()).thenReturn(TileState.PROXY_MODE);
        when(mockRepository.setNode(any(ProxyNode.class))).thenReturn(true);

        // Act
        ClickHandler.ClickResult result = clickHandler.handleDoubleClick();

        // Assert
        assertEquals(TileState.LOAD_BALANCE_MODE, result.getTargetState());
        assertEquals("负载均衡", result.getLabel());

        verify(mockRepository).setNode(argThat(node -> node.getName().equals("负载均衡")));
        verify(mockRepository).saveCurrentState(TileState.LOAD_BALANCE_MODE);
    }

    @Test
    public void testDoubleClick_fromCompletelyOff_ignored() {
        // Arrange
        when(mockRepository.getCurrentState()).thenReturn(TileState.COMPLETELY_OFF);

        // Act
        ClickHandler.ClickResult result = clickHandler.handleDoubleClick();

        // Assert
        assertFalse(result.isSuccess());

        // Verify no state changes
        verify(mockRepository, never()).turnOnService();
        verify(mockRepository, never()).turnOffService();
        verify(mockRepository, never()).setNode(any(ProxyNode.class));
    }

    @Test
    public void testSingleClick_serviceFailsToStart() {
        // Arrange
        when(mockRepository.getCurrentState()).thenReturn(TileState.COMPLETELY_OFF);
        when(mockRepository.getLastUsedNode()).thenReturn(new ProxyNode("自动选择"));
        when(mockRepository.turnOnService()).thenReturn(false); // 启动失败

        // Act
        ClickHandler.ClickResult result = clickHandler.handleSingleClick();

        // Assert
        assertFalse(result.isSuccess());

        // Verify setNode was NOT called (service failed to start)
        verify(mockRepository, never()).setNode(any(ProxyNode.class));
        // Verify state was NOT saved (operation failed)
        verify(mockRepository, never()).saveCurrentState(any(TileState.class));
    }
}
