package net.jr.client.input.binding;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.jr.client.input.InputApi;
import net.jr.api.client.input.GamepadDigitalInput;
import net.minecraft.client.KeyMapping;

final class GamepadBindingEvaluator {
    private final Map<String, Boolean> appliedStates = new HashMap<>();
    private final EnumSet<GamepadDigitalInput> suppressedInputs = EnumSet.noneOf(GamepadDigitalInput.class);
    private final List<LatchedChord> latchedChords = new ArrayList<>();

    private boolean nintendoLayout;

    private static void sample(List<BindingSample> samples, KeyMapping mapping, GamepadInputChord chord) {
        boolean physicallyDown = isChordPressed(chord);
        if (physicallyDown) {
            InputApi.markGamepadInput();
        }
        samples.add(new BindingSample(mapping.getName(), mapping, chord, physicallyDown));
    }

    void apply(GamepadBindingRegistry bindings, BindingContext context) {
        boolean nintendo = bindings.usesNintendoLayout();
        if (this.nintendoLayout != nintendo) {
            this.suppressHeldInputs(GamepadDigitalInput.BUTTON_DOWN, GamepadDigitalInput.BUTTON_RIGHT);
            this.nintendoLayout = nintendo;
        }
        Map<String, Boolean> nextStates = new HashMap<>();
        this.suppressedInputs.removeIf(input -> !InputApi.isPressed(input));
        this.updateLatchedChords();
        List<BindingSample> samples = new ArrayList<>();

        if (nintendo && context != BindingContext.GAMEPLAY) {
            sample(samples, ModKeyBindings.UI_CONFIRM, NintendoLayout.CONFIRM);
            sample(samples, ModKeyBindings.UI_BACK, NintendoLayout.BACK);
        }

        for (Map.Entry<String, GamepadInputChord> entry : bindings.bindings().entrySet()) {
            if (nintendo && (entry.getKey().equals(ModKeyBindings.UI_CONFIRM.getName())
                    || entry.getKey().equals(ModKeyBindings.UI_BACK.getName()))) {
                continue;
            }
            KeyMapping keyMapping = bindings.keyMapping(entry.getKey());
            if (keyMapping == null || !bindings.isActive(keyMapping, context)) {
                continue;
            }

            sample(samples, keyMapping, entry.getValue());
        }

        for (BindingSample sample : samples) {
            if (sample.chord().inputs().size() > 1
                && sample.physicallyDown()
                && !isSuppressed(sample.chord())
                && !isShadowedByPressedSuperset(sample, samples)
                && !this.appliedStates.getOrDefault(sample.keyName(), false)
                && this.latchedChords.stream().noneMatch(latched -> latched.overlaps(sample.chord()))) {
                this.latchedChords.add(new LatchedChord(sample.chord()));
            }
        }

        for (BindingSample sample : samples) {
            boolean down = sample.physicallyDown()
                && !isSuppressed(sample.chord())
                && !isSuppressedByLatchedChord(sample.chord())
                && !isShadowedByPressedSuperset(sample, samples);
            boolean previous = this.appliedStates.getOrDefault(sample.keyName(), false);
            if (down && !previous) {
                InputApi.click(sample.keyMapping());
            }
            if (down != previous) {
                InputApi.setPhysicallyDown(sample.keyMapping(), down);
                sample.keyMapping().setDown(down);
            }
            nextStates.put(sample.keyName(), down);
        }

        for (String keyName : this.appliedStates.keySet()) {
            if (!nextStates.containsKey(keyName)) {
                KeyMapping keyMapping = bindings.keyMapping(keyName);
                if (keyMapping != null) {
                    InputApi.setPhysicallyDown(keyMapping, false);
                    keyMapping.setDown(false);
                }
            }
        }

        this.appliedStates.clear();
        this.appliedStates.putAll(nextStates);
    }

    boolean isApplied(KeyMapping keyMapping) {
        return this.appliedStates.getOrDefault(keyMapping.getName(), false);
    }

    void release(GamepadBindingRegistry bindings) {
        for (String keyName : this.appliedStates.keySet()) {
            KeyMapping keyMapping = bindings.keyMapping(keyName);
            if (keyMapping != null) {
                InputApi.setPhysicallyDown(keyMapping, false);
                keyMapping.setDown(false);
            }
        }
        this.appliedStates.clear();
    }

    void reset(GamepadBindingRegistry bindings) {
        for (String keyName : this.appliedStates.keySet()) {
            KeyMapping keyMapping = bindings.keyMapping(keyName);
            if (keyMapping != null) {
                InputApi.release(keyMapping);
            }
        }
        this.appliedStates.clear();
        this.suppressedInputs.clear();
        this.latchedChords.clear();
    }

    void suppressHeldInputs(GamepadDigitalInput... inputs) {
        for (GamepadDigitalInput input : inputs) {
            if (InputApi.isPressed(input)) {
                this.suppressedInputs.add(input);
            }
        }
    }

    List<GamepadDigitalInput> currentlyPressedInputs() {
        List<GamepadDigitalInput> pressed = java.util.Arrays.stream(GamepadDigitalInput.values())
            .filter(InputApi::isPressed)
            .toList();
        if (!pressed.isEmpty()) {
            InputApi.markGamepadInput();
        }
        return pressed;
    }

    private boolean isSuppressed(GamepadInputChord chord) {
        return chord.inputs().stream().anyMatch(this.suppressedInputs::contains);
    }

    private boolean isSuppressedByLatchedChord(GamepadInputChord chord) {
        return this.latchedChords.stream().anyMatch(latched -> latched.suppresses(chord));
    }

    private void updateLatchedChords() {
        Iterator<LatchedChord> iterator = this.latchedChords.iterator();
        while (iterator.hasNext()) {
            LatchedChord latched = iterator.next();
            if (latched.chord.inputs().stream().noneMatch(InputApi::isPressed)) {
                iterator.remove();
            } else if (!isChordPressed(latched.chord)) {
                latched.intact = false;
            }
        }
    }

    private static boolean isChordPressed(GamepadInputChord chord) {
        return chord.inputs().stream().allMatch(InputApi::isPressed);
    }

    private boolean isShadowedByPressedSuperset(BindingSample candidate, List<BindingSample> samples) {
        if (!candidate.physicallyDown()) {
            return false;
        }
        return samples.stream().anyMatch(other -> other.physicallyDown()
            && !this.isSuppressed(other.chord())
            && other.chord().inputs().size() > candidate.chord().inputs().size()
            && other.chord().inputs().containsAll(candidate.chord().inputs()));
    }

    private record BindingSample(
        String keyName,
        KeyMapping keyMapping,
        GamepadInputChord chord,
        boolean physicallyDown
    ) {
    }

    private static final class LatchedChord {
        private final GamepadInputChord chord;
        private boolean intact = true;

        private LatchedChord(GamepadInputChord chord) {
            this.chord = chord;
        }

        private boolean overlaps(GamepadInputChord other) {
            return other.inputs().stream().anyMatch(this.chord.inputs()::contains);
        }

        private boolean suppresses(GamepadInputChord other) {
            return this.overlaps(other) && (!this.intact || !this.chord.equals(other));
        }
    }
}

