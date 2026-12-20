package net.jr.client.runtime.render.pass;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import net.jr.client.render.pipeline.ModRenderPipelines;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.FeatureRenderer;
import net.minecraft.client.renderer.feature.FeatureRendererType;
import net.minecraft.client.renderer.feature.submit.SubmitNode;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

final class WorldQuadSurfaceRenderer implements FeatureRenderer<WorldQuadSurfaceRenderer.Submit> {
    static final FeatureRendererType<Submit> TYPE = FeatureRendererType.create("World quad surfaces");

    private static final Function<Identifier, RenderType> COLOR_TYPES = Util.memoize(texture -> RenderType.create(
        "java_reforged:world_quad_surface", RenderSetup.builder(ModRenderPipelines.WORLD_QUAD_SURFACE_COLOR)
            .withTexture("Sampler0", texture)
            .useLightmap()
            .useOverlay()
            .createRenderSetup()
    ));

    private final List<List<Draw>> groups = new ArrayList<>();

    @Override
    public void prepareGroup(FeatureFrameContext context, List<Submit> submits, boolean strictlyOrdered) {
        var buffer = context.stagedVertexBuffer();
        List<Draw> draws = new ArrayList<>(submits.size());
        for (Submit submit : submits) {
            var type = COLOR_TYPES.apply(submit.texture());
            var draw = buffer.appendDraw(type.format(), type.primitiveTopology(), null);
            submit.geometry().render(submit.pose(), buffer.getVertexBuilder(draw));

            var color = type.prepare();
            var depth = new PreparedRenderType(ModRenderPipelines.WORLD_QUAD_SURFACE_DEPTH, color.outputTarget(),
                color.dynamicTransforms(), color.scissorState(), color.textures());
            draws.add(new Draw(draw, depth, color));
        }
        this.groups.add(draws);
    }

    @Override
    public void executeGroup(FeatureFrameContext context, int groupIndex, List<Submit> submits, boolean strictlyOrdered) {
        var target = OutputTarget.MAIN_TARGET.getRenderTarget();
        var worldDepth = Objects.requireNonNull(target.getDepthTexture());
        var surfaceDepth = Objects.requireNonNull(RenderSystem.outputDepthTextureOverride).texture();
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        for (Draw draw : this.groups.get(groupIndex)) {
            var info = context.stagedVertexBuffer().getExecuteInfo(draw.geometry());
            if (info == null) {
                continue;
            }
            // Each mesh starts with the world's depth so other translucent meshes cannot occlude it.
            encoder.copyTextureToTexture(worldDepth, surfaceDepth, 0, 0, 0, 0, 0, target.width, target.height);
            draw.depth().drawFromBuffer(info);
            draw.color().drawFromBuffer(info);
        }
    }

    @Override
    public void finishExecute(FeatureFrameContext context) {
        this.groups.clear();
    }

    record Submit(PoseStack.Pose pose, Identifier texture, SubmitNodeCollector.CustomGeometryRenderer geometry) implements SubmitNode {
        @Override
        public FeatureRendererType<Submit> featureType() {
            return TYPE;
        }
    }

    private record Draw(StagedVertexBuffer.Draw geometry, PreparedRenderType depth, PreparedRenderType color) {}
}
