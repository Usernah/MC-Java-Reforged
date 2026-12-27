package net.jr.mixin.compat.create;

import com.simibubi.create.AllKeys;
import net.jr.api.client.local.Client;
import net.jr.client.input.InputApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AllKeys.class, remap = false)
abstract class CreateKeysMixin {
    @Inject(method = {"isKeyDown", "isMouseButtonDown"}, at = @At("HEAD"), cancellable = true)
    private static void javaReforged$physical(int key, CallbackInfoReturnable<Boolean> ci) {
        if (Client.currentOrNull() != null && !InputApi.canPhysicalKeyboardDrive()) ci.setReturnValue(false);
    }
}
