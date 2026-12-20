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
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;

public final class BrewingStandScreen extends AbstractContainerScreen<BrewingStandMenu>
        implements DslContainer, CustomItemSlotLayout, PresentationRebuildableScreen {
    private static final float BREW_DURATION = 400.0F;
    private static final int[] BUBBLE_STEPS = {29, 24, 20, 16, 11, 6, 0};

    private final Inventory inventory;
    private ItemSlotGrid slots;

    public BrewingStandScreen(BrewingStandMenu menu, Inventory inventory, Component title) {
        this(menu, inventory, title, DslContainerSize.resolve(ModUi.BREWING_STAND, 260, 298));
    }

    private BrewingStandScreen(BrewingStandMenu menu, Inventory inventory, Component title, DslContainerSize size) {
        super(menu, inventory, title, size.width(), size.height());
        this.inventory = inventory;
    }

    public static boolean hasResources() {
        return UiDocumentManager.getInstance().isCompiled(ModUi.BREWING_STAND);
    }

    @Override
    public UiContainerFile dslFile() {
        return ModUi.BREWING_STAND;
    }

    @Override
    public BrewingStandScreen rebuildForPresentation() {
        return new BrewingStandScreen(this.menu, this.inventory, this.title);
    }

    @Override
    protected void init() {
        super.init();
        this.dslData().exposeText("brewing.title", this.title::getString);
        this.dslData().exposeText("brewing.inventory_title", this.playerInventoryTitle::getString);
        this.dslData().exposeNumber("brewing.fuel_progress",
                () -> this.menu.getFuel() / (float)BrewingStandBlockEntity.FUEL_USES);
        this.dslData().exposeNumber("brewing.brew_progress", this::brewProgress);
        this.dslData().exposeNumber("brewing.bubble_progress", this::bubbleProgress);
        this.slots = this.dslItemSlotGrid("menu");
        if (this.slots == null) {
            throw new IllegalStateException("Brewing stand DSL must declare item_slots id 'menu'");
        }
    }

    private float brewProgress() {
        int ticks = this.menu.getBrewingTicks();
        return ticks > 0 ? 1.0F - ticks / BREW_DURATION : 0.0F;
    }

    private float bubbleProgress() {
        int ticks = this.menu.getBrewingTicks();
        return ticks > 0 ? BUBBLE_STEPS[ticks / 2 % BUBBLE_STEPS.length] / (float)BUBBLE_STEPS[0] : 0.0F;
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
