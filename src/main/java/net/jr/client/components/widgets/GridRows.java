package net.jr.client.components.widgets;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

final class GridRows {
    private GridRows() {}

    static List<Row> pack(int size, int columns, IntUnaryOperator spanAt) {
        List<Row> rows = new ArrayList<>();
        int start = 0;
        int occupied = 0;
        for (int index = 0; index < size; index++) {
            int span = spanAt.applyAsInt(index);
            if (span > columns - occupied) {
                rows.add(new Row(start, index));
                start = index;
                occupied = 0;
            }
            occupied += span;
        }
        if (start < size) rows.add(new Row(start, size));
        return rows;
    }

    static float spanWidth(float columnWidth, float gap, int span) {
        return span * columnWidth + (span - 1) * gap;
    }

    record Row(int start, int end) {}
}
