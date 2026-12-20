package net.jr.api.client.render.world;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.jr.api.client.resource.Asset;
import net.jr.client.runtime.render.pass.WorldQuadRenderPass;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

public final class WorldQuadRenderer {
    private WorldQuadRenderer() {}

    /** Submits four consecutive vertices in world coordinates to the viewport's world collector. */
    public static void quad(
        WorldRenderContext view, OrderedSubmitNodeCollector collector, Asset texture,
        Vertex first, Vertex second, Vertex third, Vertex fourth, int color, int packedLight
    ) {
        quad(view, collector, texture, first, second, third, fourth, color, packedLight, Transparency.BLENDED);
    }

    public static void quad(
        WorldRenderContext view, OrderedSubmitNodeCollector collector, Asset texture,
        Vertex first, Vertex second, Vertex third, Vertex fourth, int color, int packedLight, Transparency transparency
    ) {
        quads(view, collector, texture, List.of(new Quad(first, second, third, fourth)), color, packedLight, transparency);
    }

    /** Submits quads with the same texture and transparency in a single geometry submission. */
    public static void quads(
        WorldRenderContext view, OrderedSubmitNodeCollector collector, Asset texture,
        List<Quad> quads, int color, int packedLight, Transparency transparency
    ) {
        List<Quad> faces = quads.stream().filter(quad -> quad.normal != null).toList();
        if (faces.isEmpty()) {
            return;
        }

        Vec3 cameraPosition = view.camera().position();
        SubmitNodeCollector.CustomGeometryRenderer geometry = (pose, buffer) -> {
            for (Quad face : faces) {
                emit(pose, buffer, face.first, cameraPosition, face.normal, color, packedLight);
                emit(pose, buffer, face.second, cameraPosition, face.normal, color, packedLight);
                emit(pose, buffer, face.third, cameraPosition, face.normal, color, packedLight);
                emit(pose, buffer, face.fourth, cameraPosition, face.normal, color, packedLight);
            }
        };
        PoseStack pose = new PoseStack();
        switch (transparency) {
            case BLENDED -> WorldQuadRenderPass.submit(collector, pose, texture.res(), geometry);
            case DEPTH_WRITE -> collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(texture.res(), false), geometry);
            case SURFACE_ONLY -> WorldQuadRenderPass.submitSurface(collector, pose, texture.res(), geometry);
        }
    }

    /** Submits a centered quad facing this viewport's camera. Width and height are in blocks. */
    public static void billboard(
        WorldRenderContext view, OrderedSubmitNodeCollector collector, Asset texture,
        Vec3 center, float width, float height, int color, int packedLight
    ) {
        billboard(view, collector, texture, center, width, height, color, packedLight, Transparency.BLENDED);
    }

    public static void billboard(
        WorldRenderContext view, OrderedSubmitNodeCollector collector, Asset texture,
        Vec3 center, float width, float height, int color, int packedLight, Transparency transparency
    ) {
        var rotation = view.camera().rotation();
        Vector3f rightVector = new Vector3f(width * 0.5F, 0.0F, 0.0F).rotate(rotation);
        Vector3f upVector = new Vector3f(0.0F, height * 0.5F, 0.0F).rotate(rotation);
        Vec3 right = new Vec3(rightVector.x, rightVector.y, rightVector.z);
        Vec3 up = new Vec3(upVector.x, upVector.y, upVector.z);
        Vec3 top = center.add(up);
        Vec3 bottom = center.subtract(up);

        quad(view, collector, texture,
            new Vertex(top.subtract(right), 0.0F, 0.0F),
            new Vertex(bottom.subtract(right), 0.0F, 1.0F),
            new Vertex(bottom.add(right), 1.0F, 1.0F),
            new Vertex(top.add(right), 1.0F, 0.0F),
            color, packedLight, transparency);
    }

    private static void emit(
        PoseStack.Pose pose, VertexConsumer buffer, Vertex vertex, Vec3 cameraPosition, Vec3 normal,
        int color, int packedLight
    ) {
        Vec3 position = vertex.position();
        buffer.addVertex(pose,
                (float) (position.x - cameraPosition.x),
                (float) (position.y - cameraPosition.y),
                (float) (position.z - cameraPosition.z))
            .setColor(color)
            .setUv(vertex.u(), vertex.v())
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(packedLight)
            .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }

    public enum Transparency {
        /** Blends after the world effects and tests the depth buffer without writing to it. */
        BLENDED,
        /** Uses Minecraft's translucent entity render type, including depth writes. */
        DEPTH_WRITE,
        /** Blends the nearest nonzero-alpha surface per pixel of each submitted mesh. */
        SURFACE_ONLY
    }

    public record Vertex(Vec3 position, float u, float v) {}

    public static final class Quad {
        private final Vertex first;
        private final Vertex second;
        private final Vertex third;
        private final Vertex fourth;
        private final @Nullable Vec3 normal;

        public Quad(Vertex first, Vertex second, Vertex third, Vertex fourth) {
            this.first = first;
            this.second = second;
            this.third = third;
            this.fourth = fourth;
            Vec3 cross = second.position().subtract(first.position()).cross(fourth.position().subtract(first.position()));
            double area = cross.length();
            this.normal = area > 0.0 && Double.isFinite(area) ? cross.scale(1.0 / area) : null;
        }
    }
}
