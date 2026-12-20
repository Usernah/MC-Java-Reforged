package net.jr.screens;

import net.jr.api.client.resource.Asset;
import net.jr.client.components.widgets.EditBoxElement;
import net.jr.registry.ModUi;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundRenameItemPacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.item.ItemStack;

public final class AnvilScreen extends DslMenuScreen<AnvilMenu> implements ContainerListener {
    private static final Asset HAMMER_ICON = Asset.MOD("textures/gui/containers/anvil_hammer.png");

    private EditBoxElement name;
    private ItemStack namedInput = ItemStack.EMPTY;
    private String draft;

    public AnvilScreen(AnvilMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModUi.ANVIL, 260, 257);
    }

    @Override
    protected void init() {
        String previousName = this.name == null ? this.draft : this.name.value();
        ItemStack previousInput = this.namedInput;
        super.init();
        this.dslData().exposeAsset("anvil.hammer_icon", () -> HAMMER_ICON);
        this.dslData().exposeBoolean("anvil.has_hammer_icon",
            () -> HAMMER_ICON.find(this.minecraft.getResourceManager()).isPresent());
        this.dslData().exposeBoolean("anvil.can_rename", () -> !this.input().isEmpty());
        this.dslData().exposeBoolean("anvil.invalid_input", this::hasInvalidInput);
        this.dslData().exposeText("anvil.cost", this::costText);
        this.dslData().exposeBoolean("anvil.can_take_result", () ->
            !this.isTooExpensive() && this.menu.getSlot(AnvilMenu.RESULT_SLOT).mayPickup(this.inventory.player));
        this.name = new EditBoxElement(this.dsl("name"));
        this.name.setHint(Component.translatable("container.repair"));
        this.updateName(this.input(), previousName != null && ItemStack.matches(previousInput, this.input())
            ? previousName : defaultName(this.input()));
        this.menu.addSlotListener(this);
        this.rename(this.name.value());
        this.draft = null;
    }

    @Override
    protected void setInitialFocus() {
        if (!this.input().isEmpty()) this.setInitialFocus(this.name);
    }

    private ItemStack input() {
        return this.menu.getSlot(AnvilMenu.INPUT_SLOT).getItem();
    }

    private boolean hasInvalidInput() {
        return (!this.input().isEmpty() || this.menu.getSlot(AnvilMenu.ADDITIONAL_SLOT).hasItem())
            && !this.menu.getSlot(AnvilMenu.RESULT_SLOT).hasItem();
    }

    private boolean isTooExpensive() {
        return this.menu.getCost() >= 40 && !this.inventory.player.hasInfiniteMaterials();
    }

    private String costText() {
        if (this.menu.getCost() <= 0) return "";
        if (this.isTooExpensive()) return Component.translatable("container.repair.expensive").getString();
        return this.menu.getSlot(AnvilMenu.RESULT_SLOT).hasItem()
            ? Component.translatable("container.repair.cost", this.menu.getCost()).getString() : "";
    }

    private static String defaultName(ItemStack stack) {
        return stack.isEmpty() ? "" : stack.getHoverName().getString();
    }

    private void updateName(ItemStack stack, String value) {
        this.namedInput = stack.copy();
        this.name.setActive(!stack.isEmpty());
        this.name.setEditable(!stack.isEmpty());
        this.name.setResponder(ignored -> {});
        this.name.setValue(value);
        this.name.setResponder(this::rename);
        if (stack.isEmpty() && this.getFocused() == this.name) this.setFocused(null);
    }

    private void rename(String value) {
        ItemStack stack = this.input();
        if (stack.isEmpty() || this.minecraft.getConnection() == null) return;
        String name = !stack.has(DataComponents.CUSTOM_NAME) && value.equals(defaultName(stack)) ? "" : value;
        if (this.menu.setItemName(name)) {
            this.minecraft.getConnection().send(new ServerboundRenameItemPacket(name));
        }
    }

    @Override
    public void slotChanged(AbstractContainerMenu menu, int index, ItemStack stack) {
        if (index == AnvilMenu.INPUT_SLOT && !ItemStack.matches(this.namedInput, stack)) {
            this.updateName(stack, defaultName(stack));
            if (!stack.isEmpty()) {
                this.rename(this.name.value());
                this.setFocused(this.name);
            }
        }
    }

    @Override
    public void dataChanged(AbstractContainerMenu menu, int id, int value) {}

    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.minecraft.player != null) {
            this.minecraft.player.experienceDisplayStartTick = this.minecraft.player.tickCount;
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            this.onClose();
            return true;
        }
        if (this.name.canConsumeInput()) {
            this.name.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void removed() {
        this.menu.removeSlotListener(this);
        super.removed();
    }

    @Override
    public AnvilScreen rebuildForPresentation() {
        AnvilScreen screen = new AnvilScreen(this.menu, this.inventory, this.title);
        screen.namedInput = this.namedInput.copy();
        screen.draft = this.name == null ? this.draft : this.name.value();
        return screen;
    }
}
