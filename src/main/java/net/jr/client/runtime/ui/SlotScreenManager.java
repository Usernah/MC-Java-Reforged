package net.jr.client.runtime.ui;

import javax.annotation.Nullable;
import net.jr.client.runtime.ClientRuntime;
import net.jr.client.runtime.context.SlotResolver;
import net.jr.client.runtime.context.SlotExecution;
import net.jr.client.runtime.slot.Slots;
import net.jr.client.runtime.viewport.ViewportArea;
import net.jr.client.runtime.viewport.ViewportGuiScale;
import net.jr.api.client.ui.PresentationRebuildableScreen;
import net.jr.client.ui.render.composition.ScreenFramebufferSpace;
import net.jr.screens.ErrorScreen;
import net.jr.screens.PauseScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class SlotScreenManager {
    private SlotScreenManager() {
    }

    public static void bootstrapPrimary(Minecraft minecraft, Screen screen) {
        ClientRuntime.INSTANCE.slots().primary().runForSlot(() -> minecraft.gui.setScreen(screen));
    }

    public static void initialize(
        Screen screen,
        Minecraft minecraft,
        int vanillaWidth,
        int vanillaHeight
    ) {
        int slotId = SlotExecution.currentSlotId();
        ViewportArea viewport = ClientRuntime.INSTANCE.viewports().viewportOrNull(slotId);
        int width = viewport != null
            ? ScreenFramebufferSpace.width(
                screen, viewport, ViewportGuiScale.screenLogicalWidth(viewport)
            )
            : vanillaWidth;
        int height = viewport != null
            ? ScreenFramebufferSpace.height(
                screen, viewport, ViewportGuiScale.screenLogicalHeight(viewport)
            )
            : vanillaHeight;
        screen.init(width, height);
    }

    public static void resizeAll(Minecraft minecraft) {
        resizeAll(minecraft, false);
    }

    public static void resizeAll(Minecraft minecraft, boolean layoutChanged) {
        ClientRuntime runtime = ClientRuntime.INSTANCE;
        if (!runtime.viewports().hasWindowMetrics()) {
            return;
        }

        for (Slots slot : runtime.viewports().drawableSlots()) {
            Screen screen = slot.screenState().screen();
            if (screen == null) {
                continue;
            }

            if (layoutChanged && screen instanceof PresentationRebuildableScreen rebuildable) {
                Screen rebuilt = rebuildable.rebuildForPresentation();
                slot.runForSlot(() -> minecraft.gui.setScreen(rebuilt));
                continue;
            }

            ViewportArea viewport = runtime.viewports().viewport(slot.id());
            int width = ScreenFramebufferSpace.width(
                screen, viewport, ViewportGuiScale.screenLogicalWidth(viewport)
            );
            int height = ScreenFramebufferSpace.height(
                screen, viewport, ViewportGuiScale.screenLogicalHeight(viewport)
            );
            if (!layoutChanged && screen.width == width && screen.height == height) {
                continue;
            }

            slot.runForSlot(
                () -> ScreenEventRunner.run(
                        screen,
                        "Resizing screen",
                    () -> screen.resize(width, height)
                )
            );
        }
    }

    public static void tickSecondary() {
        Minecraft minecraft = Minecraft.getInstance();
        for (Slots slot : ClientRuntime.INSTANCE.viewports().presentedSlots()) {
            if (slot.id() == 0) {
                continue;
            }

            slot.runForSlot(
                () -> {
                    SleepScreenController.synchronize(minecraft);
                    synchronizeGamepadScreen(minecraft, slot);
                    Screen screen = slot.screenState().screen();
                    if (screen != null) {
                        ScreenEventRunner.run(
                                screen,
                                "Ticking screen",
                            screen::tick
                        );
                    }
                }
            );
        }
    }

    private static void synchronizeGamepadScreen(Minecraft minecraft, Slots slot) {
        Screen screen = slot.screenState().screen();
        if (screen instanceof ErrorScreen error) {
            if (slot.input().hasGamepad() && !slot.input().hasDisconnectedGamepad()) {
                error.restorePreviousScreen();
            }
        } else if (minecraft.player != null && slot.input().hasDisconnectedGamepad()) {
            minecraft.gui.setScreen(new ErrorScreen(
                Component.translatable("screen.java_reforged.gamepad_disconnected.title"),
                Component.translatable("screen.java_reforged.gamepad_disconnected.reason"),
                screen
            ));
        }
    }

    public static void openLocalPause(Minecraft minecraft, boolean pauseOnly) {
        if (activeScreenOrNull() != null) {
            return;
        }
        minecraft.gui.setScreen(new PauseScreen(!pauseOnly));
    }

    @Nullable
    public static Screen activeScreenOrNull() {
        Integer activeSlotId = SlotExecution.currentSlotIdOrNull();
        Slots slot = activeSlotId != null
            ? ClientRuntime.INSTANCE.slots().slot(activeSlotId)
            : SlotResolver.requirePrimary();
        return slot.screenState().screen();
    }

}
