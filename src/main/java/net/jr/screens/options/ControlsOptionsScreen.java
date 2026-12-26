package net.jr.screens.options;

import net.jr.api.client.local.Client;
import net.jr.api.client.ui.UiScreenFile;
import net.jr.client.runtime.options.OptionsStateResolver;
import net.jr.client.ui.dsl.UiDocumentManager;
import net.jr.registry.ModUi;
import net.jr.screens.controller.ControllerBindingsScreen;
import net.jr.screens.controller.ControllerCalibrationScreen;
import net.jr.screens.controller.ControllerSettingsScreen;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.MouseSettingsScreen;
import net.minecraft.network.chat.Component;

public final class ControlsOptionsScreen extends DslOptionsScreen {
    public ControlsOptionsScreen(Screen previous, Options options) {
        super(previous, options, Component.translatable("controls.title"));
    }

    @Override
    public UiScreenFile dslFile() {
        return ModUi.CONTROLS_OPTIONS_SCN;
    }

    @Override
    protected void populateOptions() {
        if (this.usesDsl()) {
            this.bindButton("mouse", button -> this.minecraft.gui.setScreen(
                UiDocumentManager.getInstance().isCompiled(ModUi.MOUSE_OPTIONS_SCN)
                    ? new MouseOptionsScreen(this, this.options)
                    : new MouseSettingsScreen(this, this.options)
            ));
            this.bindButton("bindings", button -> this.minecraft.gui.setScreen(new ControllerBindingsScreen(this, this.options)));
            this.bindButton("controller", button -> this.minecraft.gui.setScreen(new ControllerSettingsScreen(this, this.options)));
            if (Client.current().isPrimary()) {
                this.bindButton("calibration", button -> this.minecraft.gui.setScreen(new ControllerCalibrationScreen(this)));
            }
        }

        this.addOption("controller_theme", OptionsStateResolver.current().controllerTheme());
        this.addOption("toggle_crouch", this.options.toggleCrouch());
        this.addOption("toggle_sprint", this.options.toggleSprint());
        this.addOption("toggle_attack", this.options.toggleAttack());
        this.addOption("toggle_use", this.options.toggleUse());
    }
}
