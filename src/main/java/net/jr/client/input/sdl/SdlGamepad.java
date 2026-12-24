package net.jr.client.input.sdl;

import dev.isxander.sdl3java.api.SdlInit;
import dev.isxander.sdl3java.api.SdlSubSystemConst;
import dev.isxander.sdl3java.api.error.SdlError;
import dev.isxander.sdl3java.api.events.SDL_EventType;
import dev.isxander.sdl3java.api.events.SDL_eventaction;
import dev.isxander.sdl3java.api.events.SdlEventTypes;
import dev.isxander.sdl3java.api.events.SdlEvents;
import dev.isxander.sdl3java.api.gamepad.SDL_Gamepad;
import dev.isxander.sdl3java.api.gamepad.SDL_GamepadButton;
import dev.isxander.sdl3java.api.gamepad.SdlGamepadPropsConst;
import dev.isxander.sdl3java.api.hints.SdlHintConsts;
import dev.isxander.sdl3java.api.hints.SdlHints;
import dev.isxander.sdl3java.api.joystick.SDL_Joystick;
import dev.isxander.sdl3java.api.joystick.SDL_JoystickID;
import dev.isxander.sdl3java.api.joystick.SdlJoystick;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;

import dev.isxander.sdl3java.api.properties.SdlProperties;
import net.jr.Java_reforged;
import net.jr.api.client.input.GamepadAxis;
import net.jr.api.client.input.GamepadDigitalInput;
import net.jr.api.client.input.GamepadIdentity;
import net.jr.api.platform.Platform;
import net.jr.client.input.gamepad.RawGamepadInput;
import net.jr.client.input.gamepad.RawGamepadInputPress;
import net.minecraft.client.Minecraft;

public final class SdlGamepad {
    private static final String BACKEND_MODE = System.getProperty("split.sdlBackend", "automatic")
        .trim()
        .toLowerCase(Locale.ROOT);
    private static final String HINT_JOYSTICK_GAMEINPUT = "SDL_JOYSTICK_GAMEINPUT";
    private static final String HINT_JOYSTICK_GAMEINPUT_RAW = "SDL_JOYSTICK_GAMEINPUT_RAW";
    private static final String HINT_JOYSTICK_HIDAPI_GIP = "SDL_JOYSTICK_HIDAPI_GIP";
    private static final String HINT_JOYSTICK_HIDAPI_GAMESIR = "SDL_JOYSTICK_HIDAPI_GAMESIR";
    private static final long EVENT_POLL_INTERVAL_MS = 8L;
    private static final int MAX_EVENTS_PER_POLL = 64;
    private static final long DEVICE_SETTLE_DELAY_MS = 1200L;
    private static final long INVENTORY_SCAN_INTERVAL_MS = 2000L;
    private static final long HOTPLUG_RETRY_WINDOW_MS = 6000L;
    private static final long STARTUP_SCAN_DELAY_MS = 150L;
    private static final long INIT_RETRY_DELAY_MS = 2000L;
    private static final int SDL_SUBSYSTEMS = SdlSubSystemConst.SDL_INIT_GAMEPAD
        | SdlSubSystemConst.SDL_INIT_JOYSTICK | SdlSubSystemConst.SDL_INIT_EVENTS;
    private static final long SLOW_NATIVE_CALL_MS = 50L;
    private static final long STALE_INPUT_TIMEOUT_NANOS = TimeUnit.MILLISECONDS.toNanos(150L);
    private static final int AXIS_COUNT = 6;
    private static final int BUTTON_COUNT = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_COUNT;
    private static final int MAX_OPEN_DEVICES = 4;
    private static final long FULL_SCAN_DEVICE_ID = -2L;
    private static final long NO_PENDING_DEVICE_ID = -1L;
    private static final boolean LOG_SDL_INVENTORY = Boolean.getBoolean("split.sdlInventoryLog");


    private static final ReentrantLock SDL_LOCK = new ReentrantLock();
    private static final AtomicBoolean RESCAN_REQUESTED = new AtomicBoolean();
    private static final Map<Long, OpenDevice> openDevices = new LinkedHashMap<>();
    private static final Map<Long, SdlTouchpadState> touchpadStates = new LinkedHashMap<>();
    private static final Set<Long> staleInputDevices = Collections.synchronizedSet(new HashSet<>());
    private static volatile Map<Long, SdlGamepadSnapshot> snapshots = Map.of();
    private static volatile boolean initialized = false;
    private static volatile String initializationFailureReason = "";
    private static volatile long nextInitializationRetryMs = 0L;
    private static volatile boolean workerRunning = false;
    private static volatile Thread workerThread;

    private static boolean printedDebug = false;
    private static boolean startupScanPending = false;
    private static long pendingOpenDeviceId = NO_PENDING_DEVICE_ID;
    private static long pendingOpenAt = 0L;
    private static long lastHotplugAt = 0L;
    private static long lastInventoryScanAt = 0L;
    private static volatile int lastJoystickCount = -1;

    public static final int AXIS_LEFTX = 0;
    public static final int AXIS_LEFTY = 1;
    public static final int AXIS_RIGHTX = 2;
    public static final int AXIS_RIGHTY = 3;
    public static final int AXIS_TRIGGERLEFT = 4;
    public static final int AXIS_TRIGGERRIGHT = 5;

    public static final int BUTTON_A = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_SOUTH;
    public static final int BUTTON_B = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_EAST;
    public static final int BUTTON_X = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_WEST;
    public static final int BUTTON_Y = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_NORTH;
    public static final int BUTTON_BACK = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_BACK;
    public static final int BUTTON_GUIDE = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_GUIDE;
    public static final int BUTTON_START = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_START;
    public static final int BUTTON_LEFTSTICK = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_LEFT_STICK;
    public static final int BUTTON_RIGHTSTICK = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_RIGHT_STICK;
    public static final int BUTTON_LEFTSHOULDER = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_LEFT_SHOULDER;
    public static final int BUTTON_RIGHTSHOULDER = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_RIGHT_SHOULDER;
    public static final int BUTTON_DPAD_UP = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_DPAD_UP;
    public static final int BUTTON_DPAD_DOWN = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_DPAD_DOWN;
    public static final int BUTTON_DPAD_LEFT = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_DPAD_LEFT;
    public static final int BUTTON_DPAD_RIGHT = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_DPAD_RIGHT;
    public static final int BUTTON_MISC1 = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_MISC1;
    public static final int BUTTON_TOUCHPAD = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_TOUCHPAD;
    public static final int BUTTON_RIGHT_PADDLE1 = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_RIGHT_PADDLE1;
    public static final int BUTTON_LEFT_PADDLE1 = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_LEFT_PADDLE1;
    public static final int BUTTON_RIGHT_PADDLE2 = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_RIGHT_PADDLE2;
    public static final int BUTTON_LEFT_PADDLE2 = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_LEFT_PADDLE2;
    public static final int BUTTON_MISC2 = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_MISC2;
    public static final int BUTTON_MISC3 = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_MISC3;
    public static final int BUTTON_MISC4 = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_MISC4;
    public static final int BUTTON_MISC5 = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_MISC5;
    public static final int BUTTON_MISC6 = SDL_GamepadButton.SDL_GAMEPAD_BUTTON_MISC6;

    private SdlGamepad() {
    }

    public static void initIfNeeded() {
        if (initialized) {
            return;
        }
        if (Platform.isAndroid() && !isMinecraftThread()) {
            return;
        }

        long nowMs = System.currentTimeMillis();
        if (nowMs < nextInitializationRetryMs) {
            return;
        }

        SDL_LOCK.lock();
        try {
            if (initialized) {
                return;
            }

            nowMs = System.currentTimeMillis();
            if (nowMs < nextInitializationRetryMs) {
                return;
            }

            boolean subsystemsInitialized = false;
            try {
                SdlNativeLibrary.prepare();
                configureJoystickHints();

                SdlError.SDL_ClearError();
                subsystemsInitialized = SdlInit.SDL_InitSubSystem(SDL_SUBSYSTEMS);
                if (!subsystemsInitialized) {
                    initializationFailureReason = "SDL_InitSubSystem failed, SDL_GetError='" + sdlError() + "'";
                    nextInitializationRetryMs = System.currentTimeMillis() + INIT_RETRY_DELAY_MS;
                    snapshots = Map.of();
                    Java_reforged.LOGGER.error("SDL no pudo inicializar entrada de gamepads. {}. Se reintentara en {} ms.", initializationFailureReason, INIT_RETRY_DELAY_MS);
                    return;
                }

                dev.isxander.sdl3java.api.gamepad.SdlGamepad.SDL_SetGamepadEventsEnabled(true);
                SdlJoystick.SDL_SetJoystickEventsEnabled(true);
            } catch (Throwable throwable) {
                if (subsystemsInitialized) {
                    try {
                        SdlInit.SDL_QuitSubSystem(SDL_SUBSYSTEMS);
                    } catch (Throwable cleanupFailure) {
                        throwable.addSuppressed(cleanupFailure);
                    }
                }
                initializationFailureReason = throwable.getClass().getSimpleName() + ": " + safeString(throwable.getMessage(), "sin detalle");
                boolean nativeLoadFailed = throwable instanceof LinkageError;
                nextInitializationRetryMs = nativeLoadFailed ? Long.MAX_VALUE : System.currentTimeMillis() + INIT_RETRY_DELAY_MS;
                snapshots = Map.of();
                Java_reforged.LOGGER.error("SDL no pudo inicializarse en {} {}. {}. {}", Platform.os(), Platform.architecture(),
                    initializationFailureReason, nativeLoadFailed ? "Reintento manual disponible." : "Se reintentara en " + INIT_RETRY_DELAY_MS + " ms.", throwable);
                return;
            }

            initialized = true;
            initializationFailureReason = "";
            nextInitializationRetryMs = 0L;
            printedDebug = false;
            startupScanPending = true;
            pendingOpenDeviceId = NO_PENDING_DEVICE_ID;
            pendingOpenAt = 0L;
            lastHotplugAt = 0L;
            lastInventoryScanAt = 0L;
            lastJoystickCount = -1;
            snapshots = Map.of();
            startWorker();

            Java_reforged.LOGGER.info("SDL inicializado para gamepads. {}", debugStatus());
        } finally {
            SDL_LOCK.unlock();
        }
    }

    public static boolean isConnected() {
        return !snapshots.isEmpty();
    }

    public static boolean isConnected(long deviceId) {
        SdlGamepadSnapshot value = snapshots.get(deviceId);
        return value != null && value.connected();
    }

    public static List<Long> deviceIds() {
        return List.copyOf(snapshots.keySet());
    }

    public static GamepadIdentity identity(long deviceId) {
        return snapshot(deviceId).identity();
    }


    public static String serial(long deviceId) {
        SDL_LOCK.lock();
        try {
            OpenDevice device = openDevices.get(deviceId);
            return device == null ? "" : device.serial();
        } finally {
            SDL_LOCK.unlock();
        }
    }

    public static String path(long deviceId) {
        SDL_LOCK.lock();
        try {
            OpenDevice device = openDevices.get(deviceId);
            return device == null ? "" : device.path();
        } finally {
            SDL_LOCK.unlock();
        }
    }

    public static long steamHandle(long deviceId) {
        SDL_LOCK.lock();
        try {
            OpenDevice device = openDevices.get(deviceId);
            return device == null ? 0L : device.steamHandle();
        } finally {
            SDL_LOCK.unlock();
        }
    }

    public static boolean supportsRumble(long deviceId) {
        SDL_LOCK.lock();
        try {
            OpenDevice device = openDevices.get(deviceId);
            if (device == null) return false;

            var properties =
                    dev.isxander.sdl3java.api.gamepad.SdlGamepad
                            .SDL_GetGamepadProperties(device.gamepad());

            return SdlProperties.SDL_GetBooleanProperty(
                    properties,
                    SdlGamepadPropsConst.SDL_PROP_GAMEPAD_CAP_RUMBLE_BOOLEAN,
                    false
            );
        } finally {
            SDL_LOCK.unlock();
        }
    }

    public static boolean supportsTriggerRumble(long deviceId) {
        SDL_LOCK.lock();
        try {
            OpenDevice device = openDevices.get(deviceId);
            if (device == null) return false;

            var properties =
                    dev.isxander.sdl3java.api.gamepad.SdlGamepad
                            .SDL_GetGamepadProperties(device.gamepad());

            return SdlProperties.SDL_GetBooleanProperty(
                    properties,
                    SdlGamepadPropsConst.SDL_PROP_GAMEPAD_CAP_TRIGGER_RUMBLE_BOOLEAN,
                    false
            );
        } finally {
            SDL_LOCK.unlock();
        }
    }

    public static boolean supportsRgbLed(long deviceId) {
        SDL_LOCK.lock();
        try {
            OpenDevice device = openDevices.get(deviceId);
            if (device == null || device.gamepad() == null) return false;

            var properties =
                    dev.isxander.sdl3java.api.gamepad.SdlGamepad
                            .SDL_GetGamepadProperties(device.gamepad());

            return SdlProperties.SDL_GetBooleanProperty(
                    properties,
                    SdlGamepadPropsConst.SDL_PROP_GAMEPAD_CAP_RGB_LED_BOOLEAN,
                    false
            );
        } finally {
            SDL_LOCK.unlock();
        }
    }

    public static boolean supportsPlayerLeds(long deviceId) {
        SDL_LOCK.lock();
        try {
            OpenDevice device = openDevices.get(deviceId);
            if (device == null || device.gamepad() == null) return false;

            var properties =
                    dev.isxander.sdl3java.api.gamepad.SdlGamepad
                            .SDL_GetGamepadProperties(device.gamepad());

            return SdlProperties.SDL_GetBooleanProperty(
                    properties,
                    SdlGamepadPropsConst.SDL_PROP_GAMEPAD_CAP_PLAYER_LED_BOOLEAN,
                    false
            );
        } finally {
            SDL_LOCK.unlock();
        }
    }

    public static boolean rumble(
            long deviceId, float low, float high, int durationMs
    ) {
        SDL_LOCK.lock();
        try {
            OpenDevice device = openDevices.get(deviceId);
            if (device == null || durationMs < 0) return false;

            return dev.isxander.sdl3java.api.gamepad.SdlGamepad
                    .SDL_RumbleGamepad(
                            device.gamepad(),
                            rumbleIntensity(low),
                            rumbleIntensity(high),
                            durationMs
                    );
        } finally {
            SDL_LOCK.unlock();
        }
    }

    public static boolean rumbleTriggers(
            long deviceId, float left, float right, int durationMs
    ) {
        SDL_LOCK.lock();
        try {
            OpenDevice device = openDevices.get(deviceId);
            if (device == null || durationMs < 0) return false;

            return dev.isxander.sdl3java.api.gamepad.SdlGamepad
                    .SDL_RumbleGamepadTriggers(
                            device.gamepad(),
                            rumbleIntensity(left),
                            rumbleIntensity(right),
                            durationMs
                    );
        } finally {
            SDL_LOCK.unlock();
        }
    }

    public static boolean setLedColor(long deviceId, int rgb) {
        SDL_LOCK.lock();
        try {
            OpenDevice device = openDevices.get(deviceId);
            if (device == null || device.gamepad() == null) return false;

            byte red = (byte) ((rgb >> 16) & 0xFF);
            byte green = (byte) ((rgb >> 8) & 0xFF);
            byte blue = (byte) (rgb & 0xFF);

            return dev.isxander.sdl3java.api.gamepad.SdlGamepad
                    .SDL_SetGamepadLED(device.gamepad(), red, green, blue);
        } finally {
            SDL_LOCK.unlock();
        }
    }

    public static boolean setPlayerIndex(long deviceId, int index) {
        SDL_LOCK.lock();
        try {
            OpenDevice device = openDevices.get(deviceId);
            if (device == null || device.gamepad() == null) return false;

            return dev.isxander.sdl3java.api.gamepad.SdlGamepad
                    .SDL_SetGamepadPlayerIndex(device.gamepad(), index);
        } finally {
            SDL_LOCK.unlock();
        }
    }

    private static char rumbleIntensity(float intensity) {
        return (char) Math.round(
                Math.clamp(intensity, 0.0F, 1.0F) * 65535.0F
        );
    }

    public static String debugStatus() {
        if (!initialized) {
            if (!initializationFailureReason.isBlank()) {
                if (nextInitializationRetryMs == Long.MAX_VALUE) {
                    return "SDL: init failed, retry=manual, reason=" + initializationFailureReason;
                }
                long retryInMs = Math.max(0L, nextInitializationRetryMs - System.currentTimeMillis());
                return "SDL: init failed, retryIn=" + retryInMs + "ms, reason=" + initializationFailureReason;
            }
            return "SDL: not initialized";
        }

        List<String> names = snapshots.values().stream()
            .map(SdlGamepadSnapshot::identity)
            .map(identity -> identity == null ? "desconocido" : identity.displayName())
            .toList();
        return "SDL: connected=" + !snapshots.isEmpty()
            + ", devices=" + lastJoystickCount
            + ", opened=" + snapshots.size()
            + ", names=" + names;
    }

    public static void update() {
        initIfNeeded();
        runMainThreadMaintenance();
    }

    public static void requestDeviceRescan() {
        initializationFailureReason = "";
        nextInitializationRetryMs = 0L;
        initIfNeeded();

        if (!initialized) {
            Java_reforged.LOGGER.warn("Re-escaneo SDL ignorado porque SDL no esta inicializado. {}", debugStatus());
            return;
        }
        RESCAN_REQUESTED.set(true);
        Java_reforged.LOGGER.info("Re-escaneo SDL solicitado. {}", debugStatus());
        runMainThreadMaintenance();
    }

    public static void maintenanceTick() {
        initIfNeeded();
        runMainThreadMaintenance();
    }

    public static float axis01(int axisConst, float deadzone) {
        float value = firstInputSnapshot().axis(axisConst);
        if (Math.abs(value) < deadzone) {
            return 0f;
        }
        return clamp(value, -1f, 1f);
    }

    public static float axis01(GamepadAxis axis, float deadzone) {
        return axis01(toSdlAxis(axis), deadzone);
    }

    public static float axis01(long deviceId, GamepadAxis axis, float deadzone) {
        return axis01(inputSnapshot(deviceId), toSdlAxis(axis), deadzone);
    }

    public static float rawAxis(GamepadAxis axis) {
        return firstInputSnapshot().axis(toSdlAxis(axis));
    }

    public static float rawAxis(long deviceId, GamepadAxis axis) {
        return inputSnapshot(deviceId).axis(toSdlAxis(axis));
    }

    public static long snapshotAgeMs() {
        return snapshotAgeMs(firstSnapshot());
    }

    public static boolean button(int buttonConst) {
        return firstInputSnapshot().button(buttonConst);
    }

    public static boolean input(GamepadDigitalInput input, float triggerThreshold) {
        return SdlGamepadInputMapper.isPressed(firstInputSnapshot(), input, triggerThreshold, true);
    }

    public static boolean input(long deviceId, GamepadDigitalInput input, float triggerThreshold) {
        return input(deviceId, input, triggerThreshold, true);
    }

    public static boolean input(long deviceId, GamepadDigitalInput input, float triggerThreshold, boolean splitTouchpad) {
        return SdlGamepadInputMapper.isPressed(inputSnapshot(deviceId), input, triggerThreshold, splitTouchpad);
    }

    public static void clearRawInputPresses() {
        SdlRawInputTracker.clearPresses();
    }

    public static RawGamepadInputPress pollRawInputPress() {
        initIfNeeded();
        return SdlRawInputTracker.pollPress();
    }

    public static boolean rawInputActive(RawGamepadInput input) {
        return input != null && snapshots.entrySet().stream()
            .anyMatch(entry -> inputSnapshot(entry.getKey(), entry.getValue()).rawInput(input));
    }

    public static boolean rawInputActive(long deviceId, RawGamepadInput input) {
        return input != null && inputSnapshot(deviceId).rawInput(input);
    }

    public static boolean anyCalibrationInputActive() {
        return snapshots.entrySet().stream()
            .anyMatch(entry -> inputSnapshot(entry.getKey(), entry.getValue()).anyCalibrationInputActive());
    }

    public static boolean calibrationInputActive(long deviceId) {
        return inputSnapshot(deviceId).anyCalibrationInputActive();
    }

    public static void shutdown() {
        Thread threadToJoin = null;
        SDL_LOCK.lock();
        try {
            if (workerRunning) {
                workerRunning = false;
                threadToJoin = workerThread;
                workerThread = null;
            }
        } finally {
            SDL_LOCK.unlock();
        }

        if (threadToJoin != null) {
            threadToJoin.interrupt();
            try {
                threadToJoin.join(1000L);
            } catch (InterruptedException interruptedException) {
                Thread.currentThread().interrupt();
            }
        }

        SDL_LOCK.lock();
        try {
            closeAllDevices();
            if (initialized) {
                SdlInit.SDL_QuitSubSystem(SDL_SUBSYSTEMS);
                initialized = false;
            }
            initializationFailureReason = "";
            nextInitializationRetryMs = 0L;
            printedDebug = false;
            startupScanPending = false;
            RESCAN_REQUESTED.set(false);
            pendingOpenDeviceId = NO_PENDING_DEVICE_ID;
            pendingOpenAt = 0L;
            lastHotplugAt = 0L;
            lastInventoryScanAt = 0L;
            lastJoystickCount = -1;
            snapshots = Map.of();
            SdlRawInputTracker.clear();
            touchpadStates.clear();
            staleInputDevices.clear();
        } finally {
            SDL_LOCK.unlock();
        }
    }

    private static void startWorker() {
        if (workerRunning) {
            return;
        }

        workerRunning = true;
        Thread thread = new Thread(SdlGamepad::runEventLoop, "JavaReforged-SDL-Events");
        thread.setDaemon(true);
        workerThread = thread;
        thread.start();
    }

    private static void runEventLoop() {
        SdlEventTypes.SDL_Event event = new SdlEventTypes.SDL_Event();
        while (workerRunning) {
            boolean snapshotDirty = false;
            Map<Long, SdlGamepadSnapshot> nextSnapshots = new LinkedHashMap<>();
            try {
                SDL_LOCK.lock();
                try {
                    if (!initialized) {
                        break;
                    }

                    for (int i = 0; i < MAX_EVENTS_PER_POLL && pollEvent(event); i++) {
                        event.read();
                        snapshotDirty |= handleEvent(event);
                    }

                    if (!openDevices.isEmpty()) {
                        SdlJoystick.SDL_UpdateJoysticks();
                        dev.isxander.sdl3java.api.gamepad.SdlGamepad.SDL_UpdateGamepads();
                        for (OpenDevice device : openDevices.values()) {
                            nextSnapshots.put(device.instanceId(), readSnapshot(device.instanceId(), device.gamepad(), device.joystick()));
                        }
                        snapshotDirty = true;
                    }
                } finally {
                    SDL_LOCK.unlock();
                }
            } catch (Throwable throwable) {
                Java_reforged.LOGGER.warn("Error al actualizar SDL del mando.", throwable);
            }

            if (snapshotDirty) {
                publishSnapshots(nextSnapshots);
            }

            try {
                Thread.sleep(EVENT_POLL_INTERVAL_MS);
            } catch (InterruptedException interruptedException) {
                Thread.currentThread().interrupt();
                break;
            }
        }

        snapshots = Map.of();
        SdlRawInputTracker.clear();
    }

    private static void runMainThreadMaintenance() {
        if (!initialized || !isMinecraftThread()) {
            return;
        }

        Map<Long, SdlGamepadSnapshot> nextSnapshots = null;



        if (!SDL_LOCK.tryLock()) {
            return;
        }
        try {
            if (!initialized) {
                return;
            }

            if (startupScanPending) {
                startupScanPending = false;
                scheduleOpen(FULL_SCAN_DEVICE_ID, STARTUP_SCAN_DELAY_MS);
            }

            if (RESCAN_REQUESTED.getAndSet(false)) {
                printedDebug = false;
                scheduleOpen(FULL_SCAN_DEVICE_ID, 0L);
            }

            long now = System.currentTimeMillis();
            if (!hasPendingOpen() && now - lastInventoryScanAt >= INVENTORY_SCAN_INTERVAL_MS) {
                scheduleOpen(FULL_SCAN_DEVICE_ID, 0L);
            }

            if (hasPendingOpen() && now >= pendingOpenAt) {
                tryOpenPendingControllers();
                nextSnapshots = readAllSnapshots();
            }
        } finally {
            SDL_LOCK.unlock();
        }

        if (nextSnapshots != null) {
            publishSnapshots(nextSnapshots);
        }
    }

    private static boolean handleEvent(SdlEventTypes.SDL_Event event) {
        int type = event.type;
        return switch (type) {
            case SDL_EventType.SDL_EVENT_GAMEPAD_ADDED, SDL_EventType.SDL_EVENT_JOYSTICK_ADDED -> {
                scheduleHotplugRescan();
                yield false;
            }
            case SDL_EventType.SDL_EVENT_GAMEPAD_REMOVED -> handleDeviceRemoved(event.gdevice.which);
            case SDL_EventType.SDL_EVENT_JOYSTICK_REMOVED -> handleDeviceRemoved(event.jdevice.which);
            case SDL_EventType.SDL_EVENT_GAMEPAD_AXIS_MOTION -> belongsToOpenDevice(event.gaxis.which);
            case SDL_EventType.SDL_EVENT_GAMEPAD_BUTTON_DOWN, SDL_EventType.SDL_EVENT_GAMEPAD_BUTTON_UP -> belongsToOpenDevice(event.gbutton.which);
            case SDL_EventType.SDL_EVENT_GAMEPAD_TOUCHPAD_DOWN,
                SDL_EventType.SDL_EVENT_GAMEPAD_TOUCHPAD_MOTION,
                SDL_EventType.SDL_EVENT_GAMEPAD_TOUCHPAD_UP -> handleTouchpadEvent(type, event.gtouchpad);
            case SDL_EventType.SDL_EVENT_JOYSTICK_BUTTON_DOWN, SDL_EventType.SDL_EVENT_JOYSTICK_BUTTON_UP -> belongsToOpenDevice(event.jbutton.which);
            case SDL_EventType.SDL_EVENT_JOYSTICK_HAT_MOTION -> belongsToOpenDevice(event.jhat.which);

            case SDL_EventType.SDL_EVENT_GAMEPAD_REMAPPED -> belongsToOpenDevice(event.gdevice.which);
            default -> false;
        };
    }

    private static boolean handleDeviceRemoved(SDL_JoystickID deviceInstanceId) {

        scheduleHotplugRescan();
        return belongsToOpenDevice(deviceInstanceId);
    }

    private static boolean belongsToOpenDevice(SDL_JoystickID instanceId) {
        return instanceId != null && openDevices.containsKey(instanceId.longValue());
    }

    private static boolean handleTouchpadEvent(int type, SdlEventTypes.SDL_GamepadTouchpadEvent event) {
        if (event == null || event.which == null || event.touchpad != 0 || event.finger != 0) {
            return false;
        }
        long deviceId = event.which.longValue();
        if (!openDevices.containsKey(deviceId)) {
            return false;
        }
        touchpadStates.computeIfAbsent(deviceId, ignored -> new SdlTouchpadState()).handleFingerEvent(type, event.x);
        return true;
    }

    private static boolean tryOpenPendingControllers() {
        long deviceId = pendingOpenDeviceId;
        pendingOpenDeviceId = NO_PENDING_DEVICE_ID;
        pendingOpenAt = 0L;

        if (deviceId == FULL_SCAN_DEVICE_ID) {
            boolean opened = openAvailableControllers();
            if (!opened && System.currentTimeMillis() - lastHotplugAt <= HOTPLUG_RETRY_WINDOW_MS) {
                scheduleOpen(FULL_SCAN_DEVICE_ID, DEVICE_SETTLE_DELAY_MS);
            }
            return opened;
        }
        return openControllerByIdValue(deviceId);
    }

    private static void scheduleOpen(long deviceId, long delayMs) {
        if (pendingOpenDeviceId == FULL_SCAN_DEVICE_ID && deviceId != FULL_SCAN_DEVICE_ID) {
            pendingOpenDeviceId = deviceId;
        } else if (pendingOpenDeviceId == NO_PENDING_DEVICE_ID) {
            pendingOpenDeviceId = deviceId;
        }

        pendingOpenAt = System.currentTimeMillis() + Math.max(0L, delayMs);
    }

    private static void scheduleHotplugRescan() {
        lastHotplugAt = System.currentTimeMillis();
        printedDebug = false;
        scheduleOpen(FULL_SCAN_DEVICE_ID, DEVICE_SETTLE_DELAY_MS);
    }

    private static boolean hasPendingOpen() {
        return pendingOpenDeviceId != NO_PENDING_DEVICE_ID;
    }

    private static void configureJoystickHints() {
        if (!Platform.isWindows()) {
            return;
        }

        setHint(SdlHintConsts.SDL_HINT_AUTO_UPDATE_JOYSTICKS, "1");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_ALLOW_BACKGROUND_EVENTS, "1");

        switch (BACKEND_MODE) {
            case "gameinput-raw" -> configureGameInputRawHints();
            case "hidapi-gip" -> configureHidapiGipHints();
            case "automatic" -> configureAutomaticHints();
            default -> {
                Java_reforged.LOGGER.warn(
                    "Modo SDL '{}' desconocido; se usara 'automatic'. Modos: gameinput-raw, hidapi-gip, automatic.",
                    BACKEND_MODE
                );
                configureAutomaticHints();
            }
        }
        Java_reforged.LOGGER.info("[SplitSDL] Backend solicitado: {}.", BACKEND_MODE);
    }

    private static void configureGameInputRawHints() {
        setHint(HINT_JOYSTICK_GAMEINPUT, "1");
        setHint(HINT_JOYSTICK_GAMEINPUT_RAW, "1");
        setHint(SdlHintConsts.SDL_HINT_XINPUT_ENABLED, "0");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_WGI, "0");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_DIRECTINPUT, "0");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_RAWINPUT, "0");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_HIDAPI, "0");
    }

    private static void configureHidapiGipHints() {
        setHint(HINT_JOYSTICK_GAMEINPUT, "0");
        setHint(HINT_JOYSTICK_GAMEINPUT_RAW, "0");
        setHint(SdlHintConsts.SDL_HINT_XINPUT_ENABLED, "0");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_WGI, "0");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_DIRECTINPUT, "0");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_RAWINPUT, "0");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_HIDAPI, "1");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_HIDAPI_XBOX, "1");
        setHint(HINT_JOYSTICK_HIDAPI_GIP, "1");
        setHint(HINT_JOYSTICK_HIDAPI_GAMESIR, "1");
    }

    private static void configureAutomaticHints() {
        setHint(HINT_JOYSTICK_GAMEINPUT, "1");
        setHint(HINT_JOYSTICK_GAMEINPUT_RAW, "1");
        setHint(SdlHintConsts.SDL_HINT_XINPUT_ENABLED, "1");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_HIDAPI, "1");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_HIDAPI_XBOX, "1");
        setHint(HINT_JOYSTICK_HIDAPI_GIP, "1");
        setHint(HINT_JOYSTICK_HIDAPI_GAMESIR, "1");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_HIDAPI_PS4, "1");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_HIDAPI_PS5, "1");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_HIDAPI_STEAM, "1");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_HIDAPI_STEAMDECK, "1");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_HIDAPI_SWITCH, "1");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_WGI, "1");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_DIRECTINPUT, "1");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_RAWINPUT, "1");
        setHint(SdlHintConsts.SDL_HINT_JOYSTICK_RAWINPUT_CORRELATE_XINPUT, "1");
    }

    private static void setHint(String name, String value) {
        if (!SdlHints.SDL_SetHint(name, value)) {
            Java_reforged.LOGGER.warn("SDL rechazo el hint {}={}.", name, value);
        }
    }

    private static boolean openAvailableControllers() {
        if (!printedDebug && Platform.isAndroid()) {
            Java_reforged.LOGGER.info("Escaneando mandos SDL3 en Android.");
        }
        long start = System.nanoTime();
        SDL_JoystickID[] joystickIds = SdlJoystick.SDL_GetJoysticks();
        int previousJoystickCount = lastJoystickCount;
        lastInventoryScanAt = System.currentTimeMillis();
        lastJoystickCount = joystickIds.length;
        if (Platform.isAndroid() && (!printedDebug || previousJoystickCount != joystickIds.length)) {
            Java_reforged.LOGGER.info("SDL3 Android detecto {} joystick(s).", joystickIds.length);
        }
        logSlowCall("SDL_GetJoysticks", start);
        if (!printedDebug || previousJoystickCount != joystickIds.length) {
            logDeviceInventory(joystickIds);
        }
        reconcileOpenDevices(joystickIds);

        boolean openedAny = false;
        for (SDL_JoystickID joystickId : joystickIds) {
            if (openDevices.size() >= MAX_OPEN_DEVICES) {
                break;
            }
            if (!isGameController(joystickId)) {
                continue;
            }
            if (openController(joystickId)) {
                openedAny = true;
            }
        }

        for (SDL_JoystickID joystickId : joystickIds) {
            if (openDevices.size() >= MAX_OPEN_DEVICES) {
                break;
            }
            if (isGameController(joystickId)) {
                continue;
            }
            if (openJoystick(joystickId)) {
                openedAny = true;
            }
        }

        debugPrintOnce(joystickIds.length);
        return openedAny;
    }

    private static void reconcileOpenDevices(SDL_JoystickID[] joystickIds) {
        Set<Long> connectedIds = new HashSet<>();
        for (SDL_JoystickID joystickId : joystickIds) {
            if (joystickId != null) {
                connectedIds.add(joystickId.longValue());
            }
        }
        for (long instanceId : new ArrayList<>(openDevices.keySet())) {
            if (!connectedIds.contains(instanceId)) {
                Java_reforged.LOGGER.info("[SplitSDL] Closing stale gamepad instance={}", instanceId);
                closeDevice(instanceId);
            }
        }
    }

    private static boolean openControllerByIdValue(long deviceIdValue) {
        if (deviceIdValue < 0L) {
            return false;
        }
        SDL_JoystickID id = new SDL_JoystickID(deviceIdValue);
        return isGameController(id) ? openController(id) : openJoystick(id);
    }

    private static boolean openController(SDL_JoystickID deviceId) {
        if (deviceId == null || openDevices.size() >= MAX_OPEN_DEVICES || !isGameController(deviceId)) {
            return false;
        }
        if (openDevices.containsKey(deviceId.longValue())) {
            return false;
        }

        long start = System.nanoTime();
        SdlError.SDL_ClearError();
        Java_reforged.LOGGER.debug("Intentando abrir SDL Gamepad id {} en hilo '{}'.", deviceId.longValue(), Thread.currentThread().getName());
        SDL_Gamepad opened = dev.isxander.sdl3java.api.gamepad.SdlGamepad.SDL_OpenGamepad(deviceId);
        logSlowCall("SDL_OpenGamepad(" + deviceId.longValue() + ")", start);
        if (opened == null) {
            Java_reforged.LOGGER.warn("SDL no pudo abrir Gamepad id {}. SDL_GetError='{}'", deviceId.longValue(), sdlError());
            return false;
        }

        SDL_Joystick openedJoystick = dev.isxander.sdl3java.api.gamepad.SdlGamepad.SDL_GetGamepadJoystick(opened);
        long instanceId = resolveInstanceId(openedJoystick);
        if (instanceId < 0L || openDevices.containsKey(instanceId)) {
            dev.isxander.sdl3java.api.gamepad.SdlGamepad.SDL_CloseGamepad(opened);
            return false;
        }
        long steamHandle = dev.isxander.sdl3java.api.gamepad.SdlGamepad.SDL_GetGamepadSteamHandle(opened);
        openDevices.put(instanceId, new OpenDevice(
            instanceId,
            opened,
            openedJoystick,
            deviceIdentifier(SdlJoystick.SDL_GetJoystickSerial(openedJoystick)),
            deviceIdentifier(SdlJoystick.SDL_GetJoystickPath(openedJoystick)),
            steamHandle
        ));
        setLedColor(instanceId, 0xFFFFFF);
        setPlayerIndex(instanceId, -1);
        if (steamHandle != 0L) {
            Java_reforged.LOGGER.debug("[SplitSDL] Steam Input handle detectado para gamepad id {}: {}", deviceId.longValue(), steamHandle);
        }
        printedDebug = false;
        logOpenedDevice("gamepad", instanceId, openedJoystick);
        return true;
    }

    private static boolean openJoystick(SDL_JoystickID deviceId) {
        if (deviceId == null || openDevices.size() >= MAX_OPEN_DEVICES) {
            return false;
        }
        if (openDevices.containsKey(deviceId.longValue())) {
            return false;
        }

        long start = System.nanoTime();
        SdlError.SDL_ClearError();
        Java_reforged.LOGGER.debug("Intentando abrir SDL Joystick crudo id {} en hilo '{}'.", deviceId.longValue(), Thread.currentThread().getName());
        SDL_Joystick opened = SdlJoystick.SDL_OpenJoystick(deviceId);
        logSlowCall("SDL_OpenJoystick(" + deviceId.longValue() + ")", start);
        if (opened == null) {
            Java_reforged.LOGGER.warn("SDL no pudo abrir Joystick crudo id {}. SDL_GetError='{}'", deviceId.longValue(), sdlError());
            return false;
        }

        long instanceId = resolveInstanceId(opened);
        if (instanceId < 0L || openDevices.containsKey(instanceId)) {
            SdlJoystick.SDL_CloseJoystick(opened);
            return false;
        }
        openDevices.put(instanceId, new OpenDevice(
            instanceId,
            null,
            opened,
            deviceIdentifier(SdlJoystick.SDL_GetJoystickSerial(opened)),
            deviceIdentifier(SdlJoystick.SDL_GetJoystickPath(opened)),
            0L
        ));
        printedDebug = false;
        logOpenedDevice("raw joystick", instanceId, opened);
        return true;
    }

    private static void logOpenedDevice(String kind, long instanceId, SDL_Joystick joystick) {
        GamepadIdentity identity = SdlGamepadIdentity.fromJoystick(joystick);
        Java_reforged.LOGGER.info(
            "[SplitSDL] Opened {} instance={} backend={} name='{}' vid={}:{} version={} serial='{}' path='{}' axes={} buttons={} hats={} guid={} steamHandle={}",
            kind,
            instanceId,
            BACKEND_MODE,
            identity.displayName(),
            String.format(Locale.ROOT, "%04x", identity.vendor()),
            String.format(Locale.ROOT, "%04x", identity.product()),
            String.format(Locale.ROOT, "%04x", identity.productVersion()),
            deviceIdentifier(SdlJoystick.SDL_GetJoystickSerial(joystick)),
            deviceIdentifier(SdlJoystick.SDL_GetJoystickPath(joystick)),
            Math.max(0, SdlJoystick.SDL_GetNumJoystickAxes(joystick)),
            Math.max(0, SdlJoystick.SDL_GetNumJoystickButtons(joystick)),
            Math.max(0, SdlJoystick.SDL_GetNumJoystickHats(joystick)),
            identity.guid(),
            openDevices.containsKey(instanceId) ? openDevices.get(instanceId).steamHandle() : 0L
        );
    }

    static boolean isBackendProbeMode() {
        return !"automatic".equals(BACKEND_MODE);
    }

    private static boolean isGameController(SDL_JoystickID deviceId) {
        if (deviceId == null) {
            return false;
        }

        long start = System.nanoTime();
        boolean result = dev.isxander.sdl3java.api.gamepad.SdlGamepad.SDL_IsGamepad(deviceId);
        logSlowCall("SDL_IsGamepad(" + deviceId.longValue() + ")", start);
        return result;
    }

    private static long resolveInstanceId(SDL_Joystick joystick) {
        if (joystick == null) {
            return -1L;
        }
        SDL_JoystickID joystickId = SdlJoystick.SDL_GetJoystickID(joystick);
        return joystickId == null ? -1L : joystickId.longValue();
    }

    private static SdlGamepadSnapshot readSnapshot(long deviceId, SDL_Gamepad gameController, SDL_Joystick joystick) {
        float[] axes = new float[AXIS_COUNT];
        boolean[] buttons = new boolean[BUTTON_COUNT];

        if (gameController != null) {
            for (int axis = 0; axis < AXIS_COUNT; axis++) {
                short value = dev.isxander.sdl3java.api.gamepad.SdlGamepad.SDL_GetGamepadAxis(gameController, axis);
                axes[axis] = clamp(value / 32767.0f, -1f, 1f);
            }
            for (int button = 0; button < BUTTON_COUNT; button++) {
                buttons[button] = dev.isxander.sdl3java.api.gamepad.SdlGamepad.SDL_GetGamepadButton(gameController, button);
            }
        } else {
            int rawAxisCount = Math.min(AXIS_COUNT, Math.max(0, SdlJoystick.SDL_GetNumJoystickAxes(joystick)));
            for (int axis = 0; axis < rawAxisCount; axis++) {
                short value = SdlJoystick.SDL_GetJoystickAxis(joystick, axis);
                axes[axis] = clamp(value / 32767.0f, -1f, 1f);
            }
        }

        int rawButtonCount = Math.max(0, SdlJoystick.SDL_GetNumJoystickButtons(joystick));
        boolean[] rawButtons = new boolean[rawButtonCount];
        for (int rawButton = 0; rawButton < rawButtonCount; rawButton++) {
            rawButtons[rawButton] = SdlJoystick.SDL_GetJoystickButton(joystick, rawButton) != 0;
        }

        int rawHatCount = Math.max(0, SdlJoystick.SDL_GetNumJoystickHats(joystick));
        int[] rawHats = new int[rawHatCount];
        for (int rawHat = 0; rawHat < rawHatCount; rawHat++) {
            rawHats[rawHat] = Byte.toUnsignedInt(SdlJoystick.SDL_GetJoystickHat(joystick, rawHat));
        }

        SdlTouchpadState touchpadState = touchpadStates.computeIfAbsent(deviceId, ignored -> new SdlTouchpadState());
        touchpadState.refreshFinger(gameController);
        touchpadState.syncButton(gameController != null && buttons[BUTTON_TOUCHPAD]);
        return new SdlGamepadSnapshot(
            true,
            axes,
            buttons,
            rawButtons,
            rawHats,
            touchpadState.pressedSide(),
            SdlGamepadIdentity.fromJoystick(joystick),
            System.nanoTime()
        );
    }

    private static Map<Long, SdlGamepadSnapshot> readAllSnapshots() {
        Map<Long, SdlGamepadSnapshot> result = new LinkedHashMap<>();
        SdlJoystick.SDL_UpdateJoysticks();
        dev.isxander.sdl3java.api.gamepad.SdlGamepad.SDL_UpdateGamepads();
        for (OpenDevice device : openDevices.values()) {
            result.put(device.instanceId(), readSnapshot(device.instanceId(), device.gamepad(), device.joystick()));
        }
        return result;
    }

    private static void publishSnapshots(Map<Long, SdlGamepadSnapshot> nextSnapshots) {
        SDL_LOCK.lock();
        try {
            SdlRawInputTracker.publish(nextSnapshots);
            snapshots = Collections.unmodifiableMap(new LinkedHashMap<>(nextSnapshots));
        } finally {
            SDL_LOCK.unlock();
        }
    }

    private static boolean pollEvent(SdlEventTypes.SDL_Event event) {
        if (Platform.isAndroid()) {
            // The launcher owns Android's event pump. Read only controller events.
            return SdlEvents.SDL_PeepEvents(event.getPointer(), 1, SDL_eventaction.SDL_GETEVENT,
                SDL_EventType.SDL_EVENT_JOYSTICK_AXIS_MOTION, SDL_EventType.SDL_EVENT_GAMEPAD_STEAM_HANDLE_UPDATED) > 0;
        }
        return SdlEvents.SDL_PollEvent(event);
    }

    private static void logDeviceInventory(SDL_JoystickID[] joystickIds) {
        if (!LOG_SDL_INVENTORY) {
            return;
        }
        Java_reforged.LOGGER.info("Escaneo SDL: {} dispositivo(s) joystick detectado(s).", joystickIds.length);
        for (SDL_JoystickID joystickId : joystickIds) {
            try {
                String name = safeString(SdlJoystick.SDL_GetJoystickNameForID(joystickId), "SDL Controller");
                String guid = SdlGamepadIdentity.guid(SdlJoystick.SDL_GetJoystickGUIDForID(joystickId));
                int vendor = SdlGamepadIdentity.unsigned(SdlJoystick.SDL_GetJoystickVendorForID(joystickId));
                int product = SdlGamepadIdentity.unsigned(SdlJoystick.SDL_GetJoystickProductForID(joystickId));
                int productVersion = SdlGamepadIdentity.unsigned(SdlJoystick.SDL_GetJoystickProductVersionForID(joystickId));
                boolean gameController = isGameController(joystickId);

                Java_reforged.LOGGER.info(
                    "SDL device[{}]: name='{}', gameController={}, vid={}, pid={}, ver={}, guid={}",
                    joystickId.longValue(),
                    name,
                    gameController,
                    String.format(Locale.ROOT, "%04x", vendor),
                    String.format(Locale.ROOT, "%04x", product),
                    String.format(Locale.ROOT, "%04x", productVersion),
                    guid
                );
            } catch (Throwable throwable) {
                Java_reforged.LOGGER.warn("No se pudo describir SDL device[{}].", joystickId == null ? "null" : joystickId.longValue(), throwable);
            }
        }
    }

    private static void debugPrintOnce(int joystickCount) {
        if (printedDebug) {
            return;
        }
        printedDebug = true;
        if (!LOG_SDL_INVENTORY) {
            return;
        }
        if (joystickCount >= 0) {
            Java_reforged.LOGGER.info("[SplitSDL] SDL_GetJoysticks={}", joystickCount);
        }
        if (openDevices.isEmpty()) {
            Java_reforged.LOGGER.info("[SplitSDL] No SDL gamepad opened.");
        } else {
            Java_reforged.LOGGER.info("[SplitSDL] {} SDL gamepad(s) opened: {}", openDevices.size(), openDevices.keySet());
        }
    }

    private static void closeDevice(long instanceId) {
        OpenDevice device = openDevices.remove(instanceId);
        if (device == null) {
            return;
        }
        if (device.gamepad() != null) {
            dev.isxander.sdl3java.api.gamepad.SdlGamepad.SDL_CloseGamepad(device.gamepad());
        } else {
            SdlJoystick.SDL_CloseJoystick(device.joystick());
        }
        Java_reforged.LOGGER.info("[SplitSDL] Closed gamepad instance={}", instanceId);
        SdlRawInputTracker.remove(instanceId);
        touchpadStates.remove(instanceId);
        staleInputDevices.remove(instanceId);
        Map<Long, SdlGamepadSnapshot> remaining = new LinkedHashMap<>(snapshots);
        remaining.remove(instanceId);
        snapshots = Collections.unmodifiableMap(remaining);
    }

    private static void closeAllDevices() {
        for (long instanceId : new ArrayList<>(openDevices.keySet())) {
            closeDevice(instanceId);
        }
        printedDebug = false;
    }

    private static void logSlowCall(String callName, long startNanos) {
        long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
        if (elapsedMs >= SLOW_NATIVE_CALL_MS) {
            Java_reforged.LOGGER.warn("Llamada SDL lenta: {} demoro {} ms.", callName, elapsedMs);
        }
    }

    private static String sdlError() {
        String error = SdlError.SDL_GetError();
        return error == null || error.isBlank() ? "sin detalle" : error;
    }

    private static boolean isMinecraftThread() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft == null || minecraft.isSameThread();
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float axis01(SdlGamepadSnapshot snapshot, int axisConst, float deadzone) {
        float value = snapshot.axis(axisConst);
        return Math.abs(value) < deadzone ? 0f : value;
    }

    private static int toSdlAxis(GamepadAxis axis) {
        return switch (axis) {
            case LEFT_STICK_X -> AXIS_LEFTX;
            case LEFT_STICK_Y -> AXIS_LEFTY;
            case RIGHT_STICK_X -> AXIS_RIGHTX;
            case RIGHT_STICK_Y -> AXIS_RIGHTY;
            case TRIGGER_LEFT -> AXIS_TRIGGERLEFT;
            case TRIGGER_RIGHT -> AXIS_TRIGGERRIGHT;
        };
    }

    private static GamepadIdentity resolveIdentity(SDL_JoystickID instanceId) {
        long instance = instanceId == null ? -1L : instanceId.longValue();
        SDL_JoystickID deviceId = findDeviceId(instance);
        if (deviceId != null) {
            return SdlGamepadIdentity.fromDeviceId(deviceId);
        }

        OpenDevice open = openDevices.get(instance);
        if (open != null) {
            return SdlGamepadIdentity.fromJoystick(open.joystick());
        }

        String fallbackName = instance >= 0L ? "SDL Controller " + instance : "Unknown SDL Controller";
        return SdlGamepadIdentity.fallback(fallbackName);
    }

    private static SDL_JoystickID findDeviceId(long instance) {
        if (instance < 0L) {
            return null;
        }

        SDL_JoystickID[] joystickIds = SdlJoystick.SDL_GetJoysticks();
        for (SDL_JoystickID deviceId : joystickIds) {
            if (deviceId != null && deviceId.longValue() == instance) {
                return deviceId;
            }
        }
        return null;
    }

    private static String safeString(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static String deviceIdentifier(String value) {
        return value == null ? "" : value.trim();
    }

    private static SdlGamepadSnapshot firstSnapshot() {
        return snapshots.values().stream().findFirst().orElseGet(SdlGamepadSnapshot::disconnected);
    }

    private static SdlGamepadSnapshot firstInputSnapshot() {
        Map.Entry<Long, SdlGamepadSnapshot> entry = snapshots.entrySet().stream()
            .findFirst()
            .orElse(null);
        return entry == null
            ? SdlGamepadSnapshot.disconnected()
            : inputSnapshot(entry.getKey(), entry.getValue());
    }

    private static SdlGamepadSnapshot snapshot(long deviceId) {
        return snapshots.getOrDefault(deviceId, SdlGamepadSnapshot.disconnected());
    }

    private static SdlGamepadSnapshot inputSnapshot(long deviceId) {
        return inputSnapshot(deviceId, snapshot(deviceId));
    }

    private static SdlGamepadSnapshot inputSnapshot(long deviceId, SdlGamepadSnapshot current) {
        long readNanos = current.readNanos();
        boolean stale = current.connected()
            && readNanos > 0L
            && System.nanoTime() - readNanos > STALE_INPUT_TIMEOUT_NANOS;
        if (!stale) {
            if (staleInputDevices.remove(deviceId)) {
                Java_reforged.LOGGER.info(
                    "[SplitSDL] Gamepad input recovered instance={}.", deviceId
                );
            }
            return current;
        }

        if (staleInputDevices.add(deviceId)) {
            Java_reforged.LOGGER.warn(
                "[SplitSDL] Ignoring stale gamepad input instance={} age={}ms.",
                deviceId,
                snapshotAgeMs(current)
            );
        }
        return SdlGamepadSnapshot.disconnected();
    }

    private static long snapshotAgeMs(SdlGamepadSnapshot current) {
        long readNanos = current.readNanos();
        if (readNanos <= 0L) {
            return -1L;
        }
        return Math.max(0L, (System.nanoTime() - readNanos) / 1_000_000L);
    }

    private record OpenDevice(
        long instanceId,
        SDL_Gamepad gamepad,
        SDL_Joystick joystick,
        String serial,
        String path,
        long steamHandle
    ) {
    }

}

