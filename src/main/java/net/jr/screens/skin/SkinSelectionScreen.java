package net.jr.screens.skin;

import net.jr.api.client.local.Client;
import net.jr.api.client.ui.DslScreen;
import net.jr.api.client.ui.UiScreenFile;
import net.jr.client.components.widgets.Button;
import net.jr.client.components.widgets.SkinCarouselElement;
import net.jr.client.skin.UserSkinSelection;
import net.jr.client.user.UserManager;
import net.jr.client.user.UserProfile;
import net.jr.registry.ModUi;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class SkinSelectionScreen extends Screen implements DslScreen {
    private final Screen lastScreen;
    private UserProfile user;
    private SkinCarouselElement carousel;

    public SkinSelectionScreen(Screen lastScreen) {
        super(Component.translatable("skin.java_reforged.title"));
        this.lastScreen = lastScreen;
    }

    @Override
    public UiScreenFile dslFile() {
        return ModUi.SKIN_SELECTION_SCN;
    }

    @Override
    protected void init() {
        this.user = UserManager.get().activeUser(Client.slotId());
        if (this.user == null) {
            this.user = UserManager.get().fallbackUser(Client.slotId());
        }
        this.carousel = new SkinCarouselElement(
            this.dsl("skin_carousel"),
            ModUi.SKIN_SELECTION_DAT.readData(),
            UserSkinSelection.available(),
            this.user.skinId(),
            selected -> {
                UserSkinSelection.select(this.user, selected);
                this.minecraft.gui.setScreen(this.lastScreen);
            }
        );
        var done = this.dsl("done");
        if (done.isPresent()) {
            var back = new Button(done).onPress(button -> this.onClose());
            back.setMessage(Component.translatable("gui.back"));
        }
        this.setFocused(this.carousel);
    }

    @Override
    public void extractBackground(
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY,
        float partialTick
    ) {
        this.extractDslBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractRenderState(
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY,
        float partialTick
    ) {
        this.extractDslContent(graphics, mouseX, mouseY, partialTick);
        this.extractDslForeground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.lastScreen);
    }
}
