package net.jr.client.runtime.state;

import net.minecraft.util.Mth;

public final class ElytraCameraRollState {
    private static final float ROLL_RESPONSE = 0.18F;
    private static final float ROLL_RELEASE_RESPONSE = 0.40F;
    private static final float MAX_ROLL_DEGREES = 20.0F;
    private static final float REST_EPSILON = 0.001F;

    private float previousRoll;
    private float roll;

    public void tick(float targetRoll, boolean active) {
        this.previousRoll = this.roll;
        targetRoll = active ? Mth.clamp(targetRoll, -MAX_ROLL_DEGREES, MAX_ROLL_DEGREES) : 0.0F;
        float response = active ? ROLL_RESPONSE : ROLL_RELEASE_RESPONSE;
        this.roll += (targetRoll - this.roll) * response;

        if (!active
            && Math.abs(this.roll) < REST_EPSILON) {
            this.previousRoll = 0.0F;
            this.roll = 0.0F;
        }
    }

    public float interpolatedRoll(float partialTick) {
        return Mth.lerp(Mth.clamp(partialTick, 0.0F, 1.0F), this.previousRoll, this.roll);
    }

    public void clear() {
        this.previousRoll = 0.0F;
        this.roll = 0.0F;
    }
}
