package net.jr.screens.options;

import net.jr.api.client.ui.UiScreenFile;
import net.jr.client.components.widgets.JavaBaseWidget;
import net.jr.registry.ModUi;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.CommonLinks;
import net.minecraft.world.flag.FeatureFlags;

public final class AccessibilityMenuScreen extends DslOptionsScreen {
    public AccessibilityMenuScreen(Screen lastScreen, Options options) {
        super(lastScreen, options, Component.translatable("options.accessibility.title"));
    }

    @Override
    public UiScreenFile dslFile() {
        return ModUi.ACCESSIBILITY_OPTIONS_SCN;
    }

    @Override
    protected void populateOptions() {
        this.addOption("narrator", this.options.narrator());
        this.addOption("narrator_hotkey", this.options.narratorHotkey());
        this.addOption("subtitles", this.options.showSubtitles());
        this.addOption("high_contrast", this.options.highContrast());
        this.addOption("high_contrast_outline", this.options.highContrastBlockOutline());
        this.addOption("notifications", this.options.notificationDisplayTime());
        this.addOption("view_bobbing", this.options.bobView());
        this.addOption("screen_effects", this.options.screenEffectScale());
        this.addOption("fov_effects", this.options.fovEffectScale());
        this.addOption("darkness_effects", this.options.darknessEffectScale());
        this.addOption("damage_tilt", this.options.damageTiltStrength());
        this.addOption("glint_speed", this.options.glintSpeed());
        this.addOption("glint_strength", this.options.glintStrength());
        this.addOption("hide_lightning", this.options.hideLightningFlash());
        this.addOption("dark_loading_background", this.options.darkMojangStudiosBackground());
        this.addOption("panorama_speed", this.options.panoramaSpeed());
        this.addOption("hide_splash_texts", this.options.hideSplashTexts());
        this.addOption("rotate_with_minecart", this.options.rotateWithMinecart());
        if (this.usesDsl()) {
            this.bindButton("accessibility_help", button -> ConfirmLinkScreen.confirmLinkNow(this, CommonLinks.ACCESSIBILITY_HELP));
            this.updateAvailability();
        }
    }

    @Override
    public void tick() {
        super.tick();
        this.updateAvailability();
    }

    private void updateAvailability() {
        boolean hasContrastPack = this.minecraft.getResourcePackRepository().getAvailableIds().contains("high_contrast");
        var contrast = this.optionWidget("high_contrast", this.options.highContrast());
        this.setAvailable("high_contrast", this.options.highContrast(), hasContrastPack);
        if (contrast != null && !hasContrastPack) {
            contrast.setTooltip(Tooltip.create(Component.translatable("options.accessibility.high_contrast.error.tooltip")));
        }
        this.setAvailable("narrator", this.options.narrator(), this.minecraft.getNarrator().isActive());
        this.setAvailable("rotate_with_minecart", this.options.rotateWithMinecart(),
            this.minecraft.level != null && this.minecraft.level.enabledFeatures().contains(FeatureFlags.MINECART_IMPROVEMENTS));
    }

    private void setAvailable(String id, OptionInstance<?> option, boolean available) {
        var widget = this.optionWidget(id, option);
        if (widget instanceof JavaBaseWidget dslWidget && dslWidget.isActive() != available) {
            dslWidget.setActive(available);
        }
    }
}
