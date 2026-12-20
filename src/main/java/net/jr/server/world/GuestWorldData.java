package net.jr.server.world;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import net.jr.client.runtime.player.SecondaryProfile;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;

public final class GuestWorldData {
    private static final Logger LOGGER = LogUtils.getLogger();

    private GuestWorldData() {
    }

    public static void migrate(MinecraftServer server, GameProfile profile) {
        int number = SecondaryProfile.guestNumber(profile);
        GameProfile host = server.getSingleplayerProfile();
        if (number < 0 || host == null) {
            return;
        }

        // Older guests used the vanilla offline UUID of the host name followed by the guest number.
        String hostName = host.name();
        String oldName = hostName.substring(0, Math.min(hostName.length(), 15)) + number;
        UUID oldId = UUIDUtil.createOfflinePlayerUUID(oldName);
        UUID id = profile.id();

        Path playerData = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        if (Files.notExists(playerData.resolve(id + ".dat"))) {
            copyGuestFile(playerData, oldId, id, ".dat_old");
            copyGuestFile(playerData, oldId, id, ".dat");
        }
        copyGuestFile(server.getWorldPath(LevelResource.PLAYER_STATS_DIR), oldId, id, ".json");
        copyGuestFile(server.getWorldPath(LevelResource.PLAYER_ADVANCEMENTS_DIR), oldId, id, ".json");
    }

    private static void copyGuestFile(Path directory, UUID oldId, UUID id, String extension) {
        Path source = directory.resolve(oldId + extension);
        Path destination = directory.resolve(id + extension);
        if (!Files.isRegularFile(source) || Files.exists(destination)) {
            return;
        }

        try {
            Path pending = Files.createTempFile(directory, "guest-", ".tmp");
            try {
                Files.copy(source, pending, StandardCopyOption.REPLACE_EXISTING);
                Files.move(pending, destination);
            } finally {
                Files.deleteIfExists(pending);
            }
        } catch (FileAlreadyExistsException ignored) {
            // A save under the persistent profile takes precedence over the old file.
        } catch (IOException error) {
            LOGGER.warn("Could not migrate guest world data from {} to {}", source, destination, error);
        }
    }
}
