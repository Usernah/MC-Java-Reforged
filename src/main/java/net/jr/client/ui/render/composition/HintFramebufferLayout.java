package net.jr.client.ui.render.composition;

import net.jr.client.runtime.viewport.ViewportArea;
import net.jr.client.runtime.viewport.ViewportGuiScale;
import net.jr.client.runtime.viewport.ViewportLayout;
import net.jr.client.ui.presentation.UiPresentation;
import net.jr.client.ui.presentation.UiResolution;


public record HintFramebufferLayout(
    UiResolution resolution,
    int canvasWidth,
    int canvasHeight,
    int rasterScale,
    float destinationY,
    float scale,
    float sampleFootprint
) {
    public static HintFramebufferLayout resolve(
        ViewportArea viewport,
        int parentHeight,
        float parentPresentationScale,
        int maximumCanvasHeight
    ) {
        if (viewport.layout() == ViewportLayout.SINGLE && !UiPresentation.isSmall()) {
            return resolveNormal(
                viewport,
                parentHeight,
                parentPresentationScale,
                maximumCanvasHeight
            );
        }

        UiFramebufferLayout base = UiFramebufferLayout.resolve(viewport);
        int canvasHeight = Math.min(
            base.canvasHeight(),
            Math.max(1, maximumCanvasHeight)
        );
        float scale = base.scale()
            / Math.max(parentPresentationScale, Float.MIN_NORMAL);
        return new HintFramebufferLayout(
            base.resolution(),
            base.canvasWidth(),
            canvasHeight,
            base.rasterScale(),
            parentHeight - canvasHeight * scale,
            scale,
            base.sampleFootprint()
        );
    }

    private static HintFramebufferLayout resolveNormal(
        ViewportArea viewport,
        int parentHeight,
        float parentPresentationScale,
        int maximumCanvasHeight
    ) {
        UiResolution resolution = UiPresentation.resolution();
        int canvasWidth = resolution.referenceWidth();
        int canvasHeight = Math.min(
            resolution.referenceHeight(),
            Math.max(1, maximumCanvasHeight)
        );
        float absoluteScale = ViewportGuiScale.logicalWidth(viewport)
            / (float)canvasWidth;
        float relativeScale = absoluteScale
            / Math.max(parentPresentationScale, Float.MIN_NORMAL);
        int rasterScale = UiFramebufferPresentation.RASTER_SCALE;
        return new HintFramebufferLayout(
            resolution,
            canvasWidth,
            canvasHeight,
            rasterScale,
            parentHeight - canvasHeight * relativeScale,
            relativeScale,
            UiFramebufferPresentation.sampleFootprint(
                viewport,
                absoluteScale,
                rasterScale
            )
        );
    }
}
