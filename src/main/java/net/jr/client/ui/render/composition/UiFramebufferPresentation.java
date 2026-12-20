package net.jr.client.ui.render.composition;

import net.jr.api.client.split.SplitScreen;
import net.jr.client.runtime.viewport.ViewportArea;
import net.jr.client.runtime.viewport.ViewportLayout;
import net.jr.client.ui.presentation.UiFramebufferScale;
import net.jr.client.ui.presentation.UiPresentation;
import net.jr.client.ui.presentation.UiResolution;
import net.minecraft.client.Minecraft;


public final class UiFramebufferPresentation {
    static final int RASTER_SCALE = 2;
    private static final float SMALL_GUI_SCALE_REFERENCE = 2.0F;
    private static final float FULL_HD_GUI_SCALE_REFERENCE = 3.0F;

    private UiFramebufferPresentation() {
    }

    public static UiResolution resolution() {
        return UiPresentation.resolution();
    }

    public static float scale(ViewportArea viewport) {
        return scale(viewport, UiPresentation.framebufferScale().value());
    }

    public static float scale(ViewportArea viewport, UiFramebufferScale scale) {
        return scale(viewport, scale.value());
    }

    public static float scale(ViewportArea viewport, float baseScale) {
        boolean singleViewport = viewport.layout() == ViewportLayout.SINGLE;
        if (singleViewport && !UiPresentation.isSmall()) {
            return baseScale;
        }

        double effectiveGuiScale = viewport.effectiveGuiScale();
        if (!Double.isFinite(effectiveGuiScale) || effectiveGuiScale <= 0.0D) {
            return baseScale;
        }

        var window = Minecraft.getInstance().getWindow();
        float referenceScale = window.getWidth() >= UiResolution.FULL_HD.referenceWidth()
                && window.getHeight() >= UiResolution.FULL_HD.referenceHeight()
            ? FULL_HD_GUI_SCALE_REFERENCE
            : SMALL_GUI_SCALE_REFERENCE;
        float scale = baseScale * referenceScale / (float)effectiveGuiScale;
        if (singleViewport && !SplitScreen.isActive()) {
            scale *= 2.0F;
        }
        return scale;
    }

    public static float sampleFootprint(ViewportArea viewport, float scale, int rasterScale) {
        float physicalDestinationScale = physicalDestinationScale(viewport, scale);
        return physicalDestinationScale > 0.0F
            ? Math.max(1.0F, Math.max(1, rasterScale) / physicalDestinationScale)
            : 1.0F;
    }

    private static float physicalDestinationScale(ViewportArea viewport, float scale) {
        double effectiveGuiScale = viewport.effectiveGuiScale();
        if (!Double.isFinite(effectiveGuiScale) || effectiveGuiScale <= 0.0D) {
            effectiveGuiScale = Minecraft.getInstance().getWindow().getGuiScale();
        }
        return scale * (float)effectiveGuiScale;
    }
}
