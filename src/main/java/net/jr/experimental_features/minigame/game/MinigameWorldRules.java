package net.jr.experimental_features.minigame.game;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.gamerules.GameRuleMap;
import net.minecraft.world.level.gamerules.GameRules;

public final class MinigameWorldRules {
    private MinigameWorldRules() {}

    public static void apply(MinecraftServer server, ServerLevel level, GameModeState mode) {
        var rules = new GameRuleMap.Builder().build();
        rules.set(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0);
        rules.set(GameRules.ADVANCE_WEATHER, false);
        rules.set(GameRules.ADVANCE_TIME, false);
        rules.set(GameRules.SPAWN_MOBS, false);
        rules.set(GameRules.SPAWN_WARDENS, false);
        rules.set(GameRules.SPAWN_PATROLS, false);
        rules.set(GameRules.MOB_GRIEFING, false);
        rules.set(GameRules.BLOCK_DROPS, false);
        if (mode == GameModeState.GLIDE) {
            rules.set(GameRules.KEEP_INVENTORY, true);
            rules.set(GameRules.IMMEDIATE_RESPAWN, false);
        }

        server.setDifficulty(Difficulty.NORMAL, true);
        server.setDifficultyLocked(true);
        level.dimensionType().defaultClock().ifPresent(clock -> server.clockManager().setTotalTicks(clock, 6000L));
        server.setWeatherParameters(0, 0, false, false);
        server.getGameRules().setAll(rules, server);
    }
}
