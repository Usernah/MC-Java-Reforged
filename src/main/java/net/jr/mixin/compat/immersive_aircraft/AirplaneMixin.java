package net.jr.mixin.compat.immersive_aircraft;

import immersive_aircraft.client.AircraftInput;
import immersive_aircraft.entity.AirplaneEntity;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = AirplaneEntity.class, remap = false)
abstract class AirplaneMixin {
    @Redirect(method = "updateController", at = @At(value = "INVOKE", target = "Limmersive_aircraft/client/AircraftInput;throttle()F"))
    private float javaReforged$pilotThrottle() {
        var player = Minecraft.getInstance().player;
        return player != null && ((AirplaneEntity)(Object)this).getControllingPassenger() == player
            ? AircraftInput.throttle() : -1.0F;
    }
}
