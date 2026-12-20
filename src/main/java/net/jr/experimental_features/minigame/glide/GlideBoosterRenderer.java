package net.jr.experimental_features.minigame.glide;

import java.util.ArrayList;
import java.util.List;
import net.jr.Java_reforged;
import net.jr.api.client.render.world.WorldQuadRenderer;
import net.jr.api.client.render.world.WorldQuadRenderer.Quad;
import net.jr.api.client.render.world.WorldQuadStrip;
import net.jr.api.client.render.world.WorldQuadStrip.Edge;
import net.jr.api.client.render.world.WorldRenderContexts;
import net.jr.api.client.resource.Asset;
import net.jr.experimental_features.minigame.glide.GlideMapData.Booster;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

@EventBusSubscriber(modid = Java_reforged.MODID, value = Dist.CLIENT)
public final class GlideBoosterRenderer {
    private static final Asset TEXTURE = Asset.MOD("textures/experimental/minigame/booster.png");
    private static final ContextKey<RenderState> STATE = new ContextKey<>(Asset.MOD("glide/boosters").res());
    private static final int SCROLL_TICKS = 40;
    private static final int GOLD = 0xFFFFC90B;
    private static final int SELECTED = 0xFF67E8FF;
    private static final double ENTRANCE_ANGLE = 45.0;
    private static final double ENTRANCE_FLARE = 1.0;
    private static final double ENTRANCE_RADIUS = ENTRANCE_FLARE / (1.0 - Math.cos(Math.toRadians(ENTRANCE_ANGLE)));

    private GlideBoosterRenderer() {}

    static Preview createPreview(Booster booster) {
        AABB hitbox = booster.hitbox();
        Vec3 pivot = Vec3.atCenterOf(booster.position());
        Vec3 heading = booster.heading();
        Vec3 right = new Vec3(heading.z, 0, -heading.x);
        double halfLength = booster.type().length() * 0.5;
        double halfWidth = booster.type().width() * 0.5;
        double halfHeight = booster.type().height() * 0.5;

        List<List<Vec3>> sections = new ArrayList<>();
        for (var point : WorldQuadStrip.curvedEnd(booster.type().length(), ENTRANCE_RADIUS, ENTRANCE_ANGLE, 6)) {
            Vec3 center = pivot.add(heading.scale(halfLength - point.along()));
            Vec3 lateral = right.scale(halfWidth + point.outward());
            Vec3 vertical = new Vec3(0, halfHeight + point.outward(), 0);
            sections.add(List.of(center.subtract(lateral).subtract(vertical), center.subtract(lateral).add(vertical),
                center.add(lateral).add(vertical), center.add(lateral).subtract(vertical)));
        }

        List<WorldQuadStrip> sides = new ArrayList<>(4);
        for (int side = 0; side < 4; side++) {
            List<Edge> edges = new ArrayList<>(sections.size());
            for (List<Vec3> corners : sections) {
                edges.add(new Edge(corners.get(side), corners.get((side + 1) % 4)));
            }
            sides.add(new WorldQuadStrip(edges));
        }
        AABB visualBounds = hitbox.move(pivot.subtract(booster.center())).inflate(ENTRANCE_FLARE);
        return new Preview(booster, hitbox, visualBounds, List.copyOf(sides));
    }

    @SubscribeEvent
    public static void extract(ExtractLevelRenderStateEvent event) {
        GlideEditor.Session session = GlideEditor.sessionFor(event.getLevel());
        var view = WorldRenderContexts.currentOrNull();
        boolean racing = view != null && GlideRaceClient.activeFor(view.player());
        var map = racing ? GlideRaceClient.map(event.getLevel()) : session == null ? null : session.map();
        if (map == null) {
            return;
        }
        var previews = racing ? GlideRaceClient.previews() : session.previews();

        var visible = new ArrayList<Preview>();
        boolean creative = view != null && view.player().isCreative();
        boolean hitboxes = Minecraft.getInstance().debugEntries.isCurrentlyEnabled(DebugScreenEntries.ENTITY_HITBOXES);
        try (var ignored = event.getLevelExtractor().collectPerFrameMainThreadGizmos()) {
            var start = map.start();
            Vec3 startPosition = start.position().add(0, 0.12, 0);
            if (!racing && event.getFrustum().isVisible(AABB.ofSize(startPosition, 5, 5, 5))) {
                Gizmos.point(startPosition, SELECTED, 5.0F);
                Gizmos.arrow(startPosition, startPosition.add(Vec3.directionFromRotation(start.pitch(), start.yaw()).scale(2)), SELECTED);
            }
            for (int index = 0; index < previews.size(); index++) {
                Preview preview = previews.get(index);
                if (!event.getFrustum().isVisible(preview.visualBounds())) {
                    continue;
                }
                visible.add(preview);
                boolean selected = !racing && session.tab() == GlideEditor.Tab.BOOSTERS && index == session.selectedIndex();
                boolean showDirection = creative && (selected || hitboxes);
                if (showDirection || hitboxes) {
                    int color = selected ? SELECTED : GOLD;
                    if (showDirection) {
                        Vec3 center = preview.visualBounds().getCenter();
                        Gizmos.arrow(center, center.add(preview.booster().heading().scale(2)), color);
                    }
                    if (hitboxes) {
                        Gizmos.cuboid(preview.hitbox(), GizmoStyle.stroke(color));
                    }
                }
            }
        }

        if (!visible.isEmpty()) {
            float ticks = Math.floorMod(event.getRenderState().gameTime, SCROLL_TICKS)
                + event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            event.getRenderState().setRenderData(STATE, new RenderState(List.copyOf(visible), -ticks / SCROLL_TICKS));
        }
    }

    @SubscribeEvent
    public static void submit(SubmitCustomGeometryEvent event) {
        RenderState state = event.getLevelRenderState().getRenderData(STATE);
        var view = WorldRenderContexts.currentOrNull();
        if (state == null || view == null) {
            return;
        }

        List<Quad> quads = new ArrayList<>();
        for (Preview preview : state.boosters()) {
            for (WorldQuadStrip side : preview.sides()) {
                side.appendQuads(quads, state.scroll());
            }
        }
        WorldQuadRenderer.quads(view, event.getSubmitNodeCollector(), TEXTURE, quads, GOLD, LightCoordsUtil.FULL_BRIGHT,
            WorldQuadRenderer.Transparency.BLENDED);
    }

    record Preview(Booster booster, AABB hitbox, AABB visualBounds, List<WorldQuadStrip> sides) {}

    private record RenderState(List<Preview> boosters, float scroll) {}
}
