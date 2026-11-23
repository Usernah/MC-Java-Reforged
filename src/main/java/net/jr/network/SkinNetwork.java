package net.jr.network;

import net.jr.Java_reforged;
import net.jr.api.skin.SkinIds;
import net.jr.playerdata.PlayerProfileDataManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class SkinNetwork {
    private SkinNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToServer(
            SelectionRequest.TYPE,
            SelectionRequest.STREAM_CODEC,
            SkinNetwork::handleSelection
        );
    }

    private static void handleSelection(SelectionRequest request, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            String skinId = request.skinId();
            if (!skinId.isEmpty() && !SkinIds.isValid(skinId)) {
                Java_reforged.LOGGER.warn(
                    "Rejected invalid skin id from player {}",
                    player.getGameProfile().name()
                );
                return;
            }
            player.setData(
                PlayerProfileDataManager.PLAYER_PROFILE,
                PlayerProfileDataManager.get(player).withSkinId(skinId)
            );
        });
    }

    public record SelectionRequest(String skinId) implements CustomPacketPayload {
        public static final Type<SelectionRequest> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(Java_reforged.MODID, "select_skin")
        );
        public static final StreamCodec<RegistryFriendlyByteBuf, SelectionRequest> STREAM_CODEC =
            StreamCodec.composite(
                ByteBufCodecs.stringUtf8(SkinIds.MAX_LENGTH),
                SelectionRequest::skinId,
                SelectionRequest::new
            );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
