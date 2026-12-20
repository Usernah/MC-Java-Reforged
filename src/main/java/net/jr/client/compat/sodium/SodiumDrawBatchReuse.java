package net.jr.client.compat.sodium;

import net.caffeinemc.mods.sodium.client.gpu.device.batch.MultiDrawBatch;
import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFacing;
import net.caffeinemc.mods.sodium.client.render.chunk.DefaultChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.LocalSectionIndex;
import net.caffeinemc.mods.sodium.client.render.chunk.data.SectionRenderDataStorage;
import net.caffeinemc.mods.sodium.client.render.chunk.data.SectionRenderDataUnsafe;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderList;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.viewport.CameraTransform;
import org.jetbrains.annotations.Nullable;

public final class SodiumDrawBatchReuse {
    private final PassCache solid = new PassCache();
    private final PassCache cutout = new PassCache();

    public static MultiDrawBatch select(
        MultiDrawBatch local, RenderRegion region, TerrainRenderPass pass, ChunkRenderList sections,
        SectionRenderDataStorage storage, CameraTransform camera, boolean cullFaces
    ) {
        var geometry = SodiumSharedGeometry.INSTANCE.attachment(region);
        if (geometry == null || geometry.views().size() < 2 || sections.getSectionsWithGeometryCount() == 0) {
            return local;
        }

        PassCache cache = geometry.createDrawBatches().cache(pass);
        long revision = revision(local);
        Borrowed previous = cache.borrowed;
        if (previous != null && previous.revision == revision && previous.cullFaces == cullFaces
            && (!cullFaces || sameBlock(previous.camera, camera)) && previous.source.isValid()) {
            return previous.source.batch;
        }

        cache.borrowed = null;
        cache.prepared = null;
        for (var view : geometry.views()) {
            SodiumDrawBatchReuse batches = view.drawBatches();
            Prepared source = view == geometry || batches == null ? null : batches.cache(pass).prepared;
            if (source != null && source.isValid() && source.matches(region, sections, storage, camera, cullFaces)) {
                cache.borrowed = new Borrowed(source, camera, revision, cullFaces);
                return source.batch;
            }
        }

        // Sodium fills this batch immediately after the lookup. Only filled batches can be borrowed.
        byte[] order = new byte[sections.getSectionsWithGeometryCount()];
        var iterator = sections.sectionsWithGeometryIterator(false);
        for (int index = 0; index < order.length; index++) {
            order[index] = (byte) iterator.nextByteAsInt();
        }
        cache.prepared = new Prepared(cache, local, storage, order, camera, revision, cullFaces);
        return local;
    }

    void clear() {
        this.solid.prepared = null;
        this.cutout.prepared = null;
        this.forgetBorrowed();
    }

    void forgetBorrowed() {
        this.solid.borrowed = null;
        this.cutout.borrowed = null;
    }

    private PassCache cache(TerrainRenderPass pass) {
        return pass == DefaultTerrainRenderPasses.SOLID ? this.solid : this.cutout;
    }

    private static long revision(MultiDrawBatch batch) {
        return ((Revision) batch).javaReforged$revision();
    }

    private static boolean sameBlock(CameraTransform first, CameraTransform second) {
        return first.intX == second.intX && first.intY == second.intY && first.intZ == second.intZ;
    }

    public interface Revision {
        long javaReforged$revision();
    }

    private static final class PassCache {
        private @Nullable Prepared prepared;
        private @Nullable Borrowed borrowed;
    }

    private record Borrowed(Prepared source, CameraTransform camera, long revision, boolean cullFaces) {}

    private record Prepared(
        PassCache owner, MultiDrawBatch batch, SectionRenderDataStorage storage, byte[] order,
        CameraTransform camera, long revision, boolean cullFaces
    ) {
        boolean isValid() {
            return this.owner.prepared == this && this.batch.isFilled && !this.batch.isEmpty()
                && SodiumDrawBatchReuse.revision(this.batch) == this.revision;
        }

        boolean matches(
            RenderRegion region, ChunkRenderList sections, SectionRenderDataStorage otherStorage,
            CameraTransform otherCamera, boolean otherCullFaces
        ) {
            if (this.cullFaces != otherCullFaces || this.order.length != sections.getSectionsWithGeometryCount()) {
                return false;
            }

            var iterator = sections.sectionsWithGeometryIterator(false);
            boolean compareFaces = this.cullFaces && !sameBlock(this.camera, otherCamera);
            for (byte expected : this.order) {
                int section = iterator.nextByteAsInt();
                if (section != Byte.toUnsignedInt(expected)) {
                    return false;
                }
                long source = this.storage.getDataPointer(section);
                long target = otherStorage.getDataPointer(section);
                int sliceMask = SectionRenderDataUnsafe.getSliceMask(source);
                if (sliceMask != SectionRenderDataUnsafe.getSliceMask(target)) {
                    return false;
                }
                if (sliceMask == 0) {
                    continue;
                }
                if (compareFaces) {
                    int x = region.getChunkX() + LocalSectionIndex.unpackX(section);
                    int y = region.getChunkY() + LocalSectionIndex.unpackY(section);
                    int z = region.getChunkZ() + LocalSectionIndex.unpackZ(section);
                    int sourceFaces = DefaultChunkRenderer.getVisibleFaces(
                        this.camera.intX, this.camera.intY, this.camera.intZ, x, y, z
                    );
                    int targetFaces = DefaultChunkRenderer.getVisibleFaces(
                        otherCamera.intX, otherCamera.intY, otherCamera.intZ, x, y, z
                    );
                    if ((sourceFaces & sliceMask) != (targetFaces & sliceMask)) {
                        return false;
                    }
                }
                if (SectionRenderDataUnsafe.getBaseVertex(source) != SectionRenderDataUnsafe.getBaseVertex(target)
                    || SectionRenderDataUnsafe.getBaseElement(source) != SectionRenderDataUnsafe.getBaseElement(target)
                    || SectionRenderDataUnsafe.getFacingList(source) != SectionRenderDataUnsafe.getFacingList(target)) {
                    return false;
                }
                for (int face = 0; face < ModelQuadFacing.COUNT; face++) {
                    if (SectionRenderDataUnsafe.getVertexCount(source, face) != SectionRenderDataUnsafe.getVertexCount(target, face)) {
                        return false;
                    }
                }
            }
            return true;
        }
    }
}
