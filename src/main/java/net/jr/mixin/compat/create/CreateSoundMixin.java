package net.jr.mixin.compat.create;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.simibubi.create.foundation.sound.ClientSoundEvents;
import net.jr.client.compat.create.CreateState;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = ClientSoundEvents.class, remap = false)
abstract class CreateSoundMixin {
    @WrapMethod(method = "preTick")
    private static void javaReforged$airCurrent(ClientTickEvent.Pre event, Operation<Void> original) {
        CreateState.forEachPlayer(event, original);
    }

    @WrapMethod(method = "postTick")
    private static void javaReforged$machines(ClientTickEvent.Post event, Operation<Void> original) {
        CreateState.forEachPlayer(event, original);
    }
}
