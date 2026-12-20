package net.jr.mixin.runtime;

import net.jr.api.client.ui.DslScreen;
import net.jr.client.ui.screen.DslScreenBridge;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.InBedChatScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InBedChatScreen.class)
public abstract class InBedChatScreenMixin extends ChatScreen {
    @Shadow private Button leaveBedButton;
    @Shadow private void sendWakeUp() { throw new AssertionError(); }

    protected InBedChatScreenMixin(String initial, boolean isDraft) {
        super(initial, isDraft);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void javaReforged$bindWakeUpButton(CallbackInfo ci) {
        if (((DslScreenBridge)(Object)this).javaReforged$peekDslContext() == null) return;
        DslScreen screen = (DslScreen)(Object)this;
        var node = screen.dsl("wake_up");
        if (!node.isPresent()) return;

        var button = new net.jr.client.components.widgets.Button(node).onPress(ignored -> this.sendWakeUp());
        button.setMessage(Component.translatable("multiplayer.stopSleeping"));
        if (node.isUsable()) this.removeWidget(this.leaveBedButton);
    }
}
