package net.jr.mixin.compat.sodium;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import java.util.stream.Stream;
import net.caffeinemc.mods.sodium.client.gpu.arena.BufferSegment;
import net.caffeinemc.mods.sodium.client.gpu.arena.PendingUpload;
import net.caffeinemc.mods.sodium.client.gpu.arena.RegionAllocatorHandle;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.jr.client.compat.sodium.SodiumSharedGeometry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegionManager", remap = false)
abstract class SodiumRegionUploadMixin {
    @WrapOperation(
        method = "uploadResults(Lnet/caffeinemc/mods/sodium/client/render/chunk/region/RenderRegion;Ljava/util/Collection;Lnet/caffeinemc/mods/sodium/client/render/chunk/UniformBufferManager;)V",
        at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/gpu/arena/RegionAllocatorHandle;upload(Ljava/util/stream/Stream;)Z", ordinal = 0)
    )
    private boolean javaReforged$reuseVertices(
        RegionAllocatorHandle allocator, Stream<PendingUpload> requests, Operation<Boolean> original,
        @Local(argsOnly = true) RenderRegion region, @Share("sharedVertices") LocalRef<SodiumSharedGeometry.UploadBatch> batch
    ) {
        SodiumSharedGeometry.Attachment geometry = SodiumSharedGeometry.INSTANCE.attachment(region);
        if (geometry == null) {
            return original.call(allocator, requests);
        }
        batch.set(geometry.upload(requests));
        return false;
    }

    @WrapOperation(
        method = "uploadResults(Lnet/caffeinemc/mods/sodium/client/render/chunk/region/RenderRegion;Ljava/util/Collection;Lnet/caffeinemc/mods/sodium/client/render/chunk/UniformBufferManager;)V",
        at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/gpu/arena/PendingUpload;getResult()Lnet/caffeinemc/mods/sodium/client/gpu/arena/BufferSegment;", ordinal = 0)
    )
    private BufferSegment javaReforged$leaseVertices(
        PendingUpload upload, Operation<BufferSegment> original,
        @Share("sharedVertices") LocalRef<SodiumSharedGeometry.UploadBatch> batch
    ) {
        SodiumSharedGeometry.UploadBatch geometry = batch.get();
        return geometry == null ? original.call(upload) : geometry.lease(upload);
    }
}
