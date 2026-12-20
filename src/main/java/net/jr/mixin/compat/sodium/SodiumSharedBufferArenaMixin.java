package net.jr.mixin.compat.sodium;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.caffeinemc.mods.sodium.client.gpu.arena.ArenaAggregator;
import net.caffeinemc.mods.sodium.client.gpu.arena.BufferArena;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.gpu.arena.SharedBufferArena", remap = false)
abstract class SodiumSharedBufferArenaMixin {
    @Shadow
    private boolean isEmptying;

    @WrapOperation(
        method = "evictOwner",
        at = @At(
            value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/gpu/arena/ArenaAggregator;getArenaFittingFor(JIZ)Lnet/caffeinemc/mods/sodium/client/gpu/arena/BufferArena;"
        )
    )
    private BufferArena javaReforged$excludeSourceArena(
        ArenaAggregator aggregator, long capacity, int stride, boolean canCreate, Operation<BufferArena> original
    ) {
        boolean wasEmptying = this.isEmptying;
        // The selector skips emptying arenas. Changing the flag directly preserves compaction pairs.
        this.isEmptying = true;
        try {
            return original.call(aggregator, capacity, stride, canCreate);
        } finally {
            this.isEmptying = wasEmptying;
        }
    }
}
