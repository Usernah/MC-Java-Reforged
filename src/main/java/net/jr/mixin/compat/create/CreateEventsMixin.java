package net.jr.mixin.compat.create;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.simibubi.create.foundation.events.ClientEvents;
import com.simibubi.create.foundation.utility.ServerSpeedProvider;
import net.jr.client.compat.create.CreateInput;
import net.jr.client.compat.create.CreateHud;
import net.jr.client.compat.create.CreateState;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.gui.GuiLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientEvents.class, remap = false)
abstract class CreateEventsMixin {
    @Redirect(method = "registerGuiOverlays", at = @At(value = "INVOKE",
        target = "Lnet/neoforged/neoforge/client/event/RegisterGuiLayersEvent;registerAbove(Lnet/minecraft/resources/Identifier;Lnet/minecraft/resources/Identifier;Lnet/neoforged/neoforge/client/gui/GuiLayer;)V"))
    private static void javaReforged$hud(RegisterGuiLayersEvent event, Identifier anchor, Identifier id, GuiLayer layer) {
        CreateHud.register(id.getPath(), layer);
    }

    @Inject(method = "preTick", at = @At("HEAD"))
    private static void javaReforged$gamepad(ClientTickEvent.Pre event, CallbackInfo ci) {
        CreateInput.tick();
    }

    @WrapMethod(method = "preTick")
    private static void javaReforged$controls(ClientTickEvent.Pre event, Operation<Void> original) {
        CreateState.forEachPlayer(event, original);
    }

    @WrapMethod(method = "tick")
    private static void javaReforged$clientTick(ClientTickEvent.Post event, Operation<Void> original) {
        CreateState.forEachPlayer(event, original);
    }

    @WrapMethod(method = "renderFrame")
    private static void javaReforged$camera(RenderFrameEvent.Pre event, Operation<Void> original) {
        CreateState.forEachPlayer(event, original);
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE",
        target = "Lcom/simibubi/create/foundation/utility/ServerSpeedProvider;clientTick()V"))
    private static void javaReforged$clock() {
        if (CreateState.active() == 0) ServerSpeedProvider.clientTick();
    }
}
