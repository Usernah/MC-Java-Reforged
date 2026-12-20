package net.jr.mixin;

import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.jr.api.client.local.Client;
import net.jr.api.client.ui.DslScreen;
import net.jr.api.client.ui.UiScreenFile;
import net.jr.client.components.widgets.Button;
import net.jr.client.runtime.session.DisconnectHandler;
import net.jr.client.ui.dsl.UiDataContext;
import net.jr.client.ui.dsl.UiDocumentManager;
import net.jr.experimental_features.minigame.battle.BattlePhase;
import net.jr.experimental_features.minigame.client.BattleClientState;
import net.jr.experimental_features.minigame.glide.GlideRaceClient;
import net.jr.registry.ModUi;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import java.util.List;

@Mixin(DeathScreen.class)
public abstract class DeathScreenMixin extends Screen implements DslScreen {
    @Shadow private int delayTicker;
    @Shadow @Final private Component causeOfDeath;
    @Shadow @Final private Component deathScore;
    @Shadow @Final private boolean hardcore;
    @Shadow @Final private LocalPlayer player;
    @Shadow @Final private List<net.minecraft.client.gui.components.Button> exitButtons;
    @Shadow private net.minecraft.client.gui.components.Button exitToTitleButton;

    @Shadow private void handleExitToTitleScreen() { throw new AssertionError(); }

    @Unique private boolean javaReforged$usesDsl;
    @Unique private boolean javaReforged$automaticRespawn;
    @Unique private boolean javaReforged$respawnRequested;
    @Unique private Button javaReforged$respawnButton;
    @Unique private Button javaReforged$exitButton;

    protected DeathScreenMixin(Component title) {
        super(title);
    }

    @Override
    public UiScreenFile dslFile() {
        return ModUi.DEATH_SCN;
    }

    @Inject(method = "init", at = @At("HEAD"), cancellable = true)
    private void javaReforged$init(CallbackInfo ci) {
        boolean automatic = this.javaReforged$automaticRespawn
            || BattleClientState.isBattle() || GlideRaceClient.activeFor(this.player);
        if (!this.javaReforged$automaticRespawn) {
            this.delayTicker = 0;
            this.javaReforged$respawnRequested = false;
        }
        this.javaReforged$automaticRespawn = automatic;
        this.javaReforged$usesDsl = UiDocumentManager.getInstance().isCompiled(this.dslFile());
        this.javaReforged$respawnButton = null;
        this.javaReforged$exitButton = null;

        if (!this.javaReforged$usesDsl && !automatic) return;

        this.exitButtons.clear();
        this.exitToTitleButton = null;
        if (this.javaReforged$usesDsl) {
            this.javaReforged$exposeDeathData();
            if (!automatic) {
                this.javaReforged$respawnButton = new Button(this.dsl("respawn"))
                    .onPress(button -> {
                        this.javaReforged$respawnRequested = true;
                        button.setActive(false);
                        this.player.respawn();
                    });
                this.javaReforged$respawnButton.setMessage(Component.translatable(this.javaReforged$respawnKey()));
                this.javaReforged$respawnButton.setActive(this.javaReforged$respawnEnabled());
                this.javaReforged$exitButton = new Button(this.dsl("exit_world"))
                    .onPress(button -> {
                        if (!DisconnectHandler.disconnectCurrentSecondary(this.minecraft)) {
                            this.minecraft.getReportingContext().draftReportHandled(
                                this.minecraft, this, this::handleExitToTitleScreen, true);
                        }
                    });
                this.javaReforged$exitButton.setMessage(Component.translatable("deathScreen.titleScreen"));
                this.javaReforged$exitButton.setActive(this.javaReforged$buttonsEnabled());
            }
        }
        ci.cancel();
    }

    @Unique
    private void javaReforged$exposeDeathData() {
        UiDataContext data = this.dslData();
        data.exposeText("death.title", this.title::getString);
        data.exposeText("death.cause", () -> this.causeOfDeath == null ? "" : this.causeOfDeath.getString());
        data.exposeComponent("death.cause_component", () -> this.causeOfDeath == null ? Component.empty() : this.causeOfDeath);
        data.exposeBoolean("death.has_cause", () -> this.causeOfDeath != null);
        data.exposeNumber("death.score", this.player::getScore);
        data.exposeText("death.score_text", this.deathScore::getString);
        data.exposeComponent("death.score_component", () -> this.deathScore);
        data.exposeBoolean("death.hardcore", () -> this.hardcore);
        data.exposeBoolean("death.automatic_respawn", () -> this.javaReforged$automaticRespawn);
        data.exposeBoolean("death.respawn_requested", () -> this.javaReforged$respawnRequested);
        data.exposeNumber("death.elapsed_ticks", () -> this.delayTicker);
        data.exposeNumber("death.delay_ticks", () -> this.javaReforged$automaticRespawn ? 40 : 20);
        data.exposeNumber("death.remaining_ticks", this::javaReforged$remainingTicks);
        data.exposeNumber("death.remaining_seconds", () -> (this.javaReforged$remainingTicks() + 19) / 20);
        data.exposeBoolean("death.buttons_enabled", this::javaReforged$buttonsEnabled);
        data.exposeBoolean("death.respawn_enabled", this::javaReforged$respawnEnabled);
        data.exposeText("death.respawn_key", this::javaReforged$respawnKey);
        data.exposeText("death.respawn_label", () -> Component.translatable(this.javaReforged$respawnKey()).getString());
        data.exposeText("death.exit_key", () -> "deathScreen.titleScreen");
        data.exposeText("death.exit_label", () -> Component.translatable("deathScreen.titleScreen").getString());
        data.exposeBoolean("death.has_draft_report", () -> Client.current().isPrimary()
            && this.minecraft.getReportingContext().hasDraftReport());
    }

    @Inject(method = "lambda$init$1", at = @At("HEAD"), cancellable = true)
    private void javaReforged$exitSecondaryVanilla(net.minecraft.client.gui.components.Button button, CallbackInfo ci) {
        if (DisconnectHandler.disconnectCurrentSecondary(this.minecraft)) {
            ci.cancel();
        }
    }

    @Unique
    private String javaReforged$respawnKey() {
        return this.hardcore ? "deathScreen.spectate" : "deathScreen.respawn";
    }

    @Unique
    private boolean javaReforged$buttonsEnabled() {
        return !this.javaReforged$automaticRespawn && this.delayTicker >= 20;
    }

    @Unique
    private boolean javaReforged$respawnEnabled() {
        return this.javaReforged$buttonsEnabled() && !this.javaReforged$respawnRequested;
    }

    @Unique
    private int javaReforged$remainingTicks() {
        if (this.javaReforged$respawnRequested) return 0;
        return Math.max(0, (this.javaReforged$automaticRespawn ? 40 : 20) - this.delayTicker);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void javaReforged$automaticRespawn(CallbackInfo ci) {
        if (!this.javaReforged$automaticRespawn || this.javaReforged$respawnRequested) return;

        BattlePhase phase = BattleClientState.phase();
        boolean winnerSequence = phase == BattlePhase.WINNER_ANOUNCEMENT
            || phase == BattlePhase.FINISH || GlideRaceClient.resultsShowingFor(this.player);
        if (this.delayTicker < 40 && !winnerSequence) return;

        this.javaReforged$respawnRequested = true;
        this.player.respawn();
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void javaReforged$updateButtons(CallbackInfo ci) {
        if (this.javaReforged$respawnButton != null) {
            this.javaReforged$respawnButton.setActive(this.javaReforged$respawnEnabled());
        }
        if (this.javaReforged$exitButton != null) {
            this.javaReforged$exitButton.setActive(this.javaReforged$buttonsEnabled());
        }
    }

    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
    private void javaReforged$extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (!this.javaReforged$usesDsl) return;
        this.extractDslBackground(graphics, mouseX, mouseY, partialTick);
        ci.cancel();
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void javaReforged$extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (!this.javaReforged$usesDsl) return;
        this.extractDslContent(graphics, mouseX, mouseY, partialTick);
        this.extractDslForeground(graphics, mouseX, mouseY, partialTick);
        ci.cancel();
    }

    @Inject(method = "visitText", at = @At("HEAD"), cancellable = true)
    private void javaReforged$visitDslText(ActiveTextCollector output, CallbackInfo ci) {
        if (!this.javaReforged$usesDsl) return;
        if (this.causeOfDeath != null) this.dslContext().visitText("death_cause", output);
        ci.cancel();
    }

    @Redirect(method = "visitText", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/ActiveTextCollector;accept(Lnet/minecraft/client/gui/TextAlignment;IILnet/minecraft/network/chat/Component;)V"))
    private void javaReforged$hideAutomaticScore(ActiveTextCollector output, TextAlignment alignment, int x, int y, Component text) {
        if (text != this.deathScore || !this.javaReforged$automaticRespawn) output.accept(alignment, x, y, text);
    }

    @ModifyArgs(
        method = "handleExitToTitleScreen",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/DeathScreen$TitleConfirmScreen;<init>(Lit/unimi/dsi/fastutil/booleans/BooleanConsumer;Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/Component;)V")
    )
    private void javaReforged$configureExitConfirmation(Args args) {
        BooleanConsumer original = args.get(0);
        args.set(0, (BooleanConsumer) accepted -> {
            if (accepted) {
                original.accept(true);
            } else {
                this.minecraft.gui.setScreen((DeathScreen)(Object)this);
            }
        });
        args.set(3, CommonComponents.GUI_OK);
        args.set(4, CommonComponents.GUI_CANCEL);
    }
}
