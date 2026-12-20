package net.jr.registry;

import net.jr.api.client.ui.IUiRegistryProvider;
import net.jr.api.client.ui.IUiDataRegistryProvider;
import net.jr.api.client.ui.UiDataFile;
import net.jr.api.client.ui.UiDataRegister;
import net.jr.api.client.ui.UiRegister;
import net.jr.api.client.ui.UiContainerFile;
import net.jr.api.client.ui.UiScreenFile;

import static net.jr.Java_reforged.MODID;

public final class ModUi implements IUiRegistryProvider, IUiDataRegistryProvider {
    public static final ModUi INSTANCE = new ModUi();
    public static final UiRegister REGISTRY = UiRegister.create(MODID);
    public static final UiDataRegister DATA_REGISTRY = UiDataRegister.create(MODID);

    public static final UiScreenFile TEST_SCREEN = REGISTRY.registerScreen("test");
    public static final UiScreenFile MESSAGE_SCREEN = REGISTRY.registerScreen("message");
    public static final UiScreenFile ERROR_SCREEN = REGISTRY.registerScreen("error_screen");
    public static final UiScreenFile DEATH_SCN = REGISTRY.registerScreen("death");
    public static final UiScreenFile CHAT_SCN = REGISTRY.registerScreen("chat");
    public static final UiScreenFile LOADING_MESSAGE_SCREEN = REGISTRY.registerScreen("loading_message");
    public static final UiScreenFile TRANSITION_SCREEN = REGISTRY.registerScreen("transition");
    public static final UiScreenFile PAUSE_SCN = REGISTRY.registerScreen("pause");
    public static final UiScreenFile GAME_MENU_SCN = REGISTRY.registerScreen("game_menu");
    public static final UiScreenFile MULTIPLAYER_OPTIONS_SCN = REGISTRY.registerScreen("multiplayer_options");
    public static final UiScreenFile OPTIONS_SCN = REGISTRY.registerScreen("options");
    public static final UiScreenFile SOUND_OPTIONS_SCN = REGISTRY.registerScreen("sound_options");
    public static final UiScreenFile CHAT_OPTIONS_SCN = REGISTRY.registerScreen("chat_options");
    public static final UiScreenFile LANGUAGE_OPTIONS_SCN = REGISTRY.registerScreen("language_options");
    public static final UiScreenFile ACCESSIBILITY_OPTIONS_SCN = REGISTRY.registerScreen("accessibility_options");
    public static final UiScreenFile INTERFACE_OPTIONS_SCN = REGISTRY.registerScreen("interface_options");
    public static final UiScreenFile GAMEPLAY_OPTIONS_SCN = REGISTRY.registerScreen("gameplay_options");
    public static final UiScreenFile GRAPHICS_OPTIONS_SCN = REGISTRY.registerScreen("graphics_options");
    public static final UiScreenFile GRAPHICS_ADVANCED_SCN = REGISTRY.registerScreen("graphics_advanced");
    public static final UiScreenFile CONTROLS_OPTIONS_SCN = REGISTRY.registerScreen("controls_options");
    public static final UiScreenFile MOUSE_OPTIONS_SCN = REGISTRY.registerScreen("mouse_options");
    public static final UiScreenFile CONTROLLER_OPTIONS_SCN = REGISTRY.registerScreen("controller_options");
    public static final UiScreenFile CONTROLLER_BINDINGS_SCN = REGISTRY.registerScreen("controller_bindings");
    public static final UiScreenFile CONTROLLER_CALIBRATION_SCN = REGISTRY.registerScreen("controller_calibration");
    public static final UiScreenFile SKIN_SELECTION_SCN = REGISTRY.registerScreen("skin_selection");
    public static final UiContainerFile GENERIC_27 = REGISTRY.registerContainer("generic_27");
    public static final UiContainerFile GENERIC_54 = REGISTRY.registerContainer("generic_54");
    public static final UiContainerFile CRAFTING_2X2 = REGISTRY.registerContainer("crafting_2x2");
    public static final UiContainerFile CRAFTING_3X3 = REGISTRY.registerContainer("crafting_3x3");
    public static final UiContainerFile CREATIVE_INVENTORY = REGISTRY.registerContainer("creative_inventory");
    public static final UiContainerFile SURIVAL_INVENTORY = REGISTRY.registerContainer("survival_inventory");
    public static final UiContainerFile CLASSIC_INVENTORY = REGISTRY.registerContainer("classic_inventory");
    public static final UiContainerFile CLASSIC_CRAFTING_3X3 = REGISTRY.registerContainer("classic_crafting_3x3");
    public static final UiContainerFile ENCHANTMENT = REGISTRY.registerContainer("enchantment");
    public static final UiContainerFile FURNACE = REGISTRY.registerContainer("furnace");
    public static final UiContainerFile SMOKER = REGISTRY.registerContainer("smoker");
    public static final UiContainerFile BLAST_FURNACE = REGISTRY.registerContainer("blast_furnace");
    public static final UiContainerFile BREWING_STAND = REGISTRY.registerContainer("brewing_stand");
    public static final UiContainerFile GRINDSTONE = REGISTRY.registerContainer("grindstone");
    public static final UiContainerFile ANVIL = REGISTRY.registerContainer("anvil");
    public static final UiContainerFile HORSE_INVENTORY = REGISTRY.registerContainer("horse_inventory");
    public static final UiContainerFile SMITHING = REGISTRY.registerContainer("smithing");
    public static final UiContainerFile BEACON = REGISTRY.registerContainer("beacon");
    public static final UiContainerFile HOPPER = REGISTRY.registerContainer("hopper");
    public static final UiContainerFile DISPENSER = REGISTRY.registerContainer("dispenser");
    public static final UiContainerFile STONECUTTER = REGISTRY.registerContainer("stonecutter");
    public static final UiContainerFile SHULKER = REGISTRY.registerContainer("shulker");
    public static final UiContainerFile CARTOGRAPHY_TABLE = REGISTRY.registerContainer("cartography_table");
    public static final UiContainerFile CRAFTER = REGISTRY.registerContainer("crafter");
    public static final UiContainerFile LOOM = REGISTRY.registerContainer("loom");
    public static final UiContainerFile MERCHANT = REGISTRY.registerContainer("merchant");
    public static final UiDataFile CONTROL_TOOLTIPS_DAT = DATA_REGISTRY.register("control_tooltips");
    public static final UiDataFile TOOLTIP_DAT = DATA_REGISTRY.register("tooltip");
    public static final UiDataFile CURSOR_DAT = DATA_REGISTRY.register("cursor");
    public static final UiDataFile HUD_DAT = DATA_REGISTRY.register("hud");
    public static final UiDataFile CHAT_HUD_DAT = DATA_REGISTRY.register("chat_hud");
    public static final UiDataFile TUTORIAL_TOAST_DAT = DATA_REGISTRY.register("tutorial_toast");
    public static final UiDataFile ADVANCEMENT_TOAST_DAT = DATA_REGISTRY.register("advancement_toast");
    public static final UiDataFile CRAFTING_2X2_DAT = DATA_REGISTRY.register("crafting_2x2");
    public static final UiDataFile CRAFTING_3X3_DAT = DATA_REGISTRY.register("crafting_3x3");
    public static final UiDataFile CREATIVE_INVENTORY_DAT = DATA_REGISTRY.register("creative_inventory");
    public static final UiDataFile SURIVAL_INVENTORY_DAT = DATA_REGISTRY.register("survival_inventory");
    public static final UiDataFile INVENTORY_EFFECTS_DAT = DATA_REGISTRY.register("inventory_effects");
    public static final UiDataFile HORSE_INVENTORY_DAT = DATA_REGISTRY.register("horse_inventory");
    public static final UiDataFile PLAYER_MODEL_HUD_DAT = DATA_REGISTRY.register("player_model_hud");
    public static final UiDataFile COORDINATES_HUD_DAT = DATA_REGISTRY.register("coordinates_hud");
    public static final UiDataFile PLAYER_NAME_HUD_DAT = DATA_REGISTRY.register("player_name_hud");
    public static final UiDataFile ENCHANTMENT_DAT = DATA_REGISTRY.register("enchantment");
    public static final UiDataFile SKIN_SELECTION_DAT = DATA_REGISTRY.register("skin_selection");


    private ModUi() {
    }

    public static void bootstrap() {

    }

    @Override
    public UiRegister getUiRegister() {
        return REGISTRY;
    }

    @Override
    public UiDataRegister getUiDataRegister() {
        return DATA_REGISTRY;
    }
}
