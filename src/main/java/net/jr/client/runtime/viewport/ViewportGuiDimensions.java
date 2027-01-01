package net.jr.client.runtime.viewport;

import javax.annotation.Nullable;
import net.jr.client.runtime.ClientRuntime;
import net.jr.client.ui.render.composition.GuiCompositionScope;
import net.jr.client.ui.render.composition.ScreenFramebufferSpace;
import net.minecraft.client.gui.screens.Screen;

public final class ViewportGuiDimensions {
    private static final ThreadLocal<Layout> LAYOUT = new ThreadLocal<>();

    private ViewportGuiDimensions() {
    }

    @Nullable
    public static Integer activeWidthOrNull() {
        Layout layout = LAYOUT.get();
        if (layout != null) {
            return layout.width();
        }
        GuiCompositionScope.Extraction composition = GuiCompositionScope.activeExtractionOrNull();
        if (composition != null) {
            return composition.width();
        }
        Integer screenWidth = ViewportGuiScale.activeGuiWidthOrNull();
        if (screenWidth != null) {
            return screenWidth;
        }
        ViewportArea viewport = ViewportRenderScope.activeViewportOrNull();
        return viewport != null ? viewport.guiWidth() : null;
    }

    @Nullable
    public static Integer activeHeightOrNull() {
        Layout layout = LAYOUT.get();
        if (layout != null) {
            return layout.height();
        }
        GuiCompositionScope.Extraction composition = GuiCompositionScope.activeExtractionOrNull();
        if (composition != null) {
            return composition.height();
        }
        Integer screenHeight = ViewportGuiScale.activeGuiHeightOrNull();
        if (screenHeight != null) {
            return screenHeight;
        }
        ViewportArea viewport = ViewportRenderScope.activeViewportOrNull();
        return viewport != null ? viewport.guiHeight() : null;
    }


    /** Use these dimensions for layout within the current render target. */
    public static Scope useLayout(int width, int height) {
        Layout previous = LAYOUT.get();
        LAYOUT.set(new Layout(width, height));
        return new Scope(previous);
    }

    private record Layout(int width, int height) {}

    public static final class Scope implements AutoCloseable {
        private final Layout previous;

        private Scope(Layout previous) {
            this.previous = previous;
        }

        @Override
        public void close() {
            if (this.previous == null) {
                LAYOUT.remove();
            } else {
                LAYOUT.set(this.previous);
            }
        }
    }

    @Nullable
    private static Screen screenForViewport(ViewportArea viewport) {
        var slot = ClientRuntime.INSTANCE.viewports().slotForViewport(viewport.id());
        return slot == null ? null : slot.screenState().screen();
    }

    public static int width(ViewportArea viewport) {
        Integer activeWidth = activeWidthOrNull();
        if (activeWidth != null) {
            return activeWidth;
        }

        Screen screen = screenForViewport(viewport);
        return screen == null
            ? viewport.logicalGuiWidth()
            : ScreenFramebufferSpace.width(
                screen,
                viewport,
                ViewportGuiScale.screenLogicalWidth(viewport)
            );
    }


    public static int height(ViewportArea viewport) {
        Integer activeHeight = activeHeightOrNull();
        if (activeHeight != null) {
            return activeHeight;
        }

        Screen screen = screenForViewport(viewport);
        return screen == null
            ? viewport.logicalGuiHeight()
            : ScreenFramebufferSpace.height(
                screen,
                viewport,
                ViewportGuiScale.screenLogicalHeight(viewport)
            );
    }
}
