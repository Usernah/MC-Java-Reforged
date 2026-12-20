package net.jr.screens;

import net.jr.api.client.ui.DslContainer;
import net.jr.api.client.ui.PresentationRebuildableScreen;
import net.jr.api.client.ui.UiContainerFile;
import net.jr.client.ui.container.DslContainerSize;
import net.jr.client.ui.container.slots.CustomItemSlotLayout;
import net.jr.client.ui.container.slots.ItemSlotGrid;
import net.jr.client.ui.container.slots.VanillaItemSlotLayer;
import net.jr.client.ui.dsl.UiDocumentManager;
import net.jr.registry.ModUi;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.GrindstoneMenu;

public final class GrindstoneScreen extends AbstractContainerScreen<GrindstoneMenu>
        implements DslContainer, CustomItemSlotLayout, PresentationRebuildableScreen {
    private final Inventory inventory;
    private ItemSlotGrid slots;

    public GrindstoneScreen(GrindstoneMenu menu, Inventory inventory, Component title) {
        this(menu, inventory, title, DslContainerSize.resolve(ModUi.GRINDSTONE, 260, 290));
    }

    private GrindstoneScreen(GrindstoneMenu menu, Inventory inventory, Component title, DslContainerSize size) {
        super(menu, inventory, title, size.width(), size.height());
        this.inventory = inventory;
    }

    public static boolean hasResources() {
        return UiDocumentManager.getInstance().isCompiled(ModUi.GRINDSTONE);
    }

    @Override
    public UiContainerFile dslFile() {
        return ModUi.GRINDSTONE;
    }

    @Override
    public GrindstoneScreen rebuildForPresentation() {
        return new GrindstoneScreen(this.menu, this.inventory, this.title);
    }

    @Override
    protected void init() {
        super.init();
        this.dslData().exposeText("grindstone.title", this.title::getString);
        this.dslData().exposeText("grindstone.inventory_title", this.playerInventoryTitle::getString);
        this.dslData().exposeBoolean("grindstone.invalid_input", this::hasInvalidInput);
        this.slots = this.dslItemSlotGrid("menu");
        if (this.slots == null) {
            throw new IllegalStateException("Grindstone DSL must declare item_slots id 'menu'");
        }
    }

    private boolean hasInvalidInput() {
        return (this.menu.getSlot(GrindstoneMenu.INPUT_SLOT).hasItem()
                || this.menu.getSlot(GrindstoneMenu.ADDITIONAL_SLOT).hasItem())
                && !this.menu.getSlot(GrindstoneMenu.RESULT_SLOT).hasItem();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        this.extractDslBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.extractDslContent(graphics, mouseX, mouseY, partialTick);
        this.extractDslForeground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public ItemSlotGrid itemSlotGrid() {
        return this.slots;
    }

    @Override
    public VanillaItemSlotLayer itemSlotLayer() {
        return this.slots.itemSlotLayer();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return this.itemSlotLayer().mouseClicked(this.slots, event.x(), event.y(), event.button(),
                true, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return this.itemSlotLayer().mouseReleased(this.slots, event.x(), event.y(), event.button(),
                true, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return this.itemSlotLayer().mouseDragged(this.slots, event.x(), event.y(), event.button(), dx, dy);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return this.itemSlotLayer().keyPressed(this.slots, event.key(), event.scancode()) || super.keyPressed(event);
    }
}
