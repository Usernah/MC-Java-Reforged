package net.jr.mixin.compat.immersive_aircraft;

import immersive_aircraft.client.OverlayRenderer;
import immersive_aircraft.client.hud.WarningIndicator;
import net.jr.client.compat.immersive_aircraft.AircraftHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = WarningIndicator.class, remap = false)
abstract class WarningIndicatorMixin {
    @Redirect(method = "update", at = @At(value = "FIELD",
            target = "Limmersive_aircraft/client/OverlayRenderer;INSTANCE:Limmersive_aircraft/client/OverlayRenderer;"))
    private OverlayRenderer javaReforged$overlay() {
        return AircraftHud.current().overlay;
    }
}
