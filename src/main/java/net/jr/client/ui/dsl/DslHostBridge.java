package net.jr.client.ui.dsl;

import net.jr.client.components.widgets.JavaBaseWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;


public interface DslHostBridge {
    void javaReforged$addDslWidget(JavaBaseWidget widget);

    void javaReforged$extractBlurredBackground(GuiGraphicsExtractor graphics);
}
