package net.jr.mixin.runtime;

import net.jr.client.runtime.ui.ChatRouter;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "net.minecraft.client.gui.components.ChatComponent$ClickableTextOnlyGraphicsAccess")
public abstract class ChatClickableGraphicsAccessMixin {
    @Redirect(
        method = "handleMessage",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/ActiveTextCollector;accept(Lnet/minecraft/client/gui/TextAlignment;IILnet/minecraft/util/FormattedCharSequence;)V")
    )
    private void javaReforged$scaleClickableText(ActiveTextCollector collector, TextAlignment alignment, int x, int y,
                                               FormattedCharSequence message) {
        collector.accept(alignment, 0, 0, ChatRouter.style().textParameters(collector.defaultParameters(), x, y), message);
    }
}
