package net.jr.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.jr.client.runtime.ui.ResourceReloadScreenFlow;
import net.minecraft.client.GameLoadCookie;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class ResourceReloadMixin {
    @Unique private static final String javaReforged$RELOAD =
            "reloadResourcePacks(ZLnet/minecraft/client/GameLoadCookie;)Ljava/util/concurrent/CompletableFuture;";
    @Unique private final ResourceReloadScreenFlow javaReforged$reloadScreens = new ResourceReloadScreenFlow();

    @Inject(method = javaReforged$RELOAD, at = @At("HEAD"), cancellable = true)
    private void javaReforged$queueConcurrentReload(
            boolean recovering, GameLoadCookie cookie, CallbackInfoReturnable<CompletableFuture<Void>> callback
    ) {
        if (!recovering) {
            CompletableFuture<Void> queued = this.javaReforged$reloadScreens.queueIfActive();
            if (queued != null) {
                callback.setReturnValue(queued);
            }
        }
    }

    @WrapOperation(
        method = javaReforged$RELOAD,
        at = @At(value = "NEW", target = "Lnet/minecraft/client/gui/screens/LoadingOverlay;")
    )
    private LoadingOverlay javaReforged$openResourceReloadScreen(
            Minecraft minecraft, ReloadInstance reload, Consumer<Optional<Throwable>> onFinish,
            boolean fadeIn, Operation<LoadingOverlay> original
    ) {
        if (!minecraft.isGameLoadFinished()) {
            return original.call(minecraft, reload, onFinish, fadeIn);
        }
        this.javaReforged$reloadScreens.start(reload, onFinish);
        // The original setOverlay call now receives null; the flow opens an actual Screen.
        return null;
    }

    @Inject(method = "runTick", at = @At("HEAD"))
    private void javaReforged$tickResourceReloadScreen(boolean renderLevel, CallbackInfo callback) {
        this.javaReforged$reloadScreens.tick((Minecraft)(Object)this);
    }
}
