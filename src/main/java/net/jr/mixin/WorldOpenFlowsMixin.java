package net.jr.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Dynamic;
import java.io.IOException;
import net.jr.client.runtime.world.AsyncWorldLoad;
import net.jr.client.runtime.world.WorldLoadProgress;
import net.jr.screens.MessageScreen;
import net.jr.screens.TransitionScreen;
import net.minecraft.CrashReport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.DatapackLoadFailureScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.RecoverWorldDataScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import net.minecraft.nbt.NbtException;
import net.minecraft.nbt.ReportedNbtException;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.WorldStem;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.util.MemoryReserve;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.slf4j.Logger;

@Mixin(WorldOpenFlows.class)
public abstract class WorldOpenFlowsMixin {
    private static final Logger JAVA_REFORGED$LOGGER = LogUtils.getLogger();
    private static final int JAVA_REFORGED$PREPARATION_TASKS = 7;

    @Unique
    private WorldLoadProgress javaReforged$loadProgress;

    @Invoker("openWorldCheckVersionCompatibility")
    protected abstract void javaReforged$checkVersionCompatibility(
        LevelStorageSource.LevelStorageAccess worldAccess,
        LevelSummary summary,
        Dynamic<?> levelDataTag,
        Runnable onCancel
    );

    @Invoker("openWorldCheckWorldStemCompatibility")
    protected abstract void javaReforged$checkWorldStemCompatibility(
        LevelStorageSource.LevelStorageAccess worldAccess,
        WorldStem worldStem,
        PackRepository packRepository,
        Runnable onCancel
    );

    @Invoker("openWorldLoadLevelData")
    protected abstract void javaReforged$loadLevelData(
        LevelStorageSource.LevelStorageAccess worldAccess,
        Runnable onCancel
    );

    @Invoker("openWorldLoadLevelStem")
    protected abstract void javaReforged$loadLevelStem(
        LevelStorageSource.LevelStorageAccess worldAccess,
        Dynamic<?> levelDataTag,
        boolean safeMode,
        Runnable onCancel
    );

    @Inject(method = "openWorldLoadLevelData", at = @At("HEAD"), cancellable = true)
    private void javaReforged$readLevelDataAsync(
        LevelStorageSource.LevelStorageAccess worldAccess,
        Runnable onCancel,
        CallbackInfo callback
    ) {
        callback.cancel();
        Minecraft minecraft = Minecraft.getInstance();
        WorldLoadProgress progress = minecraft.gui.screen() instanceof TransitionScreen transition
                && transition.hasCombinedProgress() ? transition.progress() : new WorldLoadProgress();
        progress.beginTasks(
            JAVA_REFORGED$PREPARATION_TASKS,
            Component.translatable("selectWorld.data_read")
        );
        this.javaReforged$loadProgress = progress;
        this.javaReforged$showTransition(minecraft, progress);
        AsyncWorldLoad.readLevelData(worldAccess, progress).whenCompleteAsync((data, failure) -> {
            if (failure == null) {
                this.javaReforged$checkVersionCompatibility(
                    worldAccess,
                    data.summary(),
                    data.tag(),
                    onCancel
                );
                return;
            }
            this.javaReforged$handleLevelDataFailure(
                minecraft,
                worldAccess,
                onCancel,
                AsyncWorldLoad.unwrap(failure)
            );
        }, minecraft);
    }

    @Inject(method = "openWorldLoadLevelStem", at = @At("HEAD"), cancellable = true)
    private void javaReforged$loadWorldStemAsync(
        LevelStorageSource.LevelStorageAccess worldAccess,
        Dynamic<?> levelDataTag,
        boolean safeMode,
        Runnable onCancel,
        CallbackInfo callback
    ) {
        callback.cancel();
        Minecraft minecraft = Minecraft.getInstance();
        WorldLoadProgress progress = this.javaReforged$loadProgress;
        if (progress == null) {
            progress = new WorldLoadProgress();
            progress.beginTasks(
                JAVA_REFORGED$PREPARATION_TASKS,
                Component.translatable("selectWorld.resource_load")
            );
            progress.resumeTasks(3, Component.translatable("selectWorld.resource_load"));
            this.javaReforged$loadProgress = progress;
        } else {
            progress.resumeTasks(3, Component.translatable("selectWorld.resource_load"));
        }
        this.javaReforged$showTransition(minecraft, progress);
        PackRepository packRepository = ServerPacksSource.createPackRepository(worldAccess);
        progress.completeTask();
        AsyncWorldLoad.loadWorldStem(
            minecraft,
            worldAccess,
            levelDataTag,
            safeMode,
            packRepository,
            progress
        ).whenCompleteAsync((worldStem, failure) -> {
            if (failure == null) {
                this.javaReforged$checkWorldStemCompatibility(
                    worldAccess,
                    worldStem,
                    packRepository,
                    onCancel
                );
                return;
            }
            this.javaReforged$handleWorldStemFailure(
                minecraft,
                worldAccess,
                levelDataTag,
                safeMode,
                onCancel,
                AsyncWorldLoad.unwrap(failure)
            );
        }, minecraft);
    }

    @WrapOperation(
            method = {
                    "createFreshLevel",
                    "openWorld",
                    "openWorldLoadLevelData",
                    "openWorldLoadLevelStem"
            },
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/Minecraft;setScreenAndShow(Lnet/minecraft/client/gui/screens/Screen;)V"
            )
    )
    private void javaReforged$useMessageScreen(
            Minecraft minecraft,
            Screen requestedScreen,
            Operation<Void> original
    ) {
        if (!(requestedScreen instanceof GenericMessageScreen)) {
            original.call(minecraft, requestedScreen);
            return;
        }

        if (minecraft.gui.screen() instanceof TransitionScreen transition && transition.hasCombinedProgress()) {
            return;
        }

        if (minecraft.gui.screen() instanceof MessageScreen messageScreen) {
            messageScreen.setMessage(requestedScreen.getTitle());
            minecraft.renderFrame(false);
            return;
        }

        original.call(minecraft, new MessageScreen(requestedScreen.getTitle()));
    }

    private void javaReforged$showTransition(
        Minecraft minecraft,
        WorldLoadProgress progress
    ) {
        if (minecraft.gui.screen() instanceof TransitionScreen transition && transition.hasCombinedProgress()) {
            return;
        }
        Component currentTip;
        int elapsedTicks;
        if (minecraft.gui.screen() instanceof TransitionScreen transition) {
            currentTip = transition.currentTip();
            elapsedTicks = transition.currentTipElapsedTicks();
        } else if (minecraft.gui.screen() instanceof MessageScreen message) {
            currentTip = message.currentTip();
            elapsedTicks = message.currentTipElapsedTicks();
        } else {
            currentTip = Component.empty();
            elapsedTicks = 0;
        }
        minecraft.gui.setScreen(new TransitionScreen(progress, currentTip, elapsedTicks));
    }

    private void javaReforged$handleLevelDataFailure(
        Minecraft minecraft,
        LevelStorageSource.LevelStorageAccess worldAccess,
        Runnable onCancel,
        Throwable failure
    ) {
        if (failure instanceof IOException
            || failure instanceof NbtException
            || failure instanceof ReportedNbtException) {
            minecraft.gui.setScreen(new RecoverWorldDataScreen(minecraft, success -> {
                if (success) {
                    this.javaReforged$loadLevelData(worldAccess, onCancel);
                } else {
                    worldAccess.safeClose();
                    onCancel.run();
                }
            }, worldAccess));
            return;
        }
        if (failure instanceof OutOfMemoryError) {
            MemoryReserve.release();
        }
        String message = "Failed to read level data of world folder \""
            + worldAccess.getLevelId() + "\"";
        JAVA_REFORGED$LOGGER.error(message, failure);
        minecraft.delayCrash(CrashReport.forThrowable(failure, message));
    }

    private void javaReforged$handleWorldStemFailure(
        Minecraft minecraft,
        LevelStorageSource.LevelStorageAccess worldAccess,
        Dynamic<?> levelDataTag,
        boolean safeMode,
        Runnable onCancel,
        Throwable failure
    ) {
        JAVA_REFORGED$LOGGER.warn(
            "Failed to load level data or datapacks asynchronously, can't proceed with server load",
            failure
        );
        if (!safeMode) {
            minecraft.gui.setScreen(new DatapackLoadFailureScreen(
                () -> {
                    worldAccess.safeClose();
                    onCancel.run();
                },
                () -> this.javaReforged$loadLevelStem(
                    worldAccess,
                    levelDataTag,
                    true,
                    onCancel
                )
            ));
            return;
        }
        worldAccess.safeClose();
        minecraft.gui.setScreen(new AlertScreen(
            onCancel,
            Component.translatable("datapackFailure.safeMode.failed.title"),
            Component.translatable("datapackFailure.safeMode.failed.description"),
            CommonComponents.GUI_BACK,
            true
        ));
    }
}
