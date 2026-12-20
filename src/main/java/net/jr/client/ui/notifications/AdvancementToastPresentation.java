package net.jr.client.ui.notifications;

import net.jr.api.client.render.Draw;
import net.jr.api.client.resource.Asset;
import net.jr.api.client.ui.UiDataValues;
import net.jr.client.render.item.ItemRenderResolution;
import net.jr.registry.ModUi;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class AdvancementToastPresentation {
    private static final UiDataValues DATA = ModUi.ADVANCEMENT_TOAST_DAT.readData();

    private final UiDataValues style;
    private final int width;
    private final int baseHeight;
    private final int height;
    private final boolean multiline;

    public AdvancementToastPresentation(@Nullable DisplayInfo display) {
        this.style = UiDataValues.loaded(DATA.file(), DATA.values());
        this.width = Math.max(1, this.style.integerOr("width", 328));
        this.baseHeight = Math.max(1, this.style.integerOr("height", 78));
        if (display == null) {
            this.multiline = false;
            this.height = this.baseHeight;
            return;
        }

        Draw.TextBuilder title = this.title(display, 1.0F);
        this.multiline = title.lineCount() > 1;
        int padding = Math.max(0, this.style.integerOr("padding_y", 4));
        int titleBottom = this.multiline ? title.height() + padding * 2
            : this.style.integerOr("title_y", 46) + title.height() + padding;
        this.height = Math.max(this.baseHeight, Math.max(titleBottom,
            this.style.integerOr("icon_y", 14) + this.iconSize() + padding));
    }

    public int width() { return this.width; }
    public int height() { return this.height; }
    public int topMargin() { return this.style.integerOr("top_margin", 0); }

    public void render(GuiGraphicsExtractor graphics, @Nullable DisplayInfo display, ItemStack icon, long fullyVisibleForMs) {
        Asset background = this.style.assetOr("background", Asset.MOD("textures/gui/common/toast_background.png"));
        if (background.find(Minecraft.getInstance().getResourceManager()).isPresent()) {
            Draw.imageFromMeta(background, 0, 0, this.width, this.height)
                .config(this.style.stringOr("background_config", ""))
                .draw(graphics);
        } else {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("toast/advancement"),
                0, 0, this.width, this.height);
        }
        if (display == null) return;

        int extraHeight = this.height - this.baseHeight;
        if (!this.multiline) {
            this.heading(display, 1.0F, this.style.integerOr("heading_y", 18)).draw(graphics);
            this.title(display, 1.0F).y(this.style.integerOr("title_y", 46)).draw(graphics);
        } else if (fullyVisibleForMs < 1500L) {
            float alpha = Mth.clamp((1500L - fullyVisibleForMs) / 300.0F, 0.0F, 1.0F);
            if (alpha > 0.0F) this.heading(display, alpha, this.style.integerOr("heading_multiline_y", 28) + extraHeight / 2).draw(graphics);
        } else {
            float alpha = Mth.clamp((fullyVisibleForMs - 1500L) / 300.0F, 0.0F, 1.0F) * (252.0F / 255.0F);
            if (alpha > 0.0F) this.title(display, alpha).drawCenteredVertically(graphics, this.height / 2.0F);
        }

        int size = this.iconSize();
        float scale = size / (float)ItemRenderResolution.VANILLA_ITEM_SIZE;
        graphics.pose().pushMatrix();
        try {
            graphics.pose().translate(this.style.integerOr("icon_x", 12), this.style.integerOr("icon_y", 14) + extraHeight / 2.0F);
            graphics.pose().scale(scale, scale);
            ItemRenderResolution.drawAtSize(size, () -> graphics.fakeItem(icon, 0, 0));
        } finally {
            graphics.pose().popMatrix();
        }
    }

    private Draw.TextBuilder heading(DisplayInfo display, float alpha, int y) {
        int color = display.getType() == AdvancementType.CHALLENGE
            ? this.style.colorOr("challenge_heading_color", 0xFFFF88FF) : this.style.colorOr("heading_color", 0xFFFFFF00);
        Draw.TextBuilder text = Draw.text(display.getType().getDisplayName(), this.style.integerOr("text_x", 64), y)
            .font(this.style.assetOr("font", Asset.MOD("minecraft_sevenv4")))
            .scale(this.scale("heading_scale"))
            .color(fade(color, alpha));
        return this.applyShadow(text, "heading", alpha);
    }

    private Draw.TextBuilder title(DisplayInfo display, float alpha) {
        int textX = this.style.integerOr("text_x", 64);
        Draw.TextBuilder text = Draw.text(display.getTitle(), textX, 0)
            .font(this.style.assetOr("font", Asset.MOD("minecraft_sevenv4")))
            .scale(this.scale("title_scale"))
            .color(fade(this.style.colorOr("title_color", 0xFFFFFFFF), alpha))
            .wrap(Math.max(1, Math.min(this.style.integerOr("text_width", this.width - textX), this.width - textX)))
            .lineSpacing(this.style.decimalOr("line_spacing", 0));
        return this.applyShadow(text, "title", alpha);
    }

    private Draw.TextBuilder applyShadow(Draw.TextBuilder text, String part, float alpha) {
        boolean shadow = this.style.boolOr(part + "_shadow", false);
        text.shadow(shadow).legacyShadow(shadow && this.style.boolOr(part + "_legacy_shadow", false));
        if (shadow) text.shadowColor(fade(this.style.colorOr(part + "_shadow_color", 0xFF101010), alpha));
        return text;
    }

    private int iconSize() { return Math.max(1, this.style.integerOr("icon_size", ItemRenderResolution.VANILLA_ITEM_SIZE)); }

    private float scale(String key) {
        float scale = this.style.decimalOr(key, 1.0F);
        return Float.isFinite(scale) && scale > 0.0F ? scale : 1.0F;
    }

    private static int fade(int color, float alpha) {
        return ARGB.color(ARGB.alphaFloat(color) * alpha, color);
    }
}
