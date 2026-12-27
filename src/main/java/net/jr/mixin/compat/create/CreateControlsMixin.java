package net.jr.mixin.compat.create;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import com.simibubi.create.content.contraptions.actors.trainControls.ControlsHandler;
import com.simibubi.create.content.redstone.link.controller.LinkedControllerClientHandler;
import net.jr.client.input.InputApi;
import net.jr.client.input.binding.ModKeyBindings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = {ControlsHandler.class, LinkedControllerClientHandler.class}, remap = false)
abstract class CreateControlsMixin {
    @Redirect(method = "tick", at = @At(value = "INVOKE",
        target = "Lcom/mojang/blaze3d/platform/InputConstants;isKeyDown(Lcom/mojang/blaze3d/platform/Window;I)Z"))
    private static boolean javaReforged$stop(Window window, int key) {
        if (InputApi.canPhysicalKeyboardDrive() && InputConstants.isKeyDown(window, key)) return true;
        if (!InputApi.isGamepadMode() || !InputApi.isGamepadConnected()) return false;
        var chord = InputApi.binding(ModKeyBindings.UI_BACK);
        return chord != null && chord.inputs().stream().allMatch(InputApi::isPressed);
    }
}
