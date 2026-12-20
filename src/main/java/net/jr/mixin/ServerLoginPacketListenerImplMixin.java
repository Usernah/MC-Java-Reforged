package net.jr.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.authlib.GameProfile;
import net.jr.client.user.UserManager;
import net.jr.server.world.GuestWorldData;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLoginPacketListenerImpl.class)
public abstract class ServerLoginPacketListenerImplMixin {
    @Shadow @Final private Connection connection;
    @Shadow @Final private MinecraftServer server;

    @WrapOperation(method = "handleHello", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/core/UUIDUtil;createOfflineProfile(Ljava/lang/String;)Lcom/mojang/authlib/GameProfile;"))
    private GameProfile javaReforged$resolveLocalGuest(
        String name, Operation<GameProfile> original, ServerboundHelloPacket packet
    ) {
        if (this.connection.isMemoryConnection()) {
            GameProfile guest = UserManager.get().localGuestProfile(packet.profileId(), name);
            if (guest != null) {
                return guest;
            }
        }
        return original.call(name);
    }

    @Inject(method = "finishLoginAndWaitForClient", at = @At("HEAD"))
    private void javaReforged$migrateLocalGuestData(GameProfile profile, CallbackInfo ci) {
        if (this.connection.isMemoryConnection()) {
            GuestWorldData.migrate(this.server, profile);
        }
    }
}
