package net.jr.mixin.runtime;

import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(CommandSuggestions.class)
public abstract class ChatCommandSuggestionsMixin {
    @Shadow @Final private EditBox input;

    @Redirect(
        method = {"showSuggestions", "extractUsage"},
        at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/screens/Screen;height:I")
    )
    private int javaReforged$anchorSuggestionsAboveChatInput(Screen screen) {
        return screen instanceof ChatScreen ? this.input.getY() + 12 : screen.height;
    }
}
