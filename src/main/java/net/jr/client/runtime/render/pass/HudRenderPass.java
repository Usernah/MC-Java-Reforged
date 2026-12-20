package net.jr.client.runtime.render.pass;

import net.jr.api.client.local.Client;
import net.jr.api.client.render.gui.GuiRenderObjects;
import net.jr.api.client.render.gui.HudRenderContext;
import net.jr.client.runtime.client.ReadinessPolicy;
import net.jr.client.runtime.context.ExecutionPhase;
import net.jr.client.runtime.render.state.HudCameraOverlayScope;
import net.jr.client.runtime.ui.ChatRouter;
import net.jr.client.runtime.viewport.ViewportHudLayout;
import net.jr.mixin.accessors.HudAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.debug.DebugOptionsScreen;
import net.minecraft.client.player.LocalPlayer;

public final class HudRenderPass {
    private HudRenderPass() {
    }

    public static void tick(Gui gui) {
        Hud hud = gui.hud;
        Client.all().stream()
            .filter(client -> client.isPrimary())
            .findFirst()
            .orElseThrow()
            .slot()
            .runForSlot(ExecutionPhase.HUD_TICK, gui::tick);

        for (var client : Client.all()) {
            if (client.isPrimary() || !ReadinessPolicy.worldBound(client)) {
                continue;
            }
            client.slot().runForSlot(ExecutionPhase.HUD_TICK, () -> {
                gui.chatListener().tick();
                hud.tick(Minecraft.getInstance().isPaused());
                LocalPlayer player = client.player();

                if (client.screen() == null
                        && player != null
                        && player.isDeadOrDying()) {
                    gui.setScreen(null);
                }
            });
        }
    }

    public static void tickChat(ChatComponent chat) {
        ChatRouter.tick(chat, Minecraft.getInstance().gui.hud.getGuiTicks());
    }

    public static void extractCurrent(
            Hud hud,
            HudRenderContext context
    ) {
        if (!ReadinessPolicy.currentGameplayReady()) {
            return;
        }
        Screen screen = Client.current().screen();
        ControlHintRenderPass.PreparedHud preparedHints =
            screen == null && !hud.isHidden()
                ? ControlHintRenderPass.prepareHud(context.graphics())
                : null;
        HudFramebufferPass.extract(context, compositionContext ->
            extractFramebufferContents(
                hud,
                compositionContext,
                screen,
                preparedHints
            )
        );
        if (screen == null && !hud.isHidden()) {
            FullHdHudFramebufferPass.extract(
                context,
                GuiRenderObjects::renderPlayerNameHud
            );
        }
        if (preparedHints != null) {
            ControlHintRenderPass.renderHud(
                preparedHints,
                context.graphics(),
                HudOpacityPass.opacity(context)
            );
        }
    }

    private static void extractFramebufferContents(
        Hud hud,
        HudRenderContext context,
        Screen screen,
        ControlHintRenderPass.PreparedHud preparedHints
    ) {
        if (hud.isHidden()) {
            return;
        }

        if (screen != null) {
            extractCameraEffects(
                hud,
                context.graphics(),
                context.deltaTracker()
            );
            return;
        }

        extractCameraEffects(
            hud,
            context.graphics(),
            context.deltaTracker()
        );
        extractHudContents(hud, context, preparedHints);
    }

    private static void extractCameraEffects(
            Hud hud,
            GuiGraphicsExtractor graphics,
            net.minecraft.client.DeltaTracker deltaTracker
    ) {
        ((HudAccessor) hud).javaReforged$extractCameraEffects(
                graphics,
                deltaTracker
        );
    }

    private static void extractHudContents(
        Hud hud,
        HudRenderContext context,
        ControlHintRenderPass.PreparedHud preparedHints
    ) {
        HudTransparencyFramebufferPass.extract(
            context,
            transparentContext -> extractTransparentHudContents(
                hud,
                transparentContext,
                preparedHints
            )
        );
        GuiRenderObjects.renderUnfadedHud(context);
        try (ChatRouter.HudChatRenderScope ignoredChat = ChatRouter.renderHudChat()) {
            ((HudAccessor)hud).javaReforged$extractChat(
                context.graphics(),
                context.deltaTracker()
            );
        }
    }

    private static void extractTransparentHudContents(
        Hud hud,
        HudRenderContext context,
        ControlHintRenderPass.PreparedHud preparedHints
    ) {
        GuiGraphicsExtractor graphics = context.graphics();
        var deltaTracker = context.deltaTracker();
        float bottomInset = preparedHints != null
                ? preparedHints.bottomInset()
                : 0.0F;
        try (
                ChatRouter.ChatDeferralScope ignoredChat = ChatRouter.deferHudChat();
                ViewportHudLayout.BottomInsetScope ignoredInset =
                        ViewportHudLayout.pushBottomInset(bottomInset);
                HudCameraOverlayScope ignoredCameraEffects =
                        HudCameraOverlayScope.suppress();
                BottomHudFramebufferPass.SuppressionScope ignoredBottomHud =
                        BottomHudFramebufferPass.suppressVanillaExtraction()
        ) {
            hud.extractRenderState(graphics, deltaTracker);
        }
        try (
                ViewportHudLayout.BottomInsetScope ignoredInset =
                        ViewportHudLayout.pushBottomInset(bottomInset)
        ) {
            GuiRenderObjects.renderHud(context);
        }
        BottomHudFramebufferPass.extract(hud, context, bottomInset);
    }

    public static void extractTail(Hud hud, HudRenderContext context) {
        if (!ReadinessPolicy.currentGameplayReady()) {
            return;
        }

        if (!(Client.current().screen() instanceof DebugOptionsScreen)) {
            hud.extractDebugOverlay(context.graphics());
            if (!hud.isHidden()) {
                HudFramebufferPass.extractTail(
                    context,
                    framebufferContext -> HudTransparencyFramebufferPass.extractTail(
                        framebufferContext,
                        GuiRenderObjects::renderHudTail
                    )
                );
            }
        }

        hud.extractDeferredSubtitles();
    }
}
