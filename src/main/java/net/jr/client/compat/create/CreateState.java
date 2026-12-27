package net.jr.client.compat.create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles.Lookup;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.List;
import net.jr.api.client.local.Client;
import net.jr.client.runtime.slot.ClientSlots;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;

public final class CreateState {
    private static final List<Handler> HANDLERS = new ArrayList<>();
    private static int active;

    private CreateState() {}

    public static synchronized void register(Lookup lookup, String names) {
        try {
            HANDLERS.add(new Handler(lookup, names.split(",")));
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    public static <T> void forEachPlayer(T event, Operation<Void> original) {
        var current = Client.currentOrNull();
        for (var client : Client.all()) {
            if (client.level() == null || client.player() == null) continue;
            if (current == client) {
                original.call(event);
            } else {
                client.slot().runForSlot(() -> {
                    original.call(event);
                });
            }
        }
    }

    public static Camera mainCamera(GameRenderer renderer) {
        var client = Client.currentOrNull();
        return client == null ? renderer.mainCamera() : client.camera();
    }

    public static Entity getCameraEntity(Minecraft minecraft) {
        var client = Client.currentOrNull();
        if (client == null) return minecraft.getCameraEntity();
        var camera = client.cameraEntity();
        return camera != null ? camera : client.player();
    }

    public static int active() {
        return active;
    }

    public static synchronized void select(int slot) {
        int previous = active;
        if (slot == previous) return;
        int count = 0;
        try {
            while (count < HANDLERS.size()) {
                HANDLERS.get(count).swap(previous, slot);
                count++;
            }
            active = slot;
        } catch (Throwable failure) {
            while (count > 0) {
                HANDLERS.get(--count).restore(previous);
            }
            throw new IllegalStateException("Cannot bind Create to player " + slot, failure);
        }
    }

    public static synchronized void release(int slot) {
        for (Handler handler : HANDLERS) {
            handler.views[slot] = null;
            if (slot == active) {
                try {
                    handler.swap(slot, slot);
                } catch (Throwable failure) {
                    throw new IllegalStateException("Cannot reset Create for player " + slot, failure);
                } finally {
                    handler.views[slot] = null;
                }
            }
        }
    }

    private static final class Handler {
        private final VarHandle[] fields;
        private final Object[][] views = new Object[ClientSlots.MAX_SLOTS][];
        private final MethodHandle initialize;
        private final MethodHandle[] factories;
        private final Object[] empty;

        Handler(Lookup lookup, String[] names) throws ReflectiveOperationException {
            Class<?> owner = lookup.lookupClass();
            fields = new VarHandle[names.length];
            empty = new Object[names.length];
            boolean singletons = owner.getName().equals("com.simibubi.create.CreateClient")
                || owner.getName().endsWith(".FrameUniforms");
            initialize = singletons ? null : lookup.findStatic(owner, "javaReforged$initializeView", MethodType.methodType(void.class));
            factories = singletons ? new MethodHandle[names.length] : null;
            for (int i = 0; i < fields.length; i++) {
                var field = owner.getDeclaredField(names[i]);
                fields[i] = lookup.unreflectVarHandle(field);
                if (field.getType().isPrimitive()) empty[i] = Array.get(Array.newInstance(field.getType(), 1), 0);
                if (singletons && !field.getType().isPrimitive()) {
                    factories[i] = lookup.findConstructor(field.getType(), MethodType.methodType(void.class));
                }
                if (names[i].equals("firstWrite")) empty[i] = true;
            }
        }

        void swap(int from, int to) throws Throwable {
            if (views[from] == null) views[from] = new Object[fields.length];
            for (int i = 0; i < fields.length; i++) views[from][i] = fields[i].get();
            if (from != to && views[to] != null) {
                restore(to);
                return;
            }
            try {
                for (int i = 0; i < fields.length; i++) {
                    fields[i].set(factories == null || factories[i] == null ? empty[i] : factories[i].invoke());
                }
                if (initialize != null) initialize.invokeExact();
            } catch (Throwable failure) {
                restore(from);
                throw failure;
            }
        }

        void restore(int slot) {
            for (int i = 0; i < fields.length; i++) fields[i].set(views[slot][i]);
        }
    }
}
