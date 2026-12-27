package net.jr.mixin.compat.create;

import com.simibubi.create.CreateClient;
import com.simibubi.create.content.contraptions.elevator.ElevatorControlsHandler;
import com.simibubi.create.content.trains.TrainHUD;
import net.jr.client.input.InputApi;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.jr.client.input.GameplayActionHandler$HotbarAction", remap = false)
abstract class CreateHotbarMixin {
    @Shadow @org.spongepowered.asm.mixin.Final private int direction;

    @Inject(method = "apply", at = @At("HEAD"), cancellable = true)
    private void javaReforged$scroll(LocalPlayer player, CallbackInfo ci) {
        if (!InputApi.isGamepadMode()) return;
        double scroll = -direction;
        if (CreateClient.SCHEMATIC_HANDLER.mouseScrolled(scroll)
            || CreateClient.SCHEMATIC_AND_QUILL_HANDLER.mouseScrolled(scroll)
            || TrainHUD.onScroll(scroll)
            || ElevatorControlsHandler.onScroll(scroll)) ci.cancel();
    }
}
