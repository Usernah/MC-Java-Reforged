package net.jr.mixin;

import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import java.util.List;
import net.jr.api.client.systemui.SystemUI;
import net.jr.api.client.systemui.SystemUiCloseReason;
import net.jr.api.client.systemui.SystemUiHandle;
import net.jr.api.client.systemui.SystemUiTarget;
import net.jr.client.input.InputApi;
import net.jr.client.runtime.ClientRuntime;
import net.jr.client.runtime.context.SlotExecution;
import net.jr.client.systemui.confirmation.ConfirmationMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ConfirmScreen.class)
public abstract class ConfirmScreenMixin extends Screen {
    @Shadow @Final protected Component message;
    @Shadow @Final protected BooleanConsumer callback;
    @Shadow protected Component yesButtonComponent;
    @Shadow protected Component noButtonComponent;
    @Shadow protected Button yesButton;
    @Shadow protected Button noButton;

    @Unique private SystemUiHandle javaReforged$confirmation;
    @Unique private boolean javaReforged$managedConfirmation;
    @Unique private int javaReforged$confirmationOwner;

    protected ConfirmScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void javaReforged$showSystemConfirmation(CallbackInfo ci) {
        this.javaReforged$managedConfirmation = this.javaReforged$usesSystemConfirmation();
        Integer activeSlot = SlotExecution.currentSlotIdOrNull();
        this.javaReforged$confirmationOwner = activeSlot != null ? activeSlot : 0;
        this.javaReforged$tryShowConfirmation();
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void javaReforged$showWaitingConfirmation(CallbackInfo ci) {
        this.javaReforged$tryShowConfirmation();
    }

    @Unique
    private void javaReforged$tryShowConfirmation() {
        if (!this.javaReforged$managedConfirmation || SystemUI.blocksAllSlots()) return;
        if (this.javaReforged$confirmation != null && this.javaReforged$confirmation.isOpen()) return;

        Screen self = (Screen)(Object)this;
        int slot = this.javaReforged$confirmationOwner;
        var gamepad = ClientRuntime.INSTANCE.slots().slot(slot).runForSlot(InputApi::currentGamepad);
        var target = gamepad == null ? SystemUiTarget.fullWindow(slot) : SystemUiTarget.fullWindow(slot, gamepad);
        boolean death = self instanceof DeathScreen.TitleConfirmScreen;
        Component panelTitle = death ? Component.translatable("deathScreen.titleScreen") : this.title;
        Component description = death ? this.title : this.message;
        this.javaReforged$confirmation = SystemUI.showMenu(target, new ConfirmationMenu(
            panelTitle, description,
            List.of(
                new ConfirmationMenu.Option(this.yesButtonComponent, () -> this.javaReforged$respond(true)),
                new ConfirmationMenu.Option(this.noButtonComponent, () -> this.javaReforged$respond(false))
            ),
            () -> this.javaReforged$respond(false),
            () -> this.yesButton != null && this.noButton != null && this.yesButton.active && this.noButton.active,
            gamepad
        )).show();
    }

    @Unique
    private boolean javaReforged$usesSystemConfirmation() {
        Object self = this;
        return self.getClass() == ConfirmScreen.class
            || self instanceof DeathScreen.TitleConfirmScreen
            || self instanceof DialogScreen.WarningScreen
            || self.getClass().getName().equals("net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl$PackConfirmScreen");
    }

    @Unique
    private void javaReforged$respond(boolean accepted) {
        if (this.minecraft.gui.screen() == (Object)this) {
            this.callback.accept(accepted);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (!this.javaReforged$managedConfirmation) {
            super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public void removed() {
        this.javaReforged$managedConfirmation = false;
        SystemUiHandle handle = this.javaReforged$confirmation;
        if (handle != null) {
            this.javaReforged$confirmation = null;
            handle.close(SystemUiCloseReason.FORCED);
        }
        super.removed();
    }
}
