package net.jr.client.runtime.bridge;

import net.jr.client.runtime.render.state.ViewportBlurState;

public interface ViewportBlurAccess {
    ViewportBlurState javaReforged$viewportBlurState();

    boolean javaReforged$hasBlurBoundary();
}
