package net.jr.client.runtime.render;

import net.jr.api.client.render.gui.GuiRenderObjects;
import net.jr.api.client.render.gui.GuiRenderPhase;
import net.jr.client.runtime.render.pass.JoinPromptRenderPass;
import net.jr.client.tutorial.TutorialToast;
import net.jr.client.ui.hud.CoordinatesHudPart;
import net.jr.client.ui.hud.PlayerModelHudPart;
import net.jr.client.ui.hud.PlayerNameHudPart;
import net.jr.client.ui.overlay.SavingIndicatorRenderObject;
import net.jr.experimental_features.minigame.MinigameHudOverlay;
import net.jr.experimental_features.minigame.PlayerInforBar;
import net.jr.experimental_features.minigame.battle.client.BattleChestRefillOverlay;
import net.jr.experimental_features.minigame.glide.GlideRaceHud;


public final class BuiltInGuiRenderObjects {
    private static boolean registered;

    private BuiltInGuiRenderObjects() {
    }

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;
        GuiRenderObjects.registerUnfadedHud(new MinigameHudOverlay());
        GuiRenderObjects.registerUnfadedHud(new GlideRaceHud());
        GuiRenderObjects.registerHud(new CoordinatesHudPart());
        GuiRenderObjects.registerHud(new SavingIndicatorRenderObject());
        GuiRenderObjects.registerUnfadedHud(new PlayerModelHudPart());
        GuiRenderObjects.registerBottomHud(new PlayerInforBar());
        GuiRenderObjects.registerBottomHud(GlideRaceHud::renderHearts);
        GuiRenderObjects.registerHud(new PlayerNameHudPart());
        GuiRenderObjects.register(GuiRenderPhase.TOAST, TutorialToast::render);
        GuiRenderObjects.registerWindowOverlay(GuiRenderPhase.GLOBAL, JoinPromptRenderPass::render);
        GuiRenderObjects.registerWindowOverlay(GuiRenderPhase.GLOBAL, new BattleChestRefillOverlay());
    }
}
