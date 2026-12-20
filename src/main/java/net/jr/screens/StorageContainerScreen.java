package net.jr.screens;

import net.jr.api.client.ui.UiContainerFile;
import net.jr.registry.ModUi;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

public final class StorageContainerScreen<M extends AbstractContainerMenu> extends DslMenuScreen<M> {
    public StorageContainerScreen(M menu, Inventory inventory, Component title, UiContainerFile file) {
        super(menu, inventory, title, file, 260, file.equals(ModUi.HOPPER) ? 204 : 256);
    }

    @Override
    public StorageContainerScreen<M> rebuildForPresentation() {
        return new StorageContainerScreen<>(this.menu, this.inventory, this.title, this.dslFile());
    }
}
