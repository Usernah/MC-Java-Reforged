package net.jr.mixin.compat.notenoughanimations;

import net.jr.client.runtime.ClientRuntime;
import net.jr.client.runtime.context.SlotExecution;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.tr7zw.notenoughanimations.logic.PlayerTransformer", remap = false)
abstract class PlayerTransformerMixin {
    @Inject(method = "nextTick()V", at = @At("HEAD"), cancellable = true)
    private void javaReforged$tickAnimationClockOnce(CallbackInfo ci) {
        Integer slotId = SlotExecution.currentSlotIdOrNull();
        if (slotId == null) {
            return;
        }

        // The shared animation clock follows the transferable global tick owner.
        int ownerSlotId = ClientRuntime.INSTANCE.clients().tickOwnerSlotId();
        if (ownerSlotId >= 0 && slotId != ownerSlotId) {
            ci.cancel();
        }
    }
}
