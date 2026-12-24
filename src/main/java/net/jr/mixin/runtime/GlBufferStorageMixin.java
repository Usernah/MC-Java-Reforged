package net.jr.mixin.runtime;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.jr.Java_reforged;
import net.jr.api.platform.Platform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "com.mojang.blaze3d.opengl.BufferStorage")
public abstract class GlBufferStorageMixin {
    @ModifyExpressionValue(
        method = "create",
        at = @At(value = "FIELD", target = "Lorg/lwjgl/opengl/GLCapabilities;GL_ARB_buffer_storage:Z")
    )
    private static boolean javaReforged$disableAndroidPersistentMapping(boolean supported) {
        if (supported && Platform.isAndroid()) {
            Java_reforged.LOGGER.info("Persistent buffer mapping desactivado para la prueba de renderizado en Android.");
            return false;
        }
        return supported;
    }
}
