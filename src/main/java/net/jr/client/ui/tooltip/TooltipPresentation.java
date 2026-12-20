package net.jr.client.ui.tooltip;

import java.util.List;
import java.util.Map;
import net.jr.api.client.render.font.FontHolder;
import net.jr.api.client.ui.UiDataValues;
import net.jr.client.ui.container.actions.ContainerItemSlotFocusController;
import net.jr.client.ui.navigation.UiInputModeController;
import net.jr.client.ui.presentation.UiPresentation;
import net.jr.client.ui.render.composition.GuiCompositionScope;
import net.jr.registry.ModUi;
import net.jr.screens.crafting.RecipeMaterialsTooltip;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2i;

public class TooltipPresentation {
    private static final UiDataValues DATA = ModUi.TOOLTIP_DAT.readData();
    private static final UiDataValues DEFAULTS = defaults(false);
    private static final UiDataValues SMALL_DEFAULTS = defaults(true);

    private TooltipPresentation() {}

    public static UiDataValues data() {
        if (DATA.isLoaded()) {
            return UiDataValues.loaded(DATA.file(), DATA.values());
        }
        return UiPresentation.isSmall() ? SMALL_DEFAULTS : DEFAULTS;
    }

    private static UiDataValues defaults(boolean small) {
        return UiDataValues.loaded(ModUi.TOOLTIP_DAT, Map.ofEntries(
                Map.entry("tooltip_scale", small ? 1 : 2),
                Map.entry("text_scale", 1),
                Map.entry("line_padding", small ? 4 : 0),
                Map.entry("focus_padding", 4),
                Map.entry("background_padding", small ? 8 : 5),
                Map.entry("background_y_offset", -2),
                Map.entry("background_config", ""),
                Map.entry("materials_title_gap", 4),
                Map.entry("materials_row_height", 18),
                Map.entry("materials_text_offset", 20),
                Map.entry("materials_icon_size", 16),
                Map.entry("materials_bottom_padding", 2)
        ));
    }

    public static float scale(List<ClientTooltipComponent> components) {
        if (components.stream().anyMatch(RecipeMaterialsTooltip.class::isInstance)) {
            return 1.0F;
        }
        return Math.max(1.0F, data().decimal("tooltip_scale"));
    }

    public static int textScale(int configuredScale) {
        return GuiCompositionScope.isExtractingScreenFramebuffer() ? Math.max(1, configuredScale) : 1;
    }

    public static FontHolder font() {
        return UiPresentation.currentFont();
    }

    public static void extractText(
            GuiGraphicsExtractor graphics, Font font, FormattedCharSequence text,
            int x, int y, int color, int scale
    ) {
        if (scale == 1) {
            graphics.text(font, text, x, y, color, true);
            return;
        }
        graphics.pose().pushMatrix();
        try {
            graphics.pose().translate(x, y);
            graphics.pose().scale(scale, scale);
            graphics.text(font, text, 0, 0, color, true);
        } finally {
            graphics.pose().popMatrix();
        }
    }

    @Nullable
    public static ClientTooltipPositioner focusedPositioner(float scale) {
        if (!UiInputModeController.isFocusNavigationActive()) {
            return null;
        }
        Screen screen = Minecraft.getInstance().gui.screen();
        if (screen == null) {
            return null;
        }
        ScreenRectangle bounds = focusedBounds(screen);
        if (bounds == null || bounds.width() <= 0 || bounds.height() <= 0) {
            return null;
        }
        int padding = data().integer("focus_padding");
        return (screenWidth, screenHeight, mouseX, mouseY, width, height) -> {
            int x = (int) Math.ceil((bounds.right() + padding) / scale);
            int y = (int) Math.ceil((bounds.bottom() + padding) / scale);
            if (y + height + padding > screenHeight) {
                y = (int) Math.floor((bounds.top() - padding) / scale) - height;
            }
            return new Vector2i(
                    Math.max(padding, Math.min(x, screenWidth - width - padding)),
                    Math.max(padding, y)
            );
        };
    }

    @Nullable
    private static ScreenRectangle focusedBounds(Screen screen) {
        if (screen instanceof AbstractContainerScreen<?> container) {
            ScreenRectangle slotBounds = ContainerItemSlotFocusController.getFocusedItemSlotBounds(container);
            if (slotBounds != null) {
                return slotBounds;
            }
        }
        GuiEventListener widget = UiInputModeController.focusedElement(screen);
        return widget == null ? null : widget.getRectangle();
    }

}
