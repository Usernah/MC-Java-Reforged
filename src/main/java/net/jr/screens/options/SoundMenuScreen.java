package net.jr.screens.options;

import net.jr.api.client.ui.UiScreenFile;
import net.jr.registry.ModUi;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;

public final class SoundMenuScreen extends DslOptionsScreen {
    public SoundMenuScreen(Screen lastScreen, Options options) {
        super(lastScreen, options, Component.translatable("options.sounds.title"));
    }

    @Override
    public UiScreenFile dslFile() {
        return ModUi.SOUND_OPTIONS_SCN;
    }

    @Override
    protected void populateOptions() {
        for (SoundSource source : SoundSource.values()) {
            this.addOption("volume_" + source.getName(), this.options.getSoundSourceOptionInstance(source));
        }
        this.addOption("sound_device", this.options.soundDevice());
        this.addOption("directional_audio", this.options.directionalAudio());
        this.addOption("music_frequency", this.options.musicFrequency());
        this.addOption("music_toast", this.options.musicToast());
    }
}
