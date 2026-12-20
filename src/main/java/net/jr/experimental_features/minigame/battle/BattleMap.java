package net.jr.experimental_features.minigame.battle;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.jr.Java_reforged;
import net.neoforged.fml.ModList;
import net.neoforged.fml.jarcontents.JarContents;

public record BattleMap(String packageId, String displayName) {
    public static final BattleMap COVE = new BattleMap("cove_small", "Cove");

    String templateRoot() {
        return "world_templates/battle/" + this.packageId + "/";
    }

    JarContents archive() {
        return ModList.get().getModFileById(Java_reforged.MODID).getFile().getContents();
    }

    BattleMapPoints readPoints() throws IOException {
        String path = this.templateRoot() + BattleMapPoints.FILE_NAME;
        try (var reader = new InputStreamReader(this.archive().openFile(path), StandardCharsets.UTF_8)) {
            return BattleMapPoints.read(reader, path);
        }
    }
}
