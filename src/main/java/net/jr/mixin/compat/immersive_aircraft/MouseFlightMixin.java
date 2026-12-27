package net.jr.mixin.compat.immersive_aircraft;

import immersive_aircraft.client.MouseFlight;
import immersive_aircraft.entity.AircraftEntity;
import net.jr.api.client.local.Client;
import net.jr.client.compat.immersive_aircraft.FlightState;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = MouseFlight.class, remap = false)
abstract class MouseFlightMixin {
    @Redirect(method = {"tick", "setEnabled", "setView", "isEnabled", "isPiloting", "yawInput", "pitchInput", "render"}, at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
        target = "Limmersive_aircraft/client/MouseFlight;aircraft:Limmersive_aircraft/entity/AircraftEntity;"))
    private static AircraftEntity javaReforged$aircraft() {
        return FlightState.current().aircraft;
    }

    @Redirect(method = {"tick"}, at = @At(value = "FIELD", opcode = Opcodes.PUTSTATIC,
        target = "Limmersive_aircraft/client/MouseFlight;aircraft:Limmersive_aircraft/entity/AircraftEntity;"))
    private static void javaReforged$aircraft(AircraftEntity value) {
        FlightState.current().aircraft = value;
    }

    @Redirect(method = {"tick", "setEnabled", "isEnabled", "render"}, at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
        target = "Limmersive_aircraft/client/MouseFlight;enabled:Z"))
    private static boolean javaReforged$enabled() {
        return FlightState.current().enabled;
    }

    @Redirect(method = {"tick", "setEnabled"}, at = @At(value = "FIELD", opcode = Opcodes.PUTSTATIC,
        target = "Limmersive_aircraft/client/MouseFlight;enabled:Z"))
    private static void javaReforged$enabled(boolean value) {
        FlightState.current().enabled = value;
    }

    @Redirect(method = {"tick"}, at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
        target = "Limmersive_aircraft/client/MouseFlight;freeLooking:Z"))
    private static boolean javaReforged$freeLooking() {
        return FlightState.current().freeLooking;
    }

    @Redirect(method = {"tick", "setEnabled"}, at = @At(value = "FIELD", opcode = Opcodes.PUTSTATIC,
        target = "Limmersive_aircraft/client/MouseFlight;freeLooking:Z"))
    private static void javaReforged$freeLooking(boolean value) {
        FlightState.current().freeLooking = value;
    }

    @Redirect(method = {"tick", "yawInput"}, at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
        target = "Limmersive_aircraft/client/MouseFlight;targetYaw:F"))
    private static float javaReforged$targetYaw() {
        return FlightState.current().targetYaw;
    }

    @Redirect(method = {"tick", "setEnabled"}, at = @At(value = "FIELD", opcode = Opcodes.PUTSTATIC,
        target = "Limmersive_aircraft/client/MouseFlight;targetYaw:F"))
    private static void javaReforged$targetYaw(float value) {
        FlightState.current().targetYaw = value;
    }

    @Redirect(method = {"tick", "pitchInput"}, at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
        target = "Limmersive_aircraft/client/MouseFlight;targetPitch:F"))
    private static float javaReforged$targetPitch() {
        return FlightState.current().targetPitch;
    }

    @Redirect(method = {"tick", "setEnabled"}, at = @At(value = "FIELD", opcode = Opcodes.PUTSTATIC,
        target = "Limmersive_aircraft/client/MouseFlight;targetPitch:F"))
    private static void javaReforged$targetPitch(float value) {
        FlightState.current().targetPitch = value;
    }

    @Redirect(method = {"setEnabled", "render"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/GameRenderer;mainCamera()Lnet/minecraft/client/Camera;"))
    private static Camera javaReforged$camera(GameRenderer renderer) {
        var client = Client.currentOrNull();
        return client == null ? renderer.mainCamera() : client.camera();
    }
}
