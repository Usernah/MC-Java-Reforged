package net.jr.screens;

import net.jr.api.client.ui.DslScreen;
import net.jr.api.client.ui.UiScreenFile;
import net.jr.registry.ModUi;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public class LoadingMessageScreen extends Screen implements DslScreen {
    private final @Nullable Screen returnScreen;
    private boolean closeWhenGameplayReady;

    public LoadingMessageScreen(Component message) {
        this(message, null);
    }

    public LoadingMessageScreen(Component message, @Nullable Screen returnScreen) {
        super(message);
        this.returnScreen = returnScreen;
    }

    public LoadingMessageScreen closeWhenGameplayReady() {
        this.closeWhenGameplayReady = true;
        return this;
    }

    public boolean closesWhenGameplayReady() {
        return this.closeWhenGameplayReady;
    }

    @Override
    public UiScreenFile dslFile() {
        return ModUi.LOADING_MESSAGE_SCREEN;
    }

    @Override
    protected void init() {
        this.dslData().exposeText("loading.message", this.getTitle()::getString);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.extractPanorama(graphics, partialTick);
        this.extractBlurredBackground(graphics);
        this.extractDslBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.extractDslContent(graphics, mouseX, mouseY, partialTick);
        this.extractDslForeground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return this.returnScreen != null;
    }

    @Override
    public void onClose() {
        if (this.returnScreen != null) {
            this.minecraft.gui.setScreen(this.returnScreen);
        }
    }
}
