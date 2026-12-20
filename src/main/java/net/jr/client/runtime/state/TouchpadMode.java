package net.jr.client.runtime.state;

import net.minecraft.network.chat.Component;

public enum TouchpadMode {
    SINGLE_BUTTON("single_button"),
    TWO_BUTTONS("two_buttons");

    private final String serializedName;

    TouchpadMode(String serializedName) {
        this.serializedName = serializedName;
    }

    public String serializedName() {
        return this.serializedName;
    }

    public Component caption() {
        return Component.translatable("controls.java_reforged.touchpad_mode." + this.serializedName);
    }

    public static TouchpadMode byName(String name) {
        for (TouchpadMode mode : values()) {
            if (mode.serializedName.equals(name)) {
                return mode;
            }
        }
        return TWO_BUTTONS;
    }
}
