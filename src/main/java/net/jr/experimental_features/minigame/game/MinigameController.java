package net.jr.experimental_features.minigame.game;

import net.jr.experimental_features.minigame.battle.BattleRuntime;
import net.jr.experimental_features.minigame.glide.GlideRace;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class MinigameController {
    private MinigameController() {}

    public static void control(ServerPlayer player, GameModeState mode, boolean stop) {
        var server = player.level().getServer();
        if (stop) {
            switch (GameModeContext.getCurrentMode()) {
                case BATTLE -> BattleRuntime.stopEngineMinigame(server);
                case GLIDE -> GlideRace.stop(server);
                case VANILLA -> {}
            }
            return;
        }
        if (!GameModeContext.isVanilla()) {
            player.sendOverlayMessage(Component.literal("Ya hay un minijuego activo"));
            return;
        }
        switch (mode) {
            case BATTLE -> BattleRuntime.startEngineMinigame(server, player.level());
            case GLIDE -> GlideRace.startFromWorld(player);
            case VANILLA -> {}
        }
    }
}
