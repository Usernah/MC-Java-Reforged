package net.jr.client.compat.immersive_aircraft;

import static net.jr.api.client.input.GamepadDigitalInput.*;

import immersive_aircraft.client.KeyBindings;
import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.entity.AirplaneEntity;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.network.c2s.SeatChangeMessage;
import java.util.Map;
import net.jr.api.client.input.GamepadAxis;
import net.jr.api.client.input.GamepadDigitalInput;
import net.jr.client.input.InputApi;
import net.jr.client.input.binding.GamepadInputChord;
import net.jr.client.input.binding.ModKeyBindings;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class AircraftControls {
    private static final String PREFIX = "key.immersive_aircraft.";
    private static final String CONTROL = PREFIX + "fallback_control_";
    public static final KeyMapping NEXT_SEAT = new KeyMapping(
        "key.java_reforged.aircraft_next_seat", GLFW.GLFW_KEY_UNKNOWN, ModKeyBindings.CATEGORY_GAMEPLAY
    ) {
        @Override
        public Component getDisplayName() {
            var language = Minecraft.getInstance().getLanguageManager().getSelected();
            return Component.translatableWithFallback(getName(), language.startsWith("es_") ? "Cambiar de asiento" : "Next seat");
        }
    };

    private AircraftControls() {
    }

    public static void defaults(Map<String, GamepadInputChord> bindings) {
        bindings.put(CONTROL + "left", GamepadInputChord.of(STICK_LEFT_MOVE_LEFT));
        bindings.put(CONTROL + "right", GamepadInputChord.of(STICK_LEFT_MOVE_RIGHT));
        bindings.put(CONTROL + "forward", GamepadInputChord.of(STICK_LEFT_MOVE_UP));
        bindings.put(CONTROL + "backward", GamepadInputChord.of(STICK_LEFT_MOVE_DOWN));
        bindings.put(CONTROL + "push", GamepadInputChord.of(STICK_LEFT_MOVE_UP));
        bindings.put(CONTROL + "pull", GamepadInputChord.of(STICK_LEFT_MOVE_DOWN));
        bindings.put(CONTROL + "up", GamepadInputChord.of(TRIGGER_RIGHT));
        bindings.put(CONTROL + "down", GamepadInputChord.of(BUTTON_DOWN));
        bindings.put(CONTROL + "throttle_up", GamepadInputChord.of(TRIGGER_RIGHT));
        bindings.put(CONTROL + "throttle_down", GamepadInputChord.of(BUTTON_DOWN));
        bindings.put(PREFIX + "fallback_use", GamepadInputChord.of(TRIGGER_LEFT));
        bindings.put(PREFIX + "dismount", GamepadInputChord.of(BUTTON_RIGHT));
        bindings.put(PREFIX + "boost", GamepadInputChord.of(BUTTON_LEFT));
        bindings.put(PREFIX + "mouse_control", GamepadInputChord.of(DPAD_UP));
        bindings.put(PREFIX + "free_look", GamepadInputChord.of(DPAD_DOWN));
        bindings.put(NEXT_SEAT.getName(), GamepadInputChord.of(DPAD_RIGHT));
    }

    public static boolean isFlightKey(KeyMapping key) {
        return key == NEXT_SEAT || key.getName().startsWith(PREFIX);
    }

    public static VehicleEntity vehicle() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.getVehicle() instanceof VehicleEntity vehicle ? vehicle : null;
    }

    public static boolean active(KeyMapping key, VehicleEntity vehicle) {
        if (key == NEXT_SEAT) return vehicle.getPassengerSpace() > 1;
        if (key == KeyBindings.dismount) return true;
        if (key == KeyBindings.use) return vehicle instanceof immersive_aircraft.entity.InventoryVehicleEntity;
        if (vehicle.getControllingPassenger() != Minecraft.getInstance().player) return false;
        if (airplane(key)) return vehicle instanceof AirplaneEntity;
        if (vertical(key)) return !(vehicle instanceof AirplaneEntity);
        return true;
    }

    private static boolean airplane(KeyMapping key) {
        return key == KeyBindings.throttleUp || key == KeyBindings.throttleDown
            || key == KeyBindings.pull || key == KeyBindings.push;
    }

    private static boolean vertical(KeyMapping key) {
        return key == KeyBindings.forward || key == KeyBindings.backward || key == KeyBindings.up || key == KeyBindings.down;
    }

    public static boolean exclusive(KeyMapping first, KeyMapping second) {
        return airplane(first) && vertical(second) || vertical(first) && airplane(second);
    }

    public static boolean consumes(KeyMapping mapping, VehicleEntity vehicle) {
        var chord = InputApi.binding(mapping);
        if (chord == null) return false;
        for (var action : KeyBindings.list) {
            if (active(action, vehicle) && chord.equals(InputApi.binding(action))) return true;
        }
        return chord.equals(InputApi.binding(NEXT_SEAT)) && active(NEXT_SEAT, vehicle);
    }

    public static void changeSeat(LocalPlayer player) {
        while (NEXT_SEAT.consumeClick()) {
            if (Minecraft.getInstance().gui.screen() != null || !(player.getVehicle() instanceof VehicleEntity vehicle)) continue;
            int seats = vehicle.getPassengerSpace();
            int current = vehicle.getSeatIndex(player);
            if (current < 0) continue;
            for (int step = 1; step < seats; step++) {
                int seat = (current + step) % seats;
                if (vehicle.getPassengerInSeat(seat) == null) {
                    NetworkHandler.sendToServer(new SeatChangeMessage(vehicle.getId(), seat));
                    return;
                }
            }
        }
    }

    public static float strength(KeyMapping mapping) {
        var chord = InputApi.binding(mapping);
        if (chord == null || !InputApi.isBindingApplied(mapping)) return 0;
        float strength = 1;
        for (GamepadDigitalInput input : chord.inputs()) {
            float value = switch (input) {
                case STICK_LEFT_MOVE_UP -> -InputApi.axis(GamepadAxis.LEFT_STICK_Y, 0.2F);
                case STICK_LEFT_MOVE_DOWN -> InputApi.axis(GamepadAxis.LEFT_STICK_Y, 0.2F);
                case STICK_LEFT_MOVE_LEFT -> -InputApi.axis(GamepadAxis.LEFT_STICK_X, 0.2F);
                case STICK_LEFT_MOVE_RIGHT -> InputApi.axis(GamepadAxis.LEFT_STICK_X, 0.2F);
                case STICK_RIGHT_MOVE_UP -> -InputApi.axis(GamepadAxis.RIGHT_STICK_Y, 0.2F);
                case STICK_RIGHT_MOVE_DOWN -> InputApi.axis(GamepadAxis.RIGHT_STICK_Y, 0.2F);
                case STICK_RIGHT_MOVE_LEFT -> -InputApi.axis(GamepadAxis.RIGHT_STICK_X, 0.2F);
                case STICK_RIGHT_MOVE_RIGHT -> InputApi.axis(GamepadAxis.RIGHT_STICK_X, 0.2F);
                case TRIGGER_LEFT -> InputApi.axis(GamepadAxis.TRIGGER_LEFT, 0.05F);
                case TRIGGER_RIGHT -> InputApi.axis(GamepadAxis.TRIGGER_RIGHT, 0.05F);
                default -> 1;
            };
            strength = Math.min(strength, value);
        }
        return Math.clamp(strength, 0.0F, 1.0F);
    }
}
