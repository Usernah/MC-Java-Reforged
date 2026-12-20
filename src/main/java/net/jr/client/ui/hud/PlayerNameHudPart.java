package net.jr.client.ui.hud;

import java.util.HashMap;
import java.util.Map;
import net.jr.api.client.local.Client;
import net.jr.api.client.render.gui.HudRenderContext;
import net.jr.api.client.render.gui.HudRenderObject;
import net.jr.api.client.split.SplitScreen;
import net.jr.api.client.ui.UiDataValues;
import net.jr.client.components.elements.TextElement;
import net.jr.client.runtime.viewport.ViewportSafeZone;
import net.jr.playerdata.PlayerProfileDataManager;
import net.jr.registry.ModUi;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

public final class PlayerNameHudPart implements HudRenderObject {
    private final UiDataValues data = ModUi.PLAYER_NAME_HUD_DAT.readData();
    private final Map<Integer, TextElement> playerNames = new HashMap<>();

    @Override
    public void render(HudRenderContext context) {
        if (!SplitScreen.isActive()) {
            return;
        }
        if (!Client.get(0).options().showPlayerNameHud().get()) {
            return;
        }
        LocalPlayer player = Client.current().player();
        if (player == null || !this.data.isLoaded()) {
            return;
        }

        float size = this.data.decimal("size");
        if (!Float.isFinite(size) || size <= 0.0F) {
            return;
        }

        TextElement name = this.playerNames.computeIfAbsent(Client.slotId(),
            ignored -> new TextElement(Component.empty(), 0, 0, null));
        name.setScale(size);
        name.setFont(this.data.asset("font"));
        name.setColor(this.data.color("color"));
        boolean shadow = this.data.bool("shadow");
        name.setLegacyShadow(shadow);
        if (shadow) {
            name.setShadowColor(this.data.color("shadow_color"));
        } else {
            name.clearShadowColor();
        }
        Component visualName = PlayerProfileDataManager.getSplitDisplayName(player);
        if (visualName == null) {
            visualName = player.getDisplayName();
        }
        name.setText(visualName);
        var safeZone = ViewportSafeZone.resolve(context.viewport(), context.graphics().guiWidth(), context.graphics().guiHeight());
        name.setPosition(
            context.graphics().guiWidth() - safeZone.right() - this.data.integer("x") - name.width(),
            safeZone.top() + this.data.integer("y")
        );
        name.draw(context.graphics());
    }
}
