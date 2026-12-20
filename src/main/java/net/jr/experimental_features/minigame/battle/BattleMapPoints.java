package net.jr.experimental_features.minigame.battle;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.jr.experimental_features.minigame.PointGroup;
import net.minecraft.world.phys.Vec3;

record BattleMapPoints(
        Vec3 center, List<Vec3> centralSpawns, List<Vec3> secondarySpawns,
        List<Vec3> centralChests, List<Vec3> secondaryChests, List<Vec3> specialChests
) {
    static final String FILE_NAME = "mg_config.json";
    private static final Codec<BattleMapPoints> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Vec3.CODEC.fieldOf("mp").forGetter(BattleMapPoints::center),
            Vec3.CODEC.listOf(1, Integer.MAX_VALUE).fieldOf("sa").forGetter(BattleMapPoints::centralSpawns),
            Vec3.CODEC.listOf().fieldOf("sb").forGetter(BattleMapPoints::secondarySpawns),
            Vec3.CODEC.listOf().fieldOf("ca").forGetter(BattleMapPoints::centralChests),
            Vec3.CODEC.listOf().fieldOf("cb").forGetter(BattleMapPoints::secondaryChests),
            Vec3.CODEC.listOf().fieldOf("cc").forGetter(BattleMapPoints::specialChests)
    ).apply(instance, BattleMapPoints::new));

    static BattleMapPoints read(Path file) throws IOException {
        try (var reader = Files.newBufferedReader(file)) {
            return read(reader, file.toString());
        }
    }

    static BattleMapPoints read(Reader reader, String source) throws IOException {
        try {
            return CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow(
                    message -> new IOException("Invalid Battle map configuration " + source + ": " + message)
            );
        } catch (JsonParseException failure) {
            throw new IOException("Invalid Battle map configuration " + source, failure);
        }
    }

    List<Vec3> points(PointGroup group) {
        return switch (group) {
            case SPAWN_CENTRAL -> this.centralSpawns;
            case SPAWN_SECONDARY -> this.secondarySpawns;
            case CHEST_CENTRAL -> this.centralChests;
            case CHEST_SECONDARY -> this.secondaryChests;
            case CHEST_SPECIAL -> this.specialChests;
        };
    }
}
