package net.jr.client.compat.immersive_aircraft;

import immersive_aircraft.entity.AircraftEntity;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

public final class FlightState {
    public interface Owner {
        FlightState javaReforged$flight();
    }

    private static final FlightState INACTIVE = new FlightState();

    public AircraftEntity aircraft;
    public boolean enabled;
    public boolean freeLooking;
    public float targetYaw;
    public float targetPitch;
    public CameraType lastPerspective;
    public CameraType perspectiveBeforeZoom;
    public boolean inVehicle;
    public boolean zooming;
    public int activeTicks;
    public long lastTime = Long.MIN_VALUE;
    public AircraftHud hud;

    public static FlightState current() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? INACTIVE : ((Owner) player).javaReforged$flight();
    }
}
