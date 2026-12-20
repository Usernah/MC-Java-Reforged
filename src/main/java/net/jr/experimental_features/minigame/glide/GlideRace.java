package net.jr.experimental_features.minigame.glide;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.jr.Java_reforged;
import net.jr.experimental_features.minigame.game.GameModeContext;
import net.jr.experimental_features.minigame.game.GameModeState;
import net.jr.experimental_features.minigame.game.MinigameWorldRules;
import net.jr.experimental_features.minigame.glide.GlideMapData.Start;
import net.jr.registry.ModSounds;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Unit;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = Java_reforged.MODID)
public final class GlideRace {
    private static final int MIN_PLAYERS = GameModeState.GLIDE.minimumPlayers();
    private static final int COLLISION_INTERVAL = 10;
    private static final float HEALTH = 6.0F;
    private static @Nullable Race active;

    private GlideRace() {}

    public static void startFromWorld(ServerPlayer player) {
        var path = player.level().getServer().getWorldPath(LevelResource.ROOT).resolve("glide.json");
        try {
            start(player, GlideMapData.read(path));
        } catch (IOException | IllegalArgumentException exception) {
            player.sendOverlayMessage(Component.literal("No se pudo abrir glide.json: " + exception.getMessage()));
        }
    }

    static void start(ServerPlayer player, GlideMapData map) {
        if (!GameModeContext.isVanilla()) {
            player.sendOverlayMessage(Component.literal("Ya hay un minijuego activo"));
            return;
        }
        try {
            map.validateRace();
            String json = map.toJson();
            if (json.length() > GlideRaceNetwork.MAX_MAP_LENGTH) {
                throw new IllegalArgumentException("El mapa de Glide supera el tamaño permitido");
            }
            Race race = new Race(player.level().getLevel(), map, json);
            MinigameWorldRules.apply(race.server, race.level, GameModeState.GLIDE);
            active = race;
            GameModeContext.setCurrentMode(GameModeState.GLIDE);
        } catch (IllegalArgumentException exception) {
            player.sendOverlayMessage(Component.literal(exception.getMessage()));
        }
    }

    public static void stop(MinecraftServer server) {
        Race race = active;
        if (race == null || race.server != server) {
            return;
        }
        active = null;
        if (GameModeContext.getCurrentMode() == GameModeState.GLIDE) {
            GameModeContext.reset();
        }
        race.restoreWorld();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            race.detach(player, true);
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        Race race = active;
        if (race != null && race.server == event.getServer()) {
            race.tick();
        }
    }

    @SubscribeEvent
    public static void onShutdown(ServerStoppingEvent event) {
        stop(event.getServer());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (active != null && event.getEntity() instanceof ServerPlayer player) {
            active.detach(player, false);
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (active != null && event.getEntity() instanceof ServerPlayer player && player.level() != active.level) {
            active.detach(player, true);
        }
    }

    @SubscribeEvent
    public static void chooseRespawnPosition(PlayerRespawnPositionEvent event) {
        Race race = active;
        if (race == null || event.isFromEndFight() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Racer racer = race.attached(player);
        if (racer != null) {
            Start checkpoint = racer.respawn;
            event.setTeleportTransition(new TeleportTransition(race.level, checkpoint.position(), Vec3.ZERO,
                checkpoint.yaw(), checkpoint.pitch(), TeleportTransition.DO_NOTHING));
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        Race race = active;
        if (race != null && event.getEntity() instanceof ServerPlayer player) {
            Racer racer = race.attached(player);
            if (racer != null) {
                race.prepare(player);
                race.resetFlight(player, racer, racer.respawn, race.phase.flying());
                play(player, ModSounds.MINIGAMES_ELYTRA_RESPAWN.get());
                race.sendState(player, racer);
            }
        }
    }

    @SubscribeEvent
    public static void onDamage(LivingIncomingDamageEvent event) {
        Race race = active;
        if (race != null && !race.phase.flying()
            && event.getEntity() instanceof ServerPlayer player && race.attached(player) != null) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onItemToss(ItemTossEvent event) {
        if (active != null && event.getPlayer() instanceof ServerPlayer player && active.attached(player) != null) {
            player.getInventory().add(event.getEntity().getItem());
            event.setCanceled(true);
        }
    }

    private static void play(ServerPlayer player, SoundEvent sound) {
        player.connection.send(new ClientboundSoundPacket(Holder.direct(sound), SoundSource.PLAYERS,
            player.getX(), player.getY(), player.getZ(), 1.0F, 1.0F, player.getRandom().nextLong()));
    }

    enum Phase {
        INACTIVE(0), WAIT_FOR_PLAYERS(0), COUNTDOWN(100), START(20), RACE(0),
        FINISH_WINDOW(900), WINNER_ANOUNCEMENT(100), FINISH(100);

        final int ticks;

        Phase(int ticks) { this.ticks = ticks; }

        boolean holding() { return this == WAIT_FOR_PLAYERS || this == COUNTDOWN; }
        boolean flying() { return this == START || this == RACE || this == FINISH_WINDOW; }
    }

    private static final class Race {
        private final MinecraftServer server;
        private final ServerLevel level;
        private final GlideMapData map;
        private final GlideRaceNetwork.Layout layout;
        private final Map<String, GlideRing> rings;
        private final Map<String, Integer> remainingRings = new HashMap<>();
        private final Map<UUID, Racer> racers = new LinkedHashMap<>();
        private final GameRules originalRules;
        private final Difficulty difficulty;
        private final boolean difficultyLocked;
        private final long originalClock;
        private final Weather originalWeather;
        private Phase phase = Phase.WAIT_FOR_PLAYERS;
        private int remaining;
        private int elapsed;
        private String winner = "";

        private Race(ServerLevel level, GlideMapData map, String json) {
            this.level = level;
            this.server = level.getServer();
            this.map = map;
            this.layout = new GlideRaceNetwork.Layout(level.dimension().identifier(), json);
            this.rings = map.rings().stream().collect(Collectors.toMap(GlideRing::id, Function.identity()));
            this.originalRules = this.server.getGameRules().copy(level.enabledFeatures());
            this.difficulty = this.server.getWorldData().getDifficulty();
            this.difficultyLocked = this.server.getWorldData().isDifficultyLocked();
            this.originalClock = level.dimensionType().defaultClock()
                .map(clock -> this.server.clockManager().getTotalTicks(clock)).orElse(0L);
            var weather = this.server.getWeatherData();
            this.originalWeather = new Weather(weather.getClearWeatherTime(), weather.getRainTime(),
                weather.getThunderTime(), weather.isRaining(), weather.isThundering());
        }

        private void restoreWorld() {
            this.server.getGameRules().setAll(this.originalRules, this.server);
            this.server.setDifficulty(this.difficulty, true);
            this.server.setDifficultyLocked(this.difficultyLocked);
            this.level.dimensionType().defaultClock()
                .ifPresent(clock -> this.server.clockManager().setTotalTicks(clock, this.originalClock));
            this.server.setWeatherParameters(this.originalWeather.clear(), this.originalWeather.rain(),
                this.originalWeather.raining(), this.originalWeather.thundering());
            this.server.getWeatherData().setThunderTime(this.originalWeather.thunder());
        }

        private void tick() {
            List<ServerPlayer> present = new ArrayList<>();
            for (ServerPlayer player : this.level.players()) {
                if (!player.connection.hasChannel(GlideRaceNetwork.State.TYPE)
                    || !player.connection.hasChannel(GlideRaceNetwork.Layout.TYPE)) {
                    continue;
                }
                Racer racer = this.racers.get(player.getUUID());
                if (racer == null && this.phase.holding()) {
                    racer = new Racer(this.map.start(), this.map.course().starts());
                    this.racers.put(player.getUUID(), racer);
                }
                if (racer != null) {
                    present.add(player);
                    if (racer.original == null) {
                        this.attach(player, racer);
                    }
                }
            }
            Phase current = this.phase;
            if (!current.holding() && present.isEmpty()) {
                stop(this.server);
                return;
            }
            if (current.holding()) {
                if (present.size() >= MIN_PLAYERS && current == Phase.WAIT_FOR_PLAYERS) {
                    this.enter(Phase.COUNTDOWN, present);
                } else if (present.size() < MIN_PLAYERS && current == Phase.COUNTDOWN) {
                    this.enter(Phase.WAIT_FOR_PLAYERS, present);
                }
            } else if (current.flying()) {
                this.elapsed++;
            }

            for (ServerPlayer player : present) {
                Racer racer = this.racers.get(player.getUUID());
                this.tickPlayer(player, racer);
                if (this.server.getTickCount() % 5 == 0) {
                    this.sendState(player, racer);
                }
            }

            if (current != this.phase) {
                return;
            }
            if (current == Phase.FINISH_WINDOW && present.stream().allMatch(player -> this.racers.get(player.getUUID()).finished)) {
                this.enter(Phase.WINNER_ANOUNCEMENT, present);
            } else if (this.remaining > 0 && --this.remaining == 0) {
                switch (current) {
                    case COUNTDOWN -> this.enter(Phase.START, present);
                    case START -> this.enter(Phase.RACE, present);
                    case FINISH_WINDOW -> this.enter(Phase.WINNER_ANOUNCEMENT, present);
                    case WINNER_ANOUNCEMENT -> this.enter(Phase.FINISH, present);
                    case FINISH -> stop(this.server);
                    default -> {}
                }
            }
        }

        private void tickPlayer(ServerPlayer player, Racer racer) {
            if (!player.isAlive()) {
                return;
            }
            if (this.phase.holding()) {
                player.setPos(this.map.start().position());
                player.setOnGround(false);
                player.setDeltaMovement(Vec3.ZERO);
                if (!player.isFallFlying()) {
                    player.startFallFlying();
                }
                return;
            }
            if (!this.phase.flying() || racer.finished) {
                return;
            }
            if (!player.isFallFlying()) {
                player.startFallFlying();
            }
            Vec3 center = player.getBoundingBox().getCenter();
            if (racer.previous != null) {
                this.cross(player, racer, racer.previous, center);
            }
            racer.previous = center;
            if (!racer.finished && (player.horizontalCollision || player.verticalCollision || player.onGround())) {
                if (++racer.collisionTicks >= COLLISION_INTERVAL) {
                    racer.collisionTicks = 0;
                    player.hurtServer(this.level, player.damageSources().flyIntoWall(), 2.0F);
                }
            } else {
                racer.collisionTicks = 0;
            }
        }

        private void cross(ServerPlayer player, Racer racer, Vec3 from, Vec3 to) {
            while (!racer.targets.isEmpty()) {
                GlideRing crossed = null;
                Vec3 crossing = null;
                for (String id : racer.targets) {
                    GlideRing ring = this.rings.get(id);
                    Vec3 hit = ring.hit(from, to, true);
                    if (hit != null && (crossing == null || from.distanceToSqr(hit) < from.distanceToSqr(crossing))) {
                        crossed = ring;
                        crossing = hit;
                    }
                }
                if (crossed == null) {
                    break;
                }
                from = crossing;
                racer.validated.add(crossed.id());
                racer.targets = this.map.course().next(crossed.id());
                var orientation = crossed.orientation();
                double depthOffset = crossed.type().depth() + 0.25;
                racer.respawn = new Start(crossed.position().add(orientation.normal().scale(depthOffset)),
                    orientation.yawStep() * 45.0F, -orientation.elevationStep() * 45.0F);
                racer.total = racer.validated.size() + this.longestPath(racer.targets);
                play(player, ModSounds.MINIGAMES_ELYTRA_CHECKPOINT.get());
                this.sendState(player, racer);
            }
            if (racer.targets.isEmpty() && !racer.validated.isEmpty()) {
                var finish = this.map.finish().orElseThrow().hitbox();
                if (finish.contains(from) || finish.contains(to) || finish.clip(from, to).isPresent()) {
                    racer.finished = true;
                    racer.finishTime = this.elapsed;
                    if (this.winner.isEmpty()) {
                        this.winner = player.getGameProfile().name();
                        this.enter(Phase.FINISH_WINDOW, this.level.players());
                    }
                    this.sendState(player, racer);
                }
            }
        }

        private int longestPath(List<String> targets) {
            int maximum = 0;
            for (String id : targets) {
                Integer length = this.remainingRings.get(id);
                if (length == null) {
                    length = 1 + this.longestPath(this.map.course().next(id));
                    this.remainingRings.put(id, length);
                }
                maximum = Math.max(maximum, length);
            }
            return maximum;
        }

        private void enter(Phase phase, List<ServerPlayer> players) {
            this.phase = phase;
            this.remaining = phase.ticks;
            for (ServerPlayer player : players) {
                Racer racer = this.attached(player);
                if (racer == null) {
                    continue;
                }
                if (phase == Phase.START) {
                    player.setNoGravity(false);
                    player.setOnGround(false);
                    player.setDeltaMovement(Vec3.ZERO);
                    player.hurtMarked = true;
                    player.startFallFlying();
                    racer.previous = player.getBoundingBox().getCenter();
                    play(player, ModSounds.MINIGAMES_ELYTRA_START.get());
                }
                this.sendState(player, racer);
            }
        }

        private void attach(ServerPlayer player, Racer racer) {
            var health = player.getAttribute(Attributes.MAX_HEALTH);
            racer.original = new Original(health.getBaseValue(), player.getHealth(),
                player.getItemBySlot(EquipmentSlot.CHEST).copy(), player.isNoGravity(),
                player.gameMode.getGameModeForPlayer(), player.position(), player.getDeltaMovement(), player.isFallFlying(),
                player.getYRot(), player.getXRot(),
                player.getFoodData().getFoodLevel(), player.getFoodData().getSaturationLevel());
            racer.total = racer.validated.size() + this.longestPath(racer.targets);
            this.prepare(player);
            this.place(player, racer, racer.respawn, this.phase.flying());
            PacketDistributor.sendToPlayer(player, this.layout);
            this.sendState(player, racer);
        }

        private void prepare(ServerPlayer player) {
            player.setGameMode(GameType.ADVENTURE);
            ItemStack elytra = new ItemStack(Items.ELYTRA);
            elytra.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
            elytra.enchant(player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.BINDING_CURSE), 1);
            player.setItemSlot(EquipmentSlot.CHEST, elytra);
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
            player.setHealth(HEALTH);
            player.getFoodData().setFoodLevel(20);
        }

        private void place(ServerPlayer player, Racer racer, Start start, boolean fly) {
            Vec3 position = start.position();
            player.teleportTo(this.level, position.x, position.y, position.z, Set.of(), start.yaw(), start.pitch(), false);
            this.resetFlight(player, racer, start, fly);
        }

        private void resetFlight(ServerPlayer player, Racer racer, Start start, boolean fly) {
            player.setNoGravity(!fly);
            player.setOnGround(false);
            player.setDeltaMovement(fly ? Vec3.directionFromRotation(start.pitch(), start.yaw()).scale(0.7) : Vec3.ZERO);
            player.hurtMarked = true;
            player.resetFallDistance();
            player.startFallFlying();
            racer.previous = null;
            racer.collisionTicks = 0;
        }

        private @Nullable Racer attached(ServerPlayer player) {
            Racer racer = this.racers.get(player.getUUID());
            return racer != null && racer.original != null ? racer : null;
        }

        private void detach(ServerPlayer player, boolean notify) {
            Racer racer = this.attached(player);
            if (racer == null) {
                return;
            }
            Original original = racer.original;
            racer.original = null;
            player.setGameMode(original.gameMode());
            player.setNoGravity(original.noGravity());
            player.stopFallFlying();
            player.setItemSlot(EquipmentSlot.CHEST, original.chest());
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(original.maxHealth());
            player.getFoodData().setFoodLevel(original.food());
            player.getFoodData().setSaturation(original.saturation());
            if (player.isAlive()) {
                player.setHealth(original.health());
                if (notify && player.level() == this.level) {
                    Vec3 position = original.position();
                    player.teleportTo(this.level, position.x, position.y, position.z, Set.of(), original.yaw(), original.pitch(), false);
                    player.setDeltaMovement(original.motion());
                    if (original.flying()) {
                        player.startFallFlying();
                    }
                    player.resetFallDistance();
                }
            }
            if (notify && player.connection.hasChannel(GlideRaceNetwork.State.TYPE)) {
                PacketDistributor.sendToPlayer(player,
                    new GlideRaceNetwork.State(Phase.INACTIVE, 0, 0, 0, -1, "", List.of(), List.of()));
            }
        }

        private void sendState(ServerPlayer player, Racer racer) {
            PacketDistributor.sendToPlayer(player, new GlideRaceNetwork.State(this.phase, this.remaining, this.elapsed,
                racer.total, racer.finishTime, this.winner, racer.targets, List.copyOf(racer.validated)));
        }
    }

    private static final class Racer {
        private final Set<String> validated = new LinkedHashSet<>();
        private List<String> targets;
        private Start respawn;
        private @Nullable Original original;
        private @Nullable Vec3 previous;
        private int collisionTicks;
        private int total;
        private int finishTime = -1;
        private boolean finished;

        private Racer(Start start, List<String> targets) {
            this.respawn = start;
            this.targets = targets;
        }
    }

    private record Original(double maxHealth, float health, ItemStack chest, boolean noGravity,
                            GameType gameMode, Vec3 position, Vec3 motion, boolean flying, float yaw, float pitch,
                            int food, float saturation) {}

    private record Weather(int clear, int rain, int thunder, boolean raining, boolean thundering) {}
}
