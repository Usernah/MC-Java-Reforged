package net.jr.screens.options;

import java.util.List;
import net.jr.api.client.local.Client;
import net.jr.api.client.ui.UiScreenFile;
import net.jr.client.components.widgets.EditBoxElement;
import net.jr.client.components.widgets.JavaBaseWidget;
import net.jr.registry.ModUi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.WorldOptionsScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.MinecraftServer.MultiplayerScope;
import net.minecraft.util.HttpUtil;
import net.minecraft.world.level.GameType;

public final class MultiplayerMenuScreen extends DslOptionsScreen {
    private final IntegratedServer server;
    private final MultiplayerScope initialScope;
    private final int initialPort;
    private final OptionInstance<Boolean> lan;
    private final OptionInstance<GameType> gameMode;
    private final OptionInstance<Boolean> allowCommands;
    private MultiplayerScope wantedScope;
    private int port;
    private String portText;
    private Component portError;
    private EditBoxElement portEdit;

    private MultiplayerMenuScreen(Screen lastScreen, Options options, IntegratedServer server) {
        super(lastScreen, options, Component.translatable("options.multiplayer.title"));
        this.server = server;
        this.initialScope = server.getMultiplayerScope();
        this.wantedScope = this.initialScope;
        this.initialPort = this.initialScope == MultiplayerScope.LAN ? server.getPort() : 0;
        this.port = this.initialPort != 0 ? this.initialPort : HttpUtil.getAvailablePort();
        this.portText = this.initialPort != 0 ? String.valueOf(this.initialPort) : "";
        this.lan = OptionInstance.createBoolean("menu.multiplayerOptions.lan",
            this.initialScope == MultiplayerScope.LAN, enabled -> {
                this.wantedScope = enabled ? MultiplayerScope.LAN : MultiplayerScope.OFF;
                this.updatePortControls();
            });
        this.gameMode = new OptionInstance<>("selectWorld.gameMode", OptionInstance.noTooltip(),
            (caption, mode) -> Options.genericValueLabel(caption, mode.getShortDisplayName()),
            new OptionInstance.Enum<>(List.of(GameType.SURVIVAL, GameType.SPECTATOR, GameType.CREATIVE, GameType.ADVENTURE), GameType.CODEC),
            server.getGameTypeForOtherPlayers(), value -> {});
        this.allowCommands = OptionInstance.createBoolean("selectWorld.allowCommands", server.commandsAllowedForOtherPlayers());
    }

    public static boolean canOpen(Minecraft minecraft) {
        var client = Client.currentOrNull();
        return client != null && client.isPrimary() && minecraft.getSingleplayerServer() != null;
    }

    public static void open(Minecraft minecraft, Screen lastScreen) {
        if (canOpen(minecraft)) {
            minecraft.gui.setScreen(new MultiplayerMenuScreen(lastScreen, minecraft.options, minecraft.getSingleplayerServer()));
        }
    }

    @Override
    public UiScreenFile dslFile() {
        return ModUi.MULTIPLAYER_OPTIONS_SCN;
    }

    @Override
    protected void populateOptions() {
        this.portEdit = null;
        this.addOption("lan", this.lan);
        this.addOption("game_mode", this.gameMode);
        this.addOption("allow_commands", this.allowCommands);
        if (!this.usesDsl()) return;

        var section = this.bindButton("other_players", button -> {});
        if (section != null) section.setActive(false);
        var portNode = this.dsl("port");
        if (portNode.isPresent()) {
            this.portEdit = new EditBoxElement(portNode);
            this.portEdit.setMessage(Component.translatable("lanServer.port"));
            this.portEdit.setValue(this.portText);
            this.portEdit.setResponder(this::updatePort);
            this.updatePortControls();
        }
        this.dslData().exposeBoolean("multiplayer.port_valid", () -> this.portError == null);
        this.dslData().exposeText("multiplayer.port_error", () -> this.portError == null ? "" : this.portError.getString());
        if (this.server.isHardcore()) {
            this.disableOption("game_mode", this.gameMode, WorldOptionsScreen.GAME_MODE_DISABLED_HARDCORE_TOOLTIP);
            this.disableOption("allow_commands", this.allowCommands, WorldOptionsScreen.ALLOW_COMMANDS_DISABLED_TOOLTIP);
        }
    }

    private void disableOption(String id, OptionInstance<?> option, Tooltip tooltip) {
        if (this.optionWidget(id, option) instanceof JavaBaseWidget widget) {
            widget.setActive(false);
            widget.setTooltip(tooltip);
        }
    }

    private void updatePortControls() {
        if (this.portEdit == null) return;
        boolean enabled = this.wantedScope == MultiplayerScope.LAN;
        this.portEdit.setEditable(enabled);
        this.portEdit.setActive(enabled);
        if (!enabled) this.portEdit.setFocused(false);
        this.validatePort();
    }

    private void updatePort(String value) {
        this.portText = value;
        if (value.isBlank()) this.port = HttpUtil.getAvailablePort();
        this.validatePort();
    }

    private void validatePort() {
        this.portError = null;
        if (this.wantedScope == MultiplayerScope.LAN && !this.portText.isBlank()) {
            try {
                int parsed = Integer.parseInt(this.portText);
                if (parsed < 1024 || parsed > 65535) {
                    this.portError = Component.translatable("lanServer.port.invalid", 1024, 65535);
                } else if (parsed != this.initialPort && !HttpUtil.isPortAvailable(parsed)) {
                    this.portError = Component.translatable("lanServer.port.unavailable", 1024, 65535);
                } else {
                    this.port = parsed;
                }
            } catch (NumberFormatException exception) {
                this.portError = Component.translatable("lanServer.port.invalid", 1024, 65535);
            }
        }
        if (this.portEdit != null) {
            this.portEdit.setHint(this.wantedScope == MultiplayerScope.LAN ? Component.literal(String.valueOf(this.port)) : Component.empty());
            this.portEdit.setTooltip(this.portError == null ? null : Tooltip.create(this.portError));
        }
    }

    @Override
    public void onClose() {
        this.flushOptions();
        if (this.minecraft.getSingleplayerServer() != this.server) {
            super.onClose();
            return;
        }
        this.validatePort();
        if (this.portError != null) return;

        if (!this.server.isHardcore()) {
            if (this.server.getGameTypeForOtherPlayers() != this.gameMode.get()) {
                this.server.setGameTypeForOtherPlayers(this.gameMode.get());
            }
            if (this.server.commandsAllowedForOtherPlayers() != this.allowCommands.get()) {
                this.server.setCommandsAllowedForOtherPlayers(this.allowCommands.get());
            }
        }
        if (this.wantedScope != this.initialScope || (this.wantedScope == MultiplayerScope.LAN && this.port != this.initialPort)) {
            if (this.server.unpublishServer()) {
                this.sendPublishMessage(Component.translatable("menu.multiplayerOptions.publish.stopped"));
            }
            if (this.wantedScope == MultiplayerScope.LAN) {
                if (this.portText.isBlank() && !HttpUtil.isPortAvailable(this.port)) this.port = HttpUtil.getAvailablePort();
                Component message = this.server.publishServer(this.wantedScope, this.port)
                    ? Component.translatable("menu.multiplayerOptions.publish.started.lan", ComponentUtils.copyOnClickText(String.valueOf(this.port)))
                    : Component.translatable("commands.publish.failed");
                this.sendPublishMessage(message);
            }
            this.minecraft.getPlayerSocialManager().getPresenceHandler().tryUpdatePresence();
        }
        super.onClose();
    }

    private void sendPublishMessage(Component message) {
        this.minecraft.gui.hud.getChat().addClientSystemMessage(message);
        this.minecraft.getNarrator().saySystemQueued(message);
        this.minecraft.updateTitle();
    }
}
