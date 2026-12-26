package net.jr.client.ui.hint.glyph;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.jr.api.client.input.InputMode;
import net.jr.client.input.InputApi;
import net.jr.client.runtime.options.OptionsStateResolver;
import net.minecraft.network.chat.Component;

public record GlyphThemeChoice(String id, String label, @Nullable ControllerGlyphTheme controller) {
    public static final GlyphThemeChoice AUTO = new GlyphThemeChoice("auto", "Auto", null);
    public static final List<GlyphThemeChoice> VALUES = choices();

    private static List<GlyphThemeChoice> choices() {
        List<GlyphThemeChoice> choices = new ArrayList<>();
        choices.add(AUTO);
        for (var theme : KeyboardMouseGlyphTheme.values()) {
            choices.add(new GlyphThemeChoice(theme.metricId(), theme.displayName(), null));
        }
        for (var theme : ControllerGlyphTheme.values()) {
            choices.add(new GlyphThemeChoice(theme.metricId(), theme.displayName(), theme));
        }
        return List.copyOf(choices);
    }

    public static GlyphThemeChoice byId(String id) {
        return VALUES.stream().filter(choice -> choice.id.equals(id)).findFirst().orElse(AUTO);
    }

    public static GlyphThemeChoice current() {
        return OptionsStateResolver.current().controllerTheme().get();
    }

    public static InputMode hintMode() {
        GlyphThemeChoice choice = current();
        if (choice == AUTO) return InputApi.mode();
        return choice.controller == null ? InputMode.KEYBOARD_MOUSE : InputMode.GAMEPAD;
    }

    public Component caption() {
        return Component.literal(this.label);
    }
}
