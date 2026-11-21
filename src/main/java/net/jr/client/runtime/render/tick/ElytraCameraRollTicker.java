package net.jr.client.runtime.render.tick;

import net.jr.client.runtime.ClientRuntime;
import net.jr.client.runtime.client.ClientInstance;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

public final class ElytraCameraRollTicker {
    private static final double MIN_HORIZONTAL_LENGTH_SQUARED = 1.0E-6D;
    private static final float TURN_ANGLE_DIVISOR = 2.5F;

    private ElytraCameraRollTicker() {
    }

    public static void tickConnectedClients() {
        for (ClientInstance client : ClientRuntime.INSTANCE.clients().all()) {
            client.slot().runForSlot(() -> tick(client));
        }
    }

    private static void tick(ClientInstance client) {
        if (!client.options().elytraCameraRoll().get()) {
            client.render().elytraCameraRoll().clear();
            return;
        }
        LocalPlayer player = client.player();
        boolean active = player != null
            && client.level() != null
            && client.screen() == null
            && player.isFallFlying();
        float targetRoll = active ? targetRoll(player) : 0.0F;
        client.render().elytraCameraRoll().tick(targetRoll, active);
    }

    private static float targetRoll(LocalPlayer player) {
        Vec3 velocity = player.getDeltaMovement();
        Vec3 look = player.getLookAngle();
        double velocityLengthSquared = velocity.x * velocity.x + velocity.z * velocity.z;
        double lookLengthSquared = look.x * look.x + look.z * look.z;
        if (velocityLengthSquared <= MIN_HORIZONTAL_LENGTH_SQUARED
            || lookLengthSquared <= MIN_HORIZONTAL_LENGTH_SQUARED) {
            return 0.0F;
        }

        double dot = velocity.x * look.x + velocity.z * look.z;
        double cross = velocity.x * look.z - velocity.z * look.x;
        double signedAngleDegrees = Math.toDegrees(Math.atan2(cross, dot));
        return (float)(signedAngleDegrees / TURN_ANGLE_DIVISOR);
    }
}
