package net.jr.client.ui.hud;

import net.jr.api.client.render.Draw;
import net.jr.api.client.render.gui.HudRenderContext;
import net.jr.api.client.render.gui.HudRenderObject;
import net.jr.api.client.ui.UiDataValues;
import net.jr.client.runtime.ClientRuntime;
import net.jr.client.runtime.client.ClientInstance;
import net.jr.client.runtime.viewport.ViewportSafeZone;
import net.jr.registry.ModUi;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

public final class CoordinatesHudPart implements HudRenderObject {
    private final UiDataValues data = ModUi.COORDINATES_HUD_DAT.readData();

    @Override
    public void render(HudRenderContext context) {
        if (!context.slot().optionsState().showCoordinates().get()) {
            return;
        }
        ClientInstance client = ClientRuntime.INSTANCE.clients()
            .clientOrNull(context.slot().id());
        LocalPlayer player = client == null ? null : client.player();
        if (player == null || !this.data.isLoaded()) {
            return;
        }

        var safeZone = ViewportSafeZone.resolve(context.viewport(), context.graphics().guiWidth(), context.graphics().guiHeight());
        int x = safeZone.left() + this.data.integer("x");
        int y = safeZone.top() + this.data.integer("y");
        int width = this.data.integer("w");
        int height = this.data.integer("h");
        float size = this.data.decimal("size");
        if (width <= 0 || height <= 0 || !Float.isFinite(size) || size <= 0.0F) {
            return;
        }

        BlockPos position = player.blockPosition();
        Component coordinates = Component.literal(
            "XYZ: " + position.getX() + ", " + position.getY() + ", " + position.getZ()
        );

        Draw.text(coordinates, x, y)
            .scale(size)
            .color(this.data.color("color"))
            .legacyShadow(true)
            .shadowColor(this.data.color("shadow_color"))
            .align(Draw.TextAlign.LEFT)
            .font(this.data.asset("font"))
            .draw(context.graphics());
    }
}
