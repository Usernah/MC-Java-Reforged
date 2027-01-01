package net.jr.client.ui.options;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.jr.client.components.widgets.SliderElement;
import net.jr.client.components.widgets.TogleElement;
import net.jr.client.ui.dsl.DslNode;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Util;

/** Binds the factory call for one option to the DSL node that owns its widget. */
public final class OptionWidgetBinding<T> {
    private static final ThreadLocal<OptionWidgetBinding<?>> ACTIVE = new ThreadLocal<>();
    private static final long SLIDER_APPLY_DELAY_MS = 600;

    private final DslNode node;
    private final OptionInstance<T> option;
    private final Options options;
    private AbstractWidget widget;
    private Runnable refresh = () -> {};
    private Runnable applyPending = () -> {};
    private boolean syncing;

    public OptionWidgetBinding(DslNode node, OptionInstance<T> option, Options options) {
        this.node = node;
        this.option = option;
        this.options = options;
    }

    public AbstractWidget create() {
        OptionWidgetBinding<?> previous = ACTIVE.get();
        ACTIVE.set(this);
        try {
            return this.option.createButton(this.options);
        } finally {
            if (previous == null) ACTIVE.remove();
            else ACTIVE.set(previous);
        }
    }

    public static <T> AbstractWidget createIfBound(
        OptionInstance<T> option,
        OptionInstance.TooltipSupplier<T> tooltip,
        OptionInstance.ValueUpdateListener<? super T> onValueChanged
    ) {
        OptionWidgetBinding<?> active = ACTIVE.get();
        if (active == null || active.option != option) return null;
        @SuppressWarnings("unchecked")
        OptionWidgetBinding<T> binding = (OptionWidgetBinding<T>)active;
        return binding.createWidget(tooltip, onValueChanged);
    }

    public void tick() {
        this.refresh.run();
    }

    public void flush() {
        this.applyPending.run();
    }

    private AbstractWidget createWidget(
        OptionInstance.TooltipSupplier<T> tooltip,
        OptionInstance.ValueUpdateListener<? super T> onValueChanged
    ) {
        var values = this.option.values();
        if (values instanceof OptionInstance.CycleableValueSet<T> cycle
            && (!(values instanceof OptionInstance.SliderableOrCyclableValueSet<T> both) || both.createCycleButton())) {
            if (this.option.get() instanceof Boolean) {
                return this.createToggle(cycle, tooltip, onValueChanged);
            }
            return this.createListSlider(
                () -> cycle.valueListSupplier().getSelectedList(), cycle, tooltip, onValueChanged
            );
        }
        if (values instanceof OptionInstance.SliderableEnum<T> choices) {
            return this.createListSlider(choices::values, null, tooltip, onValueChanged);
        }
        if (values instanceof OptionInstance.SliderableValueSet<T> range) {
            return this.createRangeSlider(range, tooltip, onValueChanged);
        }
        throw new IllegalArgumentException("Unsupported option widget for " + this.option.caption.getString());
    }

    private TogleElement createToggle(
        OptionInstance.CycleableValueSet<T> values,
        OptionInstance.TooltipSupplier<T> tooltip,
        OptionInstance.ValueUpdateListener<? super T> onValueChanged
    ) {
        var toggle = new TogleElement(this.node);
        this.widget = toggle;
        this.refresh = () -> {
            T value = this.option.get();
            toggle.setChecked(Boolean.TRUE.equals(value));
            this.display(value, tooltip);
        };
        this.refresh.run();
        toggle.onChange(checked -> {
            for (T value : values.valueListSupplier().getSelectedList()) {
                if (Boolean.valueOf(checked).equals(value)) {
                    this.commitChoice(value, values, onValueChanged);
                    break;
                }
            }
            this.refresh.run();
        });
        return toggle;
    }

    private SliderElement createListSlider(
        Supplier<List<T>> values,
        OptionInstance.CycleableValueSet<T> cycle,
        OptionInstance.TooltipSupplier<T> tooltip,
        OptionInstance.ValueUpdateListener<? super T> onValueChanged
    ) {
        var slider = new SliderElement(this.node);
        this.widget = slider;
        class Choices {
            private List<T> current = List.of();

            void refresh() {
                List<T> available = values.get();
                T value = OptionWidgetBinding.this.option.get();
                if (available.isEmpty()) available = List.of(value);
                OptionWidgetBinding.this.syncing = true;
                try {
                    if (!this.current.equals(available)) {
                        this.current = List.copyOf(available);
                        slider.setList(this.current.stream().map(option.toString).map(Component::getString).toList());
                    }
                    int index = this.current.indexOf(value);
                    if (index >= 0) slider.setSelectedIndex(index);
                    OptionWidgetBinding.this.display(value, tooltip);
                } finally {
                    OptionWidgetBinding.this.syncing = false;
                }
            }
        }
        var choices = new Choices();
        this.refresh = choices::refresh;
        this.refresh.run();
        slider.onChange(ignored -> {
            if (this.syncing) return;
            this.commitChoice(choices.current.get(slider.selectedIndex()), cycle, onValueChanged);
            this.refresh.run();
        });
        return slider;
    }

    private SliderElement createRangeSlider(
        OptionInstance.SliderableValueSet<T> range,
        OptionInstance.TooltipSupplier<T> tooltip,
        OptionInstance.ValueUpdateListener<? super T> onValueChanged
    ) {
        var slider = new SliderElement(this.node);
        this.widget = slider;
        slider.setRange(0.0, 1.0);
        if (range instanceof OptionInstance.IntRangeBase ints && ints.maxInclusive() > ints.minInclusive()) {
            slider.setStep(1.0 / (ints.maxInclusive() - (double)ints.minInclusive()));
        }
        slider.setFocusAdjustment(direction -> {
            T current = range.fromSliderValue(slider.value());
            var adjacent = direction < 0 ? range.previous(current) : range.next(current);
            if (adjacent.isEmpty()) return false;

            adjacent.flatMap(range::validateValue)
                .filter(value -> !Objects.equals(value, current))
                .ifPresent(value -> slider.setValue(range.toSliderValue(value)));
            return true;
        });
        class RangeValue {
            private long applyAt;

            void refresh() {
                if (this.applyAt != 0) {
                    if (Util.getMillis() >= this.applyAt) this.apply();
                    return;
                }
                T value = OptionWidgetBinding.this.option.get();
                OptionWidgetBinding.this.syncing = true;
                try {
                    slider.setValue(range.toSliderValue(value));
                    OptionWidgetBinding.this.display(value, tooltip);
                } finally {
                    OptionWidgetBinding.this.syncing = false;
                }
            }

            void changed() {
                if (OptionWidgetBinding.this.syncing) return;
                this.applyAt = Util.getMillis() + SLIDER_APPLY_DELAY_MS;
                if (range.applyValueImmediately()) this.apply();
                else OptionWidgetBinding.this.display(range.fromSliderValue(slider.value()), tooltip);
            }

            void apply() {
                if (this.applyAt == 0) return;
                this.applyAt = 0;
                T value = range.fromSliderValue(slider.value());
                if (!Objects.equals(value, OptionWidgetBinding.this.option.get())) {
                    OptionWidgetBinding.this.option.set(value);
                    onValueChanged.valueChanged(OptionWidgetBinding.this.option.get());
                }
                this.refresh();
            }
        }
        var value = new RangeValue();
        this.refresh = value::refresh;
        this.applyPending = value::apply;
        this.refresh.run();
        slider.onChange(ignored -> value.changed());
        return slider;
    }

    private void commitChoice(
        T value, OptionInstance.CycleableValueSet<T> cycle, OptionInstance.ValueUpdateListener<? super T> onValueChanged
    ) {
        if (cycle == null) {
            this.option.set(value);
        } else {
            cycle.valueSetter().set(this.option, value);
        }
        this.options.save();
        onValueChanged.valueChanged(this.option.get());
    }

    private void display(T value, OptionInstance.TooltipSupplier<T> tooltip) {
        Component label = this.option.toString.apply(value);
        boolean includesCaption = label.getContents() instanceof TranslatableContents contents
            && (contents.getKey().equals("options.generic_value")
                || (contents.getArgs().length > 0 && this.option.caption.equals(contents.getArgs()[0])));
        if (!includesCaption) {
            label = Options.genericValueLabel(this.option.caption, label);
        }
        this.widget.setMessage(label);
        this.widget.setTooltip(tooltip.apply(value));
    }
}
