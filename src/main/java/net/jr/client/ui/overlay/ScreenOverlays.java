package net.jr.client.ui.overlay;

import net.jr.client.input.InputApi;
import net.jr.client.runtime.ClientRuntime;
import net.jr.client.runtime.viewport.ViewportArea;
import net.jr.client.runtime.viewport.ViewportGuiScale;
import net.jr.client.ui.render.composition.ScreenFramebufferSpace;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;


public final class ScreenOverlays {
    private ScreenOverlays() {
    }

    public static ScreenOverlayManager current() {
        return ClientRuntime.INSTANCE.slots()
            .slot(InputApi.currentSlotId())
            .inputState()
            .screenOverlays();
    }

    public static boolean ownsInput(Screen screen) {
        return current().ownsInput(screen);
    }

    public static boolean tick(Screen screen) {
        return current().tick(screen);
    }

    public static boolean render(
        Screen screen,
        GuiGraphicsExtractor graphics,
        float partialTick
    ) {
        ViewportArea viewport = ClientRuntime.INSTANCE.viewports().viewport(InputApi.currentSlotId());
        float scale = ScreenFramebufferSpace.isActive(screen)
            ? ViewportGuiScale.viewportOverlayScale(viewport)
            : ViewportGuiScale.screenScale(viewport);
        return current().render(
            screen,
            graphics,
            (int)Math.ceil(ViewportGuiScale.logicalWidth(viewport) / scale),
            (int)Math.ceil(ViewportGuiScale.logicalHeight(viewport) / scale),
            partialTick
        );
    }
}
