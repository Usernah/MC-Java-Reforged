package net.jr.experimental_features.minigame.battle;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.jr.Java_reforged;
import net.jr.client.runtime.ClientRuntime;
import net.jr.client.runtime.client.ReadinessPolicy;
import net.jr.client.runtime.world.AsyncWorldLoad;
import net.jr.client.runtime.world.WorldLoadProgress;
import net.jr.experimental_features.minigame.MinigameKeyHandler;
import net.jr.experimental_features.pre_join.PreJoinWorldEntry;
import net.jr.experimental_features.pre_join.PreJoinWorldLoad;
import net.jr.screens.MessageScreen;
import net.jr.screens.TransitionScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.DirectoryLock;
import net.minecraft.util.Util;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.jarcontents.JarResource;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = Java_reforged.MODID, value = Dist.CLIENT)
public final class BattleWorldLaunch {
    private static final String WORLD_ID = "temp_bt";
    private static final String OWNER_FILE = ".jr-battle-template";
    private static final String OWNER_VALUE = "java_reforged:battle";
    private static BattleWorldLaunch pending;
    private static BattleWorldLaunch playing;
    private static CompletableFuture<Void> cleanup = CompletableFuture.completedFuture(null);

    private final Screen source;
    private final BattleMap map;
    private final Path destination;
    private final WorldLoadProgress worldProgress = new WorldLoadProgress();
    private final TransitionScreen screen;
    private volatile float extractionProgress;
    private float shownProgress;
    private boolean finished;
    private boolean returningToLobby;
    private IntegratedServer server;
    private boolean installed;

    private BattleWorldLaunch(Minecraft minecraft, Screen source, BattleMap map) {
        this.source = source;
        this.map = map;
        this.destination = minecraft.getLevelSource().getLevelPath(WORLD_ID).toAbsolutePath().normalize();
        this.screen = new TransitionScreen(Component.literal(map.displayName()), this.worldProgress, this::progress);
    }

    private double progress() {
        if (this.finished) {
            return 1.0;
        }
        float progress = 0.30F * this.extractionProgress;
        if (this.worldProgress.type() == WorldLoadProgress.Type.TRACKER) {
            progress += 0.30F + 0.39F * this.worldProgress.visualProgress();
        } else {
            progress += 0.30F * this.worldProgress.visualProgress();
        }
        this.shownProgress = Math.max(this.shownProgress, progress);
        return this.shownProgress;
    }

    public static void launchFromMenu(Screen source) {
        if (pending != null || playing != null) {
            return;
        }
        Runnable launch = () -> new BattleWorldLaunch(Minecraft.getInstance(), source, BattleMap.COVE).start();
        if (!PreJoinWorldEntry.intercept(launch)) {
            PreJoinWorldLoad.begin(source, Map.of(), launch);
        }
    }

    private void start() {
        Minecraft minecraft = Minecraft.getInstance();
        pending = this;
        minecraft.gui.setScreen(this.screen);
        cleanup.thenRunAsync(this::extract, Util.ioPool()).whenCompleteAsync((ignored, failure) -> {
            if (failure != null) {
                this.fail(minecraft, AsyncWorldLoad.unwrap(failure));
                return;
            }
            this.installed = true;
            try {
                minecraft.createWorldOpenFlows().openWorld(WORLD_ID, () -> this.cancel(minecraft));
                if (pending == this && minecraft.gui.screen() == null && minecraft.getSingleplayerServer() == null) {
                    this.fail(minecraft, new IOException("Minecraft could not open " + this.destination));
                }
            } catch (RuntimeException failureOpening) {
                this.fail(minecraft, failureOpening);
            }
        }, minecraft);
    }

    private void extract() {
        Path staging = null;
        try {
            String template = this.map.templateRoot();
            this.map.readPoints();
            Map<String, JarResource> files = new LinkedHashMap<>();
            this.map.archive().visitContent(template,
                    (path, resource) -> files.put(path.substring(template.length()), resource.retain()));
            if (!files.containsKey("level.dat")) {
                throw new IOException("Missing level.dat in Battle template " + template);
            }
            Path saves = this.destination.getParent();
            Files.createDirectories(saves);
            staging = Files.createTempDirectory(saves, ".jr-battle-");
            Files.writeString(staging.resolve(OWNER_FILE), OWNER_VALUE);
            int copied = 0;
            for (var file : files.entrySet()) {
                Path copy = staging.resolve(file.getKey()).normalize();
                if (!copy.startsWith(staging) || copy.equals(staging)) {
                    throw new IOException("Invalid path in Battle template: " + file.getKey());
                }
                Files.createDirectories(copy.getParent());
                try (var input = file.getValue().open()) {
                    Files.copy(input, copy);
                }
                this.extractionProgress = ++copied / (float)files.size();
            }
            deleteOwnedWorld(this.destination);
            Files.move(staging, this.destination);
        } catch (IOException | RuntimeException failure) {
            if (staging != null) {
                try {
                    deleteTree(staging);
                } catch (IOException cleanupFailure) {
                    failure.addSuppressed(cleanupFailure);
                }
            }
            if (failure instanceof IOException ioFailure) {
                throw new UncheckedIOException(ioFailure);
            }
            throw (RuntimeException) failure;
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (playing != null && playing.server.isShutdown()) {
            playing.scheduleCleanup();
            playing = null;
        }
        if (playing != null && playing.returningToLobby && minecraft.getSingleplayerServer() == playing.server) {
            playing.returningToLobby = false;
            ClientRuntime.INSTANCE.slots().primary().runForSlot(() -> returnToLobby(minecraft));
            return;
        }
        BattleWorldLaunch launch = pending;
        if (launch == null || !launch.installed) {
            return;
        }
        IntegratedServer server = minecraft.getSingleplayerServer();
        if (server == null) {
            if (launch.server != null && launch.server.isShutdown()) {
                launch.cancel(minecraft);
            }
            return;
        }
        if (!server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(launch.destination)) {
            return;
        }
        launch.server = server;
        if (PreJoinWorldLoad.isActive() || !ReadinessPolicy.gameplayReady(0)
                || !MinigameKeyHandler.sendBattleControl(false)) {
            return;
        }
        launch.finished = true;
        pending = null;
        playing = launch;
    }

    public static void onRoundFinished() {
        if (playing != null) {
            playing.returningToLobby = true;
        }
    }

    private static void returnToLobby(Minecraft minecraft) {
        Component title = Component.translatableWithFallback(
                "minigame.java_reforged.battle.returning_to_lobby", "Volviendo al lobby"
        );
        if (minecraft.level != null) {
            minecraft.level.disconnect(title);
        }
        minecraft.disconnect(new MessageScreen(title), false);
        minecraft.gui.setScreen(new TitleScreen());
    }

    private void fail(Minecraft minecraft, Throwable failure) {
        Java_reforged.LOGGER.error("Could not open Battle map {}", this.map.packageId(), failure);
        this.abandon();
        minecraft.gui.setScreen(new AlertScreen(
                () -> minecraft.gui.setScreen(this.source),
                this.screen.getTitle(),
                Component.literal(failure.getMessage() == null ? failure.toString() : failure.getMessage())
        ));
    }

    private void cancel(Minecraft minecraft) {
        this.abandon();
        minecraft.gui.setScreen(this.source);
    }

    private void abandon() {
        pending = null;
        PreJoinWorldLoad.reset();
        if (this.installed && (this.server == null || this.server.isShutdown())) {
            this.scheduleCleanup();
        }
    }

    private void scheduleCleanup() {
        cleanup = CompletableFuture.runAsync(() -> {
            try {
                deleteOwnedWorld(this.destination);
            } catch (IOException failure) {
                Java_reforged.LOGGER.warn("Could not remove temporary Battle world {}", this.destination, failure);
            }
        }, Util.ioPool());
    }

    private static void deleteOwnedWorld(Path path) throws IOException {
        if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        Path marker = path.resolve(OWNER_FILE);
        if (!Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)
                || !Files.isRegularFile(marker, LinkOption.NOFOLLOW_LINKS)
                || !Files.readString(marker).equals(OWNER_VALUE)
                || DirectoryLock.isLocked(path)) {
            throw new IOException("The world folder " + path + " already exists and is not an available Battle copy");
        }
        deleteTree(path);
    }

    private static void deleteTree(Path path) throws IOException {
        try (var paths = Files.walk(path)) {
            for (Path entry : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(entry);
            }
        }
    }
}
