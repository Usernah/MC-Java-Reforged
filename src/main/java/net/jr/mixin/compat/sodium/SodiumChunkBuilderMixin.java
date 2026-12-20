package net.jr.mixin.compat.sodium;

import com.llamalad7.mixinextras.sugar.Local;
import java.util.function.Consumer;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.executor.ChunkJobTyped;
import net.jr.api.client.local.Client;
import net.jr.client.compat.sodium.SodiumChunkBuildContextRouter;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.executor.ChunkBuilder", remap = false)
abstract class SodiumChunkBuilderMixin {
    @Unique
    private ClientLevel javaReforged$level;

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void javaReforged$captureLevel(
        ClientLevel level,
        @Coerce Object vertexType,
        CallbackInfo ci
    ) {
        this.javaReforged$level = level;
    }

    @Inject(
        method = "scheduleTask",
        at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/executor/ChunkJobQueue;add(Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/executor/ChunkJob;Z)V"),
        remap = false
    )
    private void javaReforged$bindJobToSourceLevel(
        @Coerce Object task,
        boolean important,
        Consumer<?> consumer,
        CallbackInfoReturnable<?> cir,
        @Local ChunkJobTyped<?, ?> job
    ) {
        ClientLevel level = SodiumChunkBuildContextRouter.pendingTerrainSource();
        if (level == null) {
            var client = Client.currentOrNull();
            level = client == null ? null : client.level();
        }
        if (level != null && level != this.javaReforged$level) {
            ((SodiumChunkBuildContextRouter.TerrainJob)job).javaReforged$setTerrainSource(level);
        }
    }

    @Redirect(
        method = "tryStealTask",
        at = @At(
            value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/executor/ChunkJob;execute(Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildContext;)V"
        ),
        remap = false
    )
    private void javaReforged$executeStolenTaskForItsLevel(@Coerce Object job, @Coerce Object fallbackContext) {
        SodiumChunkBuildContextRouter.execute(job, fallbackContext);
    }

    @Redirect(
        method = "tryStealTask",
        at = @At(
            value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildContext;cleanup()V"
        ),
        remap = false
    )
    private void javaReforged$cleanupStolenTaskContext(@Coerce Object fallbackContext) {
        SodiumChunkBuildContextRouter.cleanup(fallbackContext);
    }
}
