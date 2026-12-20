package net.jr.client.runtime.ui;

import javax.annotation.Nullable;

import net.jr.api.client.ui.Viewport;
import net.jr.client.runtime.context.SlotExecution;
import net.jr.client.runtime.slot.Slots;
import net.jr.client.runtime.viewport.ViewportGuiDimensions;
import net.jr.client.runtime.viewport.ViewportGuiScale;
import net.jr.client.ui.hud.ChatHudStyle;
import net.jr.client.ui.render.composition.ScreenFramebufferSpace;
import net.jr.client.ui.render.composition.UiFramebufferLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;

public final class ChatRouter {
    private static final int MINIMUM_CHAT_WIDTH = 40;
    private static final int HORIZONTAL_CONTENT_MARGIN = 8;
    private static final ThreadLocal<ChatHudStyle> ACTIVE_STYLE = new ThreadLocal<>();
    private static final ThreadLocal<Integer> HUD_CHAT_DEFERRAL_DEPTH =
        ThreadLocal.withInitial(() -> 0);
    private static final ThreadLocal<Integer> HUD_CHAT_RENDER_DEPTH =
        ThreadLocal.withInitial(() -> 0);

    private ChatRouter() {
    }

    public static ChatComponent component(ChatComponent primaryComponent) {
        Slots slot = activeSlot();
        ChatComponent primaryBinding = slot.id() == 0 ? primaryComponent : null;
        return slot.chatState().component(Minecraft.getInstance(), primaryBinding);
    }

    public static ChatListener listener(ChatListener primaryListener) {
        Slots slot = activeSlot();
        ChatListener primaryBinding = slot.id() == 0 ? primaryListener : null;
        return slot.chatState().listener(Minecraft.getInstance(), primaryBinding);
    }

    public static int ticks(int vanillaTicks) {
        return activeSlot().chatState().ticks(vanillaTicks);
    }

    public static void tick(ChatComponent component, int vanillaTicks) {
        activeSlot().chatState().tick(vanillaTicks);
        component.tick();
    }

    public static int backgroundColor(int vanillaColor) {
        int color = style().backgroundColor();
        return ARGB.color(ARGB.alphaFloat(vanillaColor) * ARGB.alphaFloat(color), color);
    }

    public static Component prepareMessage(Component message) {
        return style().prepareMessage(message);
    }

    public static int chatBottomPadding(int vanillaPadding) {
        if (isHudChatRendering()) return style().bottomMargin();
        if (activeSlot().screenState().screen() instanceof ChatScreenLayout layout) {
            return layout.chatHistoryBottomMargin(vanillaPadding);
        }
        return vanillaPadding;
    }

    public static int chatHistoryHeight(int vanillaHeight, double chatScale) {
        Slots slot = SlotExecution.currentSlotOrNull();
        if (!isHudChatRendering() && slot != null && slot.screenState().screen() instanceof ChatScreenLayout layout) {
            return layout.chatHistoryHeight(vanillaHeight, chatScale);
        }
        return vanillaHeight;
    }

    public static ChatHudStyle style() {
        ChatHudStyle style = ACTIVE_STYLE.get();
        return style == null ? ChatHudStyle.read() : style;
    }

    public static void withStyle(Runnable action) {
        ChatHudStyle previous = ACTIVE_STYLE.get();
        ACTIVE_STYLE.set(previous == null ? ChatHudStyle.read() : previous);
        try {
            action.run();
        } finally {
            if (previous == null) ACTIVE_STYLE.remove();
            else ACTIVE_STYLE.set(previous);
        }
    }

    public static ChatDeferralScope deferHudChat() {
        HUD_CHAT_DEFERRAL_DEPTH.set(HUD_CHAT_DEFERRAL_DEPTH.get() + 1);
        return new ChatDeferralScope();
    }

    public static boolean isHudChatDeferred() {
        return HUD_CHAT_DEFERRAL_DEPTH.get() > 0;
    }

    public static HudChatRenderScope renderHudChat() {
        HUD_CHAT_RENDER_DEPTH.set(HUD_CHAT_RENDER_DEPTH.get() + 1);
        return new HudChatRenderScope();
    }

    private static boolean isHudChatRendering() {
        return HUD_CHAT_RENDER_DEPTH.get() > 0;
    }

    public static final class ChatDeferralScope implements AutoCloseable {
        private boolean closed;

        private ChatDeferralScope() {
        }

        @Override
        public void close() {
            if (this.closed) {
                return;
            }
            int depth = HUD_CHAT_DEFERRAL_DEPTH.get() - 1;
            if (depth <= 0) {
                HUD_CHAT_DEFERRAL_DEPTH.remove();
            } else {
                HUD_CHAT_DEFERRAL_DEPTH.set(depth);
            }
            this.closed = true;
        }
    }

    public static final class HudChatRenderScope implements AutoCloseable {
        private boolean closed;

        private HudChatRenderScope() {
        }

        @Override
        public void close() {
            if (this.closed) {
                return;
            }
            int depth = HUD_CHAT_RENDER_DEPTH.get() - 1;
            if (depth <= 0) {
                HUD_CHAT_RENDER_DEPTH.remove();
            } else {
                HUD_CHAT_RENDER_DEPTH.set(depth);
            }
            this.closed = true;
        }
    }

    @Nullable
    public static Integer viewportChatWidthOrNull(double chatScale) {
        Slots slot = activeSlot();
        var viewport = Viewport.currentOrNull();
        if (viewport == null) {
            return null;
        }

        int width;
        if (isHudChatRendering()) {
            Integer targetWidth = ViewportGuiDimensions.activeWidthOrNull();
            width = targetWidth != null ? targetWidth : UiFramebufferLayout.resolve(viewport).canvasWidth();
        } else if (slot.screenState().screen() instanceof ChatScreen screen) {
            width = ScreenFramebufferSpace.width(screen, viewport, ViewportGuiScale.screenLogicalWidth(viewport));
        } else {
            width = UiFramebufferLayout.resolve(viewport).canvasWidth();
        }

        int margin = (int)Math.floor(HORIZONTAL_CONTENT_MARGIN * chatScale);
        return Math.max(
                MINIMUM_CHAT_WIDTH,
                width - margin
        );
    }

    private static Slots activeSlot() {
        return SlotExecution.currentSlot();
    }
}
