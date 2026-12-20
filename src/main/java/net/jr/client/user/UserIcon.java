package net.jr.client.user;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;
import javax.annotation.Nullable;
import net.jr.api.client.resource.Asset;
import net.minecraft.client.Minecraft;

public record UserIcon(String fileName) {
    static final String DIRECTORY = "usser_icons";

    static @Nullable UserIcon parse(String fileName) {
        if (!fileName.toLowerCase(Locale.ROOT).endsWith(".png")
                || fileName.contains("/") || fileName.contains("\\") || fileName.contains(":")) {
            return null;
        }
        try {
            Path.of(fileName);
            return new UserIcon(fileName);
        } catch (InvalidPathException exception) {
            return null;
        }
    }

    public @Nullable Asset load() {
        Path file = Minecraft.getInstance().gameDirectory.toPath().resolve(DIRECTORY).resolve(this.fileName);
        if (!Files.isRegularFile(file)) {
            return null;
        }
        String key = file.toAbsolutePath().normalize().toString();
        UUID resourceId = UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
        return Asset.fromStream(key, DIRECTORY + "/" + resourceId, () -> {
            try {
                return Files.newInputStream(file);
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        });
    }
}
