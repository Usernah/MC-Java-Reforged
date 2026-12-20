package net.jr.client.input.gamepad;

import net.jr.Java_reforged;
import net.jr.api.client.local.Client;
import net.jr.client.event.ClientDamageEvent;
import net.jr.client.event.ClientDeathEvent;
import net.jr.client.input.InputApi;
import net.jr.client.runtime.ClientRuntime;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

@EventBusSubscriber(modid = Java_reforged.MODID, value = Dist.CLIENT)
public final class VibrationEvent {

    private VibrationEvent() {
    }

    private static void vibrate(
            int slotId, float low, float high, int durationMs
    ) {
        if (!ClientRuntime.INSTANCE.slots().slot(slotId).optionsState().controllerVibration().get()) return;
        var assignments = ClientRuntime.INSTANCE.input().assignments();

        for (var gamepad : InputApi.gamepads()) {
            if (!gamepad.connected()) continue;
            if (assignments.effectiveSlot(gamepad) != slotId) continue;

            var haptics = gamepad.profile().haptics();

            if (haptics.supported()) {
                haptics.rumble(low, high, durationMs);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBlockBroken(BreakBlockEvent event) {
        if (event.isCanceled()) return;

        var client = Client.currentOrNull();

        if (client != null && event.getPlayer() == client.player()) {
            vibrate(client.slotId(), 0.15F, 0.35F, 50);
        }
    }

    @SubscribeEvent
    public static void onDamage(ClientDamageEvent event) {
        Java_reforged.LOGGER.info(
                "Explosion: {}, Player explosion: {}",
                event.source().is(DamageTypeTags.IS_EXPLOSION),
                event.source().is(DamageTypes.PLAYER_EXPLOSION)
        );
        if (event.source().is(DamageTypeTags.IS_EXPLOSION)  || event.source().is(DamageTypes.PLAYER_EXPLOSION)) {
            vibrate(event.slotId(), 0.90F, 0.50F, 250);
        } else {
            vibrate(event.slotId(), 0.75F, 0.65F, 150);
        }
    }



    @SubscribeEvent
    public static void onDeath(ClientDeathEvent event) {
        vibrate(event.getSlotId(), 0.55F, 0.95F, 500);
    }
}
