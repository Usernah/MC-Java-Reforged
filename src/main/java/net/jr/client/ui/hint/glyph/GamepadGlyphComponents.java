package net.jr.client.ui.hint.glyph;

import java.util.Objects;
import net.jr.client.input.binding.NintendoLayout;
import net.jr.client.input.binding.GamepadInputChord;
import net.jr.api.client.input.GamepadDigitalInput;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.jr.api.client.render.glyph.Glyphs;
import net.jr.Java_reforged;

public final class GamepadGlyphComponents {
    private static final HintSet CURRENT_HINTS = new HintSet();

    private GamepadGlyphComponents() {
    }

    public static HintSet current() {
        return CURRENT_HINTS;
    }

    public static final class HintSet {
        public ControllerGlyphTheme theme() {
            return GamepadGlyphThemeState.currentTheme();
        }

        public MutableComponent glyph(ControllerGlyph glyph) {
            Objects.requireNonNull(glyph, "glyph");
            if (!theme().supports(glyph)) {
                return Component.empty();
            }
            return Glyphs.component(Java_reforged.MODID, "controls", glyph.name());
        }

        public MutableComponent icon(ControllerGlyph glyph) {
            return glyph(glyph);
        }

        public MutableComponent chord(GamepadInputChord chord) {
            Objects.requireNonNull(chord, "chord");
            MutableComponent message = Component.empty();
            boolean first = true;
            for (GamepadDigitalInput input : chord.inputs()) {
                ControllerGlyph glyph = ControllerGlyph.forInput(input);
                if (!first) {
                    message.append(" + ");
                }
                if (glyph == null || !theme().supports(glyph)) {
                    message.append(input.serializedName());
                } else {
                    message.append(icon(glyph));
                }
                first = false;
            }
            return message;
        }

        public MutableComponent confirm() {
            return glyph(ControllerGlyph.forInput(NintendoLayout.confirm()));
        }

        public MutableComponent buttonDown() {
            return glyph(ControllerGlyph.BUTTON_DOWN);
        }

        public MutableComponent buttonRight() {
            return glyph(ControllerGlyph.BUTTON_RIGHT);
        }

        public MutableComponent buttonLeft() {
            return glyph(ControllerGlyph.BUTTON_LEFT);
        }

        public MutableComponent buttonUp() {
            return glyph(ControllerGlyph.BUTTON_UP);
        }

        public MutableComponent bumperLeft() {
            return glyph(ControllerGlyph.BUMPER_LEFT);
        }

        public MutableComponent bumperRight() {
            return glyph(ControllerGlyph.BUMPER_RIGHT);
        }

        public MutableComponent triggerLeft() {
            return glyph(ControllerGlyph.TRIGGER_LEFT);
        }

        public MutableComponent triggerRight() {
            return glyph(ControllerGlyph.TRIGGER_RIGHT);
        }

        public MutableComponent buttonStart() {
            return glyph(ControllerGlyph.BUTTON_START);
        }

        public MutableComponent buttonSelect() {
            return glyph(ControllerGlyph.BUTTON_SELECT);
        }

        public MutableComponent dpadUp() {
            return glyph(ControllerGlyph.DPAD_UP);
        }

        public MutableComponent dpadDown() {
            return glyph(ControllerGlyph.DPAD_DOWN);
        }

        public MutableComponent dpadLeft() {
            return glyph(ControllerGlyph.DPAD_LEFT);
        }

        public MutableComponent dpadRight() {
            return glyph(ControllerGlyph.DPAD_RIGHT);
        }

        public MutableComponent touchpad() {
            return glyph(ControllerGlyph.TOUCHPAD);
        }

        public MutableComponent touchpadButton() {
            return glyph(ControllerGlyph.TOUCHPAD_BUTTON);
        }

        public MutableComponent touchpadLeftButton() {
            return glyph(ControllerGlyph.TOUCHPAD_LEFT_BUTTON);
        }

        public MutableComponent touchpadRightButton() {
            return glyph(ControllerGlyph.TOUCHPAD_RIGHT_BUTTON);
        }

        public MutableComponent stickLeft() {
            return glyph(ControllerGlyph.STICK_LEFT);
        }

        public MutableComponent stickRight() {
            return glyph(ControllerGlyph.STICK_RIGHT);
        }

        public MutableComponent stickLeftButton() {
            return glyph(ControllerGlyph.STICK_LEFT_BUTTON);
        }

        public MutableComponent stickRightButton() {
            return glyph(ControllerGlyph.STICK_RIGHT_BUTTON);
        }
    }
}
