package net.jr.experimental_features.minigame.glide;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import net.jr.api.client.local.Client;
import net.jr.api.client.render.Draw;
import net.jr.api.client.resource.Asset;
import net.jr.api.client.ui.FramebufferScreen;
import net.jr.client.components.widgets.Button;
import net.jr.client.components.widgets.EditBoxElement;
import net.jr.client.components.widgets.ScrollPanelElement;
import net.jr.client.ui.presentation.UiPresentation;
import net.jr.experimental_features.minigame.glide.GlideEditor.Pick;
import net.jr.experimental_features.minigame.glide.GlideEditor.Session;
import net.jr.experimental_features.minigame.glide.GlideEditor.Tab;
import net.jr.experimental_features.minigame.glide.GlideMapData.Finish;
import net.jr.experimental_features.minigame.glide.GlideRing.Orientation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

final class GlideEditorScreen extends Screen implements FramebufferScreen {
    private static final Asset HEADER = Asset.MOD("textures/gui/containers/container_panel.png");
    private static final Asset PANEL = Asset.MOD("textures/gui/containers/background_panel.png");
    private static final Asset INSET = Asset.MOD("textures/gui/containers/container_dark.png");
    private static final Asset BUTTON = Asset.MOD("textures/gui/widgets/button.png");
    private static final Asset HIGHLIGHT = Asset.MOD("textures/gui/widgets/button_highlighted.png");
    private static final Asset SCROLLER = Asset.MOD("textures/gui/widgets/scroller.png");
    private static final Asset TITLE_FONT = Asset.MOD("minecraft_fivev3");
    private static final Asset TEXT_FONT = Asset.MOD("minecraft_min");
    private static final int WHITE = 0xFFF5F5F5;
    private static final int MUTED = 0xFFCCCCCC;
    private static final int GAP = 8;
    private static final List<Direction> DIRECTIONS = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);

    private final Session session;
    private String status;
    private int left, top, panelWidth, panelHeight, row, bodyTop, footerY, sidebarWidth, inspectorX, inspectorWidth;
    private ScrollPanelElement objectList;
    private double objectScroll = -1;
    private ScrollPanelElement directionList;
    private EditBoxElement x, y, z;
    private EditBoxElement finishSize;
    private Button directionButton;
    private Direction direction;
    private Orientation ringOrientation;
    private FileAction pendingFileAction;

    GlideEditorScreen(Session session) {
        this(session, "");
    }

    GlideEditorScreen(Session session, String status) {
        super(Component.literal("Editor de Glide"));
        this.session = session;
        this.status = status;
    }

    @Override
    protected void init() {
        this.panelWidth = Math.min(820, this.width - 16);
        this.panelHeight = Math.min(426, this.height - 16);
        this.left = (this.width - this.panelWidth) / 2;
        this.top = (this.height - this.panelHeight) / 2;
        this.row = Math.clamp((this.panelHeight - 54) / 8, 12, 34);
        this.bodyTop = this.top + 2 * this.row + 2 * GAP;
        this.footerY = this.top + this.panelHeight - this.row - GAP;
        this.sidebarWidth = Math.max(80, this.panelWidth / 3);
        this.inspectorX = this.left + this.sidebarWidth + 2 * GAP;
        this.inspectorWidth = this.panelWidth - this.sidebarWidth - 3 * GAP;
        this.x = this.y = this.z = null;
        this.finishSize = null;
        this.objectList = this.directionList = null;
        this.directionButton = null;

        int actionWidth = this.fileButtonWidth();
        if (this.pendingFileAction != null) {
            this.addButton("Descartar", this.left + 2 * GAP, this.footerY, actionWidth, this::confirmFileChange);
            this.addButton("Cancelar", this.left + 3 * GAP + actionWidth, this.footerY, actionWidth, this::cancelFileChange);
            return;
        }

        int fileY = this.top + this.row + GAP;
        this.addButton("Abrir JSON", this.left + GAP, fileY, actionWidth, () -> this.chooseDocument(FileAction.OPEN));
        this.addButton("Nuevo JSON", this.left + 2 * GAP + actionWidth, fileY, actionWidth, () -> this.chooseDocument(FileAction.CREATE));
        this.addButton("Guardar", this.left + this.panelWidth - GAP - actionWidth, fileY, actionWidth, this::save)
            .setActive(this.session.map() != null);
        this.addButton("Volver al mundo", this.left + this.panelWidth - GAP - actionWidth, this.footerY, actionWidth, this::onClose);
        if (this.session.map() == null) {
            return;
        }

        this.buildObjectList();
        if (this.session.tab() == Tab.COURSE) {
            this.buildCourseInspector();
        } else {
            this.buildInspector();
        }
    }

    private void buildObjectList() {
        int x = this.left + GAP;
        int actionY = this.footerY - this.row - GAP;
        int listY = this.bodyTop + this.row + GAP;
        int halfWidth = (this.sidebarWidth - GAP) / 2;
        int tabWidth = (this.sidebarWidth - 2 * GAP) / 3;
        this.addRenderableWidget(this.button("Boosters", x, this.bodyTop, tabWidth,
            () -> this.changeTab(Tab.BOOSTERS), () -> this.session.tab() == Tab.BOOSTERS));
        this.addRenderableWidget(this.button("Anillos", x + tabWidth + GAP, this.bodyTop, tabWidth,
            () -> this.changeTab(Tab.RINGS), () -> this.session.tab() == Tab.RINGS));
        this.addRenderableWidget(this.button("Tramos", x + 2 * (tabWidth + GAP), this.bodyTop, tabWidth,
            () -> this.changeTab(Tab.COURSE), () -> this.session.tab() == Tab.COURSE));
        this.objectList = new ScrollPanelElement.Builder(x, listY, this.sidebarWidth, Math.max(1, actionY - listY - GAP))
            .withPadding(GAP - 2).withSpacing(3).build();
        styleScrollbar(this.objectList);
        for (int index = 0; index < this.objectCount(); index++) {
            int item = index;
            this.objectList.addChild(this.button(this.objectLabel(item), 0, 0, this.sidebarWidth - 22,
                () -> this.selectObject(item), () -> this.selectedIndex() == item));
        }
        this.addRenderableWidget(this.objectList);
        double initialScroll = this.objectScroll >= 0 ? this.objectScroll
            : (this.row + 3.0) * Math.max(0, this.selectedIndex()) - this.objectList.getHeight() * 0.5;
        this.objectList.scrollToImmediately(0, initialScroll);

        if (this.session.tab() == Tab.COURSE) {
            this.addButton("Armar tramo", x, actionY, this.sidebarWidth, () -> {
                if (this.applyFinishSize()) {
                    this.session.beginCourseEdit();
                }
            }).setActive(this.objectCount() > 0);
        } else {
            this.addButton("Añadir", x, actionY, halfWidth, () -> this.pick(Pick.ADD));
            this.addButton("Elegir", x + halfWidth + GAP, actionY, halfWidth, () -> this.pick(Pick.SELECT)).setActive(this.objectCount() > 0);
        }
    }

    private static void styleScrollbar(ScrollPanelElement panel) {
        panel.scrollbar().setRenderer((graphics, widget, mouseX, mouseY, tick) -> {
            if (panel.hasScrollableOverflow()) {
                var bar = panel.scrollbar();
                Draw.rectangle(bar.trackX(), bar.trackY(), bar.trackWidth(), bar.trackHeight()).color(0xFF373737).draw(graphics);
                texture(SCROLLER, graphics, bar.handleX(), bar.handleY(), bar.handleWidth(), bar.handleHeight());
            }
        });
    }

    private void buildInspector() {
        int x = this.inspectorX + GAP;
        int width = this.inspectorWidth - 2 * GAP;
        int captureWidth = Math.min(142, width / 2);
        this.addButton("Capturar inicio", x + width - captureWidth, this.bodyTop + GAP, captureWidth, () -> {
            var player = Client.get(0).player();
            if (player != null) {
                this.session.useCurrentStart(player);
                this.status = "Inicio actualizado";
            }
        });
        if (this.selectedIndex() < 0) {
            return;
        }

        int fieldWidth = (width - 2 * GAP) / 3;
        int fieldY = this.bodyTop + 2 * this.row + GAP;
        this.x = this.coordinate("X", x, fieldY, fieldWidth);
        this.y = this.coordinate("Y", x + fieldWidth + GAP, fieldY, fieldWidth);
        this.z = this.coordinate("Z", x + 2 * (fieldWidth + GAP), fieldY, fieldWidth);
        this.directionButton = this.addButton("Dirección", x, fieldY + this.row + GAP,
            Math.min(180, width), this::toggleDirectionList);

        int actionWidth = (width - 2 * GAP) / 3;
        int actionY = this.footerY - this.row - GAP;
        this.addButton("Aplicar", x, actionY, actionWidth, this::applyAndReport);
        this.addButton("Mover", x + actionWidth + GAP, actionY, actionWidth, () -> this.pick(Pick.MOVE));
        this.addButton("Eliminar", x + 2 * (actionWidth + GAP), actionY, actionWidth, () -> {
            if (this.editingRings()) {
                this.session.removeSelectedRing();
                this.status = "Anillo eliminado";
            } else {
                this.session.removeSelected();
                this.status = "Booster eliminado";
            }
            this.refreshWidgets();
        });
        this.loadSelection();
    }

    private void buildCourseInspector() {
        int x = this.inspectorX + GAP;
        int width = this.inspectorWidth - 2 * GAP;
        int half = (width - GAP) / 2;
        int buttonY = this.bodyTop + this.row + GAP;
        this.addButton("Capturar inicio", x, buttonY, half, () -> {
            var player = Client.get(0).player();
            if (player != null) {
                this.session.useCurrentStart(player);
                this.status = "Inicio actualizado";
            }
        });
        this.addButton("Marcar inicio de tramo", x + half + GAP, buttonY, half, () -> {
            if (this.applyFinishSize()) {
                this.session.setSelectedStart();
                this.refreshWidgets();
            }
        }).setActive(this.selectedIndex() >= 0);

        int sizeY = buttonY + this.row + GAP;
        this.finishSize = this.coordinate("Lado de la meta", x, sizeY, half);
        this.finishSize.setValue(Double.toString(this.session.finishSize()));
        this.addButton("Elegir meta", x + half + GAP, sizeY, half, () -> {
            if (this.applyFinishSize()) {
                this.session.beginPick(Pick.FINISH);
            }
        });
        this.addButton("Meta en mi posición", x, sizeY + this.row + GAP, width, () -> {
            var player = Client.get(0).player();
            if (player != null && this.applyFinishSize()) {
                this.session.setFinish(player.position(), this.session.finishSize());
                this.status = "Meta actualizada";
            }
        });
    }

    private boolean applyFinishSize() {
        if (this.finishSize == null) {
            return true;
        }
        try {
            double size = Double.parseDouble(this.finishSize.value());
            if (!Double.isFinite(size) || size < 1.0 || size > Finish.MAX_SIZE) {
                throw new NumberFormatException();
            }
            this.session.setFinishSize(size);
            return true;
        } catch (NumberFormatException ignored) {
            this.status = "El lado de la meta debe medir entre 1 y 128 bloques";
            return false;
        }
    }

    private EditBoxElement coordinate(String axis, int x, int y, int width) {
        CoordinateField field = new CoordinateField(x, y, width, this.row, Component.literal(axis), this.editingRings());
        field.setFont(this.font);
        field.setMaxLength(this.editingRings() ? 32 : 9);
        field.setRenderer((graphics, widget, mouseX, mouseY, tick) -> this.drawCoordinate(graphics, field));
        return this.addRenderableWidget(field);
    }

    private Button addButton(String label, int x, int y, int width, Runnable action) {
        return this.addRenderableWidget(this.button(label, x, y, width, action, () -> false));
    }

    private Button button(String label, int x, int y, int width, Runnable action, BooleanSupplier selected) {
        Button button = new Button.Builder(x, y, width, this.row)
            .onPress(ignored -> action.run())
            .withRenderer((graphics, widget, mouseX, mouseY, tick) -> {
                Button current = (Button) widget;
                boolean highlighted = selected.getAsBoolean() || current.isHoveredOrFocused();
                Draw.imageFromMeta(highlighted && current.isActive() ? HIGHLIGHT : BUTTON,
                    current.x(), current.y(), current.width(), current.height())
                    .config(UiPresentation.usesHdDensity() ? "hd" : "fhd")
                    .color(!current.isActive() || current.isPressed() ? 0xFFAAAAAA : 0xFFFFFFFF).draw(graphics);
                this.text(graphics, current.getMessage().getString(), current.getX() + GAP / 2,
                    current.getY(), current.getWidth() - GAP, current.isActive() ? WHITE : MUTED, Draw.TextAlign.CENTER);
            }).build();
        button.setMessage(Component.literal(label));
        return button;
    }

    private void toggleDirectionList() {
        if (this.directionList != null) {
            this.closeDirectionList();
            return;
        }
        if (this.editingRings()) {
            this.showDirections(Orientation.VALUES, this.ringOrientation, Orientation::label, value -> this.ringOrientation = value);
        } else {
            this.showDirections(DIRECTIONS, this.direction, GlideEditorScreen::directionLabel, value -> this.direction = value);
        }
    }

    private <T> void showDirections(List<T> values, T selected, Function<T, String> label, Consumer<T> choose) {
        int visibleRows = Math.min(values.size(), 5);
        int height = visibleRows * (this.row + 2) + 8;
        int below = this.directionButton.getBottom() + 2;
        int top = below + height <= this.top + this.panelHeight - GAP
            ? below : Math.max(this.top + this.row, this.directionButton.getY() - height - 2);
        this.directionList = new ScrollPanelElement.Builder(this.directionButton.getX(), top, this.directionButton.getWidth(), height)
            .withPadding(4).withSpacing(2)
            .withRenderer((graphics, widget, mouseX, mouseY, tick) -> texture(INSET, graphics,
                widget.x(), widget.y(), widget.width(), widget.height())).build();
        styleScrollbar(this.directionList);
        int width = this.directionButton.getWidth() - (values.size() > visibleRows ? 18 : 8);
        for (T value : values) {
            this.directionList.addChild(this.button(label.apply(value), 0, 0, width, () -> {
                choose.accept(value);
                this.updateDirectionLabel();
                this.closeDirectionList();
                this.applyPosition();
            }, () -> value.equals(selected)));
        }
        this.addRenderableWidget(this.directionList);
        this.directionList.scrollToImmediately(0, (this.row + 2.0) * Math.max(0, values.indexOf(selected) - visibleRows / 2));
    }

    private void closeDirectionList() {
        if (this.directionList != null) {
            if (this.getFocused() == this.directionList) {
                this.setFocused(this.directionButton);
            }
            this.removeWidget(this.directionList);
            this.directionList = null;
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        ScrollPanelElement list = this.directionList;
        if (list != null) {
            if (list.isMouseOver(event.x(), event.y())) {
                if (list.mouseClicked(event, doubleClick) && this.directionList == list) {
                    this.setFocused(list);
                    this.setDragging(true);
                }
                return true;
            }
            if (!this.directionButton.isMouseOver(event.x(), event.y())) {
                this.closeDirectionList();
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape() && this.directionList != null) {
            this.closeDirectionList();
            return true;
        }
        if (this.getFocused() instanceof CoordinateField
            && (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER)) {
            this.applyAndReport();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        texture(PANEL, graphics, this.left, this.top, this.panelWidth, this.panelHeight);
        texture(HEADER, graphics, this.left, this.top, this.panelWidth, this.row);
        String filename = this.session.file() == null ? "" : "  ·  " + this.session.file().getFileName() + (this.session.dirty() ? " *" : "");
        Draw.text(Component.literal(this.title.getString() + filename), this.left + this.panelWidth / 2, this.top + this.row / 4)
            .font(TITLE_FONT).scale(this.textScale()).color(0xFF303030).shadow(false).align(Draw.TextAlign.CENTER)
            .wrap(this.panelWidth - 2 * GAP).maxLines(1).draw(graphics);

        if (this.pendingFileAction != null) {
            this.text(graphics, "Hay cambios sin guardar. ¿Descartarlos para cambiar de archivo?", this.left + 2 * GAP,
                this.bodyTop, this.panelWidth - 4 * GAP, WHITE, Draw.TextAlign.LEFT);
        } else if (this.session.map() == null) {
            this.text(graphics, "Abre un JSON o crea uno para empezar", this.left + 2 * GAP, this.bodyTop,
                this.panelWidth - 4 * GAP, WHITE, Draw.TextAlign.CENTER);
        } else {
            this.drawEditor(graphics);
        }
        if (this.pendingFileAction == null) {
            this.text(graphics, this.status, this.left + GAP, this.footerY, this.panelWidth - this.fileButtonWidth() - 3 * GAP,
                0xFFFFD780, Draw.TextAlign.LEFT);
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void drawEditor(GuiGraphicsExtractor graphics) {
        int height = this.footerY - this.bodyTop - GAP;
        texture(INSET, graphics, this.left + GAP, this.bodyTop, this.sidebarWidth, height);
        texture(INSET, graphics, this.inspectorX, this.bodyTop, this.inspectorWidth, height);
        if (this.objectCount() == 0) {
            this.text(graphics, this.editingRings() ? "Todavía no hay anillos" : "Todavía no hay boosters",
                this.left + 2 * GAP, this.bodyTop + this.row + GAP,
                this.sidebarWidth - 2 * GAP, MUTED, Draw.TextAlign.LEFT);
        }

        var start = this.session.map().start();
        Vec3 position = start.position();
        int x = this.inspectorX + GAP;
        int startWidth = this.inspectorWidth - 3 * GAP - Math.min(142, (this.inspectorWidth - 2 * GAP) / 2);
        this.text(graphics, String.format(Locale.ROOT, "Inicio  %.1f, %.1f, %.1f", position.x, position.y, position.z),
            x, this.bodyTop + GAP, startWidth, WHITE, Draw.TextAlign.LEFT);
        this.text(graphics, String.format(Locale.ROOT, "Vista  %.0f°, %.0f°", start.yaw(), start.pitch()),
            x, this.bodyTop + GAP + this.row / 2, startWidth, MUTED, Draw.TextAlign.LEFT);
        if (this.session.tab() == Tab.COURSE) {
            this.session.map().finish().ifPresent(finish -> this.text(graphics,
                String.format(Locale.ROOT, "Meta  %.1f, %.1f, %.1f", finish.position().x, finish.position().y, finish.position().z),
                x, this.footerY - this.row, this.inspectorWidth - 2 * GAP, MUTED, Draw.TextAlign.LEFT));
        } else if (this.x != null) {
            this.text(graphics, this.selectionDetails(), x, this.bodyTop + this.row + GAP,
                this.inspectorWidth - 2 * GAP, MUTED, Draw.TextAlign.LEFT);
        }
    }

    private String selectionDetails() {
        if (this.editingRings()) {
            var type = this.session.selectedRing().type();
            return String.format(Locale.ROOT, "Anillo %d  ·  Medium  ·  Ø %.0f × %.0f",
                this.selectedIndex() + 1, type.diameter(), type.depth());
        }
        var type = this.session.selected().type();
        return String.format(Locale.ROOT, "Booster %d  ·  Medium  ·  %.0f × %.0f × %.0f",
            this.selectedIndex() + 1, type.length(), type.height(), type.width());
    }

    private void drawCoordinate(GuiGraphicsExtractor graphics, EditBoxElement field) {
        texture(field.isFocused() ? HIGHLIGHT : BUTTON, graphics, field.x(), field.y(), field.width(), field.height());
        int inset = 3;
        int textX = field.getX() + inset;
        int textY = field.getY() + (field.getHeight() - this.font.lineHeight) / 2;
        int end = field.getX() + field.getWidth() - inset;
        graphics.enableScissor(textX, field.getY(), end, field.getBottom());
        try {
            if (field.isFocused() && field.hasSelection()) {
                int start = textX + this.font.width(field.value().substring(0, field.selectionStart()));
                int stop = start + this.font.width(field.selectedText());
                Draw.rectangle(start, textY, stop - start, this.font.lineHeight).color(0xFF41648A).draw(graphics);
            }
            graphics.text(this.font, field.value(), textX, textY, WHITE, false);
            if (field.isCursorVisible()) {
                int cursor = textX + this.font.width(field.value().substring(0, field.cursorPosition()));
                Draw.rectangle(cursor, textY, 1, this.font.lineHeight).color(WHITE).draw(graphics);
            }
            int labelWidth = this.font.width(field.getMessage());
            if (textX + this.font.width(field.value()) + GAP < end - labelWidth) {
                graphics.text(this.font, field.getMessage(), end - labelWidth, textY, MUTED, false);
            }
        } finally {
            graphics.disableScissor();
        }
    }

    private void text(GuiGraphicsExtractor graphics, String value, int x, int y, int width, int color, Draw.TextAlign align) {
        if (width <= 0 || value.isEmpty()) {
            return;
        }
        Draw.TextBuilder text = Draw.text(Component.literal(value)).font(TEXT_FONT).scale(this.textScale()).shadow(false)
            .color(color).wrap(width).maxLines(1).align(align);
        text.position(align == Draw.TextAlign.CENTER ? x + width / 2 : x, y + (this.row - text.height()) / 2).draw(graphics);
    }

    private float textScale() {
        return Math.min(1.0F, this.row / 32.0F);
    }

    private int fileButtonWidth() {
        return Math.min(126, (this.panelWidth - 4 * GAP) / 3);
    }

    private static void texture(Asset asset, GuiGraphicsExtractor graphics, float x, float y, float width, float height) {
        Draw.imageFromMeta(asset, x, y, width, height).config(UiPresentation.usesHdDensity() ? "hd" : "fhd").draw(graphics);
    }

    private void chooseDocument(FileAction action) {
        if (!this.applyPosition()) {
            return;
        }
        if (this.session.dirty()) {
            this.pendingFileAction = action;
            this.refreshWidgets();
        } else {
            this.showFilePicker(action);
        }
    }

    private void confirmFileChange() {
        FileAction action = this.pendingFileAction;
        this.cancelFileChange();
        this.showFilePicker(action);
    }

    private void cancelFileChange() {
        this.pendingFileAction = null;
        this.rebuildWidgets();
    }

    private void showFilePicker(FileAction action) {
        var player = Client.get(0).player();
        var server = this.minecraft.getSingleplayerServer();
        if (player == null || server == null) {
            return;
        }

        boolean create = action == FileAction.CREATE;
        Path root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        String initial = create ? root.resolve("glide.json").toString() : root + File.separator;
        String result;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var filter = stack.pointers(stack.UTF8("*.json"));
            result = create ? TinyFileDialogs.tinyfd_saveFileDialog("Nuevo mapa de Glide", initial, filter, "JSON")
                : TinyFileDialogs.tinyfd_openFileDialog("Abrir mapa de Glide", initial, filter, "JSON", false);
        }
        if (result == null) {
            return;
        }
        if (create && !result.toLowerCase(Locale.ROOT).endsWith(".json")) {
            result += ".json";
        }

        try {
            Path path = Path.of(result).toAbsolutePath().normalize();
            if (create) {
                this.session.newFile(path, player);
                this.status = "Mapa nuevo. Pulsa Guardar para crear el archivo.";
            } else {
                this.session.openFile(path);
                this.status = "Mapa cargado";
            }
            this.objectScroll = 0;
            this.rebuildWidgets();
        } catch (IOException | IllegalArgumentException exception) {
            this.status = exception.getMessage() == null ? "No se pudo abrir el archivo" : exception.getMessage();
        }
    }

    private void save() {
        if (this.applyPosition()) {
            try {
                this.session.save();
                this.status = "Cambios guardados";
            } catch (IOException exception) {
                this.status = "No se pudo guardar: " + exception.getMessage();
            }
        }
    }

    private boolean editingRings() {
        return this.session.tab() != Tab.BOOSTERS;
    }

    private int objectCount() {
        return this.editingRings() ? this.session.map().rings().size() : this.session.previews().size();
    }

    private int selectedIndex() {
        return this.editingRings() ? this.session.selectedRingIndex() : this.session.selectedIndex();
    }

    private String objectLabel(int index) {
        if (this.editingRings()) {
            GlideRing ring = this.session.map().rings().get(index);
            if (this.session.tab() == Tab.COURSE) {
                String label = this.session.courseLabels().get(ring.id());
                return label == null ? "Anillo " + (index + 1) : label + "  ·  Anillo " + (index + 1);
            }
            return "Anillo " + (index + 1) + "  ·  " + ring.orientation().label();
        }
        var booster = this.session.previews().get(index).booster();
        return "Booster " + (index + 1) + "  ·  " + GlideMapData.directionName(booster.direction());
    }

    private void changeTab(Tab tab) {
        if (this.session.tab() != tab && this.applyPosition()) {
            this.session.setTab(tab);
            this.objectScroll = -1;
            this.rebuildWidgets();
        }
    }

    private void selectObject(int index) {
        if (this.applyPosition()) {
            this.closeDirectionList();
            if (this.editingRings()) {
                this.session.selectRing(index);
            } else {
                this.session.select(index);
            }
            if (this.session.tab() == Tab.COURSE) {
                this.refreshWidgets();
            } else {
                this.loadSelection();
            }
        }
    }

    private void loadSelection() {
        if (this.editingRings()) {
            GlideRing ring = this.session.selectedRing();
            Vec3 position = ring.position();
            this.x.setValue(Double.toString(position.x));
            this.y.setValue(Double.toString(position.y));
            this.z.setValue(Double.toString(position.z));
            this.ringOrientation = ring.orientation();
        } else {
            var booster = this.session.selected();
            this.x.setValue(Integer.toString(booster.position().getX()));
            this.y.setValue(Integer.toString(booster.position().getY()));
            this.z.setValue(Integer.toString(booster.position().getZ()));
            this.direction = booster.direction();
        }
        this.updateDirectionLabel();
    }

    private void updateDirectionLabel() {
        String label = this.editingRings() ? this.ringOrientation.label() : directionLabel(this.direction);
        this.directionButton.setMessage(Component.literal(label + "  v"));
    }

    private static String directionLabel(Direction direction) {
        return switch (direction) {
            case NORTH -> "Norte";
            case EAST -> "Este";
            case SOUTH -> "Sur";
            case WEST -> "Oeste";
            default -> throw new IllegalArgumentException("El booster necesita una dirección horizontal");
        };
    }

    private void refreshWidgets() {
        if (this.objectList != null) {
            this.objectScroll = this.objectList.scrollY();
        }
        this.rebuildWidgets();
    }

    private void pick(Pick action) {
        if (this.applyPosition()) {
            this.session.beginPick(action);
        }
    }

    private void applyAndReport() {
        if (this.applyPosition()) {
            this.status = "Posición y dirección aplicadas";
        }
    }

    private boolean applyPosition() {
        if (this.finishSize != null) {
            return this.applyFinishSize();
        }
        if (this.x == null) {
            return true;
        }
        try {
            if (this.editingRings()) {
                Vec3 position = new Vec3(Double.parseDouble(this.x.value()), Double.parseDouble(this.y.value()),
                    Double.parseDouble(this.z.value()));
                if (!GlideMapData.isValidPosition(position)) {
                    throw new NumberFormatException();
                }
                this.session.updateSelectedRing(position, this.ringOrientation);
            } else {
                BlockPos position = new BlockPos(Integer.parseInt(this.x.value()), Integer.parseInt(this.y.value()),
                    Integer.parseInt(this.z.value()));
                if (!GlideMapData.isValidPosition(Vec3.atLowerCornerOf(position))) {
                    throw new NumberFormatException();
                }
                this.session.updateSelected(position, this.direction);
            }
            int selected = this.selectedIndex();
            this.objectList.childWidgets().get(selected).setMessage(Component.literal(this.objectLabel(selected)));
            return true;
        } catch (NumberFormatException ignored) {
            this.status = this.editingRings() ? "Introduce coordenadas X, Y y Z válidas"
                : "Introduce coordenadas enteras X, Y y Z válidas";
            return false;
        }
    }

    @Override
    public void onClose() {
        if (this.pendingFileAction != null) {
            this.cancelFileChange();
        } else if (this.applyPosition()) {
            super.onClose();
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Keep the world visible around the editor.
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private enum FileAction { OPEN, CREATE }

    private static final class CoordinateField extends EditBoxElement {
        private final String format;

        private CoordinateField(int x, int y, int width, int height, Component label, boolean decimal) {
            super(x, y, width, height, label);
            this.format = decimal ? "-?[0-9]*(?:\\.[0-9]*)?(?:[eE][+-]?[0-9]*)?" : "-?[0-9]*";
        }

        @Override
        public void insertText(String text) {
            int start = this.selectionStart();
            String value = this.value();
            if ((value.substring(0, start) + text + value.substring(this.selectionEnd())).matches(this.format)) {
                super.insertText(text);
            }
        }

        @Override
        public void setValue(String value) {
            if (value != null && value.matches(this.format)) {
                super.setValue(value);
            }
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            if (this.canConsumeInput() && event.isPaste()) {
                this.insertText(Minecraft.getInstance().keyboardHandler.getClipboard());
                return true;
            }
            return super.keyPressed(event);
        }
    }
}
