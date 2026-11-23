package net.jr.mixin.runtime;

import net.jr.api.client.skin.Skins;
import net.jr.client.skin.PlayerSkinAdapter;
import net.jr.playerdata.PlayerProfileDataManager;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
    @Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
    private void javaReforged$resolveRegisteredSkin(CallbackInfoReturnable<PlayerSkin> callback) {
        AbstractClientPlayer player = (AbstractClientPlayer)(Object)this;
        String skinId = PlayerProfileDataManager.get(player).skinId();
        Skins.find(skinId).ifPresent(definition ->
            callback.setReturnValue(PlayerSkinAdapter.resolve(definition))
        );
    }
}
