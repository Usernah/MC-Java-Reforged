package net.jr.mixin.compat.sodium;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import java.util.IdentityHashMap;
import java.util.Map;
import net.caffeinemc.mods.sodium.client.gpu.device.batch.MultiDrawBatch;
import net.caffeinemc.mods.sodium.client.render.chunk.data.SectionRenderDataStorage;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderList;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.viewport.CameraTransform;
import net.jr.api.client.render.world.WorldRenderContexts;
import net.jr.client.compat.sodium.SodiumDrawBatchReuse;
import net.jr.client.runtime.render.world.WorldRenderBackends;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.DefaultChunkRenderer", remap = false)
abstract class SodiumDefaultChunkRendererMixin {
    @Unique
    private static final String javaReforged$batchLookup =
        "Lnet/caffeinemc/mods/sodium/client/render/chunk/region/RenderRegion;getCachedBatch("
            + "Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;)"
            + "Lnet/caffeinemc/mods/sodium/client/gpu/device/batch/MultiDrawBatch;";

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = javaReforged$batchLookup, ordinal = 0))
    private MultiDrawBatch javaReforged$prepareBatch(
        RenderRegion region, TerrainRenderPass pass, Operation<MultiDrawBatch> original,
        @Local ChunkRenderList sections, @Local SectionRenderDataStorage storage,
        @Local(argsOnly = true) CameraTransform camera, @Local(index = 10) boolean cullFaces,
        @Share("borrowedBatches") LocalRef<Map<RenderRegion, MultiDrawBatch>> borrowed
    ) {
        MultiDrawBatch own = original.call(region, pass);
        if (own.isFilled || (pass != DefaultTerrainRenderPasses.SOLID && pass != DefaultTerrainRenderPasses.CUTOUT)
            || !WorldRenderBackends.sodium().hasMultipleRenderViews() || WorldRenderContexts.currentOrNull() == null) {
            return own;
        }

        MultiDrawBatch selected = SodiumDrawBatchReuse.select(own, region, pass, sections, storage, camera, cullFaces);
        if (selected != own) {
            var batches = borrowed.get();
            if (batches == null) {
                batches = new IdentityHashMap<>();
                borrowed.set(batches);
            }
            batches.put(region, selected);
        }
        return selected;
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = javaReforged$batchLookup, ordinal = 1))
    private MultiDrawBatch javaReforged$drawPreparedBatch(
        RenderRegion region, TerrainRenderPass pass, Operation<MultiDrawBatch> original,
        @Share("borrowedBatches") LocalRef<Map<RenderRegion, MultiDrawBatch>> borrowed
    ) {
        var batches = borrowed.get();
        MultiDrawBatch selected = batches == null ? null : batches.get(region);
        return selected == null ? original.call(region, pass) : selected;
    }
}
