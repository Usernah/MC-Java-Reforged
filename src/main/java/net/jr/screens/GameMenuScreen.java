package net.jr.screens;

import net.jr.api.client.local.Client;
import net.jr.api.client.ui.DslScreen;
import net.jr.api.client.ui.UiScreenFile;
import net.jr.client.components.widgets.Button;
import net.jr.registry.ModUi;
import net.jr.screens.options.MultiplayerMenuScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.network.chat.Component;

public final class GameMenuScreen extends Screen implements DslScreen {
    private final Screen lastScreen;

    public GameMenuScreen(Screen lastScreen) {
        super(Component.translatable("menu.java_reforged.game_session"));
        this.lastScreen = lastScreen;
    }

    @Override
    public UiScreenFile dslFile() {
        return ModUi.GAME_MENU_SCN;
    }

    @Override
    protected void init() {
        new Button(this.dsl("advancements")).onPress(button -> this.minecraft.gui.setScreen(
            new AdvancementsScreen(Client.current().player().connection.getAdvancements(), this)));
        new Button(this.dsl("stats")).onPress(button -> this.minecraft.gui.setScreen(
            new StatsScreen(this, Client.current().player().getStats())));
        var multiplayer = new Button(this.dsl("multiplayer")).onPress(button ->
            MultiplayerMenuScreen.open(this.minecraft, this));
        multiplayer.setActive(MultiplayerMenuScreen.canOpen(this.minecraft));
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.lastScreen);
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
        return true;
    }
}
