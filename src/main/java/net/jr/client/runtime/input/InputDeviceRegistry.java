package net.jr.client.runtime.input;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.jr.Java_reforged;
import net.jr.api.client.input.IGamepad;
import net.jr.api.client.input.IInputDevice;
import net.jr.api.client.input.IInputDeviceRegistry;
import net.jr.api.client.input.IKeyboardMouse;
import net.jr.client.input.sdl.SdlGamepad;

public final class InputDeviceRegistry implements ManagedInputDeviceRegistry {
    private final Set<SdlGamepadDevice> sdlDevices = new HashSet<>();
    private final Map<String, SdlGamepadDevice> logicalDevices = new HashMap<>();
    private final Set<String> reportedAliases = new HashSet<>();
    private final IKeyboardMouse keyboardMouse = new KeyboardMouseDevice();

    @Override
    public List<IInputDevice> devices() {
        List<IInputDevice> result = new ArrayList<>();
        result.add(this.keyboardMouse);
        result.addAll(this.gamepads());
        return List.copyOf(result);
    }

    @Override
    public synchronized List<IGamepad> gamepads() {
        List<Long> endpointIds = SdlGamepad.deviceIds();
        List<List<Long>> groups = groups(endpointIds);
        List<IGamepad> result = new ArrayList<>(groups.size());
        Set<SdlGamepadDevice> claimed = new HashSet<>();
        Map<String, SdlGamepadDevice> activeMappings = new HashMap<>();

        for (List<Long> group : groups) {
            long preferredEndpoint = preferredEndpoint(group);
            String logicalKey = logicalKey(group);
            SdlGamepadDevice device = this.findExisting(group, logicalKey, claimed);
            if (device == null) {
                device = new SdlGamepadDevice(preferredEndpoint);
                this.sdlDevices.add(device);
            } else {
                device.useEndpoint(preferredEndpoint);
            }
            claimed.add(device);
            activeMappings.put(logicalKey, device);
            result.add(device);
            this.reportAliases(logicalKey, group, preferredEndpoint);
        }
        this.logicalDevices.entrySet().removeIf(entry ->
            claimed.contains(entry.getValue())
                && activeMappings.get(entry.getKey()) != entry.getValue()
        );
        this.logicalDevices.putAll(activeMappings);
        return List.copyOf(result);
    }

    @Override
    public IKeyboardMouse keyboardMouse() {
        return this.keyboardMouse;
    }

    synchronized SdlGamepadDevice sdlDevice(long endpointId) {
        List<List<Long>> currentGroups = groups(SdlGamepad.deviceIds());
        List<Long> matchingGroup = currentGroups.stream()
            .filter(group -> group.contains(endpointId))
            .findFirst()
            .orElse(List.of(endpointId));
        this.gamepads();
        SdlGamepadDevice logical = this.logicalDevices.get(logicalKey(matchingGroup));
        if (logical != null) {
            return logical;
        }
        SdlGamepadDevice fallback = new SdlGamepadDevice(endpointId);
        this.sdlDevices.add(fallback);
        this.logicalDevices.put(logicalKey(matchingGroup), fallback);
        return fallback;
    }

    @Override
    public synchronized void evictDisconnectedExcept(Set<IGamepad> retained) {
        this.sdlDevices.removeIf(device -> !device.connected() && !retained.contains(device));
        this.logicalDevices.values().removeIf(device -> !this.sdlDevices.contains(device));
    }

    private SdlGamepadDevice findExisting(
        List<Long> group,
        String logicalKey,
        Set<SdlGamepadDevice> claimed
    ) {
        for (SdlGamepadDevice device : this.sdlDevices) {
            if (!claimed.contains(device) && group.contains(device.deviceId())) {
                return device;
            }
        }
        SdlGamepadDevice keyed = this.logicalDevices.get(logicalKey);
        return keyed != null && !claimed.contains(keyed) ? keyed : null;
    }

    private void reportAliases(String logicalKey, List<Long> group, long preferredEndpoint) {
        if (group.size() < 2 || !this.reportedAliases.add(logicalKey + group)) {
            return;
        }
        Java_reforged.LOGGER.info(
            "[SplitSDL] Collapsed duplicate gamepad endpoints {} into logical device '{}'; active instance={}",
            group,
            logicalKey,
            preferredEndpoint
        );
    }

    private static List<List<Long>> groups(List<Long> endpointIds) {
        List<List<Long>> groups = new ArrayList<>();
        for (long endpointId : endpointIds) {
            String serial = normalizedSerial(endpointId);
            long steamHandle = SdlGamepad.steamHandle(endpointId);
            List<List<Long>> matching = groups.stream()
                .filter(group -> group.stream().anyMatch(existing -> samePhysicalEndpoint(
                    existing, serial, steamHandle
                )))
                .toList();
            if (matching.isEmpty()) {
                List<Long> group = new ArrayList<>();
                group.add(endpointId);
                groups.add(group);
                continue;
            }
            List<Long> target = matching.getFirst();
            target.add(endpointId);
            for (int index = 1; index < matching.size(); index++) {
                List<Long> merged = matching.get(index);
                target.addAll(merged);
                groups.remove(merged);
            }
        }
        return groups;
    }

    private static boolean samePhysicalEndpoint(long existing, String serial, long steamHandle) {
        String existingSerial = normalizedSerial(existing);
        if (!serial.isBlank() && serial.equals(existingSerial)) {
            return true;
        }
        long existingSteamHandle = SdlGamepad.steamHandle(existing);
        return steamHandle != 0L && steamHandle == existingSteamHandle;
    }

    private static String logicalKey(List<Long> group) {
        for (long endpoint : group) {
            String serial = normalizedSerial(endpoint);
            if (!serial.isBlank()) {
                return "serial:" + serial;
            }
        }
        for (long endpoint : group) {
            long steamHandle = SdlGamepad.steamHandle(endpoint);
            if (steamHandle != 0L) {
                return "steam:" + Long.toUnsignedString(steamHandle);
            }
        }
        return "endpoint:" + group.getFirst();
    }

    private static long preferredEndpoint(List<Long> group) {
        return group.stream().max(Comparator
            .comparingInt(InputDeviceRegistry::transportPriority)
            .thenComparingLong(value -> -value)
        ).orElseThrow();
    }

    private static int transportPriority(long endpoint) {
        String path = SdlGamepad.path(endpoint).toUpperCase(Locale.ROOT);
        if (path.contains("00001124-0000-1000-8000-00805F9B34FB")
            || path.contains("BTH\\") || path.contains("BLUETOOTH")) {
            return 1;
        }
        return 2;
    }

    private static String normalizedSerial(long endpoint) {
        String serial = SdlGamepad.serial(endpoint);
        if (serial == null) {
            return "";
        }
        String normalized = serial.replaceAll("[^A-Za-z0-9]", "")
            .toLowerCase(Locale.ROOT);
        return normalized.isBlank() || normalized.chars().allMatch(character -> character == '0')
            ? ""
            : normalized;
    }
}
