package net.jr.client.ui.render.composition;

import net.jr.client.runtime.viewport.ViewportArea;
import net.jr.client.ui.presentation.UiResolution;


public record BottomHudFramebufferLayout(
    UiResolution resolution,
    int canvasWidth,
    int canvasHeight,
    int rasterScale,
    float scale
) {
    public static BottomHudFramebufferLayout resolve(
        ViewportArea viewport,
        int parentWidth,
        int parentHeight,
        float parentPresentationScale,
        float hudScaleMultiplier
    ) {
        UiResolution resolution = UiFramebufferPresentation.resolution();
        float scale = relativeScale(viewport, parentPresentationScale, hudScaleMultiplier);
        int width = Math.max(
            1,
            (int)Math.ceil(Math.max(1, parentWidth) / scale)
        );
        int height = Math.max(
            1,
            (int)Math.ceil(Math.max(1, parentHeight) / scale)
        );
        return new BottomHudFramebufferLayout(
            resolution,
            width,
            height,
            UiFramebufferPresentation.RASTER_SCALE,
            scale
        );
    }

    public static float relativeScale(
        ViewportArea viewport,
        float parentPresentationScale,
        float hudScaleMultiplier
    ) {
        float baseScale = UiFramebufferPresentation.scale(viewport);
        return baseScale * Math.max(hudScaleMultiplier, Float.MIN_NORMAL)
            / Math.max(parentPresentationScale, Float.MIN_NORMAL);
    }
}
