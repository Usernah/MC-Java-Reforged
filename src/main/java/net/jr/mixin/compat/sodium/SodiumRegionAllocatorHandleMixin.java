package net.jr.mixin.compat.sodium;

import net.caffeinemc.mods.sodium.client.gpu.arena.RegionAllocatorHandle;
import net.jr.client.compat.sodium.SodiumSharedGeometry;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.gpu.arena.RegionAllocatorHandle", remap = false)
abstract class SodiumRegionAllocatorHandleMixin {
    @Shadow @Final
    private RegionAllocatorHandle.AllocationChangeConsumer onChange;

    @Inject(method = "getFillFractionInv()F", at = @At("HEAD"), cancellable = true)
    private void javaReforged$sizeFromSharedUsage(CallbackInfoReturnable<Float> callback) {
        if (SodiumSharedGeometry.isSharedRegion(this.onChange)) {
            // The arena already counts live vertices and the queued uploads. A view's
            // section count cannot predict the fill of a region shared by several views.
            callback.setReturnValue(1.0F);
        }
    }
}
