package net.jr.client.skin;

import java.util.List;
import net.jr.api.client.skin.SkinDefinition;
import net.jr.api.client.skin.Skins;
import net.jr.client.runtime.ClientRuntime;
import net.jr.client.user.UserManager;
import net.jr.client.user.UserProfile;
import net.jr.network.SkinNetwork;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;

public final class UserSkinSelection {
    private UserSkinSelection() {
    }

    public static List<SkinDefinition> available() {
        return Skins.all();
    }

    public static UserProfile select(UserProfile user, SkinDefinition skin) {
        return select(user, skin.id());
    }

    public static UserProfile select(UserProfile user, String skinId) {
        if (skinId == null) {
            throw new IllegalArgumentException("skinId cannot be null");
        }
        if (!skinId.isEmpty() && Skins.find(skinId).isEmpty()) {
            throw new IllegalArgumentException("Unknown skin id '" + skinId + "'");
        }
        UserManager users = UserManager.get();
        UserProfile updated = users.selectSkin(user, skinId);
        Integer slotId = users.activeSlot(updated.id());
        if (slotId != null) {
            syncSlot(slotId);
        }
        return updated;
    }

    public static UserProfile useVanillaSkin(UserProfile user) {
        return select(user, "");
    }

    public static void syncSlot(int slotId) {
        var client = ClientRuntime.INSTANCE.clients().clientOrNull(slotId);
        LocalPlayer player = client != null ? client.player() : null;
        if (player != null) {
            syncSlot(slotId, player.connection);
        }
    }

    public static void syncSlot(int slotId, ClientPacketListener listener) {
        UserProfile user = UserManager.get().activeUser(slotId);
        if (user == null || listener == null) {
            return;
        }
        listener.send(new ServerboundCustomPayloadPacket(
            new SkinNetwork.SelectionRequest(user.skinId())
        ));
    }
}
