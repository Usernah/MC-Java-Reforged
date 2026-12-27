package net.jr.mixin.compat.immersive_aircraft;

import immersive_aircraft.client.OverlayRenderer;
import immersive_aircraft.client.hud.AltIndicator;
import immersive_aircraft.client.hud.AttitudeIndicator;
import immersive_aircraft.client.hud.AzimuthIndicator;
import immersive_aircraft.client.hud.Indicator;
import immersive_aircraft.client.hud.SpeedIndicator;
import immersive_aircraft.client.hud.VectorIndicator;
import immersive_aircraft.client.hud.WarningIndicator;
import com.mojang.blaze3d.platform.Window;
import net.jr.client.compat.immersive_aircraft.FlightState;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.jr.client.compat.immersive_aircraft.AircraftHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = OverlayRenderer.class, remap = false)
abstract class OverlayRendererMixin {
    @Inject(method = "renderEngineGauge", at = @At("HEAD"), cancellable = true)
    private static void javaReforged$bottomGaugeOnly(GuiGraphicsExtractor graphics, float delta, CallbackInfo ci) {
        var hud = FlightState.current().hud;
        if (hud == null || !hud.drawing) ci.cancel();
    }

    @Redirect(method = {"renderAircraftHealth", "renderAircraftGui", "renderAircraftHUD", "renderAircraftDials"},
            at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/Window;getGuiScaledWidth()I"))
    private int javaReforged$width(Window window) {
        return AircraftHud.current().width;
    }

    @Redirect(method = "renderAircraftHUD", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/Window;getGuiScaledHeight()I"))
    private int javaReforged$height(Window window) {
        return AircraftHud.current().height;
    }

    @Redirect(method = {"renderAircraftGui", "renderAircraftDials", "renderAircraftHealth"}, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/Window;getGuiScaledHeight()I"))
    private int javaReforged$bottom(Window window) {
        return AircraftHud.current().bottom;
    }

    @Redirect(method = {"renderOverlay", "renderVehicleHealth", "renderEngineGauge"}, at = @At(value = "FIELD",
            target = "Limmersive_aircraft/client/OverlayRenderer;INSTANCE:Limmersive_aircraft/client/OverlayRenderer;"))
    private static OverlayRenderer javaReforged$overlay() {
        return AircraftHud.current().overlay;
    }

    @Redirect(method = "renderOverlay", at = @At(value = "FIELD",
            target = "Limmersive_aircraft/client/OverlayRenderer;INDICATORS:[Limmersive_aircraft/client/hud/Indicator;"))
    private static Indicator[] javaReforged$indicators() {
        return AircraftHud.current().indicators;
    }

    @Redirect(method = {"renderAircraftHUD", "renderAircraftDials"}, at = @At(value = "FIELD",
            target = "Limmersive_aircraft/client/hud/SpeedIndicator;INSTANCE:Limmersive_aircraft/client/hud/SpeedIndicator;"))
    private SpeedIndicator javaReforged$speed() {
        return AircraftHud.current().speed;
    }

    @Redirect(method = {"renderAircraftHUD", "renderAircraftDials"}, at = @At(value = "FIELD",
            target = "Limmersive_aircraft/client/hud/AltIndicator;INSTANCE:Limmersive_aircraft/client/hud/AltIndicator;"))
    private AltIndicator javaReforged$alt() {
        return AircraftHud.current().alt;
    }

    @Redirect(method = {"renderAircraftHUD", "renderAircraftDials"}, at = @At(value = "FIELD",
            target = "Limmersive_aircraft/client/hud/AzimuthIndicator;INSTANCE:Limmersive_aircraft/client/hud/AzimuthIndicator;"))
    private AzimuthIndicator javaReforged$azimuth() {
        return AircraftHud.current().azimuth;
    }

    @Redirect(method = {"renderAircraftHUD", "renderAircraftDials"}, at = @At(value = "FIELD",
            target = "Limmersive_aircraft/client/hud/AttitudeIndicator;INSTANCE:Limmersive_aircraft/client/hud/AttitudeIndicator;"))
    private AttitudeIndicator javaReforged$attitude() {
        return AircraftHud.current().attitude;
    }

    @Redirect(method = {"renderAircraftHUD", "renderAircraftDials"}, at = @At(value = "FIELD",
            target = "Limmersive_aircraft/client/hud/VectorIndicator;INSTANCE:Limmersive_aircraft/client/hud/VectorIndicator;"))
    private VectorIndicator javaReforged$vector() {
        return AircraftHud.current().vector;
    }

    @Redirect(method = {"renderAircraftHUD", "renderAircraftDials"}, at = @At(value = "FIELD",
            target = "Limmersive_aircraft/client/hud/WarningIndicator;INSTANCE:Limmersive_aircraft/client/hud/WarningIndicator;"))
    private WarningIndicator javaReforged$warning() {
        return AircraftHud.current().warning;
    }
}
