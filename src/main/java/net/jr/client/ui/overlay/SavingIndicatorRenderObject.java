package net.jr.client.ui.overlay;

import net.jr.api.client.render.gui.HudRenderContext;
import net.jr.api.client.render.gui.HudRenderObject;
import net.jr.api.client.resource.Asset;
import net.jr.client.components.elements.ImageElement;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;


public final class SavingIndicatorRenderObject implements HudRenderObject {
    private static final int ICON_WIDTH = 44 ;
    private static final int ICON_HEIGHT = 76;
    private static final int MARGIN_X = 5;
    private static final int MARGIN_Y = 27;
    private static final long VISIBLE_MS = 3_000L;
    private static final Asset ICON = Asset.MOD("textures/gui/common/save_icon.png");

    private final ImageElement image = new ImageElement(ICON, 0, 0, ICON_WIDTH, ICON_HEIGHT, null);
    private boolean wasSaving;
    private long visibleUntilMs;

    public SavingIndicatorRenderObject() {
        this.image.setUseMeta(true);
    }

    @Override
    public void render(HudRenderContext context) {
        Minecraft minecraft = Minecraft.getInstance();
        var server = minecraft.getSingleplayerServer();
        if (server == null || !minecraft.options.showAutosaveIndicator().get()) {
            this.wasSaving = false;
            this.visibleUntilMs = 0L;
            return;
        }

        long now = Util.getMillis();
        boolean saving = server.isCurrentlySaving();
        if (saving && !this.wasSaving) {
            this.visibleUntilMs = now + VISIBLE_MS;
        }
        this.wasSaving = saving;
        if (now >= this.visibleUntilMs) {
            return;
        }

        this.image.setBounds(
            context.graphics().guiWidth() - MARGIN_X - ICON_WIDTH,
            MARGIN_Y,
            ICON_WIDTH,
            ICON_HEIGHT
        );
        this.image.draw(context.graphics());
    }
}
