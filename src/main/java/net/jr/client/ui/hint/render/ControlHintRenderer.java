package net.jr.client.ui.hint.render;

import net.jr.api.client.render.Draw;
import net.jr.api.client.ui.UiDataValues;
import net.jr.client.ui.hint.model.ResolvedControlHint;
import net.jr.registry.ModUi;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class ControlHintRenderer {
    private static final UiDataValues DATA = ModUi.CONTROL_TOOLTIPS_DAT.readData();

    private ControlHintRenderer() {
    }

    private static UiDataValues currentData() {
        return UiDataValues.loaded(DATA.file(), DATA.values());
    }

    public static int reservedScreenBottomHeight() {
        UiDataValues data = currentData();
        return (int)Math.ceil(data.decimal("bar_height") + data.decimal("bottom_padding"));
    }

    public static void renderDirect(
            GuiGraphicsExtractor graphics,
            List<ResolvedControlHint> hints,
            float canvasHeight
    ) {
        UiDataValues data = currentData();

        float centerY = canvasHeight - data.decimal("bottom_padding") - data.decimal("bar_height") / 2.0F;
        float cursorX = data.decimal("left_padding");
        float interHintPadding = data.decimal("inter_hint_padding");

        for (ResolvedControlHint hint : hints) {
            Draw.TextBuilder text = hintText(hint.content(), data);

            text.x(Math.round(cursorX)).drawCenteredVertically(graphics, centerY);

            cursorX += text.width() + interHintPadding;
        }
    }


    private static Draw.TextBuilder hintText(Component content, UiDataValues data) {
        return Draw.text(content)
                .scale(data.decimal("text_scale"))
                .glyphScale(data.decimal("glyph_scale"))
                .shadowColor(data.color("t_shadow_color"))
                .legacyShadow(data.bool("t_shadow"))
                .color(data.color("t_color"))
                .font(data.asset("t_font"));
    }
}
