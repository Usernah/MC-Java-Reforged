package net.jr.screens;

import net.jr.api.client.ui.DslContainer;
import net.jr.api.client.ui.PresentationRebuildableScreen;
import net.jr.api.client.ui.UiContainerFile;
import net.jr.client.ui.container.DslContainerSize;
import net.jr.client.ui.container.slots.CustomItemSlotLayout;
import net.jr.client.ui.container.slots.ItemSlotGrid;
import net.jr.client.ui.container.slots.VanillaItemSlotLayer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

abstract class DslMenuScreen<M extends AbstractContainerMenu> extends AbstractContainerScreen<M>
        implements DslContainer, CustomItemSlotLayout, PresentationRebuildableScreen {
    protected final Inventory inventory;
    private final UiContainerFile file;
    private ItemSlotGrid slots;
    private GuiEventListener pressedWidget;
    private int pressedButton;

    protected DslMenuScreen(M menu, Inventory inventory, Component title, UiContainerFile file,
                            int width, int height) {
        this(menu, inventory, title, file, DslContainerSize.resolve(file, width, height));
    }

    private DslMenuScreen(M menu, Inventory inventory, Component title, UiContainerFile file, DslContainerSize size) {
        super(menu, inventory, title, size.width(), size.height());
        this.inventory = inventory;
        this.file = file;
    }

    @Override
    public final UiContainerFile dslFile() {
        return this.file;
    }

    @Override
    protected void init() {
        super.init();
        this.pressedWidget = null;
        this.dslData().exposeText("menu.title", this.title::getString);
        this.dslData().exposeText("menu.inventory_title", this.playerInventoryTitle::getString);
        this.slots = this.dslItemSlotGrid("menu");
        if (this.slots == null) {
            throw new IllegalStateException(this.file + " must declare item_slots id 'menu'");
        }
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
    public final ItemSlotGrid itemSlotGrid() {
        return this.slots;
    }

    @Override
    public final VanillaItemSlotLayer itemSlotLayer() {
        return this.slots.itemSlotLayer();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        GuiEventListener child = this.getChildAt(event.x(), event.y()).orElse(null);
        if (child != null && child.mouseClicked(event, doubleClick)) {
            this.pressedWidget = child;
            this.pressedButton = event.button();
            if (child.shouldTakeFocusAfterInteraction()) this.setFocused(child);
            return true;
        }
        return this.itemSlotLayer().mouseClicked(this.slots, event.x(), event.y(), event.button(),
                true, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.pressedWidget != null && this.pressedButton == event.button()) {
            GuiEventListener child = this.pressedWidget;
            this.pressedWidget = null;
            child.mouseReleased(event);
            return true;
        }
        return this.itemSlotLayer().mouseReleased(this.slots, event.x(), event.y(), event.button(),
                true, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.pressedWidget != null && this.pressedButton == event.button()) {
            return this.pressedWidget.mouseDragged(event, dx, dy);
        }
        return this.itemSlotLayer().mouseDragged(this.slots, event.x(), event.y(), event.button(), dx, dy);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return this.itemSlotLayer().keyPressed(this.slots, event.key(), event.scancode()) || super.keyPressed(event);
    }
}
