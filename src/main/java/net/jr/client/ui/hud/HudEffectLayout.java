package net.jr.client.ui.hud;

import net.jr.api.client.resource.Asset;
import net.jr.api.client.ui.UiDataValues;
import net.jr.registry.ModUi;

public record HudEffectLayout(int backgroundSize, int iconSize, int paddingX, int paddingY, int rowStart,
                              Asset background, Asset ambientBackground, String backgroundConfig) {
    private static final UiDataValues DATA = ModUi.HUD_DAT.readData();

    public static HudEffectLayout read() {
        UiDataValues values = UiDataValues.loaded(DATA.file(), DATA.values());
        return new HudEffectLayout(
            Math.max(1, values.integerOr("effects_background_size", 33)),
            Math.max(1, values.integerOr("effects_icon_size", 27)),
            values.integerOr("effects_padding_x", 0),
            values.integerOr("effects_padding_y", 0),
            values.integerOr("effects_row_start", 0),
            values.assetOr("effects_background", Asset.MOD("textures/gui/common/toast_background.png")),
            values.assetOr("effects_background_ambient", Asset.MOD("textures/gui/common/toast_background_ambient.png")),
            values.stringOr("effects_background_config", "")
        );
    }

    public int stepX() {
        return this.backgroundSize + this.paddingX;
    }

    public int stepY() {
        return this.backgroundSize + this.paddingY;
    }

    public int iconInset() {
        return Math.floorDiv(this.backgroundSize - this.iconSize, 2);
    }

}
