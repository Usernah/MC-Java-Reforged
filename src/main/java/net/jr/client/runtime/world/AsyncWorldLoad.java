package net.jr.client.runtime.world;

import com.mojang.serialization.Dynamic;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.WorldLoader;
import net.minecraft.server.WorldStem;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.util.Util;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.LevelDataAndDimensions;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;

public final class AsyncWorldLoad {
    private AsyncWorldLoad() {
    }

    public static CompletableFuture<LevelData> readLevelData(
        LevelStorageSource.LevelStorageAccess worldAccess,
        WorldLoadProgress progress
    ) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Dynamic<?> tag = worldAccess.getUnfixedDataTag(false);
                progress.completeTask();
                LevelSummary summary = worldAccess.fixAndGetSummaryFromTag(tag);
                progress.completeTask();
                worldAccess.readAdditionalLevelSaveData(false);
                progress.completeTask();
                return new LevelData(tag, summary);
            } catch (Throwable throwable) {
                throw new WorldLoadTaskException(throwable);
            }
        }, Util.ioPool());
    }

    public static CompletableFuture<WorldStem> loadWorldStem(
        Minecraft minecraft,
        LevelStorageSource.LevelStorageAccess worldAccess,
        Dynamic<?> levelDataTag,
        boolean safeMode,
        PackRepository packRepository,
        WorldLoadProgress progress
    ) {
        WorldLoader.PackConfig packConfig = LevelStorageSource.getPackConfig(
            levelDataTag,
            packRepository,
            safeMode
        );
        WorldLoader.InitConfig config = new WorldLoader.InitConfig(
            packConfig,
            Commands.CommandSelection.INTEGRATED,
            LevelBasedPermissionSet.GAMEMASTER
        );
        progress.completeTask();
        CompletableFuture<WorldStem> load = WorldLoader.load(
            config,
            context -> {
                Registry<LevelStem> datapackDimensions = context.datapackDimensions()
                    .lookupOrThrow(Registries.LEVEL_STEM);
                LevelDataAndDimensions data = LevelStorageSource.getLevelDataAndDimensions(
                    worldAccess,
                    levelDataTag,
                    context.dataConfiguration(),
                    datapackDimensions,
                    context.datapackWorldgen()
                );
                return new WorldLoader.DataLoadOutput<>(
                    data.worldDataAndGenSettings(),
                    data.dimensions().dimensionsRegistryAccess()
                );
            },
            WorldStem::new,
            Util.backgroundExecutor(),
            minecraft
        );
        return load.thenApplyAsync(worldStem -> {
            progress.completeTask();
            try {
                for (LevelStem levelStem : worldStem.registries().compositeAccess()
                    .lookupOrThrow(Registries.LEVEL_STEM)) {
                    levelStem.generator().validate();
                }
                progress.completeTask();
                return worldStem;
            } catch (Throwable throwable) {
                worldStem.close();
                throw throwable;
            }
        }, Util.backgroundExecutor());
    }

    public static Throwable unwrap(Throwable throwable) {
        Throwable current = throwable;
        while ((current instanceof java.util.concurrent.CompletionException
            || current instanceof java.util.concurrent.ExecutionException
            || current instanceof WorldLoadTaskException)
            && current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }

    public record LevelData(Dynamic<?> tag, LevelSummary summary) {
    }

    private static final class WorldLoadTaskException extends RuntimeException {
        private WorldLoadTaskException(Throwable cause) {
            super(cause);
        }
    }
}
