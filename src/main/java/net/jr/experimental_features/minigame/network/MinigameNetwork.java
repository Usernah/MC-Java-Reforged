package net.jr.experimental_features.minigame.network;

import net.jr.Java_reforged;
import net.jr.experimental_features.minigame.game.GameModeState;
import net.jr.experimental_features.minigame.game.MinigameController;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class MinigameNetwork {
    private MinigameNetwork() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToServer(Control.TYPE, Control.CODEC, (request, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                context.enqueueWork(() -> {
                    var server = player.level().getServer();
                    if (server.isSingleplayerOwner(player.nameAndId()) || server.getPlayerList().isOp(player.nameAndId())) {
                        MinigameController.control(player, request.mode(), request.stop());
                    }
                });
            }
        });
    }

    public record Control(GameModeState mode, boolean stop) implements CustomPacketPayload {
        public static final Type<Control> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(Java_reforged.MODID, "minigame_control"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Control> CODEC = StreamCodec.of(
            (buffer, value) -> {
                buffer.writeEnum(value.mode);
                buffer.writeBoolean(value.stop);
            },
            buffer -> new Control(buffer.readEnum(GameModeState.class), buffer.readBoolean())
        );

        @Override
        public Type<Control> type() { return TYPE; }
    }
}
