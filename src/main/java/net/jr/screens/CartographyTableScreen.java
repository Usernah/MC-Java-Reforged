package net.jr.screens;

import net.jr.registry.ModUi;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;

public final class CartographyTableScreen extends DslMenuScreen<CartographyTableMenu> {
    public CartographyTableScreen(CartographyTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModUi.CARTOGRAPHY_TABLE, 260, 274);
    }

    @Override
    protected void init() {
        super.init();
        this.dslData().exposeItem("cartography.map", this::map);
        this.dslData().exposeText("cartography.operation", this::operation);
        this.dslData().exposeBoolean("cartography.invalid", this::invalidOperation);
    }

    private ItemStack map() {
        return this.menu.getSlot(CartographyTableMenu.MAP_SLOT).getItem();
    }

    private String operation() {
        var ingredient = this.menu.getSlot(CartographyTableMenu.ADDITIONAL_SLOT).getItem();
        if (ingredient.is(Items.MAP)) return "duplicate";
        if (ingredient.is(Items.PAPER)) return "scale";
        if (ingredient.is(Items.GLASS_PANE)) return "lock";
        return "view";
    }

    private boolean invalidOperation() {
        var id = this.map().get(DataComponents.MAP_ID);
        if (id == null || this.minecraft.level == null) return false;
        var data = MapItem.getSavedData(id, this.minecraft.level);
        if (data == null) return false;
        return switch (this.operation()) {
            case "scale" -> data.locked || data.scale >= 4;
            case "lock" -> data.locked;
            default -> false;
        };
    }

    @Override
    public CartographyTableScreen rebuildForPresentation() {
        return new CartographyTableScreen(this.menu, this.inventory, this.title);
    }
}
