package net.jr.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.jr.server.world.RespawnChunkTracking;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChunkMap.class)
public abstract class ChunkMapMixin {
    @WrapOperation(
        method = "updatePlayerStatus",
        at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ChunkMap;applyChunkTrackingView(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/server/level/ChunkTrackingView;)V")
    )
    private void javaReforged$deferClearingRespawnView(
        ChunkMap chunkMap, ServerPlayer player, ChunkTrackingView view, Operation<Void> original
    ) {
        RespawnChunkTracking.removeView(player, () -> original.call(chunkMap, player, view));
    }

    @WrapOperation(
        method = "updatePlayerStatus",
        at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;setChunkTrackingView(Lnet/minecraft/server/level/ChunkTrackingView;)V")
    )
    private void javaReforged$seedRespawnView(
        ServerPlayer player, ChunkTrackingView view, Operation<Void> original
    ) {
        original.call(player, RespawnChunkTracking.initialView(player, view));
    }
}
