package net.jr.client.compat.immersive_aircraft;

import immersive_aircraft.client.OverlayRenderer;
import immersive_aircraft.client.hud.AltIndicator;
import immersive_aircraft.client.hud.AttitudeIndicator;
import immersive_aircraft.client.hud.AzimuthIndicator;
import immersive_aircraft.client.hud.Indicator;
import immersive_aircraft.client.hud.SpeedIndicator;
import immersive_aircraft.client.hud.VectorIndicator;
import immersive_aircraft.client.hud.WarningIndicator;
import net.jr.api.client.render.gui.BottomHudRenderContext;
import net.minecraft.client.Minecraft;

public final class AircraftHud {
    public final OverlayRenderer overlay = new OverlayRenderer();
    public final SpeedIndicator speed = new SpeedIndicator();
    public final AltIndicator alt = new AltIndicator();
    public final AzimuthIndicator azimuth = new AzimuthIndicator();
    public final AttitudeIndicator attitude = new AttitudeIndicator();
    public final VectorIndicator vector = new VectorIndicator();
    public final WarningIndicator warning = new WarningIndicator();
    public final Indicator[] indicators = {speed, alt, azimuth, attitude, vector, warning};
    public int width;
    public int height;
    public int bottom;
    public boolean drawing;

    public static AircraftHud current() {
        var state = FlightState.current();
        if (state.hud == null) state.hud = new AircraftHud();
        return state.hud;
    }

    public static void render(BottomHudRenderContext context) {
        var client = Minecraft.getInstance();
        if (client.player == null || client.gameMode == null || client.gui.hud.isHidden()
                || AircraftControls.vehicle() == null) return;
        var hud = current();
        var graphics = context.graphics();
        hud.width = graphics.guiWidth();
        hud.height = graphics.guiHeight();
        hud.bottom = context.availableHeight();
        float delta = context.deltaTracker().getGameTimeDeltaPartialTick(true);
        int barOffset = Math.max(49, client.gui.hud.rightHeight);
        hud.drawing = true;
        try {
            OverlayRenderer.renderOverlay(graphics, delta, barOffset);
            OverlayRenderer.renderVehicleHealth(graphics, barOffset);
            OverlayRenderer.renderEngineGauge(graphics, delta);
        } finally {
            hud.drawing = false;
        }
    }
}
