package net.jr.experimental_features.minigame.glide;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec3;

record GlideRing(Vec3 position, RingType type, Orientation orientation, String id) {
    GlideRing(Vec3 position, RingType type, Orientation orientation) {
        this(position, type, orientation, UUID.randomUUID().toString());
    }

    GlideRing {
        if (id.isEmpty()) {
            id = UUID.randomUUID().toString();
        }
    }

    static Codec<GlideRing> codec(Codec<Vec3> positionCodec) {
        return RecordCodecBuilder.create(instance -> instance.group(
            positionCodec.fieldOf("pos").forGetter(GlideRing::position),
            RingType.CODEC.fieldOf("type").forGetter(GlideRing::type),
            Orientation.CODEC.fieldOf("orientation").forGetter(GlideRing::orientation),
            Codec.STRING.optionalFieldOf("id", "").forGetter(GlideRing::id)
        ).apply(instance, GlideRing::new));
    }

    @Nullable Vec3 hit(Vec3 from, Vec3 to, boolean forwardOnly) {
        Vec3 normal = this.orientation.normal();
        Vec3 fromOffset = from.subtract(this.position);
        Vec3 movement = to.subtract(from);
        double fromDepth = fromOffset.dot(normal);
        double speed = movement.dot(normal);
        if (forwardOnly && (speed <= 0.0 || fromDepth > 0.0 || fromDepth + speed < 0.0)) {
            return null;
        }
        double halfDepth = this.type.depth();
        double near = 0.0;
        double far = 1.0;
        if (Math.abs(speed) < 1e-9) {
            if (Math.abs(fromDepth) > halfDepth) {
                return null;
            }
        } else {
            double first = (-halfDepth - fromDepth) / speed;
            double second = (halfDepth - fromDepth) / speed;
            near = Math.max(near, Math.min(first, second));
            far = Math.min(far, Math.max(first, second));
        }
        Vec3 planarFrom = fromOffset.subtract(normal.scale(fromDepth));
        Vec3 planarMotion = movement.subtract(normal.scale(speed));
        double radius = this.type.diameter() * 0.5;
        double c = planarFrom.lengthSqr() - radius * radius;
        double a = planarMotion.lengthSqr();
        if (a < 1e-12) {
            return c <= 0.0 && near <= far ? from.add(movement.scale(near)) : null;
        }
        double b = planarFrom.dot(planarMotion);
        double discriminant = b * b - a * c;
        if (discriminant < 0.0) {
            return null;
        }
        double root = Math.sqrt(discriminant);
        near = Math.max(near, (-b - root) / a);
        far = Math.min(far, (-b + root) / a);
        return near <= far ? from.add(movement.scale(near)) : null;
    }

    enum RingType implements StringRepresentable {
        SMALL, MEDIUM, BIG;

        private static final Codec<RingType> CODEC = StringRepresentable.fromEnum(RingType::values)
            .validate(type -> type == MEDIUM ? DataResult.success(type)
                : DataResult.error(() -> "Solo se admite type medium para los anillos"));

        double diameter() { return 8.0; }

        double depth() { return 0.50; }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    record Orientation(int yawStep, int elevationStep) {
        // Minecraft yaw starts at south and increases toward west.
        private static final List<String> HEADINGS = List.of("S", "SO", "O", "NO", "N", "NE", "E", "SE");
        static final List<Orientation> VALUES = createValues();
        private static final Codec<Orientation> CODEC = Codec.STRING.comapFlatMap(key -> VALUES.stream()
            .filter(value -> value.key().equals(key)).findFirst().map(DataResult::success)
            .orElseGet(() -> DataResult.error(() -> "Orientación de anillo inválida: " + key)), Orientation::key);

        static Orientation fromLook(float yaw, float pitch) {
            int elevation = Math.clamp(Math.round(-pitch / 45.0F), -2, 2);
            int heading = Math.floorMod(Math.round(yaw / 45.0F), HEADINGS.size());
            return new Orientation(Math.abs(elevation) == 2 ? 0 : heading, elevation);
        }

        String key() {
            return switch (this.elevationStep) {
                case 2 -> "UP";
                case 1 -> HEADINGS.get(this.yawStep) + "_UP";
                case 0 -> HEADINGS.get(this.yawStep);
                case -1 -> HEADINGS.get(this.yawStep) + "_DOWN";
                case -2 -> "DOWN";
                default -> throw new IllegalStateException("Orientación de anillo inválida");
            };
        }

        String label() {
            return switch (this.elevationStep) {
                case 2 -> "Arriba";
                case 1 -> HEADINGS.get(this.yawStep) + " +45°";
                case -1 -> HEADINGS.get(this.yawStep) + " -45°";
                case -2 -> "Abajo";
                default -> this.key();
            };
        }

        Vec3 normal() {
            if (Math.abs(this.elevationStep) == 2) {
                return new Vec3(0, Math.signum(this.elevationStep), 0);
            }
            return Vec3.directionFromRotation(-this.elevationStep * 45.0F, this.yawStep * 45.0F).normalize();
        }

        Vec3 right() {
            return Vec3.directionFromRotation(0.0F, this.yawStep * 45.0F - 90.0F).normalize();
        }

        private static List<Orientation> createValues() {
            List<Orientation> values = new ArrayList<>();
            for (int elevation = 0; elevation <= 1; elevation++) {
                for (int step = 0; step < HEADINGS.size(); step++) {
                    int heading = (step + 4) % HEADINGS.size();
                    values.add(new Orientation(heading, elevation));
                }
            }
            values.add(new Orientation(0, 2));
            for (int step = 0; step < HEADINGS.size(); step++) {
                values.add(new Orientation((step + 4) % HEADINGS.size(), -1));
            }
            values.add(new Orientation(0, -2));
            return List.copyOf(values);
        }
    }
}
