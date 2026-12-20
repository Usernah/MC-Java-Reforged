package net.jr.client.render;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.ScreenArea;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class GuiLayerIntersections {
    private static final int TILE_SIZE = 32;
    private static final int MAX_TILES_PER_RECTANGLE = 16;
    private final Map<List<? extends ScreenArea>, Layer> layers = new IdentityHashMap<>();

    public boolean intersects(ScreenRectangle query, List<? extends ScreenArea> elements) {
        Tiles tiles = Tiles.of(query);
        if (!tiles.isSmall()) {
            for (ScreenArea element : elements) {
                ScreenRectangle bounds = element.bounds();
                if (bounds != null && bounds.intersects(query)) {
                    return true;
                }
            }
            return false;
        }

        // The render state appends elements during extraction and resets after drawing.
        Layer layer = this.layers.computeIfAbsent(elements, ignored -> new Layer());
        layer.indexNewElements(elements);
        if (containsIntersection(layer.largeBounds, query)) {
            return true;
        }
        for (int y = tiles.top; y <= tiles.bottom; y++) {
            for (int x = tiles.left; x <= tiles.right; x++) {
                List<ScreenRectangle> candidates = layer.buckets.get(tileKey(x, y));
                if (candidates != null && containsIntersection(candidates, query)) {
                    return true;
                }
            }
        }
        return false;
    }

    public void reset() {
        this.layers.clear();
    }

    private static boolean containsIntersection(List<ScreenRectangle> candidates, ScreenRectangle query) {
        for (int i = 0; i < candidates.size(); i++) {
            if (candidates.get(i).intersects(query)) {
                return true;
            }
        }
        return false;
    }

    private static long tileKey(int x, int y) {
        return ((long)x << 32) | Integer.toUnsignedLong(y);
    }

    private static final class Layer {
        private final Long2ObjectOpenHashMap<List<ScreenRectangle>> buckets = new Long2ObjectOpenHashMap<>();
        private final List<ScreenRectangle> largeBounds = new ArrayList<>();
        private int indexedSize;

        private void indexNewElements(List<? extends ScreenArea> elements) {
            if (this.indexedSize > elements.size()) {
                this.buckets.clear();
                this.largeBounds.clear();
                this.indexedSize = 0;
            }
            for (int i = this.indexedSize; i < elements.size(); i++) {
                ScreenRectangle bounds = elements.get(i).bounds();
                if (bounds == null) {
                    continue;
                }
                Tiles tiles = Tiles.of(bounds);
                if (!tiles.isSmall()) {
                    this.largeBounds.add(bounds);
                    continue;
                }
                for (int y = tiles.top; y <= tiles.bottom; y++) {
                    for (int x = tiles.left; x <= tiles.right; x++) {
                        this.buckets.computeIfAbsent(tileKey(x, y), ignored -> new ArrayList<>()).add(bounds);
                    }
                }
            }
            this.indexedSize = elements.size();
        }
    }

    private record Tiles(int left, int top, int right, int bottom) {
        private static Tiles of(ScreenRectangle bounds) {
            if (bounds.right() <= bounds.left() || bounds.bottom() <= bounds.top()) {
                return new Tiles(0, 0, -1, -1);
            }
            return new Tiles(
                Math.floorDiv(bounds.left(), TILE_SIZE),
                Math.floorDiv(bounds.top(), TILE_SIZE),
                Math.floorDiv(bounds.right() - 1, TILE_SIZE),
                Math.floorDiv(bounds.bottom() - 1, TILE_SIZE)
            );
        }

        private boolean isSmall() {
            return this.left <= this.right && this.top <= this.bottom
                && (long)(this.right - this.left + 1) * (this.bottom - this.top + 1) <= MAX_TILES_PER_RECTANGLE;
        }
    }
}
