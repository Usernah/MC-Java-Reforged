package net.jr.screens.options;

import com.mojang.blaze3d.platform.InputConstants;
import net.jr.api.client.ui.UiScreenFile;
import net.jr.registry.ModUi;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class MouseOptionsScreen extends DslOptionsScreen {
    MouseOptionsScreen(Screen previous, Options options) {
        super(previous, options, Component.translatable("options.mouse_settings.title"));
    }

    @Override
    public UiScreenFile dslFile() {
        return ModUi.MOUSE_OPTIONS_SCN;
    }

    @Override
    protected void populateOptions() {
        this.addOption("sensitivity", this.options.sensitivity());
        this.addOption("wheel_sensitivity", this.options.mouseWheelSensitivity());
        this.addOption("discrete_scroll", this.options.discreteMouseScroll());
        this.addOption("invert_x", this.options.invertMouseX());
        this.addOption("invert_y", this.options.invertMouseY());
        this.addOption("cursor_changes", this.options.allowCursorChanges());
        if (InputConstants.isRawMouseInputSupported()) {
            this.addOption("raw_input", this.options.rawMouseInput());
        }
    }
}
