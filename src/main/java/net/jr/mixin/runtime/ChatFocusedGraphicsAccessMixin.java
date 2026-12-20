package net.jr.mixin.runtime;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.jr.client.runtime.ui.ChatRouter;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(targets = "net.minecraft.client.gui.components.ChatComponent$DrawingFocusedGraphicsAccess")
public abstract class ChatFocusedGraphicsAccessMixin {
    @WrapOperation(
        method = "handleMessage",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/ActiveTextCollector;accept(Lnet/minecraft/client/gui/TextAlignment;IILnet/minecraft/client/gui/ActiveTextCollector$Parameters;Lnet/minecraft/util/FormattedCharSequence;)V"
        )
    )
    private void javaReforged$scaleMessage(ActiveTextCollector collector, TextAlignment alignment, int x, int y,
                                         ActiveTextCollector.Parameters parameters, FormattedCharSequence message, Operation<Void> original) {
        original.call(collector, alignment, 0, 0, ChatRouter.style().textParameters(parameters, x, y), message);
    }

    @ModifyVariable(
        method = "handleTag",
        at = @At("HEAD"),
        argsOnly = true,
        ordinal = 2
    )
    private int javaReforged$setMessageTagWidth(int right, int left) {
        return left + ChatRouter.style().indicatorWidth();
    }

    @ModifyVariable(method = "handleTagIcon", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int javaReforged$positionIconAfterScaledText(int left) {
        var style = ChatRouter.style();
        return Math.round((left - 4) * style.textScale()) + 8 + style.textXOffset();
    }

    @ModifyVariable(method = "handleTagIcon", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int javaReforged$alignIconWithScaledText(int bottom) {
        return bottom + ChatRouter.style().scaledTextHeight(9) - 9;
    }
}
