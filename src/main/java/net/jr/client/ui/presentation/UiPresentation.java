package net.jr.client.ui.presentation;

import net.jr.api.client.render.font.FontHolder;

import java.util.List;

public final class UiPresentation {
    public static final String HD_SUFFIX = "-720p";
    public static final String FULL_HD_SUFFIX = "";
    public static final String SMALL_SUFFIX = "-small";

    private UiPresentation() {
    }

    public static UiResolution resolution() {
        return UiResolution.FULL_HD;
    }

    public static boolean usesHdDensity() {
        return resolution() == UiResolution.HD;
    }

    public static FontHolder currentFont() {
        return resolution().font();
    }

    public static UiSizeMode sizeMode() {
        return UiPresentationPolicy.sizeMode();
    }

    public static boolean isSmall() {
        return UiPresentationPolicy.isSmall();
    }

    public static UiFramebufferScale framebufferScale() {
        return UiFramebufferScale.forResolution(resolution());
    }


    public static List<String> documentVariantSuffixes() {
        UiResolution resolution = resolution();
        String currentResolution = resolutionSuffix(resolution);
        String alternateResolution = resolution == UiResolution.HD
            ? FULL_HD_SUFFIX
            : HD_SUFFIX;
        if (isSmall()) {
            return List.of(
                currentResolution + SMALL_SUFFIX,
                currentResolution,
                alternateResolution + SMALL_SUFFIX,
                alternateResolution
            );
        }
        return List.of(currentResolution, alternateResolution);
    }

    private static String resolutionSuffix(UiResolution resolution) {
        return resolution == UiResolution.HD ? HD_SUFFIX : FULL_HD_SUFFIX;
    }
}
