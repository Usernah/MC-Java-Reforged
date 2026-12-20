package net.jr.screens;

import java.util.Map;
import net.jr.api.client.ui.UiDataValues;
import net.jr.registry.ModUi;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.HorseInventoryMenu;

public final class HorseInventoryScreen extends DslMenuScreen<HorseInventoryMenu> {
    private static final UiDataValues PREVIEW = ModUi.HORSE_INVENTORY_DAT.readData();
    private static final UiDataValues DEFAULT_PREVIEW = UiDataValues.loaded(ModUi.HORSE_INVENTORY_DAT, Map.of(
        "x", 88, "y", 56, "w", 146, "h", 152, "size", 46, "scale", 0.25F
    ));

    private final LivingEntity mount;

    public HorseInventoryScreen(HorseInventoryMenu menu, Inventory inventory, Component title, LivingEntity mount) {
        super(menu, inventory, title, ModUi.HORSE_INVENTORY, 520, 530);
        this.mount = mount;
    }

    @Override
    protected void init() {
        super.init();
        this.dslData().exposeNumber("horse.preview_x", () -> preview().integer("x"));
        this.dslData().exposeNumber("horse.preview_y", () -> preview().integer("y"));
        this.dslData().exposeNumber("horse.preview_w", () -> preview().integer("w"));
        this.dslData().exposeNumber("horse.preview_h", () -> preview().integer("h"));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        UiDataValues model = preview();
        int x = this.leftPos + model.integer("x");
        int y = this.topPos + model.integer("y");
        net.minecraft.client.gui.screens.inventory.InventoryScreen.extractEntityInInventoryFollowsMouse(
            graphics, x, y, x + model.integer("w"), y + model.integer("h"),
            model.integer("size"), model.decimal("scale"), mouseX, mouseY, this.mount
        );
    }

    @Override
    public HorseInventoryScreen rebuildForPresentation() {
        return new HorseInventoryScreen(this.menu, this.inventory, this.title, this.mount);
    }

    private static UiDataValues preview() {
        return PREVIEW.isLoaded() ? PREVIEW : DEFAULT_PREVIEW;
    }
}
