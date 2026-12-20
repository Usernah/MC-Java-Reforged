package net.jr.screens;

import net.jr.api.client.ui.UiContainerFile;
import net.jr.client.components.widgets.ScrollPanelElement;
import net.jr.client.ui.navigation.UiInputModeController;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.jetbrains.annotations.Nullable;

/**
 * Shared interaction for recipe workstation containers. The catalog, panels,
 * inventory and dimensions are defined by RECIPE_WORKSTATION in the DSL.
 */
abstract class RecipeWorkstationScreen<M extends AbstractContainerMenu> extends DslMenuScreen<M> {
    protected RecipeWorkstationScreen(M menu, Inventory inventory, Component title, UiContainerFile file) {
        super(menu, inventory, title, file, 444, 267);
    }

    @Override
    public void setFocused(@Nullable GuiEventListener focused) {
        if (focused instanceof ScrollPanelElement && this.itemSlotGrid() != null) {
            this.itemSlotLayer().clearFocusedItemSlot();
        }
        super.setFocused(focused);
    }

    protected final int targetedRecipeIndex(double mouseX, double mouseY) {
        for (GuiEventListener child : this.children()) {
            if (!(child instanceof ScrollPanelElement panel)) continue;
            GuiEventListener target = UiInputModeController.isFocusNavigationActive()
                ? this.getFocused() == panel ? panel.getFocused() : null
                : panel.isMouseOver(mouseX, mouseY) ? panel.getChildAt(mouseX, mouseY).orElse(null) : null;
            return target == null ? -1 : panel.children().indexOf(target);
        }
        return -1;
    }
}
