package net.jr.mixin;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerMenu.class)
public abstract class RecipeResultTransferMixin {
    @Shadow
    protected abstract boolean moveItemStackTo(ItemStack stack, int start, int end, boolean reverse);

    @Inject(method = "moveItemStackTo", at = @At("HEAD"), cancellable = true)
    private void javaReforged$moveRecipeResultToHotbarFirst(
            ItemStack stack, int start, int end, boolean reverse, CallbackInfoReturnable<Boolean> callback
    ) {
        Object menu = this;
        // The result slots use the reverse transfer across all 36 player slots in these menus.
        if (!reverse || end - start != Inventory.INVENTORY_SIZE
                || !(menu instanceof CraftingMenu || menu instanceof InventoryMenu || menu instanceof StonecutterMenu)) {
            return;
        }

        int hotbarStart = end - Inventory.SELECTION_SIZE;
        boolean movedToHotbar = this.moveItemStackTo(stack, hotbarStart, end, false);
        boolean movedToInventory = !stack.isEmpty() && this.moveItemStackTo(stack, start, hotbarStart, false);
        callback.setReturnValue(movedToHotbar || movedToInventory);
    }
}
