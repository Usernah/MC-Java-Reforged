package net.jr.mixin.compat.immersive_aircraft;

import immersive_aircraft.neoforge.ClientNeoForge;
import net.jr.client.compat.immersive_aircraft.AircraftControls;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientNeoForge.class, remap = false)
abstract class AircraftClientMixin {
    @Inject(method = "onKeyRegister", at = @At("TAIL"))
    private static void javaReforged$seatAction(RegisterKeyMappingsEvent event, CallbackInfo ci) {
        event.register(AircraftControls.NEXT_SEAT);
    }
}
