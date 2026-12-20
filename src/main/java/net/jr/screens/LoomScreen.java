package net.jr.screens;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.jr.registry.ModUi;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import org.jetbrains.annotations.Nullable;

public final class LoomScreen extends RecipeWorkstationScreen<LoomMenu> {
    private static final int MAX_PATTERNS = 6;
    private final List<Slot> destinations;
    private List<Holder<BannerPattern>> patterns = List.of();
    private List<Map<String, ?>> rows = List.of();
    private ItemStack preview = ItemStack.EMPTY;
    private ItemStack previousBanner = ItemStack.EMPTY;
    private DyeColor previousDye;
    private @Nullable PendingPattern pending;

    public LoomScreen(LoomMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModUi.LOOM);
        int hotbarStart = menu.slots.size() - Inventory.SELECTION_SIZE;
        List<Slot> destinations = new ArrayList<>(menu.slots.subList(hotbarStart, menu.slots.size()));
        destinations.addAll(menu.slots.subList(menu.getResultSlot().index + 1, hotbarStart));
        this.destinations = List.copyOf(destinations);
    }

    @Override
    protected void init() {
        super.init();
        this.menu.registerUpdateListener(this::updatePatterns);
        this.updatePatterns();
        this.preview = this.banner();
        this.dslData().exposeCollection("loom.patterns", () -> this.rows);
        this.dslData().exposeItem("loom.preview", () -> this.preview);
        this.dslData().exposeBoolean("loom.max_patterns", this::hasMaxPatterns);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.updatePatterns();
        if (this.pending == null) return;

        PendingPattern request = this.pending;
        if (Util.getMillis() >= request.deadline()
                || !this.patterns.contains(request.pattern())
                || !ItemStack.matches(request.result(), this.resultFor(request.pattern()))) {
            this.pending = null;
            return;
        }
        if (this.menu.getStateId() != request.stateId()
                && this.menu.getSelectedBannerPatternIndex() == this.patterns.indexOf(request.pattern())
                && ItemStack.matches(request.result(), this.menu.getResultSlot().getItem())) {
            this.pending = null;
            this.takeResult(request.result());
        }
    }

    private ItemStack banner() {
        return this.menu.getBannerSlot().getItem();
    }

    private boolean hasMaxPatterns() {
        return this.banner().getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY)
            .layers().size() >= MAX_PATTERNS;
    }

    private void updatePatterns() {
        ItemStack banner = this.banner();
        DyeColor dye = this.menu.getDyeSlot().getItem().get(DataComponents.DYE);
        List<Holder<BannerPattern>> available = banner.isEmpty() || dye == null || this.hasMaxPatterns()
            ? List.of() : this.menu.getSelectablePatterns();
        if (this.patterns.equals(available) && this.previousDye == dye && ItemStack.matches(this.previousBanner, banner)) {
            return;
        }

        this.patterns = List.copyOf(available);
        this.previousDye = dye;
        this.previousBanner = banner.copy();
        this.rows = this.patterns.stream().<Map<String, ?>>map(pattern -> {
            ItemStack thumbnail = new ItemStack(Items.BANNER.pick(DyeColor.GRAY));
            thumbnail.set(DataComponents.BANNER_PATTERNS,
                new BannerPatternLayers.Builder().add(pattern, DyeColor.WHITE).build());
            String label = Component.translatable(pattern.value().translationKey() + "." + dye.getName()).getString();
            return Map.of("stack", thumbnail, "label", label, "action", (Runnable) () -> this.applyPattern(pattern));
        }).toList();
    }

    private ItemStack resultFor(Holder<BannerPattern> pattern) {
        DyeColor dye = this.menu.getDyeSlot().getItem().get(DataComponents.DYE);
        ItemStack banner = this.banner();
        if (dye == null || banner.isEmpty() || this.hasMaxPatterns()) return ItemStack.EMPTY;

        ItemStack result = banner.copyWithCount(1);
        result.update(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY,
            layers -> new BannerPatternLayers.Builder().addAll(layers).add(pattern, dye).build());
        return result;
    }

    private void applyPattern(Holder<BannerPattern> pattern) {
        if (this.pending != null || this.minecraft.player == null || this.minecraft.player.isSpectator()
                || this.minecraft.gameMode == null || !this.menu.getCarried().isEmpty()) return;
        int index = this.menu.getSelectablePatterns().indexOf(pattern);
        ItemStack result = this.resultFor(pattern);
        if (index < 0 || result.isEmpty() || this.destinationFor(result) == null) return;

        if (this.menu.getSelectedBannerPatternIndex() == index && ItemStack.matches(result, this.menu.getResultSlot().getItem())) {
            this.takeResult(result);
        } else {
            this.pending = new PendingPattern(pattern, result, this.menu.getStateId(), Util.getMillis() + 3000L);
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, index);
        }
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_LOOM_SELECT_PATTERN, 1.0F));
    }

    private void takeResult(ItemStack result) {
        Slot destination = this.destinationFor(result);
        if (!this.menu.getCarried().isEmpty() || destination == null) return;

        Slot output = this.menu.getResultSlot();
        this.slotClicked(output, output.index, 0, ContainerInput.PICKUP);
        if (ItemStack.matches(this.menu.getCarried(), result)) {
            this.slotClicked(destination, destination.index, 0, ContainerInput.PICKUP);
        }
    }

    private @Nullable Slot destinationFor(ItemStack result) {
        for (Slot slot : this.destinations) {
            ItemStack existing = slot.getItem();
            if (slot.isActive() && slot.mayPlace(result)
                    && (existing.isEmpty() || ItemStack.isSameItemSameComponents(existing, result))
                    && existing.getCount() + result.getCount() <= Math.min(slot.getMaxStackSize(result), result.getMaxStackSize())) {
                return slot;
            }
        }
        return null;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.preview = this.banner();
        int index = this.targetedRecipeIndex(mouseX, mouseY);
        if (index >= 0 && index < this.patterns.size()) {
            this.preview = this.resultFor(this.patterns.get(index));
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public LoomScreen rebuildForPresentation() {
        LoomScreen screen = new LoomScreen(this.menu, this.inventory, this.title);
        screen.pending = this.pending;
        return screen;
    }

    private record PendingPattern(Holder<BannerPattern> pattern, ItemStack result, int stateId, long deadline) {}
}
