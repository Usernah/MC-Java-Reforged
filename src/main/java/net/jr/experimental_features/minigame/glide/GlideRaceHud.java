package net.jr.experimental_features.minigame.glide;

import java.util.Locale;
import net.jr.api.client.local.Client;
import net.jr.api.client.render.Draw;
import net.jr.api.client.render.gui.BottomHudRenderContext;
import net.jr.api.client.render.gui.HudRenderContext;
import net.jr.api.client.render.gui.HudRenderObject;
import net.jr.registry.ModFonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

public final class GlideRaceHud implements HudRenderObject {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int TOP = 50;
    private static final int SIDE_PADDING = 16;
    private static final int LABEL_GAP = 2;
    private static final int STAT_GAP = 6;
    private static final int HEART_SIZE = 9;
    private static final int HEART_STEP = 8;
    private static final Identifier HEART_CONTAINER = Identifier.withDefaultNamespace("hud/heart/container");
    private static final Identifier HEART_FULL = Identifier.withDefaultNamespace("hud/heart/full");
    private static final Identifier HEART_HALF = Identifier.withDefaultNamespace("hud/heart/half");

    @Override
    public void render(HudRenderContext context) {
        var player = Client.get(context.slot().id()).player();
        var view = GlideRaceClient.state(player);
        if (view == null) {
            return;
        }
        var state = view.snapshot();
        var graphics = context.graphics();
        int width = graphics.guiWidth();
        long interpolation = state.finishTime() < 0 && state.phase().flying() && !Minecraft.getInstance().isPaused()
            ? Math.clamp(Util.getMillis() - view.receivedAt(), 0, 249) : 0;
        long elapsed = (state.finishTime() >= 0 ? state.finishTime() : state.elapsed()) * 50L + interpolation;
        String time = String.format(Locale.ROOT, "%d:%02d.%03d", elapsed / 60_000, (elapsed / 1000) % 60, elapsed % 1000);
        String speed = String.format(Locale.ROOT, "%.2f", player.getDeltaMovement().length() * 20.0);
        drawStat(context, "Checkpoints", state.validated().size() + "/" + state.total(),
            SIDE_PADDING, TOP, Draw.TextAlign.LEFT);
        int timeBottom = drawStat(context, "Tiempo de carrera", time, width - SIDE_PADDING, TOP, Draw.TextAlign.RIGHT);
        drawStat(context, "Velocidad m/s", speed, width - SIDE_PADDING, timeBottom + STAT_GAP, Draw.TextAlign.RIGHT);

        String heading = switch (state.phase()) {
            case WAIT_FOR_PLAYERS -> "Esperando jugadores";
            case COUNTDOWN -> "Salida en " + ((state.remaining() + 19) / 20);
            case START -> "¡Ya!";
            case FINISH_WINDOW -> "Termina en " + ((state.remaining() + 19) / 20) + " s";
            case WINNER_ANOUNCEMENT -> "Ganador: " + state.winner();
            case FINISH -> "Fin de la carrera";
            default -> "";
        };
        if (!heading.isEmpty()) {
            Draw.text(Component.literal(heading), width / 2, 20)
                .font(ModFonts.MINECRAFT_MIN).color(WHITE).shadow(true).shadowColor(0xFF111111).align(Draw.TextAlign.CENTER).draw(graphics);
        }
    }

    private static int drawStat(HudRenderContext context, String label, String value, int x, int y, Draw.TextAlign align) {
        var graphics = context.graphics();
        var caption = Draw.text(Component.literal(label), x, y)
            .font(ModFonts.MINECRAFT_MIN).scale(1).color(WHITE).shadow(true).shadowColor(0xFF111111).align(align);
        caption.draw(graphics);
        int valueY = y + caption.height() + LABEL_GAP;
        var number = Draw.text(Component.literal(value), x, valueY)
            .font(ModFonts.MC_SEVEN).scale(2).color(WHITE).legacyShadow(true).shadowColor(0xFF111111).align(align);
        number.draw(graphics);
        return valueY + number.height();
    }

    public static void renderHearts(BottomHudRenderContext context) {
        var player = Client.get(context.slot().id()).player();
        if (!GlideRaceClient.activeFor(player)) {
            return;
        }
        var graphics = context.graphics();
        int left = (graphics.guiWidth() - (HEART_SIZE + 2 * HEART_STEP)) / 2;
        int y = context.availableHeight() - HEART_SIZE;
        int health = (int)Math.ceil(player.getHealth());
        for (int index = 0; index < 3; index++) {
            int x = left + index * HEART_STEP;
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HEART_CONTAINER, x, y, HEART_SIZE, HEART_SIZE);
            int amount = health - index * 2;
            if (amount > 0) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, amount >= 2 ? HEART_FULL : HEART_HALF,
                    x, y, HEART_SIZE, HEART_SIZE);
            }
        }
    }
}
