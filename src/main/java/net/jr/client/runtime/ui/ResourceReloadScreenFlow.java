package net.jr.client.runtime.ui;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.jr.api.client.local.Client;
import net.jr.client.runtime.ClientRuntime;
import net.jr.client.runtime.viewport.ViewportManager.FullWindowPresentation;
import net.jr.screens.LoadingMessageScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

public final class ResourceReloadScreenFlow {
    private static final long COMPLETED_DISPLAY_MS = 250L;

    private @Nullable ReloadScreen active;
    private @Nullable Screen previousScreen;
    private @Nullable CompletableFuture<Void> queued;
    private @Nullable FullWindowPresentation fullWindow;

    public void start(ReloadInstance reload, Consumer<Optional<Throwable>> onFinish) {
        this.active = new ReloadScreen(reload, onFinish);
    }

    public @Nullable CompletableFuture<Void> queueIfActive() {
        if (this.active == null) {
            return null;
        }
        if (this.queued == null) {
            this.queued = new CompletableFuture<>();
        }
        return this.queued;
    }

    public void tick(Minecraft minecraft) {
        ReloadScreen screen = this.active;
        if (screen != null) {
            Client.get(0).slot().runForSlot(() -> {
                try {
                    this.advance(minecraft, screen);
                } catch (RuntimeException | Error error) {
                    CompletableFuture<Void> next = this.queued;
                    this.active = null;
                    this.queued = null;
                    this.restorePresentation(minecraft);
                    if (next != null) {
                        next.completeExceptionally(error);
                    }
                    throw error;
                }
            });
        }
    }

    private void advance(Minecraft minecraft, ReloadScreen screen) {
        if (!screen.opened) {
            // Let the caller finish its own screen changes before saving the screen to return to.
            Screen current = Client.current().screen();
            if (!(current instanceof ReloadScreen)) {
                this.previousScreen = current;
            }
            boolean layoutChanged = this.fullWindow == null;
            if (layoutChanged) {
                this.fullWindow = ClientRuntime.INSTANCE.viewports().presentPrimaryFullWindow();
            }
            screen.opened = true;
            minecraft.gui.setScreen(screen);
            if (layoutChanged) {
                ClientRuntime.INSTANCE.viewportResize().applyLayoutTransition(minecraft);
            }
        }

        if (!screen.finished) {
            if (screen.reload.isDone()) {
                screen.finish();
            }
            return;
        }

        boolean stillOpen = Client.current().screen() == screen;
        if (stillOpen && (screen.firstCompletedFrame < 0L
                || Util.getMillis() - screen.firstCompletedFrame < COMPLETED_DISPLAY_MS)) {
            return;
        }

        CompletableFuture<Void> next = this.queued;
        this.active = null;
        this.queued = null;
        if (next != null) {
            CompletableFuture<Void> reload;
            try {
                reload = minecraft.reloadResourcePacks();
            } catch (RuntimeException | Error error) {
                next.completeExceptionally(error);
                throw error;
            }
            reload.whenComplete((ignored, error) -> {
                if (error == null) {
                    next.complete(null);
                } else {
                    next.completeExceptionally(error);
                }
            });
            if (this.active != null) {
                return;
            }
        }
        this.restorePresentation(minecraft);
    }

    private void restorePresentation(Minecraft minecraft) {
        Screen restore = this.previousScreen;
        this.previousScreen = null;
        boolean stillOpen = Client.current().screen() instanceof ReloadScreen;
        if (this.fullWindow != null) {
            this.fullWindow.close();
            this.fullWindow = null;
            ClientRuntime.INSTANCE.viewportResize().applyLayoutTransition(minecraft);
        }
        if (stillOpen && Client.current().screen() instanceof ReloadScreen) {
            minecraft.gui.setScreen(restore);
        }
    }

    private static final class ReloadScreen extends LoadingMessageScreen {
        private final ReloadInstance reload;
        private final Consumer<Optional<Throwable>> onFinish;
        private boolean opened;
        private boolean finished;
        private long firstCompletedFrame = -1L;

        private ReloadScreen(ReloadInstance reload, Consumer<Optional<Throwable>> onFinish) {
            super(Component.translatable("selectWorld.resource_load"));
            this.reload = reload;
            this.onFinish = onFinish;
        }

        private void finish() {
            this.finished = true;
            try {
                this.reload.checkExceptions();
                this.onFinish.accept(Optional.empty());
            } catch (Throwable error) {
                this.onFinish.accept(Optional.of(error));
            }
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            if (this.dslContext().compiledDocument().isUsable()) {
                super.extractRenderState(graphics, mouseX, mouseY, partialTick);
            } else {
                graphics.centeredText(this.font, this.getTitle(), this.width / 2, this.height / 2, 0xFFFFFFFF);
            }
            if (this.finished && this.firstCompletedFrame < 0L) {
                this.firstCompletedFrame = Util.getMillis();
            }
        }
    }
}
