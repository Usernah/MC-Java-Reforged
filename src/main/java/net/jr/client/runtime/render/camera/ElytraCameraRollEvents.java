package net.jr.client.runtime.render.camera;

import net.jr.Java_reforged;
import net.jr.api.client.local.Client;
import net.jr.client.runtime.client.ClientInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = Java_reforged.MODID, value = Dist.CLIENT)
public final class ElytraCameraRollEvents {
    private ElytraCameraRollEvents() {
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        ClientInstance client = Client.currentOrNull();
        if (client == null) {
            return;
        }
        float roll = client.render().elytraCameraRoll().interpolatedRoll((float)event.getPartialTick());
        event.setRoll(event.getRoll() + roll);
    }
}
