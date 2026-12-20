package net.jr.screens;

import javax.annotation.Nullable;
import net.jr.api.client.ui.DslScreen;
import net.jr.api.client.ui.UiScreenFile;
import net.jr.registry.ModUi;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;

public final class ErrorScreen extends Screen implements DslScreen {
    @Nullable
    private final Screen previousScreen;
    private final Component reason;
    private boolean restoring;

    public ErrorScreen(Component title, Component reason, @Nullable Screen previousScreen) {
        super(title);
        this.reason = reason;
        this.previousScreen = previousScreen;
    }

    @Override
    public UiScreenFile dslFile() {
        return ModUi.ERROR_SCREEN;
    }

    @Override
    protected void init() {
        this.dslData().exposeText("error.title", () -> this.getTitle().getString());
        this.dslData().exposeText("error.reason", () -> this.reason.getString());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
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
        return false;
    }

    @Override
    public void onClose() {
    }

    public boolean suspends(Screen screen) {
        return screen instanceof AbstractContainerScreen<?> && screen == this.previousScreen;
    }

    public void restorePreviousScreen() {
        Screen target = this.previousScreen;
        if (target instanceof AbstractContainerScreen<?> container
                && (this.minecraft.player == null || this.minecraft.player.containerMenu != container.getMenu())) {
            target = null;
        }
        this.restoring = target != null;
        try {
            this.minecraft.gui.setScreen(target);
        } finally {
            this.restoring = false;
        }
    }

    @Override
    public void removed() {
        super.removed();
        if (!this.restoring && this.previousScreen instanceof AbstractContainerScreen<?> container
                && this.minecraft.player != null && this.minecraft.player.containerMenu == container.getMenu()) {
            container.removed();
        }
    }
}
