package net.jr.screens.options;

import net.jr.api.client.ui.UiScreenFile;
import net.jr.registry.ModUi;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class ChatMenuScreen extends DslOptionsScreen {
    public ChatMenuScreen(Screen lastScreen, Options options) {
        super(lastScreen, options, Component.translatable("options.chat.title"));
    }

    @Override
    public UiScreenFile dslFile() {
        return ModUi.CHAT_OPTIONS_SCN;
    }

    @Override
    protected void populateOptions() {
        this.addOption("visibility", this.options.chatVisibility());
        this.addOption("colors", this.options.chatColors());
        this.addOption("links", this.options.chatLinks());
        this.addOption("links_prompt", this.options.chatLinksPrompt());
        this.addOption("opacity", this.options.chatOpacity());
        this.addOption("background_opacity", this.options.textBackgroundOpacity());
        this.addOption("background_chat_only", this.options.backgroundForChatOnly());
        this.addOption("scale", this.options.chatScale());
        this.addOption("line_spacing", this.options.chatLineSpacing());
        this.addOption("delay", this.options.chatDelay());
        this.addOption("width", this.options.chatWidth());
        this.addOption("height_focused", this.options.chatHeightFocused());
        this.addOption("height_unfocused", this.options.chatHeightUnfocused());
        this.addOption("auto_suggestions", this.options.autoSuggestions());
        this.addOption("hide_matched_names", this.options.hideMatchedNames());
        this.addOption("reduced_debug", this.options.reducedDebugInfo());
        this.addOption("secure_chat_only", this.options.onlyShowSecureChat());
        this.addOption("save_drafts", this.options.saveChatDrafts());
    }
}
