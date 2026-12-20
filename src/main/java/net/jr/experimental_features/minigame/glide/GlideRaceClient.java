package net.jr.experimental_features.minigame.glide;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.jr.Java_reforged;
import net.jr.api.client.local.Client;
import net.jr.client.runtime.client.ReadinessPolicy;
import net.jr.experimental_features.minigame.game.client.GameModeMusicController;
import net.jr.experimental_features.pre_join.PreJoinWorldEntry;
import net.jr.experimental_features.pre_join.PreJoinWorldLoad;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = Java_reforged.MODID, value = Dist.CLIENT)
public final class GlideRaceClient {
    private static final Map<UUID, ViewState> PLAYERS = new HashMap<>();
    private static @Nullable GlideRaceNetwork.Layout layout;
    private static @Nullable GlideMapData map;
    private static List<GlideBoosterRenderer.Preview> previews = List.of();
    private static @Nullable String pendingWorld;

    private GlideRaceClient() {}

    @SubscribeEvent
    public static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(GlideRaceNetwork.Layout.TYPE, (received, context) -> context.enqueueWork(() -> {
            if (!received.equals(layout)) {
                try {
                    map = GlideMapData.fromJson(received.json());
                    previews = map.boosters().stream().map(GlideBoosterRenderer::createPreview).toList();
                    layout = received;
                } catch (IllegalArgumentException exception) {
                    Java_reforged.LOGGER.warn("Invalid Glide layout received", exception);
                }
            }
        }));
        event.register(GlideRaceNetwork.State.TYPE, (received, context) -> context.enqueueWork(() -> {
            UUID player = context.player().getUUID();
            if (received.phase() == GlideRace.Phase.INACTIVE) {
                PLAYERS.remove(player);
            } else {
                PLAYERS.put(player, new ViewState(received, Util.getMillis()));
            }
            syncMusic();
        }));
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        if (event.getPlayer() != null) {
            PLAYERS.remove(event.getPlayer().getUUID());
        }
        syncMusic();
    }

    @SubscribeEvent
    public static void holdLocalPlayer(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof LocalPlayer player) {
            var view = state(player);
            var localMap = map(player.level());
            if (view != null && localMap != null && view.snapshot().phase().holding()) {
                player.setPos(localMap.start().position());
                player.setOnGround(false);
                player.setDeltaMovement(Vec3.ZERO);
            }
        }
    }

    public static boolean active() {
        return !PLAYERS.isEmpty();
    }

    public static boolean activeFor(@Nullable LocalPlayer player) {
        return state(player) != null;
    }

    public static boolean resultsShowingFor(@Nullable LocalPlayer player) {
        ViewState view = state(player);
        return view != null && (view.snapshot().phase() == GlideRace.Phase.WINNER_ANOUNCEMENT
            || view.snapshot().phase() == GlideRace.Phase.FINISH);
    }

    static @Nullable ViewState state(@Nullable LocalPlayer player) {
        return player == null ? null : PLAYERS.get(player.getUUID());
    }

    static @Nullable GlideMapData map(Level level) {
        return layout != null && layout.dimension().equals(level.dimension().identifier()) ? map : null;
    }

    static List<GlideBoosterRenderer.Preview> previews() { return previews; }

    public static boolean startFromEditor() {
        var server = Minecraft.getInstance().getSingleplayerServer();
        var player = Client.get(0).player();
        if (server == null || player == null) {
            return false;
        }
        GlideMapData current = GlideEditor.localMap(player);
        if (current == null) {
            return false;
        }
        UUID playerId = player.getUUID();
        server.execute(() -> {
            var requester = server.getPlayerList().getPlayer(playerId);
            if (requester != null) {
                GlideRace.start(requester, current);
            }
        });
        return true;
    }

    public static void launchSavedWorld(Screen source, String world) {
        var minecraft = Minecraft.getInstance();
        Runnable open = () -> {
            pendingWorld = world;
            minecraft.createWorldOpenFlows().openWorld(world, () -> {
                pendingWorld = null;
                minecraft.gui.setScreen(source);
            });
        };
        if (!PreJoinWorldEntry.intercept(open)) {
            PreJoinWorldLoad.begin(source, Map.of(), open);
        }
    }

    @SubscribeEvent
    public static void startLoadedRace(ClientTickEvent.Post event) {
        if (pendingWorld == null || PreJoinWorldLoad.isActive() || !ReadinessPolicy.gameplayReady(0)) {
            return;
        }
        var minecraft = Minecraft.getInstance();
        var server = minecraft.getSingleplayerServer();
        var player = Client.get(0).player();
        if (server == null || player == null || !server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize()
            .equals(minecraft.getLevelSource().getLevelPath(pendingWorld).toAbsolutePath().normalize())) {
            return;
        }
        pendingWorld = null;
        UUID playerId = player.getUUID();
        server.execute(() -> {
            var requester = server.getPlayerList().getPlayer(playerId);
            if (requester != null) {
                GlideRace.startFromWorld(requester);
            }
        });
    }

    private static void syncMusic() {
        if (PLAYERS.isEmpty()) {
            if (layout != null) {
                layout = null;
                map = null;
                previews = List.of();
                GameModeMusicController.resetForWorldExit();
            }
            return;
        }
        boolean waiting = PLAYERS.values().stream().allMatch(view -> view.snapshot().phase().holding());
        GameModeMusicController.syncGlideState(waiting);
    }

    record ViewState(GlideRaceNetwork.State snapshot, long receivedAt) {}
}
