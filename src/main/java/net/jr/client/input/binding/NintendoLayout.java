package net.jr.client.input.binding;

import net.jr.api.client.input.GamepadDigitalInput;

public final class NintendoLayout {
    static final GamepadInputChord CONFIRM = GamepadInputChord.of(GamepadDigitalInput.BUTTON_RIGHT);
    static final GamepadInputChord BACK = GamepadInputChord.of(GamepadDigitalInput.BUTTON_DOWN);

    private NintendoLayout() {
    }

    public static GamepadDigitalInput confirm() {
        return GamepadBindingRegistry.get().usesNintendoLayout()
            ? CONFIRM.inputs().getFirst() : BACK.inputs().getFirst();
    }

    public static GamepadDigitalInput back() {
        return GamepadBindingRegistry.get().usesNintendoLayout()
            ? BACK.inputs().getFirst() : CONFIRM.inputs().getFirst();
    }
}
