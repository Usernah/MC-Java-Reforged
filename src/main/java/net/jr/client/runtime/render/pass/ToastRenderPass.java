package net.jr.client.runtime.render.pass;

import com.mojang.blaze3d.textures.FilterMode;
import java.util.Objects;
import net.jr.api.client.render.gui.GlobalRenderContext;
import net.jr.api.client.render.gui.GuiRenderContext;
import net.jr.api.client.render.gui.GuiRenderObjects;
import net.jr.api.client.render.gui.GuiRenderPhase;
import net.jr.api.client.ui.UiDataValues;
import net.jr.client.runtime.ClientRuntime;
import net.jr.client.runtime.render.state.ToastStateScope;
import net.jr.client.runtime.client.ClientInstance;
import net.jr.client.runtime.slot.ClientSlots;
import net.jr.client.runtime.slot.Slots;
import net.jr.client.runtime.viewport.ViewportArea;
import net.jr.client.runtime.viewport.ViewportGuiScale;
import net.jr.client.ui.render.composition.GuiCompositionTarget;
import net.jr.client.ui.render.composition.UiFramebufferLayout;
import net.jr.registry.ModUi;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.ToastManager;

public final class ToastRenderPass {
    private static final UiDataValues DATA = ModUi.HUD_DAT.readData();
    private static final int MIN_RASTER_SCALE = 2;
    private static final GuiCompositionTarget[] LOCAL_TARGETS = new GuiCompositionTarget[ClientSlots.MAX_SLOTS];
    private static final GuiCompositionTarget GLOBAL_TARGET = new GuiCompositionTarget();

    private ToastRenderPass() {
    }

    public static int topMargin() {
        return DATA.integerOr("toast_top_margin", 0);
    }

    public static void update(ToastManager manager) {
        Objects.requireNonNull(manager, "manager");
        ToastStateScope.bootstrapPrimary();

        for (ClientInstance client : ClientRuntime.INSTANCE.clients().all()) {
            client.slot().runForSlot(() -> {
                try (ToastStateScope.PassScope ignoredToasts = ToastStateScope.enterLocalPass()) {
                    manager.update();
                }
            });
        }

        try (ToastStateScope.PassScope ignoredToasts = ToastStateScope.enterGlobalPass()) {
            manager.update();
        }
    }

    public static void extractLocal(ToastManager manager, GuiRenderContext context, boolean hasClient) {
        if (context.slot().isPrimary()) {
            ToastStateScope.bootstrapPrimary();
        }
        ViewportArea viewport = context.viewport();
        UiFramebufferLayout layout = UiFramebufferLayout.resolve(viewport);
        float scale = layout.scale();
        float x = ViewportGuiScale.logicalWidth(viewport) - layout.canvasWidth() * scale;
        localTarget(context.slot().id()).extractCompositionAndSubmitBlit(
            context.graphics(), layout.canvasWidth(), layout.canvasHeight(),
            Math.max(MIN_RASTER_SCALE, layout.rasterScale()),
            x, 0.0F, scale, scale, FilterMode.LINEAR,
            Integer.MIN_VALUE, Integer.MIN_VALUE, 0xFFFFFFFF,
            graphics -> {
                if (hasClient) {
                    try (ToastStateScope.PassScope ignored = ToastStateScope.enterLocalPass()) {
                        manager.extractRenderState(graphics);
                    }
                }
                GuiRenderObjects.render(GuiRenderPhase.TOAST, new LocalContext(
                    context.slot(), viewport, graphics, context.deltaTracker()
                ));
            }
        );
    }

    public static void extractGlobal(ToastManager manager, GlobalRenderContext context, int rasterScale) {
        context.graphics().nextStratum();
        GLOBAL_TARGET.extractCompositionAndSubmitBlit(
            context.graphics(), context.guiWidth(), context.guiHeight(), Math.max(MIN_RASTER_SCALE, rasterScale),
            0.0F, 0.0F, 1.0F, 1.0F, FilterMode.LINEAR,
            Integer.MIN_VALUE, Integer.MIN_VALUE, 0xFFFFFFFF,
            graphics -> {
                try (ToastStateScope.PassScope ignored = ToastStateScope.enterGlobalPass()) {
                    manager.extractRenderState(graphics);
                }
                GuiRenderObjects.renderWindowOverlay(GuiRenderPhase.TOAST, new WindowContext(
                    graphics, context.deltaTracker(), context.guiWidth(), context.guiHeight()
                ));
            }
        );
    }

    public static void closeAll() {
        for (int slotId = 0; slotId < LOCAL_TARGETS.length; slotId++) {
            GuiCompositionTarget target = LOCAL_TARGETS[slotId];
            if (target != null) {
                target.close();
                LOCAL_TARGETS[slotId] = null;
            }
        }
        GLOBAL_TARGET.close();
    }

    private static GuiCompositionTarget localTarget(int slotId) {
        if (LOCAL_TARGETS[slotId] == null) {
            LOCAL_TARGETS[slotId] = new GuiCompositionTarget();
        }
        return LOCAL_TARGETS[slotId];
    }

    private record LocalContext(
        Slots slot, ViewportArea viewport, GuiGraphicsExtractor graphics, DeltaTracker deltaTracker
    ) implements GuiRenderContext {}

    private record WindowContext(
        GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, int guiWidth, int guiHeight
    ) implements GlobalRenderContext {}
}
