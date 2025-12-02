package com.h7m.surfingtile.presentation.tile;

import android.graphics.drawable.Icon;
import android.service.quicksettings.Tile;

import androidx.annotation.NonNull;

import com.h7m.surfingtile.R;
import com.h7m.surfingtile.domain.model.TileState;

/**
 * 磁贴更新器
 * 负责更新磁贴的 UI 状态
 */
public class TileUpdater {
    
    private final Tile tile;
    private final TileIconProvider iconProvider;
    
    public TileUpdater(@NonNull Tile tile, @NonNull TileIconProvider iconProvider) {
        this.tile = tile;
        this.iconProvider = iconProvider;
    }
    
    /**
     * 更新磁贴状态
     * @param state 目标状态
     * @param label 显示标签
     */
    public void updateTile(@NonNull TileState state, @NonNull String label) {
        tile.setLabel(label);
        tile.setState(state.isActive() ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setIcon(iconProvider.getIcon(state));
        tile.updateTile();
    }
    
    /**
     * 磁贴图标提供者
     */
    public interface TileIconProvider {
        Icon getIcon(@NonNull TileState state);
    }
    
    /**
     * 默认图标提供者实现
     */
    public static class DefaultIconProvider implements TileIconProvider {
        private final android.content.Context context;
        
        public DefaultIconProvider(android.content.Context context) {
            this.context = context;
        }
        
        @Override
        public Icon getIcon(@NonNull TileState state) {
            int iconRes;
            switch (state) {
                case COMPLETELY_OFF:
                    iconRes = R.drawable.ic_surfing_off;
                    break;
                case ADBLOCK_MODE:
                    iconRes = R.drawable.ic_adblock_only;
                    break;
                case LOAD_BALANCE_MODE:
                    iconRes = R.drawable.ic_load_balance;
                    break;
                case PROXY_MODE:
                default:
                    iconRes = R.drawable.ic_surfing_tile;
                    break;
            }
            return Icon.createWithResource(context, iconRes);
        }
    }
}
