package net.jr.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.jr.server.world.RespawnChunkTracking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(PlayerList.class)
public abstract class PlayerListMixin {
    @WrapMethod(method = "respawn")
    private ServerPlayer javaReforged$transferChunkTrackingOnRespawn(
        ServerPlayer player, boolean keepAllPlayerData, Entity.RemovalReason reason, Operation<ServerPlayer> original
    ) {
        return RespawnChunkTracking.respawn(player, reason, () -> original.call(player, keepAllPlayerData, reason));
    }
}
