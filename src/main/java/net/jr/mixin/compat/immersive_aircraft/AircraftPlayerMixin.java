package net.jr.mixin.compat.immersive_aircraft;

import net.jr.client.compat.immersive_aircraft.FlightState;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LocalPlayer.class)
abstract class AircraftPlayerMixin implements FlightState.Owner {
    @Unique
    private final FlightState javaReforged$flight = new FlightState();

    @Override
    public FlightState javaReforged$flight() {
        return this.javaReforged$flight;
    }
}
