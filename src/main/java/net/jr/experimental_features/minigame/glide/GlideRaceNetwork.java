package net.jr.experimental_features.minigame.glide;

import java.util.List;
import net.jr.Java_reforged;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class GlideRaceNetwork {
    static final int MAX_MAP_LENGTH = 262_144;

    private GlideRaceNetwork() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToClient(Layout.TYPE, Layout.CODEC);
        registrar.playToClient(State.TYPE, State.CODEC);
    }

    record Layout(Identifier dimension, String json) implements CustomPacketPayload {
        static final Type<Layout> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Java_reforged.MODID, "glide_layout"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Layout> CODEC = StreamCodec.of(
            (buffer, value) -> {
                buffer.writeIdentifier(value.dimension);
                buffer.writeUtf(value.json, MAX_MAP_LENGTH);
            },
            buffer -> new Layout(buffer.readIdentifier(), buffer.readUtf(MAX_MAP_LENGTH))
        );

        @Override
        public Type<Layout> type() { return TYPE; }
    }

    record State(
        GlideRace.Phase phase, int remaining, int elapsed, int total, int finishTime, String winner,
        List<String> targets, List<String> validated
    ) implements CustomPacketPayload {
        static final Type<State> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Java_reforged.MODID, "glide_state"));
        private static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.of(
            (buffer, value) -> {
                buffer.writeEnum(value.phase);
                buffer.writeVarInt(value.remaining);
                buffer.writeVarInt(value.elapsed);
                buffer.writeVarInt(value.total);
                buffer.writeVarInt(value.finishTime);
                buffer.writeUtf(value.winner);
                buffer.writeCollection(value.targets, (output, id) -> output.writeUtf(id));
                buffer.writeCollection(value.validated, (output, id) -> output.writeUtf(id));
            },
            buffer -> new State(buffer.readEnum(GlideRace.Phase.class), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readUtf(), buffer.readList(input -> input.readUtf()),
                buffer.readList(input -> input.readUtf()))
        );

        @Override
        public Type<State> type() { return TYPE; }
    }
}
