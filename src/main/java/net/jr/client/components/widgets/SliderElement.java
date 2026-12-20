package net.jr.client.components.widgets;

import net.jr.client.components.interfaces.IWidgetRenderer;
import net.jr.client.components.interfaces.IWidgetSoundHandler;
import net.jr.client.components.navigation.UiAction;
import net.jr.client.ui.dsl.DslNode;
import net.jr.client.ui.dsl.UiDslKind;
import net.jr.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import org.lwjgl.glfw.GLFW;

public class SliderElement extends JavaBaseWidget {
    public static final UiDslKind<SliderElement> DSL = new UiDslKind<>("slider", SliderElement.class);
    private static final IWidgetSoundHandler FOCUS_SOUND = (manager, widget, event) -> {
        if (event == IWidgetSoundHandler.Event.FOCUS) {
            manager.play(SimpleSoundInstance.forUI(ModSounds.UI_HOVER.get(), 1.0F, 1.0F));
        }
    };

    public enum ValueMode {
        NONE,
        NUMERIC,
        LIST
    }

    private final ScrollbarElement scrollbar;
    private final boolean dslBacked;
    private final float dslHandleWidth;

    private ValueMode valueMode =
            ValueMode.NONE;

    private double minValue;
    private double maxValue = 1.0D;
    private double numericValue;
    private double step;

    private final List<String> listValues =
            new ArrayList<>();

    private int selectedIndex;

    private boolean editing;

    private Consumer<SliderElement> onChange =
            ignored -> {};
    private IntPredicate focusAdjustment = ignored -> false;

    private IWidgetRenderer renderer;

    public SliderElement(
            int x,
            int y,
            int width,
            int height
    ) {
        super(x, y, width, height, Component.empty());
        this.setSoundHandler(FOCUS_SOUND);
        this.dslBacked = false;
        this.dslHandleWidth = 0.0F;
        this.scrollbar = this.createScrollbar(x, y, width, height);
    }

    public SliderElement(DslNode dsl) {
        super(dsl, Component.empty());
        this.setSoundHandler(FOCUS_SOUND);
        this.dslBacked = true;
        this.dslHandleWidth = Math.max(1, dsl.numberOr("handle_width", 10));
        this.scrollbar = this.createScrollbar(this.getX(), this.getY(), this.getWidth(), this.getHeight());
        this.scrollbar.setHandleSize(this.dslHandleWidth);
        this.setRange(0.0, 1.0);
        this.completeDslConstruction(DSL);
    }

    private ScrollbarElement createScrollbar(int x, int y, int width, int height) {
        ScrollbarElement scrollbar = new ScrollbarElement(x, y, width, height);

        scrollbar.setOrientation(
                ScrollbarElement.Orientation.HORIZONTAL
        );

        scrollbar.onPositionChange(
                this::applyScrollbarPosition
        );
        scrollbar.setSoundHandler((handler, widget, event) -> {});
        return scrollbar;
    }

    private void syncDslScrollbarBounds() {
        if (this.dslBacked) {
            this.scrollbar.setPosition(this.getX(), this.getY());
            this.scrollbar.setSize(this.getWidth(), this.getHeight());
            this.scrollbar.setHandleThickness(this.getHeight());
        }
    }

    @Override
    protected Object resolveDslProperty(String name) {
        return switch (name) {
            case "progress" -> switch (this.valueMode) {
                case NUMERIC -> (this.numericValue - this.minValue) / (this.maxValue - this.minValue);
                case LIST -> this.listValues.size() <= 1 ? 0.0 : (double)this.selectedIndex / (this.listValues.size() - 1);
                case NONE -> this.scrollbar.position();
            };
            case "editing" -> this.isEditing();
            case "handle_width" -> this.dslHandleWidth;
            case "value_text" -> this.getMessage().getString();
            default -> super.resolveDslProperty(name);
        };
    }

    public ValueMode valueMode() {
        return this.valueMode;
    }

    public void setRange(
            double min,
            double max
    ) {
        if (!Double.isFinite(min)
                || !Double.isFinite(max)
                || max <= min) {
            throw new IllegalArgumentException(
                    "Slider range requires finite max > min"
            );
        }

        boolean enteringNumeric =
                this.valueMode != ValueMode.NUMERIC;

        this.valueMode = ValueMode.NUMERIC;

        this.minValue = min;
        this.maxValue = max;

        this.listValues.clear();
        this.selectedIndex = 0;

        if (enteringNumeric) {
            this.numericValue = min;
        } else {
            this.numericValue =
                    Mth.clamp(
                            this.numericValue,
                            min,
                            max
                    );
        }

        this.applyStep();
        this.syncScrollbarFromValue();
    }

    public double min() {
        return this.minValue;
    }

    public double max() {
        return this.maxValue;
    }

    public double value() {
        this.requireMode(ValueMode.NUMERIC);
        return this.numericValue;
    }

    public void setValue(double value) {
        this.requireMode(ValueMode.NUMERIC);

        double previous =
                this.numericValue;

        this.numericValue =
                Mth.clamp(
                        value,
                        this.minValue,
                        this.maxValue
                );

        this.applyStep();
        this.syncScrollbarFromValue();

        if (Double.compare(
                previous,
                this.numericValue
        ) != 0) {
            this.onChange.accept(this);
        }
    }

    public double step() {
        return this.step;
    }

    public void setFocusAdjustment(IntPredicate adjustment) {
        this.focusAdjustment = adjustment;
    }

    public void setStep(double step) {
        if (!Double.isFinite(step)
                || step < 0.0D) {
            throw new IllegalArgumentException(
                    "Slider step must be >= 0"
            );
        }

        this.step = step;

        if (this.valueMode == ValueMode.NUMERIC) {
            double previous =
                    this.numericValue;

            this.applyStep();
            this.syncScrollbarFromValue();

            if (Double.compare(
                    previous,
                    this.numericValue
            ) != 0) {
                this.onChange.accept(this);
            }
        }
    }

    public void clearStep() {
        this.step = 0.0D;
    }

    public void setList(String... values) {
        this.setList(
                values == null
                        ? List.of()
                        : Arrays.asList(values)
        );
    }

    public void setList(List<String> values) {
        if (values == null || values.isEmpty()) {
            throw new IllegalArgumentException(
                    "Slider list cannot be empty"
            );
        }

        this.valueMode = ValueMode.LIST;

        this.listValues.clear();

        for (String value : values) {
            this.listValues.add(
                    value == null ? "" : value
            );
        }

        this.selectedIndex =
                Mth.clamp(
                        this.selectedIndex,
                        0,
                        this.listValues.size() - 1
                );

        this.syncScrollbarFromValue();
    }

    public List<String> values() {
        return Collections.unmodifiableList(
                this.listValues
        );
    }

    public int selectedIndex() {
        this.requireMode(ValueMode.LIST);
        return this.selectedIndex;
    }

    public String selectedValue() {
        this.requireMode(ValueMode.LIST);

        return this.listValues.get(
                this.selectedIndex
        );
    }

    public void setSelectedIndex(int index) {
        this.requireMode(ValueMode.LIST);

        int resolved =
                Mth.clamp(
                        index,
                        0,
                        this.listValues.size() - 1
                );

        if (resolved == this.selectedIndex) {
            return;
        }

        this.selectedIndex = resolved;

        this.syncScrollbarFromValue();
        this.onChange.accept(this);
    }

    public void setSelectedValue(String value) {
        this.requireMode(ValueMode.LIST);

        int index =
                this.listValues.indexOf(value);

        if (index >= 0) {
            this.setSelectedIndex(index);
        }
    }

    public ScrollbarElement scrollbar() {
        return this.scrollbar;
    }

    public boolean isEditing() {
        return this.editing;
    }

    public void setRenderer(IWidgetRenderer renderer) {
        this.renderer = renderer;
    }

    public void onChange(
            Consumer<SliderElement> action
    ) {
        this.onChange =
                action == null
                        ? ignored -> {}
                        : action;
    }

    @Override
    protected void extractWidgetRenderState(
            GuiGraphicsExtractor guiGraphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        this.syncDslScrollbarBounds();
        super.extractWidgetRenderState(
                guiGraphics,
                mouseX,
                mouseY,
                partialTick
        );

        if (this.renderer != null) {
            this.renderer.render(
                    guiGraphics,
                    this,
                    mouseX,
                    mouseY,
                    partialTick
            );
        }

        this.scrollbar.extractRenderState(
                guiGraphics,
                mouseX,
                mouseY,
                partialTick
        );
    }

    @Override
    public boolean mouseClicked(
            MouseButtonEvent event,
            boolean doubleClick
    ) {
        if (!this.active || !this.visible()) {
            return false;
        }

        this.syncDslScrollbarBounds();
        double previous = this.valuePosition();
        boolean handled = this.scrollbar.mouseClicked(
                event,
                doubleClick
        );
        if (handled) {
            if (this.dslBacked) {
                this.setPressed(true);
                this.playFeedback(SoundFeedback.CLICK);
            } else if (this.valueChangedSince(previous)) {
                this.playFeedback(SoundFeedback.CHAR);
            }
        }
        return handled;
    }

    @Override
    public boolean prefersDirectFocusAction() {
        return true;
    }

    @Override
    public ComponentPath nextFocusPath(FocusNavigationEvent event) {
        return this.visible() ? super.nextFocusPath(event) : null;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.dslBacked) {
            this.setPressed(false);
            this.syncScrollbarFromValue();
        }
        return this.scrollbar.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(
            MouseButtonEvent event,
            double dragX,
            double dragY
    ) {
        double previous = this.valuePosition();
        boolean handled = this.scrollbar.mouseDragged(
                event,
                dragX,
                dragY
        );
        if (handled && this.valueChangedSince(previous)) {
            playFeedback(Minecraft.getInstance().getSoundManager(), SoundFeedback.CHAR);
        }
        return handled;
    }

    @Override
    public void cancelInteraction() {
        super.cancelInteraction();
        this.scrollbar.cancelInteraction();
        this.editing = false;
    }

    @Override
    public void setFocused(boolean focused) {
        super.setFocused(focused);

        if (!focused) {
            this.editing = false;
        }
    }

    @Override
    public boolean handleUiAction(UiAction action) {
        if (!this.active || !this.visible()) {
            return false;
        }

        if (!this.editing) {
            if (action == UiAction.ACCEPT) {
                this.editing = true;
                this.playFeedback(SoundFeedback.CLICK);
                return true;
            }

            return false;
        }

        if (action == UiAction.ACCEPT
                || action == UiAction.CANCEL
                || action == UiAction.BACK) {
            this.editing = false;
            this.playFeedback(SoundFeedback.CLICK);
            return true;
        }

        boolean horizontal =
                this.scrollbar.orientation()
                        == ScrollbarElement.Orientation.HORIZONTAL;

        if (horizontal) {
            if (action == UiAction.MOVE_LEFT) {
                if (this.adjustFromFocus(-1)) {
                    this.playFeedback(SoundFeedback.CHAR);
                }
                return true;
            }

            if (action == UiAction.MOVE_RIGHT) {
                if (this.adjustFromFocus(1)) {
                    this.playFeedback(SoundFeedback.CHAR);
                }
                return true;
            }

            if (action == UiAction.MOVE_UP
                    || action == UiAction.MOVE_DOWN) {
                this.editing = false;
                return false;
            }
        } else {
            if (action == UiAction.MOVE_UP) {
                if (this.adjustFromFocus(-1)) {
                    this.playFeedback(SoundFeedback.CHAR);
                }
                return true;
            }

            if (action == UiAction.MOVE_DOWN) {
                if (this.adjustFromFocus(1)) {
                    this.playFeedback(SoundFeedback.CHAR);
                }
                return true;
            }

            if (action == UiAction.MOVE_LEFT
                    || action == UiAction.MOVE_RIGHT) {
                this.editing = false;
                return false;
            }
        }

        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!this.dslBacked) return super.keyPressed(event);
        return switch (event.key()) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE ->
                this.handleUiAction(UiAction.ACCEPT);
            case GLFW.GLFW_KEY_LEFT -> this.handleUiAction(UiAction.MOVE_LEFT);
            case GLFW.GLFW_KEY_RIGHT -> this.handleUiAction(UiAction.MOVE_RIGHT);
            case GLFW.GLFW_KEY_ESCAPE -> this.handleUiAction(UiAction.CANCEL);
            default -> super.keyPressed(event);
        };
    }

    private void playFeedback(SoundFeedback feedback) {
        playFeedback(Minecraft.getInstance().getSoundManager(), feedback);
    }

    private static void playFeedback(SoundManager soundManager, SoundFeedback feedback) {
        if (feedback == SoundFeedback.CLICK) {
            soundManager.play(SimpleSoundInstance.forUI(ModSounds.UI_CLICK.get(), 1.0F, 1.0F));
        } else if (feedback == SoundFeedback.CHAR) {
            soundManager.play(SimpleSoundInstance.forUI(ModSounds.UI_CHAR.get(), 1.0F, 1.0F));
        }
    }

    private enum SoundFeedback {
        NONE,
        CLICK,
        CHAR
    }

    private boolean adjustFromFocus(int delta) {
        double previous = this.valuePosition();
        if (this.valueMode == ValueMode.LIST) {
            this.setSelectedIndex(
                    this.selectedIndex + delta
            );

            return this.valueChangedSince(previous);
        }

        if (this.valueMode != ValueMode.NUMERIC) {
            return false;
        }

        if (this.focusAdjustment.test(delta)) {
            return this.valueChangedSince(previous);
        }

        double amount =
                this.step > 0.0D
                        ? this.step
                        : (this.maxValue - this.minValue)
                        / 100.0D;

        this.setValue(
                this.numericValue + amount * delta
        );
        return this.valueChangedSince(previous);
    }

    private double valuePosition() {
        return switch (this.valueMode) {
            case NUMERIC -> this.numericValue;
            case LIST -> this.selectedIndex;
            case NONE -> Double.NaN;
        };
    }

    private boolean valueChangedSince(double previous) {
        return !Double.isNaN(previous)
                && Double.compare(previous, this.valuePosition()) != 0;
    }

    private void applyScrollbarPosition(
            double position
    ) {
        if (this.valueMode == ValueMode.NUMERIC) {
            double previous =
                    this.numericValue;

            double raw =
                    this.minValue
                            + position
                            * (this.maxValue - this.minValue);

            this.numericValue =
                    Mth.clamp(
                            raw,
                            this.minValue,
                            this.maxValue
                    );

            this.applyStep();

            if (Double.compare(
                    previous,
                    this.numericValue
            ) != 0) {
                this.onChange.accept(this);
            }

            return;
        }

        if (this.valueMode == ValueMode.LIST) {
            int index =
                    this.listValues.size() <= 1
                            ? 0
                            : (int)Math.round(
                            position
                                    * (this.listValues.size() - 1)
                    );

            index =
                    Mth.clamp(
                            index,
                            0,
                            this.listValues.size() - 1
                    );

            if (index != this.selectedIndex) {
                this.selectedIndex = index;
                this.onChange.accept(this);
            }
        }
    }

    private void applyStep() {
        if (this.step <= 0.0D) {
            return;
        }

        double steps =
                Math.round(
                        (this.numericValue - this.minValue)
                                / this.step
                );

        this.numericValue =
                this.minValue + steps * this.step;

        this.numericValue =
                Mth.clamp(
                        this.numericValue,
                        this.minValue,
                        this.maxValue
                );
    }

    private void syncScrollbarFromValue() {
        if (this.valueMode == ValueMode.NUMERIC) {
            double range =
                    this.maxValue - this.minValue;

            this.scrollbar.setPositionSilently(
                    range <= 0.0D
                            ? 0.0D
                            : (this.numericValue - this.minValue)
                            / range
            );

            return;
        }

        if (this.valueMode == ValueMode.LIST) {
            this.scrollbar.setPositionSilently(
                    this.listValues.size() <= 1
                            ? 0.0D
                            : (double)this.selectedIndex
                            / (this.listValues.size() - 1)
            );
        }
    }

    private void requireMode(ValueMode expected) {
        if (this.valueMode != expected) {
            throw new IllegalStateException(
                    "Slider mode is "
                            + this.valueMode
                            + ", expected "
                            + expected
            );
        }
    }
}
