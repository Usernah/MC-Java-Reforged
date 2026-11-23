package net.jr.api.client.skin;

import java.util.Objects;
import net.jr.api.client.resource.Asset;
import net.minecraft.network.chat.Component;

public record SkinDefinition(
    String id,
    Component displayName,
    Asset texture,
    boolean slim
) {
    public SkinDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(displayName, "displayName");
        Objects.requireNonNull(texture, "texture");
    }
}
