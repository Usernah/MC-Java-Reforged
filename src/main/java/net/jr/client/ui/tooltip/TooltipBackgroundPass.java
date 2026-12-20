package net.jr.client.ui.tooltip;

import net.jr.api.client.resource.Asset;
import net.jr.api.client.ui.UiDataValues;
import net.jr.client.components.elements.ImageElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

public final class TooltipBackgroundPass {
    private static final Asset BACKGROUND = Asset.MC("textures/gui/tooltip/tooltip_background.png");

    private TooltipBackgroundPass() {
    }


    public static boolean extractWithPadding(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            int width,
            int height,
            @Nullable Identifier style
    ) {
        UiDataValues data = TooltipPresentation.data();
        int padding = data.integer("background_padding");

        return extract(
                graphics,
                x - padding,
                y - padding + data.integer("background_y_offset"),
                width + padding * 2,
                height + padding * 2,
                style,
                data.string("background_config")
        );
    }

    public static boolean extract(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            int width,
            int height,
            @Nullable Identifier style
    ) {
        return extract(graphics, x, y, width, height, style, "");
    }

    private static boolean extract(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            int width,
            int height,
            @Nullable Identifier style,
            String config
    ) {
        if (style != null || BACKGROUND.find(Minecraft.getInstance().getResourceManager()).isEmpty()) {
            return false;
        }
        ImageElement background = new ImageElement(BACKGROUND, x , y, width, height, graphics);
        background.setConfig(config);
        background.draw();
        return true;
    }
}
