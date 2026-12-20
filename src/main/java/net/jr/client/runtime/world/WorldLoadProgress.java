package net.jr.client.runtime.world;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

public final class WorldLoadProgress {
    public enum Type {
        TASKS,
        TRACKER
    }

    private final AtomicInteger completedTasks = new AtomicInteger();
    private volatile int totalTasks = 1;
    private volatile Type type = Type.TASKS;
    private volatile @Nullable LevelLoadTracker tracker;
    private volatile Component message = Component.empty();
    private volatile float visualProgress;
    private volatile boolean visualResetPending;

    public void beginTasks(int totalTasks, Component message) {
        this.totalTasks = Math.max(1, totalTasks);
        this.completedTasks.set(0);
        this.message = Objects.requireNonNull(message, "message");
        this.tracker = null;
        this.type = Type.TASKS;
        this.visualProgress = 0.0F;
        this.visualResetPending = false;
    }

    public void resumeTasks(int completedTasks, Component message) {
        this.completedTasks.set(Math.clamp(completedTasks, 0, this.totalTasks));
        this.message = Objects.requireNonNull(message, "message");
        this.tracker = null;
        this.type = Type.TASKS;
    }

    public void completeTask() {
        this.completedTasks.updateAndGet(value -> Math.min(this.totalTasks, value + 1));
    }

    public void useTracker(LevelLoadTracker tracker) {
        this.tracker = Objects.requireNonNull(tracker, "tracker");
        this.type = Type.TRACKER;
    }

    public void resetVisual() {
        this.visualProgress = 0.0F;
        this.visualResetPending = true;
    }

    public void tickVisual() {
        if (this.visualResetPending) {
            this.visualResetPending = false;
            return;
        }
        this.visualProgress = this.sourceProgress();
    }

    public float visualProgress() {
        return this.visualProgress;
    }

    public Type type() {
        return this.type;
    }

    public Component message() {
        return this.message;
    }

    private float sourceProgress() {
        if (this.type == Type.TASKS) {
            return Math.clamp((float)this.completedTasks.get() / this.totalTasks, 0.0F, 1.0F);
        }
        LevelLoadTracker currentTracker = this.tracker;
        if (currentTracker == null || !currentTracker.hasProgress()) {
            return 0.0F;
        }
        float progress = currentTracker.serverProgress();
        return Float.isFinite(progress) ? Math.clamp(progress, 0.0F, 1.0F) : 0.0F;
    }
}
