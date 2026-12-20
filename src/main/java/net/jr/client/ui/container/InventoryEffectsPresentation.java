package net.jr.client.ui.container;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.jr.api.client.render.Draw;
import net.jr.api.client.resource.Asset;
import net.jr.api.client.ui.UiDataValues;
import net.jr.mixin.accessors.AbstractContainerScreenAccessor;
import net.jr.registry.ModUi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.ComponentRenderUtils;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions;

public final class InventoryEffectsPresentation {
    private static final UiDataValues DATA = ModUi.INVENTORY_EFFECTS_DAT.readData();

    private InventoryEffectsPresentation() {}

    public static boolean canSeeEffects(AbstractContainerScreen<?> screen) {
        UiDataValues style = UiDataValues.loaded(DATA.file(), DATA.values());
        return screen.width - startX(screen, style) >= style.integerOr("compact_width", 32);
    }

    public static void extract(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                               Function<MobEffectInstance, Component> effectName) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) return;
        Collection<MobEffectInstance> active = minecraft.player.getActiveEffects();
        if (active.isEmpty()) return;

        UiDataValues style = UiDataValues.loaded(DATA.file(), DATA.values());
        int x = startX(screen, style);
        int compactWidth = Math.max(1, style.integerOr("compact_width", 32));
        int availableWidth = screen.width - x;
        if (availableWidth < compactWidth) return;

        boolean compact = availableWidth < style.integerOr("wide_min_width", 120);
        var event = ClientHooks.onScreenPotionSize(screen, availableWidth, compact, x);
        if (event.isCanceled()) return;
        x = event.getHorizontalOffset();
        compact = event.isCompact();

        List<MobEffectInstance> effects = active.stream().filter(ClientHooks::shouldRenderEffect).sorted().toList();
        if (effects.isEmpty()) return;

        int panelHeight = Math.max(1, style.integerOr("panel_height", 32));
        int rowStep = Math.max(1, style.integerOr("row_step", panelHeight));
        if (effects.size() > Math.max(1, style.integerOr("max_rows", 5))) {
            rowStep = Math.max(1, Math.min(rowStep, style.integerOr("compressed_span", panelHeight * 4) / (effects.size() - 1)));
        }
        int maxWidth = compact ? compactWidth : Math.max(compactWidth, screen.width - x - style.integerOr("right_margin", 7));
        int y = ((AbstractContainerScreenAccessor)screen).javaReforged$getTopPos();
        float scale = style.decimalOr("text_scale", 1.0F);
        if (!Float.isFinite(scale) || scale <= 0.0F) scale = 1.0F;
        Asset fontAsset = style.assetOr("font", Asset.MC("default"));

        for (int index = 0; index < effects.size(); index++) {
            MobEffectInstance effect = effects.get(index);
            Component name = effectName.apply(effect);
            Component duration = MobEffectUtil.formatDuration(effect, 1.0F, minecraft.level.tickRateManager().tickrate());
            int textX = style.integerOr("text_x", 32);
            int textRight = style.integerOr("text_right_padding", 7);
            int nameWidth = Draw.text(name).font(fontAsset).scale(scale).width();
            int durationWidth = Draw.text(duration).font(fontAsset).scale(scale).width();
            int panelWidth = compact ? compactWidth : Math.min(maxWidth, Math.max(nameWidth, durationWidth) + textX + textRight);
            drawBackground(graphics, style, effect.isAmbient(), x, y, panelWidth, panelHeight);

            var renderer = IClientMobEffectExtensions.of(effect);
            int textY = style.integerOr("text_y", 7);
            int textWidth = panelWidth - textX - textRight;
            int nameColor = style.colorOr("name_color", 0xFFFFFFFF);
            boolean clipped = textWidth <= 0 || nameWidth > textWidth || durationWidth > textWidth;
            if (!renderer.extractInventoryText(effect, screen, graphics, x + textX, y + textY, textWidth, nameColor)) {
                if (textWidth > 0) {
                    drawText(graphics, screen.getFont(), style, fontAsset, scale, name, nameWidth, textWidth, x + textX, y + textY, nameColor);
                    drawText(graphics, screen.getFont(), style, fontAsset, scale, duration, durationWidth, textWidth,
                        x + textX, y + textY + style.integerOr("text_line_step", 9), style.colorOr("duration_color", 0xFF808080));
                }
                int hoverHeight = index == effects.size() - 1 ? panelHeight : Math.min(panelHeight, rowStep);
                if (mouseX >= x && mouseX < x + panelWidth && mouseY >= y && mouseY < y + hoverHeight) {
                    List<Component> tooltip = ClientHooks.getEffectTooltip(screen, effect, clipped ? List.of(name, duration) : List.of());
                    if (!tooltip.isEmpty()) graphics.setTooltipForNextFrame(screen.getFont(), tooltip, Optional.empty(), mouseX, mouseY);
                }
            }

            int iconSize = Math.max(1, style.integerOr("icon_size", 18));
            int iconX = x + style.integerOr("icon_x", 7);
            int iconY = y + style.integerOr("icon_y", 7);
            if (!renderer.extractInventoryIcon(effect, screen, graphics, iconX, iconY, iconSize, iconSize, 0xFFFFFFFF)) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Hud.getMobEffectSprite(effect.getEffect()), iconX, iconY, iconSize, iconSize);
            }
            y += rowStep;
        }
    }

    private static int startX(AbstractContainerScreen<?> screen, UiDataValues style) {
        AbstractContainerScreenAccessor bounds = (AbstractContainerScreenAccessor)screen;
        return bounds.javaReforged$getLeftPos() + bounds.javaReforged$getImageWidth() + style.integerOr("margin_x", 0);
    }

    private static void drawBackground(GuiGraphicsExtractor graphics, UiDataValues style, boolean ambient, int x, int y, int width, int height) {
        Asset background = style.assetOr(ambient ? "ambient_background" : "background", Asset.MC("textures/gui/tooltip/tooltip_background.png"));
        if (background.find(Minecraft.getInstance().getResourceManager()).isPresent()) {
            Draw.imageFromMeta(background, x, y, width, height).config(style.stringOr("background_config", "")).draw(graphics);
        } else {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace(ambient
                ? "container/inventory/effect_background_ambient" : "container/inventory/effect_background"), x, y, width, height);
        }
    }

    private static void drawText(GuiGraphicsExtractor graphics, Font font, UiDataValues style, Asset fontAsset, float scale,
                                 Component content, int measuredWidth, int maxWidth, int x, int y, int color) {
        Component styled = content.copy().withStyle(text -> text.withFont(fontAsset.asFontDescription()));
        FormattedCharSequence text = measuredWidth > maxWidth
            ? ComponentRenderUtils.clipText(styled, font, Math.max(1, (int)Math.floor(maxWidth / scale)))
            : styled.getVisualOrderText();
        boolean shadow = style.boolOr("shadow", true);
        Draw.TextBuilder builder = Draw.text(text, x, y).font(fontAsset).scale(scale).color(color)
            .shadow(shadow).legacyShadow(shadow && style.boolOr("legacy_shadow", false));
        if (shadow) builder.shadowColor(style.colorOr("shadow_color", 0xFF101010));
        builder.draw(graphics);
    }
}
