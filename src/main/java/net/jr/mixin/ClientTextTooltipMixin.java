package net.jr.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.jr.client.ui.render.composition.GuiCompositionScope;
import net.jr.client.ui.tooltip.TooltipPresentation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientTextTooltip.class)
public class ClientTextTooltipMixin {
    @Shadow
    @Final
    private FormattedCharSequence text;

    @Inject(method = "getWidth", at = @At("HEAD"), cancellable = true)
    private void javaReforged$scaleWidth(Font font, CallbackInfoReturnable<Integer> callback) {
        if (GuiCompositionScope.isExtractingScreenFramebuffer()) {
            int scale = Math.max(1, TooltipPresentation.data().integer("text_scale"));
            callback.setReturnValue(font.width(this.javaReforged$styledText()) * scale);
        }
    }

    @ModifyReturnValue(method = "getHeight", at = @At("RETURN"))
    private int getHeightForFont(int original, Font font) {
        if (!GuiCompositionScope.isExtractingScreenFramebuffer()) {
            return original;
        }
        var data = TooltipPresentation.data();
        int scale = Math.max(1, data.integer("text_scale"));
        return font.lineHeight * scale + data.integer("line_padding");
    }

    @Inject(method = "extractText", at = @At("HEAD"), cancellable = true)
    private void javaReforged$scaleText(GuiGraphicsExtractor graphics, Font font, int x, int y, CallbackInfo ci) {
        if (GuiCompositionScope.isExtractingScreenFramebuffer()) {
            int scale = Math.max(1, TooltipPresentation.data().integer("text_scale"));
            TooltipPresentation.extractText(graphics, font, this.javaReforged$styledText(), x, y, 0xFFFFFFFF, scale);
            ci.cancel();
        }
    }

    @Unique
    private FormattedCharSequence javaReforged$styledText() {
        var font = TooltipPresentation.font().location().asFontDescription();
        return sink -> this.text.accept((index, style, codePoint) ->
                sink.accept(index, style.withFont(font), codePoint));
    }
}
