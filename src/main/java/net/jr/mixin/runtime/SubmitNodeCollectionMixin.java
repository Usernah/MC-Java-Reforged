package net.jr.mixin.runtime;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.ArrayList;
import java.util.List;
import net.jr.client.runtime.render.pass.WorldQuadRenderPass;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.feature.phase.FeatureRenderPhase;
import net.minecraft.client.renderer.feature.phase.SimpleFeatureRenderPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SubmitNodeCollection.class)
public abstract class SubmitNodeCollectionMixin implements WorldQuadRenderPass.PhaseAccess {
    @Unique
    private final SimpleFeatureRenderPhase javaReforged$worldQuadPhase = new SimpleFeatureRenderPhase();
    @Unique
    private final SimpleFeatureRenderPhase javaReforged$worldQuadSurfacePhase = new SimpleFeatureRenderPhase();

    @Override
    public SimpleFeatureRenderPhase javaReforged$worldQuadPhase() {
        return this.javaReforged$worldQuadPhase;
    }

    @Override
    public SimpleFeatureRenderPhase javaReforged$worldQuadSurfacePhase() {
        return this.javaReforged$worldQuadSurfacePhase;
    }

    @ModifyReturnValue(method = "allPhases", at = @At("RETURN"))
    private List<FeatureRenderPhase<?>> javaReforged$includeWorldQuads(List<FeatureRenderPhase<?>> phases) {
        boolean hasBlended = !this.javaReforged$worldQuadPhase.isEmpty();
        boolean hasSurfaces = !this.javaReforged$worldQuadSurfacePhase.isEmpty();
        if (!hasBlended && !hasSurfaces) {
            return phases;
        }
        List<FeatureRenderPhase<?>> withWorldQuads = new ArrayList<>(phases);
        if (hasBlended) {
            withWorldQuads.add(this.javaReforged$worldQuadPhase);
        }
        if (hasSurfaces) {
            withWorldQuads.add(this.javaReforged$worldQuadSurfacePhase);
        }
        return withWorldQuads;
    }
}
