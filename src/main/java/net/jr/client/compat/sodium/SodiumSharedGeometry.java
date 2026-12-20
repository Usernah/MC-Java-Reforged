package net.jr.client.compat.sodium;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.caffeinemc.mods.sodium.client.gpu.arena.BufferSegment;
import net.caffeinemc.mods.sodium.client.gpu.arena.PendingUpload;
import net.caffeinemc.mods.sodium.client.gpu.arena.RegionAllocatorHandle;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegionManager;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class SodiumSharedGeometry {
    public static final SodiumSharedGeometry INSTANCE = new SodiumSharedGeometry();

    private final Map<RegionKey, SharedRegion> regions = new HashMap<>();
    private final Map<RenderRegion, Attachment> attachments = new IdentityHashMap<>();
    private final MessageDigest digest = createDigest();
    private @Nullable RenderRegionManager geometryAllocator;

    private SodiumSharedGeometry() {}

    public Attachment attach(ResourceKey<Level> dimension, RenderRegion region, int stride,
                             RegionAllocatorHandle.AllocationChangeConsumer changeListener) {
        RegionKey key = new RegionKey(dimension, region.getX(), region.getY(), region.getZ(), stride);
        if (this.geometryAllocator == null) {
            this.geometryAllocator = new RenderRegionManager();
        }
        SharedRegion shared = this.regions.computeIfAbsent(key, ignored -> new SharedRegion(key, region));
        Attachment attachment = new Attachment(shared, region, changeListener);
        this.attachments.put(region, attachment);
        shared.attachments.add(attachment);
        return attachment;
    }

    public @Nullable Attachment attachment(RenderRegion region) {
        return this.attachments.get(region);
    }

    public static boolean isSharedRegion(RegionAllocatorHandle.AllocationChangeConsumer listener) {
        return listener instanceof SharedRegion;
    }

    void beginFrame() {
        if (this.geometryAllocator != null) {
            this.geometryAllocator.getStagingBuffer().flip();
            this.geometryAllocator.getArenaAggregator().update();
        }
    }

    void releaseUnusedAllocator() {
        if (this.attachments.isEmpty() && this.geometryAllocator != null) {
            this.geometryAllocator.delete();
            this.geometryAllocator = null;
        }
    }

    private MeshKey fingerprint(PendingUpload upload) {
        ByteBuffer vertices = upload.getDataBuffer().getDirectBuffer();
        this.digest.update(vertices);
        ByteBuffer hash = ByteBuffer.wrap(this.digest.digest());
        return new MeshKey(upload.getSegmentOwnerIndex(), upload.getLength(),
            hash.getLong(), hash.getLong(), hash.getLong(), hash.getLong());
    }

    private static MessageDigest createDigest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private record RegionKey(ResourceKey<Level> dimension, int x, int y, int z, int stride) {}

    private record MeshKey(int sectionAndPass, int bytes, long hash0, long hash1, long hash2, long hash3) {}

    private final class SharedRegion implements RegionAllocatorHandle.AllocationChangeConsumer {
        private final RegionKey key;
        private final RegionAllocatorHandle allocator;
        private final Map<MeshKey, Mesh> meshes = new HashMap<>();
        private final Int2ObjectOpenHashMap<Mesh> allocations = new Int2ObjectOpenHashMap<>();
        private final List<Attachment> attachments = new ArrayList<>();
        private int nextAllocation;

        private SharedRegion(RegionKey key, RenderRegion region) {
            this.key = key;
            this.allocator = SodiumSharedGeometry.this.geometryAllocator.getArenaAggregator()
                .getGeometryBufferAllocator(region, key.stride(), this);
        }

        @Override
        public void onBufferChanged() {
            for (Attachment view : this.attachments) {
                view.listener.onBufferChanged();
            }
        }

        @Override
        public void onSegmentChanged(int allocation) {
            Mesh mesh = this.allocations.get(allocation);
            if (mesh != null) {
                for (Lease lease : mesh.leases) {
                    lease.view.listener.onSegmentChanged(mesh.key.sectionAndPass());
                }
            }
        }

        private void free(Mesh mesh) {
            this.meshes.remove(mesh.key);
            this.allocations.remove(mesh.id);
            mesh.segment.delete();
        }
    }

    public final class Attachment {
        private final SharedRegion shared;
        private final RenderRegion region;
        private final RegionAllocatorHandle.AllocationChangeConsumer listener;
        private @Nullable SodiumDrawBatchReuse drawBatches;
        private int leases;

        private Attachment(SharedRegion shared, RenderRegion region,
                           RegionAllocatorHandle.AllocationChangeConsumer listener) {
            this.shared = shared;
            this.region = region;
            this.listener = listener;
        }

        public RegionAllocatorHandle allocator() {
            return this.shared.allocator;
        }

        List<Attachment> views() {
            return this.shared.attachments;
        }

        @Nullable SodiumDrawBatchReuse drawBatches() {
            return this.drawBatches;
        }

        SodiumDrawBatchReuse createDrawBatches() {
            if (this.drawBatches == null) {
                this.drawBatches = new SodiumDrawBatchReuse();
            }
            return this.drawBatches;
        }

        public UploadBatch upload(Stream<PendingUpload> requests) {
            Map<PendingUpload, Mesh> results = new IdentityHashMap<>();
            Map<MeshKey, PendingUpload> missing = new HashMap<>();
            Map<PendingUpload, MeshKey> keys = new IdentityHashMap<>();
            List<PendingUpload> uploads = new ArrayList<>();
            requests.forEachOrdered(request -> {
                MeshKey key = fingerprint(request);
                Mesh mesh = this.shared.meshes.get(key);
                if (mesh != null) {
                    results.put(request, mesh);
                } else {
                    keys.put(request, key);
                    if (!missing.containsKey(key)) {
                        PendingUpload upload = new PendingUpload(request.getDataBuffer(), this.shared.nextAllocation++);
                        missing.put(key, upload);
                        uploads.add(upload);
                    }
                }
            });

            if (!uploads.isEmpty()) {
                if (this.allocator().upload(uploads.stream())) {
                    this.shared.onBufferChanged();
                }
                missing.forEach((key, upload) -> {
                    Mesh mesh = new Mesh(key, upload.getSegmentOwnerIndex(), upload.getResult());
                    this.shared.meshes.put(key, mesh);
                    this.shared.allocations.put(mesh.id, mesh);
                });
                keys.forEach((request, key) -> results.put(request, this.shared.meshes.get(key)));
            }
            return new UploadBatch(this, results);
        }

        public boolean isEmpty() {
            return this.leases == 0;
        }

        public void release() {
            SodiumSharedGeometry.this.attachments.remove(this.region);
            this.shared.attachments.remove(this);
            if (this.drawBatches != null) {
                this.drawBatches.clear();
                this.drawBatches = null;
                for (Attachment view : this.shared.attachments) {
                    if (view.drawBatches != null) {
                        view.drawBatches.forgetBorrowed();
                    }
                }
            }
            if (this.shared.attachments.isEmpty()) {
                this.shared.allocator.deleteSingleOwner();
                SodiumSharedGeometry.this.regions.remove(this.shared.key);
            }
        }
    }

    public static final class UploadBatch {
        private final Attachment view;
        private final Map<PendingUpload, Mesh> results;

        private UploadBatch(Attachment view, Map<PendingUpload, Mesh> results) {
            this.view = view;
            this.results = results;
        }

        public BufferSegment lease(PendingUpload upload) {
            Mesh mesh = this.results.remove(upload);
            if (mesh == null) {
                throw new IllegalStateException("Missing Sodium vertex upload");
            }
            Lease lease = new Lease(this.view, mesh);
            mesh.leases.add(lease);
            this.view.leases++;
            return lease;
        }
    }

    private static final class Mesh {
        private final MeshKey key;
        private final int id;
        private final BufferSegment segment;
        private final List<Lease> leases = new ArrayList<>(2);

        private Mesh(MeshKey key, int id, BufferSegment segment) {
            this.key = key;
            this.id = id;
            this.segment = segment;
        }
    }

    // Sodium's view-local storage reads the current offset and releases its own reference.
    private static final class Lease extends BufferSegment {
        private final Attachment view;
        private final Mesh mesh;

        private Lease(Attachment view, Mesh mesh) {
            super(view.allocator().getBackingArena(), view.allocator(), mesh.id, 0L, 0L);
            this.view = view;
            this.mesh = mesh;
        }

        @Override
        public long getOffset() {
            return this.mesh.segment.getOffset();
        }

        @Override
        public long getLength() {
            return this.mesh.segment.getLength();
        }

        @Override
        public void delete() {
            if (this.mesh.leases.remove(this)) {
                this.view.leases--;
                if (this.mesh.leases.isEmpty()) {
                    this.view.shared.free(this.mesh);
                }
            }
        }
    }
}
