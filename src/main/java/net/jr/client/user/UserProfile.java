package net.jr.client.user;

import com.mojang.authlib.GameProfile;
import java.util.Objects;
import java.util.UUID;
import javax.annotation.Nullable;

public record UserProfile(
    UUID id,
    String displayName,
    @Nullable UserIcon icon,
    UserType type,
    UserOptions options,
    String skinId,
    long createdAt,
    long lastUsedAt,
    String internalName
) {
    public UserProfile {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(displayName, "displayName");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(options, "options");
        Objects.requireNonNull(skinId, "skinId");
        Objects.requireNonNull(internalName, "internalName");
        if (displayName.isBlank()) {
            throw new IllegalArgumentException("User display name cannot be blank");
        }
    }

    public UserProfile(
        UUID id, String displayName, @Nullable UserIcon icon, UserType type,
        UserOptions options, String skinId, long createdAt, long lastUsedAt
    ) {
        this(id, displayName, icon, type, options, skinId, createdAt, lastUsedAt, displayName);
    }

    public GameProfile gameProfile() {
        return new GameProfile(this.id, this.internalName);
    }

    public UserProfile usedAt(long timestamp) {
        return new UserProfile(
            this.id,
            this.displayName,
            this.icon,
            this.type,
            this.options,
            this.skinId,
            this.createdAt,
            timestamp,
            this.internalName
        );
    }

    public UserProfile withSkinId(String skinId) {
        return new UserProfile(
            this.id,
            this.displayName,
            this.icon,
            this.type,
            this.options,
            skinId,
            this.createdAt,
            this.lastUsedAt,
            this.internalName
        );
    }
}
