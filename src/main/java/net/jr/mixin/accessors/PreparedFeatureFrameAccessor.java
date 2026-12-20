package net.jr.mixin.accessors;

import java.util.Map;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.feature.phase.FeatureRenderPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(FeatureRenderDispatcher.PreparedFrame.class)
public interface PreparedFeatureFrameAccessor {
    @Accessor("context")
    FeatureFrameContext javaReforged$getContext();

    @Accessor("groupsByPhase")
    Map<FeatureRenderPhase<?>, ?> javaReforged$getGroupsByPhase();

    @Invoker("executePhase")
    void javaReforged$executePhase(FeatureRenderPhase<?> phase, FeatureFrameContext context);
}
