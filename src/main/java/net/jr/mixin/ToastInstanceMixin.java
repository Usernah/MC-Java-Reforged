package net.jr.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.jr.client.runtime.render.pass.ToastRenderPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.client.gui.components.toasts.ToastManager$ToastInstance")
public abstract class ToastInstanceMixin {

    @ModifyExpressionValue(
            method = "extractRenderState",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/toasts/Toast;yPos(I)F"
            )
    )
    private float javaReforged$offsetToastY(float original) {
        return original + ToastRenderPass.topMargin();
    }
}
