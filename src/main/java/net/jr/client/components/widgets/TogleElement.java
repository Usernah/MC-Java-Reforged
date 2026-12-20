package net.jr.client.components.widgets;

import java.util.function.Consumer;
import net.jr.client.ui.dsl.DslNode;
import net.jr.client.ui.dsl.UiDslKind;

public final class TogleElement extends Button {
    public static final UiDslKind<TogleElement> DSL = new UiDslKind<>("toggle", TogleElement.class);

    private boolean checked;
    private Consumer<Boolean> onChange = ignored -> {};

    public TogleElement(DslNode node) {
        super(node, DSL);
    }

    public boolean isChecked() {
        return this.checked;
    }

    public void setChecked(boolean checked) {
        this.checked = checked;
    }

    public void onChange(Consumer<Boolean> onChange) {
        this.onChange = onChange;
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        if (this.isActive() && this.visible()) {
            this.setChecked(!this.checked);
            this.onChange.accept(this.checked);
        }
    }

    @Override
    protected Object resolveDslProperty(String name) {
        return name.equals("checked") ? this.isChecked() : super.resolveDslProperty(name);
    }
}
