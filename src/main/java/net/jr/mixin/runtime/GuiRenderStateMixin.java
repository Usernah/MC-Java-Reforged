package net.jr.mixin.runtime;

import java.util.List;
import net.jr.client.render.GuiLayerIntersections;
import net.jr.client.runtime.ClientRuntime;
import net.jr.client.runtime.bridge.ViewportBlurAccess;
import net.jr.client.runtime.render.state.ViewportBlurState;
import net.jr.client.runtime.viewport.ViewportArea;
import net.jr.client.runtime.viewport.ViewportRenderScope;
import net.jr.client.ui.render.composition.GuiCompositionScope;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.ScreenArea;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiRenderState.class)
public abstract class GuiRenderStateMixin implements ViewportBlurAccess {
    @Shadow private int firstStratumAfterBlur;
    @Unique private final ViewportBlurState javaReforged$blur = new ViewportBlurState();
    @Unique private final GuiLayerIntersections javaReforged$layerIntersections = new GuiLayerIntersections();

    @Shadow
    private boolean hasIntersection(ScreenRectangle bounds, List<? extends ScreenArea> elements) {
        throw new AssertionError();
    }

    @Override
    public ViewportBlurState javaReforged$viewportBlurState() {
        return this.javaReforged$blur;
    }

    @Override
    public boolean javaReforged$hasBlurBoundary() {
        return this.firstStratumAfterBlur != Integer.MAX_VALUE;
    }

    @Inject(method = "blurBeforeThisStratum", at = @At("HEAD"), cancellable = true)
    private void javaReforged$collectViewportBlur(CallbackInfo ci) {
        if (ClientRuntime.INSTANCE.viewports().presentedCount() <= 1) {
            return;
        }
        ViewportArea viewport = ViewportRenderScope.activeViewportOrNull();
        if (viewport == null) {
            this.javaReforged$blur.requestGlobal();
        } else {
            this.javaReforged$blur.request(new ViewportBlurState.Region(
                viewport.id(), viewport.glX(), viewport.glY(), viewport.width(), viewport.height()
            ));
        }


        if (this.firstStratumAfterBlur != Integer.MAX_VALUE) {
            ci.cancel();
        }
    }

    @Redirect(
        method = "navigateToAboveHighestElementWithIntersectingBounds",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/state/gui/GuiRenderState;hasIntersection(Lnet/minecraft/client/gui/navigation/ScreenRectangle;Ljava/util/List;)Z")
    )
    private boolean javaReforged$findNearbyIntersections(
        GuiRenderState state, ScreenRectangle bounds, List<? extends ScreenArea> elements
    ) {
        if (elements != null && elements.size() >= 32 && GuiCompositionScope.isExtracting()) {
            return this.javaReforged$layerIntersections.intersects(bounds, elements);
        }
        return this.hasIntersection(bounds, elements);
    }

    @Inject(method = "reset", at = @At("HEAD"))
    private void javaReforged$resetGuiState(CallbackInfo ci) {
        this.javaReforged$blur.reset();
        this.javaReforged$layerIntersections.reset();
    }
}
