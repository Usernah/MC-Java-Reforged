package net.jr.client.compat.create;

import com.simibubi.create.CreateClient;
import net.jr.api.client.render.gui.BottomHudRenderContext;
import net.jr.api.client.render.gui.GuiRenderObjects;
import net.jr.api.client.render.gui.HudRenderContext;
import net.jr.client.runtime.viewport.ViewportGuiDimensions;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.gui.GuiLayer;

public final class CreateHud {
    private static final int SCALE = 3;

    private CreateHud() {}

    public static void register(String name, GuiLayer layer) {
        switch (name) {
            case "remaining_air", "train_hud", "linked_controller", "toolbox" ->
                GuiRenderObjects.registerBottomHud(context -> render(context, layer, 1, context.availableHeight()));
            case "value_settings" -> general((graphics, delta) -> CreateClient.VALUE_SETTINGS_HANDLER.render(graphics, delta));
            case "schematic" -> general((graphics, delta) -> CreateClient.SCHEMATIC_HANDLER.render(graphics, delta));
            default -> general(layer);
        }
    }

    private static void general(GuiLayer layer) {
        GuiRenderObjects.registerHud(context -> render(context, layer, SCALE, context.graphics().guiHeight()));
    }

    private static void render(HudRenderContext context, GuiLayer layer, int scale, int height) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.gui.hud.isHidden()) return;
        var graphics = context.graphics();
        int width = graphics.guiWidth() / scale;
        int logicalHeight = height / scale;
        if (width <= 0 || logicalHeight <= 0) return;
        graphics.pose().pushMatrix();
        try (var layout = ViewportGuiDimensions.useLayout(width, logicalHeight)) {
            graphics.pose().scale((float) scale, (float) scale);
            layer.render(graphics, context.deltaTracker());
        } finally {
            graphics.pose().popMatrix();
        }
    }
}
