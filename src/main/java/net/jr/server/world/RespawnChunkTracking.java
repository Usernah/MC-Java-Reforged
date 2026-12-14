package net.jr.server.world;

import java.util.function.Supplier;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

public final class RespawnChunkTracking {
    private static final ThreadLocal<Transfer> ACTIVE = new ThreadLocal<>();

    private RespawnChunkTracking() {}

    public static ServerPlayer respawn(
        ServerPlayer player, Entity.RemovalReason reason, Supplier<ServerPlayer> respawn
    ) {
        if (reason != Entity.RemovalReason.KILLED || !player.isDeadOrDying()
                || !(player.getChunkTrackingView() instanceof ChunkTrackingView.Positioned view)) {
            return respawn.get();
        }

        Transfer previous = ACTIVE.get();
        Transfer transfer = new Transfer(player, view);
        ACTIVE.set(transfer);
        try {
            return respawn.get();
        } finally {
            try {
                transfer.runDeferredRemoval();
            } finally {
                if (previous == null) {
                    ACTIVE.remove();
                } else {
                    ACTIVE.set(previous);
                }
            }
        }
    }

    public static void removeView(ServerPlayer player, Runnable clearView) {
        Transfer transfer = ACTIVE.get();
        if (transfer != null && transfer.previousPlayer == player && transfer.clearView == null) {
            // NeoForge can still change the spawn dimension after the old player is removed.
            transfer.clearView = clearView;
        } else {
            clearView.run();
        }
    }

    public static ChunkTrackingView initialView(ServerPlayer player, ChunkTrackingView fallback) {
        Transfer transfer = ACTIVE.get();
        if (transfer == null || transfer.clearView == null || transfer.previousPlayer == player
                || transfer.previousPlayer.connection != player.connection
                || !transfer.previousPlayer.getUUID().equals(player.getUUID())) {
            return fallback;
        }
        if (transfer.previousPlayer.level() != player.level()) {
            transfer.runDeferredRemoval();
            return fallback;
        }

        transfer.clearView = null;
        transfer.previousPlayer.setChunkTrackingView(ChunkTrackingView.EMPTY);
        return transfer.previousView;
    }

    private static final class Transfer {
        private final ServerPlayer previousPlayer;
        private final ChunkTrackingView previousView;
        private Runnable clearView;

        private Transfer(ServerPlayer previousPlayer, ChunkTrackingView previousView) {
            this.previousPlayer = previousPlayer;
            this.previousView = previousView;
        }

        private void runDeferredRemoval() {
            if (this.clearView != null) {
                Runnable cleanup = this.clearView;
                this.clearView = null;
                cleanup.run();
            }
        }
    }
}
