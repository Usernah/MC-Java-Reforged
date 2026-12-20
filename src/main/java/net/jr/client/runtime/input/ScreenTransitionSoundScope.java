package net.jr.client.runtime.input;

public final class ScreenTransitionSoundScope {
    private static int activeScopes;

    private ScreenTransitionSoundScope() {
    }

    public static synchronized Scope open() {
        activeScopes++;
        return new Scope();
    }

    public static synchronized boolean isActive() {
        return activeScopes > 0;
    }

    private static synchronized void closeScope() {
        if (activeScopes > 0) {
            activeScopes--;
        }
    }

    public static final class Scope implements AutoCloseable {
        private boolean closed;

        private Scope() {
        }

        @Override
        public void close() {
            synchronized (ScreenTransitionSoundScope.class) {
                if (this.closed) {
                    return;
                }
                this.closed = true;
                closeScope();
            }
        }
    }
}
