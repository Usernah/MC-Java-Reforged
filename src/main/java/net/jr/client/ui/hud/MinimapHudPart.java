package net.jr.client.ui.hud;

import net.jr.api.client.render.Draw;
import net.jr.api.client.render.gui.HudRenderContext;
import net.jr.api.client.render.gui.HudRenderObject;
import net.jr.api.client.resource.Asset;
import net.jr.client.runtime.ClientRuntime;
import net.jr.client.runtime.client.ClientInstance;
import net.jr.client.runtime.minimap.MinimapEngine;
import net.jr.client.runtime.state.MinimapState;
import net.jr.client.ui.presentation.UiPresentation;

public final class MinimapHudPart implements HudRenderObject {

    private static final Asset BASE_SPRITE =
            Asset.MOD("textures/gui/hud/minmap_base.png");

    private static final int BASE_WIDTH = 134;
    private static final int BASE_HEIGHT = 134;

    private static final int MARGIN_X = 10;
    private static final int MARGIN_Y = 10;

    private static final int CONTENT_OFFSET_X = 12;
    private static final int CONTENT_OFFSET_Y = 12;
    private static final int CONTENT_WIDTH = 110;
    private static final int CONTENT_HEIGHT = 110;

    private static final int MAP_SIZE =
            MinimapEngine.TEXTURE_SIZE;

    private static final float NORTH_UP_TO_MINECRAFT_YAW = 180.0F;

    @Override
    public void render(HudRenderContext context) {
        ClientInstance client = ClientRuntime.INSTANCE.clients()
                .clientOrNull(context.slot().id());
        if (client == null) {
            return;
        }

        var graphics = context.graphics();

        MinimapEngine engine = ClientRuntime.INSTANCE.minimap();
        engine.updateView(client);

        MinimapState state = client.minimap();
        if (!state.visible() || state.dimension() == null) {
            return;
        }

        int clipLeft =
                MARGIN_X + CONTENT_OFFSET_X;

        int clipTop =
                MARGIN_Y + CONTENT_OFFSET_Y;

        int clipRight =
                clipLeft + CONTENT_WIDTH;

        int clipBottom =
                clipTop + CONTENT_HEIGHT;

        Draw.image(
                BASE_SPRITE,
                MARGIN_X,
                MARGIN_Y,
                BASE_WIDTH,
                BASE_HEIGHT
        ).config(UiPresentation.usesHdDensity() ? "hd" : "fhd").draw(graphics);

        graphics.enableScissor(
                clipLeft,
                clipTop,
                clipRight,
                clipBottom
        );

        graphics.pose().pushMatrix();

        try {
            graphics.pose().translate(
                    MARGIN_X,
                    MARGIN_Y
            );

            float centerX =
                    BASE_WIDTH / 2.0F;

            float centerY =
                    BASE_HEIGHT / 2.0F;

            graphics.pose().pushMatrix();

            try {
                graphics.pose().translate(
                        centerX,
                        centerY
                );

                float mapRotationDegrees =
                        NORTH_UP_TO_MINECRAFT_YAW
                                - state.rotation();

                graphics.pose().rotate(
                        (float) Math.toRadians(mapRotationDegrees)
                );

                graphics.pose().scale(
                        state.zoom(),
                        state.zoom()
                );

                graphics.pose().translate(
                        (float) -engine.offsetX(client),
                        (float) -engine.offsetZ(client)
                );

                int half = MAP_SIZE / 2;

                Draw.image(
                        new Asset(engine.texture(client.slotId())),
                        -half,
                        -half,
                        MAP_SIZE,
                        MAP_SIZE
                ).draw(graphics);
            } finally {
                graphics.pose().popMatrix();
            }
        } finally {
            graphics.pose().popMatrix();
            graphics.disableScissor();
        }
    }
}
