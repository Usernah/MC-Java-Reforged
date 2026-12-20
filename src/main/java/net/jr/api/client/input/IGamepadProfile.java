package net.jr.api.client.input;

public interface IGamepadProfile {
    ControllerGlyphSet glyphs();

    IGamepadHaptics haptics();

    IGamepadLights lights();
}
