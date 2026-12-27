package net.jr.client.compat.create;

import com.simibubi.create.AllKeys;
import com.simibubi.create.CreateClient;
import com.simibubi.create.content.contraptions.wrench.RadialWrenchHandler;
import com.simibubi.create.content.equipment.toolbox.ToolboxHandlerClient;
import net.jr.client.input.InputApi;
import net.jr.client.runtime.slot.ClientSlots;
import net.minecraft.client.Minecraft;

public final class CreateInput {
    private static final boolean[][] HELD = new boolean[ClientSlots.MAX_SLOTS][AllKeys.values().length];

    private CreateInput() {}

    public static void tick() {
        var held = HELD[CreateState.active()];
        if (Minecraft.getInstance().gui.screen() != null) return;
        for (AllKeys action : AllKeys.values()) {
            var key = action.getKeybind();
            if (key == null) continue;
            boolean down = InputApi.isBindingApplied(key);
            if (held[action.ordinal()] == down) continue;
            held[action.ordinal()] = down;
            int code = key.getKey().getValue();
            switch (action) {
                case TOOL_MENU -> CreateClient.SCHEMATIC_HANDLER.onKeyInput(code, down);
                case TOOLBELT -> ToolboxHandlerClient.onKeyInput(code, down);
                case ROTATE_MENU -> RadialWrenchHandler.onKeyInput(code, down);
                default -> {}
            }
        }
    }
}
