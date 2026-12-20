package net.jr.screens;

import java.util.List;
import net.jr.client.ui.container.slots.ItemSlotPos;
import net.jr.registry.ModUi;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.CyclingSlotBackground;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SmithingTemplateItem;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

public final class SmithingScreen extends DslMenuScreen<SmithingMenu> {
    private static final List<Identifier> TEMPLATE_ICONS = List.of(
        Identifier.withDefaultNamespace("container/slot/smithing_template_armor_trim"),
        Identifier.withDefaultNamespace("container/slot/smithing_template_netherite_upgrade")
    );
    private static final Vector3fc PREVIEW_TRANSLATION = new Vector3f(0.0F, 1.0F, 0.0F);
    private static final Quaternionfc PREVIEW_ANGLE =
        new Quaternionf().rotationXYZ((float)Math.toRadians(25), 0.0F, (float)Math.PI);

    private final List<CyclingSlotBackground> inputIcons = List.of(
        new CyclingSlotBackground(SmithingMenu.TEMPLATE_SLOT),
        new CyclingSlotBackground(SmithingMenu.BASE_SLOT),
        new CyclingSlotBackground(SmithingMenu.ADDITIONAL_SLOT)
    );
    private final ArmorStandRenderState preview = new ArmorStandRenderState();
    private ItemStack previewStack = ItemStack.EMPTY;

    public SmithingScreen(SmithingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModUi.SMITHING, 292, 271);
        this.preview.entityType = EntityTypes.ARMOR_STAND;
        this.preview.showBasePlate = false;
        this.preview.showArms = true;
        this.preview.xRot = 25.0F;
        this.preview.bodyRot = 210.0F;
    }

    @Override
    protected void init() {
        super.init();
        this.dslData().exposeBoolean("smithing.invalid_input", this.menu::hasRecipeError);
        this.updatePreview();
        this.updateIcons();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.updatePreview();
        this.updateIcons();
    }

    private void updateIcons() {
        SmithingTemplateItem template = this.template();
        this.inputIcons.getFirst().tick(TEMPLATE_ICONS);
        this.inputIcons.get(SmithingMenu.BASE_SLOT).tick(template == null ? List.of() : template.getBaseSlotEmptyIcons());
        this.inputIcons.get(SmithingMenu.ADDITIONAL_SLOT).tick(
            template == null ? List.of() : template.getAdditionalSlotEmptyIcons());
    }

    private SmithingTemplateItem template() {
        return this.menu.getSlot(SmithingMenu.TEMPLATE_SLOT).getItem().getItem() instanceof SmithingTemplateItem item
            ? item : null;
    }

    private void updatePreview() {
        ItemStack result = this.menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
        if (ItemStack.matches(result, this.previewStack)) return;
        this.previewStack = result.copy();
        this.preview.leftHandItemStack = ItemStack.EMPTY;
        this.preview.leftHandItemState.clear();
        this.preview.headEquipment = ItemStack.EMPTY;
        this.preview.headItem.clear();
        this.preview.chestEquipment = ItemStack.EMPTY;
        this.preview.legsEquipment = ItemStack.EMPTY;
        this.preview.feetEquipment = ItemStack.EMPTY;
        if (result.isEmpty()) return;

        var equippable = result.get(DataComponents.EQUIPPABLE);
        switch (equippable == null ? null : equippable.slot()) {
            case HEAD -> {
                if (HumanoidArmorLayer.shouldRender(result, EquipmentSlot.HEAD)) {
                    this.preview.headEquipment = this.previewStack;
                } else {
                    this.minecraft.getItemModelResolver().updateForTopItem(
                        this.preview.headItem, result, ItemDisplayContext.HEAD, null, null, 0);
                }
            }
            case CHEST -> this.preview.chestEquipment = this.previewStack;
            case LEGS -> this.preview.legsEquipment = this.previewStack;
            case FEET -> this.preview.feetEquipment = this.previewStack;
            case null, default -> {
                this.preview.leftHandItemStack = this.previewStack;
                this.minecraft.getItemModelResolver().updateForTopItem(
                    this.preview.leftHandItemState, result, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, null, null, 0);
            }
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        if (!this.dslContext().compiledDocument().renderables().containsKey("armor_preview")) return;
        int x = Math.round(this.visual("armor_preview", "resolved_x"));
        int y = Math.round(this.visual("armor_preview", "resolved_y"));
        int width = Math.round(this.visual("armor_preview", "w"));
        int height = Math.round(this.visual("armor_preview", "h"));
        graphics.entity(this.preview, Math.min(width * 0.85F, height * 25.0F / 60.0F),
            PREVIEW_TRANSLATION, PREVIEW_ANGLE, null, x, y, x + width, y + height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        for (int index = 0; index < this.inputIcons.size(); index++) {
            ItemSlotPos position = this.itemSlotGrid().get(index);
            if (position == null || this.menu.getSlot(index).hasItem()) continue;
            var slot = this.menu.getSlot(index);
            graphics.pose().pushMatrix();
            try {
                graphics.pose().translate(position.x(), position.y())
                    .scale(position.width() / 16.0F, position.height() / 16.0F);
                this.inputIcons.get(index).extractRenderState(this.menu, graphics, partialTick, -slot.x, -slot.y);
            } finally {
                graphics.pose().popMatrix();
            }
        }
        this.extractOnboardingTooltip(graphics, mouseX, mouseY);
    }

    private void extractOnboardingTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        var slot = this.itemSlotLayer().getHoveredItemSlot();
        Component tooltip = null;
        if (slot != null && !slot.hasItem()) {
            SmithingTemplateItem template = this.template();
            tooltip = switch (slot.index) {
                case SmithingMenu.TEMPLATE_SLOT -> Component.translatable("container.upgrade.missing_template_tooltip");
                case SmithingMenu.BASE_SLOT -> template == null ? null : template.getBaseSlotDescription();
                case SmithingMenu.ADDITIONAL_SLOT -> template == null ? null : template.getAdditionSlotDescription();
                default -> null;
            };
        }
        if (tooltip == null && this.menu.hasRecipeError()
                && this.dslContext().compiledDocument().renderables().containsKey("recipe_arrow")) {
            float x = this.visual("recipe_arrow", "resolved_x");
            float y = this.visual("recipe_arrow", "resolved_y");
            if (mouseX >= x && mouseX < x + this.visual("recipe_arrow", "w")
                    && mouseY >= y && mouseY < y + this.visual("recipe_arrow", "h")) {
                tooltip = Component.translatable("container.upgrade.error_tooltip");
            }
        }
        if (tooltip != null && this.menu.getCarried().isEmpty()) {
            graphics.setTooltipForNextFrame(this.font, this.font.split(tooltip, 115), mouseX, mouseY);
        }
    }

    private float visual(String id, String property) {
        return ((Number)this.dslData().resolveElement(id, property)).floatValue();
    }

    @Override
    public SmithingScreen rebuildForPresentation() {
        return new SmithingScreen(this.menu, this.inventory, this.title);
    }
}
