package net.jr.experimental_features.minigame.game;


public enum GameModeState {
    VANILLA(0),
    BATTLE(2),
    GLIDE(1);

    private final int minimumPlayers;

    GameModeState(int minimumPlayers) {
        this.minimumPlayers = minimumPlayers;
    }

    public int minimumPlayers() {
        return this.minimumPlayers;
    }

    public boolean isVanilla() {
        return this == VANILLA;
    }

    public boolean isBattle() {
        return this == BATTLE;
    }
}
