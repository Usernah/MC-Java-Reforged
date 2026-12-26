package net.jr.screens.controller;

import net.jr.client.components.widgets.TogleElement;
import net.jr.client.input.binding.GamepadBindingRegistry;
import net.jr.client.runtime.options.OptionsStateResolver;
import net.jr.client.runtime.state.OptionsState;
import net.jr.api.client.ui.UiScreenFile;
import net.jr.registry.ModUi;
import net.jr.screens.options.DslOptionsScreen;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class ControllerSettingsScreen extends DslOptionsScreen {
    private static final Component TITLE = Component.translatable(
            "controls.java_reforged.controller_options.title"
    );

    public ControllerSettingsScreen(Screen lastScreen, Options options) {
        super(lastScreen, options, TITLE);
    }

    @Override
    public UiScreenFile dslFile() {
        return ModUi.CONTROLLER_OPTIONS_SCN;
    }

    @Override
    protected void populateOptions() {
        OptionsState state = OptionsStateResolver.current();
        this.addOption("cursor_sensitivity", state.controllerCursorSensitivity());
        this.addOption("camera_sensitivity", state.controllerCameraSensitivity());
        this.addOption("spyglass_sensitivity", state.controllerSpyglassSensitivity());
        this.addOption("touchpad_mode", state.touchpadMode());
        GamepadBindingRegistry.get().ensureLoaded(this.minecraft);
        this.addOption("nintendo_layout", state.nintendoLayout());
        this.addOption("vibration", state.controllerVibration());
        this.addOption("invert_movement_y", state.invertControllerMovementY());
        this.addOption("invert_camera_x", state.invertControllerCameraX());
        this.addOption("invert_camera_y", state.invertControllerCameraY());
        this.updateLayoutAvailability();
    }

    @Override
    public void tick() {
        super.tick();
        this.updateLayoutAvailability();
    }

    private void updateLayoutAvailability() {
        boolean available = GamepadBindingRegistry.get().canUseNintendoLayout();
        var widget = this.optionWidget("nintendo_layout", OptionsStateResolver.current().nintendoLayout());
        if (widget instanceof TogleElement toggle) {
            if (toggle.isActive() != available) toggle.setActive(available);
            if (!available) toggle.setChecked(false);
        } else if (widget != null) {
            widget.active = available;
        }
    }
}
