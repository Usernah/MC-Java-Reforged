package net.jr.client.tutorial;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.jr.Java_reforged;
import net.jr.api.client.input.GamepadDigitalInput;
import net.jr.client.input.binding.NintendoLayout;
import net.jr.api.client.local.Client;
import net.jr.api.client.systemui.SystemUI;
import net.jr.client.input.InputApi;
import net.jr.client.runtime.client.ClientInstance;
import net.jr.client.runtime.client.ReadinessPolicy;
import net.jr.client.runtime.state.CraftingMode;
import net.jr.client.ui.hint.glyph.GamepadGlyphComponents;
import net.jr.client.ui.overlay.ScreenOverlays;
import net.jr.client.user.UserManager;
import net.jr.screens.crafting.Crafting3x3Screen;
import net.jr.screens.ErrorScreen;
import net.jr.util.JsonFileStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent.LivingJumpEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.ItemCraftedEvent;

@EventBusSubscriber(modid = Java_reforged.MODID, value = Dist.CLIENT)
public final class Tutorials {
    private static final Map<String, Tutorial> DEFINITIONS = new LinkedHashMap<>();
    private static final long TICKS_PER_DAY = 24_000L;
    private static final long FIRST_NIGHT_TIP_START = 10_000L;
    private static final long FIRST_NIGHT_TIP_END = 12_000L;
    private static final Tutorial FIRST_NIGHT_TIP = new Tutorial(
        "first_night_tip", Tutorials::isBeforeFirstNight, null,
        List.of(Tutorial.page(Tutorial.text("tutorial.java_reforged.tip.first_night")).advanceOnAccept()),
        Tutorial.Presentation.STACKABLE
    );
    private static final Tutorial CRAFTING_INVENTORY_TUTORIAL = new Tutorial(
        "crafting_inventory", Tutorials::isLegacyCraftingScreen, null,
        List.of(Tutorial.page(Tutorial.text(
            "tutorial.java_reforged.crafting_inventory",
            () -> GamepadGlyphComponents.current().bumperLeft(),
            () -> GamepadGlyphComponents.current().bumperRight(),
            () -> GamepadGlyphComponents.current().confirm(),
            () -> GamepadGlyphComponents.current().buttonLeft()
        )).advanceOnAccept())
    );
    private static Path file;
    private static JsonObject completed;

    static {
        register(IntroductionTutorial.create());
        register(CRAFTING_INVENTORY_TUTORIAL);
    }

    private Tutorials() {
    }

    public static void register(Tutorial tutorial) {
        if (DEFINITIONS.putIfAbsent(tutorial.id(), tutorial) != null) {
            throw new IllegalArgumentException("Duplicate tutorial: " + tutorial.id());
        }
    }

    public static void tick(Minecraft minecraft) {
        ClientInstance client = Client.currentOrNull();
        if (client == null) {
            return;
        }
        TutorialSession session = client.slot().tutorial();
        List<TutorialSession> stacked = new ArrayList<>(client.slot().stackedTutorials());
        boolean control = client.input().hasGamepad();
        boolean canPresent = canPresent(minecraft, client);
        long now = Util.getMillis();
        if (canPresent) {
            var profile = UserManager.get().activeUser(client.slotId());
            UUID id = profile != null ? profile.id()
                : client.isPrimary() ? minecraft.getUser().getProfileId() : client.player().getUUID();
            session.bind(id);
            stacked.forEach(stackedSession -> stackedSession.bind(id));
        }
        boolean running = canPresent && control;
        boolean accept = control && client.input().pressed(NintendoLayout.confirm());
        boolean cancel = control && client.input().pressed(GamepadDigitalInput.BUTTON_LEFT);
        boolean tutorialReceivesAccept = running && session.capturesAccept(now);
        TutorialSession stackReceivesAccept = running && !tutorialReceivesAccept
            ? stacked.stream().filter(stackedSession -> stackedSession.capturesAccept(now)).findFirst().orElse(null)
            : null;
        TutorialSession stackReceivesCancel = running && !session.capturesCancel(now)
            ? stacked.stream().filter(stackedSession -> stackedSession.capturesCancel(now)).findFirst().orElse(null)
            : null;
        if (accept && (tutorialReceivesAccept || stackReceivesAccept != null)) {
            InputApi.markGamepadInput();
            InputApi.suppressHeldBindings(NintendoLayout.confirm());
        }
        if (canPresent && cancel && (session.capturesCancel(now) || stackReceivesCancel != null)) {
            InputApi.markGamepadInput();
            InputApi.suppressHeldBindings(GamepadDigitalInput.BUTTON_LEFT);
        }
        boolean tutorialReceivesCancel = running && session.capturesCancel(now);
        String finished = session.tick(
            client, now, running, accept, cancel, tutorialReceivesAccept, tutorialReceivesCancel
        );
        if (finished != null) {
            markCompleted(minecraft, session.profile(), finished);
        }

        for (TutorialSession stackedSession : List.copyOf(stacked)) {
            String stackedFinished = stackedSession.tick(
                client,
                now,
                running,
                accept,
                cancel,
                stackedSession == stackReceivesAccept,
                stackedSession == stackReceivesCancel
            );
            if (stackedFinished != null) {
                markCompleted(minecraft, stackedSession.profile(), stackedFinished);
            }
            if (!stackedSession.hasTutorial()) {
                client.slot().removeStackedTutorial(stackedSession);
                stacked.remove(stackedSession);
            }
        }
        if (!running) {
            for (Tutorial tutorial : DEFINITIONS.values()) {
                if (!tutorial.trigger().test(client)) {
                    session.clearSuppressedTrigger(tutorial.id());
                }
            }
            return;
        }
        JsonArray history = history(minecraft, session.profile());
        for (Tutorial tutorial : DEFINITIONS.values()) {
            boolean triggered = tutorial.trigger().test(client);
            if (!triggered) {
                session.clearSuppressedTrigger(tutorial.id());
                continue;
            }
            if (history.contains(new JsonPrimitive(tutorial.id()))) {
                continue;
            }
            if (tutorial.presentation() == Tutorial.Presentation.STACKABLE) {
                if (stacked.stream().noneMatch(active -> tutorial.id().equals(active.tutorialId()))) {
                    TutorialSession stackedSession = new TutorialSession();
                    stackedSession.bind(session.profile());
                    stackedSession.offer(tutorial, client, now);
                    client.slot().addStackedTutorial(stackedSession);
                    stacked.add(stackedSession);
                }
                continue;
            }
            if (session.triggerSuppressed(tutorial.id()) || !session.canOffer(tutorial, now)) {
                continue;
            }
            if (session.hasTutorial()) {
                session.suppressTrigger(tutorial.id());
                continue;
            }
            session.offer(tutorial, client, now);
            break;
        }
        offerFirstNightTip(minecraft, client, session.profile(), stacked, now, running);
    }

    private static void offerFirstNightTip(
        Minecraft minecraft,
        ClientInstance client,
        UUID profile,
        List<TutorialSession> stacked,
        long now,
        boolean running
    ) {
        if (!running || !FIRST_NIGHT_TIP.trigger().test(client)) {
            return;
        }

        JsonArray history = history(minecraft, profile);
        if (!history.contains(new JsonPrimitive(FIRST_NIGHT_TIP.id()))) {
            TutorialSession tip = new TutorialSession();
            tip.bind(profile);
            tip.offer(FIRST_NIGHT_TIP, client, now);
            client.slot().addStackedTutorial(tip);
            stacked.add(tip);
            history.add(FIRST_NIGHT_TIP.id());
            JsonFileStore.write(file, completed);
        }
    }

    private static void markCompleted(Minecraft minecraft, UUID profile, String tutorialId) {
        JsonArray history = history(minecraft, profile);
        JsonPrimitive id = new JsonPrimitive(tutorialId);
        if (!history.contains(id)) {
            history.add(id);
            JsonFileStore.write(file, completed);
        }
    }

    private static boolean isBeforeFirstNight(ClientInstance client) {
        if (client.gameMode().getPlayerMode() != GameType.SURVIVAL || !Level.OVERWORLD.equals(client.level().dimension())) {
            return false;
        }
        long timeOfDay = Math.floorMod(client.level().getOverworldClockTime(), TICKS_PER_DAY);
        return timeOfDay >= FIRST_NIGHT_TIP_START && timeOfDay < FIRST_NIGHT_TIP_END;
    }

    private static boolean isLegacyCraftingScreen(ClientInstance client) {
        return client.options().craftingMode().get() == CraftingMode.LEGACY
            && client.screen() instanceof Crafting3x3Screen;
    }

    public static void blockBroken(MultiPlayerGameMode gameMode, LocalPlayer player, BlockState block) {
        ClientInstance client = Client.currentOrNull();
        if (client != null && client.gameMode() == gameMode && client.player() == player) {
            client.slot().tutorial().blockBroken(block);
        }
    }

    @SubscribeEvent
    public static void onJump(LivingJumpEvent event) {
        ClientInstance client = Client.currentOrNull();
        if (client != null && event.getEntity() instanceof LocalPlayer player && client.player() == player) {
            client.slot().tutorial().jumped();
        }
    }

    @SubscribeEvent
    public static void onItemCrafted(ItemCraftedEvent event) {
        ClientInstance client = Client.currentOrNull();
        if (client != null && event.getEntity() instanceof LocalPlayer player && client.player() == player) {
            client.slot().tutorial().crafted(event.getCrafting(), event.getInventory());
        }
    }

    static boolean canPresent(Minecraft minecraft, ClientInstance client) {
        return ReadinessPolicy.gameplayReady(client) && client.player().isAlive()
            && minecraft.gui.overlay() == null && !SystemUI.blocksSlot(client.slotId())
            && !(client.screen() instanceof ErrorScreen)
            && (client.screen() == null || !ScreenOverlays.ownsInput(client.screen()));
    }

    private static JsonArray history(Minecraft minecraft, UUID profile) {
        if (completed == null) {
            file = minecraft.gameDirectory.toPath().resolve("tutorial_progress.json");
            completed = JsonFileStore.read(file);
            if (completed == null) {
                completed = new JsonObject();
            }
        }
        String key = profile.toString();
        if (!completed.has(key) || !completed.get(key).isJsonArray()) {
            completed.add(key, new JsonArray());
        }
        return completed.getAsJsonArray(key);
    }
}
