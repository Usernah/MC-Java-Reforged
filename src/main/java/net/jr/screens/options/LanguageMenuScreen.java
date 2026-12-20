package net.jr.screens.options;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.jr.api.client.ui.UiScreenFile;
import net.jr.client.components.widgets.EditBoxElement;
import net.jr.registry.ModUi;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.LanguageManager;
import net.minecraft.network.chat.Component;

public final class LanguageMenuScreen extends DslOptionsScreen {
    private final LanguageManager languages;
    private List<Map<String, ?>> rows = List.of();
    private String selectedLanguage;
    private String query = "";

    public LanguageMenuScreen(Screen lastScreen, Options options, LanguageManager languages) {
        super(lastScreen, options, Component.translatable("options.language.title"));
        this.languages = languages;
        this.selectedLanguage = languages.getSelected();
    }

    @Override
    public UiScreenFile dslFile() {
        return ModUi.LANGUAGE_OPTIONS_SCN;
    }

    @Override
    protected void populateOptions() {
        this.addOption("unicode_font", this.options.forceUnicodeFont());
        this.addOption("japanese_glyphs", this.options.japaneseGlyphVariants());
        if (!this.usesDsl()) return;

        this.updateLanguages(this.query);
        this.dslData().exposeCollection("languages.entries", () -> this.rows);
        var apply = this.bindButton("apply_language", button -> this.applyLanguage());
        if (apply != null) apply.setMessage(Component.translatable("gui.done"));
        var searchNode = this.dsl("search");
        if (searchNode.isPresent()) {
            var search = new EditBoxElement(searchNode);
            search.setHint(Component.translatable("gui.language.search"));
            search.setValue(this.query);
            search.setResponder(this::updateLanguages);
        }
    }

    private void updateLanguages(String query) {
        this.query = query;
        String filter = query.strip().toLowerCase(Locale.ROOT);
        this.rows = this.languages.getLanguages().entrySet().stream()
            .filter(entry -> entry.getKey().contains(filter)
                || entry.getValue().name().toLowerCase(Locale.ROOT).contains(filter)
                || entry.getValue().region().toLowerCase(Locale.ROOT).contains(filter))
            .<Map<String, ?>>map(entry -> Map.of(
                "label", entry.getValue().toComponent().getString(),
                "selected", entry.getKey().equals(this.selectedLanguage),
                "action", (Runnable) () -> this.chooseLanguage(entry.getKey())))
            .toList();
    }

    private void chooseLanguage(String code) {
        this.selectedLanguage = code;
        this.updateLanguages(this.query);
    }

    private void applyLanguage() {
        boolean changed = !this.selectedLanguage.equals(this.languages.getSelected());
        if (changed) {
            this.languages.setSelected(this.selectedLanguage);
            this.options.languageCode = this.selectedLanguage;
        }
        this.onClose();
        if (changed) this.minecraft.reloadResourcePacks();
    }
}
