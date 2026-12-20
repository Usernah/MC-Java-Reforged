package net.jr.mixin.compat.sodium;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.caffeinemc.mods.sodium.client.gpu.arena.ArenaAggregator;
import net.caffeinemc.mods.sodium.client.gpu.arena.RegionAllocatorHandle;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.jr.api.client.render.world.WorldRenderContexts;
import net.jr.client.compat.sodium.SodiumSharedGeometry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion$DeviceResources", remap = false)
abstract class SodiumRegionResourcesMixin {
    @Unique
    private SodiumSharedGeometry.Attachment javaReforged$geometry;

    @WrapOperation(
        method = "<init>",
        at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/gpu/arena/ArenaAggregator;getGeometryBufferAllocator(Lnet/caffeinemc/mods/sodium/client/render/chunk/region/RenderRegion;ILnet/caffeinemc/mods/sodium/client/gpu/arena/RegionAllocatorHandle$AllocationChangeConsumer;)Lnet/caffeinemc/mods/sodium/client/gpu/arena/RegionAllocatorHandle;")
    )
    private RegionAllocatorHandle javaReforged$allocateSharedVertices(
        ArenaAggregator owner, RenderRegion region, int stride, RegionAllocatorHandle.AllocationChangeConsumer listener,
        Operation<RegionAllocatorHandle> original
    ) {
        var context = WorldRenderContexts.currentOrNull();
        if (context == null) {
            return original.call(owner, region, stride, listener);
        }
        this.javaReforged$geometry = SodiumSharedGeometry.INSTANCE.attach(context.level().dimension(), region, stride, listener);
        return this.javaReforged$geometry.allocator();
    }

    @WrapOperation(
        method = "shouldDelete",
        at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/gpu/arena/RegionAllocatorHandle;isEmpty()Z", ordinal = 0)
    )
    private boolean javaReforged$hasNoVerticesForThisView(RegionAllocatorHandle handle, Operation<Boolean> original) {
        return this.javaReforged$geometry == null ? original.call(handle) : this.javaReforged$geometry.isEmpty();
    }

    @WrapOperation(
        method = "delete",
        at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/gpu/arena/RegionAllocatorHandle;deleteSingleOwner()V", ordinal = 0)
    )
    private void javaReforged$releaseVerticesForThisView(RegionAllocatorHandle handle, Operation<Void> original) {
        if (this.javaReforged$geometry == null) {
            original.call(handle);
        } else {
            this.javaReforged$geometry.release();
        }
    }
}
