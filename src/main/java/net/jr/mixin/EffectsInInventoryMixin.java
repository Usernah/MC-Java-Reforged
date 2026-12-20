package net.jr.mixin;

import net.jr.api.client.ui.FramebufferScreen;
import net.jr.client.ui.container.InventoryEffectsPresentation;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EffectsInInventory;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EffectsInInventory.class)
public abstract class EffectsInInventoryMixin {
    @Shadow @Final private AbstractContainerScreen<?> screen;
    @Shadow private Component getEffectName(MobEffectInstance effect) { throw new AssertionError(); }

    @Inject(method = "canSeeEffects", at = @At("HEAD"), cancellable = true)
    private void javaReforged$canSeeEffects(CallbackInfoReturnable<Boolean> cir) {
        if (this.screen instanceof FramebufferScreen) {
            cir.setReturnValue(InventoryEffectsPresentation.canSeeEffects(this.screen));
        }
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void javaReforged$extractInventoryEffects(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (!(this.screen instanceof FramebufferScreen)) return;
        InventoryEffectsPresentation.extract(this.screen, graphics, mouseX, mouseY, this::getEffectName);
        ci.cancel();
    }
}
