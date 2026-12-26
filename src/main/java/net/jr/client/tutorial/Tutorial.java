package net.jr.client.tutorial;

import java.time.Duration;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.jr.Java_reforged;
import net.jr.api.client.render.glyph.Glyphs;
import net.jr.api.client.input.InputMode;
import net.jr.client.input.InputApi;
import net.jr.client.ui.hint.glyph.GlyphThemeChoice;
import net.jr.client.runtime.client.ClientInstance;
import net.jr.client.ui.hint.glyph.GamepadGlyphComponents;
import net.jr.client.ui.hint.glyph.KeyboardMouseGlyphResolver;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public record Tutorial(
    String id, Predicate<ClientInstance> trigger, @Nullable Text invitation, List<Step> steps, Duration invitationDelay,
    Presentation presentation
) {
    private static final Duration DEFAULT_PROMPT_DELAY = Duration.ofSeconds(2);
    private static final long DEFAULT_AUTO_ADVANCE_MS = 4_000L;

    public Tutorial(String id, Predicate<ClientInstance> trigger, @Nullable Text invitation, List<Step> steps) {
        this(id, trigger, invitation, steps, DEFAULT_PROMPT_DELAY, Presentation.PRIORITY);
    }

    public Tutorial(String id, Predicate<ClientInstance> trigger, @Nullable Text invitation, List<Step> steps,
                    Duration invitationDelay) {
        this(id, trigger, invitation, steps, invitationDelay, Presentation.PRIORITY);
    }

    public Tutorial(String id, Predicate<ClientInstance> trigger, @Nullable Text invitation, List<Step> steps,
                    Presentation presentation) {
        this(id, trigger, invitation, steps, DEFAULT_PROMPT_DELAY, presentation);
    }

    public Tutorial {
        steps = List.copyOf(steps);
        if (presentation == null) {
            throw new NullPointerException("presentation");
        }
        if (steps.isEmpty()) {
            throw new IllegalArgumentException("A tutorial requires at least one step");
        }
        if (invitationDelay.isNegative()) {
            throw new IllegalArgumentException("Tutorial invitation delay cannot be negative");
        }
    }

    public static Text text(String key, Argument... arguments) {
        return new Text(key, List.of(arguments));
    }

    public static Argument glyph(Supplier<KeyMapping> action) {
        return () -> {
            KeyMapping mapping = action.get();
            if (GlyphThemeChoice.hintMode() == InputMode.GAMEPAD) {
                var binding = InputApi.binding(mapping);
                return binding == null
                    ? Component.translatable("tutorial.java_reforged.unbound")
                    : GamepadGlyphComponents.current().chord(binding);
            }
            var keys = KeyboardMouseGlyphResolver.glyphs(mapping);
            if (keys.isEmpty()) {
                return mapping.getTranslatedKeyMessage();
            }
            var component = Component.empty();
            for (var key : keys) {
                if (!component.getSiblings().isEmpty()) {
                    component.append(" + ");
                }
                component.append(Glyphs.component(Java_reforged.MODID, "controls", key.name()));
            }
            return component;
        };
    }

    public static Step objective(Text text, Goal goal) {
        return new Step(text, goal, null, Advance.AUTOMATIC, 0L);
    }

    public static Step page(Text text) {
        return new Step(text, null, null, Advance.TIMED, DEFAULT_AUTO_ADVANCE_MS);
    }

    @FunctionalInterface
    public interface Argument {
        Component resolve();
    }

    public record Text(String key, List<Argument> arguments) {
        public Text {
            arguments = List.copyOf(arguments);
        }

        public Component resolve() {
            return Component.translatable(this.key, this.arguments.stream().map(Argument::resolve).toArray());
        }
    }

    @FunctionalInterface
    public interface Goal {
        Progress begin(ClientInstance client);
    }

    @FunctionalInterface
    public interface Progress {
        int current();

        default int target() {
            return 1;
        }

        default void tick(ClientInstance client) {
        }

        default void blockBroken(BlockState block) {
        }

        default void crafted(ItemStack result, Container ingredients) {
        }

        default void jumped() {
        }
    }

    public enum Advance {
        AUTOMATIC,
        ACCEPT,
        TIMED
    }

    public enum Presentation {
        PRIORITY,
        STACKABLE
    }

    public record Step(Text text, @Nullable Goal goal, @Nullable Text completedText, Advance advance, long delayMs) {
        public Step onCompleted(Text message) {
            return new Step(this.text, this.goal, message, this.advance, this.delayMs);
        }

        public Step advanceOnAccept() {
            return this.advanceOnAccept(DEFAULT_PROMPT_DELAY);
        }

        public Step advanceOnAccept(Duration delay) {
            if (delay.isNegative()) {
                throw new IllegalArgumentException("Tutorial confirmation delay cannot be negative");
            }
            return new Step(this.text, this.goal, this.completedText, Advance.ACCEPT, delay.toMillis());
        }

        public Step advanceAfter(Duration duration) {
            long delay = duration.toMillis();
            if (delay <= 0L) {
                throw new IllegalArgumentException("Tutorial text duration must be positive");
            }
            return new Step(this.text, this.goal, this.completedText, Advance.TIMED, delay);
        }
    }
}
