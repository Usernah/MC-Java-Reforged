package net.jr.mixin.compat.create;

import com.simibubi.create.foundation.utility.ControlsUtil;
import net.jr.client.input.InputApi;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ControlsUtil.class, remap = false)
abstract class ControlsUtilMixin {
    @Inject(method = "isActuallyPressed", at = @At("HEAD"), cancellable = true)
    private static void javaReforged$held(KeyMapping key, CallbackInfoReturnable<Boolean> ci) {
        ci.setReturnValue(InputApi.isBindingApplied(key)
            || InputApi.canPhysicalKeyboardDrive() && InputApi.isPhysicallyDown(key));
    }
}
