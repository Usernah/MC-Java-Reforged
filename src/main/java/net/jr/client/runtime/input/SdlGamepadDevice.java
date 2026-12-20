package net.jr.client.runtime.input;

import javax.annotation.Nullable;

import net.jr.api.client.input.*;
import net.jr.client.input.gamepad.GamepadInput;
import net.jr.client.input.gamepad.GamepadProfileResolver;
import net.jr.client.input.sdl.SdlGamepad;
import net.jr.client.runtime.ClientRuntime;
import net.jr.client.runtime.state.TouchpadMode;


final class SdlGamepadDevice implements IGamepad, ReconnectableGamepad {
    private final IGamepadHaptics haptics = new SdlHaptics();

    private volatile long deviceId;
    private final IGamepadInput input = new SdlInput();
    private final IGamepadProfile profile = new SdlProfile();
    private final IGamepadLights lights = new SdlLights();


    SdlGamepadDevice(long deviceId) {
        this.deviceId = deviceId;

    }

    void useEndpoint(long deviceId) {
        this.deviceId = deviceId;
    }

    long deviceId() {
        return this.deviceId;
    }

    String serial() {
        return SdlGamepad.serial(this.deviceId);
    }

    String path() {
        return SdlGamepad.path(this.deviceId);
    }

    @Nullable
    @Override
    public PhysicalGamepadIdentity physicalIdentity() {
        GamepadIdentity identity = this.identity();
        return identity == null ? null
            : new PhysicalGamepadIdentity(identity.key(), this.serial(), this.path());
    }

    @Override
    public String displayName() {
        GamepadIdentity identity = this.identity();
        return identity == null ? "Gamepad" : identity.displayName();
    }

    @Override
    public boolean connected() {
        return SdlGamepad.isConnected(this.deviceId);
    }

    @Nullable
    @Override
    public GamepadIdentity identity() {
        return SdlGamepad.identity(this.deviceId);
    }

    @Override
    public IGamepadInput input() {
        return this.input;
    }

    @Override
    public IGamepadProfile profile() {
        return this.profile;
    }

    private boolean splitTouchpadButtons() {
        var runtime = ClientRuntime.INSTANCE;
        Integer assignedSlot = runtime.input().assignments().assignedSlot(this);
        int slotId = assignedSlot != null ? assignedSlot : InputAssignment.KEYBOARD_MOUSE_SLOT;
        return runtime.slots().slot(slotId).optionsState().touchpadMode().get() == TouchpadMode.TWO_BUTTONS;
    }

    private final class SdlInput implements IGamepadInput {
        @Override
        public boolean pressed(GamepadDigitalInput input) {
            boolean splitTouchpad = switch (input) {
                case TOUCHPAD_BUTTON, TOUCHPAD_LEFT_BUTTON, TOUCHPAD_RIGHT_BUTTON -> splitTouchpadButtons();
                default -> true;
            };
            return SdlGamepad.input(deviceId, input, GamepadInput.DIGITAL_PRESS_THRESHOLD, splitTouchpad);
        }

        @Override
        public float axis(GamepadAxis axis, float deadzone) {
            return SdlGamepad.axis01(deviceId, axis, deadzone);
        }

        @Override
        public float rawAxis(GamepadAxis axis) {
            return SdlGamepad.rawAxis(deviceId, axis);
        }

        @Override
        public boolean calibrationInputActive() {
            return SdlGamepad.calibrationInputActive(deviceId);
        }
    }
    public class SdlHaptics implements IGamepadHaptics {

        @Override
        public boolean supported() {
            return SdlGamepad.supportsRumble(
                    SdlGamepadDevice.this.deviceId
            );
        }

        @Override
        public boolean rumble(
                float lowFrequency, float highFrequency, int durationMs
        ) {
            return SdlGamepad.rumble(
                    SdlGamepadDevice.this.deviceId,
                    lowFrequency,
                    highFrequency,
                    durationMs
            );
        }

        @Override
        public boolean rumbleTriggers(
                float left, float right, int durationMs
        ) {
            return SdlGamepad.rumbleTriggers(
                    SdlGamepadDevice.this.deviceId,
                    left,
                    right,
                    durationMs
            );
        }
    }
    private final class SdlLights implements IGamepadLights {

        @Override
        public boolean supported() {
            return SdlGamepad.supportsRgbLed(
                    SdlGamepadDevice.this.deviceId
            );
        }

        @Override
        public boolean setColor(int rgb) {
            return SdlGamepad.setLedColor(
                    SdlGamepadDevice.this.deviceId,
                    rgb
            );
        }

        @Override
        public boolean supportsPlayerLeds() {
            return SdlGamepad.supportsPlayerLeds(
                    SdlGamepadDevice.this.deviceId
            );
        }

        @Override
        public boolean setPlayerIndex(int index) {
            return SdlGamepad.setPlayerIndex(
                    SdlGamepadDevice.this.deviceId, index
            );
        }
    }


    private final class SdlProfile implements IGamepadProfile {
        @Override
        public ControllerGlyphSet glyphs() {
            return GamepadProfileResolver.glyphs(identity());
        }

        @Override
        public IGamepadHaptics haptics() {
            return SdlGamepadDevice.this.haptics;
        }

        @Override
        public IGamepadLights lights() {
            return SdlGamepadDevice.this.lights;
        }
    }
}
