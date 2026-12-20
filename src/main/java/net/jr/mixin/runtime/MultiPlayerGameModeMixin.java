package net.jr.mixin.runtime;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.jr.client.runtime.player.LegacyGameplayModes;
import net.jr.client.tutorial.Tutorials;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
    @WrapOperation(
        method = "destroyBlock",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;onDestroyedByPlayer(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;ZLnet/minecraft/world/level/material/FluidState;)Z")
    )
    private boolean javaReforged$recordTutorialBlockBreak(
        BlockState state, Level level, BlockPos pos, Player player, ItemStack tool, boolean harvest,
        FluidState fluid, Operation<Boolean> original
    ) {
        boolean destroyed = original.call(state, level, pos, player, tool, harvest, fluid);
        if (destroyed && player instanceof LocalPlayer localPlayer) {
            Tutorials.blockBroken((MultiPlayerGameMode)(Object)this, localPlayer, state);
        }
        return destroyed;
    }

    @ModifyConstant(method = "continueDestroyBlock", constant = @Constant(intValue = 5))
    private int javaReforged$useLegacyCreativeBreakCadence(int original) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null
                && minecraft.player.getAbilities().instabuild
                && LegacyGameplayModes.usesLegacyConstruction(minecraft.player)
                ? 4
                : original;
    }
}
