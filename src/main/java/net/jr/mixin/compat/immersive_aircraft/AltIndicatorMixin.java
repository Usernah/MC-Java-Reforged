package net.jr.mixin.compat.immersive_aircraft;

import immersive_aircraft.client.hud.AltIndicator;
import immersive_aircraft.client.hud.WarningIndicator;
import net.jr.client.compat.immersive_aircraft.AircraftHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = AltIndicator.class, remap = false)
abstract class AltIndicatorMixin {
    @Redirect(method = "drawDials", at = @At(value = "FIELD",
            target = "Limmersive_aircraft/client/hud/WarningIndicator;INSTANCE:Limmersive_aircraft/client/hud/WarningIndicator;"))
    private WarningIndicator javaReforged$warning() {
        return AircraftHud.current().warning;
    }
}
