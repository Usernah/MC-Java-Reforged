package net.jr.client.ui.screen;

import net.jr.api.client.ui.UiScreenFile;

public interface DslScreenBridge {
    boolean javaReforged$isFirstWidgetFrame();

    DslScreenContext javaReforged$dslContext(UiScreenFile file);

    void javaReforged$closeDslContext();

    /** Peek without instantiating a context (used by neutral inspection tools). */
    DslScreenContext javaReforged$peekDslContext();
}
