package net.jr.experimental_features.dsl_editor;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

final class DslEditorMetrics {
    private static final float CHROME_SCALE = 1.75F;
    private static final int TEXT_SCALE = 2;

    private DslEditorMetrics() {
    }

    static int size(int pixels) {
        return Math.round(pixels * CHROME_SCALE);
    }

    static int textHeight(Font font) {
        return font.lineHeight * TEXT_SCALE;
    }

    static int textWidth(Font font, String text) {
        return font.width(text) * TEXT_SCALE;
    }

    static String fitText(Font font, String text, int width) {
        int unscaledWidth = Math.max(0, width / TEXT_SCALE);
        if (font.width(text) <= unscaledWidth) {
            return text;
        }
        int available = unscaledWidth - font.width("…");
        return available < 0 ? "" : font.plainSubstrByWidth(text, available) + "…";
    }

    static void drawText(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int color) {
        graphics.pose().pushMatrix();
        try {
            graphics.pose().translate(x, y);
            graphics.pose().scale(TEXT_SCALE, TEXT_SCALE);
            graphics.text(font, text, 0, 0, color, false);
        } finally {
            graphics.pose().popMatrix();
        }
    }
}
