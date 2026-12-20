package net.jr.screens;

import java.util.Objects;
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
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.BlastFurnaceMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.inventory.SmokerMenu;
import org.jetbrains.annotations.Nullable;

public final class FurnaceScreen extends AbstractContainerScreen<AbstractFurnaceMenu>
        implements DslContainer, CustomItemSlotLayout, PresentationRebuildableScreen {
    private final Inventory inventory;
    private final UiContainerFile containerFile;
    private ItemSlotGrid slots;

    public FurnaceScreen(AbstractFurnaceMenu menu, Inventory inventory, Component title) {
        this(menu, inventory, title, Objects.requireNonNull(fileFor(menu), "Unsupported furnace menu"));
    }

    private FurnaceScreen(AbstractFurnaceMenu menu, Inventory inventory, Component title, UiContainerFile file) {
        this(menu, inventory, title, file, DslContainerSize.resolve(file, 248, 246));
    }

    private FurnaceScreen(
            AbstractFurnaceMenu menu, Inventory inventory, Component title, UiContainerFile file, DslContainerSize size
    ) {
        super(menu, inventory, title, size.width(), size.height());
        this.inventory = inventory;
        this.containerFile = file;
    }

    public static boolean hasResources(AbstractFurnaceMenu menu) {
        UiContainerFile file = fileFor(menu);
        return file != null && UiDocumentManager.getInstance().isCompiled(file);
    }

    private static @Nullable UiContainerFile fileFor(AbstractFurnaceMenu menu) {
        return switch (menu) {
            case FurnaceMenu ignored -> ModUi.FURNACE;
            case SmokerMenu ignored -> ModUi.SMOKER;
            case BlastFurnaceMenu ignored -> ModUi.BLAST_FURNACE;
            default -> null;
        };
    }

    @Override
    public UiContainerFile dslFile() {
        return this.containerFile;
    }

    @Override
    public FurnaceScreen rebuildForPresentation() {
        return new FurnaceScreen(this.menu, this.inventory, this.title, this.containerFile);
    }

    @Override
    protected void init() {
        super.init();
        this.dslData().exposeText("furnace.title", this.title::getString);
        this.dslData().exposeText("furnace.inventory_title", this.playerInventoryTitle::getString);
        this.dslData().exposeNumber("furnace.cook_progress", this.menu::getBurnProgress);
        this.dslData().exposeNumber("furnace.fuel_progress", this.menu::getLitProgress);
        this.slots = this.dslItemSlotGrid("menu");
        if (this.slots == null) {
            throw new IllegalStateException("Furnace DSL must declare item_slots id 'menu'");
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
