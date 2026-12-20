package net.jr.experimental_features.minigame;

import net.jr.Java_reforged;
import net.jr.client.input.binding.ModKeyBindings;
import net.jr.experimental_features.minigame.network.BattleNetwork;
import net.jr.experimental_features.minigame.network.MinigameNetwork;
import net.jr.experimental_features.minigame.game.GameModeState;
import net.jr.experimental_features.minigame.client.BattleClientState;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid = Java_reforged.MODID, value = Dist.CLIENT)
public final class MinigameKeyHandler {
    private MinigameKeyHandler() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (ModKeyBindings.MINIGAME_MENU.consumeClick()) {
            /* Temporarily disabled for alpha v2.
            var minecraft = Minecraft.getInstance();
            if (!(minecraft.gui.screen() instanceof MinigameSelectionScreen)) {
                minecraft.gui.setScreen(new MinigameSelectionScreen(minecraft.gui.screen()));
            }
            */
        }
        boolean startPressed = ModKeyBindings.MINIGAME_START.consumeClick();
        boolean togglePressed = ModKeyBindings.BATTLE_TEST_TOGGLE.consumeClick();
        if (startPressed) {
            // sendBattleControl(false);
        }
        if (togglePressed) {
            // sendBattleControl(true);
        }
    }

    @SubscribeEvent
    public static void onScreenKey(ScreenEvent.KeyPressed.Pre event) {
        if (event.getKeyCode() == ModKeyBindings.MINIGAME_MENU.getKey().getValue()) {
            /* Temporarily disabled for alpha v2.
            var minecraft = Minecraft.getInstance();
            event.setCanceled(true);
            if (event.getScreen() instanceof MinigameSelectionScreen menu) {
                menu.onClose();
            } else {
                minecraft.gui.setScreen(new MinigameSelectionScreen(event.getScreen()));
            }
            */
        }
    }

    static boolean sendControl(GameModeState mode, boolean stop) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(MinigameNetwork.Control.TYPE)) {
            return false;
        }
        ClientPacketDistributor.sendToServer(new MinigameNetwork.Control(mode, stop));
        return true;
    }

    public static boolean sendBattleControl(boolean toggle) {
        if (sendControl(GameModeState.BATTLE, toggle && BattleClientState.isBattle())) {
            return true;
        }
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(BattleNetwork.ControlRequest.TYPE)) {
            return false;
        }
        ClientPacketDistributor.sendToServer(new BattleNetwork.ControlRequest(toggle));
        return true;
    }
}
