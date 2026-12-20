package net.jr.experimental_features.dsl_editor;

import static net.jr.experimental_features.dsl_editor.DslEditorMetrics.size;

import net.jr.api.client.resource.Asset;
import net.jr.client.ui.container.DslContainerBridge;
import net.jr.client.runtime.context.SlotExecution;
import net.jr.client.ui.dsl.DslUiContext;
import net.jr.client.ui.dsl.ScreenEditorHooks;
import net.jr.client.ui.dsl.UiCompiledDocument;
import net.jr.client.ui.dsl.UiDocumentManager;
import net.jr.client.ui.dsl.UiDataUsageTracker;
import net.jr.client.ui.screen.DslScreenBridge;
import net.jr.mixin.accessors.ScreenAccesor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import java.util.Collections;
import java.util.IdentityHashMap;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Deque;

/** The normal screen stays alive; this is just an inspector and source editor layered over it. */
final class DslEditorOverlay implements ScreenEditorHooks.Listener {
    private static final int CYAN = 0xFF35D7FF;
    private static final int GREEN = 0xFF48D66D;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int PURPLE = 0xFFCC83FF;
    private static final int TEXT = 0xFFECEFF2;
    private static final int MUTED = 0xFF9BA4B0;
    private static final int RED = 0xFFFF6363;
    private static final int PANEL_WIDTH = size(340);
    private static final int TOOLBAR_HEIGHT = size(30);
    private static final int PREVIEW_TOOLBAR_HEIGHT = size(56);
    private static final int STATUS_HEIGHT = size(21);
    private static final int CANVAS_MARGIN = size(16);
    private static final int BUTTON_HEIGHT = size(20);
    private static final int SECTION_HEIGHT = size(20);
    private static final int TREE_ROW_HEIGHT = size(16);
    private static final int PROPERTY_ROW_HEIGHT = size(22);
    private static final int DATA_ROW_HEIGHT = size(18);
    private static final int PROPERTY_ROWS_OFFSET = size(36);
    private static final ButtonBounds SHOW_TOOLBAR = ButtonBounds.scaled(7, 5, 26);
    private static final ButtonBounds SAVE = ButtonBounds.scaled(7, 5, 65);
    private static final ButtonBounds RESTORE = ButtonBounds.scaled(77, 5, 83);
    private static final ButtonBounds UNDO = ButtonBounds.scaled(165, 5, 70);
    private static final ButtonBounds REDO = ButtonBounds.scaled(240, 5, 65);
    private static final ButtonBounds TOGGLE_INSPECTOR = ButtonBounds.scaled(310, 5, 96);
    private static final ButtonBounds HIDE_TOOLBAR = ButtonBounds.scaled(411, 5, 25);
    private static final ButtonBounds FILES = ButtonBounds.scaled(7, 31, 68);
    private static final ButtonBounds TOGGLE_DATA = ButtonBounds.scaled(80, 31, 122);
    private static final ButtonBounds TOGGLE_INTERACTION = ButtonBounds.scaled(207, 31, 122);
    private static final ButtonBounds MAIN_TAB = ButtonBounds.scaled(6, 31, 78);
    private static final ButtonBounds COMPILED_TAB = ButtonBounds.scaled(89, 31, 92);
    private static final ButtonBounds SOURCE_TAB = ButtonBounds.scaled(186, 31, 72);
    private static final float MIN_ZOOM = 0.20F;
    private static final float MAX_ZOOM = 5.0F;
    private static final int SELECTION_STROKE = 4;
    private static final int HANDLE = 28;

    private Screen screen;
    private final int slotId;
    private final DslEditorTree tree = new DslEditorTree();
    // Retained across F10 open/close: leaving edit mode must not discard the restore point.
    private static final Map<Asset, String> memoryBaseline = new LinkedHashMap<>();
    private static final Set<Asset> touched = new HashSet<>();
    private final Map<String, DslUiContext.ResolvedVisual> boxes = new LinkedHashMap<>();
    private final Map<String, String> widgetPropertyBindings = new HashMap<>();
    private DslUiContext<?> context;
    private UiCompiledDocument compiled;
    private String selectedId;
    private final Set<String> selectedIds = new LinkedHashSet<>();
    private String editingKey;
    private String editingValue = "";
    private int editingCursor;
    private UiDataUsageTracker.Usage editingData;
    private UiCompiledDocument.SourceLocation editingBranch;
    private String error = "";
    private String status = "F10 cierra el editor";
    private int compiledTreeScroll;
    private int sourceTreeScroll;
    private int propertiesScroll;
    private int dataScroll;
    private InspectorTab inspectorTab = InspectorTab.MAIN;
    private boolean structureExpanded = true;
    private boolean propertiesExpanded = true;
    private boolean dataExpanded = true;
    private boolean panelHidden;
    private boolean toolbarHidden;
    private Drag drag = Drag.NONE;
    private double dragStartX, dragStartY;
    private float startX, startY, startW, startH;
    private float editX, editY, editW, editH;
    private boolean dragDirty;
    private boolean selectionPending;
    private boolean selectionControl;
    private boolean selectionShift;
    private double panDragStartX, panDragStartY;
    private float panStartX, panStartY;
    private float zoom = 1.0F;
    private boolean viewInitialized;
    private float panX;
    private float panY;
    private double cursorX;
    private double cursorY;
    private final Deque<HistoryEntry> undo = new ArrayDeque<>();
    private final Deque<HistoryEntry> redo = new ArrayDeque<>();
    private int previewButton = -1;
    private boolean applyingHistory;

    DslEditorOverlay(Screen screen) {
        this.screen = screen;
        Integer activeSlot = SlotExecution.currentSlotIdOrNull();
        this.slotId = activeSlot == null ? 0 : activeSlot;
    }

    @Override
    public boolean matches(Screen current) {
        Integer activeSlot = SlotExecution.currentSlotIdOrNull();
        if (activeSlot != null && activeSlot != slotId) return false;
        // A resource override may rebuild the original Screen instance. Follow an equivalent
        // replacement, but never silently start editing a completely unrelated screen.
        if (current == this.screen) return true;
        if (current instanceof AbstractContainerScreen<?> nextContainer
                && this.screen instanceof AbstractContainerScreen<?> previousContainer
                && current.getClass() == this.screen.getClass()
                && nextContainer.getMenu() == previousContainer.getMenu()) {
            this.screen = current;
            return true;
        }
        DslUiContext<?> next = current == null ? null : findContext(current);
        if (current != null && this.screen != null && current.getClass() == this.screen.getClass()
                && next != null && (this.compiled == null
                || next.compiledDocument().source().equals(this.compiled.source()))) {
            this.screen = current;
            return true;
        }
        return false;
    }

    private static DslUiContext<?> findContext(Screen current) {
        if (current instanceof DslEditorPreviewScreen preview) return preview.context();
        if (current instanceof DslContainerBridge containers) {
            DslUiContext<?> container = containers.javaReforged$peekDslContainerContext();
            if (container != null) return container;
        }
        if (current instanceof DslScreenBridge screens) {
            return screens.javaReforged$peekDslContext();
        }
        return null;
    }

    private void inspect(Screen current) {
        DslUiContext<?> updated = findContext(current);
        this.context = updated;
        this.compiled = updated == null ? null : updated.compiledDocument();
        this.boxes.clear();
        this.widgetPropertyBindings.clear();
        Set<Object> known = Collections.newSetFromMap(new IdentityHashMap<>());
        if (updated != null) {
            known.addAll(updated.boundElements());
            for (DslUiContext.ResolvedVisual box : updated.resolvedVisuals()) {
                if (Float.isFinite(box.x()) && Float.isFinite(box.y())
                        && box.width() > 0 && box.height() > 0) this.boxes.put(box.id(), box);
            }
            this.tree.rebuild(this.compiled, this.context, this.boxes.keySet());
        } else this.tree.clear();
        // Real Java-owned widgets are visible even when they do not declare DSL properties.
        // They are inspectable but not written to .style/.container files.
        int index = 0;
        for (var child : current.children()) {
            if (!(child instanceof AbstractWidget widget) || known.contains(widget)) continue;
            String id = "@java/" + index++;
            this.boxes.put(id, new DslUiContext.ResolvedVisual(id, widget.getX(), widget.getY(),
                widget.getWidth(), widget.getHeight()));
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("message", widget.getMessage().getString());
            properties.put("visible", widget.visible);
            properties.put("active", widget.active);
            properties.put("x", widget.getX()); properties.put("y", widget.getY());
            properties.put("width", widget.getWidth()); properties.put("height", widget.getHeight());
            String property = updated == null ? null : updated.widgetPropertyBinding(widget);
            if (property != null) this.widgetPropertyBindings.put(id, property);
            this.tree.addRuntimeWidget(id, widget.getClass().getSimpleName(), properties,
                this.documentPropertyLocations(property));
        }
    }

    @Override
    public void before(Screen current, GuiGraphicsExtractor graphics) {
        if (current instanceof DslEditorPreviewScreen preview) {
            preview.preparePreview();
        }
        this.updateView();
        if (current instanceof DslEditorPreviewScreen preview) {
            boolean overEditor = this.cursorY < this.topBar()
                || this.cursorY >= this.canvasBottom() || this.cursorX >= this.canvasRight();
            preview.pointer(overEditor ? -1 : this.logicalX(this.cursorX),
                overEditor ? -1 : this.logicalY(this.cursorY));
        }
        // Drawn into ScreenFramebufferPass BEFORE the regular screen, not via a new FBO.
        graphics.fill(0, 0, current.width, current.height, 0x80000000);
        graphics.enableScissor(0, this.topBar(), this.canvasRight(), this.canvasBottom());
        graphics.pose().pushMatrix();
        graphics.pose().translate(this.panX, this.panY);
        graphics.pose().scale(this.zoom, this.zoom);
    }

    @Override
    public void after(Screen current, GuiGraphicsExtractor graphics) {
        graphics.pose().popMatrix();
        if (current instanceof DslEditorPreviewScreen preview) {
            try (var ignored = preview.usePreviewLayout()) {
                this.inspect(current);
            }
        } else {
            this.inspect(current);
        }
        this.drawScreenBounds(graphics);
        for (String id : this.selectedIds) {
            if (this.boxes.containsKey(id) && !id.equals(this.selectedId)) {
                this.drawSelection(graphics, id, GREEN, false);
            }
        }
        if (this.selectedId != null && this.boxes.containsKey(this.selectedId)) {
            this.drawSelection(graphics, this.selectedId, CYAN, true);
        }
        if (this.drag != Drag.NONE && this.drag != Drag.PAN) this.drawDragDelta(graphics);
        graphics.disableScissor();
        if (toolbarHidden) {
            this.button(graphics, SHOW_TOOLBAR, "+");
        } else {
            this.fill(graphics, 0, 0, current.width, this.topBar(), 0xEC1A1E25);
            this.button(graphics, SAVE, "Guardar");
            this.button(graphics, RESTORE, "Restaurar");
            this.button(graphics, UNDO, "Deshacer");
            this.button(graphics, REDO, "Rehacer");
            this.button(graphics, TOGGLE_INSPECTOR, this.panelHidden ? "Inspector" : "Ocultar");
            this.button(graphics, HIDE_TOOLBAR, "-");
            this.labelInWidth(graphics, this.context == null ? "Widgets Java (sin DSL)" : this.compiled.source().toString(),
                size(442), size(11), current.width - size(449), MUTED);
            if (current instanceof DslEditorPreviewScreen preview) {
                this.button(graphics, FILES, "Archivos");
                this.button(graphics, TOGGLE_DATA, preview.sampleData() ? "Datos: sí" : "Datos: no");
                this.button(graphics, TOGGLE_INTERACTION, preview.interactive() ? "Interacción: sí" : "Interacción: no");
            }
        }
        if (!this.panelHidden) this.drawInspector(graphics);
        this.fill(graphics, 0, this.canvasBottom(), current.width, current.height, 0xD51A1E25);
        String message = error.isBlank()
            ? status + " · " + this.previewWidth() + " × " + this.previewHeight()
                + " · zoom " + Math.round(this.zoom / this.nativeScale() * 100.0F) + "%"
            : error;
        this.labelInWidth(graphics, message, size(7), current.height - size(15), current.width - size(14),
            error.isBlank() ? MUTED : RED);
    }

    @Override
    public boolean fullWindowViewport() {
        return this.slotId == 0;
    }

    @Override
    public Screen editedScreen() {
        return this.screen;
    }

    @Override
    public void resourcesReloaded() {
        memoryBaseline.clear();
        touched.clear();
        undo.clear();
        redo.clear();
        editingKey=null;
        editingData=null;
        editingBranch=null;
        error="";
        status="Recargado desde el resource pack";
    }

    private int topBar() {
        return toolbarHidden ? 0 : this.screen instanceof DslEditorPreviewScreen ? PREVIEW_TOOLBAR_HEIGHT : TOOLBAR_HEIGHT;
    }

    private int canvasRight() {
        return this.panelHidden ? this.screen.width : Math.max(0, this.screen.width - PANEL_WIDTH);
    }

    private int canvasBottom() {
        return Math.max(0, this.screen.height - STATUS_HEIGHT);
    }

    private void drawScreenBounds(GuiGraphicsExtractor graphics) {
        int left = Math.round(this.viewX(0));
        int top = Math.round(this.viewY(0));
        int right = Math.round(this.viewX(this.previewWidth()));
        int bottom = Math.round(this.viewY(this.previewHeight()));
        int stroke = size(1);
        this.fill(graphics, left - stroke, top - stroke, right + stroke, top, MUTED);
        this.fill(graphics, left - stroke, bottom, right + stroke, bottom + stroke, MUTED);
        this.fill(graphics, left - stroke, top, left, bottom, MUTED);
        this.fill(graphics, right, top, right + stroke, bottom, MUTED);
    }

    private void drawInspector(GuiGraphicsExtractor graphics) {
        int left = Math.max(0, this.screen.width - PANEL_WIDTH);
        int top = topBar();
        this.fill(graphics, left, top, this.screen.width, this.canvasBottom(), 0xEC171A20);
        this.fill(graphics, left, top, this.screen.width, top + size(28), 0xF62A3039);
        this.label(graphics, "Inspector DSL", left + size(9), top + size(10), WHITE);
        this.button(graphics, this.closeInspectorButton(top), "X");
        this.inspectorTab(graphics, MAIN_TAB.offset(left, top), "Principal", InspectorTab.MAIN);
        this.inspectorTab(graphics, COMPILED_TAB.offset(left, top), "Compilado", InspectorTab.COMPILED);
        this.inspectorTab(graphics, SOURCE_TAB.offset(left, top), "Fuente", InspectorTab.SOURCE);
        InspectorLayout layout = inspectorLayout();
        if (this.inspectorTab != InspectorTab.MAIN) {
            String title = this.inspectorTab == InspectorTab.SOURCE ? "Árbol fuente" : "Instancias compiladas";
            section(graphics, left, layout.structureHeader(), title, structureExpanded);
            List<DslEditorTree.Node> nodes = this.activeStructureNodes();
            if (structureExpanded) {
                int scroll = this.activeTreeScroll();
                int rows = Math.max(1, layout.structureHeight() / TREE_ROW_HEIGHT);
                for (int i = scroll; i < Math.min(nodes.size(), scroll + rows); i++) {
                    DslEditorTree.Node node = nodes.get(i);
                    int y = layout.structureTop() + (i - scroll) * TREE_ROW_HEIGHT;
                    if (node.id().equals(selectedId)) this.fill(graphics, left + size(4), y,
                        this.screen.width - size(4), y + TREE_ROW_HEIGHT, 0x9A236E9C);
                    int color = this.compiled != null && node.source().source().equals(this.compiled.source()) ? (node.visible() ? TEXT : MUTED) : PURPLE;
                    int labelX = left + size(8) + Math.min(12, node.depth()) * size(10);
                    this.labelInWidth(graphics, node.type() + "  " + node.id(), labelX, y + size(4),
                        this.screen.width - size(4) - labelX, color);
                }
            }
        } else {
            section(graphics, left, layout.propertiesHeader(), "Propiedades y variables", propertiesExpanded);
            DslEditorTree.Node node = tree.node(selectedId);
            if (propertiesExpanded) {
                if (node == null) {
                    this.label(graphics, "Selecciona una instancia", left + size(9), layout.propertiesTop() + size(7), MUTED);
                } else {
                    int labelX = left + size(9);
                    int labelWidth = this.screen.width - size(5) - labelX;
                    this.labelInWidth(graphics, node.id(), labelX, layout.propertiesTop() + size(4), labelWidth, CYAN);
                    this.labelInWidth(graphics, node.source().source() + " @ " + node.source().line(),
                        labelX, layout.propertiesTop() + size(19), labelWidth,
                        this.compiled != null && node.source().source().equals(this.compiled.source()) ? MUTED : PURPLE);
                    int py = layout.propertiesTop() + PROPERTY_ROWS_OFFSET;
                    List<ValueRow> props = propertyRows();
                    int available = Math.max(0, (layout.propertiesTop() + layout.propertiesHeight() - py) / PROPERTY_ROW_HEIGHT);
                    for (int i = propertiesScroll; i < Math.min(props.size(), propertiesScroll + available); i++) {
                        ValueRow entry = props.get(i);
                        int row = i - propertiesScroll;
                        int y = py + row * PROPERTY_ROW_HEIGHT;
                        this.fill(graphics, left + size(6), y, this.screen.width - size(5), y + size(20),
                            i % 2 == 0 ? 0xB02D333C : 0x88303941);
                        String key = entry.label();
                        boolean editable = entry.location() != null && entry.location().editable();
                        int keyX = left + size(11) + entry.depth() * size(10);
                        int valueX = left + size(147);
                        this.labelInWidth(graphics, this.propertyLabel(key), keyX, y + size(6),
                            valueX - size(6) - keyX, editable ? PURPLE : MUTED);
                        boolean branchEditing = entry.location()!=null && entry.location().equals(editingBranch);
                        boolean propertyEditing = editingKey!=null && editingKey.equals(key) && entry.depth()==0;
                        boolean editing = branchEditing || propertyEditing;
                        String value = editing ? editorDisplay(28) : entry.value();
                        if ("true".equals(value) || "false".equals(value)) {
                            this.fill(graphics, left + size(148), y + size(3), left + size(185), y + size(18),
                                value.equals("true") ? 0xFF146B60 : 0xFF494D55);
                            this.fill(graphics, value.equals("true") ? left + size(169) : left + size(151),
                                y + size(5), value.equals("true") ? left + size(183) : left + size(165), y + size(16), WHITE);
                        } else this.labelInWidth(graphics, value, valueX, y + size(6),
                            this.screen.width - size(5) - valueX,
                            (key.equals(editingKey) || editing) && !this.error.isEmpty() ? RED : TEXT);
                    }
                }
            }
            section(graphics, left, layout.dataHeader(), "Datos .data consumidos", dataExpanded);
            if (dataExpanded) {
                List<DataValueRow> usages = dataRows();
                int rows = Math.max(1, layout.dataHeight() / DATA_ROW_HEIGHT);
                for (int i = dataScroll; i < Math.min(usages.size(), dataScroll + rows); i++) {
                    DataValueRow usage = usages.get(i);
                    int y = layout.dataTop() + (i - dataScroll) * DATA_ROW_HEIGHT;
                    this.fill(graphics, left + size(6), y, this.screen.width - size(5), y + size(17),
                        i % 2 == 0 ? 0xB02D333C : 0x88303941);
                    UiCompiledDocument.SourceLocation location = usage.location();
                    boolean editable = location != null && location.editable();
                    boolean branchEditing=location!=null && location.equals(editingBranch);
                    String value = branchEditing || (usage.usage()!=null && sameData(editingData,usage.usage()))
                        ? editorDisplay(17) : usage.value();
                    int labelX = left + size(10) + usage.depth() * size(10);
                    int valueX = left + size(220);
                    this.labelInWidth(graphics, usage.label(), labelX, y + size(5),
                        valueX - size(6) - labelX, editable ? PURPLE : MUTED);
                    this.labelInWidth(graphics, value, valueX, y + size(5),
                        this.screen.width - size(5) - valueX, editable ? TEXT : MUTED);
                }
                if (usages.isEmpty()) this.label(graphics, "Aún no se registraron lecturas",
                    left + size(9), layout.dataTop() + size(7), MUTED);
            }
        }
        if (!error.isBlank()) this.labelInWidth(graphics, error, left + size(8), this.screen.height - size(38),
            this.screen.width - left - size(16), RED);
    }

    private void inspectorTab(GuiGraphicsExtractor graphics, ButtonBounds bounds, String label, InspectorTab tab) {
        boolean active = this.inspectorTab == tab;
        int x = bounds.x();
        int y = bounds.y();
        int right = x + bounds.width();
        int bottom = y + BUTTON_HEIGHT;
        this.fill(graphics, x, y, right, bottom, active ? 0xFF343C47 : 0xFF22272F);
        this.fill(graphics, x, active ? y : bottom - size(1), right, active ? y + size(2) : bottom,
            active ? CYAN : 0xFF4A525E);
        this.buttonLabel(graphics, bounds, label, active ? WHITE : MUTED);
    }

    private void section(GuiGraphicsExtractor graphics, int left, int y, String title, boolean expanded) {
        this.fill(graphics, left + size(3), y, this.screen.width - size(3), y + SECTION_HEIGHT, 0xF22A3039);
        this.label(graphics, expanded ? "▼" : "▶", left + size(8), y + size(6), CYAN);
        this.label(graphics, title, left + size(24), y + size(6), TEXT);
    }

    private InspectorLayout inspectorLayout() {
        int top = topBar() + size(54);
        int usable = Math.max(size(30), this.canvasBottom() - top);
        if (this.inspectorTab != InspectorTab.MAIN) {
            int structure = structureExpanded ? Math.max(0, usable - SECTION_HEIGHT) : 0;
            return new InspectorLayout(top, top + SECTION_HEIGHT, structure,
                top, top, 0, top, top, 0);
        }
        int bodies = Math.max(0, usable - 2 * SECTION_HEIGHT);
        int properties;
        int data;
        if (propertiesExpanded && dataExpanded) {
            properties = Math.round(bodies * 0.58F);
            data = bodies - properties;
        } else if (propertiesExpanded) {
            properties = bodies;
            data = 0;
        } else {
            properties = 0;
            data = dataExpanded ? bodies : 0;
        }
        int propertiesHeader = top;
        int propertiesTop = propertiesHeader + SECTION_HEIGHT;
        int dataHeader = propertiesTop + properties;
        int dataTop = dataHeader + SECTION_HEIGHT;
        return new InspectorLayout(top, top, 0, propertiesHeader,
            propertiesTop, properties, dataHeader, dataTop, data);
    }

    private List<Map.Entry<String, Object>> properties() {
        DslEditorTree.Node node = tree.node(selectedId);
        if (node == null) return List.of();
        Map<String, Object> map = new LinkedHashMap<>(node.properties());
        DslUiContext.ResolvedVisual visual = boxes.get(selectedId);
        if (visual != null) {
            map.put("x", drag != Drag.NONE ? editX : originalLiteral("x", visual.x()));
            map.put("y", drag != Drag.NONE ? editY : originalLiteral("y", visual.y()));
            map.put("w", drag != Drag.NONE ? editW : originalLiteral("w", visual.width()));
            map.put("h", drag != Drag.NONE ? editH : originalLiteral("h", visual.height()));
        }
        return new ArrayList<>(map.entrySet());
    }

    private List<ValueRow> propertyRows() {
        List<ValueRow> rows=new ArrayList<>();
        for (Map.Entry<String,Object> entry:properties()) {
            UiCompiledDocument.SourceLocation raw=propertyLocation(entry.getKey());
            rows.add(new ValueRow(entry.getKey(),String.valueOf(entry.getValue()),
                raw!=null && raw.editable()?raw:null,0));
            appendConditionalRows(rows,raw);
        }
        return rows;
    }

    private void appendConditionalRows(List<ValueRow> rows,UiCompiledDocument.SourceLocation location) {
        DslConditionalValueTree.Details details=DslConditionalValueTree.inspect(location);
        if (details==null) return;
        rows.add(new ValueRow("condición",details.condition(),null,1));
        for (DslConditionalValueTree.Branch branch:details.branches()) {
            rows.add(new ValueRow("↳ "+branch.name(),branch.value(),
                branch.editable()?branch.location():null,branch.depth()+1));
        }
    }

    private float originalLiteral(String property, float fallback) {
        UiCompiledDocument.SourceLocation location = editableLocation(property);
        if (location == null) return fallback;
        String source = UiDocumentManager.getInstance().sourceText(location.source()).orElse("");
        Float value = DslSourceEditor.numericAt(source, location.line(), location.column());
        return value == null ? fallback : value;
    }

    private String owner() {
        return owner(this.selectedId);
    }

    private static String owner(String id) {
        return id != null && id.contains("/slot/")
            ? id.substring(0, id.indexOf("/slot/")) : id;
    }

    private UiCompiledDocument.SourceLocation editableLocation(String key) {
        return editableLocation(this.selectedId, key);
    }

    private UiCompiledDocument.SourceLocation editableLocation(String id, String key) {
        UiCompiledDocument.SourceLocation found=propertyLocation(id, key);
        return found!=null && found.editable() ? found : null;
    }

    private UiCompiledDocument.SourceLocation propertyLocation(String key) {
        return propertyLocation(this.selectedId, key);
    }

    private UiCompiledDocument.SourceLocation propertyLocation(String id, String key) {
        String owner = owner(id);
        if (compiled == null || owner == null) return null;
        if (owner.startsWith("@source/") && key.equals("value")) {
            DslEditorTree.Node sourceNode=tree.node(owner);
            return sourceNode==null?null:sourceNode.source();
        }
        var locations = owner.startsWith("@java/")
            ? this.documentPropertyLocations(this.widgetPropertyBindings.get(owner))
            : compiled.propertyLocations(owner);
        String sourceKey = DslEditorTree.sourceKey(locations, key);
        return sourceKey == null ? null : locations.get(sourceKey);
    }

    private Map<String, UiCompiledDocument.SourceLocation> documentPropertyLocations(String property) {
        if (property == null || this.compiled == null) return Map.of();
        Map<String, UiCompiledDocument.SourceLocation> locations = new LinkedHashMap<>();
        this.compiled.propertyLocations("$document").forEach((key, location) -> {
            if (key.equals(property) || key.startsWith(property + ".")) locations.put(key, location);
        });
        return locations;
    }

    private String propertyLabel(String key) {
        String property = this.widgetPropertyBindings.get(this.selectedId);
        if (property != null && key.startsWith(property + ".")) {
            return "config." + key.substring(property.length() + 1);
        }
        return key.startsWith("arguments.") ? key.substring("arguments.".length()) : key;
    }

    private void drawSelection(
            GuiGraphicsExtractor g,
            String id,
            int accent,
            boolean active
    ) {
        DslUiContext.ResolvedVisual box = boxes.get(id);
        boolean draggingActive = active && drag != Drag.NONE && drag != Drag.PAN && drag != Drag.MOVE;
        boolean draggingSelection = drag == Drag.MOVE && selectedIds.contains(id);
        float moveX = editX - startX;
        float moveY = editY - startY;
        float logicalX = draggingActive ? editX
            : draggingSelection && canMoveX(id) ? box.x() + moveX : box.x();
        float logicalY = draggingActive ? editY
            : draggingSelection && canMoveY(id) ? box.y() + moveY : box.y();
        float logicalWidth = draggingActive ? editW : box.width();
        float logicalHeight = draggingActive ? editH : box.height();
        int l = Math.round(this.viewX(logicalX));
        int t = Math.round(this.viewY(logicalY));
        int r = Math.round(this.viewX(logicalX + logicalWidth));
        int b = Math.round(this.viewY(logicalY + logicalHeight));
        if (r <= l || b <= t) return;
        this.selectionOutline(g, l, t, r, b, WHITE);
        int stroke = SELECTION_STROKE;
        if (r - l >= stroke * 3 && b - t >= stroke * 3) {
            this.selectionOutline(g, l + stroke, t + stroke, r - stroke, b - stroke, accent);
        }
        if (!active) return;
        if (isReadOnly()) return;
        boolean left = canResizeLeft();
        boolean right = canResizeRight();
        boolean top = canResizeTop();
        boolean bottom = canResizeBottom();
        if (left && top) handle(g,l,t,accent);
        if (right && top) handle(g,r,t,accent);
        if (left && bottom) handle(g,l,b,accent);
        if (right && bottom) handle(g,r,b,accent);
        if (top) handle(g,(l+r)/2,t,accent);
        if (bottom) handle(g,(l+r)/2,b,accent);
        if (left) handle(g,l,(t+b)/2,accent);
        if (right) handle(g,r,(t+b)/2,accent);
    }

    private boolean isReadOnly() {
        return editableLocation("x") == null && editableLocation("y") == null
            && editableLocation("w") == null && editableLocation("h") == null;
    }

    private boolean canMoveX() { return editableLocation("x") != null; }
    private boolean canMoveY() { return editableLocation("y") != null; }
    private boolean canMoveX(String id) { return editableLocation(id, "x") != null; }
    private boolean canMoveY(String id) { return editableLocation(id, "y") != null; }
    private boolean canResizeLeft() { return canMoveX() && editableLocation("w") != null; }
    private boolean canResizeRight() { return editableLocation("w") != null; }
    private boolean canResizeTop() { return canMoveY() && editableLocation("h") != null; }
    private boolean canResizeBottom() { return editableLocation("h") != null; }

    private void selectionOutline(GuiGraphicsExtractor g, int l, int t, int r, int b, int color) {
        int stroke = Math.min(SELECTION_STROKE, (Math.min(r - l, b - t) + 1) / 2);
        fill(g, l, t, r, t + stroke, color);
        fill(g, l, b - stroke, r, b, color);
        fill(g, l, t + stroke, l + stroke, b - stroke, color);
        fill(g, r - stroke, t + stroke, r, b - stroke, color);
    }

    private void handle(GuiGraphicsExtractor g, int x, int y, int accent) {
        int half = HANDLE / 2;
        int inner = half - SELECTION_STROKE;
        fill(g, x - half, y - half, x + half, y + half, WHITE);
        fill(g, x - inner, y - inner, x + inner, y + inner, accent);
    }

    private void button(GuiGraphicsExtractor g, ButtonBounds bounds, String label) {
        int x = bounds.x();
        int y = bounds.y();
        int right = x + bounds.width();
        fill(g, x, y, right, y + BUTTON_HEIGHT, 0xFF373D47);
        fill(g, x, y, right, y + size(1), CYAN);
        this.buttonLabel(g, bounds, label, TEXT);
    }

    private void buttonLabel(GuiGraphicsExtractor graphics, ButtonBounds bounds, String label, int color) {
        var font = Minecraft.getInstance().font;
        int padding = size(5);
        int y = bounds.y() + (BUTTON_HEIGHT - DslEditorMetrics.textHeight(font)) / 2;
        this.labelInWidth(graphics, label, bounds.x() + padding, y, bounds.width() - 2 * padding, color);
    }

    private ButtonBounds closeInspectorButton(int top) {
        return new ButtonBounds(this.screen.width - size(27), top + size(4), size(20));
    }

    private void labelInWidth(GuiGraphicsExtractor g, String value, int x, int y, int width, int color) {
        var font = Minecraft.getInstance().font;
        String fitted = DslEditorMetrics.fitText(font, value, width);
        DslEditorMetrics.drawText(g, font, Component.literal(fitted), x, y, color);
    }

    private void label(GuiGraphicsExtractor g, String value, int x, int y, int color) {
        DslEditorMetrics.drawText(g, Minecraft.getInstance().font, Component.literal(value), x, y, color);
    }
    private void fill(GuiGraphicsExtractor g, int l,int t,int r,int b,int color) {
        if (r > l && b > t) g.fill(l,t,r,b,color);
    }
    private record ButtonBounds(int x, int y, int width) {
        private static ButtonBounds scaled(int x, int y, int width) {
            return new ButtonBounds(size(x), size(y), size(width));
        }

        private ButtonBounds offset(int x, int y) {
            return new ButtonBounds(this.x + x, this.y + y, this.width);
        }

        private boolean contains(double x, double y) {
            return x >= this.x && x < this.x + this.width && y >= this.y && y < this.y + BUTTON_HEIGHT;
        }
    }

    private String editorDisplay(int max) {
        int cursor=clamp(this.editingCursor,0,this.editingValue.length());
        String text=this.editingValue.substring(0,cursor)+"|"+this.editingValue.substring(cursor);
        if (text.length()<=max) return text;
        int start=clamp(cursor-max/2,0,Math.max(0,text.length()-max));
        String visible=text.substring(start,Math.min(text.length(),start+max));
        if (start>0 && visible.length()>1) visible="…"+visible.substring(1);
        if (start+max<text.length() && visible.length()>1)
            visible=visible.substring(0,visible.length()-1)+"…";
        return visible;
    }

    @Override
    public boolean mouseButton(Screen s, double x, double y, int button, int action) {
        this.cursorX = x;
        this.cursorY = y;
        if (action == GLFW.GLFW_RELEASE) {
            if (s instanceof DslEditorPreviewScreen preview && button == this.previewButton) {
                this.previewButton = -1;
                try (var ignored = preview.usePreviewLayout()) {
                    preview.mouseReleased(this.previewMouseEvent(x, y, button));
                }
                return true;
            }
            if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && drag == Drag.PAN) {
                drag = Drag.NONE;
                dragDirty = false;
                return true;
            }
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                boolean changed = dragDirty;
                if (drag != Drag.NONE) finishDrag();
                if (selectionPending && !changed) {
                    applySelectionAt(x, y, selectionControl, selectionShift);
                }
                selectionPending = false;
                selectionControl = false;
                selectionShift = false;
            }
            return true;
        }
        if (action != GLFW.GLFW_PRESS) return true;
        if (toolbarHidden && SHOW_TOOLBAR.contains(x, y)) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) toolbarHidden=false;
            return true;
        }
        if (!toolbarHidden && y < this.topBar()) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                if (SAVE.contains(x, y)) save();
                else if (RESTORE.contains(x, y)) restore();
                else if (UNDO.contains(x, y)) undo();
                else if (REDO.contains(x, y)) redo();
                else if (TOGGLE_INSPECTOR.contains(x, y)) panelHidden = !panelHidden;
                else if (HIDE_TOOLBAR.contains(x, y)) toolbarHidden = true;
                else if (s instanceof DslEditorPreviewScreen preview) {
                    if (FILES.contains(x, y)) preview.onClose();
                    else if (TOGGLE_DATA.contains(x, y)) {
                        this.previewButton = -1;
                        preview.toggleData();
                    } else if (TOGGLE_INTERACTION.contains(x, y)) {
                        this.previewButton = -1;
                        preview.toggleInteraction();
                    }
                }
            }
            return true;
        }
        if (y >= this.canvasBottom()) return true;
        if (s instanceof DslEditorPreviewScreen preview && preview.interactive()
                && (this.panelHidden || x < Math.max(0, s.width - PANEL_WIDTH))) {
            try (var ignored = preview.usePreviewLayout()) {
                if (preview.mouseClicked(this.previewMouseEvent(x, y, button), false)) this.previewButton = button;
            }
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            if (!panelHidden && x >= Math.max(0, s.width - PANEL_WIDTH)) {
                return true;
            }
            drag = Drag.PAN;
            panDragStartX = x;
            panDragStartY = y;
            panStartX = panX;
            panStartY = panY;
            dragDirty = false;
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return true;
        if (!panelHidden && x >= Math.max(0,s.width-PANEL_WIDTH)) {
            inspectorClick(x,y);
            return true;
        }
        selectionPending = true;
        selectionControl = modifierDown(
                GLFW.GLFW_KEY_LEFT_CONTROL,
                GLFW.GLFW_KEY_RIGHT_CONTROL
        );
        selectionShift = modifierDown(
                GLFW.GLFW_KEY_LEFT_SHIFT,
                GLFW.GLFW_KEY_RIGHT_SHIFT
        );
        dragDirty = false;
        if (selectedId != null && !isReadOnly()) {
            Drag hit = hitHandle(x,y);
            if (hit != Drag.NONE) {
                beginDrag(hit,this.logicalX(x),this.logicalY(y));
                return true;
            }
        }
        double logicalX = this.logicalX(x);
        double logicalY = this.logicalY(y);
        var anchor = this.selectedIds.stream().map(this.boxes::get)
            .filter(box -> box != null && contains(box, logicalX, logicalY))
            .min(Comparator.comparingDouble(box -> box.width() * box.height())).orElse(null);
        if (anchor != null && this.selectedIds.stream().anyMatch(id -> canMoveX(id) || canMoveY(id))) {
            if (!anchor.id().equals(this.selectedId)) this.activateSelection(anchor.id());
            this.beginDrag(Drag.MOVE, logicalX, logicalY);
        }
        return true;
    }

    private void applySelectionAt(double x, double y, boolean control, boolean shift) {
        double logicalX = this.logicalX(x);
        double logicalY = this.logicalY(y);
        List<String> path = this.selectionPathAt(logicalX, logicalY);
        if (path.isEmpty()) {
            this.clearSelection();
            drag = Drag.NONE;
        } else if (control && shift) {
            path.reversed().stream().filter(this.selectedIds::contains).findFirst().ifPresent(this::removeSelection);
        } else if (control) {
            this.addSelection(path.getFirst());
        } else if (shift) {
            this.selectOnly(path.getLast());
        } else {
            int current = this.selectedId == null ? -1 : path.indexOf(this.selectedId);
            int next = (current + 1) % path.size();
            this.selectOnly(path.get(next));
        }
    }

    private List<String> selectionPathAt(double x, double y) {
        Map<String, List<String>> hits = new LinkedHashMap<>();
        Set<String> ancestors = new HashSet<>();
        for (var box : this.boxes.values()) {
            if (!contains(box, x, y)) continue;
            List<String> path = this.selectionPath(box, x, y);
            hits.put(box.id(), path);
            ancestors.addAll(path.subList(0, path.size() - 1));
        }
        return hits.entrySet().stream()
            .filter(hit -> !ancestors.contains(hit.getKey()))
            .min(Comparator.comparingDouble(hit -> {
                var box = this.boxes.get(hit.getKey());
                return box.width() * box.height();
            }))
            .map(Map.Entry::getValue).orElseGet(List::of);
    }

    private List<String> selectionPath(DslUiContext.ResolvedVisual box, double x, double y) {
        Deque<String> path = new ArrayDeque<>();
        path.addFirst(box.id());
        Set<String> visited = new HashSet<>();
        visited.add(box.id());
        String parent = this.selectionParent(box.id());
        while (parent != null && visited.add(parent)) {
            var parentBox = this.boxes.get(parent);
            if (parentBox != null && contains(parentBox, x, y)
                    && (parent.equals(box.selectionParent()) || this.hasDeclaredGeometry(parent))) {
                path.addFirst(parent);
            }
            parent = this.selectionParent(parent);
        }
        return List.copyOf(path);
    }

    private String selectionParent(String id) {
        var box = this.boxes.get(id);
        if (box != null && box.selectionParent() != null) return box.selectionParent();
        var node = this.tree.node(id);
        return node == null ? null : node.parent();
    }

    private boolean hasDeclaredGeometry(String id) {
        return this.propertyLocation(id, "x") != null || this.propertyLocation(id, "y") != null
            || this.propertyLocation(id, "w") != null || this.propertyLocation(id, "h") != null;
    }

    private static boolean contains(DslUiContext.ResolvedVisual box, double x, double y) {
        return x >= box.x() && x < box.x() + box.width()
            && y >= box.y() && y < box.y() + box.height();
    }

    private MouseButtonEvent previewMouseEvent(double x, double y, int button) {
        return new MouseButtonEvent(this.logicalX(x), this.logicalY(y), new MouseButtonInfo(button, 0));
    }

    private void selectOnly(String id) {
        this.selectedIds.clear();
        this.selectedIds.add(id);
        this.activateSelection(id);
    }

    private void addSelection(String id) {
        // Reinsert it so iteration order also represents selection recency.
        this.selectedIds.remove(id);
        this.selectedIds.add(id);
        this.activateSelection(id);
    }

    private void removeSelection(String id) {
        if (!this.selectedIds.remove(id)) {
            return;
        }
        if (id.equals(this.selectedId)) {
            String next = null;
            for (String candidate : this.selectedIds) {
                next = candidate;
            }
            if (next == null) {
                this.clearSelection();
            } else {
                this.activateSelection(next);
            }
        }
    }

    private void activateSelection(String id) {
        this.selectedId = id;
        this.panelHidden = false;
        this.propertiesScroll = 0;
        this.editingKey = null;
        this.editingData = null;
        this.editingBranch = null;
        this.error = "";
    }

    private void clearSelection() {
        this.selectedIds.clear();
        this.selectedId = null;
        this.editingKey = null;
        this.editingData = null;
        this.editingBranch = null;
    }

    private static boolean modifierDown(int leftKey, int rightKey) {
        long window = Minecraft.getInstance().getWindow().handle();
        return GLFW.glfwGetKey(window, leftKey) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(window, rightKey) == GLFW.GLFW_PRESS;
    }

    private void inspectorClick(double x, double y) {
        int top = topBar();
        int left = Math.max(0, this.screen.width - PANEL_WIDTH);
        if (this.closeInspectorButton(top).contains(x, y)) {
            panelHidden = true; editingKey = null; editingData = null; editingBranch = null; error = "";
            return;
        }
        if (MAIN_TAB.offset(left, top).contains(x, y)) {
            this.selectInspectorTab(InspectorTab.MAIN);
            return;
        }
        if (COMPILED_TAB.offset(left, top).contains(x, y)) {
            this.selectInspectorTab(InspectorTab.COMPILED);
            return;
        }
        if (SOURCE_TAB.offset(left, top).contains(x, y)) {
            this.selectInspectorTab(InspectorTab.SOURCE);
            return;
        }
        InspectorLayout layout = inspectorLayout();
        if (this.inspectorTab != InspectorTab.MAIN
                && y >= layout.structureHeader() && y < layout.structureHeader() + SECTION_HEIGHT) {
            structureExpanded = !structureExpanded; return;
        }
        if (this.inspectorTab == InspectorTab.MAIN
                && y >= layout.propertiesHeader() && y < layout.propertiesHeader() + SECTION_HEIGHT) {
            propertiesExpanded = !propertiesExpanded; return;
        }
        if (this.inspectorTab == InspectorTab.MAIN
                && y >= layout.dataHeader() && y < layout.dataHeader() + SECTION_HEIGHT) {
            dataExpanded = !dataExpanded; return;
        }
        if (this.inspectorTab != InspectorTab.MAIN && structureExpanded
                && y >= layout.structureTop() && y < layout.structureTop()+layout.structureHeight()) {
            int row = (int)(y - layout.structureTop()) / TREE_ROW_HEIGHT;
            int index = this.activeTreeScroll() + row;
            List<DslEditorTree.Node> nodes = this.activeStructureNodes();
            if (index>=0 && index<nodes.size()) {
                this.selectOnly(nodes.get(index).id());
            }
            return;
        }
        DslEditorTree.Node node = tree.node(selectedId);
        int py = layout.propertiesTop() + PROPERTY_ROWS_OFFSET;
        if (this.inspectorTab == InspectorTab.MAIN && propertiesExpanded && node != null
                && y >= py && y < layout.propertiesTop()+layout.propertiesHeight()) {
            int index = propertiesScroll + (int)(y - py) / PROPERTY_ROW_HEIGHT;
            List<ValueRow> props=propertyRows();
            if (index<0 || index>=props.size()) return;
            ValueRow prop=props.get(index);
            String key=prop.label();
            UiCompiledDocument.SourceLocation loc=prop.location();
            if (loc==null) { error="Propiedad de solo lectura o calculada"; return; }
            String val=prop.value();
            if (val.equals("true") || val.equals("false")) {
                if (key.startsWith("↳")) commitBranch(loc,val.equals("true")?"false":"true");
                else commitValue(key,val.equals("true") ? "false" : "true");
            } else {
                if (key.startsWith("↳")) { editingBranch=loc; editingKey=null; }
                else { editingKey=key; editingBranch=null; }
                editingData=null;
                editingValue=val;
                editingCursor=editingValue.length();
                error="";
            }
            return;
        }
        if (this.inspectorTab == InspectorTab.MAIN && dataExpanded
                && y >= layout.dataTop() && y < layout.dataTop()+layout.dataHeight()) {
            int index = dataScroll + (int)(y - layout.dataTop()) / DATA_ROW_HEIGHT;
            List<DataValueRow> usages=dataRows();
            if (index<0 || index>=usages.size()) return;
            DataValueRow row=usages.get(index);
            UiDataUsageTracker.Usage usage=row.usage();
            UiCompiledDocument.SourceLocation location=row.location();
            if (location==null || !location.editable()) {
                error="Dato calculado o proveniente de un style: solo lectura"; return;
            }
            String value=row.value();
            if (usage==null) {
                if ("true".equals(value)||"false".equals(value)) commitBranch(location,value.equals("true")?"false":"true");
                else {editingBranch=location;editingData=null;editingKey=null;editingValue=value;editingCursor=value.length();error="";}
            } else if ("true".equals(value) || "false".equals(value)) commitData(usage,value.equals("true")?"false":"true");
            else { editingData=usage; editingBranch=null; editingKey=null; editingValue=value; editingCursor=value.length(); error=""; }
        }
    }

    private void selectInspectorTab(InspectorTab tab) {
        if (this.inspectorTab == tab) return;
        this.inspectorTab = tab;
        this.editingKey = null;
        this.editingData = null;
        this.editingBranch = null;
        this.error = "";
    }

    private List<DslEditorTree.Node> activeStructureNodes() {
        return this.inspectorTab == InspectorTab.SOURCE
            ? this.tree.sourceNodes()
            : this.tree.compiledNodes();
    }

    private int activeTreeScroll() {
        return this.inspectorTab == InspectorTab.SOURCE
            ? this.sourceTreeScroll
            : this.compiledTreeScroll;
    }

    private void scrollActiveTree(int amount) {
        List<DslEditorTree.Node> nodes = this.activeStructureNodes();
        if (this.inspectorTab == InspectorTab.SOURCE) {
            this.sourceTreeScroll = clamp(this.sourceTreeScroll + amount, 0, Math.max(0, nodes.size() - 1));
        } else {
            this.compiledTreeScroll = clamp(this.compiledTreeScroll + amount, 0, Math.max(0, nodes.size() - 1));
        }
    }

    private List<DataValueRow> dataRows() {
        List<DataValueRow> rows=new ArrayList<>();
        UiDocumentManager manager=UiDocumentManager.getInstance();
        for (UiDataUsageTracker.Usage usage:UiDataUsageTracker.usages(this.screen)) {
            UiCompiledDocument.SourceLocation location=manager.dataLocation(usage.file(),usage.id());
            rows.add(new DataValueRow(usage.id(),String.valueOf(usage.value()),
                location!=null && location.editable()?location:null,0,usage));
            DslConditionalValueTree.Details details=DslConditionalValueTree.inspect(location);
            if (details==null) continue;
            rows.add(new DataValueRow("condición",details.condition(),null,1,null));
            for (DslConditionalValueTree.Branch branch:details.branches()) {
                rows.add(new DataValueRow("↳ "+branch.name(),branch.value(),
                    branch.editable()?branch.location():null,branch.depth()+1,null));
            }
        }
        return rows;
    }

    private static boolean sameData(UiDataUsageTracker.Usage first, UiDataUsageTracker.Usage second) {
        return first != null && first.file().equals(second.file()) && first.id().equals(second.id());
    }

    private void commitBranch(UiCompiledDocument.SourceLocation location,String value) {
        UiDocumentManager manager=UiDocumentManager.getInstance();
        try {
            value=DslEditorMath.resolve(value);
            Asset asset=location.source();
            String original=manager.sourceText(asset).orElseThrow(() -> new IllegalArgumentException("Fuente no cargada"));
            String updated=DslSourceEditor.replaceScalars(original,
                List.of(new DslSourceEditor.ValueEdit(location.line(),location.column(),value)));
            memoryBaseline.putIfAbsent(asset,original);
            applyChecked(manager,asset,original,updated);
            touched.add(asset); editingBranch=null; error="";
            status="Rama condicional actualizada: "+asset;
        } catch (RuntimeException exception) {
            error=exception.getMessage()==null?"Valor incompatible":exception.getMessage();
        }
    }

    private void commitData(UiDataUsageTracker.Usage usage,String value) {
        UiDocumentManager manager=UiDocumentManager.getInstance();
        UiCompiledDocument.SourceLocation location=manager.dataLocation(usage.file(),usage.id());
        if (location==null || !location.editable()) { error="Este dato no es un literal editable"; return; }
        try {
            value=DslEditorMath.resolve(value);
            Asset asset=location.source();
            String original=manager.sourceText(asset).orElseThrow(() -> new IllegalArgumentException("Fuente no cargada"));
            String updated=DslSourceEditor.replaceScalars(original,
                List.of(new DslSourceEditor.ValueEdit(location.line(),location.column(),value)));
            memoryBaseline.putIfAbsent(asset,original);
            applyChecked(manager,asset,original,updated);
            touched.add(asset);
            editingData=null; error=""; status="Dato actualizado en memoria: "+asset;
        } catch (RuntimeException exception) {
            error=exception.getMessage()==null?"Valor incompatible":exception.getMessage();
        }
    }

    private void commitValue(String key, String value) {
        UiCompiledDocument.SourceLocation location=editableLocation(key);
        if (location==null) { error="Esta propiedad no tiene un literal editable por instancia"; return; }
        UiDocumentManager manager=UiDocumentManager.getInstance();
        try {
            value = DslEditorMath.resolve(value);
            Asset asset=location.source();
            String original=manager.sourceText(asset).orElseThrow(() -> new IllegalArgumentException("Fuente no cargada"));
            String updated=DslSourceEditor.replaceScalars(original,
                List.of(new DslSourceEditor.ValueEdit(location.line(),location.column(),value)));
            memoryBaseline.putIfAbsent(asset,original);
            applyChecked(manager,asset,original,updated);
            touched.add(asset);
            status="Actualizado en memoria: "+asset;
            error="";
            editingKey=null;
        } catch (RuntimeException exception) {
            error=exception.getMessage()==null ? "Valor incompatible" : exception.getMessage();
        }
    }

    @Override
    public boolean mouseMove(Screen s, double x, double y) {
        double oldX = this.cursorX;
        double oldY = this.cursorY;
        this.cursorX = x;
        this.cursorY = y;
        if (s instanceof DslEditorPreviewScreen preview && preview.interactive()) {
            try (var ignored = preview.usePreviewLayout()) {
                if (this.previewButton >= 0) {
                    preview.mouseDragged(this.previewMouseEvent(x, y, this.previewButton),
                        (x - oldX) / this.zoom, (y - oldY) / this.zoom);
                }
                preview.mouseMoved(this.logicalX(x), this.logicalY(y));
            }
            return true;
        }
        if (drag==Drag.NONE) return true;
        if (drag==Drag.PAN) {
            panX = panStartX + (float)(x - panDragStartX);
            panY = panStartY + (float)(y - panDragStartY);
            clampPan();
            dragDirty = true;
            return true;
        }
        int dx=Math.round((float)(this.logicalX(x)-dragStartX));
        int dy=Math.round((float)(this.logicalY(y)-dragStartY));
        if (!drag.changesX()) dx=0;
        if (!drag.changesY()) dy=0;
        float right=startX+startW, bottom=startY+startH;
        editX=drag.left? Math.min(right-1,startX+dx) : startX;
        editY=drag.top? Math.min(bottom-1,startY+dy) : startY;
        float newRight=drag.right ? Math.max(editX+1,right+dx) : right;
        float newBottom=drag.bottom ? Math.max(editY+1,bottom+dy) : bottom;
        if (drag==Drag.MOVE) {
            editX=startX+dx;
            editY=startY+dy;
            editW=startW;
            editH=startH;
        }
        else {
            editX=drag.left ? Math.round(editX) : startX;
            editY=drag.top ? Math.round(editY) : startY;
            editW=Math.round(newRight-editX);
            editH=Math.round(newBottom-editY);
        }
        dragDirty |= dx != 0 || dy != 0;
        return true;
    }

    private void beginDrag(Drag mode, double x,double y) {
        DslUiContext.ResolvedVisual box=boxes.get(selectedId);
        if (box==null) return;
        drag=mode; dragStartX=x; dragStartY=y;
        startX=editX=box.x(); startY=editY=box.y(); startW=editW=box.width(); startH=editH=box.height();
        dragDirty=false;
    }

    private void drawDragDelta(GuiGraphicsExtractor graphics) {
        int dx = Math.round((float)(this.logicalX(cursorX) - dragStartX));
        int dy = Math.round((float)(this.logicalY(cursorY) - dragStartY));
        if (drag == Drag.MOVE) {
            if (this.selectedIds.stream().noneMatch(this::canMoveX)) dx = 0;
            if (this.selectedIds.stream().noneMatch(this::canMoveY)) dy = 0;
        } else {
            if (!drag.changesX()) dx = 0;
            if (!drag.changesY()) dy = 0;
        }
        String text = "[X " + direction(dx, "←", "→") + ", Y " + direction(dy, "↑", "↓") + "]";
        var font = Minecraft.getInstance().font;
        int width = DslEditorMetrics.textWidth(font, text) + 2 * size(5);
        int height = size(18);
        int margin = size(2);
        int upper = this.topBar() + margin;
        int x = clamp((int)cursorX + size(13), margin, Math.max(margin, this.canvasRight() - width - margin));
        int y = clamp((int)cursorY + size(13), upper, Math.max(upper, this.canvasBottom() - height - margin));
        this.fill(graphics, x, y, x + width, y + height, 0xF21A1E25);
        this.fill(graphics, x, y, x + width, y + size(1), CYAN);
        this.label(graphics, text, x + size(5), y + (height - DslEditorMetrics.textHeight(font)) / 2, TEXT);
    }

    private static String direction(int value, String negative, String positive) {
        if (value == 0) return "0";
        return (value < 0 ? negative : positive) + " " + Math.abs(value);
    }
    private void finishDrag() {
        Drag finishedDrag=drag;
        drag=Drag.NONE;
        if (!dragDirty || selectedId==null || compiled==null) return;
        DslUiContext.ResolvedVisual old=boxes.get(selectedId);
        if (old==null) return;
        UiDocumentManager manager=UiDocumentManager.getInstance();
        try {
            float dx=editX-old.x(),dy=editY-old.y();
            Map<Asset, Map<String, DslSourceEditor.ValueEdit>> editsBySource=new LinkedHashMap<>();
            if (finishedDrag==Drag.MOVE) {
                for (String id : selectedIds) {
                    DslUiContext.ResolvedVisual box=boxes.get(id);
                    if (box==null) continue;
                    addMoveEdit(editsBySource,id,"x",0,dx,box);
                    addMoveEdit(editsBySource,id,"y",1,dy,box);
                }
            } else {
                float[] values={dx,dy,editW-old.width(),editH-old.height()};
                String[] keys={"x","y","w","h"};
                for (int i=0;i<keys.length;i++) {
                    if (Math.abs(values[i]) < 0.001F) continue;
                    addValueEdit(editsBySource,selectedId,keys[i],i,values[i],old);
                }
            }
            if (editsBySource.isEmpty()) return;
            Map<Asset,String> originals=new LinkedHashMap<>();
            Map<Asset,String> updates=new LinkedHashMap<>();
            for (Map.Entry<Asset,Map<String,DslSourceEditor.ValueEdit>> entry : editsBySource.entrySet()) {
                String original=manager.sourceText(entry.getKey()).orElseThrow();
                originals.put(entry.getKey(),original);
                updates.put(entry.getKey(),DslSourceEditor.replaceValues(original,new ArrayList<>(entry.getValue().values())));
                memoryBaseline.putIfAbsent(entry.getKey(),original);
            }
            applyChecked(manager,originals,updates);
            originals.keySet().forEach(source -> updateTouched(source,updates.get(source)));
            status=finishedDrag==Drag.MOVE && selectedIds.size()>1
                ? selectedIds.size()+" instancias movidas en memoria"
                : "Instancia modificada en memoria: "+originals.keySet().iterator().next();
            error="";
        } catch (RuntimeException exception) {
            error=exception.getMessage()==null ? "No se pudo modificar la instancia" : exception.getMessage();
        }
    }

    private void addMoveEdit(Map<Asset,Map<String,DslSourceEditor.ValueEdit>> editsBySource,
                             String id,String key,int dimension,float delta,DslUiContext.ResolvedVisual box) {
        if (Math.abs(delta)<0.001F || editableLocation(id,key)==null) return;
        addValueEdit(editsBySource,id,key,dimension,delta,box);
    }

    private void addValueEdit(Map<Asset,Map<String,DslSourceEditor.ValueEdit>> editsBySource,
                              String id,String key,int dimension,float delta,DslUiContext.ResolvedVisual box) {
        UiCompiledDocument.SourceLocation location=editableLocation(id,key);
        if (location==null) throw new IllegalArgumentException(key+": no hay un argumento de instancia editable");
        float raw=resolveOriginal(id,key,box,dimension);
        DslSourceEditor.ValueEdit edit=new DslSourceEditor.ValueEdit(location.line(),location.column(),
            Integer.toString(Math.round(raw+delta)));
        Map<String,DslSourceEditor.ValueEdit> sourceEdits=editsBySource.computeIfAbsent(location.source(),ignored -> new LinkedHashMap<>());
        String position=location.line()+":"+location.column();
        DslSourceEditor.ValueEdit previous=sourceEdits.putIfAbsent(position,edit);
        if (previous!=null && !previous.value().equals(edit.value()))
            throw new IllegalArgumentException("La selección comparte un argumento con valores incompatibles");
    }

    private float resolveOriginal(String id,String key,DslUiContext.ResolvedVisual box,int dimension) {
        if (compiled==null || context==null) return fallback(box,dimension);
        UiCompiledDocument.Expression<?> expr=null;
        UiCompiledDocument.DslNodeDefinition node=compiled.elements().get(owner(id));
        if (node!=null) {
            String name=key.equals("w") ? "width" : key.equals("h") ? "height" : key;
            expr=node.properties().get(name);
        }
        if (expr!=null) {
            try {Object val=expr.resolve(context.data()); if (val instanceof Number n) return n.floatValue();}
            catch (RuntimeException ignored) { }
        }
        // For blueprint arguments this uses the actual source value where possible. Anchoring
        // means resolved coordinates may differ from raw source coordinates.
        UiCompiledDocument.SourceLocation loc=editableLocation(id,dimension==2?"w":dimension==3?"h":key);
        if (loc!=null) {
            String text=UiDocumentManager.getInstance().sourceText(loc.source()).orElse("");
            Float literal=DslSourceEditor.numericAt(text,loc.line(),loc.column());
            if (literal!=null) return literal;
        }
        return fallback(box,dimension);
    }
    private static float fallback(DslUiContext.ResolvedVisual b,int d) {
        return switch(d) {case 0 -> b.x(); case 1 -> b.y(); case 2 -> b.width(); default -> b.height();};
    }
    private Drag hitHandle(double x,double y) {
        DslUiContext.ResolvedVisual box=boxes.get(selectedId);
        if (box==null) return Drag.NONE;
        int l=Math.round(this.viewX(box.x())),t=Math.round(this.viewY(box.y()));
        int r=Math.round(this.viewX(box.x()+box.width()));
        int b=Math.round(this.viewY(box.y()+box.height()));
        int mx=(l+r)/2,my=(t+b)/2;
        if (canResizeLeft() && canResizeTop() && near(x,y,l,t))return Drag.TL;
        if (canResizeRight() && canResizeTop() && near(x,y,r,t))return Drag.TR;
        if (canResizeLeft() && canResizeBottom() && near(x,y,l,b))return Drag.BL;
        if (canResizeRight() && canResizeBottom() && near(x,y,r,b))return Drag.BR;
        if (canResizeTop() && near(x,y,mx,t))return Drag.TOP;
        if (canResizeBottom() && near(x,y,mx,b))return Drag.BOTTOM;
        if (canResizeLeft() && near(x,y,l,my))return Drag.LEFT;
        if (canResizeRight() && near(x,y,r,my))return Drag.RIGHT;
        return Drag.NONE;
    }
    private static boolean near(double x,double y,int cx,int cy) {
        return Math.abs(x-cx)<=HANDLE/2.0 && Math.abs(y-cy)<=HANDLE/2.0;
    }

    @Override
    public boolean mouseScroll(Screen s,double x,double y,double horizontal,double vertical) {
        if (y < this.topBar() || y >= this.canvasBottom()) return true;
        if (!panelHidden && x >= this.canvasRight()) {
            InspectorLayout layout = inspectorLayout();
            if (this.inspectorTab != InspectorTab.MAIN && structureExpanded
                    && y>=layout.structureTop() && y<layout.structureTop()+layout.structureHeight()) {
                this.scrollActiveTree(vertical < 0 ? 2 : -2);
            } else if (this.inspectorTab == InspectorTab.MAIN && propertiesExpanded
                    && y>=layout.propertiesTop() && y<layout.propertiesTop()+layout.propertiesHeight()) {
                propertiesScroll=clamp(propertiesScroll+(vertical<0?2:-2),0,Math.max(0,propertyRows().size()-1));
            } else if (this.inspectorTab == InspectorTab.MAIN && dataExpanded
                    && y>=layout.dataTop() && y<layout.dataTop()+layout.dataHeight())
                dataScroll=clamp(dataScroll+(vertical<0?2:-2),0,
                    Math.max(0,dataRows().size()-1));
            return true;
        }
        if (s instanceof DslEditorPreviewScreen preview && preview.interactive()) {
            try (var ignored = preview.usePreviewLayout()) {
                preview.mouseScrolled(this.logicalX(x), this.logicalY(y), horizontal, vertical);
            }
            return true;
        }
        if (vertical != 0.0D) {
            float previous = this.zoom;
            float factor = vertical > 0.0D ? 1.12F : 1.0F / 1.12F;
            float nativeScale = this.nativeScale();
            float minimum = Math.min(MIN_ZOOM * nativeScale, this.fitZoom());
            this.zoom = Math.max(minimum, Math.min(MAX_ZOOM * nativeScale, previous * factor));
            if (this.zoom != previous) {
                this.panX = (float)x - ((float)x - this.panX) * this.zoom / previous;
                this.panY = (float)y - ((float)y - this.panY) * this.zoom / previous;
                this.clampPan();
            }
        }
        return true;
    }
    private static int clamp(int val,int min,int max) {return Math.min(max,Math.max(min,val));}

    private float viewX(float logicalX) { return this.panX + logicalX * this.zoom; }
    private float viewY(float logicalY) { return this.panY + logicalY * this.zoom; }
    private double logicalX(double viewX) { return (viewX - this.panX) / this.zoom; }
    private double logicalY(double viewY) { return (viewY - this.panY) / this.zoom; }

    private int previewWidth() {
        return this.screen instanceof DslEditorPreviewScreen preview ? preview.previewWidth() : this.screen.width;
    }

    private int previewHeight() {
        return this.screen instanceof DslEditorPreviewScreen preview ? preview.previewHeight() : this.screen.height;
    }

    private float nativeScale() {
        return this.screen instanceof DslEditorPreviewScreen preview ? preview.nativeScale() : 1.0F;
    }

    private void updateView() {
        if (this.canvasRight() <= 0 || this.canvasBottom() <= this.topBar()) return;
        if (!this.viewInitialized) {
            this.zoom = this.fitZoom();
            this.panX = (this.canvasRight() - this.previewWidth() * this.zoom) / 2.0F;
            this.panY = (this.topBar() + this.canvasBottom() - this.previewHeight() * this.zoom) / 2.0F;
            this.viewInitialized = true;
        }
        this.clampPan();
    }

    private float fitZoom() {
        float width = Math.max(1, this.canvasRight() - 2 * CANVAS_MARGIN);
        float height = Math.max(1, this.canvasBottom() - this.topBar() - 2 * CANVAS_MARGIN);
        return Math.min(this.nativeScale(), Math.min(width / this.previewWidth(), height / this.previewHeight()));
    }

    private void clampPan() {
        this.panX = clampPanAxis(this.panX, 0, this.canvasRight(), this.previewWidth() * this.zoom);
        this.panY = clampPanAxis(this.panY, this.topBar(), this.canvasBottom(), this.previewHeight() * this.zoom);
    }

    private static float clampPanAxis(float pan, int start, int end, float scaledSize) {
        float margin = Math.min(CANVAS_MARGIN, Math.max(0, end - start) / 4.0F);
        float leading = start + margin;
        float trailing = end - margin - scaledSize;
        return Math.clamp(pan, Math.min(leading, trailing), Math.max(leading, trailing));
    }

    @Override
    public boolean keyPress(Screen s,int action,KeyEvent event) {
        boolean interactive = s instanceof DslEditorPreviewScreen preview && preview.interactive();
        if (action==GLFW.GLFW_RELEASE) return !interactive;
        if (event.hasControlDown() && event.key()==GLFW.GLFW_KEY_Z) {
            if (event.hasShiftDown()) redo(); else undo();
            return true;
        }
        if (event.hasControlDown() && event.key()==GLFW.GLFW_KEY_Y) { redo(); return true; }
        if (editingKey!=null || editingBranch!=null || editingData!=null) {
            if (event.key()==GLFW.GLFW_KEY_ENTER || event.key()==GLFW.GLFW_KEY_KP_ENTER) {
                if (editingKey!=null) commitValue(editingKey,editingValue);
                else if (editingBranch!=null) commitBranch(editingBranch,editingValue);
                else commitData(editingData,editingValue);
            } else if (event.key()==GLFW.GLFW_KEY_ESCAPE) {
                editingKey=null;editingBranch=null;editingData=null;error="";
            } else this.editTextKey(event);
            return true;
        }
        if (interactive) return false;
        if (event.key()==GLFW.GLFW_KEY_ESCAPE) {
            this.clearSelection();
            panelHidden=true;
            return true;
        }
        if (selectedId!=null && boxes.containsKey(selectedId) && !isReadOnly()) {
            int step=event.hasShiftDown()?10:1;
            DslUiContext.ResolvedVisual b=boxes.get(selectedId);
            float dx=0,dy=0;
            switch(event.key()) {
                case GLFW.GLFW_KEY_LEFT -> dx=-step;
                case GLFW.GLFW_KEY_RIGHT -> dx=step;
                case GLFW.GLFW_KEY_UP -> dy=-step;
                case GLFW.GLFW_KEY_DOWN -> dy=step;
                default -> {return true;}
            }
            beginDrag(Drag.MOVE,b.x(),b.y());
            editX=canMoveX() ? Math.round(b.x()+dx) : b.x();
            editY=canMoveY() ? Math.round(b.y()+dy) : b.y();
            dragDirty=(dx != 0 && canMoveX()) || (dy != 0 && canMoveY());
            finishDrag();
        }
        return true; // No keys leak into underlying widgets/containers while editing.
    }

    @Override
    public boolean charTyped(Screen s,CharacterEvent event) {
        if (s instanceof DslEditorPreviewScreen preview && preview.interactive()
                && editingKey==null && editingData==null && editingBranch==null) return false;
        if ((editingKey!=null || editingData!=null || editingBranch!=null)
                && event.isAllowedChatCharacter() && editingValue.length()<180) {
            String inserted=event.codepointAsString();
            editingCursor=clamp(editingCursor,0,editingValue.length());
            editingValue=editingValue.substring(0,editingCursor)+inserted+editingValue.substring(editingCursor);
            editingCursor+=inserted.length();error="";
        }
        return true;
    }

    private void editTextKey(KeyEvent event) {
        editingCursor=clamp(editingCursor,0,editingValue.length());
        switch(event.key()) {
            case GLFW.GLFW_KEY_LEFT -> {
                if (editingCursor>0) editingCursor=editingValue.offsetByCodePoints(editingCursor,-1);
            }
            case GLFW.GLFW_KEY_RIGHT -> {
                if (editingCursor<editingValue.length()) editingCursor=editingValue.offsetByCodePoints(editingCursor,1);
            }
            case GLFW.GLFW_KEY_HOME -> editingCursor=0;
            case GLFW.GLFW_KEY_END -> editingCursor=editingValue.length();
            case GLFW.GLFW_KEY_BACKSPACE -> {
                if (editingCursor>0) {
                    int previous=editingValue.offsetByCodePoints(editingCursor,-1);
                    editingValue=editingValue.substring(0,previous)+editingValue.substring(editingCursor);
                    editingCursor=previous;
                }
            }
            case GLFW.GLFW_KEY_DELETE -> {
                if (editingCursor<editingValue.length()) {
                    int next=editingValue.offsetByCodePoints(editingCursor,1);
                    editingValue=editingValue.substring(0,editingCursor)+editingValue.substring(next);
                }
            }
            default -> { }
        }
        error="";
    }

    private void applyChecked(UiDocumentManager manager, Asset asset, String original, String updated) {
        applyChecked(manager,Map.of(asset,original),Map.of(asset,updated));
    }

    private void applyChecked(UiDocumentManager manager,Map<Asset,String> originals,Map<Asset,String> updates) {
        Map<Asset,String> changedOriginals=new LinkedHashMap<>();
        Map<Asset,String> changedUpdates=new LinkedHashMap<>();
        Map<Asset,Long> previousErrors=new HashMap<>();
        for (Map.Entry<Asset,String> entry : updates.entrySet()) {
            String original=originals.get(entry.getKey());
            if (original==null || original.equals(entry.getValue())) continue;
            changedOriginals.put(entry.getKey(),original);
            changedUpdates.put(entry.getKey(),entry.getValue());
            previousErrors.put(entry.getKey(),errorCount(manager,entry.getKey()));
        }
        if (changedUpdates.isEmpty()) return;
        manager.updateSourceOverrides(changedUpdates);
        boolean rejected=changedUpdates.keySet().stream().anyMatch(asset ->
            errorCount(manager,asset)>previousErrors.getOrDefault(asset,0L));
        if (rejected) {
            manager.updateSourceOverrides(changedOriginals);
            throw new IllegalArgumentException("El DSL rechazó el valor; se mantuvo el anterior");
        }
        ((ScreenAccesor)this.screen).javaReforged$rebuildWidgets();
        if (!applyingHistory) {
            undo.push(new HistoryEntry(Map.copyOf(changedOriginals),Map.copyOf(changedUpdates)));
            while (undo.size() > 100) undo.removeLast();
            redo.clear();
        }
    }

    private static long errorCount(UiDocumentManager manager,Asset asset) {
        return manager.diagnostics(asset).stream().filter(d ->
            d.severity()==net.jr.client.ui.dsl.UiDiagnostic.Severity.ERROR).count();
    }

    private void undo() {
        if (undo.isEmpty()) { status="No hay cambios para deshacer"; return; }
        HistoryEntry change=undo.pop();
        if (applyHistory(change.before())) {
            redo.push(change); status="Deshecho: "+change.before().size()+" archivo(s)";
        } else undo.push(change);
    }

    private void redo() {
        if (redo.isEmpty()) { status="No hay cambios para rehacer"; return; }
        HistoryEntry change=redo.pop();
        if (applyHistory(change.after())) {
            undo.push(change); status="Rehecho: "+change.after().size()+" archivo(s)";
        } else redo.push(change);
    }

    private boolean applyHistory(Map<Asset,String> target) {
        UiDocumentManager manager=UiDocumentManager.getInstance();
        Map<Asset,String> current=new LinkedHashMap<>();
        target.keySet().forEach(asset -> current.put(asset,manager.sourceText(asset).orElse("")));
        try {
            applyingHistory=true;
            applyChecked(manager,current,target);
            target.forEach(DslEditorOverlay::updateTouched);
            editingKey=null; editingData=null; editingBranch=null; error="";
            return true;
        } catch (RuntimeException exception) {
            error="No se pudo aplicar el historial: "+exception.getMessage();
            return false;
        } finally { applyingHistory=false; }
    }

    private static void updateTouched(Asset asset,String source) {
        if (source.equals(memoryBaseline.get(asset))) touched.remove(asset);
        else touched.add(asset);
    }

    private Asset selectedFile() {
        if (selectedId != null) {
            DslEditorTree.Node node = tree.node(selectedId);
            if (node != null && touched.contains(node.source().source())) return node.source().source();
        }
        if (compiled != null && touched.contains(compiled.source())) return compiled.source();
        return touched.isEmpty() ? null : touched.iterator().next();
    }

    private void save() {
        Asset asset = selectedFile();
        if (asset == null) {status="No hay cambios para guardar";return;}
        UiDocumentManager manager=UiDocumentManager.getInstance();
        try {
            String source=manager.sourceText(asset).orElseThrow();
            DslEditorStorage.save(asset,source);
            memoryBaseline.put(asset,source);
            touched.remove(asset);
            error="";status="Guardado en paquete: "+asset;
        } catch (IOException | RuntimeException exception) {
            error="No se pudo guardar: "+exception.getMessage();
        }
    }

    private void restore() {
        Asset asset = selectedFile();
        if (asset == null || !memoryBaseline.containsKey(asset)) {
            status="Este archivo no tiene cambios sin guardar";return;
        }
        try {
            UiDocumentManager manager=UiDocumentManager.getInstance();
            String original=manager.sourceText(asset).orElseThrow();
            applyChecked(manager,asset,original,memoryBaseline.get(asset));
            updateTouched(asset,memoryBaseline.get(asset));
            error="";status="Restaurado en memoria: "+asset;
        } catch (RuntimeException exception) {error="No se pudo restaurar: "+exception.getMessage();}
    }

    private enum Drag {
        NONE(false,false,false,false), MOVE(false,false,false,false), PAN(false,false,false,false),
        TL(true,true,false,false), TR(false,true,true,false), BL(true,false,false,true), BR(false,false,true,true),
        TOP(false,true,false,false), BOTTOM(false,false,false,true), LEFT(true,false,false,false), RIGHT(false,false,true,false);
        final boolean left,top,right,bottom;
        Drag(boolean l,boolean t,boolean r,boolean b) {left=l;top=t;right=r;bottom=b;}
        boolean changesX() { return this == MOVE || left || right; }
        boolean changesY() { return this == MOVE || top || bottom; }
    }

    private record HistoryEntry(Map<Asset,String> before,Map<Asset,String> after) { }
    private record ValueRow(String label,String value,
                            UiCompiledDocument.SourceLocation location,int depth) { }
    private record DataValueRow(String label,String value,
                                UiCompiledDocument.SourceLocation location,int depth,
                                UiDataUsageTracker.Usage usage) { }
    private enum InspectorTab { MAIN, COMPILED, SOURCE }
    private record InspectorLayout(
        int structureHeader, int structureTop, int structureHeight,
        int propertiesHeader, int propertiesTop, int propertiesHeight,
        int dataHeader, int dataTop, int dataHeight
    ) { }
}
