package net.jr.mixin.accessors;

import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.GlobalSettingsUniform;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.ItemInHandRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
    @Accessor("itemInHandRenderer")
    ItemInHandRenderer javaReforged$getItemInHandRenderer();

    @Accessor("lightmap")
    Lightmap javaReforged$getLightmap();

    @Accessor("lightmapRenderStateExtractor")
    LightmapRenderStateExtractor javaReforged$getLightmapExtractor();

    @Accessor("globalSettingsUniform")
    GlobalSettingsUniform javaReforged$getGlobalSettingsUniform();

    @Accessor("effectActive")
    boolean javaReforged$isPostEffectActive();

    @Accessor("resourcePool")
    CrossFrameResourcePool javaReforged$getResourcePool();

    @Accessor("mainRenderTarget")
    RenderTarget javaReforged$getMainRenderTarget();

    @Invoker("extractCamera")
    void javaReforged$extractCamera(DeltaTracker deltaTracker, float worldPartialTicks, float cameraEntityPartialTicks);
}
