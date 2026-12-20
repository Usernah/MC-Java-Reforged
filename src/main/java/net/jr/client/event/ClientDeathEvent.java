package net.jr.client.event;

import net.neoforged.bus.api.Event;

public class ClientDeathEvent extends Event {
    private final int slotId;

    public ClientDeathEvent(int slotId) {
        this.slotId = slotId;
    }

    public int getSlotId() {
        return slotId;
    }
}

