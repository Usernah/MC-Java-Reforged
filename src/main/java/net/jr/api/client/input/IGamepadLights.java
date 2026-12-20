package net.jr.api.client.input;

public interface IGamepadLights {
    boolean supported();

    boolean setColor(int rgb);

    boolean supportsPlayerLeds();

    boolean setPlayerIndex(int index);
}
