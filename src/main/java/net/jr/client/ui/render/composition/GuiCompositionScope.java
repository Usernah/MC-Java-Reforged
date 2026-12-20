package net.jr.client.ui.render.composition;

import com.mojang.blaze3d.pipeline.RenderTarget;
import java.util.ArrayDeque;
import java.util.Deque;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;


public final class GuiCompositionScope {
    private static final ThreadLocal<Deque<Extraction>> EXTRACTIONS =
        ThreadLocal.withInitial(ArrayDeque::new);
    private static final ThreadLocal<Deque<Rendering>> RENDERINGS =
        ThreadLocal.withInitial(ArrayDeque::new);

    private GuiCompositionScope() {
    }

    static Scope enterExtraction(
        int width, int height, int rasterScale, Matrix3x2fc outputPose, boolean pixelArtFilter, boolean screenFramebuffer
    ) {
        Extraction extraction = new Extraction(width, height, rasterScale, outputPose, pixelArtFilter, screenFramebuffer);
        EXTRACTIONS.get().push(extraction);
        return new Scope(EXTRACTIONS, extraction);
    }

    public static Scope enterRendering(
        RenderTarget target,
        int framebufferWidth,
        int framebufferHeight,
        int guiScale
    ) {
        Rendering rendering = new Rendering(
            target, framebufferWidth, framebufferHeight, guiScale
        );
        RENDERINGS.get().push(rendering);
        return new Scope(RENDERINGS, rendering);
    }

    public static boolean isExtracting() {
        return activeExtractionOrNull() != null;
    }

    public static boolean isExtractingScreenFramebuffer() {
        Extraction extraction = activeExtractionOrNull();
        return extraction != null && extraction.screenFramebuffer();
    }

    @Nullable
    public static Extraction activeExtractionOrNull() {
        Deque<Extraction> scopes = EXTRACTIONS.get();
        return scopes.isEmpty() ? null : scopes.peek();
    }

    @Nullable
    public static Rendering activeRenderingOrNull() {
        Deque<Rendering> scopes = RENDERINGS.get();
        return scopes.isEmpty() ? null : scopes.peek();
    }

    @Nullable
    public static RenderTarget activeRenderTargetOrNull() {
        Rendering rendering = activeRenderingOrNull();
        return rendering == null ? null : rendering.target();
    }

    @Nullable
    public static PixelGrid pixelGrid(Matrix3x2fc pose) {
        Extraction extraction = activeExtractionOrNull();
        if (extraction == null || !extraction.pixelArtFilter()) {
            return null;
        }
        Matrix3x2f output = new Matrix3x2f(extraction.outputPose()).mul(pose);
        if (!output.isFinite() || output.m01() != 0.0F || output.m10() != 0.0F
            || output.m00() <= 0.0F || output.m11() <= 0.0F) {
            return null;
        }
        return new PixelGrid(output.m00(), output.m11(), output.m20(), output.m21());
    }

    public record Extraction(
        int width, int height, int rasterScale, Matrix3x2fc outputPose, boolean pixelArtFilter, boolean screenFramebuffer
    ) {
    }

    public record PixelGrid(float scaleX, float scaleY, float offsetX, float offsetY) {
        public float snapX(float x) {
            return (Math.round(x * this.scaleX + this.offsetX) - this.offsetX) / this.scaleX;
        }

        public float snapY(float y) {
            return (Math.round(y * this.scaleY + this.offsetY) - this.offsetY) / this.scaleY;
        }
    }

    public record Rendering(
        RenderTarget target,
        int framebufferWidth,
        int framebufferHeight,
        int guiScale
    ) {
    }

    public static final class Scope implements AutoCloseable {
        private final ThreadLocal<? extends Deque<?>> owner;
        private final Object value;
        private boolean closed;

        private Scope(ThreadLocal<? extends Deque<?>> owner, Object value) {
            this.owner = owner;
            this.value = value;
        }

        @Override
        public void close() {
            if (this.closed) {
                return;
            }
            this.closed = true;
            Deque<?> scopes = this.owner.get();
            if (scopes.isEmpty() || scopes.peek() != this.value) {
                throw new IllegalStateException("GUI composition scope is unbalanced");
            }
            scopes.pop();
            if (scopes.isEmpty()) {
                this.owner.remove();
            }
        }
    }
}
