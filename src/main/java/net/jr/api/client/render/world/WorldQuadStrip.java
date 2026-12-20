package net.jr.api.client.render.world;

import java.util.ArrayList;
import java.util.List;
import net.jr.api.client.render.world.WorldQuadRenderer.Quad;
import net.jr.api.client.render.world.WorldQuadRenderer.Vertex;
import net.minecraft.world.phys.Vec3;

/** A continuous strip through an ordered series of left and right edges. */
public final class WorldQuadStrip {
    private final List<Edge> edges;
    private final double[] distances;
    private final double length;

    public WorldQuadStrip(List<Edge> edges) {
        if (edges.size() < 2) {
            throw new IllegalArgumentException("A quad strip needs at least two edges");
        }

        this.edges = List.copyOf(edges);
        this.distances = new double[edges.size()];
        Vec3 previousCenter = this.edges.getFirst().center();
        for (int index = 1; index < this.edges.size(); index++) {
            Vec3 center = this.edges.get(index).center();
            this.distances[index] = this.distances[index - 1] + previousCenter.distanceTo(center);
            previousCenter = center;
        }
        this.length = this.distances[this.distances.length - 1];
        if (!(this.length > 0.0) || !Double.isFinite(this.length)) {
            throw new IllegalArgumentException("A quad strip needs a finite, positive length");
        }
    }

    /** Creates a straight profile that ends in an arc, with {@code length} measured along the starting axis. */
    public static List<ProfilePoint> curvedEnd(double length, double radius, double degrees, int segments) {
        if (!Double.isFinite(length) || !Double.isFinite(radius)
            || !(radius > 0.0) || !(degrees > 0.0 && degrees <= 90.0) || segments < 1) {
            throw new IllegalArgumentException("Invalid curve dimensions");
        }
        double angle = Math.toRadians(degrees);
        double bendStart = length - radius * Math.sin(angle);
        if (bendStart < 0.0) {
            throw new IllegalArgumentException("The arc must fit inside the projected length");
        }

        List<ProfilePoint> profile = new ArrayList<>(segments + 2);
        profile.add(new ProfilePoint(0.0, 0.0));
        if (bendStart > 0.0) {
            profile.add(new ProfilePoint(bendStart, 0.0));
        }
        for (int segment = 1; segment <= segments; segment++) {
            double turn = angle * segment / segments;
            double along = segment == segments ? length : bendStart + radius * Math.sin(turn);
            profile.add(new ProfilePoint(along, radius * (1.0 - Math.cos(turn))));
        }
        return List.copyOf(profile);
    }

    /** Appends the strip with one vertical UV repeat along its full length. */
    public void appendQuads(List<Quad> quads, float scroll) {
        double wrapAt = scroll - Math.floor(scroll);
        for (int index = 1; index < this.edges.size(); index++) {
            Edge first = this.edges.get(index - 1);
            Edge second = this.edges.get(index);
            double from = this.distances[index - 1] / this.length;
            double to = this.distances[index] / this.length;

            // Split only the segment crossed by the UV seam, keeping UVs within the texture.
            if (to <= wrapAt) {
                quads.add(quad(first, second, 1.0 + from - wrapAt, 1.0 + to - wrapAt));
            } else if (from >= wrapAt) {
                quads.add(quad(first, second, from - wrapAt, to - wrapAt));
            } else {
                double fraction = (wrapAt - from) / (to - from);
                Edge seam = new Edge(first.left().lerp(second.left(), fraction), first.right().lerp(second.right(), fraction));
                quads.add(quad(first, seam, 1.0 + from - wrapAt, 1.0));
                quads.add(quad(seam, second, 0.0, to - wrapAt));
            }
        }
    }

    private static Quad quad(Edge first, Edge second, double fromV, double toV) {
        return new Quad(new Vertex(first.left(), 0.0F, (float) fromV), new Vertex(second.left(), 0.0F, (float) toV),
            new Vertex(second.right(), 1.0F, (float) toV), new Vertex(first.right(), 1.0F, (float) fromV));
    }

    public record Edge(Vec3 left, Vec3 right) {
        private Vec3 center() {
            return this.left.lerp(this.right, 0.5);
        }
    }

    public record ProfilePoint(double along, double outward) {}
}
