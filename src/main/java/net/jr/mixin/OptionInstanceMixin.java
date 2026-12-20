package net.jr.mixin;

import net.jr.client.ui.options.OptionWidgetBinding;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(OptionInstance.class)
public abstract class OptionInstanceMixin<T> {
    @Shadow @Final
    private OptionInstance.TooltipSupplier<T> tooltip;

    @Inject(
        method = "createButton(Lnet/minecraft/client/Options;IIILnet/minecraft/client/OptionInstance$ValueUpdateListener;)Lnet/minecraft/client/gui/components/AbstractWidget;",
        at = @At("HEAD"),
        cancellable = true
    )
    private void javaReforged$createDslOption(
        Options options, int x, int y, int width, OptionInstance.ValueUpdateListener<? super T> listener,
        CallbackInfoReturnable<AbstractWidget> callback
    ) {
        @SuppressWarnings("unchecked")
        OptionInstance<T> option = (OptionInstance<T>)(Object)this;
        AbstractWidget widget = OptionWidgetBinding.createIfBound(option, this.tooltip, listener);
        if (widget != null) callback.setReturnValue(widget);
    }
}
