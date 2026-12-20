package net.jr.experimental_features.minigame.glide;

import static net.minecraft.commands.Commands.literal;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import net.jr.Java_reforged;
import net.jr.api.client.local.Client;
import net.jr.experimental_features.minigame.glide.GlideBoosterRenderer.Preview;
import net.jr.experimental_features.minigame.glide.GlideMapData.Booster;
import net.jr.experimental_features.minigame.glide.GlideMapData.BoosterForce;
import net.jr.experimental_features.minigame.glide.GlideMapData.BoosterType;
import net.jr.experimental_features.minigame.glide.GlideMapData.Finish;
import net.jr.experimental_features.minigame.glide.GlideMapData.Start;
import net.jr.experimental_features.minigame.glide.GlideRing.Orientation;
import net.jr.experimental_features.minigame.glide.GlideRing.RingType;
import net.jr.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = Java_reforged.MODID, value = Dist.CLIENT)
public final class GlideEditor {
    private static final double PICK_DISTANCE = 48.0;
    private static final double MIN_DIRECTION_DOT = Math.cos(Math.toRadians(45));
    private static final double MAX_BOOST_SPEED = 5.0;
    private static final Map<LocalPlayer, Set<Preview>> RACE_BOOST_SOUNDS = new WeakHashMap<>();
    private static @Nullable Session active;

    private GlideEditor() {}

    @SubscribeEvent
    public static void registerCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(literal("jrglide").executes(context -> open(context.getSource())));
    }

    private static int open(CommandSourceStack source) {
        LocalPlayer player = Client.get(0).player();
        if (source.getEntity() != player || !openForPrimary()) {
            source.sendFailure(Component.literal("Abre el editor como J1 en un mundo local."));
            return 0;
        }
        return 1;
    }

    public static boolean openForPrimary() {
        var minecraft = Minecraft.getInstance();
        LocalPlayer player = Client.get(0).player();
        if (player == null || minecraft.getSingleplayerServer() == null || GlideRaceClient.active()) {
            return false;
        }
        if (active == null || active.connection != player.connection.getConnection()) {
            active = new Session(player);
        } else if (sessionFor(player.level()) == null) {
            return false;
        }

        active.pick = null;
        active.editingCourse = false;
        minecraft.gui.setScreen(new GlideEditorScreen(active));
        return true;
    }

    static @Nullable GlideMapData localMap(LocalPlayer player) {
        Session session = sessionFor(player.level());
        if (session == null || session.connection != player.connection.getConnection()) {
            return null;
        }
        session.editingCourse = false;
        session.pick = null;
        return session.map;
    }

    static @Nullable Session sessionFor(Level level) {
        Session session = active;
        return session != null && level.dimension().equals(session.dimension) ? session : null;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        if (active != null && active.connection == event.getConnection()) {
            active = null;
        }
    }

    @SubscribeEvent
    public static void onWorldClick(InputEvent.InteractionKeyMappingTriggered event) {
        Session session = active;
        if (session == null || GlideRaceClient.active()
            || !(session.editingCourse ? event.isUseItem() : session.pick != null && event.isAttack())) {
            return;
        }
        var client = Client.currentOrNull();
        var minecraft = Minecraft.getInstance();
        LocalPlayer player = Client.get(0).player();
        if ((client != null && client.slotId() != 0) || minecraft.gui.screen() != null
            || player == null || sessionFor(player.level()) != session) {
            return;
        }

        event.setCanceled(true);
        event.setSwingHand(false);
        HitResult hit = player.pick(PICK_DISTANCE, 1.0F, false);
        if (session.editingCourse) {
            if (event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND) {
                String message = session.editCourse(player.getEyePosition(), hit.getLocation(), player.isShiftKeyDown());
                minecraft.gui.hud.setOverlayMessage(Component.literal(message), false);
            }
            return;
        }
        Pick action = session.pick;
        session.pick = null;
        String message = action == Pick.FINISH ? session.placeFinish(hit, player)
            : session.tab() == Tab.RINGS ? pickRing(session, action, player, hit) : switch (action) {
            case SELECT -> session.selectAt(player.getEyePosition(), hit.getLocation())
                ? "Booster seleccionado" : "No hay un booster bajo la mira";
            case ADD -> {
                session.add(new Booster(boosterPosition(player, hit), BoosterType.MEDIUM, BoosterForce.MEDIUM, player.getDirection()));
                yield "Booster colocado";
            }
            case MOVE -> {
                Booster selected = session.selected();
                if (selected != null) {
                    session.updateSelected(boosterPosition(player, hit), selected.direction());
                }
                yield "Posición actualizada";
            }
            case FINISH -> throw new IllegalStateException();
        };
        minecraft.execute(() -> {
            if (active == session && minecraft.gui.screen() == null) {
                minecraft.gui.setScreen(new GlideEditorScreen(session, message));
            }
        });
    }

    private static BlockPos boosterPosition(LocalPlayer player, HitResult hit) {
        Vec3 center = hit.getType() == HitResult.Type.BLOCK
            ? hit.getLocation().add(0, BoosterType.MEDIUM.height() * 0.5, 0)
            : player.getEyePosition().add(player.getLookAngle().scale(8));
        return BlockPos.containing(center);
    }

    private static String pickRing(Session session, Pick action, LocalPlayer player, HitResult hit) {
        Vec3 eye = player.getEyePosition();
        Vec3 target = hit.getLocation();
        Vec3 position = hit.getType() == HitResult.Type.BLOCK ? target : eye.add(player.getLookAngle().scale(8));
        return switch (action) {
            case SELECT -> session.selectRingAt(eye, target) ? "Anillo seleccionado" : "No hay un anillo bajo la mira";
            case ADD -> {
                session.addRing(new GlideRing(position, RingType.MEDIUM, Orientation.fromLook(player.getYRot(), player.getXRot())));
                yield "Anillo colocado";
            }
            case MOVE -> {
                GlideRing selected = session.selectedRing();
                if (selected != null) {
                    session.updateSelectedRing(position, selected.orientation());
                }
                yield "Posición actualizada";
            }
            case FINISH -> throw new IllegalStateException();
        };
    }

    @SubscribeEvent
    public static void accelerate(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) {
            return;
        }
        Session session = sessionFor(player.level());
        var race = GlideRaceClient.state(player);
        if (race != null && (!race.snapshot().phase().flying() || race.snapshot().finishTime() >= 0
            || GlideRaceClient.map(player.level()) == null)) {
            RACE_BOOST_SOUNDS.remove(player);
            return;
        }
        if (race == null && session == null) {
            return;
        }
        var sounds = race == null ? session.playedBoostSounds : RACE_BOOST_SOUNDS;
        var boosters = race == null ? session.previews : GlideRaceClient.previews();
        if (!player.isFallFlying()) {
            sounds.remove(player);
            return;
        }

        AABB playerBounds = player.getBoundingBox();
        var playedBoostSounds = sounds.get(player);
        if (playedBoostSounds != null) {
            playedBoostSounds.removeIf(preview -> !preview.hitbox().intersects(playerBounds));
        }
        Vec3 velocity = player.getDeltaMovement();
        double horizontalSpeed = velocity.horizontalDistance();
        double speed = velocity.length();
        if (horizontalSpeed < 1.0E-4 || speed >= MAX_BOOST_SPEED) {
            return;
        }
        for (Preview preview : boosters) {
            if (!preview.hitbox().intersects(playerBounds)) {
                continue;
            }
            Vec3 heading = preview.booster().heading();
            if (velocity.dot(heading) / horizontalSpeed < MIN_DIRECTION_DOT - 1.0E-6) {
                continue;
            }

            Vec3 direction = player.getLookAngle().lerp(heading, 0.5).normalize();
            double acceleration = Math.min(preview.booster().force().acceleration(), MAX_BOOST_SPEED - speed);
            player.setDeltaMovement(velocity.add(direction.scale(acceleration)));
            if (sounds.computeIfAbsent(player, ignored -> new HashSet<>()).add(preview)) {
                player.playSound(ModSounds.MINIGAMES_ELYTRA_BOOST.get(), 1.0F, 1.0F);
            }
            return;
        }
    }

    enum Pick {
        ADD, SELECT, MOVE, FINISH
    }

    enum Tab {
        BOOSTERS, RINGS, COURSE
    }

    static final class Session {
        private final Connection connection;
        private final ResourceKey<Level> dimension;
        private @Nullable Path file;
        private @Nullable GlideMapData map;
        private List<Preview> previews = List.of();
        private final Map<LocalPlayer, Set<Preview>> playedBoostSounds = new WeakHashMap<>();
        private int selected = -1;
        private int ringSelected = -1;
        private Tab tab = Tab.BOOSTERS;
        private boolean dirty;
        private boolean createOnSave;
        private @Nullable Pick pick;
        private double finishSize = Finish.DEFAULT_SIZE;
        private boolean editingCourse;
        private @Nullable String courseOrigin;
        private Map<String, String> courseLabels = Map.of();

        private Session(LocalPlayer player) {
            this.connection = player.connection.getConnection();
            this.dimension = player.level().dimension();
        }

        @Nullable Path file() { return this.file; }
        @Nullable GlideMapData map() { return this.map; }
        boolean dirty() { return this.dirty; }
        int selectedIndex() { return this.selected; }
        int selectedRingIndex() { return this.ringSelected; }
        Tab tab() { return this.tab; }
        void setTab(Tab tab) { this.tab = tab; }
        List<Preview> previews() { return this.previews; }
        Map<String, String> courseLabels() { return this.courseLabels; }
        @Nullable String courseOrigin() { return this.courseOrigin; }

        void openFile(Path path) throws IOException {
            this.setDocument(path, GlideMapData.read(path), false);
        }

        void newFile(Path path, LocalPlayer player) throws IOException {
            if (Files.exists(path)) {
                throw new IOException("El archivo ya existe. Ábrelo con «Abrir JSON».");
            }
            this.setDocument(path, new GlideMapData(captureStart(player), List.of(), List.of()), true);
        }

        private void setDocument(Path path, GlideMapData data, boolean unsaved) {
            List<Preview> geometry = data.boosters().stream().map(GlideBoosterRenderer::createPreview).toList();
            this.file = path;
            this.map = data;
            this.previews = geometry;
            this.playedBoostSounds.clear();
            this.courseOrigin = null;
            this.courseLabels = data.course().labels();
            this.finishSize = data.finish().map(Finish::size).orElse(Finish.DEFAULT_SIZE);
            this.selected = geometry.isEmpty() ? -1 : 0;
            this.ringSelected = data.rings().isEmpty() ? -1 : 0;
            this.dirty = unsaved;
            this.createOnSave = unsaved;
        }

        void save() throws IOException {
            if (this.file != null && this.map != null) {
                this.map.save(this.file, this.createOnSave);
                this.createOnSave = false;
                this.dirty = false;
            }
        }

        void useCurrentStart(LocalPlayer player) {
            this.map = new GlideMapData(captureStart(player), this.map.boosters(), this.map.rings(), this.map.course(), this.map.finish());
            this.dirty = true;
        }

        void setFinish(Vec3 position, double size) {
            this.finishSize = size;
            this.map = new GlideMapData(this.map.start(), this.map.boosters(), this.map.rings(),
                this.map.course(), Optional.of(new Finish(position, size)));
            this.dirty = true;
        }

        double finishSize() { return this.finishSize; }

        void setFinishSize(double size) {
            this.finishSize = size;
            this.map.finish().filter(finish -> finish.size() != size)
                .ifPresent(finish -> this.setFinish(finish.position(), size));
        }

        String placeFinish(HitResult hit, LocalPlayer player) {
            Vec3 position = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : player.position();
            this.setFinish(position, this.finishSize);
            return "Meta actualizada";
        }

        void beginCourseEdit() {
            this.pick = null;
            this.editingCourse = true;
            var gui = Minecraft.getInstance().gui;
            gui.setScreen(null);
            gui.hud.setOverlayMessage(Component.literal("Clic derecho: enlazar. Agachado + clic derecho: interrumpir o reanudar. F9: menú."), false);
        }

        private String editCourse(Vec3 from, Vec3 to, boolean cut) {
            if (!this.selectRingAt(from, to)) {
                return "Apunta a un anillo";
            }
            String target = this.selectedRing().id();
            try {
                if (cut) {
                    this.replaceCourse(this.map.course().toggleCut(target));
                    return this.map.course().unfinishedAt(target) ? "Tramo interrumpido" : "Tramo reanudado";
                }
                if (target.equals(this.courseOrigin)) {
                    this.courseOrigin = null;
                    return "Selección cancelada";
                }
                if (this.courseOrigin == null) {
                    this.courseOrigin = target;
                    return "Origen seleccionado";
                }
                this.replaceCourse(this.map.course().connect(this.courseOrigin, target));
                this.courseOrigin = target;
                return "Enlace guardado";
            } catch (IllegalArgumentException exception) {
                return exception.getMessage();
            }
        }

        void setSelectedStart() {
            if (this.selectedRing() != null) {
                this.replaceCourse(this.map.course().toggleStart(this.selectedRing().id()));
            }
        }

        private void replaceCourse(GlideCourse course) {
            this.map = new GlideMapData(this.map.start(), this.map.boosters(), this.map.rings(), course, this.map.finish());
            this.courseLabels = course.labels();
            this.dirty = true;
        }

        private static Start captureStart(LocalPlayer player) {
            return new Start(player.position(), player.getYRot(), player.getXRot());
        }

        void beginPick(Pick action) {
            this.pick = action;
            var gui = Minecraft.getInstance().gui;
            gui.setScreen(null);
            gui.hud.setOverlayMessage(Component.literal("Apunta y pulsa atacar. /jrglide vuelve al editor."), false);
        }

        @Nullable Booster selected() {
            return this.selected == -1 ? null : this.previews.get(this.selected).booster();
        }

        void select(int index) {
            this.selected = index;
        }

        boolean selectAt(Vec3 from, Vec3 to) {
            double best = Double.POSITIVE_INFINITY;
            int target = -1;
            for (int index = 0; index < this.previews.size(); index++) {
                var bounds = this.previews.get(index).hitbox();
                Vec3 point = bounds.contains(from) ? from : bounds.clip(from, to).orElse(null);
                if (point != null) {
                    double distance = point.distanceToSqr(from);
                    if (distance < best) {
                        best = distance;
                        target = index;
                    }
                }
            }
            if (target == -1) {
                return false;
            }
            this.selected = target;
            return true;
        }

        void add(Booster booster) {
            List<Preview> updated = new ArrayList<>(this.previews);
            updated.add(GlideBoosterRenderer.createPreview(booster));
            this.replaceBoosters(updated);
            this.selected = updated.size() - 1;
        }

        void updateSelected(BlockPos position, Direction direction) {
            Booster previous = this.selected();
            Booster booster = new Booster(position, previous.type(), previous.force(), direction);
            if (!booster.equals(previous)) {
                List<Preview> updated = new ArrayList<>(this.previews);
                updated.set(this.selected, GlideBoosterRenderer.createPreview(booster));
                this.replaceBoosters(updated);
            }
        }

        void removeSelected() {
            List<Preview> updated = new ArrayList<>(this.previews);
            updated.remove(this.selected);
            this.replaceBoosters(updated);
            this.selected = Math.min(this.selected, updated.size() - 1);
        }

        private void replaceBoosters(List<Preview> updated) {
            this.map = new GlideMapData(this.map.start(), updated.stream().map(Preview::booster).toList(), this.map.rings(),
                this.map.course(), this.map.finish());
            this.previews = List.copyOf(updated);
            this.dirty = true;
        }

        @Nullable GlideRing selectedRing() {
            return this.ringSelected == -1 ? null : this.map.rings().get(this.ringSelected);
        }

        void selectRing(int index) {
            this.ringSelected = index;
        }

        boolean selectRingAt(Vec3 from, Vec3 to) {
            double best = Double.POSITIVE_INFINITY;
            int selected = -1;
            for (int index = 0; index < this.map.rings().size(); index++) {
                GlideRing ring = this.map.rings().get(index);
                Vec3 hit = ring.hit(from, to, false);
                if (hit != null) {
                    double distance = from.distanceToSqr(hit);
                    if (distance < best) {
                        best = distance;
                        selected = index;
                    }
                }
            }
            if (selected == -1) {
                return false;
            }
            this.ringSelected = selected;
            return true;
        }

        void addRing(GlideRing ring) {
            List<GlideRing> rings = new ArrayList<>(this.map.rings());
            rings.add(ring);
            this.replaceRings(rings);
            this.ringSelected = rings.size() - 1;
        }

        void updateSelectedRing(Vec3 position, Orientation orientation) {
            GlideRing previous = this.selectedRing();
            GlideRing ring = new GlideRing(position, previous.type(), orientation, previous.id());
            if (!ring.equals(previous)) {
                List<GlideRing> rings = new ArrayList<>(this.map.rings());
                rings.set(this.ringSelected, ring);
                this.replaceRings(rings);
            }
        }

        void removeSelectedRing() {
            List<GlideRing> rings = new ArrayList<>(this.map.rings());
            String removed = rings.remove(this.ringSelected).id();
            if (removed.equals(this.courseOrigin)) {
                this.courseOrigin = null;
            }
            this.replaceRings(rings);
            this.replaceCourse(this.map.course().remove(removed));
            this.ringSelected = Math.min(this.ringSelected, rings.size() - 1);
        }

        private void replaceRings(List<GlideRing> rings) {
            this.map = new GlideMapData(this.map.start(), this.map.boosters(), rings, this.map.course(), this.map.finish());
            this.dirty = true;
        }
    }
}
