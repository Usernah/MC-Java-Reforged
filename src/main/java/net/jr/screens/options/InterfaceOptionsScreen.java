package net.jr.screens.options;

import net.jr.api.client.local.Client;
import net.jr.api.client.ui.UiScreenFile;
import net.jr.client.components.widgets.JavaBaseWidget;
import net.jr.client.runtime.options.OptionsStateResolver;
import net.jr.client.runtime.state.OptionsState;
import net.jr.client.ui.presentation.SplitOrientationOption;
import net.jr.registry.ModUi;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class InterfaceOptionsScreen extends DslOptionsScreen {
    private static final Component TITLE = Component.translatable("options.java_reforged.interface");
    public InterfaceOptionsScreen(Screen lastScreen, Options options) {
        super(lastScreen, options, TITLE);
    }

    @Override
    public UiScreenFile dslFile() {
        return ModUi.INTERFACE_OPTIONS_SCN;
    }

    @Override
    protected void populateOptions() {
        OptionsState state = OptionsStateResolver.current();
        boolean primary = Client.current().isPrimary();
        if (primary) {
            this.addOption("hud_scale", state.bottomHudScale());
        }
        this.addOption("split_hud_scale", state.splitBottomHudScale());
        this.addOption("gui_scale", state.guiScale());
        if (primary) {
            this.addOption("interface_mode", state.interfaceMode());
            this.addOption("split_orientation", SplitOrientationOption.INSTANCE);
            this.addOption("safe_zone", state.safeZone());
            this.addOption("player_name_hud", state.showPlayerNameHud());
        }
        this.addOption("player_model_hud", state.showPlayerModelHud());
        this.addOption("coordinates", state.showCoordinates());
        this.addOption("hud_opacity", state.hudOpacity());
        this.addOption("control_hints", state.showControlHints());
        this.addOption("locator_bar", state.showLocatorBar());
        if (primary) {
            this.addOption("world_player_names", state.showWorldPlayerNames());
        }
        this.addOption("attack_indicator", state.attackIndicator());
        if (primary) {
            this.addOption("autosave_indicator", this.options.showAutosaveIndicator());
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!Client.current().isPrimary()) {
            return;
        }
        var widget = this.optionWidget("interface_mode", OptionsStateResolver.current().interfaceMode());
        if (widget != null && widget.active) {
            if (widget instanceof JavaBaseWidget dslWidget) {
                dslWidget.setActive(false);
            } else {
                widget.active = false;
            }
        }
    }
}
