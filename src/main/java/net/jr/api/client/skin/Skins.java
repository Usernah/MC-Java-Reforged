package net.jr.api.client.skin;

import java.util.List;
import java.util.Optional;
import net.jr.client.skin.SkinRegistryStore;

public final class Skins {
    private Skins() {
    }

    public static List<SkinDefinition> all() {
        return SkinRegistryStore.all();
    }

    public static Optional<SkinDefinition> find(String id) {
        return SkinRegistryStore.find(id);
    }
}
