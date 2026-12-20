package net.jr.client.ui.hint.provider;

import net.jr.api.client.input.GamepadDigitalInput;
import net.jr.client.ui.hint.ControlHintContext;
import net.jr.client.ui.hint.model.ControlHintRequest;
import net.jr.client.ui.hint.model.HintPlacement;
import net.jr.client.input.binding.ModKeyBindings;
import net.jr.client.ui.navigation.UiInputBinding;
import net.jr.screens.controller.ControllerBindingsScreen;
import net.jr.screens.GameMenuScreen;
import net.jr.screens.controller.ControllerCalibrationScreen;
import net.jr.screens.options.DslOptionsScreen;
import net.jr.screens.options.GraphicsOptionsScreen;
import net.jr.screens.options.OptionsScreen;
import net.jr.screens.skin.SkinSelectionScreen;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class MenuControlHintProvider implements ControlHintProvider {
    @Override
    public boolean supports(ControlHintContext context) {
        var screen = context.screen();
        if (screen instanceof net.jr.screens.PauseScreen pause) return pause.showsPauseMenu();
        return screen instanceof net.minecraft.client.gui.screens.PauseScreen
            || screen instanceof GameMenuScreen
            || screen instanceof OptionsScreen
            || screen instanceof DslOptionsScreen
            || screen instanceof SkinSelectionScreen
            || screen instanceof ControllerBindingsScreen
            || screen instanceof ControllerCalibrationScreen
            || screen instanceof net.minecraft.client.gui.screens.options.VideoSettingsScreen
            || screen instanceof net.minecraft.client.gui.screens.options.MouseSettingsScreen
            || screen instanceof net.minecraft.client.gui.screens.options.controls.ControlsScreen;
    }

    @Override
    public List<ControlHintRequest> buildHints(ControlHintContext context) {
        var select = new ControlHintRequest(ModKeyBindings.UI_CONFIRM, Component.translatable("controls.java_reforged.hint_select"));
        var back = new ControlHintRequest(ModKeyBindings.UI_BACK, Component.translatable("gui.back"));
        if (context.screen() instanceof ControllerCalibrationScreen calibration) {
            var target = calibration.calibrationTarget();
            return target != null ? List.of(new ControlHintRequest(List.of(UiInputBinding.gamepad(target)),
                Component.translatable("controls.java_reforged.calibration.press"), HintPlacement.RIGHT)) : List.of();
        }
        if (context.isGamepadMode() && context.screen() instanceof GraphicsOptionsScreen graphics && graphics.canSwitchView()) {
            String label = graphics.advanced()
                ? "options.java_reforged.graphics.basic" : "options.java_reforged.graphics.advanced";
            var switchView = new ControlHintRequest(List.of(UiInputBinding.gamepad(GamepadDigitalInput.BUTTON_UP)),
                Component.translatable(label), HintPlacement.RIGHT);
            return List.of(select, switchView, back);
        }
        return List.of(select, back);
    }
}
