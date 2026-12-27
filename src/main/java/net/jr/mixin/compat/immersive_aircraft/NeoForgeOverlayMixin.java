package net.jr.mixin.compat.immersive_aircraft;

import immersive_aircraft.neoforge.NeoForgeOverlayRenderer;
import net.jr.api.client.render.gui.GuiRenderObjects;
import net.jr.client.compat.immersive_aircraft.AircraftHud;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = NeoForgeOverlayRenderer.class, remap = false)
abstract class NeoForgeOverlayMixin {
    @Inject(method = "registerGuiOverlays", at = @At("HEAD"), cancellable = true)
    private static void javaReforged$bottomHud(RegisterGuiLayersEvent event, CallbackInfo ci) {
        GuiRenderObjects.registerBottomHud(AircraftHud::render);
        ci.cancel();
    }
}
