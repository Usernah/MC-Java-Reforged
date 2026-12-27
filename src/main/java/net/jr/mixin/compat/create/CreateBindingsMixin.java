package net.jr.mixin.compat.create;

import java.util.Map;
import net.jr.api.client.input.GamepadDigitalInput;
import net.jr.client.input.binding.GamepadBindingRegistry;
import net.jr.client.input.binding.GamepadInputChord;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = GamepadBindingRegistry.class, remap = false)
abstract class CreateBindingsMixin {
    @Inject(method = "createDefaultBindings", at = @At("RETURN"))
    private static void javaReforged$defaults(CallbackInfoReturnable<Map<String, GamepadInputChord>> result) {
        var defaults = result.getReturnValue();
        defaults.put("create.keyinfo.toolmenu", GamepadInputChord.of(GamepadDigitalInput.DPAD_UP));
        defaults.put("create.keyinfo.toolbelt", GamepadInputChord.of(GamepadDigitalInput.DPAD_LEFT));
        defaults.put("create.keyinfo.rotate_menu", GamepadInputChord.of(GamepadDigitalInput.DPAD_RIGHT));
    }
}
