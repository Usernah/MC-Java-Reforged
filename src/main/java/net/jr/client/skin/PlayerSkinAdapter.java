package net.jr.client.skin;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.IdentityHashMap;
import java.util.Map;
import net.jr.Java_reforged;
import net.jr.api.client.skin.SkinDefinition;
import net.minecraft.client.Minecraft;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

public final class PlayerSkinAdapter {
    private static final Map<SkinDefinition, PlayerSkin> CACHE = new IdentityHashMap<>();

    private PlayerSkinAdapter() {
    }

    public static synchronized PlayerSkin resolve(SkinDefinition definition) {
        return CACHE.computeIfAbsent(definition, PlayerSkinAdapter::create);
    }

    static synchronized void clear() {
        CACHE.clear();
    }

    private static PlayerSkin create(SkinDefinition definition) {
        Identifier texture = resolveTexture(definition);
        ClientAsset.ResourceTexture body = new ClientAsset.ResourceTexture(
            texture,
            texture
        );
        return PlayerSkin.insecure(
            body,
            null,
            null,
            definition.slim() ? PlayerModelType.SLIM : PlayerModelType.WIDE
        );
    }

    private static Identifier resolveTexture(SkinDefinition definition) {
        Identifier source = definition.texture().res();
        var resource = Minecraft.getInstance().getResourceManager().getResource(source);
        if (resource.isEmpty()) {
            return source;
        }
        try (InputStream input = resource.get().open(); NativeImage image = NativeImage.read(input)) {
            if (image.getWidth() != 64 || image.getHeight() != 32) {
                return source;
            }
            NativeImage converted = convertLegacySkin(image);
            Identifier generated = Identifier.fromNamespaceAndPath(
                Java_reforged.MODID,
                "generated/skins/" + Integer.toUnsignedString(source.toString().hashCode(), 16)
            );
            Minecraft.getInstance().getTextureManager().register(
                generated,
                new DynamicTexture(generated::toString, converted)
            );
            return generated;
        } catch (IOException | RuntimeException exception) {
            Java_reforged.LOGGER.error("Could not prepare legacy skin {}", source, exception);
            return source;
        }
    }

    private static NativeImage convertLegacySkin(NativeImage source) {
        NativeImage image = new NativeImage(64, 64, true);
        image.copyFrom(source);
        image.fillRect(0, 32, 64, 32, 0);
        image.copyRect(4, 16, 16, 32, 4, 4, true, false);
        image.copyRect(8, 16, 16, 32, 4, 4, true, false);
        image.copyRect(0, 20, 24, 32, 4, 12, true, false);
        image.copyRect(4, 20, 16, 32, 4, 12, true, false);
        image.copyRect(8, 20, 8, 32, 4, 12, true, false);
        image.copyRect(12, 20, 16, 32, 4, 12, true, false);
        image.copyRect(44, 16, -8, 32, 4, 4, true, false);
        image.copyRect(48, 16, -8, 32, 4, 4, true, false);
        image.copyRect(40, 20, 0, 32, 4, 12, true, false);
        image.copyRect(44, 20, -8, 32, 4, 12, true, false);
        image.copyRect(48, 20, -16, 32, 4, 12, true, false);
        image.copyRect(52, 20, -8, 32, 4, 12, true, false);
        setNoAlpha(image, 0, 0, 32, 16);
        applyLegacyTransparency(image, 32, 0, 64, 32);
        setNoAlpha(image, 0, 16, 64, 32);
        setNoAlpha(image, 16, 48, 48, 64);
        return image;
    }

    private static void applyLegacyTransparency(
        NativeImage image,
        int x0,
        int y0,
        int x1,
        int y1
    ) {
        for (int x = x0; x < x1; x++) {
            for (int y = y0; y < y1; y++) {
                if (ARGB.alpha(image.getPixel(x, y)) < 128) {
                    return;
                }
            }
        }
        for (int x = x0; x < x1; x++) {
            for (int y = y0; y < y1; y++) {
                image.setPixel(x, y, image.getPixel(x, y) & 0xFFFFFF);
            }
        }
    }

    private static void setNoAlpha(NativeImage image, int x0, int y0, int x1, int y1) {
        for (int x = x0; x < x1; x++) {
            for (int y = y0; y < y1; y++) {
                image.setPixel(x, y, ARGB.opaque(image.getPixel(x, y)));
            }
        }
    }
}
