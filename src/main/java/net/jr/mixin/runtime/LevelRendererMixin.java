package net.jr.mixin.runtime;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.jr.client.runtime.render.pass.WorldQuadRenderPass;
import net.jr.client.runtime.render.target.ViewportRenderTargets;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Shadow @Final private LevelTargetBundle targets;
    @Shadow @Final private SubmitNodeStorage submitNodeStorage;

    @ModifyExpressionValue(method = {"render", "doEntityOutline"}, at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/LevelRenderer;entityOutlineTarget:Lcom/mojang/blaze3d/pipeline/RenderTarget;"))
    private RenderTarget javaReforged$resolveActiveOutlineTarget(RenderTarget original) {
        return ViewportRenderTargets.activeOutlineOr(original);
    }

    @Inject(method = "addAlwaysOnTopPass", at = @At("HEAD"))
    private void javaReforged$addWorldQuadPass(
        FrameGraphBuilder frame, FeatureRenderDispatcher.PreparedFrame preparedFrame, GpuBufferSlice fog, CallbackInfo ci
    ) {
        WorldQuadRenderPass.addToFrame(frame, this.targets, fog, preparedFrame, this.submitNodeStorage);
    }
}
