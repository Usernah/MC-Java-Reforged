package net.jr.client.runtime.render.pass;

import com.mojang.blaze3d.textures.FilterMode;
import net.jr.api.client.render.gui.GuiRenderContext;
import net.jr.api.client.ui.DslContainer;
import net.jr.client.runtime.context.SlotExecution;
import net.jr.client.runtime.slot.ClientSlots;
import net.jr.client.ui.render.composition.GuiCompositionTarget;
import net.jr.client.ui.dsl.ScreenEditorHooks;
import net.jr.client.ui.render.composition.ScreenFramebufferSpace;
import net.jr.client.ui.render.composition.UiFramebufferLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;


public final class ScreenCompositionPass {
    private static final GuiCompositionTarget[] TARGETS =
        new GuiCompositionTarget[ClientSlots.MAX_SLOTS];

    private ScreenCompositionPass() {
    }

    public static void extract(
        Minecraft minecraft,
        Screen screen,
        GuiRenderContext parentContext,
        float partialTick
    ) {
        int slotId = SlotExecution.currentSlotId();
        UiFramebufferLayout layout =
            ScreenFramebufferSpace.layout(parentContext.viewport());
        var container = screen instanceof DslContainer dsl ? dsl.dslContext() : null;
        boolean reserveHintSpace = container != null && !ScreenEditorHooks.activeFor(screen);
        ControlHintPass.PreparedScreen hints = reserveHintSpace
            ? ControlHintPass.prepareScreen(screen, parentContext.graphics()) : null;
        int offsetY = hints == null || container == null ? 0
            : hints.offsetToClear(container.originY() + container.height(), layout.scale());
        if (container != null) {
            container.setPresentationOffsetY(offsetY);
        }
        int mouseX = ScreenPass.mouseX(
            minecraft, slotId, parentContext.viewport(), screen
        );
        int mouseY = ScreenPass.mouseY(
            minecraft, slotId, parentContext.viewport(), screen
        );

        target(slotId).extractCompositionAndSubmit(
            parentContext.graphics(),
            layout.canvasWidth(),
            layout.canvasHeight(),
            layout.rasterScale(),
            0.0F,
            0.0F,
            layout.scale(),
            layout.scale(),
            FilterMode.NEAREST,
            0.0F,
            layout.sampleFootprint(),
            layout.sampleFootprint(),
            mouseX,
            mouseY,
            compositionGraphics -> {
                GuiRenderContext compositionContext = new CompositionContext(
                    parentContext, compositionGraphics
                );
                ScreenEditorHooks.before(screen, compositionGraphics);
                if (offsetY != 0) {
                    compositionGraphics.pose().pushMatrix();
                    compositionGraphics.pose().translate(0, offsetY);
                }
                try {
                    ScreenPass.extractKnown(minecraft, screen, compositionGraphics, mouseX, mouseY, partialTick);
                } finally {
                    if (offsetY != 0) {
                        compositionGraphics.pose().popMatrix();
                    }
                }
                net.jr.api.client.render.gui.GuiRenderObjects.render(
                    net.jr.api.client.render.gui.GuiRenderPhase.SCREEN,
                    compositionContext
                );
                ScreenOverlayRenderPass.extract(minecraft, screen, compositionContext);
                ScreenEditorHooks.after(screen, compositionGraphics);
            }
        );
        if (reserveHintSpace) {
            ControlHintPass.renderScreen(hints, parentContext.graphics());
        } else {
            ControlHintPass.renderScreen(screen, parentContext.graphics());
        }
    }

    public static void closeAll() {
        for (int slotId = 0; slotId < TARGETS.length; slotId++) {
            GuiCompositionTarget target = TARGETS[slotId];
            if (target != null) {
                target.close();
                TARGETS[slotId] = null;
            }
        }
    }

    private static GuiCompositionTarget target(int slotId) {
        GuiCompositionTarget target = TARGETS[slotId];
        if (target == null) {
            target = GuiCompositionTarget.forScreen();
            TARGETS[slotId] = target;
        }
        return target;
    }

    private record CompositionContext(
        GuiRenderContext parent,
        GuiGraphicsExtractor graphics
    ) implements GuiRenderContext {
        @Override
        public net.jr.client.runtime.slot.Slots slot() {
            return this.parent.slot();
        }

        @Override
        public net.jr.client.runtime.viewport.ViewportArea viewport() {
            return this.parent.viewport();
        }

        @Override
        public net.minecraft.client.DeltaTracker deltaTracker() {
            return this.parent.deltaTracker();
        }
    }
}
