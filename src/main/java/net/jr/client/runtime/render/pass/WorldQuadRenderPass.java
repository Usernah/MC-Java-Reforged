package net.jr.client.runtime.render.pass;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.framegraph.FramePass;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.ResourceDescriptor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import net.jr.client.render.pipeline.ModRenderPipelines;
import net.jr.mixin.accessors.PreparedFeatureFrameAccessor;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.feature.phase.SimpleFeatureRenderPhase;
import net.minecraft.client.renderer.feature.submit.SubmitNode;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.neoforged.neoforge.client.event.RegisterFeatureRenderersEvent;
import net.neoforged.neoforge.client.submit.RenderPhaseKey;

public final class WorldQuadRenderPass {
    private static final RenderPhaseKey<SubmitNode> PHASE = new RenderPhaseKey<>(
        collection -> ((PhaseAccess) collection).javaReforged$worldQuadPhase()
    );
    private static final RenderPhaseKey<SubmitNode> SURFACE_PHASE = new RenderPhaseKey<>(
        collection -> ((PhaseAccess) collection).javaReforged$worldQuadSurfacePhase()
    );
    private static final Function<Identifier, RenderType> TYPES = Util.memoize(texture -> RenderType.create(
        "java_reforged:world_quad_translucent", RenderSetup.builder(ModRenderPipelines.WORLD_QUAD_TRANSLUCENT)
            .withTexture("Sampler0", texture)
            .useLightmap()
            .useOverlay()
            .sortOnUpload()
            .createRenderSetup()
    ));

    private WorldQuadRenderPass() {}

    public static void submit(
        OrderedSubmitNodeCollector collector, PoseStack pose, Identifier texture,
        SubmitNodeCollector.CustomGeometryRenderer geometry
    ) {
        collector.submitSpecial(PHASE, new CustomFeatureRenderer.Submit(pose.last().copy(), TYPES.apply(texture), geometry));
    }

    public static void submitSurface(
        OrderedSubmitNodeCollector collector, PoseStack pose, Identifier texture,
        SubmitNodeCollector.CustomGeometryRenderer geometry
    ) {
        collector.submitSpecial(SURFACE_PHASE, new WorldQuadSurfaceRenderer.Submit(pose.last().copy(), texture, geometry));
    }

    public static void registerSurfaceRenderer(RegisterFeatureRenderersEvent event) {
        event.register(WorldQuadSurfaceRenderer.TYPE, new WorldQuadSurfaceRenderer());
    }

    public static void addToFrame(
        FrameGraphBuilder frame, LevelTargetBundle targets, GpuBufferSlice fog,
        FeatureRenderDispatcher.PreparedFrame preparedFrame, SubmitNodeStorage storage
    ) {
        PreparedFeatureFrameAccessor accessor = (PreparedFeatureFrameAccessor) preparedFrame;
        var preparedPhases = accessor.javaReforged$getGroupsByPhase();
        List<SimpleFeatureRenderPhase> blended = new ArrayList<>();
        List<SimpleFeatureRenderPhase> surfaces = new ArrayList<>();
        for (var collection : storage.getSubmitsPerOrder().values()) {
            var phases = (PhaseAccess) collection;
            if (preparedPhases.containsKey(phases.javaReforged$worldQuadPhase())) {
                blended.add(phases.javaReforged$worldQuadPhase());
            }
            if (preparedPhases.containsKey(phases.javaReforged$worldQuadSurfacePhase())) {
                surfaces.add(phases.javaReforged$worldQuadSurfacePhase());
            }
        }
        if (!blended.isEmpty()) {
            FramePass pass = frame.addPass("java_reforged:world_quads");
            targets.main = pass.readsAndWrites(targets.main);
            pass.executes(() -> executePhases(accessor, fog, blended));
        }
        if (!surfaces.isEmpty()) {
            addSurfacePass(frame, targets, fog, accessor, surfaces);
        }
    }

    private static void addSurfacePass(
        FrameGraphBuilder frame, LevelTargetBundle targets, GpuBufferSlice fog,
        PreparedFeatureFrameAccessor accessor, List<SimpleFeatureRenderPhase> phases
    ) {
        FramePass pass = frame.addPass("java_reforged:world_quad_surfaces");
        targets.main = pass.readsAndWrites(targets.main);
        RenderTarget mainTarget = targets.main.get();
        GpuTexture worldDepth = Objects.requireNonNull(mainTarget.getDepthTexture());
        var surfaceDepth = pass.createsInternal("java_reforged:world_quad_surface_depth",
            new SurfaceDepthDescriptor(mainTarget.width, mainTarget.height, worldDepth.getFormat()));

        pass.executes(() -> {
            GpuTextureView previousColor = RenderSystem.outputColorTextureOverride;
            GpuTextureView previousDepth = RenderSystem.outputDepthTextureOverride;
            RenderSystem.outputColorTextureOverride = mainTarget.getColorTextureView();
            RenderSystem.outputDepthTextureOverride = surfaceDepth.get();
            try {
                executePhases(accessor, fog, phases);
            } finally {
                RenderSystem.outputColorTextureOverride = previousColor;
                RenderSystem.outputDepthTextureOverride = previousDepth;
            }
        });
    }

    private static void executePhases(
        PreparedFeatureFrameAccessor accessor, GpuBufferSlice fog, List<SimpleFeatureRenderPhase> phases
    ) {
        RenderSystem.setShaderFog(fog);
        var context = accessor.javaReforged$getContext();
        for (SimpleFeatureRenderPhase phase : phases) {
            accessor.javaReforged$executePhase(phase, context);
        }
    }

    private record SurfaceDepthDescriptor(int width, int height, GpuFormat format) implements ResourceDescriptor<GpuTextureView> {
        @Override
        public GpuTextureView allocate() {
            var device = RenderSystem.getDevice();
            var texture = device.createTexture(() -> "World quad surface depth",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_RENDER_ATTACHMENT, this.format, this.width, this.height, 1, 1);
            try {
                return device.createTextureView(texture);
            } catch (RuntimeException | Error exception) {
                texture.close();
                throw exception;
            }
        }

        @Override
        public void free(GpuTextureView view) {
            GpuTexture texture = view.texture();
            view.close();
            texture.close();
        }
    }

    public interface PhaseAccess {
        SimpleFeatureRenderPhase javaReforged$worldQuadPhase();

        SimpleFeatureRenderPhase javaReforged$worldQuadSurfacePhase();
    }
}
