package net.jr.screens.controller;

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
        this.addOption("vibration", state.controllerVibration());
        this.addOption("invert_movement_y", state.invertControllerMovementY());
        this.addOption("invert_camera_x", state.invertControllerCameraX());
        this.addOption("invert_camera_y", state.invertControllerCameraY());
    }
}
