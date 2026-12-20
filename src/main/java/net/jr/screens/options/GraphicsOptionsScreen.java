package net.jr.screens.options;

import com.google.common.collect.ImmutableList;
import com.mojang.blaze3d.platform.Window;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.jr.api.client.input.GamepadDigitalInput;
import net.jr.api.client.local.Client;
import net.jr.api.client.ui.UiScreenFile;
import net.jr.client.input.InputApi;
import net.jr.client.ui.dsl.UiDocumentManager;
import net.jr.client.ui.presentation.ExperimentalRenderOption;
import net.jr.registry.ModUi;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.UnsupportedGraphicsWarningScreen;
import net.minecraft.client.renderer.GpuWarnlistManager;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public final class GraphicsOptionsScreen extends DslOptionsScreen {
    private final Window window;
    private final GpuWarnlistManager warnings;
    private final OptionInstance<Integer> resolution;
    private boolean advanced;
    private boolean buttonUpDown;
    private int previousMipmaps;
    private int previousAnisotropy;
    private TextureFilteringMethod previousFiltering;

    public GraphicsOptionsScreen(Screen previous, Minecraft minecraft, Options options) {
        super(previous, options, Component.translatable("options.videoTitle"));
        this.window = minecraft.getWindow();
        this.warnings = minecraft.getGpuWarnlistManager();
        this.warnings.resetWarnings();
        if (options.improvedTransparency().get()) this.warnings.dismissWarning();
        this.resolution = this.createResolutionOption();
        this.previousMipmaps = options.mipmapLevels().get();
        this.previousAnisotropy = options.maxAnisotropyBit().get();
        this.previousFiltering = options.textureFiltering().get();
    }

    @Override
    public UiScreenFile dslFile() {
        return this.advanced ? ModUi.GRAPHICS_ADVANCED_SCN : ModUi.GRAPHICS_OPTIONS_SCN;
    }

    public boolean advanced() {
        return this.advanced;
    }

    public boolean canSwitchView() {
        return this.usesDsl() && UiDocumentManager.getInstance().isCompiled(ModUi.GRAPHICS_ADVANCED_SCN);
    }

    @Override
    protected void populateOptions() {
        this.addDisplayOptions();
        this.addOption("presets", this.options.graphicsPreset());
        if (this.advanced) {
            this.addQualityOptions();
            this.addOption("vignette", this.options.vignette());
            this.addOption("chunk_fade", this.options.chunkSectionFadeInTime());
        }
        if (this.usesDsl()) {
            this.dslData().exposeBoolean("graphics.restart_required", this.options::isRestartRequiredToApplyVideoSettings);
            this.bindSection("display_header");
            if (this.advanced) {
                this.bindSection("quality_header");
                this.bindSection("preferences_header");
            }
            if (this.canSwitchView()) this.bindButton("switch_view", button -> this.switchView());
        }
        this.buttonUpDown = InputApi.isGamepadConnected() && InputApi.isPressed(GamepadDigitalInput.BUTTON_UP);
    }

    private void bindSection(String id) {
        var section = this.bindButton(id, button -> {});
        if (section != null) section.setActive(false);
    }

    private void addDisplayOptions() {
        this.addOption("resolution", this.resolution);
        this.addOption("fps_limit", this.options.framerateLimit());
        this.addOption("vsync", this.options.enableVsync());
        this.addOption("idle_fps", this.options.inactivityFpsLimit());
        this.addOption("fullscreen", this.options.fullscreen());
        this.addOption("exclusive_fullscreen", this.options.exclusiveFullscreen());
        this.addOption("brightness", this.options.gamma());
        if (Client.current().isPrimary()) this.addOption("legacy_gamma", Client.current().options().legacyGamma());
        this.addOption("graphics_backend", this.options.preferredGraphicsBackend());
    }

    private void addQualityOptions() {
        this.addOption("biome_blend", this.options.biomeBlendRadius());
        this.addOption("render_distance", this.options.renderDistance());
        this.addOption("chunk_updates", this.options.prioritizeChunkUpdates());
        this.addOption("render_optimization", ExperimentalRenderOption.INSTANCE);
        this.addOption("simulation_distance", this.options.simulationDistance());
        this.addOption("ambient_occlusion", this.options.ambientOcclusion());
        this.addOption("clouds", this.options.cloudStatus());
        this.addOption("particles", this.options.particles());
        this.addOption("mipmaps", this.options.mipmapLevels());
        this.addOption("entity_shadows", this.options.entityShadows());
        this.addOption("entity_distance", this.options.entityDistanceScaling());
        this.addOption("menu_blur", this.options.menuBackgroundBlurriness());
        this.addOption("cloud_range", this.options.cloudRange());
        this.addOption("cutout_leaves", this.options.cutoutLeaves());
        this.addOption("transparency", this.options.improvedTransparency());
        this.addOption("texture_filtering", this.options.textureFiltering());
        this.addOption("anisotropy", this.options.maxAnisotropyBit());
        this.addOption("weather_radius", this.options.weatherRadius());
    }

    @Override
    public void tick() {
        super.tick();
        var anisotropy = this.optionWidget("anisotropy", this.options.maxAnisotropyBit());
        if (anisotropy != null) anisotropy.active = this.options.textureFiltering().get() == TextureFilteringMethod.ANISOTROPIC;
        if (this.warnings.isShowingWarning()) {
            this.openTransparencyWarning();
            return;
        }
        boolean down = InputApi.isGamepadConnected() && InputApi.isPressed(GamepadDigitalInput.BUTTON_UP);
        boolean pressed = down && !this.buttonUpDown;
        this.buttonUpDown = down;
        if (pressed && this.canSwitchView()) {
            InputApi.markGamepadInput();
            this.switchView();
        }
    }

    private void switchView() {
        this.advanced = !this.advanced;
        this.rebuildWidgets();
    }

    @Override
    public void onClose() {
        if (this.advanced) {
            this.switchView();
        } else {
            this.window.changeFullscreenVideoMode();
            super.onClose();
        }
    }

    @Override
    public void removed() {
        super.removed();
        int mipmaps = this.options.mipmapLevels().get();
        int anisotropy = this.options.maxAnisotropyBit().get();
        TextureFilteringMethod filtering = this.options.textureFiltering().get();
        if (mipmaps != this.previousMipmaps || anisotropy != this.previousAnisotropy || filtering != this.previousFiltering) {
            this.previousMipmaps = mipmaps;
            this.previousAnisotropy = anisotropy;
            this.previousFiltering = filtering;
            this.minecraft.updateMaxMipLevel(mipmaps);
            this.minecraft.delayTextureReload();
        }
    }

    private OptionInstance<Integer> createResolutionOption() {
        var monitor = this.window.findBestMonitor();
        int count = monitor == null ? 0 : monitor.modeCount();
        int start = count == 0 ? -1 : this.window.getPreferredFullscreenVideoMode().map(monitor::indexOfMode).orElse(-1);
        OptionInstance.ValueSet<Integer> modes = count == 0
            ? new OptionInstance.Enum<>(List.of(-1), com.mojang.serialization.Codec.INT)
            : new OptionInstance.IntRange(-1, count - 1);
        return new OptionInstance<>("options.fullscreen.resolution", OptionInstance.noTooltip(),
            (caption, value) -> {
                if (count == 0) return Component.translatable("options.fullscreen.unavailable");
                if (value == -1) return Options.genericValueLabel(caption, Component.translatable("options.fullscreen.current"));
                var mode = monitor.mode(value);
                return Options.genericValueLabel(caption, Component.translatable("options.fullscreen.entry",
                    mode.getWidth(), mode.getHeight(), mode.getRefreshRate(),
                    mode.getRedBits() + mode.getGreenBits() + mode.getBlueBits()));
            },
            modes, start, value -> {
                if (count > 0) this.window.setPreferredFullscreenVideoMode(
                    value == -1 ? Optional.empty() : Optional.of(monitor.mode(value)));
            });
    }

    private void openTransparencyWarning() {
        Component feature = Component.translatable("options.improvedTransparency").withStyle(ChatFormatting.ITALIC);
        List<Component> message = new ArrayList<>(List.of(
            Component.translatable("options.graphics.warning.message", feature, feature), CommonComponents.NEW_LINE));
        addWarning(message, "renderer", this.warnings.getRendererWarnings());
        addWarning(message, "vendor", this.warnings.getVendorWarnings());
        addWarning(message, "version", this.warnings.getVersionWarnings());
        var accept = new UnsupportedGraphicsWarningScreen.ButtonOption(
            Component.translatable("options.graphics.warning.accept"), button -> this.finishTransparencyWarning(true));
        var cancel = new UnsupportedGraphicsWarningScreen.ButtonOption(
            Component.translatable("options.graphics.warning.cancel"), button -> this.finishTransparencyWarning(false));
        this.minecraft.gui.setScreen(new UnsupportedGraphicsWarningScreen(
            Component.translatable("options.graphics.warning.title").withStyle(ChatFormatting.RED), message, ImmutableList.of(accept, cancel)) {});
    }

    private void finishTransparencyWarning(boolean accepted) {
        this.warnings.dismissWarning();
        this.options.improvedTransparency().set(accepted);
        if (accepted) this.minecraft.levelExtractor.allChanged();
        this.minecraft.gui.setScreen(this);
    }

    private static void addWarning(List<Component> message, String type, String detail) {
        if (detail == null) return;
        message.add(CommonComponents.NEW_LINE);
        message.add(Component.translatable("options.graphics.warning." + type, detail).withStyle(ChatFormatting.GRAY));
    }
}
