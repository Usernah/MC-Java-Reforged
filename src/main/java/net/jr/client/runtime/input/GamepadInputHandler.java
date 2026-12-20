package net.jr.client.runtime.input;

import net.jr.Java_reforged;
import net.jr.client.runtime.ClientRuntime;
import net.jr.client.runtime.client.ClientInstance;
import net.jr.client.runtime.context.SlotExecution;
import net.jr.client.runtime.slot.ClientSlots;
import net.jr.client.runtime.slot.Slots;
import net.jr.client.runtime.options.OptionsStateResolver;
import net.jr.client.runtime.viewport.ViewportGuiScale;
import net.jr.client.ui.render.composition.ScreenFramebufferSpace;
import net.jr.client.runtime.viewport.ViewportArea;
import net.jr.api.client.ui.Viewport;
import net.jr.api.client.input.GamepadAxis;
import net.jr.client.input.gamepad.GamepadGameplayInputHandler;
import net.jr.client.input.gamepad.GamepadInputCurve;
import net.jr.client.input.InputApi;
import net.jr.client.ui.cursor.CursorMagnetTarget;
import net.jr.client.ui.cursor.CursorAnimator;
import net.jr.client.components.navigation.UiAction;
import net.jr.client.components.navigation.UiActionHandler;
import net.jr.client.components.widgets.JavaBaseWidget;
import net.jr.client.components.widgets.ScrollPanelElement;
import net.jr.mixin.accessors.MouseHandlerAccessor;
import net.jr.client.ui.container.actions.ContainerItemSlotFocusController;
import net.jr.client.ui.container.actions.ContainerInventoryActionHandler;
import net.jr.client.ui.container.slots.CustomItemSlotLayout;
import net.jr.client.ui.navigation.UiInputModeController;
import net.jr.client.ui.overlay.ScreenOverlays;
import net.jr.client.ui.cursor.MouseCoordinates;
import net.jr.experimental_features.gamepad_keyboard.GamepadKeyboardController;
import net.jr.experimental_features.gamepad_keyboard.GamepadTextInput;
import net.jr.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.gui.navigation.ScreenDirection;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Java_reforged.MODID, value = Dist.CLIENT)
public final class GamepadInputHandler {

    private GamepadInputHandler() {
    }

    private static final float DEADZONE = 0.2f;
    private static final float CURSOR_INPUT_EPSILON = 0.0001f;
    private static final double RAW_MOUSE_MOVE_EPSILON = 0.25D;
    private static final double CAMERA_FRAME_SCALE_MAX = 2.0D;
    private static final double CAMERA_TARGET_FPS = 60.0D;
    private static final double CURSOR_FRAME_SCALE_MIN = 0.25D;
    private static final double CURSOR_FRAME_SCALE_MAX = 2.0D;
    private static final double CURSOR_TARGET_FPS = 60.0D;
    private static final int FOCUS_CURSOR_ANIMATION_MS = 50;
    private static final String FOCUS_CURSOR_ANIMATION_X = "java_reforged.focus_slot_cursor_x";
    private static final String FOCUS_CURSOR_ANIMATION_Y = "java_reforged.focus_slot_cursor_y";

    private static final InputFrameClock[] CAMERA_CLOCKS = new InputFrameClock[ClientSlots.MAX_SLOTS];
    private static final InputFrameClock[] CURSOR_CLOCKS = new InputFrameClock[ClientSlots.MAX_SLOTS];
    private static final LocalCursorState[] CURSOR_STATES = new LocalCursorState[ClientSlots.MAX_SLOTS];

    static {
        for (int slotId = 0; slotId < ClientSlots.MAX_SLOTS; slotId++) {
            CAMERA_CLOCKS[slotId] = new InputFrameClock(CAMERA_TARGET_FPS, 0.0D, CAMERA_FRAME_SCALE_MAX, 0.0D);
            CURSOR_CLOCKS[slotId] = new InputFrameClock(CURSOR_TARGET_FPS, CURSOR_FRAME_SCALE_MIN, CURSOR_FRAME_SCALE_MAX, 1.0D);
            CURSOR_STATES[slotId] = new LocalCursorState();
        }
    }

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        for (ClientInstance client : ClientRuntime.INSTANCE.clients().all()) {
            int slotId = client.slotId();
            if (event.getEntity() != client.player() || !client.input().hasGamepad()) {
                continue;
            }
            client.slot().runForSlot(() -> {
                if (ClientRuntime.INSTANCE.slots().slot(slotId).screenState().screen() == null) {
                    GamepadGameplayInputHandler.applyMovement(event, client.input());
                }
            });
            return;
        }
    }

    @SubscribeEvent
    public static void onRenderFrame(RenderFrameEvent.Pre event) {
        InputApi.updateGamepads();
        Minecraft minecraft = Minecraft.getInstance();
        if (!hasAnyGamepadConnected()) {
            for (int slotId = 0; slotId < ClientSlots.MAX_SLOTS; slotId++) {
                CursorVisibility.setHiddenForSlot(slotId, false);
                LocalCursorState state = cursorState(slotId);
                state.cursorInputSource = CursorInputSource.MOUSE;
                state.lastScreen = ClientRuntime.INSTANCE.slots().slot(slotId).screenState().screen();
                resetMouseSourceObservation(minecraft, state);
                resetCameraTiming(slotId);
                cursorClock(slotId).reset();
            }
            return;
        }

        ClientRuntime runtime = ClientRuntime.INSTANCE;
        for (var drawable : runtime.viewports().drawableViewports()) {
            Slots slot = drawable.slot();
            int slotId = slot.id();
            if (!slot.input().hasGamepad()) {
                CursorVisibility.setHiddenForSlot(slotId, false);
                resetCameraTiming(slotId);
                cursorClock(slotId).reset();
                continue;
            }

            Runnable frame = () -> {
                UiInputModeController.updateCurrentClientFrame(minecraft);
                processCurrentClientFrame(minecraft);
            };

            slot.runForSlot(drawable.viewport(), frame);
        }
    }

    private static void processCurrentClientFrame(Minecraft minecraft) {
        int slotId = SlotExecution.currentSlotId();
        LocalCursorState state = cursorState(slotId);
        Screen screen = ClientRuntime.INSTANCE.slots().slot(slotId).screenState().screen();
        if (screen != null) {
            resetCameraTiming(slotId);
            CursorVisibility.setHiddenForSlot(
                slotId,
                InputApi.canPhysicalMouseDriveSlot(slotId)
                    && isControllerCursorActive(slotId)
            );
            handleVirtualCursorMovement(minecraft, screen, slotId);
            return;
        }
        CursorVisibility.setHiddenForSlot(slotId, false);
        if (state.cursorInputSource == CursorInputSource.FOCUS_SLOT) {
            state.cursorInputSource = InputApi.isGamepadMode()
                ? CursorInputSource.JOYSTICK
                : CursorInputSource.MOUSE;
        }
        resetFocusCursorAnimation(slotId, state.virtualCursorX, state.virtualCursorY);
        state.lastScreen = null;
        cursorClock(slotId).reset();
        ClientInstance client = ClientRuntime.INSTANCE.clients().clientOrNull(slotId);
        LocalPlayer player = client != null ? client.player() : null;
        if (!minecraft.isPaused() && player != null) {
            if (!GamepadGameplayInputHandler.turnCamera(player, client.input(), () -> cameraClock(slotId).sample())) {
                resetCameraTiming(slotId);
            }
        } else {
            resetCameraTiming(slotId);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {

    }

    private static void handleVirtualCursorMovement(Minecraft mc, Screen screen, int slotId) {
        LocalCursorState state = cursorState(slotId);
        if (screen != state.lastScreen) {
            resetMouseSourceObservation(mc, state);
            state.lastScreen = screen;
            if (InputApi.isGamepadMode()
                || state.cursorInputSource == CursorInputSource.JOYSTICK
                || state.cursorInputSource == CursorInputSource.MAGNET
                || !InputApi.canPhysicalMouseDrive()) {
                centerVirtualCursor(mc, slotId);
                markCursorAsJoystickDriven(slotId);
            } else {
                activatePhysicalMouseCursor(mc, slotId);
            }
        }

        if (ScreenOverlays.ownsInput(screen)) {
            cursorClock(slotId).reset();
            return;
        }

        float stickX = ClientRuntime.INSTANCE.slots().slot(slotId).input().axis(GamepadAxis.LEFT_STICK_X, DEADZONE);
        float stickY = ClientRuntime.INSTANCE.slots().slot(slotId).input().axis(GamepadAxis.LEFT_STICK_Y, DEADZONE);

        stickX = GamepadInputCurve.response(stickX);
        stickY = GamepadInputCurve.response(stickY);

        boolean joystickMovedCursor = Math.abs(stickX) > CURSOR_INPUT_EPSILON || Math.abs(stickY) > CURSOR_INPUT_EPSILON;
        if (joystickMovedCursor && UiInputModeController.isFocusNavigationActive()) {
            UiInputModeController.activatePointerModeFromJoystick();
        }

        if (state.cursorInputSource == CursorInputSource.MOUSE) {
            syncVirtualCursorWithMouse(mc, slotId);
        }

        if (joystickMovedCursor) {
            if (!isJoystickCursorActive(slotId)) {
                centerVirtualCursor(mc, slotId);
            }
            double frameScale = cursorClock(slotId).sample();
            double sensitivity = OptionsStateResolver.current().controllerCursorSensitivity().get();
            ViewportArea viewport = Viewport.current();
            double coordinateScale =
                ScreenFramebufferSpace.pointerMovementScale(screen, viewport);
            state.virtualCursorX += stickX * sensitivity * frameScale * coordinateScale;
            state.virtualCursorY += stickY * sensitivity * frameScale * coordinateScale;
            markCursorAsJoystickDriven(slotId);
            UiInputModeController.notifyJoystickPointerActivity();
        } else {
            cursorClock(slotId).sample();
        }

        int width = cursorSpaceWidth(mc, slotId, screen);
        int height = cursorSpaceHeight(mc, slotId, screen);
        state.virtualCursorX = Math.max(0, Math.min(width, state.virtualCursorX));
        state.virtualCursorY = Math.max(0, Math.min(height, state.virtualCursorY));

        applyControllerCursorMagnet(screen, slotId, joystickMovedCursor);
        if (joystickMovedCursor) {
            InputActionHandler.dragCarriedStack(screen);
        }
    }

    private static void applyControllerCursorMagnet(
            Screen screen,
            int slotId,
            boolean joystickMovedCursor
    ) {
        LocalCursorState state = cursorState(slotId);
        if (joystickMovedCursor
                || UiInputModeController.isFocusNavigationActive()
                || screen.isDragging()
                || InputActionHandler.hasActivePointerGesture()
                || !isJoystickCursorActive(slotId)) {
            return;
        }

        CustomItemSlotLayout layout = CustomItemSlotLayout.active(screen);
        if (layout == null) {
            return;
        }

        CursorMagnetTarget target = layout.cursorMagnetTargetAt(
                state.virtualCursorX,
                state.virtualCursorY
        );
        if (target == null) {
            if (state.cursorInputSource == CursorInputSource.MAGNET) {
                state.cursorInputSource = CursorInputSource.JOYSTICK;
                resetFocusCursorAnimation(slotId, state.virtualCursorX, state.virtualCursorY);
            }
            return;
        }

        if (state.cursorInputSource == CursorInputSource.MAGNET
                && Math.abs(state.focusCursorAnimationTargetX - target.guiX()) < 0.01D
                && Math.abs(state.focusCursorAnimationTargetY - target.guiY()) < 0.01D) {
            return;
        }

        double visualX = visualCursorX(slotId);
        double visualY = visualCursorY(slotId);
        state.virtualCursorX = target.guiX();
        state.virtualCursorY = target.guiY();
        state.focusCursorAnimationStartX = visualX;
        state.focusCursorAnimationStartY = visualY;
        state.focusCursorAnimationTargetX = target.guiX();
        state.focusCursorAnimationTargetY = target.guiY();
        state.focusCursorAnimationActive = true;
        state.cursorInputSource = CursorInputSource.MAGNET;
    }

    public static boolean isJoystickCursorActive() {
        return isJoystickCursorActive(currentCursorSlotId());
    }

    public static boolean isJoystickCursorActive(int slotId) {
        CursorInputSource source = cursorState(slotId).cursorInputSource;
        return source == CursorInputSource.JOYSTICK || source == CursorInputSource.MAGNET;
    }

    public static boolean isVirtualCursorActive() {
        return isVirtualCursorActive(currentCursorSlotId());
    }

    public static boolean isVirtualCursorActive(int slotId) {
        return cursorState(slotId).cursorInputSource != CursorInputSource.MOUSE;
    }

    public static boolean isControllerCursorActive() {
        return isControllerCursorActive(currentCursorSlotId());
    }

    public static boolean isControllerCursorActive(int slotId) {
        return isVirtualCursorActive(slotId);
    }

    public static boolean isPhysicalMouseCursorActive() {
        return isPhysicalMouseCursorActive(currentCursorSlotId());
    }

    public static boolean isPhysicalMouseCursorActive(int slotId) {
        return cursorState(slotId).cursorInputSource == CursorInputSource.MOUSE;
    }

    public static boolean isFocusSlotCursorActive() {
        return isFocusSlotCursorActive(currentCursorSlotId());
    }

    public static boolean isFocusSlotCursorActive(int slotId) {
        return cursorState(slotId).cursorInputSource == CursorInputSource.FOCUS_SLOT;
    }

    public static int resolveScreenMouseX(int vanillaMouseX) {
        return resolveScreenMouseX(currentCursorSlotId(), vanillaMouseX);
    }

    public static int resolveScreenMouseX(int slotId, int vanillaMouseX) {
        if (UiInputModeController.shouldSuppressPointerHover()) {
            return Integer.MIN_VALUE;
        }

        return isVirtualCursorActive(slotId) ? (int) Math.round(cursorState(slotId).virtualCursorX) : vanillaMouseX;
    }

    public static int resolveScreenMouseY(int vanillaMouseY) {
        return resolveScreenMouseY(currentCursorSlotId(), vanillaMouseY);
    }

    public static int resolveScreenMouseY(int slotId, int vanillaMouseY) {
        if (UiInputModeController.shouldSuppressPointerHover()) {
            return Integer.MIN_VALUE;
        }

        return isVirtualCursorActive(slotId) ? (int) Math.round(cursorState(slotId).virtualCursorY) : vanillaMouseY;
    }

    public static double visualCursorX() {
        return visualCursorX(currentCursorSlotId());
    }

    public static double visualCursorX(int slotId) {
        return resolveFocusAnimatedCursorX(slotId);
    }

    public static double visualCursorY() {
        return visualCursorY(currentCursorSlotId());
    }

    public static double visualCursorY(int slotId) {
        return resolveFocusAnimatedCursorY(slotId);
    }

    public static double cursorX() {
        return cursorX(currentCursorSlotId());
    }

    public static double cursorX(int slotId) {
        return cursorState(slotId).virtualCursorX;
    }

    public static double cursorY() {
        return cursorY(currentCursorSlotId());
    }

    public static double cursorY(int slotId) {
        return cursorState(slotId).virtualCursorY;
    }

    public static void moveVirtualCursorToFocusedItemSlot(double guiX, double guiY) {
        moveVirtualCursorToFocusedItemSlot(currentCursorSlotId(), guiX, guiY);
    }

    public static void moveVirtualCursorToFocusedItemSlot(int slotId, double guiX, double guiY) {
        setCursorPosition(slotId, guiX, guiY, true);
    }

    public static void moveCursorTo(double guiX, double guiY) {
        setCursorPosition(currentCursorSlotId(), guiX, guiY, false);
    }

    public static void moveCursorTo(int slotId, double guiX, double guiY) {
        setCursorPosition(slotId, guiX, guiY, false);
    }

    private static void setCursorPosition(int slotId, double guiX, double guiY, boolean animate) {
        ClientSlots.requireSlotId(slotId);
        Minecraft minecraft = Minecraft.getInstance();
        Screen screen = ClientRuntime.INSTANCE.slots().slot(slotId).screenState().screen();
        int width = cursorSpaceWidth(minecraft, slotId, screen);
        int height = cursorSpaceHeight(minecraft, slotId, screen);
        double targetX = Math.max(0.0D, Math.min(width, guiX));
        double targetY = Math.max(0.0D, Math.min(height, guiY));
        LocalCursorState state = cursorState(slotId);
        double visualX = visualCursorX(slotId);
        double visualY = visualCursorY(slotId);
        state.virtualCursorX = targetX;
        state.virtualCursorY = targetY;
        state.lastScreen = screen;
        state.cursorInputSource = CursorInputSource.FOCUS_SLOT;
        if (animate) {
            state.focusCursorAnimationStartX = visualX;
            state.focusCursorAnimationStartY = visualY;
            state.focusCursorAnimationTargetX = targetX;
            state.focusCursorAnimationTargetY = targetY;
            state.focusCursorAnimationActive = true;
        } else {
            resetFocusCursorAnimation(slotId, targetX, targetY);
        }
    }

    public static void centerCursor() {
        centerCursor(currentCursorSlotId());
    }

    public static void centerCursor(int slotId) {
        ClientSlots.requireSlotId(slotId);
        Minecraft minecraft = Minecraft.getInstance();
        Screen screen = ClientRuntime.INSTANCE.slots().slot(slotId).screenState().screen();
        moveCursorTo(
            slotId,
            cursorSpaceWidth(minecraft, slotId, screen) / 2.0D,
            cursorSpaceHeight(minecraft, slotId, screen) / 2.0D
        );
    }

    public static void releaseFocusedItemSlotCursor() {
        releaseFocusedItemSlotCursor(currentCursorSlotId());
    }

    public static void releaseFocusedItemSlotCursorToJoystick() {
        int slotId = currentCursorSlotId();
        LocalCursorState state = cursorState(slotId);
        if (state.cursorInputSource != CursorInputSource.FOCUS_SLOT) {
            return;
        }

        double visualX = visualCursorX(slotId);
        double visualY = visualCursorY(slotId);
        state.virtualCursorX = visualX;
        state.virtualCursorY = visualY;
        state.cursorInputSource = CursorInputSource.JOYSTICK;
        resetFocusCursorAnimation(slotId, visualX, visualY);
    }

    public static void releaseFocusedItemSlotCursor(int slotId) {
        LocalCursorState state = cursorState(slotId);
        if (state.cursorInputSource == CursorInputSource.FOCUS_SLOT) {
            state.cursorInputSource = CursorInputSource.MOUSE;
        }
        resetFocusCursorAnimation(slotId, state.virtualCursorX, state.virtualCursorY);
    }

    public static void activatePhysicalMouseCursor(Minecraft minecraft) {
        activatePhysicalMouseCursor(minecraft, currentCursorSlotId());
    }

    private static void activatePhysicalMouseCursor(Minecraft minecraft, int slotId) {
        if (minecraft == null || !InputApi.canPhysicalMouseDriveSlot(slotId)) {
            return;
        }
        LocalCursorState state = cursorState(slotId);
        markCursorAsMouseDriven(slotId);
        resetMouseSourceObservation(minecraft, state);
        if (ClientRuntime.INSTANCE.slots().slot(slotId).screenState().screen() != null) {
            syncVirtualCursorWithMouse(minecraft, slotId);
        }
    }

    public static void notifyPhysicalMouseMove(double rawMouseX, double rawMouseY) {
        Minecraft minecraft = Minecraft.getInstance();
        int slotId = InputApi.keyboardMouseSlotId();
        if (minecraft == null || !InputApi.canPhysicalMouseDriveSlot(slotId)) {
            return;
        }

        LocalCursorState state = cursorState(slotId);
        Screen screen = ClientRuntime.INSTANCE.slots().slot(slotId).screenState().screen();
        if (screen != state.lastScreen || !state.hasObservedRawMousePosition) {
            state.lastObservedRawMouseX = rawMouseX;
            state.lastObservedRawMouseY = rawMouseY;
            state.hasObservedRawMousePosition = true;
            return;
        }

        boolean moved = Math.abs(rawMouseX - state.lastObservedRawMouseX) >= RAW_MOUSE_MOVE_EPSILON
            || Math.abs(rawMouseY - state.lastObservedRawMouseY) >= RAW_MOUSE_MOVE_EPSILON;
        state.lastObservedRawMouseX = rawMouseX;
        state.lastObservedRawMouseY = rawMouseY;
        if (!moved) {
            return;
        }

        InputApi.markMouseMove(rawMouseX, rawMouseY);
        activatePhysicalMouseCursor(minecraft, slotId);
        UiInputModeController.notifyPhysicalPointerActivity();
    }

    public static void centerControllerCursorForScreen() {
        centerControllerCursorForScreen(currentCursorSlotId());
    }

    public static void centerControllerCursorForScreen(int slotId) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return;
        }

        centerVirtualCursor(minecraft, slotId);
        markCursorAsJoystickDriven(slotId);
    }

    public static void centerPhysicalCursorForScreen(int slotId) {
        Minecraft minecraft = Minecraft.getInstance();
        ViewportArea viewport = viewportForSlot(slotId);
        if (minecraft == null || viewport == null || !InputApi.canPhysicalMouseDriveSlot(slotId)) {
            return;
        }

        double windowX = viewport.windowX() + viewport.windowWidth() / 2.0D;
        double windowY = viewport.windowY() + viewport.windowHeight() / 2.0D;
        GLFW.glfwSetCursorPos(minecraft.getWindow().handle(), windowX, windowY);

        MouseHandlerAccessor mouse = (MouseHandlerAccessor)minecraft.mouseHandler;
        mouse.javaReforged$setXpos(windowX);
        mouse.javaReforged$setYpos(windowY);

        LocalCursorState state = cursorState(slotId);
        state.lastObservedRawMouseX = windowX;
        state.lastObservedRawMouseY = windowY;
        state.hasObservedRawMousePosition = true;
        if (state.cursorInputSource == CursorInputSource.MOUSE) {
            syncVirtualCursorWithMouse(minecraft, slotId);
        }
    }

    static void dispatchFocusNavigation(Screen screen, int keyCode) {
        if (UiInputModeController.prepareForFocusNavigation(keyCode)) {
            syncVirtualCursorToFocusedComponent(screen);
            screen.afterKeyboardAction();
            return;
        }
        UiAction directionalAction = switch (keyCode) {
            case GLFW.GLFW_KEY_LEFT -> UiAction.MOVE_LEFT;
            case GLFW.GLFW_KEY_RIGHT -> UiAction.MOVE_RIGHT;
            case GLFW.GLFW_KEY_UP -> UiAction.MOVE_UP;
            case GLFW.GLFW_KEY_DOWN -> UiAction.MOVE_DOWN;
            default -> null;
        };

        if (directionalAction != null && dispatchActionToFocusedElement(screen, directionalAction)) {
            syncVirtualCursorToFocusedComponent(screen);
            screen.afterKeyboardAction();
            return;
        }

        if (directionalAction != null
                && screen instanceof UiActionHandler screenHandler
                && screenHandler.handleUiAction(directionalAction)) {
            syncVirtualCursorToFocusedComponent(screen);
            screen.afterKeyboardAction();
            return;
        }

        boolean containerFocusNavigation = screen instanceof AbstractContainerScreen<?>;
        boolean handled = UiInputModeController.applyUnifiedContainerFocusNavigation(screen, keyCode);
        if (!handled && !containerFocusNavigation) {
            if (directionalAction != null && focusedElement(screen) instanceof GamepadTextInput) {
                handled = moveFocusFromTextInput(screen, directionalAction);
            } else {
                handled = screen.keyPressed(new net.minecraft.client.input.KeyEvent(keyCode, 0, 0));
            }
        }
        if (handled) {
            syncVirtualCursorToFocusedComponent(screen);
        }
        screen.afterKeyboardAction();
    }

    private static boolean moveFocusFromTextInput(Screen screen, UiAction action) {
        ScreenDirection direction = switch (action) {
            case MOVE_LEFT -> ScreenDirection.LEFT;
            case MOVE_RIGHT -> ScreenDirection.RIGHT;
            case MOVE_UP -> ScreenDirection.UP;
            case MOVE_DOWN -> ScreenDirection.DOWN;
            default -> throw new IllegalArgumentException("Expected a directional action");
        };
        ComponentPath next = screen.nextFocusPath(new FocusNavigationEvent.ArrowNavigation(direction));
        if (next == null) {
            return false;
        }
        screen.clearFocus();
        next.applyFocus(true);
        return true;
    }

    private static boolean dispatchActionToFocusedElement(Screen screen, UiAction action) {
        GuiEventListener focused = focusedElement(screen);
        return focused instanceof UiActionHandler handler
            && handler.handleUiAction(action);
    }

    static boolean focusedElementPrefersDirectAction(Screen screen) {
        GuiEventListener focused = focusedElement(screen);

        return focused instanceof UiActionHandler handler
            && handler.prefersDirectFocusAction();
    }

    static boolean activateFocusedElement(Screen screen, int mouseButton) {
        if (screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> containerScreen
            && ContainerItemSlotFocusController.isVanillaItemSlotFocusActive(containerScreen)) {
            return ContainerInventoryActionHandler.pickupFocusedOrHoveredSlot(containerScreen, mouseButton);
        }

        if (mouseButton == 0 || mouseButton == 1) {
            GuiEventListener focused = focusedElement(screen);
            if (mouseButton == 0 && GamepadKeyboardController.activateFocused(screen)) {
                return true;
            }
            if (focused instanceof UiActionHandler handler) {
                UiAction action = mouseButton == 0 ? UiAction.ACCEPT : UiAction.ALTERNATE;
                boolean handled = handler.handleUiAction(action);
                if (handled) {
                    playHandledWidgetSound(screen, handler, action);
                    syncVirtualCursorToFocusedComponent(screen);
                }
                return handled;
            }
        }

        return false;
    }

    static boolean dispatchFocusedUiAction(Screen screen, UiAction action) {
        GuiEventListener focused = focusedElement(screen);
        if (focused instanceof UiActionHandler handler && handler.handleUiAction(action)) {
            playHandledWidgetSound(screen, handler, action);
            return true;
        }

        if (screen instanceof UiActionHandler handler && handler.handleUiAction(action)) {
            playHandledWidgetSound(screen, handler, action);
            return true;
        }
        return false;
    }

    private static void playHandledWidgetSound(Screen screen, UiActionHandler handler, UiAction action) {
        if (Minecraft.getInstance().gui.screen() != screen) {
            return;
        }
        if (handler instanceof JavaBaseWidget widget) {
            widget.playDownSound(Minecraft.getInstance().getSoundManager());
        }
    }

    static FocusedElementCenter focusedElementCenter(Screen screen) {
        GuiEventListener focused = focusedElement(screen);
        if (focused == null) {
            return null;
        }

        ScreenRectangle rectangle = focused.getRectangle();
        if (rectangle.width() <= 0 || rectangle.height() <= 0) {
            return null;
        }
        return new FocusedElementCenter(
            rectangle.left() + rectangle.width() / 2.0D,
            rectangle.top() + rectangle.height() / 2.0D
        );
    }

    static void dispatchBack(Screen screen) {
        screen.onClose();
        Minecraft.getInstance().getSoundManager().play(
            SimpleSoundInstance.forUI(ModSounds.UI_BACK.get(), 1.0F, 1.0F)
        );
    }

    static void dispatchUiAction(Screen screen, UiAction action) {
        if (action.isDirectional()) {
            int keyCode = switch (action) {
                case MOVE_LEFT -> GLFW.GLFW_KEY_LEFT;
                case MOVE_RIGHT -> GLFW.GLFW_KEY_RIGHT;
                case MOVE_UP -> GLFW.GLFW_KEY_UP;
                case MOVE_DOWN -> GLFW.GLFW_KEY_DOWN;
                default -> throw new IllegalStateException("Unexpected directional UI action: " + action);
            };
            if (UiInputModeController.prepareForFocusNavigation(keyCode)) {
                syncVirtualCursorToFocusedComponent(screen);
                return;
            }
        }
        if (screen instanceof UiActionHandler handler && handler.handleUiAction(action)) {
            syncVirtualCursorToFocusedComponent(screen);
        }
    }

    public static void trackFocusedCursorDuringScroll(Screen screen) {
        if (screen == null || !UiInputModeController.isFocusNavigationActive()) {
            return;
        }

        ScrollPanelElement viewport = focusedScrollViewport(screen);
        GuiEventListener focused = focusedElement(screen);
        if (viewport == null || focused == null || !viewport.hasActiveScrollTransition()) {
            return;
        }

        ScreenRectangle rectangle = focused.getRectangle();
        double centerX = rectangle.left() + rectangle.width() / 2.0D;
        double centerY = rectangle.top() + rectangle.height() / 2.0D;
        double viewportRight = viewport.getX() + viewport.getWidth();
        double viewportBottom = viewport.getY() + viewport.getHeight();

        trackVirtualCursorAtFocus(
                Math.max(viewport.getX(), Math.min(viewportRight, centerX)),
                Math.max(viewport.getY(), Math.min(viewportBottom, centerY))
        );
    }

    private static void syncVirtualCursorToFocusedComponent(Screen screen) {
        if (screen == null || !UiInputModeController.isFocusNavigationActive()) {
            return;
        }

        if (screen instanceof AbstractContainerScreen<?> containerScreen
                && ContainerItemSlotFocusController.isVanillaItemSlotFocusActive(containerScreen)) {

            ContainerItemSlotFocusController.FocusedItemSlotCenter center =
                    ContainerItemSlotFocusController.getFocusedItemSlotCenter(containerScreen);

            if (center != null) {
                moveVirtualCursorToFocusedItemSlot(center.guiX(), center.guiY());
            }

            return;
        }

        GuiEventListener focused = focusedElement(screen);
        if (focused == null) {
            return;
        }

        ScreenRectangle rectangle = focused.getRectangle();
        double centerX = rectangle.left() + rectangle.width() / 2.0D;
        double centerY = rectangle.top() + rectangle.height() / 2.0D;

        moveVirtualCursorToFocusedItemSlot(centerX, centerY);
    }

    public static void syncVirtualCursorToFocus(Screen screen) {
        syncVirtualCursorToFocusedComponent(screen);
    }

    private static GuiEventListener focusedElement(Screen screen) {
        return UiInputModeController.focusedElement(screen);
    }

    private static ScrollPanelElement focusedScrollViewport(Screen screen) {
        GuiEventListener current = screen;
        ScrollPanelElement viewport = null;
        while (current instanceof ContainerEventHandler container) {
            if (current instanceof ScrollPanelElement panel) {
                viewport = panel;
            }
            GuiEventListener child = container.getFocused();
            if (child == null || child == current) {
                break;
            }
            current = child;
        }
        return current == screen ? null : viewport;
    }

    private static void trackVirtualCursorAtFocus(double guiX, double guiY) {
        int slotId = currentCursorSlotId();
        LocalCursorState state = cursorState(slotId);
        state.virtualCursorX = guiX;
        state.virtualCursorY = guiY;
        state.cursorInputSource = CursorInputSource.FOCUS_SLOT;

        resetFocusCursorAnimation(slotId, guiX, guiY);
    }

    private static void syncVirtualCursorWithMouse(Minecraft mc, int slotId) {
        if (!InputApi.canPhysicalMouseDriveSlot(slotId)) {
            return;
        }

        LocalCursorState state = cursorState(slotId);
        ViewportArea viewport = viewportForSlot(slotId);
        if (viewport != null) {
            Screen screen = ClientRuntime.INSTANCE.slots().slot(slotId).screenState().screen();
            state.virtualCursorX = ScreenFramebufferSpace.windowMouseX(
                screen, viewport, mc.mouseHandler.xpos()
            );
            state.virtualCursorY = ScreenFramebufferSpace.windowMouseY(
                screen, viewport, mc.mouseHandler.ypos()
            );
        } else {
            state.virtualCursorX = MouseCoordinates.rawMouseToGlobalGuiX(mc, mc.mouseHandler.xpos());
            state.virtualCursorY = MouseCoordinates.rawMouseToGlobalGuiY(mc, mc.mouseHandler.ypos());
        }
        resetFocusCursorAnimation(slotId, state.virtualCursorX, state.virtualCursorY);
    }

    private static void centerVirtualCursor(Minecraft mc, int slotId) {
        Screen screen = ClientRuntime.INSTANCE.slots().slot(slotId).screenState().screen();
        int width = cursorSpaceWidth(mc, slotId, screen);
        int height = cursorSpaceHeight(mc, slotId, screen);
        LocalCursorState state = cursorState(slotId);
        state.virtualCursorX = width / 2.0D;
        state.virtualCursorY = height / 2.0D;
        resetFocusCursorAnimation(slotId, state.virtualCursorX, state.virtualCursorY);
    }

    private static int cursorSpaceWidth(Minecraft mc, int slotId, Screen screen) {
        ViewportArea viewport = viewportForSlot(slotId);
        if (viewport != null) {
            return ScreenFramebufferSpace.width(
                screen, viewport, ViewportGuiScale.screenLogicalWidth(viewport)
            );
        }
        return screen != null && screen.width > 1 ? screen.width : Math.max(1, mc.getWindow().getGuiScaledWidth());
    }

    private static int cursorSpaceHeight(Minecraft mc, int slotId, Screen screen) {
        ViewportArea viewport = viewportForSlot(slotId);
        if (viewport != null) {
            return ScreenFramebufferSpace.height(
                screen, viewport, ViewportGuiScale.screenLogicalHeight(viewport)
            );
        }
        return screen != null && screen.height > 1 ? screen.height : Math.max(1, mc.getWindow().getGuiScaledHeight());
    }

    private static ViewportArea viewportForSlot(int slotId) {
        Integer currentSlotId = SlotExecution.currentSlotIdOrNull();
        if (currentSlotId != null && currentSlotId == slotId) {
            return Viewport.currentOrNull();
        }
        return ClientRuntime.INSTANCE.viewports().viewportOrNull(slotId);
    }

    private static void resetMouseSourceObservation(Minecraft mc, LocalCursorState state) {
        state.lastObservedRawMouseX = mc.mouseHandler.xpos();
        state.lastObservedRawMouseY = mc.mouseHandler.ypos();
        state.hasObservedRawMousePosition = true;
    }

    private static void markCursorAsJoystickDriven(int slotId) {
        InputApi.markGamepadInput();
        LocalCursorState state = cursorState(slotId);
        state.cursorInputSource = CursorInputSource.JOYSTICK;
        resetFocusCursorAnimation(slotId, state.virtualCursorX, state.virtualCursorY);
    }

    private static void markCursorAsMouseDriven(int slotId) {
        InputApi.markKeyboardMouseInput();
        LocalCursorState state = cursorState(slotId);
        state.cursorInputSource = CursorInputSource.MOUSE;
        resetFocusCursorAnimation(slotId, state.virtualCursorX, state.virtualCursorY);
    }

    private static double resolveFocusAnimatedCursorX(int slotId) {
        LocalCursorState state = cursorState(slotId);
        if (!isAnimatedCursorSource(state.cursorInputSource) || !state.focusCursorAnimationActive) {
            return state.virtualCursorX;
        }

        return CursorAnimator.value(FOCUS_CURSOR_ANIMATION_X + "." + normalizedSlotId(slotId))
            .fromTo((float) state.focusCursorAnimationStartX, (float) state.focusCursorAnimationTargetX)
            .time(FOCUS_CURSOR_ANIMATION_MS)
            .ease(2.0F, 2.0F)
            .getFloat();
    }

    private static double resolveFocusAnimatedCursorY(int slotId) {
        LocalCursorState state = cursorState(slotId);
        if (!isAnimatedCursorSource(state.cursorInputSource) || !state.focusCursorAnimationActive) {
            return state.virtualCursorY;
        }

        return CursorAnimator.value(FOCUS_CURSOR_ANIMATION_Y + "." + normalizedSlotId(slotId))
            .fromTo((float) state.focusCursorAnimationStartY, (float) state.focusCursorAnimationTargetY)
            .time(FOCUS_CURSOR_ANIMATION_MS)
            .ease(2.0F, 2.0F)
            .getFloat();
    }

    private static void resetFocusCursorAnimation(int slotId, double x, double y) {
        LocalCursorState state = cursorState(slotId);
        state.focusCursorAnimationActive = false;
        state.focusCursorAnimationStartX = x;
        state.focusCursorAnimationStartY = y;
        state.focusCursorAnimationTargetX = x;
        state.focusCursorAnimationTargetY = y;
        int normalizedSlotId = normalizedSlotId(slotId);
        CursorAnimator.value(FOCUS_CURSOR_ANIMATION_X + "." + normalizedSlotId).fromTo((float) x, (float) x).time(0).getFloat();
        CursorAnimator.value(FOCUS_CURSOR_ANIMATION_Y + "." + normalizedSlotId).fromTo((float) y, (float) y).time(0).getFloat();
    }

    private static boolean isAnimatedCursorSource(CursorInputSource source) {
        return source == CursorInputSource.FOCUS_SLOT || source == CursorInputSource.MAGNET;
    }

    private static int currentCursorSlotId() {
        Integer slotId = SlotExecution.currentSlotIdOrNull();
        return slotId != null ? slotId : InputApi.keyboardMouseSlotId();
    }

    private static LocalCursorState cursorState(int slotId) {
        return CURSOR_STATES[normalizedSlotId(slotId)];
    }

    private static InputFrameClock cameraClock(int slotId) {
        return CAMERA_CLOCKS[normalizedSlotId(slotId)];
    }

    private static InputFrameClock cursorClock(int slotId) {
        return CURSOR_CLOCKS[normalizedSlotId(slotId)];
    }

    private static void resetCameraTiming(int slotId) {
        cameraClock(slotId).reset();
    }

    private static int normalizedSlotId(int slotId) {
        return Math.max(0, Math.min(ClientSlots.MAX_SLOTS - 1, slotId));
    }

    private static boolean hasAnyGamepadConnected() {
        for (int slotId = 0; slotId < ClientSlots.MAX_SLOTS; slotId++) {
            if (ClientRuntime.INSTANCE.slots().slot(slotId).input().hasGamepad()) {
                return true;
            }
        }
        return false;
    }

    record FocusedElementCenter(double guiX, double guiY) {
    }
}
