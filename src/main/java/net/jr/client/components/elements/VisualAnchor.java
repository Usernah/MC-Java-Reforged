package net.jr.client.components.elements;

import java.util.Locale;


public final class VisualAnchor {
    public static final VisualAnchor NONE = new VisualAnchor(Horizontal.NONE, Vertical.NONE);
    public static final VisualAnchor TOP_LEFT = new VisualAnchor(Horizontal.LEFT, Vertical.TOP);
    public static final VisualAnchor TOP_CENTER = new VisualAnchor(Horizontal.CENTER, Vertical.TOP);
    public static final VisualAnchor TOP_RIGHT = new VisualAnchor(Horizontal.RIGHT, Vertical.TOP);
    public static final VisualAnchor CENTER_LEFT = new VisualAnchor(Horizontal.LEFT, Vertical.CENTER);
    public static final VisualAnchor CENTER = new VisualAnchor(Horizontal.CENTER, Vertical.CENTER);
    public static final VisualAnchor CENTER_RIGHT = new VisualAnchor(Horizontal.RIGHT, Vertical.CENTER);
    public static final VisualAnchor BOTTOM_LEFT = new VisualAnchor(Horizontal.LEFT, Vertical.BOTTOM);
    public static final VisualAnchor BOTTOM_CENTER = new VisualAnchor(Horizontal.CENTER, Vertical.BOTTOM);
    public static final VisualAnchor BOTTOM_RIGHT = new VisualAnchor(Horizontal.RIGHT, Vertical.BOTTOM);

    private final Horizontal horizontal;
    private final Vertical vertical;
    private final boolean safeZone;
    private final VisualAnchor safeVariant;

    private VisualAnchor(Horizontal horizontal, Vertical vertical) {
        this(horizontal, vertical, false);
    }

    private VisualAnchor(Horizontal horizontal, Vertical vertical, boolean safeZone) {
        this.horizontal = horizontal;
        this.vertical = vertical;
        this.safeZone = safeZone;
        this.safeVariant = safeZone || horizontal == Horizontal.NONE
            ? this : new VisualAnchor(horizontal, vertical, true);
    }

    public VisualAnchor inSafeZone() {
        return this.safeVariant;
    }

    public boolean usesSafeZone() {
        return this.safeZone;
    }

    public float resolveX(float offset, float width, float viewportWidth) {
        return this.resolveX(offset, width, 0.0F, viewportWidth);
    }

    public float resolveX(float offset, float width, float referenceX, float referenceWidth) {
        return switch (this.horizontal) {
            case NONE, LEFT -> referenceX + offset;
            case CENTER -> referenceX + referenceWidth / 2.0F + offset - width / 2.0F;
            case RIGHT -> referenceX + referenceWidth + offset - width;
        };
    }

    public float resolveY(float offset, float height, float viewportHeight) {
        return this.resolveY(offset, height, 0.0F, viewportHeight);
    }

    public float resolveY(float offset, float height, float referenceY, float referenceHeight) {
        return switch (this.vertical) {
            case NONE, TOP -> referenceY + offset;
            case CENTER -> referenceY + referenceHeight / 2.0F + offset - height / 2.0F;
            case BOTTOM -> referenceY + referenceHeight + offset - height;
        };
    }

    public boolean isExplicit() {
        return this.horizontal != Horizontal.NONE;
    }

    public static VisualAnchor parse(String value) {
        if (value == null || value.isBlank()) {
            return NONE;
        }
        String normalized = value.trim()
            .toUpperCase(Locale.ROOT)
            .replace('-', '_')
            .replace(' ', '_');
        return switch (normalized) {
            case "NONE" -> NONE;
            case "TOP_LEFT" -> TOP_LEFT;
            case "TOP_CENTER" -> TOP_CENTER;
            case "TOP_RIGHT" -> TOP_RIGHT;
            case "CENTER_LEFT" -> CENTER_LEFT;
            case "CENTER" -> CENTER;
            case "CENTER_RIGHT" -> CENTER_RIGHT;
            case "BOTTOM_LEFT" -> BOTTOM_LEFT;
            case "BOTTOM_CENTER" -> BOTTOM_CENTER;
            case "BOTTOM_RIGHT" -> BOTTOM_RIGHT;
            default -> throw new IllegalArgumentException("Unsupported visual anchor '" + value + "'");
        };
    }

    private enum Horizontal {
        NONE,
        LEFT,
        CENTER,
        RIGHT
    }

    private enum Vertical {
        NONE,
        TOP,
        CENTER,
        BOTTOM
    }
}
