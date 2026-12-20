package net.jr.client.runtime.state;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class HudOpacityState {
    private static final long HOLD_MS = 3_000L;
    private static final long FADE_MS = 1_500L;
    private static final long PICKUP_SYNC_MS = 1_000L;

    private final List<Pickup> pendingPickups = new ArrayList<>();
    @Nullable
    private LocalPlayer player;
    private int selectedSlot;
    private long opaqueUntilMs;

    public void update(@Nullable LocalPlayer player) {
        if (this.player != player) {
            this.clear();
            this.player = player;
            if (player != null) {
                this.selectedSlot = player.getInventory().getSelectedSlot();
            }
            return;
        }
        if (player == null) {
            return;
        }

        Inventory inventory = player.getInventory();
        int slot = inventory.getSelectedSlot();
        long now = Util.getMillis();
        if (slot != this.selectedSlot) {
            this.selectedSlot = slot;
            this.opaqueUntilMs = now + HOLD_MS;
        }

        this.pendingPickups.removeIf(pickup -> {
            if (now >= pickup.expiresAtMs()) {
                return true;
            }
            ItemStack stack = inventory.getItem(pickup.slot());
            if (!stack.isEmpty() && stack.getCount() > pickup.previousCount()
                    && ItemStack.isSameItemSameComponents(stack, pickup.item())) {
                this.opaqueUntilMs = now + HOLD_MS;
                return true;
            }
            return false;
        });
    }

    public void onItemPickup(LocalPlayer player, ItemStack item) {
        if (item.isEmpty()) {
            return;
        }
        this.update(player);
        Inventory inventory = player.getInventory();
        ItemStack selected = inventory.getSelectedItem();
        if (selected.isEmpty() || ItemStack.isSameItemSameComponents(selected, item)) {
            this.pendingPickups.add(new Pickup(
                inventory.getSelectedSlot(), item.copy(), selected.getCount(), Util.getMillis() + PICKUP_SYNC_MS
            ));
        }
    }

    public float opacity(double option) {
        float baseOpacity = (float)Math.clamp(option, 0.0D, 1.0D);
        if (this.opaqueUntilMs == 0L) {
            return baseOpacity;
        }
        float fade = Math.clamp((Util.getMillis() - this.opaqueUntilMs) / (float)FADE_MS, 0.0F, 1.0F);
        return baseOpacity + (1.0F - baseOpacity) * (1.0F - fade);
    }

    public void clear() {
        this.player = null;
        this.selectedSlot = 0;
        this.opaqueUntilMs = 0L;
        this.pendingPickups.clear();
    }

    private record Pickup(int slot, ItemStack item, int previousCount, long expiresAtMs) {}
}
