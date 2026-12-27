package net.jr.mixin.compat.immersive_aircraft;

import java.util.Map;
import net.jr.client.compat.immersive_aircraft.AircraftControls;
import net.jr.client.input.binding.BindingContext;
import net.jr.client.input.binding.GamepadBindingRegistry;
import net.jr.client.input.binding.GamepadInputChord;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = GamepadBindingRegistry.class, remap = false)
abstract class AircraftBindingsMixin {
    @Inject(method = "createDefaultBindings", at = @At("RETURN"))
    private static void javaReforged$defaults(CallbackInfoReturnable<Map<String, GamepadInputChord>> result) {
        AircraftControls.defaults(result.getReturnValue());
    }

    @Inject(method = "isMappingActiveInContext", at = @At("HEAD"), cancellable = true)
    private static void javaReforged$flightActions(KeyMapping key, BindingContext context, CallbackInfoReturnable<Boolean> result) {
        if (context != BindingContext.GAMEPLAY) return;
        var vehicle = AircraftControls.vehicle();
        if (AircraftControls.isFlightKey(key)) {
            result.setReturnValue(vehicle != null && AircraftControls.active(key, vehicle));
        } else if (vehicle != null && AircraftControls.consumes(key, vehicle)) {
            result.setReturnValue(false);
        }
    }

    @Inject(method = "shouldIgnoreConflict", at = @At("HEAD"), cancellable = true)
    private static void javaReforged$separateContexts(KeyMapping first, KeyMapping second, CallbackInfoReturnable<Boolean> result) {
        if (AircraftControls.isFlightKey(first) != AircraftControls.isFlightKey(second)
                || AircraftControls.exclusive(first, second)) {
            result.setReturnValue(true);
        }
    }
}
