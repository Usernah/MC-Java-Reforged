package net.jr.client.ui.container.slots;

import net.jr.api.client.render.Draw;
import net.jr.api.client.resource.Asset;
import net.jr.client.ui.UiElement;
import net.jr.client.ui.container.DslContainerContext;
import net.jr.client.ui.dsl.DslElement;
import net.jr.client.ui.dsl.DslNode;
import net.jr.client.ui.dsl.UiCompiledDocument;
import net.jr.client.ui.dsl.UiCompiledDocument.EntryDefinition;
import net.jr.client.ui.dsl.UiCompiledDocument.RenderableDefinition;
import net.jr.client.ui.dsl.UiDslKind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;

public final class ItemSlotGrid implements DslElement {
    public static final UiDslKind<ItemSlotGrid> DSL = new UiDslKind<>("item_slots", ItemSlotGrid.class);

    private final ItemSlotMap map;
    private final Map<Integer, ItemSlotPos> positions = new TreeMap<>();
    private final Map<String, ItemSlotPos> layoutBounds = new LinkedHashMap<>();
    private final Map<Integer, String> layoutBySlot = new LinkedHashMap<>();
    private final int originX;
    private final int originY;
    private final DslNode dsl;
    private final VanillaItemSlotLayer itemSlotLayer;
    private final BooleanSupplier previewItems;
    private static final Asset PREVIEW_ITEM = Asset.MC("textures/item/iron_ingot.png");
    private record SlotVisuals(
        List<UiElement.ElementRenderable> background,
        List<UiElement.ElementRenderable> below,
        @Nullable List<UiElement.ElementRenderable> above
    ) {}

    private final Map<Integer, SlotVisuals> visuals = new LinkedHashMap<>();
    private boolean deferredItems;
    private final Map<List<EntryDefinition>, List<UiElement.ElementRenderable>> visualCache =
        new IdentityHashMap<>();

    public ItemSlotGrid(ItemSlotMap map) {
        this.map = map;
        this.originX = 0;
        this.originY = 0;
        this.dsl = null;
        this.itemSlotLayer = null;
        this.previewItems = null;
    }

    @Nullable
    public ItemSlotGroup groupOf(int slotId) {
        return this.map.findGroup(slotId);
    }


    public ItemSlotGrid(DslNode dsl) {
        this(dsl, null);
    }

    public static ItemSlotGrid forPreview(DslNode dsl, BooleanSupplier items) {
        return new ItemSlotGrid(dsl, items);
    }

    private ItemSlotGrid(DslNode dsl, BooleanSupplier previewItems) {
        if (previewItems == null && !(dsl.context() instanceof DslContainerContext)) {
            throw new IllegalArgumentException("item_slots can only be used by a DslContainer");
        }
        this.previewItems = previewItems;
        this.dsl = dsl;
        this.originX = Math.round(dsl.context().originX());
        this.originY = Math.round(dsl.context().originY());
        DslContainerContext containerContext = previewItems == null ? (DslContainerContext)dsl.context() : null;
        this.map = ItemSlotMaps.named(dsl.text("map"), containerContext == null ? null : containerContext.menu());
        this.itemSlotLayer = containerContext == null ? null : new VanillaItemSlotLayer(
            containerContext.container(),
            containerContext.menu(),
            Minecraft.getInstance().font,
            18
        );

        int defaultItemSize = dsl.integerOr("item_size", 16);
        requirePositive("item_size", defaultItemSize);
        SlotVisuals defaults = this.readVisuals(dsl, new SlotVisuals(List.of(), List.of(), null));
        for (DslNode layout : dsl.children()) {
            if (!layout.type().equals("highlight")) {
                this.configureLayout(layout, defaultItemSize, defaults);
            }
        }
        for (int slotId : this.positions.keySet()) {
            if (containerContext != null && (slotId < 0 || slotId >= containerContext.menu().slots.size())) {
                throw new IllegalArgumentException(
                    "Item slot layout references menu slot " + slotId + " but the menu has only "
                        + containerContext.menu().slots.size() + " slots"
                );
            }
        }
        dsl.finish(DSL, this);
    }

    private static List<UiElement.ElementRenderable> createRenderables(
        List<EntryDefinition> definitions
    ) {
        List<RenderableDefinition> renderables = definitions.stream()
            .map(definition -> {
                if (definition instanceof RenderableDefinition renderable) {
                    return renderable;
                }
                throw new IllegalArgumentException("item_slots layers only accept visual elements");
            })
            .toList();
        return UiElement.renderables(renderables);
    }

    private List<UiElement.ElementRenderable> layer(DslNode node, String name) {
        return this.visualCache.computeIfAbsent(node.block(name), ItemSlotGrid::createRenderables);
    }

    private SlotVisuals readVisuals(DslNode node, SlotVisuals defaults) {
        var background = node.hasBlock("background") ? this.layer(node, "background") : defaults.background();
        var highlights = node.children("highlight");
        if (highlights.size() > 1) {
            throw node.error("Only one highlight block is allowed per slot layout");
        }
        if (highlights.isEmpty()) {
            return new SlotVisuals(background, defaults.below(), defaults.above());
        }
        DslNode highlight = highlights.getFirst();
        var below = this.layer(highlight, "below");
        var above = this.layer(highlight, "above");
        highlight.finishBlock();
        return new SlotVisuals(background, below, above);
    }

    private void configureLayout(
        DslNode layout,
        int defaultItemSize,
        SlotVisuals defaults
    ) {
        String type = layout.type();
        if (!(type.equals("grid") || type.equals("line") || type.equals("column")
            || type.equals("point") || type.equals("slot"))) {
            throw new IllegalArgumentException("Unknown item slot layout '" + type + "'");
        }
        ItemSlotGroup group = null;
        if (!type.equals("slot")) {
            group = parseGroup(layout.text("group"));
            if (!this.map.has(group)) {
                throw new IllegalArgumentException("Item slot map has no group '" + group + "'");
            }
        }
        int x = layout.integer("x") + this.originX;
        int y = layout.integer("y") + this.originY;
        int itemSize = layout.integerOr("item_size", defaultItemSize);
        int width = dimension(layout, "width", itemSize + 2);
        int height = dimension(layout, "height", itemSize + 2);
        requirePositive("item_size", itemSize);
        requirePositive("width", width);
        requirePositive("height", height);
        int firstSlot = -1;
        switch (type) {
            case "grid" -> {
                int columns;
                if (layout.hasProperty("columns")) {
                    columns = layout.integer("columns");
                } else {
                    int rows = layout.integer("rows");
                    requirePositive("rows", rows);
                    columns = Math.max(1, Math.ceilDiv(this.map.get(group).size(), rows));
                }
                requirePositive("columns", columns);
                this.grid(group, x, y, columns, width, height, itemSize);
            }
            case "line" -> this.line(group, x, y, width, height, itemSize);
            case "column" -> this.column(group, x, y, width, height, itemSize);
            case "point" -> {
                int index = layout.integer("index");
                firstSlot = this.map.slot(group, index);
                this.point(group, index, x, y, width, height, itemSize);
            }
            case "slot" -> {
                firstSlot = layout.integer("index");
                this.slot(firstSlot, x, y, width, height, itemSize);
            }
            default -> throw new IllegalArgumentException("Unknown item slot layout '" + type + "'");
        }

        SlotVisuals style = this.readVisuals(layout, defaults);
        if (firstSlot >= 0) {
            this.visuals.put(firstSlot, style);
        } else {
            for (int index = 0; index < this.map.get(group).size(); index++) {
                this.visuals.put(this.map.get(group).slot(index), style);
            }
        }
        this.captureLayoutBounds(layout.id(), type, group, firstSlot);
        layout.finishBlock();
    }

    /** Actual slot layout geometry, also useful for navigation, debugging and inspection. */
    public Map<String, ItemSlotPos> layoutBounds() {
        return Map.copyOf(this.layoutBounds);
    }

    public String layoutId(int slotId) {
        return this.layoutBySlot.get(slotId);
    }

    private void captureLayoutBounds(String id, String type, ItemSlotGroup group, int firstSlot) {
        int count = type.equals("slot") || type.equals("point") ? 1 : this.map.get(group).size();
        int left = Integer.MAX_VALUE, top = Integer.MAX_VALUE;
        int right = Integer.MIN_VALUE, bottom = Integer.MIN_VALUE;
        for (int index = 0; index < count; index++) {
            int slotId = type.equals("slot") || type.equals("point")
                ? firstSlot : this.map.get(group).slot(index);
            ItemSlotPos pos = this.positions.get(slotId);
            if (pos == null) continue;
            this.layoutBySlot.put(slotId, id);
            left = Math.min(left, pos.x()); top = Math.min(top, pos.y());
            right = Math.max(right, pos.x() + pos.width());
            bottom = Math.max(bottom, pos.y() + pos.height());
        }
        if (left < right && top < bottom) {
            this.layoutBounds.put(id, new ItemSlotPos(left, top, right - left, bottom - top));
        }
    }

    private static int dimension(DslNode node, String name, int fallback) {
        return node.hasProperty(name) ? node.integer(name) : node.integerOr("size", fallback);
    }

    private static void requirePositive(String name, int value) {
        if (value <= 0) {
            throw new IllegalArgumentException("Item slot '" + name + "' must be greater than zero");
        }
    }

    private static ItemSlotGroup parseGroup(String name) {
        try {
            return ItemSlotGroup.valueOf(name.trim().replace('-', '_').toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unknown item slot group '" + name + "'", exception);
        }
    }

    public ItemSlotGrid grid(ItemSlotGroup group, int startX, int startY, int columns, int size) {
        return this.grid(group, startX, startY, columns, size, size);
    }

    public ItemSlotGrid grid(
        ItemSlotGroup group,
        int startX,
        int startY,
        int columns,
        int width,
        int height
    ) {
        return this.grid(group, startX, startY, columns, width, height,
            Math.max(1, Math.min(16, Math.min(width, height) - 2)));
    }

    public ItemSlotGrid grid(
        ItemSlotGroup group,
        int startX,
        int startY,
        int columns,
        int width,
        int height,
        int itemSize
    ) {
        ItemSlotSlice slice = map.get(group);

        for (int i = 0; i < slice.size(); i++) {
            int col = i % columns;
            int row = i / columns;
            positions.put(
                slice.slot(i),
                new ItemSlotPos(startX + col * width, startY + row * height, width, height, itemSize)
            );
        }

        return this;
    }

    public ItemSlotGrid line(ItemSlotGroup group, int startX, int startY, int size) {
        return this.line(group, startX, startY, size, size);
    }

    public ItemSlotGrid line(ItemSlotGroup group, int startX, int startY, int width, int height) {
        return this.line(
            group,
            startX,
            startY,
            width,
            height,
            Math.max(1, Math.min(16, Math.min(width, height) - 2))
        );
    }

    public ItemSlotGrid line(
        ItemSlotGroup group,
        int startX,
        int startY,
        int width,
        int height,
        int itemSize
    ) {
        ItemSlotSlice slice = map.get(group);

        for (int i = 0; i < slice.size(); i++) {
            positions.put(
                slice.slot(i),
                new ItemSlotPos(startX + i * width, startY, width, height, itemSize)
            );
        }

        return this;
    }

    public ItemSlotGrid column(ItemSlotGroup group, int startX, int startY, int size) {
        return this.column(group, startX, startY, size, size);
    }

    public ItemSlotGrid column(ItemSlotGroup group, int startX, int startY, int width, int height) {
        return this.column(
            group,
            startX,
            startY,
            width,
            height,
            Math.max(1, Math.min(16, Math.min(width, height) - 2))
        );
    }

    public ItemSlotGrid column(
        ItemSlotGroup group,
        int startX,
        int startY,
        int width,
        int height,
        int itemSize
    ) {
        ItemSlotSlice slice = map.get(group);

        for (int i = 0; i < slice.size(); i++) {
            positions.put(
                slice.slot(i),
                new ItemSlotPos(startX, startY + i * height, width, height, itemSize)
            );
        }

        return this;
    }

    public ItemSlotGrid point(ItemSlotGroup group, int localIndex, int x, int y) {
        return this.point(group, localIndex, x, y, 16, 16);
    }

    public ItemSlotGrid point(ItemSlotGroup group, int localIndex, int x, int y, int width, int height) {
        return this.point(
            group,
            localIndex,
            x,
            y,
            width,
            height,
            Math.max(1, Math.min(16, Math.min(width, height) - 2))
        );
    }

    public ItemSlotGrid point(
        ItemSlotGroup group,
        int localIndex,
        int x,
        int y,
        int width,
        int height,
        int itemSize
    ) {
        positions.put(map.slot(group, localIndex), new ItemSlotPos(x, y, width, height, itemSize));
        return this;
    }

    public ItemSlotGrid slot(int slotId, int x, int y, int width, int height, int itemSize) {
        positions.put(slotId, new ItemSlotPos(x, y, width, height, itemSize));
        return this;
    }

    public ItemSlotPos get(int slotId) {
        return positions.get(slotId);
    }

    public ItemSlotPos get(ItemSlotGroup group, int localIndex) {
        return get(map.slot(group, localIndex));
    }

    public boolean has(int slotId) {
        return positions.containsKey(slotId);
    }

    public Set<Integer> slotIds() {
        return Set.copyOf(this.positions.keySet());
    }

    public VanillaItemSlotLayer itemSlotLayer() {
        if (this.itemSlotLayer == null) {
            throw new IllegalStateException("This ItemSlotGrid was not created from a container DSL");
        }
        return this.itemSlotLayer;
    }

    public void deferItemRendering() {
        this.deferredItems = true;
    }

    @Override
    public void extractRenderState(
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY,
        float partialTick
    ) {
        if (this.previewItems != null) {
            boolean filled = this.previewItems.getAsBoolean();
            this.renderSlotBackgrounds(graphics, mouseX, mouseY, filled);
            Integer hovered = this.positions.entrySet().stream()
                .filter(entry -> {
                    ItemSlotPos p = entry.getValue();
                    return mouseX >= p.x() && mouseX < p.x() + p.width()
                        && mouseY >= p.y() && mouseY < p.y() + p.height();
                })
                .map(Map.Entry::getKey).findFirst().orElse(null);
            if (hovered != null) this.renderHighlight(graphics, hovered, false, filled);
            if (filled) {
                for (ItemSlotPos slot : this.positions.values()) {
                    int size = slot.itemSize();
                    Draw.image(PREVIEW_ITEM,
                        slot.x() + (slot.width() - size) / 2.0F,
                        slot.y() + (slot.height() - size) / 2.0F,
                        size, size).draw(graphics);
                }
            }
            if (hovered != null) this.renderHighlight(graphics, hovered, true, filled);
            return;
        }
        if (this.dsl == null || this.itemSlotLayer == null) {
            throw new IllegalStateException("Only DSL item_slots declarations can be extracted");
        }
        this.itemSlotLayer.updateHovered(this, mouseX, mouseY);
        this.renderSlotBackgrounds(graphics, mouseX, mouseY, false);
        if (this.deferredItems) {
            return;
        }
        this.itemSlotLayer.renderItemSlotMap(graphics, this);
        this.itemSlotLayer.renderHoveredItemSlot(graphics, this);
        this.itemSlotLayer.renderCarriedItem(graphics, mouseX, mouseY);
        this.itemSlotLayer.renderTooltip(graphics, this, mouseX, mouseY);
    }

    private void renderSlotBackgrounds(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean previewFilled) {
        for (var entry : this.visuals.entrySet()) {
            ItemSlotPos position = this.get(entry.getKey());
            if (position == null || entry.getValue().background().isEmpty()) {
                continue;
            }
            Slot slot = this.itemSlotLayer == null ? null
                : this.itemSlotLayer.getItemSlotAt(this, position.x() + position.width() / 2.0,
                    position.y() + position.height() / 2.0);
            boolean hovered = this.previewItems != null
                ? mouseX >= position.x() && mouseX < position.x() + position.width()
                    && mouseY >= position.y() && mouseY < position.y() + position.height()
                : slot != null && this.itemSlotLayer.getHoveredItemSlot() == slot;
            var scope = this.slotScope(entry.getKey(), position, slot, hovered, previewFilled);
            for (var background : entry.getValue().background()) {
                background.render(graphics, scope, position.x(), position.y());
            }
        }
    }

    void renderHighlight(GuiGraphicsExtractor graphics, int slotId, boolean above, boolean previewFilled) {
        ItemSlotPos position = this.get(slotId);
        if (position == null) {
            return;
        }
        SlotVisuals style = this.visuals.get(slotId);
        if (style == null || style.above() == null) {
            if (above) {
                ItemSlotHighlightRenderer.draw(graphics, position.x(), position.y(), position.width(), position.height());
            }
            return;
        }
        var layer = above ? style.above() : style.below();
        if (layer.isEmpty()) {
            return;
        }
        Slot slot = this.itemSlotLayer == null ? null : this.itemSlotLayer.getHoveredItemSlot();
        var scope = this.slotScope(slotId, position, slot, true, previewFilled);
        graphics.nextStratum();
        for (var visual : layer) {
            visual.render(graphics, scope, position.x(), position.y());
        }
        if (!above) {
            graphics.nextStratum();
        }
    }

    private UiCompiledDocument.DataContext slotScope(
        int slotId, ItemSlotPos position, @Nullable Slot slot, boolean hovered, boolean previewFilled
    ) {
        return new UiCompiledDocument.DataContext() {
            @Override
            public Object resolve(List<String> path) {
                return this.resolve(path, UiCompiledDocument.DataType.VALUE);
            }

            @Override
            public Object resolve(List<String> path, UiCompiledDocument.DataType type) {
                if (!path.isEmpty() && path.getFirst().equals("this")) {
                    if (path.size() != 2) {
                        throw new IllegalArgumentException("Unknown item slot DSL value: ${" + String.join(".", path) + "}");
                    }
                    return switch (path.get(1)) {
                        case "x" -> position.x();
                        case "y" -> position.y();
                        case "width", "w" -> position.width();
                        case "height", "h" -> position.height();
                        case "item_size" -> position.itemSize();
                        case "index" -> slotId;
                        case "disabled" -> ItemSlotGrid.this.dsl.context() instanceof DslContainerContext container
                            && container.menu() instanceof CrafterMenu crafter && crafter.isSlotDisabled(slotId);
                        case "active" -> ItemSlotGrid.this.previewItems != null || slot != null;
                        case "group" -> {
                            ItemSlotGroup group = ItemSlotGrid.this.map.findGroup(slotId);
                            yield group == null ? "custom" : group.name().toLowerCase(java.util.Locale.ROOT);
                        }
                        case "hovered" -> hovered;
                        case "focused" -> slot != null && ItemSlotGrid.this.itemSlotLayer.getFocusedItemSlot() == slot;
                        case "empty" -> ItemSlotGrid.this.previewItems != null
                            ? !previewFilled : slot == null || !slot.hasItem();
                        default -> throw new IllegalArgumentException(
                            "Unknown item slot DSL value: ${this." + path.get(1) + "}"
                        );
                    };
                }
                return ItemSlotGrid.this.dsl.data().resolve(path, type);
            }

            @Override
            public boolean contains(List<String> path) {
                return !path.isEmpty() && path.getFirst().equals("this")
                    || ItemSlotGrid.this.dsl.data().contains(path);
            }

            @Override
            public boolean suppliesMissingValues() {
                return ItemSlotGrid.this.dsl.data().suppliesMissingValues();
            }
        };
    }

    @Override
    public void closeDsl() {
        for (List<UiElement.ElementRenderable> renderables : this.visualCache.values()) {
            for (UiElement.ElementRenderable renderable : renderables) {
                renderable.close();
            }
        }
        this.visualCache.clear();
        this.visuals.clear();
    }
}

