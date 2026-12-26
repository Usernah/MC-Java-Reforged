package net.jr.client.systemui.confirmation;

import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import net.jr.api.client.input.GamepadDigitalInput;
import net.jr.client.input.binding.NintendoLayout;
import net.jr.api.client.input.IGamepad;
import net.jr.api.client.render.Draw;
import net.jr.api.client.resource.Asset;
import net.jr.api.client.systemui.AbstractSystemPanel;
import net.jr.api.client.systemui.SystemUiCloseReason;
import net.jr.api.client.systemui.SystemUiHandle;
import net.jr.api.client.systemui.SystemUiRenderContext;
import net.jr.client.runtime.ClientRuntime;
import net.jr.client.systemui.SystemUiSounds;
import net.jr.registry.ModFonts;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

public final class ConfirmationMenu extends AbstractSystemPanel {
    private static final Asset PANEL = Asset.MOD("textures/system/panels/sign_in.png");
    private static final int WIDTH = 1006;
    private static final int HEIGHT = 662;
    private static final int BORDER = 3;
    private static final int PADDING = 48;
    private static final int ROW_HEIGHT = 84;
    private static final int TEXT_COLOR = 0xFF45484B;
    private static final int DISABLED_COLOR = 0xFF88898A;
    private static final int SELECTED_COLOR = 0xFFE4E4E4;
    private static final int SELECTED_BACKGROUND = 0xFF089E1C;

    private final Component description;
    private final List<Option> options;
    private final Runnable cancel;
    private final BooleanSupplier enabled;
    private final @Nullable IGamepad activator;
    private int selected;
    private @Nullable Bounds bounds;
    private @Nullable Runnable pendingAction;
    private boolean forcedClose;
    private boolean upDown;
    private boolean downDown;
    private boolean acceptDown;
    private boolean backDown;

    public ConfirmationMenu(Component title, Component description, List<Option> options,
                            Runnable cancel, BooleanSupplier enabled, @Nullable IGamepad activator) {
        super(title, WIDTH, HEIGHT);
        this.description = Objects.requireNonNull(description, "description");
        this.options = List.copyOf(options);
        if (this.options.isEmpty()) throw new IllegalArgumentException("Confirmation requires at least one option");
        this.cancel = Objects.requireNonNull(cancel, "cancel");
        this.enabled = Objects.requireNonNull(enabled, "enabled");
        this.activator = activator;
    }

    @Override
    public void opened(SystemUiHandle handle) {
        super.opened(handle);
        this.pendingAction = null;
        this.forcedClose = false;
        this.syncButtons();
    }

    @Override
    public void tick() {
        if (this.activator == null || !this.activator.connected()) return;
        if (this.isOpening() || !this.enabled.getAsBoolean()) {
            this.syncButtons();
            return;
        }
        boolean up = this.upPressed();
        boolean down = this.downPressed();
        boolean accept = this.pressed(NintendoLayout.confirm());
        boolean back = this.pressed(NintendoLayout.back());
        if (up && !this.upDown) this.moveSelection(-1);
        else if (down && !this.downDown) this.moveSelection(1);
        if (accept && !this.acceptDown) this.choose(this.options.get(this.selected).action(), SystemUiCloseReason.COMPLETED);
        else if (back && !this.backDown) this.choose(this.cancel, SystemUiCloseReason.CANCELLED);
        this.upDown = up;
        this.downDown = down;
        this.acceptDown = accept;
        this.backDown = back;
    }

    @Override
    protected void renderPanel(SystemUiRenderContext context, Bounds bounds) {
        Draw.image(PANEL, bounds.x(), bounds.y(), bounds.width(), bounds.height())
            .pixelSnap().draw(context.graphics());
    }

    @Override
    protected void renderContent(SystemUiRenderContext context, Bounds bounds) {
        this.bounds = bounds;
        int firstRowY = this.firstRowY(bounds);
        int bodyHeight = Math.max(0, firstRowY - bounds.y() - 2 * PADDING);
        Draw.text(this.description, bounds.x() + PADDING, bounds.y() + PADDING)
            .font(ModFonts.Montserrat_bold).scale(1.0F).color(TEXT_COLOR).shadow(false)
            .wrap(bounds.width() - 2 * PADDING).maxHeight(bodyHeight).lineSpacing(8)
            .draw(context.graphics());

        boolean interactive = this.enabled.getAsBoolean();
        for (int index = 0; index < this.options.size(); index++) {
            int y = firstRowY + index * ROW_HEIGHT;
            boolean highlighted = interactive && index == this.selected;
            if (highlighted) {
                context.graphics().fill(bounds.x() + BORDER, y, bounds.right() - BORDER,
                    y + ROW_HEIGHT, SELECTED_BACKGROUND);
            }
            Draw.TextBuilder label = Draw.text(this.options.get(index).label())
                .font(ModFonts.Montserrat_bold).scale(1.0F).shadow(false)
                .color(!interactive ? DISABLED_COLOR : highlighted ? SELECTED_COLOR : TEXT_COLOR);
            label.position(bounds.x() + PADDING, y + (ROW_HEIGHT - label.height()) / 2);
            label.draw(context.graphics());
        }
    }

    private int firstRowY(Bounds bounds) {
        return bounds.bottom() - BORDER - this.options.size() * ROW_HEIGHT;
    }

    private int optionAt(double x, double y) {
        Bounds panel = this.bounds;
        if (panel == null || x < panel.x() + BORDER || x >= panel.right() - BORDER
                || y < this.firstRowY(panel) || y >= panel.bottom() - BORDER) return -1;
        return (int)((y - this.firstRowY(panel)) / ROW_HEIGHT);
    }

    @Override
    protected void onMouseMoved(double x, double y) {
        if (!this.enabled.getAsBoolean()) return;
        int index = this.optionAt(x, y);
        if (index >= 0) this.select(index);
    }

    @Override
    protected void onMouseButton(double x, double y, int button, int action) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || action != GLFW.GLFW_PRESS) return;
        int index = this.optionAt(x, y);
        if (index >= 0) this.choose(this.options.get(index).action(), SystemUiCloseReason.COMPLETED);
    }

    @Override
    protected void onKeyEvent(int action, KeyEvent event) {
        if (!this.enabled.getAsBoolean() || action != GLFW.GLFW_PRESS && action != GLFW.GLFW_REPEAT) return;
        switch (event.key()) {
            case GLFW.GLFW_KEY_UP -> this.moveSelection(-1);
            case GLFW.GLFW_KEY_DOWN -> this.moveSelection(1);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> this.choose(this.options.get(this.selected).action(), SystemUiCloseReason.COMPLETED);
            case GLFW.GLFW_KEY_ESCAPE -> this.choose(this.cancel, SystemUiCloseReason.CANCELLED);
            default -> { }
        }
    }

    private void moveSelection(int amount) {
        this.select(Math.floorMod(this.selected + amount, this.options.size()));
    }

    private void select(int index) {
        if (index != this.selected) {
            this.selected = index;
            SystemUiSounds.updateFocus(this, false);
            SystemUiSounds.updateFocus(this, true);
        }
    }

    private void choose(Runnable action, SystemUiCloseReason reason) {
        if (this.pendingAction != null || !this.enabled.getAsBoolean()) return;
        this.pendingAction = action;
        SystemUiSounds.playSelectButton();
        this.handle().close(reason);
    }

    @Override
    public void closing(SystemUiCloseReason reason) {
        this.forcedClose = reason == SystemUiCloseReason.FORCED;
        super.closing(reason);
    }

    @Override
    public boolean closeAnimationFinished() {
        return this.forcedClose || super.closeAnimationFinished();
    }

    @Override
    public void closed(SystemUiCloseReason reason) {
        Runnable action = this.pendingAction;
        this.pendingAction = null;
        if (action != null && (reason == SystemUiCloseReason.COMPLETED || reason == SystemUiCloseReason.CANCELLED)) {
            ClientRuntime.INSTANCE.slots().slot(this.handle().target().ownerSlot()).runForSlot(action);
        }
    }

    private boolean pressed(GamepadDigitalInput input) {
        return this.activator != null && this.activator.input().pressed(input);
    }

    private boolean upPressed() {
        return this.pressed(GamepadDigitalInput.DPAD_UP) || this.pressed(GamepadDigitalInput.STICK_LEFT_MOVE_UP);
    }

    private boolean downPressed() {
        return this.pressed(GamepadDigitalInput.DPAD_DOWN) || this.pressed(GamepadDigitalInput.STICK_LEFT_MOVE_DOWN);
    }

    private void syncButtons() {
        this.upDown = this.upPressed();
        this.downDown = this.downPressed();
        this.acceptDown = this.pressed(NintendoLayout.confirm());
        this.backDown = this.pressed(NintendoLayout.back());
    }

    public record Option(Component label, Runnable action) {
        public Option {
            Objects.requireNonNull(label, "label");
            Objects.requireNonNull(action, "action");
        }
    }
}
