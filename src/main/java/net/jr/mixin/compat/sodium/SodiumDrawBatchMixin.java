package net.jr.mixin.compat.sodium;

import net.jr.client.compat.sodium.SodiumDrawBatchReuse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.gpu.device.batch.MultiDrawBatch", remap = false)
abstract class SodiumDrawBatchMixin implements SodiumDrawBatchReuse.Revision {
    @Unique
    private long javaReforged$revision;

    @Inject(method = "clear", at = @At("TAIL"))
    private void javaReforged$invalidateDrawBatch(CallbackInfo ci) {
        this.javaReforged$revision++;
    }

    @Override
    public long javaReforged$revision() {
        return this.javaReforged$revision;
    }
}
