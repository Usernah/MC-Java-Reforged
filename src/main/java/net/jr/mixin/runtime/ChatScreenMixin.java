package net.jr.mixin.runtime;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.jr.api.client.ui.DslScreen;
import net.jr.api.client.ui.UiScreenFile;
import net.jr.client.runtime.ui.ChatRouter;
import net.jr.client.runtime.ui.ChatScreenLayout;
import net.jr.client.runtime.viewport.ViewportGuiDimensions;
import net.jr.client.ui.dsl.UiDataContext;
import net.jr.client.ui.dsl.UiDocumentManager;
import net.jr.client.ui.screen.DslScreenBridge;
import net.jr.experimental_features.gamepad_keyboard.GamepadKeyboardScreen;
import net.jr.registry.ModUi;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.InBedChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin extends Screen implements DslScreen, ChatScreenLayout, GamepadKeyboardScreen {
    @Shadow protected EditBox input;
    @Shadow protected boolean isDraft;
    @Shadow private CommandSuggestions commandSuggestions;
    @Shadow private ChatComponent.DisplayMode displayMode;

    @Unique private boolean javaReforged$usesDsl;
    @Unique private float javaReforged$inputScale = 1.0F;
    @Unique private int javaReforged$historyBottomMargin = 40;
    @Unique private int javaReforged$historyHeight = 180;

    protected ChatScreenMixin(Component title) {
        super(title);
    }

    @Override
    public UiScreenFile dslFile() {
        return ModUi.CHAT_SCN;
    }

    @Inject(method = "init", at = @At("HEAD"))
    private void javaReforged$prepareDsl(CallbackInfo ci) {
        this.javaReforged$usesDsl = UiDocumentManager.getInstance().getCompiled(this.dslFile())
            .map(document -> document.canvases().containsKey("chat_input"))
            .orElse(false);
        this.javaReforged$inputScale = 1.0F;
        if (!this.javaReforged$usesDsl) return;

        UiDataContext data = this.dslData();
        data.exposeText("chat.title", this.title::getString);
        data.exposeText("chat.input_text", () -> this.input == null ? "" : this.input.getValue());
        data.exposeBoolean("chat.input_empty", () -> this.input == null || this.input.getValue().isEmpty());
        data.exposeBoolean("chat.is_draft", () -> this.isDraft);
        data.exposeBoolean("chat.in_bed", () -> (Object)this instanceof InBedChatScreen);
        data.exposeBoolean("chat.restricted", () -> this.displayMode.showRestrictedPrompt);
        data.exposeNumber("chat.input_background_color", () -> ChatRouter.backgroundColor(
            this.minecraft.options.getBackgroundColor(Integer.MIN_VALUE)));
    }

    @Redirect(
        method = "init",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/ChatScreen;addRenderableWidget(Lnet/minecraft/client/gui/components/events/GuiEventListener;)Lnet/minecraft/client/gui/components/events/GuiEventListener;")
    )
    private GuiEventListener javaReforged$registerInput(ChatScreen screen, GuiEventListener widget) {
        EditBox editBox = (EditBox)widget;
        return this.javaReforged$usesDsl ? this.addWidget(editBox) : this.addRenderableWidget(editBox);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void javaReforged$layoutInput(CallbackInfo ci) {
        if (!this.javaReforged$usesDsl) return;
        // Screen initialization can occur outside the composition framebuffer.
        try (var ignored = ViewportGuiDimensions.useLayout(this.width, this.height)) {
            var document = this.dslContext().compiledDocument();
            UiDataContext data = this.dslData();
            float scale = ((Number)document.property("input_scale", data)).floatValue();
            this.javaReforged$inputScale = Float.isFinite(scale) && scale > 0.0F ? scale : 1.0F;
            this.javaReforged$historyBottomMargin = ((Number)document.property("history_bottom_margin", data)).intValue();
            this.javaReforged$historyHeight = Math.max(1, ((Number)document.property("history_height", data)).intValue());
            this.input.setTextColor(((Number)document.property("input_color", data)).intValue());
            this.input.setTextShadow(Boolean.TRUE.equals(document.property("input_shadow", data)));
            int x = Math.round(this.javaReforged$inputBounds("resolved_x") / this.javaReforged$inputScale);
            int y = Math.round(this.javaReforged$inputBounds("resolved_y") / this.javaReforged$inputScale);
            int w = Math.max(1, (int)Math.floor(this.javaReforged$inputBounds("w") / this.javaReforged$inputScale));
            int h = Math.max(1, (int)Math.floor(this.javaReforged$inputBounds("h") / this.javaReforged$inputScale));
            this.input.setRectangle(w, h, x, y);
            this.input.setCursorPosition(this.input.getCursorPosition());
            this.commandSuggestions.updateCommandInfo();
        }
    }

    @Unique
    private float javaReforged$inputBounds(String property) {
        return ((Number)this.dslData().resolveElement("chat_input", property)).floatValue();
    }

    @Override
    public int chatHistoryBottomMargin(int fallback) {
        return this.javaReforged$usesDsl ? this.javaReforged$historyBottomMargin : fallback;
    }

    @Override
    public int chatHistoryHeight(int fallback, double chatScale) {
        if (!this.javaReforged$usesDsl || !Double.isFinite(chatScale) || chatScale <= 0.0) return fallback;
        return Math.max(1, (int)Math.floor(this.javaReforged$historyHeight * (fallback / (double)ChatComponent.getHeight(1.0)) / chatScale));
    }

    @Inject(method = "extractBackground", at = @At("HEAD"))
    private void javaReforged$extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (this.javaReforged$usesDsl) this.extractDslBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void javaReforged$extractChatScreen(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (!this.javaReforged$usesDsl) return;
        this.extractDslContent(graphics, mouseX, mouseY, partialTick);
        this.minecraft.gui.hud.getChat().extractRenderState(graphics, this.font,
            this.minecraft.gui.hud.getGuiTicks(), mouseX, mouseY, this.displayMode, this.minecraft.hasShiftDown());
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        graphics.pose().pushMatrix();
        try {
            graphics.pose().scale(this.javaReforged$inputScale, this.javaReforged$inputScale);
            int inputMouseX = (int)Math.floor(mouseX / this.javaReforged$inputScale);
            int inputMouseY = (int)Math.floor(mouseY / this.javaReforged$inputScale);
            this.input.extractRenderState(graphics, inputMouseX, inputMouseY, partialTick);
            this.commandSuggestions.extractRenderState(graphics, inputMouseX, inputMouseY);
        } finally {
            graphics.pose().popMatrix();
        }
        this.extractDslForeground(graphics, mouseX, mouseY, partialTick);
        ci.cancel();
    }

    @ModifyExpressionValue(
        method = "mouseClicked",
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;getGuiScaledHeight()I")
    )
    private int javaReforged$useChatCanvasHeight(int vanillaHeight) {
        return this.height;
    }

    @ModifyArg(
        method = "mouseClicked",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/CommandSuggestions;mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;)Z"),
        index = 0
    )
    private MouseButtonEvent javaReforged$scaleSuggestionClick(MouseButtonEvent event) {
        return this.javaReforged$usesDsl ? this.javaReforged$inputEvent(event) : event;
    }

    @Inject(
        method = "mouseClicked",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z"),
        cancellable = true
    )
    private void javaReforged$clickNativeWidgets(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (!this.javaReforged$usesDsl) return;
        for (GuiEventListener widget : this.children()) {
            MouseButtonEvent widgetEvent = widget == this.input ? this.javaReforged$inputEvent(event) : event;
            if (!widget.isMouseOver(widgetEvent.x(), widgetEvent.y())) continue;
            if (widget.mouseClicked(widgetEvent, doubleClick) && widget.shouldTakeFocusAfterInteraction()) {
                this.setFocused(widget);
                if (event.button() == 0) this.setDragging(true);
            }
            cir.setReturnValue(true);
            return;
        }
        cir.setReturnValue(false);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.javaReforged$usesDsl && this.getFocused() == this.input) {
            return super.mouseDragged(this.javaReforged$inputEvent(event), dx / this.javaReforged$inputScale, dy / this.javaReforged$inputScale);
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.javaReforged$usesDsl && this.getFocused() == this.input) {
            return super.mouseReleased(this.javaReforged$inputEvent(event));
        }
        return super.mouseReleased(event);
    }

    @Unique
    private MouseButtonEvent javaReforged$inputEvent(MouseButtonEvent event) {
        return new MouseButtonEvent(event.x() / this.javaReforged$inputScale, event.y() / this.javaReforged$inputScale, event.buttonInfo());
    }

    @Inject(method = "removed", at = @At("TAIL"))
    private void javaReforged$closeDslChat(CallbackInfo ci) {
        ((DslScreenBridge)(Object)this).javaReforged$closeDslContext();
    }

    @Override
    public boolean gamepadKeyboardActivateFocusedInputOnPrimary() {
        return true;
    }

    @Override
    public boolean gamepadKeyboardSubmit() {
        return ((ChatScreen)(Object)this).keyPressed(new KeyEvent(GLFW.GLFW_KEY_ENTER, 0, 0));
    }

    @Redirect(
        method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;getBackgroundColor(I)I")
    )
    private int javaReforged$drawConfiguredInputBackground(Options options, int color) {
        return ChatRouter.backgroundColor(options.getBackgroundColor(color));
    }
}
