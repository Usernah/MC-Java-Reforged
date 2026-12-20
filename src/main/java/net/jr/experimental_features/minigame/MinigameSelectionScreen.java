package net.jr.experimental_features.minigame;

import net.jr.experimental_features.minigame.battle.BattleWorldLaunch;
import net.jr.experimental_features.minigame.client.BattleClientState;
import net.jr.experimental_features.minigame.game.GameModeState;
import net.jr.experimental_features.minigame.glide.GlideEditor;
import net.jr.experimental_features.minigame.glide.GlideRaceClient;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

final class MinigameSelectionScreen extends Screen {
    private final @Nullable Screen previous;
    private Component status = Component.empty();

    MinigameSelectionScreen(@Nullable Screen previous) {
        super(Component.literal("Minijuegos"));
        this.previous = previous;
    }

    @Override
    protected void init() {
        int y = this.height / 2 - 46;
        this.button("Battle", y, () -> this.play(GameModeState.BATTLE));
        this.button("Glide", y + 24, () -> this.play(GameModeState.GLIDE));
        if (this.minecraft.getSingleplayerServer() != null) {
            this.button("Editar pista de Glide", y + 48, () -> {
                if (!GlideEditor.openForPrimary()) {
                    this.status = Component.literal("El editor requiere J1 en un mundo local sin una carrera activa");
                }
            });
        }
        if (BattleClientState.isBattle() || GlideRaceClient.active()) {
            this.button("Terminar minijuego", y + 72, () -> {
                if (MinigameKeyHandler.sendControl(GameModeState.VANILLA, true)) {
                    this.minecraft.gui.setScreen(null);
                }
            });
        }
    }

    private void play(GameModeState mode) {
        if (this.minecraft.getConnection() == null) {
            if (mode == GameModeState.BATTLE) {
                BattleWorldLaunch.launchFromMenu(this);
            } else {
                this.minecraft.gui.setScreen(new GlideWorldSelectionScreen(this));
            }
            return;
        }
        if ((mode == GameModeState.GLIDE && GlideRaceClient.startFromEditor())
            || MinigameKeyHandler.sendControl(mode, false)) {
            this.minecraft.gui.setScreen(null);
        } else {
            this.status = Component.literal("El servidor no ofrece este selector");
        }
    }

    private void button(String label, int y, Runnable action) {
        this.addRenderableWidget(Button.builder(Component.literal(label), button -> action.run())
            .bounds(this.width / 2 - 90, y, 180, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(this.font, this.title, this.width / 2, this.height / 2 - 65, 0xFFFFFFFF);
        graphics.centeredText(this.font, this.status, this.width / 2, this.height / 2 + 53, 0xFFFFFFFF);
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.previous);
    }
}
