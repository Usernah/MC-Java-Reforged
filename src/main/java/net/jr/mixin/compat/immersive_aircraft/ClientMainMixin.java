package net.jr.mixin.compat.immersive_aircraft;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import immersive_aircraft.ClientMain;
import net.jr.api.client.local.Client;
import net.jr.client.compat.immersive_aircraft.AircraftControls;
import net.jr.client.compat.immersive_aircraft.FlightState;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = ClientMain.class, remap = false)
abstract class ClientMainMixin {
    @Shadow private static int activeTicks;
    @Shadow private static boolean isZooming;
    @Shadow private static CameraType perspectiveBeforeZoom;
    @Shadow private static boolean isInVehicle;
    @Shadow private static CameraType lastPerspective;
    @Shadow private static long lastTime;

    @WrapMethod(method = "tick")
    private static void javaReforged$tickClients(Operation<Void> original) {
        for (var client : Client.all()) {
            if (client.player() == null || client.level() == null) continue;
            client.slot().runForSlot(() -> javaReforged$tickPlayer(original));
        }
    }

    @Unique
    private static void javaReforged$tickPlayer(Operation<Void> original) {
        FlightState state = FlightState.current();
        activeTicks = state.activeTicks;
        isZooming = state.zooming;
        perspectiveBeforeZoom = state.perspectiveBeforeZoom;
        isInVehicle = state.inVehicle;
        lastPerspective = state.lastPerspective;
        lastTime = state.lastTime;
        try {
            AircraftControls.changeSeat(Minecraft.getInstance().player);
            original.call();
        } finally {
            state.activeTicks = activeTicks;
            state.zooming = isZooming;
            state.perspectiveBeforeZoom = perspectiveBeforeZoom;
            state.inVehicle = isInVehicle;
            state.lastPerspective = lastPerspective;
            state.lastTime = lastTime;
        }
    }
}
