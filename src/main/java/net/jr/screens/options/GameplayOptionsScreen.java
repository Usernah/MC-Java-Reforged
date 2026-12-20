package net.jr.screens.options;

import net.jr.api.client.ui.UiScreenFile;
import net.jr.client.runtime.options.OptionsStateResolver;
import net.jr.client.runtime.state.OptionsState;
import net.jr.registry.ModUi;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class GameplayOptionsScreen extends DslOptionsScreen {
    private static final Component TITLE = Component.translatable("options.java_reforged.gameplay");

    public GameplayOptionsScreen(Screen lastScreen, Options options) {
        super(lastScreen, options, TITLE);
    }

    @Override
    public UiScreenFile dslFile() {
        return ModUi.GAMEPLAY_OPTIONS_SCN;
    }

    @Override
    protected void populateOptions() {
        OptionsState state = OptionsStateResolver.current();
        this.addOption("fov", state.fov());
        this.addOption("crafting_mode", state.craftingMode());
        this.addOption("flight_mode", state.flightMode());
        this.addOption("elytra_camera_roll", state.elytraCameraRoll());
        this.addOption("construction_mode", state.constructionMode());
        this.addOption("auto_jump", state.autoJump());
        this.addOption("main_hand", state.mainHand());
        this.addOption("operator_items_tab", state.operatorItemsTab());
    }
}
