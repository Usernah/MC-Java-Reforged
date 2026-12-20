package net.jr.client.components.widgets;

import net.jr.client.components.interfaces.IWidgetRenderer;
import net.jr.client.components.interfaces.IWidgetSoundHandler;
import net.jr.client.components.navigation.UiAction;
import net.jr.client.ui.dsl.DslNode;
import net.jr.client.ui.dsl.UiDslKind;
import net.jr.registry.ModSounds;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class Button extends JavaBaseWidget {

    public static final UiDslKind<Button> DSL = new UiDslKind<>("button", Button.class);
    private static final IWidgetSoundHandler DEFAULT_SOUND_HANDLER = (handler, widget, event) -> {
        if (event == IWidgetSoundHandler.Event.PRESS) {
            handler.play(SimpleSoundInstance.forUI(ModSounds.UI_CLICK.get(), 1.0F, 1.0F));
        }
        if (event == IWidgetSoundHandler.Event.FOCUS) {
            handler.play(SimpleSoundInstance.forUI(ModSounds.UI_HOVER.get(), 1.0F, 1.0F));
        }
    };

    public OnPress onPress;
    private IWidgetRenderer renderer;
    private boolean pressEffectApplied = false;

    protected Button(int x, int y, int width, int height, OnPress onPress, IWidgetRenderer renderer) {
        super(x, y, width, height, Component.empty());
        this.setSoundHandler(DEFAULT_SOUND_HANDLER);
        this.onPress = onPress;
        this.renderer = renderer;
    }

    public Button(DslNode dsl) {
        this(dsl, DSL);
    }

    protected Button(DslNode dsl, UiDslKind<? extends Button> kind) {
        super(dsl, Component.empty());
        this.setSoundHandler(DEFAULT_SOUND_HANDLER);
        this.onPress = button -> {
        };
        this.completeDslConstruction(kind);
    }

    public Button onPress(OnPress onPress) {
        this.onPress = onPress == null ? button -> {
        } : onPress;
        return this;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        super.extractWidgetRenderState(gui, mouseX, mouseY, partialTick);
        if (this.renderer != null) {
            this.renderer.render(gui, this, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        if (!this.active) {
            return;
        }
        if (this.onPress != null) {
            this.onPress.onPress(this);
        }
    }

    @Override
    public void setFocused(boolean focused) {
        if (!this.active && focused) {
            return;
        }
        super.setFocused(focused);
    }

    public boolean isActive() { return this.active; }
    public void setActive(boolean active) {
        this.active = active;
        if (!active) {
            this.cancelInteraction();
        }
    }
    public boolean isPressEffectApplied() { return this.pressEffectApplied; }
    public void setPressEffectApplied(boolean applied) { this.pressEffectApplied = applied; }
    public void setRenderer(IWidgetRenderer renderer) { this.renderer = renderer; }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput pNarrationElementOutput) {
        this.defaultButtonNarrationText(pNarrationElementOutput);
    }

    @Override
    public boolean handleUiAction(UiAction action) {
        if (action != UiAction.ACCEPT || !this.isActive()) {
            return false;
        }

        this.onClick(this.getX() + (this.getWidth() / 2.0), this.getY() + (this.getHeight() / 2.0));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return switch (event.key()) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE ->
                this.handleUiAction(UiAction.ACCEPT);
            default -> false;
        };
    }

    @FunctionalInterface
    public interface OnPress {
        void onPress(Button button);
    }

    public static class Builder {
        private final int x, y, width, height;
        private OnPress onPress = b -> {};
        private IWidgetRenderer renderer;
        private IWidgetSoundHandler soundHandler;
        private boolean active = true;
        private boolean focusable = true;

        public Builder(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }

        public Builder onPress(OnPress onPress) {
            this.onPress = onPress;
            return this;
        }

        public Builder withRenderer(IWidgetRenderer renderer) {
            this.renderer = renderer;
            return this;
        }

        public Builder withSound(IWidgetSoundHandler sound) {
            this.soundHandler = sound;
            return this;
        }

        public Builder setActive(boolean active) {
            this.active = active;
            return this;
        }

        public Builder focusable(boolean focusable) {
            this.focusable = focusable;
            return this;
        }

        public Button build() {

            Button button = new Button(x, y, width, height, onPress, renderer);
            button.setActive(this.active);
            button.setFocusable(this.focusable);
            if (this.soundHandler != null) {
                button.setSoundHandler(this.soundHandler);
            }
            return button;
        }
    }
}
