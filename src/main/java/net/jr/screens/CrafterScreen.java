package net.jr.screens;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.jr.registry.ModUi;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.CrafterSlot;
import net.minecraft.world.inventory.Slot;

public final class CrafterScreen extends DslMenuScreen<CrafterMenu> {
    private static final Component SLOT_TOOLTIP = Component.translatable("gui.togglable_slot");

    public CrafterScreen(CrafterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModUi.CRAFTER, 260, 264);
    }

    @Override
    protected void init() {
        super.init();
        this.dslData().exposeBoolean("crafter.powered", this.menu::isPowered);
    }

    @Override
    protected void slotClicked(Slot slot, int slotId, int button, ContainerInput input) {
        if (slot instanceof CrafterSlot && !slot.hasItem() && !this.inventory.player.isSpectator()) {
            boolean disabled = this.menu.isSlotDisabled(slotId);
            if (input == ContainerInput.PICKUP && (disabled || this.menu.getCarried().isEmpty())) {
                this.changeSlotState(slotId, disabled);
            } else if (input == ContainerInput.SWAP && disabled && !this.inventory.getItem(button).isEmpty()) {
                this.changeSlotState(slotId, true);
            }
        }
        super.slotClicked(slot, slotId, button, input);
    }

    private void changeSlotState(int slotId, boolean enabled) {
        this.menu.setSlotState(slotId, enabled);
        this.handleSlotStateChanged(slotId, this.menu.containerId, enabled);
        this.inventory.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.4F, enabled ? 1.0F : 0.75F);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        Slot slot = this.itemSlotLayer().getHoveredItemSlot();
        if (slot instanceof CrafterSlot) {
            graphics.requestCursor(CursorTypes.POINTING_HAND);
            if (!slot.hasItem() && !this.menu.isSlotDisabled(slot.index) && this.menu.getCarried().isEmpty()
                    && !this.inventory.player.isSpectator()) {
                graphics.setTooltipForNextFrame(this.font, SLOT_TOOLTIP, mouseX, mouseY);
            }
        }
    }

    @Override
    public CrafterScreen rebuildForPresentation() {
        return new CrafterScreen(this.menu, this.inventory, this.title);
    }
}
