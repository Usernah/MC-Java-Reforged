package net.jr.client.runtime.viewport;

import net.jr.api.client.ui.Viewport;
import net.jr.client.runtime.ClientRuntime;
import org.jetbrains.annotations.Nullable;

public record ViewportSafeZone(int left, int top, int right, int bottom) {
    private static final ViewportSafeZone NONE = new ViewportSafeZone(0, 0, 0, 0);

    public static ViewportSafeZone current(int canvasWidth, int canvasHeight) {
        return resolve(Viewport.currentOrNull(), canvasWidth, canvasHeight);
    }

    public static ViewportSafeZone resolve(@Nullable ViewportArea viewport, int canvasWidth, int canvasHeight) {
        WindowMetrics window = Viewport.windowOrNull();
        if (viewport == null || window == null) {
            return NONE;
        }
        int pixels = ClientRuntime.INSTANCE.slots().primary().optionsState().safeZone().get();
        if (pixels == 0) {
            return NONE;
        }

        int horizontal = insetInCanvas(pixels, viewport.width(), canvasWidth);
        int vertical = insetInCanvas(pixels, viewport.height(), canvasHeight);
        return new ViewportSafeZone(
            viewport.x() == 0 ? horizontal : 0,
            viewport.y() == 0 ? vertical : 0,
            viewport.x() + viewport.width() == window.framebufferWidth() ? horizontal : 0,
            viewport.y() + viewport.height() == window.framebufferHeight() ? vertical : 0
        );
    }

    public int centerOffsetX() {
        return (this.left - this.right) / 2;
    }

    public int centerOffsetY() {
        return (this.top - this.bottom) / 2;
    }

    private static int insetInCanvas(int pixels, int viewportSize, int canvasSize) {
        return Math.min(Math.max(0, (canvasSize - 1) / 2), Math.round(pixels * (float)canvasSize / Math.max(1, viewportSize)));
    }
}
