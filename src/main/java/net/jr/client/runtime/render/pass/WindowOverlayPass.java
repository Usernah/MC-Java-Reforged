package net.jr.client.runtime.render.pass;

import com.mojang.blaze3d.textures.FilterMode;
import net.jr.api.client.render.gui.GlobalRenderContext;
import net.jr.api.client.render.gui.GuiRenderObjects;
import net.jr.api.client.render.gui.GuiRenderPhase;
import net.jr.client.ui.render.composition.GuiCompositionTarget;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class WindowOverlayPass {
    private static final GuiCompositionTarget TARGET = new GuiCompositionTarget();

    private WindowOverlayPass() {}

    public static void extract(GlobalRenderContext context, int rasterScale, int mouseX, int mouseY) {
        TARGET.extractCompositionAndSubmitBlit(
            context.graphics(),
            context.guiWidth(),
            context.guiHeight(),
            rasterScale,
            0.0F, 0.0F,
            1.0F, 1.0F,
            FilterMode.LINEAR,
            mouseX, mouseY,
            0xFFFFFFFF,
            graphics -> GuiRenderObjects.renderWindowOverlay(
                GuiRenderPhase.GLOBAL,
                new CompositionContext(graphics, context.deltaTracker(), context.guiWidth(), context.guiHeight())
            )
        );
    }

    public static void close() {
        TARGET.close();
    }

    private record CompositionContext(
        GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, int guiWidth, int guiHeight
    ) implements GlobalRenderContext {}
}
