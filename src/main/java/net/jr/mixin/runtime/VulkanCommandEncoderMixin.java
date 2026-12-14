package net.jr.mixin.runtime;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.vulkan.VulkanTransientMemory;
import java.nio.ByteBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "com.mojang.blaze3d.vulkan.VulkanCommandEncoder")
public abstract class VulkanCommandEncoderMixin {
    @WrapOperation(
        method = "writeToTexture",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vulkan/VulkanTransientMemory;uploadStaging(Ljava/nio/ByteBuffer;JI)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"
        )
    )
    private GpuBufferSlice javaReforged$alignTextureUpload(
        VulkanTransientMemory memory,
        ByteBuffer source,
        long alignment,
        int usage,
        Operation<GpuBufferSlice> original,
        @Local(argsOnly = true) GpuTexture destination
    ) {
        // vkCmdCopyBufferToImage requires a buffer offset aligned to the destination texel block.
        return original.call(memory, source, (long) destination.getFormat().blockSize(), usage);
    }
}
