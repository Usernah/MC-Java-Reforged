package net.jr.experimental_features.minigame.client;

import java.util.ArrayList;
import java.util.List;
import net.jr.Java_reforged;
import net.jr.api.client.local.Client;
import net.jr.api.client.render.world.WorldQuadRenderer;
import net.jr.api.client.render.world.WorldQuadRenderer.Quad;
import net.jr.api.client.render.world.WorldQuadRenderer.Transparency;
import net.jr.api.client.render.world.WorldQuadStrip;
import net.jr.api.client.render.world.WorldQuadStrip.Edge;
import net.jr.api.client.render.world.WorldRenderContext;
import net.jr.api.client.render.world.WorldRenderContexts;
import net.jr.api.client.resource.Asset;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.jetbrains.annotations.Nullable;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

@EventBusSubscriber(modid = Java_reforged.MODID, value = Dist.CLIENT)
public final class WorldQuadTest {
    private static final Asset BOOSTER = Asset.MOD("textures/experimental/minigame/booster.png");
    private static final Asset SMALL_THERMAL = Asset.MOD("textures/experimental/minigame/small_thermal.png");
    private static final ContextKey<Geometry> GEOMETRY = new ContextKey<>(Asset.MOD("world_quad_test").res());
    private static final double HALF_WIDTH = 1.5;
    private static final double HEIGHT = 6.0;
    private static final int SCROLL_TICKS = 40;
    private static final List<WorldQuadStrip.ProfilePoint> PROFILE = WorldQuadStrip.curvedEnd(HEIGHT, 2.5, 35.0, 6);

    private static @Nullable Placement placement;

    private WorldQuadTest() {}

    @SubscribeEvent
    public static void registerCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(literal("jrquad")
            .executes(context -> place(context.getSource(), null))
            .then(argument("position", Vec3Argument.vec3(false))
                .executes(context -> place(context.getSource(), Vec3Argument.getVec3(context, "position"))))
            .then(literal("clear").executes(context -> {
                placement = null;
                context.getSource().sendSuccess(() -> Component.literal("Prueba de quads retirada."), false);
                return 1;
            })));
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        if (placement != null && placement.connection() == event.getConnection()) {
            placement = null;
        }
    }

    @SubscribeEvent
    public static void extract(ExtractLevelRenderStateEvent event) {
        Placement current = placement;
        if (current == null || !event.getLevel().dimension().equals(current.dimension())) {
            return;
        }

        float ticks = Math.floorMod(event.getRenderState().gameTime, SCROLL_TICKS)
            + event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        event.getRenderState().setRenderData(GEOMETRY,
            new Geometry(current.center(), current.sides(), (ticks % SCROLL_TICKS) / SCROLL_TICKS));
    }

    @SubscribeEvent
    public static void submit(SubmitCustomGeometryEvent event) {
        Geometry geometry = event.getLevelRenderState().getRenderData(GEOMETRY);
        WorldRenderContext view = WorldRenderContexts.currentOrNull();
        if (geometry == null || view == null) {
            return;
        }

        OrderedSubmitNodeCollector collector = event.getSubmitNodeCollector();
        List<Quad> quads = new ArrayList<>();
        for (WorldQuadStrip side : geometry.sides()) {
            side.appendQuads(quads, geometry.offset());
        }
        WorldQuadRenderer.quads(view, collector, BOOSTER, quads, 0xFFffc90b, LightCoordsUtil.FULL_BRIGHT, Transparency.BLENDED);

        WorldQuadRenderer.billboard(view, collector, SMALL_THERMAL, geometry.center().add(3, 2, 0),
            1.5F, 3.0F, 0xFFffc90b, LightCoordsUtil.FULL_BRIGHT);
    }

    private static int place(CommandSourceStack source, @Nullable Vec3 position) {
        LocalPlayer primary = Client.get(0).player();
        if (!(source.getEntity() instanceof LocalPlayer player) || primary == null) {
            return 0;
        }

        Vec3 center = position == null ? aimedPosition(player) : position;
        placement = new Placement(primary.connection.getConnection(), player.level().dimension(), center, createSides(center));
        source.sendSuccess(() -> Component.literal("Prueba de quads colocada en " + center), false);
        return 1;
    }

    private static Vec3 aimedPosition(LocalPlayer player) {
        if (player.pick(24.0, 1.0F, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            return Vec3.atBottomCenterOf(hit.getBlockPos().relative(hit.getDirection()));
        }
        return player.position().add(Vec3.directionFromRotation(0.0F, player.getYRot()).scale(8.0));
    }

    private static List<WorldQuadStrip> createSides(Vec3 center) {
        List<List<Vec3>> crossSections = PROFILE.stream().map(point -> {
            double width = HALF_WIDTH + point.outward();
            double height = HEIGHT - point.along();
            return List.of(center.add(-width, height, -width), center.add(-width, height, width),
                center.add(width, height, width), center.add(width, height, -width));
        }).toList();

        List<WorldQuadStrip> sides = new ArrayList<>(4);
        for (int side = 0; side < 4; side++) {
            int next = (side + 1) % 4;
            List<Edge> edges = new ArrayList<>(crossSections.size());
            for (List<Vec3> corners : crossSections) {
                edges.add(new Edge(corners.get(side), corners.get(next)));
            }
            sides.add(new WorldQuadStrip(edges));
        }
        return List.copyOf(sides);
    }

    private record Placement(Connection connection, ResourceKey<Level> dimension, Vec3 center, List<WorldQuadStrip> sides) {}

    private record Geometry(Vec3 center, List<WorldQuadStrip> sides, float offset) {}
}
