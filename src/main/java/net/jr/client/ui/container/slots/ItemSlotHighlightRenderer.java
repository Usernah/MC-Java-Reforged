package net.jr.client.ui.container.slots;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class ItemSlotHighlightRenderer {
    private static final int OVERLAY_COLOR = 0x4DFFFFFF;

    private ItemSlotHighlightRenderer() {
    }

    public static void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) {
            return;
        }

        int right = x + width;
        int bottom = y + height;
        graphics.nextStratum();
        graphics.fill(x, y, right, bottom, OVERLAY_COLOR);
    }
}
