package net.jr.client.components.widgets;

import net.jr.client.components.elements.VisualElementsInterface;
import net.jr.client.components.elements.VisualState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;


public final class GridLayout implements VisualElementsInterface {
    private final VisualState visualState;
    private final List<VisualElementsInterface> children = new ArrayList<>();
    private final Map<VisualElementsInterface, Integer> columnSpans = new IdentityHashMap<>();

    private int columns = 1;
    private int horizontalGap;
    private int verticalGap;
    private GridDirection direction = GridDirection.horizontal(
        GridDirection.VerticalAlignment.TOP
    );

    public GridLayout(float x, float y) {
        this.visualState = new VisualState(x, y, 0.0F, 0.0F);
    }

    @Override
    public VisualState visualState() {
        return this.visualState;
    }

    public void addChild(VisualElementsInterface child) {
        this.addChild(child, 1);
    }

    public void addChild(VisualElementsInterface child, int columnSpan) {
        if (child != null) {
            child.setLayoutParent(this);
            this.children.add(child);
            if (columnSpan > 1) this.columnSpans.put(child, columnSpan);
            this.layoutChildren();
        }
    }

    public void removeChild(VisualElementsInterface child) {
        if (this.children.remove(child)) {
            boolean spanning = !this.columnSpans.isEmpty();
            if (spanning && !(child instanceof GridLayout)) {
                child.setWidth(child.baseWidth());
            }
            this.columnSpans.remove(child);
            if (spanning && this.columnSpans.isEmpty()) this.restoreChildWidths();
            child.setLayoutParent(null);
            this.layoutChildren();
        }
    }

    public void clearChildren() {
        if (!this.columnSpans.isEmpty()) this.restoreChildWidths();
        this.children.forEach(child -> child.setLayoutParent(null));
        this.children.clear();
        this.columnSpans.clear();
        this.setSize(0.0F, 0.0F);
    }

    public List<VisualElementsInterface> children() {
        return Collections.unmodifiableList(this.children);
    }

    @Override
    public Object dslValue(String property) {
        return switch (property) {
            case "size", "count" -> this.children.size();
            case "visible_size", "visible_count" -> this.children.stream()
                .filter(VisualElementsInterface::visible)
                .count();
            case "columns" -> this.columns;
            case "horizontal_gap" -> this.horizontalGap;
            case "vertical_gap" -> this.verticalGap;
            default -> VisualElementsInterface.super.dslValue(property);
        };
    }

    public int columns() {
        return this.columns;
    }

    public void setColumns(int columns) {
        if (columns <= 0) {
            throw new IllegalArgumentException("Grid columns must be greater than zero");
        }
        this.columns = columns;
        this.layoutChildren();
    }

    public int horizontalGap() {
        return this.horizontalGap;
    }

    public void setHorizontalGap(int gap) {
        if (gap < 0) {
            throw new IllegalArgumentException("Grid horizontal gap cannot be negative");
        }
        this.horizontalGap = gap;
        this.layoutChildren();
    }

    public int verticalGap() {
        return this.verticalGap;
    }

    public void setVerticalGap(int gap) {
        if (gap < 0) {
            throw new IllegalArgumentException("Grid vertical gap cannot be negative");
        }
        this.verticalGap = gap;
        this.layoutChildren();
    }

    public GridDirection direction() {
        return this.direction;
    }

    public void setDirection(GridDirection direction) {
        this.direction = Objects.requireNonNull(direction, "direction");
        this.layoutChildren();
    }

    public void layoutChildren() {
        List<VisualElementsInterface> visibleChildren = this.children.stream()
            .filter(VisualElementsInterface::visible)
            .toList();
        if (visibleChildren.isEmpty()) {
            this.setSize(0.0F, 0.0F);
            return;
        }
        if (!this.columnSpans.isEmpty()) {
            this.layoutSpannedRows(visibleChildren);
            return;
        }

        GridMetrics metrics = this.measure(visibleChildren);
        this.setSize(metrics.width(), metrics.height());
        for (int index = 0; index < visibleChildren.size(); index++) {
            VisualElementsInterface child = visibleChildren.get(index);
            Cell cell = metrics.cells().get(index);
            float childX = metrics.columnX()[cell.column()];
            float childY = metrics.rowY()[cell.row()];
            if (this.direction.axis() == GridDirection.Axis.HORIZONTAL) {
                childY += this.direction.crossOffset(
                    metrics.rowHeights()[cell.row()], child.height()
                );
            } else {
                childX += this.direction.crossOffset(
                    metrics.columnWidths()[cell.column()], child.width()
                );
            }
            child.setPosition(childX, childY);
        }
    }

    private void restoreChildWidths() {
        for (var child : this.children) {
            if (!(child instanceof GridLayout)) child.setWidth(child.baseWidth());
        }
    }

    private void layoutSpannedRows(List<VisualElementsInterface> visibleChildren) {
        float columnWidth = 0.0F;
        for (var child : visibleChildren) {
            int span = this.columnSpan(child);
            float width = child instanceof GridLayout ? child.width() : child.baseWidth();
            columnWidth = Math.max(columnWidth, (width - (span - 1) * this.horizontalGap) / span);
        }
        var rows = GridRows.pack(visibleChildren.size(), this.columns,
            index -> this.columnSpan(visibleChildren.get(index)));
        float y = 0.0F;
        for (var row : rows) {
            float rowHeight = 0.0F;
            for (int index = row.start(); index < row.end(); index++) {
                rowHeight = Math.max(rowHeight, visibleChildren.get(index).height());
            }
            float x = 0.0F;
            for (int index = row.start(); index < row.end(); index++) {
                var child = visibleChildren.get(index);
                float width = GridRows.spanWidth(columnWidth, this.horizontalGap, this.columnSpan(child));
                if (!(child instanceof GridLayout)) child.setWidth(width);
                float dy = this.direction.axis() == GridDirection.Axis.HORIZONTAL
                    ? this.direction.crossOffset(rowHeight, child.height()) : 0.0F;
                child.setPosition(x, y + dy);
                x += width + this.horizontalGap;
            }
            y += rowHeight + this.verticalGap;
        }
        this.setSize(GridRows.spanWidth(columnWidth, this.horizontalGap, this.columns), y - this.verticalGap);
    }

    private int columnSpan(VisualElementsInterface child) {
        return Math.min(this.columns, this.columnSpans.getOrDefault(child, 1));
    }

    private GridMetrics measure(List<VisualElementsInterface> visibleChildren) {
        int usedColumns = Math.min(this.columns, visibleChildren.size());
        int rows = divideRoundUp(visibleChildren.size(), usedColumns);
        if (this.direction.axis() == GridDirection.Axis.VERTICAL) {
            usedColumns = divideRoundUp(visibleChildren.size(), rows);
        }

        float[] columnWidths = new float[usedColumns];
        float[] rowHeights = new float[rows];
        List<Cell> cells = new ArrayList<>(visibleChildren.size());
        for (int index = 0; index < visibleChildren.size(); index++) {
            Cell cell = this.cell(index, rows, usedColumns);
            VisualElementsInterface child = visibleChildren.get(index);
            cells.add(cell);
            columnWidths[cell.column()] = Math.max(columnWidths[cell.column()], child.width());
            rowHeights[cell.row()] = Math.max(rowHeights[cell.row()], child.height());
        }

        float[] columnX = offsets(columnWidths, this.horizontalGap);
        float[] rowY = offsets(rowHeights, this.verticalGap);
        float width = total(columnWidths, this.horizontalGap);
        float height = total(rowHeights, this.verticalGap);
        return new GridMetrics(
            columnWidths, rowHeights, columnX, rowY, List.copyOf(cells), width, height
        );
    }

    private Cell cell(int index, int rows, int usedColumns) {
        if (this.direction.axis() == GridDirection.Axis.HORIZONTAL) {
            return new Cell(index / usedColumns, index % usedColumns);
        }
        return new Cell(index % rows, index / rows);
    }

    private static int divideRoundUp(int value, int divisor) {
        return (value + divisor - 1) / divisor;
    }

    private static float[] offsets(float[] sizes, int gap) {
        float[] offsets = new float[sizes.length];
        for (int index = 1; index < sizes.length; index++) {
            offsets[index] = offsets[index - 1] + sizes[index - 1] + gap;
        }
        return offsets;
    }

    private static float total(float[] sizes, int gap) {
        float total = 0.0F;
        for (float size : sizes) {
            total += size;
        }
        return total + Math.max(0, sizes.length - 1) * gap;
    }

    private record Cell(int row, int column) {
    }

    private record GridMetrics(
        float[] columnWidths,
        float[] rowHeights,
        float[] columnX,
        float[] rowY,
        List<Cell> cells,
        float width,
        float height
    ) {
    }
}
