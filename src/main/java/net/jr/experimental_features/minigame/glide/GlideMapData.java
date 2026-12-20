package net.jr.experimental_features.minigame.glide;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.IOException;
import java.io.Writer;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

record GlideMapData(Start start, List<Booster> boosters, List<GlideRing> rings, GlideCourse course, Optional<Finish> finish) {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Codec<Vec3> POSITION = Vec3.CODEC.validate(position -> isValidPosition(position)
        ? DataResult.success(position) : DataResult.error(() -> "Posición fuera de los límites del mundo"));
    private static final Codec<BlockPos> BOOSTER_POSITION = Codec.of(BlockPos.CODEC, POSITION.map(BlockPos::containing));
    private static final Codec<Direction> CARDINAL_DIRECTION = Codec.STRING.comapFlatMap(
        value -> switch (value) {
            case "N" -> DataResult.success(Direction.NORTH);
            case "S" -> DataResult.success(Direction.SOUTH);
            case "E" -> DataResult.success(Direction.EAST);
            case "O" -> DataResult.success(Direction.WEST);
            default -> DataResult.error(() -> "Dirección inválida. Usa N, S, E u O");
        }, GlideMapData::directionName
    );
    private static final Codec<GlideMapData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Start.CODEC.fieldOf("p1").forGetter(GlideMapData::start),
        Booster.CODEC.listOf().fieldOf("b1").forGetter(GlideMapData::boosters),
        GlideRing.codec(POSITION).listOf().optionalFieldOf("r1", List.of()).forGetter(GlideMapData::rings),
        GlideCourse.CODEC.optionalFieldOf("course", GlideCourse.EMPTY).forGetter(GlideMapData::course),
        Finish.CODEC.optionalFieldOf("finish").forGetter(GlideMapData::finish)
    ).apply(instance, GlideMapData::new));

    GlideMapData(Start start, List<Booster> boosters, List<GlideRing> rings) {
        this(start, boosters, rings, GlideCourse.EMPTY, Optional.empty());
    }

    GlideMapData {
        boosters = List.copyOf(boosters);
        rings = List.copyOf(rings);
    }

    static GlideMapData read(Path file) throws IOException {
        try (var reader = Files.newBufferedReader(file)) {
            return decode(JsonParser.parseReader(reader));
        } catch (JsonParseException exception) {
            throw new IOException("JSON inválido", exception);
        }
    }

    static GlideMapData fromJson(String json) {
        return CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow(IllegalArgumentException::new);
    }

    private static GlideMapData decode(com.google.gson.JsonElement json) throws IOException {
        return CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(IOException::new);
    }

    String toJson() {
        return GSON.toJson(CODEC.encodeStart(JsonOps.INSTANCE, this).getOrThrow(IllegalArgumentException::new));
    }

    void validateRace() {
        if (this.finish.isEmpty()) {
            throw new IllegalArgumentException("Primero coloca la meta en el editor de Glide");
        }
        if (this.course.starts().size() != 1) {
            throw new IllegalArgumentException("La carrera necesita un único tramo de salida");
        }
        Set<String> ids = this.rings.stream().map(GlideRing::id).collect(Collectors.toSet());
        String root = this.course.starts().getFirst();
        if (ids.size() != this.rings.size() || !ids.contains(root)
            || this.course.links().stream().anyMatch(link -> !ids.contains(link.from()) || !ids.contains(link.to()))) {
            throw new IllegalArgumentException("El recorrido contiene referencias de anillos inválidas");
        }
        Set<String> route = this.course.reachable(root, false);
        if (route.stream().anyMatch(this.course::unfinishedAt)) {
            throw new IllegalArgumentException("Reanuda los tramos interrumpidos antes de iniciar la carrera");
        }
        if (this.course.links().stream().anyMatch(link -> !route.contains(link.from()) || !route.contains(link.to()))) {
            throw new IllegalArgumentException("Hay tramos enlazados que no se alcanzan desde la salida");
        }
        for (var link : this.course.links()) {
            if (route.contains(link.from()) && this.course.reachable(link.to(), false).contains(link.from())) {
                throw new IllegalArgumentException("El recorrido contiene un bucle");
            }
        }
    }

    void save(Path file, boolean create) throws IOException {
        var json = CODEC.encodeStart(JsonOps.INSTANCE, this).getOrThrow(IOException::new);
        if (this.rings.isEmpty()) {
            json.getAsJsonObject().add("r1", new JsonArray());
        }
        Path temporary = Files.createTempFile(file.getParent(), ".glide-", ".tmp");
        try {
            try (Writer writer = Files.newBufferedWriter(temporary)) {
                GSON.toJson(json, writer);
                writer.write('\n');
            }
            if (create) {
                Files.move(temporary, file);
            } else {
                try {
                    Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException exception) {
                    Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    static boolean isValidPosition(Vec3 position) {
        return Math.abs(position.x) < 30_000_000 && Math.abs(position.y) < 30_000_000
            && Math.abs(position.z) < 30_000_000;
    }

    static String directionName(Direction direction) {
        return switch (direction) {
            case NORTH -> "N";
            case SOUTH -> "S";
            case EAST -> "E";
            case WEST -> "O";
            default -> throw new IllegalArgumentException("El booster necesita una dirección horizontal");
        };
    }

    record Start(Vec3 position, float yaw, float pitch) {
        private static final Codec<Start> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            POSITION.fieldOf("pos").forGetter(Start::position),
            Codec.FLOAT.validate(yaw -> Float.isFinite(yaw) ? DataResult.success(yaw)
                : DataResult.error(() -> "Yaw inválido")).fieldOf("yaw").forGetter(Start::yaw),
            Codec.floatRange(-90, 90).fieldOf("pitch").forGetter(Start::pitch)
        ).apply(instance, Start::new));
    }

    record Finish(Vec3 position, double size) {
        static final double DEFAULT_SIZE = 6.0;
        static final double MAX_SIZE = 128.0;
        private static final Codec<Finish> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            POSITION.fieldOf("pos").forGetter(Finish::position),
            Codec.doubleRange(1.0, MAX_SIZE).fieldOf("size").forGetter(Finish::size)
        ).apply(instance, Finish::new));

        AABB hitbox() {
            return AABB.ofSize(this.position, this.size, this.size, this.size);
        }
    }

    record Booster(BlockPos position, BoosterType type, BoosterForce force, Direction direction) {
        private static final Codec<Booster> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BOOSTER_POSITION.fieldOf("pos").forGetter(Booster::position),
            BoosterType.CODEC.fieldOf("type").forGetter(Booster::type),
            BoosterForce.CODEC.fieldOf("force").forGetter(Booster::force),
            CARDINAL_DIRECTION.fieldOf("direction").forGetter(Booster::direction)
        ).apply(instance, Booster::new));

        Vec3 heading() {
            return new Vec3(this.direction.getStepX(), 0, this.direction.getStepZ());
        }

        Vec3 center() {
            return Vec3.atLowerCornerOf(this.position);
        }

        AABB hitbox() {
            boolean xAxis = this.direction.getAxis() == Direction.Axis.X;
            return AABB.ofSize(this.center(), xAxis ? this.type.length() : this.type.width(), this.type.height(),
                xAxis ? this.type.width() : this.type.length());
        }
    }

    enum BoosterType implements StringRepresentable {
        SMALL, MEDIUM, BIG;

        private static final double EXPANSION_PER_SIDE = 0.5;
        private static final Codec<BoosterType> CODEC = StringRepresentable.fromEnum(BoosterType::values)
            .validate(type -> type == MEDIUM ? DataResult.success(type) : DataResult.error(() -> "Solo se admite type medium"));

        double length() { return 11.0 + EXPANSION_PER_SIDE * 2; }

        double height() { return 5.0 + EXPANSION_PER_SIDE * 2; }

        double width() { return 5.0 + EXPANSION_PER_SIDE * 2; }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    enum BoosterForce implements StringRepresentable {
        LOW, MEDIUM, FAST;

        private static final Codec<BoosterForce> CODEC = StringRepresentable.fromEnum(BoosterForce::values)
            .validate(force -> force == MEDIUM ? DataResult.success(force) : DataResult.error(() -> "Solo se admite force medium"));

        double acceleration() { return 0.08; }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }
}
