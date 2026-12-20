package net.jr.screens.controller;

import com.mojang.blaze3d.platform.InputConstants;
import net.jr.api.client.ui.DslScreen;
import net.jr.api.client.ui.UiScreenFile;
import net.jr.client.input.InputApi;
import net.jr.client.input.binding.GamepadBindingRegistry;
import net.jr.client.input.binding.GamepadInputChord;
import net.jr.client.input.binding.KeyboardMouseInputBindings;
import net.jr.api.client.input.GamepadDigitalInput;
import net.jr.client.ui.navigation.ControllerBindingCaptureHost;
import net.jr.client.ui.dsl.UiDocumentManager;
import net.jr.client.components.widgets.Button;
import net.jr.registry.ModUi;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.InputQuirks;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ControllerBindingsScreen extends OptionsSubScreen implements ControllerBindingCaptureHost, DslScreen {
    private static final Component TITLE = Component.translatable("controls.keybinds.title");
    private static InputMode lastMode = InputMode.KEYBOARD;

    public @Nullable KeyMapping selectedKey;
    private @Nullable KeyMapping selectedControllerKey;
    public long lastKeySelection;
    private List<Map<String, ?>> bindingRows = List.of();
    private @Nullable Button resetButton;
    private boolean dslActive;
    private final InputMode inputMode;

    private InputConstants.Key lastPressedKey = InputConstants.UNKNOWN;
    private InputConstants.Key lastPressedModifier = InputConstants.UNKNOWN;
    private boolean isLastKeyHeldDown;
    private boolean isLastModifierHeldDown;
    private final Set<GamepadDigitalInput> blockedControllerInputs =
        EnumSet.noneOf(GamepadDigitalInput.class);
    private final Set<GamepadDigitalInput> capturedControllerInputs =
        EnumSet.noneOf(GamepadDigitalInput.class);

    public ControllerBindingsScreen(Screen lastScreen, Options options) {
        this(lastScreen, options, lastMode);
    }

    public ControllerBindingsScreen(Screen lastScreen, Options options, InputMode inputMode) {
        super(lastScreen, options, TITLE);
        this.inputMode = inputMode;
        lastMode = inputMode;
    }

    @Override
    public UiScreenFile dslFile() {
        return ModUi.CONTROLLER_BINDINGS_SCN;
    }

    @Override
    protected void init() {
        this.resetButton = null;
        this.dslActive = UiDocumentManager.getInstance().isCompiled(this.dslFile());
        if (!this.dslActive) {
            super.init();
            return;
        }
        GamepadBindingRegistry.get().ensureLoaded(this.minecraft);
        this.refreshBindings();
        this.dslData().exposeCollection("bindings.rows", () -> this.bindingRows);
        this.dslData().exposeText("bindings.input_mode", () -> this.inputMode.translationKey);
        this.dslData().exposeBoolean("bindings.capturing", this::isCapturingControllerBinding);
        this.resetButton = this.bindButton("reset_bindings", this::resetAllBindings);
        if (this.resetButton != null) {
            this.resetButton.setMessage(Component.translatable("controls.resetAll"));
            this.resetButton.setTooltip(Tooltip.create(this.resetButton.getMessage()));
        }
        Button modeButton = this.bindButton("input_mode", () -> this.minecraft.gui.setScreen(
            new ControllerBindingsScreen(this.lastScreen, this.options,
                this.isGamepadMode() ? InputMode.KEYBOARD : InputMode.GAMEPAD)));
        if (modeButton != null) {
            modeButton.setMessage(this.inputMode.label());
        }
        Button doneButton = this.bindButton("done", this::onClose);
        if (doneButton != null) doneButton.setMessage(Component.translatable("gui.done"));
        this.updateResetButton();
    }

    private @Nullable Button bindButton(String id, Runnable action) {
        var node = this.dsl(id);
        return node.isPresent() ? new Button(node).onPress(button -> action.run()) : null;
    }

    @Override
    protected void addOptions() {
    }

    private void resetAllBindings() {
        if (this.isGamepadMode()) {
            GamepadBindingRegistry.get().resetAllToDefaults();
        } else {
            for (KeyMapping keyMapping : this.options.keyMappings) keyMapping.setToDefault();
        }
        this.refreshBindings();
    }

    void resetBinding(KeyMapping mapping) {
        if (this.isGamepadMode()) {
            GamepadBindingRegistry.get().resetBindingToDefault(mapping);
        } else {
            mapping.setToDefault();
            mapping.setKey(mapping.getDefaultKey());
        }
        this.refreshBindings();
    }

    private void refreshBindings() {
        if (!this.isGamepadMode()) KeyMapping.resetMapping();
        this.bindingRows = ControllerBindingsData.rows(this, this.options);
        this.updateResetButton();
    }

    private void updateResetButton() {
        if (this.resetButton != null) {
            this.resetButton.setActive(this.isGamepadMode()
                ? GamepadBindingRegistry.get().hasAnyCustomBindings() : this.hasKeyboardOverrides());
        }
    }

    @Override
    protected void repositionElements() {
        if (this.dslActive) {
            this.rebuildWidgets();
            return;
        }
        super.repositionElements();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!isGamepadMode() && selectedKey != null) {
            assignSelectedKeyboardMouseKey(KeyboardMouseInputBindings.mouseButton(event.button()));
            return true;
        }
        if (isGamepadMode() && selectedControllerKey != null) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!isGamepadMode() && selectedKey != null && scrollY != 0.0D) {
            assignSelectedKeyboardMouseKey(KeyboardMouseInputBindings.mouseScroll(scrollY));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        int scanCode = event.scancode();
        if (!isGamepadMode() && selectedKey != null) {
            InputConstants.Key key = InputConstants.getKey(event);
            if (lastPressedModifier == InputConstants.UNKNOWN && KeyModifier.isKeyCodeModifier(key)) {
                lastPressedModifier = key;
                isLastModifierHeldDown = true;
            } else {
                lastPressedKey = key;
                isLastKeyHeldDown = true;
            }
            return true;
        }

        if (isGamepadMode() && selectedControllerKey != null) {
            if (event.isEscape()) {
                cancelControllerSelection();
                this.refreshBindings();
                return true;
            }
            if (keyCode == 259 || keyCode == 261) {
                GamepadBindingRegistry.get().setBinding(selectedControllerKey, (GamepadInputChord) null);
                cancelControllerSelection();
                this.refreshBindings();
            }
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        int keyCode = event.key();
        int scanCode = event.scancode();
        if (!isGamepadMode() && selectedKey != null && (!InputQuirks.ON_OSX || scanCode != 63)) {
            if (event.isEscape()) {
                selectedKey.setKeyModifierAndCode(KeyModifier.NONE, InputConstants.UNKNOWN);
                selectedKey.setKey(InputConstants.UNKNOWN);
                resetKeyboardSelectionState();
                this.refreshBindings();
            } else {
                InputConstants.Key key = InputConstants.getKey(event);
                if (lastPressedKey.equals(key)) {
                    isLastKeyHeldDown = false;
                } else if (lastPressedModifier.equals(key)) {
                    isLastModifierHeldDown = false;
                }

                if (!isLastKeyHeldDown && !isLastModifierHeldDown) {
                    assignSelectedKeyboardMouseKey(
                        !lastPressedKey.equals(InputConstants.UNKNOWN) ? lastPressedKey : lastPressedModifier
                    );
                } else {
                    return true;
                }
            }
            return true;
        }
        return super.keyReleased(event);
    }

    @Override
    public void tick() {
        super.tick();
        if (!isGamepadMode() || selectedControllerKey == null || !InputApi.isGamepadConnected()) {
            return;
        }

        GamepadBindingRegistry registry = GamepadBindingRegistry.get();
        Set<GamepadDigitalInput> pressedInputs = EnumSet.noneOf(GamepadDigitalInput.class);
        pressedInputs.addAll(registry.currentlyPressedInputs());
        if (!capturedControllerInputs.isEmpty() && pressedInputs.isEmpty()) {
            registry.setBinding(
                selectedControllerKey,
                GamepadInputChord.of(new ArrayList<>(capturedControllerInputs))
            );
            cancelControllerSelection();
            this.refreshBindings();
            return;
        }

        for (GamepadDigitalInput input : GamepadDigitalInput.values()) {
            if (!pressedInputs.contains(input)) {
                blockedControllerInputs.remove(input);
            } else if (!blockedControllerInputs.contains(input)) {
                capturedControllerInputs.add(input);
            }
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (this.dslActive) this.extractDslBackground(graphics, mouseX, mouseY, partialTick);
        else super.extractBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (this.dslActive) {
            this.extractDslContent(graphics, mouseX, mouseY, partialTick);
            this.extractDslForeground(graphics, mouseX, mouseY, partialTick);
            return;
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void removed() {
        super.removed();
        GamepadBindingRegistry.get().save();
    }

    public boolean isGamepadMode() {
        return inputMode == InputMode.GAMEPAD;
    }

    public void beginKeyboardSelection(KeyMapping keyMapping) {
        selectedControllerKey = null;
        selectedKey = keyMapping;
        this.refreshBindings();
    }

    public void beginGamepadSelection(KeyMapping keyMapping) {
        selectedKey = null;
        selectedControllerKey = keyMapping;
        blockedControllerInputs.clear();
        capturedControllerInputs.clear();
        blockedControllerInputs.addAll(GamepadBindingRegistry.get().currentlyPressedInputs());
        this.refreshBindings();
    }

    @Nullable
    KeyMapping getSelectedControllerKey() {
        return selectedControllerKey;
    }

    @Override
    public boolean isCapturingControllerBinding() {
        return selectedControllerKey != null;
    }

    private void cancelControllerSelection() {
        selectedControllerKey = null;
        blockedControllerInputs.clear();
        capturedControllerInputs.clear();
    }

    private void assignSelectedKeyboardMouseKey(InputConstants.Key key) {
        if (selectedKey == null) {
            return;
        }

        KeyModifier modifier = KeyModifier.getKeyModifier(lastPressedModifier);
        if (key.equals(lastPressedModifier)) {
            modifier = KeyModifier.NONE;
        }
        selectedKey.setKeyModifierAndCode(modifier, key);
        selectedKey.setKey(key);
        resetKeyboardSelectionState();
        this.refreshBindings();
    }

    private void resetKeyboardSelectionState() {
        selectedKey = null;
        lastKeySelection = Util.getMillis();
        lastPressedKey = InputConstants.UNKNOWN;
        lastPressedModifier = InputConstants.UNKNOWN;
        isLastKeyHeldDown = false;
        isLastModifierHeldDown = false;
    }

    private boolean hasKeyboardOverrides() {
        for (KeyMapping keyMapping : options.keyMappings) {
            if (!keyMapping.isDefault()) {
                return true;
            }
        }
        return false;
    }

    public enum InputMode {
        KEYBOARD("controls.java_reforged.mode.keyboard"),
        GAMEPAD("controls.java_reforged.mode.gamepad");

        private final String translationKey;

        InputMode(String translationKey) {
            this.translationKey = translationKey;
        }

        public Component label() {
            return Component.translatable(translationKey);
        }
    }

}
