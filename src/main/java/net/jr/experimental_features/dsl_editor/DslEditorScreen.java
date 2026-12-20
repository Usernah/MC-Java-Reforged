package net.jr.experimental_features.dsl_editor;

import static net.jr.experimental_features.dsl_editor.DslEditorMetrics.size;

import java.util.Comparator;
import java.util.List;
import net.jr.api.client.ui.FramebufferScreen;
import net.jr.api.client.ui.UiFile;
import net.jr.api.client.ui.UiFileType;
import net.jr.api.client.ui.UiRegister;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class DslEditorScreen extends Screen implements FramebufferScreen {
    private static final List<UiFileType> CATEGORIES =
        List.of(UiFileType.CONTAINER, UiFileType.SCREEN, UiFileType.OVERLAY);
    private static final int LEFT = size(28);
    private static final int TABS_Y = size(53);
    private static final int TAB_HEIGHT = size(24);
    private static final int TAB_GAP = size(8);
    private static final int LIST_Y = size(92);
    private static final int ROW_HEIGHT = size(28);
    private static final int ROW_GAP = size(3);

    private final Screen previous;
    private final List<UiFile> files = UiRegister.allRegisteredFiles().stream()
        .sorted(Comparator.comparing(UiFile::path).thenComparing(UiFile::modId))
        .toList();
    private UiFileType category = UiFileType.CONTAINER;
    private int scroll;

    public DslEditorScreen(Screen previous) {
        super(Component.literal("Editor DSL"));
        this.previous = previous;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0xFF111419);
        this.label(graphics, this.getTitle(), LEFT, size(24), 0xFFFFFFFF);
        int tabWidth = this.tabWidth();
        for (int index = 0; index < CATEGORIES.size(); index++) {
            UiFileType type = CATEGORIES.get(index);
            int x = LEFT + index * (tabWidth + TAB_GAP);
            int color = this.category == type ? 0xFF187A99 : 0xFF292F36;
            graphics.fill(x, TABS_Y, x + tabWidth, TABS_Y + TAB_HEIGHT, color);
            String label = switch (type) {
                case CONTAINER -> "Contenedores";
                case SCREEN -> "Pantallas";
                case OVERLAY -> "Overlays";
                default -> throw new IllegalStateException("Tipo de vista previa inesperado");
            };
            this.rowLabel(graphics, label, x, TABS_Y, tabWidth, TAB_HEIGHT, 0xFFFFFFFF);
        }
        List<UiFile> visible = this.visibleFiles();
        this.clampScroll(visible.size());
        int right = this.listRight();
        for (int row = 0; row < this.visibleRows() && row + this.scroll < visible.size(); row++) {
            UiFile file = visible.get(row + this.scroll);
            int y = LIST_Y + row * ROW_HEIGHT;
            int height = ROW_HEIGHT - ROW_GAP;
            boolean hovered = mouseX >= LEFT && mouseX < right && mouseY >= y && mouseY < y + height;
            graphics.fill(LEFT, y, right, y + height, hovered ? 0xFF404954 : 0xFF262C34);
            this.rowLabel(graphics, file.path(), LEFT, y, right - LEFT, height, 0xFFE8E8E8);
        }
        this.label(graphics, Component.literal("F10 vuelve a la pantalla anterior"), LEFT, this.height - size(18), 0xFF9A9FA8);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT || event.x() < LEFT) return false;
        if (event.y() >= TABS_Y && event.y() < TABS_Y + TAB_HEIGHT) {
            int width = this.tabWidth();
            int offset = (int)event.x() - LEFT;
            int index = offset / (width + TAB_GAP);
            if (index < CATEGORIES.size() && offset % (width + TAB_GAP) < width) {
                this.category = CATEGORIES.get(index);
                this.scroll = 0;
                return true;
            }
        }
        if (event.x() >= this.listRight() || event.y() < LIST_Y) return false;
        int offset = (int)event.y() - LIST_Y;
        int row = offset / ROW_HEIGHT;
        List<UiFile> visible = this.visibleFiles();
        if (row < this.visibleRows() && offset % ROW_HEIGHT < ROW_HEIGHT - ROW_GAP
                && row + this.scroll < visible.size()) {
            DslEditorKeyHandler.openPreview(new DslEditorPreviewScreen(this, visible.get(row + this.scroll)));
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        this.scroll -= (int)Math.signum(vertical);
        this.clampScroll(this.visibleFiles().size());
        return true;
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.previous);
    }

    private List<UiFile> visibleFiles() {
        return this.files.stream().filter(file -> file.type() == this.category).toList();
    }

    private int visibleRows() {
        return Math.max(0, (this.height - LIST_Y - size(26)) / ROW_HEIGHT);
    }

    private void clampScroll(int count) {
        this.scroll = Math.clamp(this.scroll, 0, Math.max(0, count - this.visibleRows()));
    }

    private int tabWidth() {
        int available = this.width - 2 * LEFT - (CATEGORIES.size() - 1) * TAB_GAP;
        return Math.clamp(available / CATEGORIES.size(), 1, size(130));
    }

    private int listRight() {
        return Math.min(this.width - LEFT, size(728));
    }

    private void rowLabel(GuiGraphicsExtractor graphics, String text, int x, int y, int width, int height, int color) {
        int padding = size(9);
        String fitted = DslEditorMetrics.fitText(this.font, text, width - 2 * padding);
        this.label(graphics, Component.literal(fitted), x + padding,
            y + (height - DslEditorMetrics.textHeight(this.font)) / 2, color);
    }

    private void label(GuiGraphicsExtractor graphics, Component text, int x, int y, int color) {
        DslEditorMetrics.drawText(graphics, this.font, text, x, y, color);
    }
}
