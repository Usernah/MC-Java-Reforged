package net.jr.client.tutorial;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.jr.client.runtime.client.ClientInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public final class TutorialSession {
    private static final long SLIDE_MS = 600L;
    private static final long EXPANSION_MS = 180L;
    private static final long DECLINE_COOLDOWN_MS = 60_000L;

    private final Map<String, Long> declined = new HashMap<>();
    private final Set<String> suppressedTriggers = new HashSet<>();
    @Nullable
    private UUID profile;
    @Nullable
    private Tutorial tutorial;
    @Nullable
    private Tutorial.Progress progress;
    private int step = -1;
    private long offeredAt;
    private long completedAt = -1L;
    private long elapsed;
    private long resolvedAt = -1L;
    private long lastTick = -1L;
    private long expandedAt = -1L;
    private boolean acceptHeld;
    private boolean cancelHeld;

    void bind(UUID profile) {
        if (!profile.equals(this.profile)) {
            this.clear();
            this.profile = profile;
        }
    }

    UUID profile() {
        return this.profile;
    }

    public void clear() {
        this.profile = null;
        this.tutorial = null;
        this.progress = null;
        this.step = -1;
        this.completedAt = -1L;
        this.elapsed = 0L;
        this.resolvedAt = -1L;
        this.lastTick = -1L;
        this.expandedAt = -1L;
        this.acceptHeld = false;
        this.cancelHeld = false;
        this.declined.clear();
        this.suppressedTriggers.clear();
    }

    boolean hasTutorial() {
        return this.tutorial != null;
    }

    String tutorialId() {
        return this.tutorial == null ? null : this.tutorial.id();
    }

    boolean canOffer(Tutorial candidate, long now) {
        return now >= this.declined.getOrDefault(candidate.id(), 0L);
    }

    boolean triggerSuppressed(String tutorialId) {
        return this.suppressedTriggers.contains(tutorialId);
    }

    void suppressTrigger(String tutorialId) {
        this.suppressedTriggers.add(tutorialId);
    }

    void clearSuppressedTrigger(String tutorialId) {
        this.suppressedTriggers.remove(tutorialId);
    }

    void offer(Tutorial tutorial, ClientInstance client, long now) {
        this.tutorial = tutorial;
        this.offeredAt = now;
        this.completedAt = -1L;
        this.step = -1;
        this.elapsed = 0L;
        this.expandedAt = -1L;
        if (tutorial.invitation() == null) {
            this.beginStep(0, client, now);
        }
    }

    @Nullable
    String tick(ClientInstance client, long now, boolean running, boolean acceptDown, boolean cancelDown,
                boolean receivesAccept, boolean receivesCancel) {
        boolean accept = receivesAccept && acceptDown && !this.acceptHeld;
        boolean cancel = receivesCancel && cancelDown && !this.cancelHeld;
        this.acceptHeld = acceptDown;
        this.cancelHeld = cancelDown;
        long delta = this.lastTick < 0L ? 0L : Math.max(0L, now - this.lastTick);
        this.lastTick = now;
        if (this.completedAt >= 0L) {
            if (now - this.completedAt >= SLIDE_MS) {
                this.tutorial = null;
                this.progress = null;
                this.completedAt = -1L;
            }
            return null;
        }
        if (!running || this.tutorial == null) {
            return null;
        }

        this.elapsed += delta;
        if (this.step < 0) {
            if (this.elapsed < this.tutorial.invitationDelay().toMillis()) {
                return null;
            }
            if (this.expandedAt < 0L) {
                this.expandedAt = now;
            }
            if (!this.capturesCancel(now)) {
                return null;
            }
            if (cancel) {
                this.declined.put(this.tutorial.id(), now + DECLINE_COOLDOWN_MS);
                this.tutorial = null;
            } else if (accept) {
                this.beginStep(0, client, now);
            }
            return null;
        }

        Tutorial.Step current = this.currentStep();
        if (this.resolvedAt < 0L) {
            if (this.progress != null) {
                this.progress.tick(client);
                if (this.progress.current() < this.progress.target()) {
                    return null;
                }
            }
            this.resolvedAt = this.elapsed;
            accept = false;
        }

        if (current.advance() == Tutorial.Advance.ACCEPT && this.expandedAt < 0L
                && this.elapsed - this.resolvedAt >= current.delayMs()) {
            this.expandedAt = now;
            accept = false;
        }
        boolean advance = switch (current.advance()) {
            case AUTOMATIC -> true;
            case ACCEPT -> accept && this.capturesAccept(now);
            case TIMED -> this.elapsed - this.resolvedAt >= current.delayMs();
        };
        if (!advance) {
            return null;
        }
        int next = this.step + 1;
        if (next < this.tutorial.steps().size()) {
            this.beginStep(next, client, now);
            return null;
        }
        this.completedAt = now;
        return this.tutorial.id();
    }

    void blockBroken(BlockState block) {
        if (this.progress != null && this.resolvedAt < 0L) {
            this.progress.blockBroken(block);
        }
    }

    void crafted(ItemStack result, Container ingredients) {
        if (this.progress != null && this.resolvedAt < 0L) {
            this.progress.crafted(result, ingredients);
        }
    }

    void jumped() {
        if (this.progress != null && this.resolvedAt < 0L) {
            this.progress.jumped();
        }
    }

    Component message() {
        if (this.step < 0) {
            return this.tutorial.invitation().resolve();
        }
        Tutorial.Step current = this.currentStep();
        if (this.resolvedAt >= 0L && current.completedText() != null) {
            return current.completedText().resolve();
        }
        Component message = current.text().resolve();
        if (this.progress != null && this.progress.target() > 1) {
            return Component.translatable(
                "tutorial.java_reforged.progress", message, this.progress.current(), this.progress.target()
            );
        }
        return message;
    }

    boolean showsInvitationActions() {
        return this.step < 0 && this.expandedAt >= 0L;
    }

    boolean showsContinue() {
        return this.step >= 0 && this.expandedAt >= 0L;
    }

    boolean isOpeningPage() {
        return this.step == 0 && !this.isLastStep()
            && this.tutorial.invitation() == null && this.currentStep().goal() == null;
    }

    boolean capturesAccept(long now) {
        return this.hasTutorial() && this.completedAt < 0L
            && (this.showsContinue() || this.showsInvitationActions()) && this.expanded(now);
    }

    boolean capturesCancel(long now) {
        return this.hasTutorial() && this.showsInvitationActions() && this.expanded(now);
    }

    private boolean expanded(long now) {
        return this.instantConfirmation() || now - this.expandedAt >= EXPANSION_MS;
    }

    private boolean instantConfirmation() {
        return this.step >= 0 && this.currentStep().delayMs() == 0L;
    }

    boolean isLastStep() {
        return this.step == this.tutorial.steps().size() - 1;
    }

    float expansion() {
        return this.expandedAt >= 0L && !this.instantConfirmation()
            ? Math.clamp((Util.getMillis() - this.expandedAt) / (float)EXPANSION_MS, 0.0F, 1.0F)
            : 1.0F;
    }

    float visiblePortion(long now) {
        if (this.completedAt < 0L) {
            return slideProgress(now - this.offeredAt);
        }
        return slideProgress(this.completedAt - this.offeredAt)
            * (1.0F - slideProgress(now - this.completedAt));
    }

    private static float slideProgress(long elapsed) {
        float progress = Math.clamp(elapsed / (float)SLIDE_MS, 0.0F, 1.0F);
        return progress * progress;
    }

    private Tutorial.Step currentStep() {
        return this.tutorial.steps().get(this.step);
    }

    private void beginStep(int index, ClientInstance client, long now) {
        this.step = index;
        this.elapsed = 0L;
        this.expandedAt = -1L;
        Tutorial.Step current = this.currentStep();
        Tutorial.Goal goal = current.goal();
        this.progress = goal == null ? null : goal.begin(client);
        this.resolvedAt = goal == null ? 0L : -1L;
        if (goal == null && current.advance() == Tutorial.Advance.ACCEPT && current.delayMs() == 0L) {
            this.expandedAt = now;
        }
    }
}
