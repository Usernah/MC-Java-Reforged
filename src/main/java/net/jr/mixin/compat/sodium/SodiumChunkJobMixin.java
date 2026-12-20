package net.jr.mixin.compat.sodium;

import net.jr.client.compat.sodium.SodiumChunkBuildContextRouter.TerrainJob;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.executor.ChunkJobTyped", remap = false)
abstract class SodiumChunkJobMixin implements TerrainJob {
    @Unique
    private @Nullable ClientLevel javaReforged$terrainSource;

    @Override
    public void javaReforged$setTerrainSource(ClientLevel level) {
        this.javaReforged$terrainSource = level;
    }

    @Override
    public @Nullable ClientLevel javaReforged$takeTerrainSource() {
        ClientLevel level = this.javaReforged$terrainSource;
        this.javaReforged$terrainSource = null;
        return level;
    }
}
