package net.jr.client.ui.container.slots;

public enum ItemSlotGroup {
    PLAYER_HOTBAR(9),
    PLAYER_INVENTORY(27),
    PLAYER_ARMOR(4),
    PLAYER_OFFHAND(1),
    PLAYER_CRAFTING_RESULT(1),
    PLAYER_CRAFTING_GRID(4),
    CRAFTING_RESULT(1),
    CRAFTING_GRID_3X3(9),
    STONECUTTER_INPUT(1),
    STONECUTTER_RESULT(1),
    ENCHANTMENT_ITEM(1),
    ENCHANTMENT_LAPIS(1),
    FURNACE_INGREDIENT(1),
    FURNACE_FUEL(1),
    FURNACE_RESULT(1),
    BREWING_POTIONS(3),
    BREWING_INGREDIENT(1),
    BREWING_FUEL(1),
    GRINDSTONE_INPUT(2),
    GRINDSTONE_RESULT(1),
    ANVIL_INPUT(2),
    ANVIL_RESULT(1),
    HORSE_EQUIPMENT(2),
    HORSE_STORAGE(15),
    SMITHING_INPUT(3),
    SMITHING_RESULT(1),
    BEACON_PAYMENT(1),
    CARTOGRAPHY_INPUT(2),
    CARTOGRAPHY_RESULT(1),
    CRAFTER_GRID(9),
    CRAFTER_RESULT(1),
    LOOM_INPUT(3),
    MERCHANT_PAYMENT(2),
    MERCHANT_RESULT(1),

    GENERIC_X5(5),
    GENERIC_X9(9),
    GENERIC_X18(18),
    GENERIC_X27(27),
    GENERIC_X36(36),
    GENERIC_X45(45),
    GENERIC_X54(54);

    private final int count;

    ItemSlotGroup(int count) {
        this.count = count;
    }

    public int count() {
        return count;
    }

    boolean acceptsCount(int size) {
        return this == HORSE_STORAGE ? size <= this.count : size == this.count;
    }
}

