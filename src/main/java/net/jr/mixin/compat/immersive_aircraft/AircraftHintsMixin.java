package net.jr.mixin.compat.immersive_aircraft;

import immersive_aircraft.client.KeyBindings;
import java.util.ArrayList;
import java.util.List;
import net.jr.client.compat.immersive_aircraft.AircraftControls;
import net.jr.client.ui.hint.ControlHintContext;
import net.jr.client.ui.hint.model.ControlHintRequest;
import net.jr.client.ui.hint.model.HintPlacement;
import net.jr.client.ui.hint.provider.HudControlHintProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = HudControlHintProvider.class, remap = false)
abstract class AircraftHintsMixin {
    @Inject(method = "buildHints", at = @At("HEAD"), cancellable = true)
    private void javaReforged$flightHints(ControlHintContext context, CallbackInfoReturnable<List<ControlHintRequest>> result) {
        var vehicle = AircraftControls.vehicle();
        if (vehicle == null || !context.isGamepadMode()) return;
        List<ControlHintRequest> hints = new ArrayList<>();
        var seat = AircraftControls.NEXT_SEAT;
        if (AircraftControls.active(seat, vehicle)) {
            hints.add(new ControlHintRequest(seat, seat.getDisplayName(), HintPlacement.LEFT));
        }
        if (AircraftControls.active(KeyBindings.use, vehicle)) {
            hints.add(new ControlHintRequest(KeyBindings.use, KeyBindings.use.getDisplayName(), HintPlacement.LEFT));
        }
        if (AircraftControls.active(KeyBindings.boost, vehicle) && vehicle.canBoost()) {
            hints.add(new ControlHintRequest(KeyBindings.boost, KeyBindings.boost.getDisplayName()));
        }
        hints.add(new ControlHintRequest(KeyBindings.dismount, KeyBindings.dismount.getDisplayName()));
        result.setReturnValue(hints);
    }
}
