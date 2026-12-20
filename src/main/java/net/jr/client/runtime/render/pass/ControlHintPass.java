package net.jr.client.runtime.render.pass;

import com.mojang.blaze3d.textures.FilterMode;
import java.util.List;
import java.util.function.Consumer;
import net.jr.client.runtime.ClientRuntime;
import net.jr.api.client.local.Client;
import net.jr.api.client.ui.Viewport;
import net.jr.client.runtime.context.SlotExecution;
import net.jr.client.runtime.slot.ClientSlots;
import net.jr.client.runtime.viewport.ViewportSafeZone;
import net.jr.client.ui.hint.ControlHintContext;
import net.jr.client.ui.hint.ControlHintPipeline;
import net.jr.client.ui.hint.model.ResolvedControlHint;
import net.jr.client.ui.hint.render.ControlHintRenderer;
import net.jr.client.ui.presentation.UiPresentation;
import net.jr.client.ui.render.composition.GuiCompositionTarget;
import net.jr.client.ui.render.composition.HintFramebufferLayout;
import net.jr.client.ui.render.composition.UiFramebufferLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;

public final class ControlHintPass {
    private static final float PIXEL_BIAS = 1.0F;
    private static final int HUD_TARGET = 0;
    private static final int MENU_TARGET = 1;
    private static final GuiCompositionTarget[][] TARGETS =
        new GuiCompositionTarget[ClientSlots.MAX_SLOTS][2];

    private ControlHintPass() {
    }

    @Nullable
    public static PreparedHud prepareHud(GuiGraphicsExtractor graphics) {
        if (!Client.current().options().showControlHints().get()) {
            return null;
        }
        ControlHintPipeline.Result result = ControlHintPipeline.resolveHud();
        if (result == null) {
            return null;
        }
        int reservedHeight = ControlHintRenderer.reservedScreenBottomHeight();
        HintFramebufferLayout layout = resolveLayout(graphics, reservedHeight);
        if (layout == null) {
            return null;
        }

        int slotId = SlotExecution.currentSlotId();
        float hudScale = UiFramebufferLayout.resolve(
            ClientRuntime.INSTANCE.viewports().viewport(slotId)
        ).scale();
        float relativeScale = layout.scale()
            / Math.max(hudScale, Float.MIN_NORMAL);
        float bottomInset = reservedHeight * relativeScale;
        return new PreparedHud(result, layout, bottomInset);
    }

    public static void renderHud(
        PreparedHud prepared,
        GuiGraphicsExtractor graphics,
        float opacity
    ) {
        if (opacity <= 0.0F) {
            return;
        }
        ControlHintPipeline.Result result = prepared.result();
        renderComposed(
            result.context(),
            graphics,
            result.hints(),
            prepared.layout(),
            hintSafeZone(graphics),
            premultipliedWhite(opacity)
        );
    }

    public static void renderScreen(Screen screen, GuiGraphicsExtractor graphics) {
        renderScreen(prepareScreen(screen, graphics), graphics);
    }

    @Nullable
    static PreparedScreen prepareScreen(Screen screen, GuiGraphicsExtractor graphics) {
        if (!Client.current().options().showControlHints().get()) {
            return null;
        }
        ControlHintPipeline.Result result = ControlHintPipeline.resolveScreen(screen);
        if (result == null || result.hints().isEmpty()) {
            return null;
        }
        return new PreparedScreen(
            result,
            resolveLayout(graphics, ControlHintRenderer.reservedScreenBottomHeight()),
            hintSafeZone(graphics)
        );
    }

    public static void closeAll() {
        for (int slot = 0; slot < TARGETS.length; slot++) {
            for (int kind = 0; kind < TARGETS[slot].length; kind++) {
                GuiCompositionTarget target = TARGETS[slot][kind];
                if (target != null) {
                    target.close();
                    TARGETS[slot][kind] = null;
                }
            }
        }
    }

    static void renderScreen(
        @Nullable PreparedScreen prepared,
        GuiGraphicsExtractor graphics
    ) {
        if (prepared == null) {
            return;
        }
        ControlHintPipeline.Result result = prepared.result();
        HintFramebufferLayout layout = prepared.layout();
        if (layout == null) {
            float framebufferScale = UiPresentation.framebufferScale().value();
            graphics.pose().pushMatrix();
            graphics.pose().scale(framebufferScale, framebufferScale);
            try {
                ControlHintRenderer.renderDirect(
                    graphics,
                    result.hints(),
                    graphics.guiHeight() / framebufferScale
                );
            } finally {
                graphics.pose().popMatrix();
            }
            return;
        }
        renderComposed(
            result.context(),
            graphics,
            result.hints(),
            layout,
            prepared.safeZone(),
            0xFFFFFFFF
        );
    }

    @Nullable
    private static HintFramebufferLayout resolveLayout(
        GuiGraphicsExtractor parentGraphics,
        int reservedHeight
    ) {
        Integer slotId = SlotExecution.currentSlotIdOrNull();
        if (slotId == null || !ClientRuntime.INSTANCE.viewports().hasViewport(slotId)) {
            return null;
        }

        return HintFramebufferLayout.resolve(
            ClientRuntime.INSTANCE.viewports().viewport(slotId),
            parentGraphics.guiHeight(),
            1.0F,
            reservedHeight
        );
    }

    private static ViewportSafeZone hintSafeZone(GuiGraphicsExtractor graphics) {
        return ViewportSafeZone.resolve(Viewport.currentOrNull(), graphics.guiWidth(), graphics.guiHeight());
    }

    private static float hintTop(HintFramebufferLayout layout, ViewportSafeZone safeZone) {
        return layout.destinationY() - safeZone.bottom();
    }

    private static void renderComposed(
        ControlHintContext context,
        GuiGraphicsExtractor parentGraphics,
        List<ResolvedControlHint> hints,
        HintFramebufferLayout layout,
        ViewportSafeZone safeZone,
        int compositeColor
    ) {
        int slotId = SlotExecution.currentSlotId();
        int targetKind = context.isHud() ? HUD_TARGET : MENU_TARGET;
        GuiCompositionTarget target = target(slotId, targetKind);
        Consumer<GuiGraphicsExtractor> extractor = compositionGraphics ->
            ControlHintRenderer.renderDirect(
                compositionGraphics,
                hints,
                layout.canvasHeight()
            );
        target.extractCompositionAndSubmit(
            parentGraphics,
            layout.canvasWidth(),
            layout.canvasHeight(),
            layout.rasterScale(),
            safeZone.left(),
            hintTop(layout, safeZone),
            layout.scale(),
            layout.scale(),
            FilterMode.LINEAR,
            PIXEL_BIAS,
            layout.sampleFootprint(),
            layout.sampleFootprint(),
            Integer.MIN_VALUE,
            Integer.MIN_VALUE,
            compositeColor,
            extractor
        );
    }

    private static int premultipliedWhite(float opacity) {
        int channel = Math.clamp(Math.round(opacity * 255.0F), 0, 255);
        return channel << 24 | channel << 16 | channel << 8 | channel;
    }

    private static GuiCompositionTarget target(int slotId, int kind) {
        GuiCompositionTarget target = TARGETS[slotId][kind];
        if (target == null) {
            target = new GuiCompositionTarget();
            TARGETS[slotId][kind] = target;
        }
        return target;
    }

    public record PreparedHud(
        ControlHintPipeline.Result result,
        HintFramebufferLayout layout,
        float bottomInset
    ) {
    }

    record PreparedScreen(
        ControlHintPipeline.Result result,
        @Nullable HintFramebufferLayout layout,
        ViewportSafeZone safeZone
    ) {
        int offsetToClear(float contentBottom, float contentScale) {
            if (this.layout == null) {
                return 0;
            }
            float barTop = hintTop(this.layout, this.safeZone) / contentScale;
            return -Math.max(0, (int)Math.ceil(contentBottom - barTop));
        }
    }
}
