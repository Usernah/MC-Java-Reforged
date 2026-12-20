package net.jr.experimental_features.minigame;

import java.nio.file.Files;
import java.util.Comparator;
import java.util.List;
import net.jr.experimental_features.minigame.glide.GlideRaceClient;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelStorageSource;

final class GlideWorldSelectionScreen extends Screen {
    private final Screen previous;
    private int page;
    private Component status = Component.empty();

    GlideWorldSelectionScreen(Screen previous) {
        super(Component.literal("Pistas guardadas de Glide"));
        this.previous = previous;
    }

    @Override
    protected void init() {
        List<String> worlds;
        try {
            worlds = this.minecraft.getLevelSource().findLevelCandidates().levels().stream()
                .filter(world -> Files.isRegularFile(world.path().resolve("glide.json")))
                .map(LevelStorageSource.LevelDirectory::directoryName)
                .sorted(Comparator.naturalOrder()).toList();
        } catch (Exception exception) {
            worlds = List.of();
            this.status = Component.literal("No se pudieron leer los mundos");
        }
        int pageSize = Math.max(1, (this.height - 100) / 24);
        int lastPage = Math.max(0, (worlds.size() - 1) / pageSize);
        this.page = Math.min(this.page, lastPage);
        int first = this.page * pageSize;
        int last = Math.min(worlds.size(), first + pageSize);
        for (int index = first; index < last; index++) {
            String world = worlds.get(index);
            this.addRenderableWidget(Button.builder(Component.literal(world),
                button -> GlideRaceClient.launchSavedWorld(this, world))
                .bounds(this.width / 2 - 100, 34 + (index - first) * 24, 200, 20).build());
        }
        int footer = this.height - 52;
        Button previousPage = this.addRenderableWidget(Button.builder(Component.literal("<"), button -> this.turnPage(-1))
            .bounds(this.width / 2 - 100, footer, 28, 20).build());
        Button nextPage = this.addRenderableWidget(Button.builder(Component.literal(">"), button -> this.turnPage(1))
            .bounds(this.width / 2 + 72, footer, 28, 20).build());
        previousPage.active = this.page > 0;
        nextPage.active = this.page < lastPage;
        this.addRenderableWidget(Button.builder(Component.literal("Abrir mundo para editar"),
            button -> this.minecraft.gui.setScreen(new SelectWorldScreen(this)))
            .bounds(this.width / 2 - 68, footer, 136, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Volver"), button -> this.onClose())
            .bounds(this.width / 2 - 100, this.height - 26, 200, 20).build());
        if (worlds.isEmpty() && this.status.getString().isEmpty()) {
            this.status = Component.literal("Guardá una pista como glide.json dentro de su mundo");
        }
    }

    private void turnPage(int direction) {
        this.page += direction;
        this.rebuildWidgets();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(this.font, this.title, this.width / 2, 14, 0xFFFFFFFF);
        graphics.centeredText(this.font, this.status, this.width / 2, this.height / 2, 0xFFFFFFFF);
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.previous);
    }
}
