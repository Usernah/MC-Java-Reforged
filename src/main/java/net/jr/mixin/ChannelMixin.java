package net.jr.mixin;

import com.mojang.blaze3d.audio.Channel;
import net.jr.client.sound.bridge.MusicChannelBridge;
import net.jr.client.sound.runtime.StreamingChannelHandler;
import net.jr.client.sound.runtime.StreamingChannelState;
import net.minecraft.client.sounds.AudioStream;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Channel.class)
public abstract class ChannelMixin implements MusicChannelBridge {
    @Unique private @Nullable StreamingChannelState javaReforged$streamingState;

    @Inject(method = "attachBufferStream", at = @At("HEAD"))
    private void javaReforged$resetStream(AudioStream stream, CallbackInfo ci) {
        this.javaReforged$streamingState = null;
    }

    @Override
    public void javaReforged$enableMusicStreaming() {
        this.javaReforged$streamingState = StreamingChannelHandler.attachMusic((Channel) (Object) this);
    }

    @Inject(method = "play", at = @At("HEAD"))
    private void javaReforged$markStreamActive(CallbackInfo ci) {
        if (this.javaReforged$streamingState != null) {
            StreamingChannelHandler.played((Channel) (Object) this, this.javaReforged$streamingState);
        }
    }

    @Inject(method = "stop", at = @At("HEAD"))
    private void javaReforged$markStreamStopped(CallbackInfo ci) {
        if (this.javaReforged$streamingState != null) {
            StreamingChannelHandler.stopped(this.javaReforged$streamingState);
        }
    }

    @Inject(method = "updateStream", at = @At("HEAD"), cancellable = true)
    private void javaReforged$skipStoppedStreamRefill(CallbackInfo ci) {
        if (this.javaReforged$streamingState != null
                && StreamingChannelHandler.shouldSkipUpdate((Channel) (Object) this, this.javaReforged$streamingState)) {
            ci.cancel();
        }
    }

    @Inject(method = "updateStream", at = @At("TAIL"))
    private void javaReforged$updateStream(CallbackInfo ci) {
        if (this.javaReforged$streamingState != null) {
            StreamingChannelHandler.updated((Channel) (Object) this, this.javaReforged$streamingState);
        }
    }
}
