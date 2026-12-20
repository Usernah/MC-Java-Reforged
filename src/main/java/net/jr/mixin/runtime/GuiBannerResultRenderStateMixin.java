package net.jr.mixin.runtime;

import net.jr.client.render.GuiBannerScaleAccess;
import net.minecraft.client.renderer.state.gui.pip.GuiBannerResultRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GuiBannerResultRenderState.class)
public abstract class GuiBannerResultRenderStateMixin implements GuiBannerScaleAccess {
    @Unique
    private float javaReforged$bannerScale;

    @Override
    public void javaReforged$setBannerScale(float scale) {
        this.javaReforged$bannerScale = scale;
    }

    @Inject(method = "scale", at = @At("HEAD"), cancellable = true)
    private void javaReforged$useBannerScale(CallbackInfoReturnable<Float> callback) {
        if (this.javaReforged$bannerScale > 0.0F) {
            callback.setReturnValue(this.javaReforged$bannerScale);
        }
    }
}
