package net.jr.client.tutorial;

import net.jr.api.client.local.Client;
import net.jr.api.client.render.Draw;
import net.jr.api.client.render.gui.GuiRenderContext;
import net.jr.api.client.resource.Asset;
import net.jr.api.client.ui.UiDataValues;
import net.jr.client.components.elements.TextBoxElement;
import net.jr.client.components.elements.TextElement;
import net.jr.client.ui.hint.glyph.GamepadGlyphComponents;
import net.jr.registry.ModUi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

public final class TutorialToast {
    private static final UiDataValues DATA = ModUi.TUTORIAL_TOAST_DAT.readData();

    private TutorialToast() {
    }

    public static void render(GuiRenderContext context) {
        var client = Client.currentOrNull();
        TutorialSession session = context.slot().tutorial();
        var stacked = context.slot().stackedTutorials();
        if (client == null || (!session.hasTutorial() && stacked.isEmpty())
                || !Tutorials.canPresent(Minecraft.getInstance(), client)) {
            return;
        }
        UiDataValues style = UiDataValues.loaded(DATA.file(), DATA.values());
        GuiGraphicsExtractor graphics = context.graphics();
        long now = Util.getMillis();
        float y = style.decimalOr("top_margin", 0);
        float toastGap = style.decimalOr("toast_gap", 0);
        if (session.hasTutorial()) {
            y += renderToast(graphics, session, y, now, style) + toastGap;
        }
        for (TutorialSession stackedSession : stacked) {
            if (stackedSession.hasTutorial()) {
                y += renderToast(graphics, stackedSession, y, now, style) + toastGap;
            }
        }
    }

    private static float renderToast(
        GuiGraphicsExtractor graphics, TutorialSession session, float y, long now, UiDataValues style
    ) {
        int canvasWidth = graphics.guiWidth();
        int width = Math.max(1, style.integerOr("width", 270));
        float fit = Math.min(1.0F, canvasWidth / (float) width);
        graphics.nextStratum();
        graphics.pose().pushMatrix();
        try {
            float x = canvasWidth - width * fit * session.visiblePortion(now);
            graphics.pose().translate(x, y);
            graphics.pose().scale(fit, fit);
            return draw(graphics, session, width, style) * fit;
        } finally {
            graphics.pose().popMatrix();
        }
    }

    private static int draw(
        GuiGraphicsExtractor graphics, TutorialSession session, int width, UiDataValues style
    ) {
        int paddingY = style.integerOr("padding_y", 0);
        TextBoxElement body = box(graphics, session.message(), paddingY, width, style);
        float compactHeight = body.y() + body.height() + paddingY;
        float fullHeight = compactHeight;
        TextBoxElement accept = null;
        TextBoxElement cancel = null;
        float actionsY = body.y() + body.height() + style.decimalOr("actions_gap", 0);
        var glyphs = GamepadGlyphComponents.current();
        if (session.showsInvitationActions()) {
            accept = box(graphics, Component.translatable("tutorial.java_reforged.accept", glyphs.buttonDown()),
                actionsY, width, style);
            cancel = box(graphics, Component.translatable("tutorial.java_reforged.cancel", glyphs.buttonLeft()),
                accept.y() + accept.height() + style.decimalOr("line_spacing", 0), width, style);
            fullHeight = cancel.y() + cancel.height() + paddingY;
        } else if (session.showsContinue()) {
            String key = session.isOpeningPage() ? "tutorial.java_reforged.accept"
                : session.isLastStep() ? "tutorial.java_reforged.close" : "tutorial.java_reforged.continue";
            accept = box(graphics, Component.translatable(key, glyphs.buttonDown()),
                actionsY, width, style);
            fullHeight = accept.y() + accept.height() + paddingY;
        }

        int height = (int)Math.ceil(compactHeight + (fullHeight - compactHeight) * session.expansion());
        Draw.imageFromMeta(style.assetOr("background", Asset.MOD("textures/gui/common/toast_background.png")), 0, 0, width, height)
            .config(style.stringOr("background_config", ""))
            .draw(graphics);
        body.draw(graphics);
        if (accept != null) {
            graphics.enableScissor(0, 0, width, height - paddingY);
            try {
                accept.draw(graphics);
                if (cancel != null) {
                    cancel.draw(graphics);
                }
            } finally {
                graphics.disableScissor();
            }
        }
        return height;
    }

    private static TextBoxElement box(
        GuiGraphicsExtractor graphics, Component message, float y, int width, UiDataValues style
    ) {
        float paddingX = style.decimalOr("padding_x", 0);
        boolean shadow = style.boolOr("shadow", false);
        TextElement text = new TextElement(message, paddingX, y, graphics);
        text.setFont(style.assetOr("font", Asset.MOD("minecraft_min")));
        text.setScale(style.decimalOr("text_scale", 1));
        text.setGlyphScale(style.decimalOr("glyph_scale", 1));
        text.setColor(style.colorOr("text_color", 0xFFFFFFFF));
        text.setShadow(shadow);
        text.setLegacyShadow(shadow && style.boolOr("legacy_shadow", false));
        if (shadow) {
            text.setShadowColor(style.colorOr("shadow_color", 0xFF3F3F3F));
        }
        TextBoxElement box = new TextBoxElement(text, width - paddingX * 2, 0);
        box.setLineSpacing(style.decimalOr("line_spacing", 0));
        box.setHeight((float)Math.ceil(box.contentHeight()));
        return box;
    }
}
