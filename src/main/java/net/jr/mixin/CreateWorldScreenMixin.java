package net.jr.mixin;

import net.jr.client.ui.dsl.UiDocumentManager;
import net.jr.registry.ModUi;
import net.jr.screens.MessageScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldScreenMixin {
    @ModifyArg(
        method = "queueLoadScreen",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;setScreenAndShow(Lnet/minecraft/client/gui/screens/Screen;)V"),
        index = 0
    )
    private static Screen javaReforged$useWorldPreparationPanel(Screen screen) {
        return javaReforged$replaceLoadingMessage(screen);
    }

    @ModifyArg(
        method = "applyNewPackConfig",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;setScreenAndShow(Lnet/minecraft/client/gui/screens/Screen;)V"),
        index = 0
    )
    private Screen javaReforged$useDatapackValidationPanel(Screen screen) {
        return javaReforged$replaceLoadingMessage(screen);
    }

    @Unique
    private static Screen javaReforged$replaceLoadingMessage(Screen screen) {
        if (screen.getClass() == GenericMessageScreen.class
                && UiDocumentManager.getInstance().isCompiled(ModUi.MESSAGE_SCREEN)) {
            return new MessageScreen(screen.getTitle());
        }
        return screen;
    }
}
