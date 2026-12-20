package net.jr.client.event;

import net.minecraft.world.damagesource.DamageSource;
import net.neoforged.bus.api.Event;

public final class ClientDamageEvent extends Event {

    private final int slotId;
    private final DamageSource source;

    public ClientDamageEvent(int slotId, DamageSource source) {
        this.slotId = slotId;
        this.source = source;
    }

    public int slotId() {
        return slotId;
    }

    public DamageSource source() {
        return source;
    }
}