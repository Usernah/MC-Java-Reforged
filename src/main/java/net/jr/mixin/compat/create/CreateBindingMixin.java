package net.jr.mixin.compat.create;

import net.jr.client.compat.create.CreateState;
import net.jr.client.runtime.context.ExecutionFrame;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.jr.client.runtime.context.SlotExecution$Binding", remap = false)
abstract class CreateBindingMixin {
    @Shadow private void add(AutoCloseable scope) { throw new AssertionError(); }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void javaReforged$bind(ExecutionFrame frame, ExecutionFrame previous, CallbackInfo ci) {
        int slot = frame.slot().id();
        int prior = CreateState.active();
        if (slot == prior || !Minecraft.getInstance().isSameThread()) return;
        CreateState.select(slot);
        add(() -> CreateState.select(prior));
    }
}
