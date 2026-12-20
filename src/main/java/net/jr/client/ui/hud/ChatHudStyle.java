package net.jr.client.ui.hud;

import net.jr.api.client.resource.Asset;
import net.jr.api.client.ui.UiDataValues;
import net.jr.registry.ModFonts;
import net.jr.registry.ModUi;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.joml.Matrix3x2f;

public record ChatHudStyle(
    Asset font, float textScale, boolean shadow, int color, int shadowColor, int backgroundColor,
    int bottomMargin, int lineSpacing, int textXOffset, int textYOffset, int indicatorWidth
) {
    private static final UiDataValues DATA = ModUi.CHAT_HUD_DAT.readData();
    public static ChatHudStyle read() {
        UiDataValues values = UiDataValues.loaded(DATA.file(), DATA.values());
        float scale = values.decimalOr("text_scale", 1.0F);
        return new ChatHudStyle(
            values.assetOr("font", ModFonts.MINECRAFT_MIN.location()),
            Float.isFinite(scale) && scale > 0.0F ? scale : 1.0F,
            values.boolOr("shadow", true),
            values.colorOr("color", 0xFFFFFFFF),
            values.colorOr("shadow_color", 0xFF0A0A0A),
            values.colorOr("background_color", 0xFF666666),
            values.integerOr("bottom_margin", 0),
            values.integerOr("line_spacing", 0),
            values.integerOr("text_x_offset", 0),
            values.integerOr("text_y_offset", 0),
            Math.max(0, values.integerOr("indicator_width", 2))
        );
    }

    public Component prepareMessage(Component message) {
        return message.copy().withStyle(original -> {
            Style style = original.withFont(this.font.asFontDescription());
            if (style.getColor() == null) style = style.withColor(this.color & 0xFFFFFF);
            return this.shadow ? style.withShadowColor(this.shadowColor) : style.withoutShadow();
        });
    }

    public int rowHeight(int vanillaHeight) {
        return Math.max(1, this.scaledTextHeight(vanillaHeight) + this.lineSpacing);
    }

    public int scaledTextHeight(int height) {
        return Math.max(1, (int)Math.ceil(height * this.textScale));
    }

    public int unscaledTextWidth(int width) {
        return Math.max(1, (int)Math.floor((width - Math.max(0, this.textXOffset + 4)) / this.textScale));
    }

    public ActiveTextCollector.Parameters textParameters(ActiveTextCollector.Parameters parameters, int x, int y) {
        return parameters.withPose(new Matrix3x2f(parameters.pose())
            .translate(x + this.textXOffset, y)
            .scale(this.textScale));
    }

}
