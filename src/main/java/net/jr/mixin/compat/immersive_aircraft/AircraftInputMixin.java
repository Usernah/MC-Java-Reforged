package net.jr.mixin.compat.immersive_aircraft;

import immersive_aircraft.client.AircraftInput;
import immersive_aircraft.client.KeyBindings;
import net.jr.client.compat.immersive_aircraft.AircraftControls;
import net.jr.client.input.InputApi;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AircraftInput.class, remap = false)
abstract class AircraftInputMixin {
    @Inject(method = "strength", at = @At("HEAD"), cancellable = true)
    private static void javaReforged$readAxis(KeyMapping key, CallbackInfoReturnable<Float> result) {
        if (AircraftControls.vehicle() == null) return;
        var client = Minecraft.getInstance();
        if (client.gui.screen() != null || !client.isWindowActive()) {
            result.setReturnValue(0.0F);
        } else if (InputApi.isGamepadMode() && InputApi.isGamepadConnected()) {
            result.setReturnValue(AircraftControls.strength(key));
        } else {
            result.setReturnValue(key.isDown() ? 1.0F : 0.0F);
        }
    }

    @Inject(method = "throttle", at = @At("HEAD"), cancellable = true)
    private static void javaReforged$throttle(CallbackInfoReturnable<Float> result) {
        var client = Minecraft.getInstance();
        if (!InputApi.isGamepadMode() || !InputApi.isGamepadConnected()
                || client.gui.screen() != null || !client.isWindowActive()
                || InputApi.binding(KeyBindings.throttleUp) == null) {
            result.setReturnValue(-1.0F);
            return;
        }
        result.setReturnValue(AircraftControls.strength(KeyBindings.throttleUp));
    }

    @Inject(method = "consumesAttack", at = @At("HEAD"), cancellable = true)
    private static void javaReforged$separateAttack(CallbackInfoReturnable<Boolean> result) {
        if (AircraftControls.vehicle() != null) result.setReturnValue(false);
    }
}
