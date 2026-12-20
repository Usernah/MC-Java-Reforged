package net.jr.screens.options;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.jr.api.client.ui.DslScreen;
import net.jr.client.components.widgets.Button;
import net.jr.client.ui.dsl.UiDocumentManager;
import net.jr.client.ui.options.OptionWidgetBinding;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

public abstract class DslOptionsScreen extends OptionsSubScreen implements DslScreen {
    private final List<OptionWidgetBinding<?>> bindings = new ArrayList<>();
    private final List<OptionInstance<?>> vanillaOptions = new ArrayList<>();
    private final Map<String, AbstractWidget> widgets = new LinkedHashMap<>();
    private boolean dslActive;

    protected DslOptionsScreen(Screen lastScreen, Options options, Component title) {
        super(lastScreen, options, title);
    }

    @Override
    protected final void init() {
        this.flushOptions();
        this.bindings.clear();
        this.widgets.clear();
        this.dslActive = UiDocumentManager.getInstance().isCompiled(this.dslFile());
        if (!this.dslActive) {
            super.init();
            return;
        }
        this.list = null;
        this.populateOptions();
        var done = this.dsl("done");
        if (done.isPresent()) new Button(done).onPress(button -> this.onClose());
    }

    protected abstract void populateOptions();

    protected final boolean usesDsl() {
        return this.dslActive;
    }

    protected final Button bindButton(String id, Button.OnPress action) {
        var node = this.dsl(id);
        return node.isPresent() ? new Button(node).onPress(action) : null;
    }

    @Override
    protected final void addOptions() {
        this.vanillaOptions.clear();
        this.populateOptions();
        this.list.addSmall(this.vanillaOptions.toArray(OptionInstance<?>[]::new));
    }

    protected final <T> void addOption(String id, OptionInstance<T> option) {
        if (!this.dslActive) {
            this.vanillaOptions.add(option);
            return;
        }
        var node = this.dsl(id);
        if (!node.isPresent()) return;
        var binding = new OptionWidgetBinding<>(node, option, this.options);
        this.widgets.put(id, binding.create());
        this.bindings.add(binding);
    }

    protected final AbstractWidget optionWidget(String id, OptionInstance<?> option) {
        return this.dslActive ? this.widgets.get(id) : this.list == null ? null : this.list.findOption(option);
    }

    @Override
    protected void repositionElements() {
        if (this.dslActive) this.rebuildWidgets();
        else super.repositionElements();
    }

    @Override
    public void tick() {
        super.tick();
        for (var binding : List.copyOf(this.bindings)) binding.tick();
    }

    @Override
    public void removed() {
        this.flushOptions();
        super.removed();
    }

    protected final void flushOptions() {
        for (var binding : List.copyOf(this.bindings)) binding.flush();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (this.dslActive) this.extractDslBackground(graphics, mouseX, mouseY, partialTick);
        else super.extractBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (this.dslActive) {
            this.extractDslContent(graphics, mouseX, mouseY, partialTick);
            this.extractDslForeground(graphics, mouseX, mouseY, partialTick);
        } else {
            super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }
    }
}
