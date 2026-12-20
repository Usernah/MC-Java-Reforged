package net.jr.experimental_features.dsl_editor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.jr.api.client.resource.Asset;
import net.jr.api.client.ui.FramebufferScreen;
import net.jr.api.client.ui.UiFile;
import net.jr.api.client.ui.UiFileType;
import net.jr.api.client.ui.Viewport;
import net.jr.client.components.widgets.SkinCarouselElement;
import net.jr.client.components.widgets.TabBarElement;
import net.jr.client.components.widgets.JavaBaseWidget;
import net.jr.client.runtime.ClientRuntime;
import net.jr.client.runtime.context.SlotExecution;
import net.jr.client.runtime.viewport.ViewportGuiDimensions;
import net.jr.client.skin.UserSkinSelection;
import net.jr.client.ui.container.slots.ItemSlotGrid;
import net.jr.client.ui.dsl.DslNode;
import net.jr.client.ui.dsl.DslUiContext;
import net.jr.client.ui.dsl.UiCompiledDocument;
import net.jr.client.ui.dsl.UiCompiledDocument.DataType;
import net.jr.client.ui.dsl.UiDocumentManager;
import net.jr.client.ui.dsl.UiDslRegistry;
import net.jr.client.ui.dsl.UiRenderLayer;
import net.jr.client.ui.render.composition.ScreenFramebufferSpace;
import net.jr.registry.ModUi;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class DslEditorPreviewScreen extends Screen implements FramebufferScreen {
    private static final Asset SAMPLE_TEXTURE = Asset.MC("textures/item/iron_ingot.png");
    private final Screen picker;
    private final UiFile file;
    private final int slotId;
    private int previewWidth;
    private int previewHeight;
    private float nativeScale = 1.0F;
    private PreviewContext context;
    private boolean sampleData = true;
    private boolean interactive;
    private int pointerX = -1;
    private int pointerY = -1;

    DslEditorPreviewScreen(Screen picker, UiFile file) {
        super(Component.literal(file.path()));
        this.picker = picker;
        this.file = file;
        Integer activeSlot = SlotExecution.currentSlotIdOrNull();
        this.slotId = activeSlot != null ? activeSlot : 0;
    }

    DslUiContext<?> context() {
        return this.context;
    }

    boolean sampleData() {
        return this.sampleData;
    }

    boolean interactive() {
        return this.interactive;
    }

    void toggleData() {
        this.sampleData = !this.sampleData;
        this.rebuildPreview(this.findDocument());
    }

    void toggleInteraction() {
        this.interactive = !this.interactive;
        if (!this.interactive) {
            this.setFocused(null);
            this.setDragging(false);
            for (var child : this.children()) {
                if (child instanceof JavaBaseWidget widget) {
                    widget.cancelInteraction();
                }
            }
        }
    }

    void pointer(double x, double y) {
        this.pointerX = (int)Math.floor(x);
        this.pointerY = (int)Math.floor(y);
    }

    int previewWidth() {
        return this.previewWidth;
    }

    int previewHeight() {
        return this.previewHeight;
    }

    float nativeScale() {
        return this.nativeScale;
    }

    ViewportGuiDimensions.Scope usePreviewLayout() {
        return ViewportGuiDimensions.useLayout(this.previewWidth, this.previewHeight);
    }

    void preparePreview() {
        if (this.updatePreviewLayout()) {
            this.rebuildPreview(this.findDocument());
        }
    }

    private boolean updatePreviewLayout() {
        var viewports = ClientRuntime.INSTANCE.viewports();
        var gameplay = viewports.presentedViewportOrNull(this.slotId);
        var editor = Viewport.getOrNull(this.slotId);
        int width = Math.max(1, this.width);
        int height = Math.max(1, this.height);
        this.nativeScale = 1.0F;
        if (gameplay != null && editor != null) {
            var gameplayLayout = ScreenFramebufferSpace.layout(gameplay);
            var editorLayout = ScreenFramebufferSpace.layout(editor);
            width = gameplayLayout.canvasWidth();
            height = gameplayLayout.canvasHeight();
            this.nativeScale = (float)((gameplayLayout.scale() * gameplay.effectiveGuiScale())
                / (editorLayout.scale() * editor.effectiveGuiScale()));
        }
        boolean changed = width != this.previewWidth || height != this.previewHeight;
        this.previewWidth = width;
        this.previewHeight = height;
        return changed;
    }

    @Override
    protected void init() {
        this.updatePreviewLayout();
        this.rebuildPreview(this.findDocument());
    }

    private UiCompiledDocument findDocument() {
        return UiDocumentManager.getInstance().getCompiled(this.file).orElse(null);
    }

    private void rebuildPreview(UiCompiledDocument document) {
        if (this.context != null) this.context.close();
        this.context = null;
        this.clearWidgets();
        if (document == null) return;
        try (var ignored = this.usePreviewLayout()) {
            this.context = new PreviewContext(document);
            for (String id : document.elements().keySet()) {
                DslNode node = this.context.element(id);
                this.context.recover(id, null, () -> {
                    this.createElement(node);
                    return null;
                });
            }
        }
    }

    private void createElement(DslNode node) {
        if (node.type().equals(ItemSlotGrid.DSL.name())) {
            ItemSlotGrid.forPreview(node, this::sampleData);
            return;
        }
        if (node.type().equals(SkinCarouselElement.DSL.name())) {
            new SkinCarouselElement(node, ModUi.SKIN_SELECTION_DAT.readData(),
                this.sampleData ? UserSkinSelection.available() : List.of(), "", ignored -> {});
            return;
        }
        var type = UiDslRegistry.find(node.type()).orElseThrow().javaType();
        try {
            type.getConstructor(DslNode.class).newInstance(node);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalArgumentException("No se pudo crear la vista previa de " + node.type(), exception);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public ComponentPath nextFocusPath(FocusNavigationEvent event) {
        try (var ignored = this.usePreviewLayout()) {
            return this.interactive ? super.nextFocusPath(event) : null;
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return this.interactive && super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        return this.interactive && super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        UiCompiledDocument document = this.findDocument();
        if (document != (this.context == null ? null : this.context.compiledDocument())) {
            this.rebuildPreview(document);
        }
        if (this.context == null) {
            DslEditorMetrics.drawText(graphics, this.font, Component.literal("No se pudo cargar " + this.file.path()),
                DslEditorMetrics.size(16), DslEditorMetrics.size(44), 0xFFFF7777);
            return;
        }
        int x = this.interactive ? this.pointerX : -1;
        int y = this.interactive ? this.pointerY : -1;
        try (var ignored = this.usePreviewLayout()) {
            this.context.extractScreen(() -> {
                for (UiRenderLayer layer : UiRenderLayer.values()) {
                    this.context.extract(layer, graphics, x, y, partialTick);
                }
            });
        }
    }

    @Override
    public void onClose() {
        DslEditorKeyHandler.closeEditor();
        this.minecraft.gui.setScreen(this.picker);
    }

    @Override
    public void removed() {
        if (this.context != null) {
            this.context.close();
            this.context = null;
        }
        super.removed();
    }

    private final class PreviewContext extends DslUiContext<UiFile> {
        private final float x;
        private final float y;
        private final ItemStack sampleStack = new ItemStack(Items.IRON_INGOT);
        private final List<Map<String, Object>> sampleRows = java.util.Collections.nCopies(64, Map.of());

        PreviewContext(UiCompiledDocument document) {
            super(DslEditorPreviewScreen.this, DslEditorPreviewScreen.this.file, document);
            this.data().setMissingValueProvider(this::missingValue);
            if (DslEditorPreviewScreen.this.sampleData) this.data().setPreviewProgress(this::animatedProgress);
            this.data().exposeNumber("viewport.width", DslEditorPreviewScreen.this::previewWidth);
            this.data().exposeNumber("viewport.height", DslEditorPreviewScreen.this::previewHeight);
            if (DslEditorPreviewScreen.this.file.type() == UiFileType.CONTAINER && this.hasBounds()) {
                this.x = (DslEditorPreviewScreen.this.previewWidth - this.boundsWidth()) / 2 + this.boundsX();
                this.y = (DslEditorPreviewScreen.this.previewHeight - this.boundsHeight()) / 2 + this.boundsY();
            } else {
                this.x = 0;
                this.y = 0;
            }
        }

        @Override
        public float originX() {
            return this.x;
        }

        @Override
        public float originY() {
            return this.y;
        }

        private Object missingValue(List<String> path, DataType type) {
            String name = path.getLast();
            boolean samples = DslEditorPreviewScreen.this.sampleData;
            return switch (type) {
                case VALUE, TEXT -> samples ? String.join(".", path) : "";
                case NUMBER -> samples && (name.equals("width") || name.equals("height") || name.equals("size")) ? 32 : 0;
                case BOOLEAN -> samples && (name.startsWith("show_") || name.equals("craftable") || name.equals("active"));
                case ASSET -> samples ? SAMPLE_TEXTURE : Asset.MC("missingno");
                case COLOR -> samples ? 0xFFFFFFFF : 0;
                case ITEM -> samples ? this.sampleStack : ItemStack.EMPTY;
                case COLLECTION -> samples ? this.sampleCollection(name) : List.of();
                case PROGRESS -> samples ? this.animatedProgress() : 0.0F;
            };
        }

        private float animatedProgress() {
            return 1.0F - Math.abs((System.nanoTime() / 1_000_000L % 4000L) / 2000.0F - 1.0F);
        }

        private List<Map<String, Object>> sampleCollection(String name) {
            if (!name.equals("categories") || !this.hasProperty("category_tabs")) return this.sampleRows;
            var layout = TabBarElement.Layout.fromDsl(this.property("category_tabs"));
            int count = Math.max(1, Math.min(6, layout.capacity()));
            boolean horizontal = layout.orientation() == TabBarElement.Orientation.HORIZONTAL;
            List<Map<String, Object>> rows = new ArrayList<>(count);
            for (int index = 0; index < count; index++) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("x", layout.x() + (horizontal ? index * (layout.width() + layout.gap()) : 0));
                row.put("y", layout.y() + (horizontal ? 0 : index * (layout.height() + layout.gap())));
                row.put("width", layout.width());
                row.put("height", layout.height());
                row.put("role", index == 0 ? "FIRST" : index == count - 1 ? "LAST" : "MIDDLE");
                row.put("selected", index == 0);
                row.put("modded", true);
                row.put("stack", this.sampleStack);
                rows.add(row);
            }
            return rows;
        }
    }
}
