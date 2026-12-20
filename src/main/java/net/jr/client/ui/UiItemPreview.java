package net.jr.client.ui;

import net.jr.client.components.elements.CanvasElement;
import net.jr.client.components.elements.VisualElementsInterface;
import net.jr.client.render.GuiBannerScaleAccess;
import net.jr.client.render.GuiGraphicsExtractorBridge;
import net.jr.client.runtime.viewport.GuiViewportScope;
import net.jr.client.ui.dsl.UiCompiledDocument.DataContext;
import net.jr.client.ui.dsl.UiCompiledDocument.ItemPreviewDefinition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.banner.BannerFlagModel;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.client.renderer.state.gui.pip.GuiBannerResultRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

final class UiItemPreview implements UiElement.ElementRenderable {
    private static final float BASE_BANNER_SCALE = 16.0F;
    private final ItemPreviewDefinition definition;
    private final CanvasElement bounds = new CanvasElement();
    private final MapRenderState mapState = new MapRenderState();
    private BannerFlagModel flag;

    UiItemPreview(ItemPreviewDefinition definition) {
        this.definition = definition;
    }

    @Override
    public String id() {
        return this.definition.id();
    }

    @Override
    public void prepare(GuiGraphicsExtractor graphics, DataContext context, float originX, float originY) {
        this.bounds.setBounds(originX + this.definition.x().resolve(context),
            originY + this.definition.y().resolve(context),
            this.definition.w().resolve(context), this.definition.h().resolve(context));
    }

    @Override
    public void render(GuiGraphicsExtractor graphics, DataContext context, float originX, float originY) {
        this.prepare(graphics, context, originX, originY);
        if (!(this.definition.stack().resolve(context) instanceof ItemStack stack)) {
            throw new IllegalArgumentException("Preview stack must be an item stack");
        }
        if (stack.isEmpty() || this.bounds.width() <= 0 || this.bounds.height() <= 0) return;

        Minecraft minecraft = Minecraft.getInstance();
        int x = Math.round(this.bounds.resolvedX());
        int y = Math.round(this.bounds.resolvedY());
        int width = Math.round(this.bounds.width());
        int height = Math.round(this.bounds.height());
        switch (this.definition.kind()) {
            case MAP -> {
                var id = stack.get(DataComponents.MAP_ID);
                if (id == null || minecraft.level == null) return;
                var data = MapItem.getSavedData(id, minecraft.level);
                if (data == null) return;
                minecraft.getMapRenderer().extractRenderState(id, data, this.mapState);
                graphics.pose().pushMatrix();
                try {
                    graphics.pose().translate(x, y).scale(width / 128.0F, height / 128.0F);
                    graphics.map(this.mapState);
                } finally {
                    graphics.pose().popMatrix();
                }
                graphics.nextStratum();
            }
            case BANNER -> {
                if (!(stack.getItem() instanceof BannerItem banner)) return;
                if (this.flag == null) {
                    this.flag = new BannerFlagModel(minecraft.getEntityModels().bakeLayer(ModelLayers.STANDING_BANNER_FLAG));
                }
                var patterns = stack.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
                float scale = BASE_BANNER_SCALE * this.definition.scale().resolve(context);
                if (!Float.isFinite(scale) || scale <= 0.0F) return;
                var mapped = GuiViewportScope.mapPictureInPicture(x, y, x + width, y + height, scale);
                GuiGraphicsExtractorBridge bridge = (GuiGraphicsExtractorBridge)graphics;
                var renderState = new GuiBannerResultRenderState(this.flag, banner.getColor(), patterns,
                    mapped.x0(), mapped.y0(), mapped.x1(), mapped.y1(), bridge.javaReforged$currentScissor());
                ((GuiBannerScaleAccess)(Object)renderState).javaReforged$setBannerScale(mapped.scale());
                bridge.javaReforged$getGuiRenderState().addPicturesInPictureState(renderState);
            }
        }
    }

    @Override
    public Object dslValue(String property) {
        return this.bounds.dslValue(property);
    }

    @Override
    public void setLayoutParent(VisualElementsInterface parent) {
        this.bounds.setLayoutParent(parent);
    }
}
