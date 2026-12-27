package net.jr.mixin.compat.create;

import net.jr.client.compat.create.CreateState;
import net.jr.client.runtime.slot.Slots;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Slots.class, remap = false)
abstract class CreateSessionMixin {
    @Inject(method = "clearWorldBinding", at = @At("HEAD"))
    private void javaReforged$clear(CallbackInfo ci) {
        CreateState.release(((Slots) (Object) this).id());
    }
}
