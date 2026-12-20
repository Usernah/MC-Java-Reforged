package net.jr.mixin;

import net.jr.client.runtime.render.pass.ToastRenderPass;
import net.jr.client.ui.notifications.AdvancementToastPresentation;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AdvancementToast.class)
abstract class AdvancementToastMixin implements Toast {
    @Shadow @Final private AdvancementHolder advancement;
    @Shadow @Final private ItemStack iconItem;

    @Unique private AdvancementToastPresentation javaReforged$presentation;

    @Unique
    private AdvancementToastPresentation javaReforged$presentation() {
        if (this.javaReforged$presentation == null) {
            this.javaReforged$presentation = new AdvancementToastPresentation(this.advancement.value().display().orElse(null));
        }
        return this.javaReforged$presentation;
    }

    @Override
    public int width() {
        return this.javaReforged$presentation().width();
    }

    @Override
    public int height() {
        return this.javaReforged$presentation().height();
    }

    @Override
    public float yPos(int firstSlotIndex) {
        return firstSlotIndex * SLOT_HEIGHT + this.javaReforged$presentation().topMargin() - ToastRenderPass.topMargin();
    }

    @Override
    public int occcupiedSlotCount() {
        int extraTopMargin = Math.max(0, this.javaReforged$presentation().topMargin() - ToastRenderPass.topMargin());
        // A large toast can occupy the entire vanilla five-slot notification area.
        return Math.min(5, Mth.positiveCeilDiv(this.height() + extraTopMargin, SLOT_HEIGHT));
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void javaReforged$renderConfiguredToast(GuiGraphicsExtractor graphics, Font font, long fullyVisibleForMs, CallbackInfo ci) {
        DisplayInfo display = this.advancement.value().display().orElse(null);
        this.javaReforged$presentation().render(graphics, display, this.iconItem, fullyVisibleForMs);
        ci.cancel();
    }
}
