package net.jr.mixin.runtime;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.jr.api.client.local.Client;
import net.jr.api.client.render.Draw;
import net.jr.api.client.resource.Asset;
import net.jr.api.client.split.SplitScreen;
import net.jr.api.client.ui.Viewport;
import net.jr.client.runtime.render.pass.BottomHudPass;
import net.jr.client.runtime.render.pass.HudCompositionPass;
import net.jr.client.runtime.render.pass.HudPass;
import net.jr.client.runtime.render.state.HudCameraOverlayScope;
import net.jr.client.runtime.render.state.HudStateRouter;
import net.jr.client.runtime.ui.ChatRouter;
import net.jr.client.runtime.viewport.ViewportHudLayout;
import net.jr.client.runtime.viewport.ViewportSafeZone;
import net.jr.client.ui.hud.HudEffectLayout;
import net.jr.client.ui.presentation.UiPresentation;
import net.jr.client.ui.render.composition.BottomHudFramebufferLayout;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public abstract class HudMixin {
    @Unique
    private static final int javaReforged$vanillaEffectsRowStart = 1;
    @Unique
    private static final int javaReforged$vanillaEffectsStepY = 26;

    @Shadow
    @Final
    private static Identifier EFFECT_BACKGROUND_AMBIENT_SPRITE;

    @Shadow
    @Final
    private ChatComponent chat;

    @Shadow
    private float vignetteBrightness;

    @Inject(
            method = "extractCameraOverlays",
            at = @At("HEAD"),
            cancellable = true
    )
    private void javaReforged$skipCameraEffectsInsideTransparentHud(
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker,
            CallbackInfo ci
    ) {
        if (HudCameraOverlayScope.isSuppressed()) {
            ci.cancel();
        }
    }

    @Inject(
            method = "extractChat(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void javaReforged$deferChatAboveHud(
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker,
            CallbackInfo ci
    ) {
        if (ChatRouter.isHudChatDeferred()) {
            ci.cancel();
        }
    }

    @Inject(
        method = "extractEffects",
        at = @At(value = "INVOKE", target = "Lcom/google/common/collect/Ordering;natural()Lcom/google/common/collect/Ordering;")
    )
    private void javaReforged$readEffectLayout(
        GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci,
        @Share("effectLayout") LocalRef<HudEffectLayout> layout,
        @Share("effectSafeZone") LocalRef<ViewportSafeZone> safeZone
    ) {
        layout.set(HudEffectLayout.read());
        safeZone.set(ViewportSafeZone.current(graphics.guiWidth(), graphics.guiHeight()));
    }

    @ModifyExpressionValue(
        method = "extractEffects",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;guiWidth()I")
    )
    private int javaReforged$effectRightEdge(int width, @Share("effectSafeZone") LocalRef<ViewportSafeZone> safeZone) {
        return width - safeZone.get().right();
    }

    @ModifyConstant(
        method = "extractEffects",
        constant = {@Constant(intValue = 25), @Constant(intValue = 18), @Constant(intValue = 3)}
    )
    private int javaReforged$layoutEffectIcons(int original, @Share("effectLayout") LocalRef<HudEffectLayout> layout) {
        HudEffectLayout effects = layout.get();
        return switch (original) {
            case 25 -> effects.stepX();
            case 18 -> effects.iconSize();
            case 3 -> effects.iconInset();
            default -> original;
        };
    }

    @ModifyVariable(
        method = "extractEffects",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/effect/MobEffectInstance;isAmbient()Z"),
        name = "y"
    )
    private int javaReforged$offsetEffectRows(
        int y, @Local MobEffectInstance effect, @Share("effectLayout") LocalRef<HudEffectLayout> layout,
        @Share("effectSafeZone") LocalRef<ViewportSafeZone> safeZone
    ) {
        HudEffectLayout effects = layout.get();
        int rowY = y - javaReforged$vanillaEffectsRowStart + effects.rowStart() + safeZone.get().top();
        if (!effect.getEffect().value().isBeneficial()) {
            rowY += effects.stepY() - javaReforged$vanillaEffectsStepY;
        }
        return rowY;
    }

    @WrapOperation(
        method = "extractEffects",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"
        )
    )
    private void javaReforged$drawEffectBackground(
        GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier sprite,
        int x, int y, int width, int height, Operation<Void> original,
        @Share("effectLayout") LocalRef<HudEffectLayout> layout
    ) {
        HudEffectLayout effects = layout.get();
        Asset background = EFFECT_BACKGROUND_AMBIENT_SPRITE.equals(sprite)
            ? effects.ambientBackground()
            : effects.background();
        int size = effects.backgroundSize();
        if (background.find(Minecraft.getInstance().getResourceManager()).isPresent()) {
            Draw.imageFromMeta(background, x, y, size, size).config(effects.backgroundConfig()).draw(graphics);
        } else {
            original.call(graphics, pipeline, sprite, x, y, size, size);
        }
    }

    @Redirect(
            method = "tick()V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/ChatComponent;tick()V"
            )
    )
    private void javaReforged$tickGlobalChatOnce(ChatComponent chat) {
        HudPass.tickChat(chat);
    }

    @Redirect(
            method = {
                    "extractChat(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
                    "tick()V",
                    "getChat()Lnet/minecraft/client/gui/components/ChatComponent;",
                    "onDisconnected()V"
            },
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/gui/Hud;chat:Lnet/minecraft/client/gui/components/ChatComponent;"
            )
    )
    private ChatComponent javaReforged$useCurrentClientChat(Hud hud) {
        return ChatRouter.component(this.chat);
    }

    @Redirect(
            method = {"updateVignetteBrightness", "extractVignette"},
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/gui/Hud;vignetteBrightness:F",
                    opcode = Opcodes.GETFIELD
            )
    )
    private float javaReforged$getCurrentClientVignette(Hud hud) {
        return Client.currentOrNull() != null
                ? HudStateRouter.vignetteBrightness()
                : this.vignetteBrightness;
    }

    @Redirect(
            method = "updateVignetteBrightness",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/gui/Hud;vignetteBrightness:F",
                    opcode = Opcodes.PUTFIELD
            )
    )
    private void javaReforged$setCurrentClientVignette(Hud hud, float value) {
        if (Client.currentOrNull() != null) {
            HudStateRouter.setVignetteBrightness(value);
        } else {
            this.vignetteBrightness = value;
        }
    }

    @Inject(
            method = {
                    "extractHotbar",
                    "extractContextualInfoBarBackground",
                    "extractExperienceLevel",
                    "extractContextualInfoBar",
                    "maybeExtractSelectedItemName",
                    "maybeExtractSpectatorTooltip"
            },
            at = @At("HEAD"),
            cancellable = true
    )
    private void javaReforged$routeBottomHudWithDeltaToFramebuffer(
            GuiGraphicsExtractor graphics,
            DeltaTracker deltaTracker,
            CallbackInfo ci
    ) {
        if (BottomHudPass.isVanillaExtractionSuppressed()) {
            ci.cancel();
        }
    }

    @Inject(
            method = {
                    "extractHealthLevel",
                    "extractArmorLevel",
                    "extractFoodLevel",
                    "extractVehicleHealth",
                    "extractAirLevel"
            },
            at = @At("HEAD"),
            cancellable = true
    )
    private void javaReforged$routeBottomHudWithoutDeltaToFramebuffer(
            GuiGraphicsExtractor graphics,
            CallbackInfo ci
    ) {
        if (BottomHudPass.isVanillaExtractionSuppressed()) {
            ci.cancel();
        }
    }

    @ModifyArg(
            method = "extractItemHotbar",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V",
                    ordinal = 1
            ),
            index = 5
    )
    private int javaReforged$resizeHotbarSelectionHeight(int originalHeight) {
        return ViewportHudLayout.hotbarSelectionHeight();
    }



    @ModifyVariable(
            method = "extractSelectedItemName(Lnet/minecraft/client/gui/GuiGraphicsExtractor;I)V",
            at = @At("STORE"),
            name = "highlightTip")
    private Component javaReforged$selectedItemFont(Component original) {
        return UiPresentation.currentFont().apply(original);
    }

    @ModifyConstant(method = "extractCrosshair", constant = @Constant(intValue = 15))
    private int cambiarTamanoMira(int original) {
        var viewport = Viewport.currentOrNull();
        if (viewport == null) {
            return original;
        }
        float multiplier = Client.current().options().bottomHudScaleMultiplier(
            SplitScreen.isActive() || UiPresentation.isSmall()
        );
        float scale = BottomHudFramebufferLayout.relativeScale(
            viewport, HudCompositionPass.activeScale(), multiplier
        );
        return Math.max(1, Math.round(original * scale));
    }

    @ModifyExpressionValue(
            method = "nextContextualInfoState",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/waypoints/ClientWaypointManager;hasWaypoints()Z"
            )
    )
    private boolean javaReforged$applyLocatorBarPreference(boolean hasWaypoints) {
        return hasWaypoints && Client.current().options().showLocatorBar().get();
    }


}
