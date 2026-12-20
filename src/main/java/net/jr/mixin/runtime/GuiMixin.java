package net.jr.mixin.runtime;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import javax.annotation.Nullable;
import net.jr.client.runtime.bridge.GuiScreenAccess;
import net.jr.client.runtime.input.ScreenInputHandler;
import net.jr.client.runtime.render.GuiRenderPipeline;
import net.jr.client.runtime.render.pass.ToastRenderPass;
import net.jr.client.runtime.ui.ChatRouter;
import net.jr.client.runtime.ui.SlotScreenManager;
import net.jr.client.runtime.ui.SlotScreenTransitionHandler;
import net.jr.experimental_features.minigame.glide.GlideRaceClient;
import net.jr.screens.ErrorScreen;
import net.jr.screens.options.MultiplayerMenuScreen;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class GuiMixin {
    @Unique
    private boolean javaReforged$hasLoggedScreen;

    @Unique
    private @Nullable Screen javaReforged$lastLoggedScreen;

    @Shadow @Final
    private ChatListener chatListener;

    @Shadow @Final
    private GuiRenderState guiRenderState;

    @Inject(method = "handleKeybinds", at = @At("HEAD"), cancellable = true)
    private void javaReforged$openMultiplayerOptions(CallbackInfo callback) {
        Minecraft minecraft = Minecraft.getInstance();
        if (((Gui)(Object)this).screen() == null && MultiplayerMenuScreen.canOpen(minecraft)
            && minecraft.options.keySocialInteractions.consumeClick()) {
            while (minecraft.options.keySocialInteractions.consumeClick()) {}
            MultiplayerMenuScreen.open(minecraft, null);
            callback.cancel();
        }
    }

    @Redirect(
            method = {"tick()V", "chatListener()Lnet/minecraft/client/multiplayer/chat/ChatListener;", "addSocialInteractionsToast()V"},
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/Gui;chatListener:Lnet/minecraft/client/multiplayer/chat/ChatListener;")
    )
    private ChatListener javaReforged$resolveChatListener(Gui gui) {
        return ChatRouter.listener(this.chatListener);
    }

    @Redirect(
            method = "update",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/toasts/ToastManager;update()V")
    )
    private void javaReforged$updateToastStates(ToastManager manager) {
        ToastRenderPass.update(manager);
    }

    @Overwrite
    public void extractRenderState(DeltaTracker deltaTracker, boolean shouldRenderLevel, boolean gameLoadFinished) {
        GuiRenderPipeline.extract(
                (Gui) (Object) this,
                this.guiRenderState,
                deltaTracker,
                shouldRenderLevel,
                gameLoadFinished
        );
    }

    @Redirect(
            method = "setScreen",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/gui/Gui;screen:Lnet/minecraft/client/gui/screens/Screen;",
                    opcode = Opcodes.PUTFIELD
            )
    )
    private void javaReforged$captureScreenWrite(Gui gui, @Nullable Screen screen) {
        GuiScreenAccess.setScreen(gui, screen);
    }

    @WrapOperation(
        method = "setScreen",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;removed()V")
    )
    private void javaReforged$suspendContainerForError(
        Screen previous, Operation<Void> original, @Local(argsOnly = true) Screen next
    ) {
        if (!(next instanceof ErrorScreen error && error.suspends(previous))) {
            original.call(previous);
        }
    }

    @Redirect(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;setScreen(Lnet/minecraft/client/gui/screens/Screen;)V")
    )
    private void javaReforged$routeDeathScreen(Gui gui, Screen screen) {
        gui.setScreen(screen);
    }

    @WrapOperation(
        method = "setScreen",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;shouldShowDeathScreen()Z")
    )
    private boolean javaReforged$showDeathScreenForGlide(LocalPlayer player, Operation<Boolean> original) {
        return GlideRaceClient.activeFor(player) || original.call(player);
    }

    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void javaReforged$handleScreenTransition(@Nullable Screen screen, CallbackInfo callback) {
        if (SlotScreenTransitionHandler.shouldCancelSetScreen(screen)) {
            callback.cancel();
        }
    }

    @Inject(method = "setScreen", at = @At("RETURN"))
    private void javaReforged$logCurrentScreenOncePerTransition(
            @Nullable Screen requestedScreen,
            CallbackInfo callback
    ) {
        Screen currentScreen = ((Gui)(Object)this).screen();
        if (this.javaReforged$hasLoggedScreen
                && currentScreen == this.javaReforged$lastLoggedScreen) {
            return;
        }

        this.javaReforged$hasLoggedScreen = true;
        this.javaReforged$lastLoggedScreen = currentScreen;
        Integer slotId = net.jr.client.runtime.context.SlotExecution.currentSlotIdOrNull();
        if (currentScreen == null) {
            net.jr.Java_reforged.LOGGER.info(
                    "Current screen [slot {}]: <none>",
                    slotId == null ? "global" : slotId
            );
            return;
        }

        net.jr.Java_reforged.LOGGER.info(
                "Current screen [slot {}]: {} (title: '{}')",
                slotId == null ? "global" : slotId,
                currentScreen.getClass().getName(),
                currentScreen.getTitle().getString()
        );
    }

    @Redirect(
            method = "setScreen",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;init(II)V")
    )
    private void javaReforged$initializeScreen(Screen screen, int width, int height) {
        SlotScreenManager.initialize(screen, Minecraft.getInstance(), width, height);
    }

    @Redirect(
            method = "setScreen",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MouseHandler;releaseMouse()V"),
            require = 0
    )
    private void javaReforged$releaseMouse(MouseHandler mouseHandler) {
        ScreenInputHandler.releaseMouse(mouseHandler);
    }

    @Redirect(
            method = "setScreen",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MouseHandler;grabMouse()V"),
            require = 0
    )
    private void javaReforged$grabMouse(MouseHandler mouseHandler) {
        ScreenInputHandler.grabMouse(mouseHandler);
    }
}
