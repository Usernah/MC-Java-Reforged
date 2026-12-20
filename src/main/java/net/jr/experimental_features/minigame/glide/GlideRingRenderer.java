package net.jr.experimental_features.minigame.glide;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.WeakHashMap;
import net.jr.Java_reforged;
import net.jr.api.client.render.world.WorldQuadRenderer;
import net.jr.api.client.render.world.WorldQuadRenderer.Quad;
import net.jr.api.client.render.world.WorldQuadRenderer.Vertex;
import net.jr.api.client.render.world.WorldRenderContexts;
import net.jr.api.client.resource.Asset;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.context.ContextKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

@EventBusSubscriber(modid = Java_reforged.MODID, value = Dist.CLIENT)
public final class GlideRingRenderer {
    private static final Asset TEXTURE = Asset.MOD("textures/experimental/minigame/ring.png");
    private static final ContextKey<List<DrawRing>> STATE = new ContextKey<>(Asset.MOD("glide/rings").res());
    private static final int UNUSED = 0xFF29C9C6;
    private static final int VALID = 0xFF43DE51;
    private static final int INVALID = 0xFFEB4040;
    private static final int VALIDATED = 0xFFFFFFFF;
    private static final int INTERRUPTED = 0xFF858585;
    private static final double FACE_SCALE = 1.0;
    private static final int[][] PIXEL_NEIGHBORS = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};

    private static List<Face> mesh = List.of();
    private static final Map<GlideRing, List<Quad>> GEOMETRY = new WeakHashMap<>();

    private GlideRingRenderer() {}

    @SubscribeEvent
    public static void registerReloadListener(AddClientReloadListenersEvent event) {
        Asset.MOD("glide/ring_mesh").registerReloadListener(event, new SimplePreparableReloadListener<List<Face>>() {
            @Override
            protected List<Face> prepare(ResourceManager resources, ProfilerFiller profiler) {
                var resource = TEXTURE.find(resources);
                if (resource.isEmpty()) {
                    return List.of();
                }
                try (var input = resource.get().open(); var image = NativeImage.read(input)) {
                    return meshFromTexture(image);
                } catch (IOException exception) {
                    Java_reforged.LOGGER.warn("Could not load the Glide ring texture", exception);
                    return List.of();
                }
            }

            @Override
            protected void apply(List<Face> loaded, ResourceManager resources, ProfilerFiller profiler) {
                mesh = loaded;
                GEOMETRY.clear();
            }
        });
    }

    @SubscribeEvent
    public static void extract(ExtractLevelRenderStateEvent event) {
        var session = GlideEditor.sessionFor(event.getLevel());
        var view = WorldRenderContexts.currentOrNull();
        if (view == null) {
            return;
        }
        var race = GlideRaceClient.state(view.player());
        var map = race == null ? session == null ? null : session.map() : GlideRaceClient.map(event.getLevel());
        if (map == null) {
            return;
        }
        boolean editing = race == null && session.tab() == GlideEditor.Tab.COURSE;

        List<DrawRing> visible = new ArrayList<>();
        try (var ignored = event.getLevelExtractor().collectPerFrameMainThreadGizmos()) {
            for (GlideRing ring : map.rings()) {
                double size = ring.type().diameter() + ring.type().depth();
                if (!event.getFrustum().isVisible(AABB.ofSize(ring.position(), size, size, size))) {
                    continue;
                }
                int color = UNUSED;
                if (race != null) {
                    var state = race.snapshot();
                    if (state.validated().contains(ring.id())) {
                        color = VALIDATED;
                    } else if (state.targets().contains(ring.id())) {
                        Vec3 approach = ring.position().subtract(view.player().position()).normalize();
                        double dot = Math.clamp(approach.dot(ring.orientation().normal()), -1, 1);
                        color = ARGB.srgbLerp((float) (Math.acos(dot) / Math.PI), VALID, INVALID);
                    }
                } else if (editing) {
                    String label = session.courseLabels().get(ring.id());
                    boolean selected = ring.id().equals(session.courseOrigin());
                    boolean interrupted = label == null && map.course().links().stream()
                        .anyMatch(link -> ring.id().equals(link.from()) || ring.id().equals(link.to()));
                    color = selected ? VALID : interrupted ? INTERRUPTED : UNUSED;
                    if (label != null || selected) {
                        Gizmos.billboardText(label == null ? "0" : label, ring.position(),
                            new TextGizmo.Style(0xFFFFFFFF, 0.65F, OptionalDouble.empty()));
                    }
                }
                if (!mesh.isEmpty()) {
                    visible.add(new DrawRing(GEOMETRY.computeIfAbsent(ring, GlideRingRenderer::worldGeometry), color));
                }
            }

            if (race == null && view.player().isCreative() && session.tab() == GlideEditor.Tab.RINGS) {
                GlideRing selected = session.selectedRing();
                if (selected != null) {
                    Vec3 center = selected.position();
                    Gizmos.arrow(center, center.add(selected.orientation().normal().scale(2)), UNUSED);
                }
            }
            map.finish().ifPresent(finish -> {
                var box = finish.hitbox();
                if (event.getFrustum().isVisible(box)) {
                    boolean ready = race != null && race.snapshot().targets().isEmpty() && !race.snapshot().validated().isEmpty();
                    Gizmos.cuboid(box, GizmoStyle.stroke(ready ? VALID : race == null ? UNUSED : INTERRUPTED));
                    Gizmos.billboardText("META", finish.position(),
                        new TextGizmo.Style(0xFFFFFFFF, 0.65F, OptionalDouble.empty()));
                }
            });
        }
        if (!visible.isEmpty()) {
            event.getRenderState().setRenderData(STATE, List.copyOf(visible));
        }
    }

    @SubscribeEvent
    public static void submit(SubmitCustomGeometryEvent event) {
        var rings = event.getLevelRenderState().getRenderData(STATE);
        var view = WorldRenderContexts.currentOrNull();
        if (rings == null || view == null) {
            return;
        }
        for (DrawRing ring : rings) {
            WorldQuadRenderer.quads(view, event.getSubmitNodeCollector(), TEXTURE, ring.quads(), ring.color(),
                LightCoordsUtil.FULL_BRIGHT, WorldQuadRenderer.Transparency.SURFACE_ONLY);
        }
    }

    private static List<Quad> worldGeometry(GlideRing ring) {
        Vec3 normal = ring.orientation().normal();
        Vec3 right = ring.orientation().right();
        Vec3 up = normal.cross(right).normalize();
        double diameter = ring.type().diameter();
        Vec3 widthAxis = right.scale(diameter);
        Vec3 heightAxis = up.scale(diameter);
        Vec3 depthAxis = normal.scale(ring.type().depth());
        Vec3 center = ring.position();
        return mesh.stream().map(face -> new Quad(
            transform(face.a(), center, widthAxis, heightAxis, depthAxis),
            transform(face.b(), center, widthAxis, heightAxis, depthAxis),
            transform(face.c(), center, widthAxis, heightAxis, depthAxis),
            transform(face.d(), center, widthAxis, heightAxis, depthAxis))).toList();
    }

    private static Vertex transform(Vertex vertex, Vec3 center, Vec3 width, Vec3 height, Vec3 depth) {
        Vec3 local = vertex.position();
        Vec3 position = center.add(width.scale(local.x)).add(height.scale(local.y)).add(depth.scale(local.z));
        return new Vertex(position, vertex.u(), vertex.v());
    }

    private static List<Face> meshFromTexture(NativeImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        boolean[][] filled = new boolean[height][width];
        boolean hasPixels = false;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                filled[y][x] = (image.getPixel(x, y) >>> 24) != 0;
                hasPixels |= filled[y][x];
            }
        }
        if (!hasPixels) {
            return List.of();
        }

        boolean[][] exterior = exteriorPixels(filled, width, height);
        List<Face> faces = new ArrayList<>();
        for (int y = 0; y < height; y++) {
            addCaps(faces, filled[y], y, height);
            for (int x = 0; x < width; x++) {
                if (!filled[y][x]) {
                    continue;
                }
                float sampleU = (x + 0.5F) / width;
                float sampleV = (y + 0.5F) / height;
                for (int side = 0; side < PIXEL_NEIGHBORS.length; side++) {
                    int neighborX = x + PIXEL_NEIGHBORS[side][0];
                    int neighborY = y + PIXEL_NEIGHBORS[side][1];
                    boolean inBounds = inside(neighborX, neighborY, width, height);
                    if (inBounds && filled[neighborY][neighborX]) {
                        continue;
                    }
                    int startX = x + (side == 1 || side == 2 ? 1 : 0);
                    int startY = y + (side >= 2 ? 1 : 0);
                    int endX = startX + PIXEL_NEIGHBORS[(side + 1) % PIXEL_NEIGHBORS.length][0];
                    int endY = startY + PIXEL_NEIGHBORS[(side + 1) % PIXEL_NEIGHBORS.length][1];
                    double ridgeScale = 1.0;
                    addBevel(faces, (double) startX / width, (double) startY / height,
                        (double) endX / width, (double) endY / height, sampleU, sampleV, ridgeScale);
                }
            }
        }
        return List.copyOf(faces);
    }

    private static void addCaps(List<Face> faces, boolean[] row, int y, int height) {
        double top = (double) y / height;
        double bottom = (double) (y + 1) / height;
        int start = 0;
        while (start < row.length) {
            if (!row[start]) {
                start++;
                continue;
            }
            int end = start + 1;
            while (end < row.length && row[end]) {
                end++;
            }

            double left = (double) start / row.length;
            double right = (double) end / row.length;
            faces.add(cap(left, top, right, bottom, 0.5));
            faces.add(cap(left, top, right, bottom, -0.5));
            start = end;
        }
    }

    private static Face cap(double left, double top, double right, double bottom, double depth) {
        Vertex topLeft = vertex(left, top, depth, FACE_SCALE, (float) left, (float) top);
        Vertex bottomLeft = vertex(left, bottom, depth, FACE_SCALE, (float) left, (float) bottom);
        Vertex bottomRight = vertex(right, bottom, depth, FACE_SCALE, (float) right, (float) bottom);
        Vertex topRight = vertex(right, top, depth, FACE_SCALE, (float) right, (float) top);
        return depth > 0 ? new Face(topLeft, bottomLeft, bottomRight, topRight)
            : new Face(topRight, bottomRight, bottomLeft, topLeft);
    }

    private static void addBevel(
        List<Face> faces, double startX, double startY, double endX, double endY,
        float u, float v, double ridgeScale
    ) {
        // The front and back bevels meet halfway through the one-block depth.
        Vertex ridgeStart = vertex(startX, startY, 0, ridgeScale, u, v);
        Vertex ridgeEnd = vertex(endX, endY, 0, ridgeScale, u, v);
        faces.add(new Face(vertex(startX, startY, 0.5, FACE_SCALE, u, v),
            vertex(endX, endY, 0.5, FACE_SCALE, u, v), ridgeEnd, ridgeStart));
        faces.add(new Face(ridgeStart, ridgeEnd, vertex(endX, endY, -0.5, FACE_SCALE, u, v),
            vertex(startX, startY, -0.5, FACE_SCALE, u, v)));
    }

    private static Vertex vertex(double x, double y, double depth, double scale, float u, float v) {
        return new Vertex(new Vec3((x - 0.5) * scale, (0.5 - y) * scale, depth), u, v);
    }

    private static boolean[][] exteriorPixels(boolean[][] filled, int width, int height) {
        boolean[][] exterior = new boolean[height][width];
        var queue = new ArrayDeque<Integer>();
        for (int y = 0; y < height; y++) {
            enqueueExterior(0, y, width, filled, exterior, queue);
            enqueueExterior(width - 1, y, width, filled, exterior, queue);
        }
        for (int x = 0; x < width; x++) {
            enqueueExterior(x, 0, width, filled, exterior, queue);
            enqueueExterior(x, height - 1, width, filled, exterior, queue);
        }
        while (!queue.isEmpty()) {
            int pixel = queue.removeFirst();
            for (int[] direction : PIXEL_NEIGHBORS) {
                int x = pixel % width + direction[0];
                int y = pixel / width + direction[1];
                if (inside(x, y, width, height)) {
                    enqueueExterior(x, y, width, filled, exterior, queue);
                }
            }
        }
        return exterior;
    }

    private static void enqueueExterior(int x, int y, int width, boolean[][] filled, boolean[][] exterior, ArrayDeque<Integer> queue) {
        if (!filled[y][x] && !exterior[y][x]) {
            exterior[y][x] = true;
            queue.addLast(y * width + x);
        }
    }

    private static boolean inside(int x, int y, int width, int height) {
        return x >= 0 && y >= 0 && x < width && y < height;
    }

    private record Face(Vertex a, Vertex b, Vertex c, Vertex d) {}

    private record DrawRing(List<Quad> quads, int color) {}
}
