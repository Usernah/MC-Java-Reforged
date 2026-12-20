package net.jr.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.jr.client.sound.action.WidgetSoundRouter;
import net.jr.client.ui.navigation.UiInputModeController;
import net.jr.client.ui.render.composition.GuiCompositionScope;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.WidgetTooltipHolder;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractWidget.class)
public abstract class AbstractWidgetMixin {
    @WrapOperation(
            method = "extractTooltipForNextRenderPass",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/WidgetTooltipHolder;refreshTooltipForNextRenderPass(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIZZLnet/minecraft/client/gui/navigation/ScreenRectangle;)V"
            )
    )
    private void javaReforged$showFocusedTooltip(
            WidgetTooltipHolder holder, GuiGraphicsExtractor graphics, int mouseX, int mouseY,
            boolean hovered, boolean focused, ScreenRectangle bounds, Operation<Void> original
    ) {
        boolean tooltipActive = GuiCompositionScope.isExtractingScreenFramebuffer()
                && UiInputModeController.isFocusNavigationActive() ? focused : hovered;
        original.call(holder, graphics, mouseX, mouseY, tooltipActive, focused, bounds);
    }

    @Inject(method = "playDownSound", at = @At("HEAD"), cancellable = true)
    private void javaReforged$replaceVanillaClickSound(SoundManager soundManager, CallbackInfo ci) {
        WidgetSoundRouter.playDownSound((AbstractWidget) (Object) this, soundManager);
        ci.cancel();
    }
}
