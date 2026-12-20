package net.jr.mixin.runtime;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(IntegratedServer.class)
public abstract class IntegratedServerMixin {
    @WrapOperation(
        method = "unpublishServer",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;disconnect(Lnet/minecraft/network/chat/Component;)V")
    )
    private void javaReforged$disconnectNetworkPlayersOnly(
        ServerGamePacketListenerImpl listener, Component reason, Operation<Void> original
    ) {
        if (!listener.getConnection().isMemoryConnection()) {
            original.call(listener, reason);
        }
    }
}
