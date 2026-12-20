package net.jr.screens;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.jr.api.client.ui.Cursor;
import net.jr.client.ui.dsl.UiDocumentManager;
import net.jr.registry.ModUi;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import org.jetbrains.annotations.Nullable;

public final class StonecutterScreen extends RecipeWorkstationScreen<StonecutterMenu> {
    private static final long RECIPE_CONFIRM_TIMEOUT = 3000L;
    private final List<Slot> resultDestinations;
    private List<?> previousEntries = List.of();
    private ItemStack previousInput = ItemStack.EMPTY;
    private List<RecipeOption> recipes = List.of();
    private List<Map<String, ?>> rows = List.of();
    private @Nullable PendingCraft pendingCraft;

    public StonecutterScreen(StonecutterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModUi.STONECUTTER);
        int hotbarStart = menu.slots.size() - Inventory.SELECTION_SIZE;
        List<Slot> destinations = new ArrayList<>(Inventory.INVENTORY_SIZE);
        destinations.addAll(menu.slots.subList(hotbarStart, menu.slots.size()));
        destinations.addAll(menu.slots.subList(StonecutterMenu.RESULT_SLOT + 1, hotbarStart));
        this.resultDestinations = List.copyOf(destinations);
    }

    public static boolean hasResources() {
        return UiDocumentManager.getInstance().isCompiled(ModUi.STONECUTTER);
    }

    @Override
    protected void init() {
        super.init();
        this.menu.registerUpdateListener(this::updateRecipes);
        this.updateRecipes();
        this.dslData().exposeCollection("stonecutter.recipes", () -> this.rows);
    }

    private Slot resultSlot() {
        return this.menu.slots.get(StonecutterMenu.RESULT_SLOT);
    }

    private ItemStack input() {
        return this.menu.slots.get(0).getItem();
    }

    private boolean canCraft() {
        return this.minecraft != null && this.minecraft.player != null
            && !this.minecraft.player.isSpectator() && this.minecraft.gameMode != null
            && this.menu.getCarried().isEmpty();
    }

    private void updateRecipes() {
        if (this.minecraft == null || this.minecraft.level == null) return;

        var entries = this.menu.getVisibleRecipes().entries();
        ItemStack input = this.input();
        if (this.previousEntries.equals(entries) && ItemStack.matches(this.previousInput, input)) {
            return;
        }

        this.previousEntries = List.copyOf(entries);
        this.previousInput = input.copy();
        ContextMap context = SlotDisplayContext.fromLevel(this.minecraft.level);
        List<RecipeOption> recipes = new ArrayList<>(entries.size());
        List<Map<String, ?>> rows = new ArrayList<>(entries.size());

        for (int index = 0; index < entries.size(); index++) {
            ItemStack icon = entries.get(index).recipe().optionDisplay().resolveForFirstStack(context);
            RecipeOption recipe = new RecipeOption(index, icon.copy());
            recipes.add(recipe);
            String label = icon.isEmpty() ? "" : icon.getHoverName().getString();
            rows.add(Map.of(
                "stack", recipe.icon(),
                "label", label,
                "action", (Runnable) () -> this.requestCraft(recipe, CraftAmount.ONE)
            ));
        }
        this.recipes = List.copyOf(recipes);
        this.rows = List.copyOf(rows);
    }

    private boolean isCurrentRecipe(RecipeOption recipe) {
        return recipe.index() >= 0 && recipe.index() < this.recipes.size()
            && ItemStack.matches(recipe.icon(), this.recipes.get(recipe.index()).icon());
    }

    private boolean requestCraft(RecipeOption recipe, CraftAmount amount) {
        if (!this.canCraft()) return false;
        this.updateRecipes();
        if (!this.isCurrentRecipe(recipe) || recipe.icon().isEmpty()
                || !this.hasInventoryCapacity(recipe.icon())) return false;

        if (this.pendingCraft != null) {
            // Do not let a second recipe selection race the first server response.
            if (this.pendingCraft.recipe().index() != recipe.index()
                    || !ItemStack.matches(this.pendingCraft.input(), this.input())
                    || !ItemStack.matches(this.pendingCraft.recipe().icon(), recipe.icon())) {
                return false;
            }
            // Preserve the stack shortcut if it is pressed while a single craft is pending.
            if (amount == CraftAmount.STACK) {
                this.pendingCraft = new PendingCraft(recipe, this.pendingCraft.input(),
                    CraftAmount.STACK, this.pendingCraft.deadline());
            }
            return true;
        }

        if (this.menu.getSelectedRecipeIndex() == recipe.index()
                && ItemStack.matches(recipe.icon(), this.resultSlot().getItem())) {
            if (!this.finishCraft(recipe, amount)) return false;
        } else {
            // Only the server chooses the recipe. Wait for the selected index and exact
            // result to arrive before taking anything; never craft the previous selection.
            this.pendingCraft = new PendingCraft(recipe, this.input().copy(), amount,
                Util.getMillis() + RECIPE_CONFIRM_TIMEOUT);
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, recipe.index());
        }
        this.minecraft.getSoundManager().play(
            SimpleSoundInstance.forUI(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.0F));
        return true;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.updateRecipes();
        PendingCraft request = this.pendingCraft;
        if (request == null) return;
        if (Util.getMillis() >= request.deadline() || !this.canCraft()
                || !ItemStack.matches(request.input(), this.input())
                || !this.isCurrentRecipe(request.recipe())) {
            this.pendingCraft = null;
            return;
        }
        if (this.menu.getSelectedRecipeIndex() == request.recipe().index()
                && ItemStack.matches(request.recipe().icon(), this.resultSlot().getItem())) {
            this.pendingCraft = null;
            this.finishCraft(request.recipe(), request.amount());
        }
    }

    private boolean finishCraft(RecipeOption recipe, CraftAmount amount) {
        Slot result = this.resultSlot();
        if (!this.canCraft() || !ItemStack.matches(recipe.icon(), result.getItem())
                || !this.hasInventoryCapacity(result.getItem())) return false;

        if (amount == CraftAmount.STACK) {
            this.slotClicked(result, result.index, 0, ContainerInput.QUICK_MOVE);
            return true;
        }

        this.slotClicked(result, result.index, 0, ContainerInput.PICKUP);
        this.placeCarriedInInventory();
        return this.menu.getCarried().isEmpty();
    }

    public boolean craftTargetedRecipeStack() {
        int index = this.targetedRecipeIndex(Cursor.x(), Cursor.y());
        return index >= 0 && index < this.recipes.size()
            && this.requestCraft(this.recipes.get(index), CraftAmount.STACK);
    }

    private boolean hasInventoryCapacity(ItemStack stack) {
        int remaining = stack.getCount();
        for (Slot slot : this.resultDestinations) {
            if (!slot.isActive() || !slot.mayPlace(stack)) continue;
            ItemStack existing = slot.getItem();
            if (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, stack)) continue;
            int maximum = Math.min(slot.getMaxStackSize(stack), stack.getMaxStackSize());
            remaining -= Math.max(0, maximum - existing.getCount());
            if (remaining <= 0) return true;
        }
        return false;
    }

    private void placeCarriedInInventory() {
        for (Slot slot : this.resultDestinations) {
            ItemStack carried = this.menu.getCarried();
            if (carried.isEmpty()) return;
            ItemStack existing = slot.getItem();
            if (slot.isActive() && slot.mayPlace(carried)
                    && (existing.isEmpty() || ItemStack.isSameItemSameComponents(existing, carried))
                    && existing.getCount() < Math.min(slot.getMaxStackSize(carried), carried.getMaxStackSize())) {
                this.slotClicked(slot, slot.index, 0, ContainerInput.PICKUP);
            }
        }
    }

    @Override
    public StonecutterScreen rebuildForPresentation() {
        StonecutterScreen screen = new StonecutterScreen(this.menu, this.inventory, this.title);
        screen.pendingCraft = this.pendingCraft;
        return screen;
    }

    private record RecipeOption(int index, ItemStack icon) {}
    private enum CraftAmount { ONE, STACK }
    private record PendingCraft(RecipeOption recipe, ItemStack input, CraftAmount amount, long deadline) {}
}
