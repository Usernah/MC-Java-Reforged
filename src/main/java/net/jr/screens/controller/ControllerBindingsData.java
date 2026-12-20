package net.jr.screens.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.jr.client.input.binding.GamepadBindingRegistry;
import net.jr.client.ui.hint.glyph.GamepadGlyphComponents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.network.chat.Component;

final class ControllerBindingsData {
    private static final String WAITING = "controls.java_reforged.waiting_short";
    private static final String UNBOUND = "controls.java_reforged.unbound_short";

    static List<Map<String, ?>> rows(ControllerBindingsScreen screen, Options options) {
        var registry = GamepadBindingRegistry.get();
        boolean gamepad = screen.isGamepadMode();
        var mappings = gamepad ? registry.sortedGamepadKeyMappings(options) : registry.sortedKeyboardKeyMappings(options);
        List<Map<String, ?>> rows = new ArrayList<>();
        KeyMapping.Category category = null;
        for (KeyMapping mapping : mappings) {
            if (!mapping.getCategory().equals(category)) {
                category = mapping.getCategory();
                rows.add(row("category", category.label().getString(), "", "", false, () -> {}));
            }

            String name = mapping.getDisplayName().getString();
            KeyMapping selected = gamepad ? screen.getSelectedControllerKey() : screen.selectedKey;
            String assignment = selected == mapping
                ? Component.translatable(WAITING).getString()
                : (gamepad ? gamepadAssignment(registry, mapping) : mapping.getTranslatedKeyMessage()).getString();
            String conflict = gamepad ? gamepadConflict(registry, mapping) : keyboardConflict(mapping, options);
            rows.add(row("binding", name, assignment, conflict, true, () -> {
                if (gamepad) screen.beginGamepadSelection(mapping);
                else screen.beginKeyboardSelection(mapping);
            }));
            rows.add(row("reset", Component.translatable("controls.reset").getString(), "", "",
                gamepad ? !registry.isDefault(mapping) : !mapping.isDefault(), () -> screen.resetBinding(mapping)));
        }
        return List.copyOf(rows);
    }

    private static Map<String, ?> row(String kind, String label, String assignment, String conflict,
                                     boolean enabled, Runnable action) {
        return Map.of("kind", kind, "label", label, "assignment", assignment, "conflict", conflict,
            "enabled", enabled, "action", action);
    }

    private static Component gamepadAssignment(GamepadBindingRegistry registry, KeyMapping mapping) {
        var binding = registry.getBinding(mapping);
        return binding == null ? Component.translatable(UNBOUND) : GamepadGlyphComponents.current().chord(binding);
    }

    private static String gamepadConflict(GamepadBindingRegistry registry, KeyMapping mapping) {
        return registry.hasConflict(mapping) ? duplicateMessage(registry.describeConflictNames(mapping)) : "";
    }

    private static String keyboardConflict(KeyMapping mapping, Options options) {
        if (mapping.isUnbound()) return "";
        List<String> conflicts = new ArrayList<>();
        for (KeyMapping other : options.keyMappings) {
            if ((other != mapping && mapping.same(other)) || other.hasKeyModifierConflict(mapping)) {
                conflicts.add(other.getDisplayName().getString());
            }
        }
        return conflicts.isEmpty() ? "" : duplicateMessage(Component.literal(String.join(", ", conflicts)));
    }

    private static String duplicateMessage(Component conflicts) {
        return Component.translatable("controls.keybinds.duplicateKeybinds", conflicts).getString();
    }
}
