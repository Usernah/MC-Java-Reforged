package net.jr.mixin.runtime;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.jr.client.runtime.ui.ChatRouter;
import net.jr.client.ui.hud.ChatHudStyle;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
    @Shadow public abstract double getScale();

    @Unique
    private int javaReforged$lastViewportWidth = -1;
    @Unique
    private ChatHudStyle javaReforged$lastStyle;

    @WrapOperation(
        method = "addMessageToDisplayQueue",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/chat/GuiMessage;splitLines(Lnet/minecraft/client/gui/Font;I)Ljava/util/List;")
    )
    private List<FormattedCharSequence> javaReforged$useChatTypography(GuiMessage message, Font font, int width, Operation<List<FormattedCharSequence>> original) {
        GuiMessage styled = new GuiMessage(message.addedTime(), ChatRouter.prepareMessage(message.content()),
            message.signature(), message.source(), message.tag());
        // GuiMessage reserves this space for its unscaled tag icon before wrapping.
        int iconSpace = message.tag() != null && message.tag().icon() != null ? message.tag().icon().width + 6 : 0;
        int textWidth = ChatRouter.style().unscaledTextWidth(width - iconSpace);
        return original.call(styled, font, textWidth + iconSpace);
    }

    @ModifyConstant(
        method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
        constant = @Constant(intValue = 40)
    )
    private int javaReforged$setHudChatBottomPadding(int vanillaPadding) {
        return ChatRouter.chatBottomPadding(vanillaPadding);
    }

    @ModifyVariable(
        method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
        at = @At("STORE"),
        name = "entryHeight"
    )
    private int javaReforged$includeBackgroundInChatRowSpacing(int entryHeight) {
        return ChatRouter.style().rowHeight(entryHeight);
    }

    @Inject(method = "getLineHeight", at = @At("RETURN"), cancellable = true)
    private void javaReforged$includeSpacingInPageHeight(CallbackInfoReturnable<Integer> callback) {
        callback.setReturnValue(ChatRouter.style().rowHeight(callback.getReturnValueI()));
    }

    @Inject(method = "getHeight()I", at = @At("RETURN"), cancellable = true)
    private void javaReforged$useChatScreenHeight(CallbackInfoReturnable<Integer> callback) {
        callback.setReturnValue(ChatRouter.chatHistoryHeight(callback.getReturnValueI(), this.getScale()));
    }

    @ModifyVariable(
        method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
        at = @At("STORE"),
        name = "entryBottomToMessageY"
    )
    private int javaReforged$centerTextInChatBackground(int textBottomOffset) {
        ChatHudStyle style = ChatRouter.style();
        return Math.round(textBottomOffset * style.textScale()) + style.textYOffset();
    }

    @ModifyConstant(
        method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
        constant = {@Constant(intValue = 9), @Constant(intValue = 8)}
    )
    private int javaReforged$scaleQueueMessageHeight(int height) {
        return ChatRouter.style().scaledTextHeight(height);
    }

    @ModifyExpressionValue(
        method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;width(Lnet/minecraft/network/chat/FormattedText;)I")
    )
    private int javaReforged$scaleRestrictedMessageWidth(int width) {
        ChatHudStyle style = ChatRouter.style();
        return (int)Math.ceil(width * style.textScale()) + Math.max(0, style.textXOffset() + 4);
    }

    @ModifyArg(
        method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ComponentRenderUtils;clipText(Lnet/minecraft/network/chat/Component;Lnet/minecraft/client/gui/Font;I)Lnet/minecraft/util/FormattedCharSequence;"),
        index = 2
    )
    private int javaReforged$clipRestrictedMessageAtTextScale(int width) {
        return ChatRouter.style().unscaledTextWidth(width);
    }

    @Inject(method = "getWidth()I", at = @At("HEAD"), cancellable = true)
    private void javaReforged$useViewportWidth(CallbackInfoReturnable<Integer> callback) {
        Integer viewportWidth = ChatRouter.viewportChatWidthOrNull(this.getScale());
        if (viewportWidth != null) {
            callback.setReturnValue(viewportWidth);
        }
    }

    @WrapMethod(
        method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V"
    )
    private void javaReforged$extractWithHudStyle(GuiGraphicsExtractor graphics, Font font, int ticks, int mouseX, int mouseY,
                                               ChatComponent.DisplayMode displayMode, boolean changeCursorOnInsertions, Operation<Void> original) {
        ChatRouter.withStyle(() -> {
            this.javaReforged$refreshChatLayout();
            original.call(graphics, font, ticks, mouseX, mouseY, displayMode, changeCursorOnInsertions);
        });
    }

    @WrapMethod(method = "captureClickableText")
    private void javaReforged$captureWithHudStyle(ActiveTextCollector collector, int screenHeight, int ticks,
                                                ChatComponent.DisplayMode displayMode, Operation<Void> original) {
        ChatRouter.withStyle(() -> {
            this.javaReforged$refreshChatLayout();
            original.call(collector, screenHeight, ticks, displayMode);
        });
    }

    @Unique
    private void javaReforged$refreshChatLayout() {
        Integer viewportWidth = ChatRouter.viewportChatWidthOrNull(this.getScale());
        ChatHudStyle style = ChatRouter.style();
        boolean widthChanged = viewportWidth != null && viewportWidth != this.javaReforged$lastViewportWidth;
        if (widthChanged || !style.equals(this.javaReforged$lastStyle)) {
            if (viewportWidth != null) this.javaReforged$lastViewportWidth = viewportWidth;
            this.javaReforged$lastStyle = style;
            ((ChatComponent)(Object)this).rescaleChat();
        }
    }

    @Redirect(
        method = {
            "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",
            "processMessageDeletionQueue()V",
            "deleteMessageOrDelay(Lnet/minecraft/network/chat/MessageSignature;)Lnet/minecraft/client/gui/components/ChatComponent$DelayedMessageDeletion;"
        },
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;getGuiTicks()I")
    )
    private int javaReforged$useLocalChatTimestamp(Hud hud) {
        return ChatRouter.ticks(hud.getGuiTicks());
    }

    @ModifyVariable(
        method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
        at = @At("HEAD"),
        argsOnly = true,
        ordinal = 1
    )
    private int javaReforged$useLocalChatRenderTime(int ticks) {
        return ChatRouter.ticks(ticks);
    }

    @Redirect(
        method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;black(F)I")
    )
    private int javaReforged$drawConfiguredBackground(float alpha) {
        return ChatRouter.backgroundColor(ARGB.black(alpha));
    }

    @Redirect(method = "lambda$extractRenderState$1", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;black(F)I"))
    private static int javaReforged$drawConfiguredMessageBackground(float alpha) {
        return ChatRouter.backgroundColor(ARGB.black(alpha));
    }
}
