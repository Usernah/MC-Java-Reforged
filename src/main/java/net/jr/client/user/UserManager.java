package net.jr.client.user;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.authlib.GameProfile;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import javax.annotation.Nullable;
import net.jr.client.runtime.player.SecondaryProfile;
import net.jr.client.runtime.slot.ClientSlots;
import net.jr.util.JsonFileStore;
import net.minecraft.client.Minecraft;

public final class UserManager {
    private static final String FILE_NAME = "java_reforged_users.json";
    private static final UserManager INSTANCE = new UserManager();

    private final Map<UUID, UserProfile> storedUsers = new LinkedHashMap<>();
    private final List<UUID> guestIds = new ArrayList<>(ClientSlots.MAX_SLOTS - 1);
    private final Map<Integer, UUID> activeUsers = new HashMap<>();
    private final Map<Integer, UserProfile> activeProfiles = new HashMap<>();
    private JsonObject settings = new JsonObject();
    private String minecraftSkinId = "";
    private boolean loaded;
    private boolean canSave;
    private Path file;

    private UserManager() {
    }

    public static UserManager get() {
        return INSTANCE;
    }

    public synchronized List<UserProfile> users() {
        return List.copyOf(this.orderedUsers(this.minecraftUser()));
    }

    private List<UserProfile> orderedUsers(UserProfile primary) {
        List<UserProfile> result = new ArrayList<>();
        result.add(primary);
        this.guestIds.stream().map(this.storedUsers::get).forEach(result::add);
        this.storedUsers.values().stream()
            .filter(user -> user.type() == UserType.LOCAL)
            .filter(user -> !user.id().equals(primary.id()))
            .sorted(Comparator.comparingLong(UserProfile::lastUsedAt).reversed())
            .forEach(result::add);
        return result;
    }

    public synchronized UserProfile minecraftUser() {
        this.ensureLoaded();
        return this.primaryProfile();
    }

    private UserProfile primaryProfile() {
        Minecraft minecraft = Minecraft.getInstance();
        String name = minecraft.getUser().getName();
        UUID id = minecraft.getUser().getProfileId();
        long now = System.currentTimeMillis();
        UserProfile saved = this.storedUsers.get(id);
        return new UserProfile(
            id,
            name,
            saved != null && saved.icon() != null ? saved.icon() : readIcon(child(this.settings, "primary")),
            UserType.MINECRAFT,
            new UserOptions(),
            this.minecraftSkinId,
            saved == null ? now : saved.createdAt(),
            saved == null ? now : saved.lastUsedAt()
        );
    }

    public synchronized UserProfile createRandomTestUser() {
        this.ensureLoaded();
        while (true) {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            String name = "DevUsserTest"
                + random.nextInt(100, 1000)
                + (char)('A' + random.nextInt(26));
            if (this.nameExists(name)) {
                continue;
            }
            long now = System.currentTimeMillis();
            UserProfile profile = new UserProfile(
                UUID.randomUUID(),
                name,
                null,
                UserType.LOCAL,
                new UserOptions(),
                "",
                now,
                now
            );
            this.storedUsers.put(profile.id(), profile);
            this.save();
            return profile;
        }
    }

    public synchronized UserProfile fallbackUser(int slotId) {
        return this.fallbackUser(slotId, Set.of());
    }

    public synchronized UserProfile fallbackUser(int slotId, Set<UUID> reservedUsers) {
        ClientSlots.requireSlotId(slotId);
        this.ensureLoaded();
        if (slotId == 0) {
            return this.primaryProfile();
        }
        UUID preferred = this.guestIds.get(slotId - 1);
        if (!reservedUsers.contains(preferred) && (preferred.equals(this.activeUsers.get(slotId))
                || !this.activeUsers.containsValue(preferred))) {
            return this.storedUsers.get(preferred);
        }
        for (UUID guestId : this.guestIds) {
            if (!reservedUsers.contains(guestId) && !this.activeUsers.containsValue(guestId)) {
                return this.storedUsers.get(guestId);
            }
        }
        return this.storedUsers.get(preferred);
    }

    public synchronized void markUsed(UserProfile user) {
        if (user.type() != UserType.LOCAL) {
            return;
        }
        this.ensureLoaded();
        UserProfile updated = this.storedUsers.getOrDefault(user.id(), user).usedAt(System.currentTimeMillis());
        this.storedUsers.put(updated.id(), updated);
        this.save();
    }

    public synchronized void bind(int slotId, UserProfile user) {
        ClientSlots.requireSlotId(slotId);
        this.ensureLoaded();
        this.activeUsers.put(slotId, user.id());
        this.activeProfiles.put(slotId, user);
        this.markUsed(user);
    }

    public synchronized void unbind(int slotId) {
        if (slotId != 0) {
            this.activeUsers.remove(slotId);
            this.activeProfiles.remove(slotId);
        }
    }

    public synchronized @Nullable GameProfile localGuestProfile(UUID id, String internalName) {
        int guestNumber = this.guestIds.indexOf(id) + 1;
        if (guestNumber == 0) {
            return null;
        }
        for (UserProfile active : this.activeProfiles.values()) {
            if (active.id().equals(id) && active.internalName().equals(internalName)) {
                return SecondaryProfile.markGuest(active.gameProfile(), guestNumber);
            }
        }
        return null;
    }

    public synchronized @Nullable UserProfile activeUser(int slotId) {
        ClientSlots.requireSlotId(slotId);
        this.ensureLoaded();
        return this.activeProfiles.get(slotId);
    }

    public synchronized UserProfile selectSkin(UserProfile user, String skinId) {
        this.ensureLoaded();
        UserProfile updated = user.withSkinId(skinId);
        if (user.type() == UserType.MINECRAFT) {
            this.minecraftSkinId = skinId;
        } else if (user.type() == UserType.LOCAL) {
            this.storedUsers.put(updated.id(), updated);
        } else if (user.type() == UserType.GUEST) {
            this.storedUsers.put(updated.id(), updated);
            int number = this.guestIds.indexOf(updated.id()) + 1;
            if (number > 0) {
                JsonObject guest = this.guestSettings(number);
                if (skinId.isEmpty()) {
                    guest.remove("skin");
                } else {
                    guest.addProperty("skin", skinId);
                }
            }
        }
        for (Map.Entry<Integer, UserProfile> entry : this.activeProfiles.entrySet()) {
            if (entry.getValue().id().equals(updated.id())) {
                entry.setValue(updated);
            }
        }
        this.save();
        return updated;
    }

    public synchronized @Nullable Integer activeSlot(UUID userId) {
        this.ensureLoaded();
        for (Map.Entry<Integer, UUID> entry : this.activeUsers.entrySet()) {
            if (entry.getValue().equals(userId)) {
                return entry.getKey();
            }
        }
        return null;
    }

    private boolean nameExists(String name) {
        if (this.minecraftUser().displayName().equalsIgnoreCase(name)) {
            return true;
        }
        return this.storedUsers.values().stream()
            .anyMatch(user -> user.displayName().equalsIgnoreCase(name));
    }

    private void ensureLoaded() {
        if (this.loaded) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        this.file = minecraft.gameDirectory.toPath().resolve(FILE_NAME);
        new File(minecraft.gameDirectory, UserIcon.DIRECTORY).mkdir();
        JsonObject root = JsonFileStore.read(this.file);
        this.canSave = root != null || !Files.exists(this.file);
        if (root != null) {
            this.settings = root;
        }
        if (this.settings.get("minecraft_skin") instanceof JsonPrimitive skin && skin.isString()) {
            this.minecraftSkinId = skin.getAsString();
        }
        List<UserProfile> savedProfiles = new ArrayList<>();
        Set<UUID> primaryIds = new HashSet<>();
        primaryIds.add(minecraft.getUser().getProfileId());
        if (this.settings.get("users") instanceof JsonArray users) {
            for (JsonElement element : users) {
                if (element instanceof JsonObject object) {
                    UserProfile profile = readUser(object);
                    if (profile != null) {
                        savedProfiles.add(profile);
                        if (profile.type() == UserType.MINECRAFT) {
                            primaryIds.add(profile.id());
                        }
                    }
                }
            }
        }
        Set<UUID> legacyGuests = new HashSet<>();
        for (UUID primaryId : primaryIds) {
            for (int number = 1; number < ClientSlots.MAX_SLOTS; number++) {
                legacyGuests.add(legacyGuestId(primaryId, number));
            }
        }
        boolean removedAutomaticProfiles = false;
        for (UserProfile saved : savedProfiles) {
            UserProfile profile = saved;
            if (saved.type() == UserType.LOCAL && legacyGuests.contains(saved.id())) {
                profile = new UserProfile(saved.id(), saved.displayName(), saved.icon(), UserType.GUEST,
                    saved.options(), saved.skinId(), saved.createdAt(), saved.lastUsedAt());
            }
            if ((profile.type() == UserType.MINECRAFT && profile.icon() == null)
                    || (profile.type() == UserType.GUEST && profile.icon() == null && profile.skinId().isEmpty())) {
                removedAutomaticProfiles = true;
                continue;
            }
            this.storedUsers.put(profile.id(), profile);
        }

        UserProfile primary = this.primaryProfile();
        String guestPrefix = primary.displayName().substring(0, Math.min(14, primary.displayName().length()));
        long now = System.currentTimeMillis();
        boolean initializedGuests = false;
        for (int number = 1; number < ClientSlots.MAX_SLOTS; number++) {
            JsonObject guest = this.guestSettings(number);
            UUID id = readGuestId(guest);
            if (id == null || id.equals(primary.id()) || this.guestIds.contains(id) || this.storedUsers.containsKey(id)) {
                id = UUID.randomUUID();
                guest.addProperty("id", id.toString());
                this.migrateGuestPreferences(guest, legacyGuestId(primary.id(), number));
                initializedGuests = true;
            }
            this.guestIds.add(id);
            String skinId = guest.get("skin") instanceof JsonPrimitive skin && skin.isString()
                ? skin.getAsString() : "";
            String internalName = guestPrefix + "_" + number;
            String displayName = SecondaryProfile.formatName(guestPrefix, number);
            this.storedUsers.put(id, new UserProfile(id, displayName, readIcon(guest),
                UserType.GUEST, new UserOptions(), skinId, now, now, internalName));
        }
        this.activeUsers.putIfAbsent(0, primary.id());
        this.activeProfiles.putIfAbsent(0, primary);
        this.loaded = true;
        if (initializedGuests || removedAutomaticProfiles || root == null) {
            this.save();
        }
    }

    private static UUID legacyGuestId(UUID primaryId, int number) {
        String identity = "java_reforged:guest:" + primaryId + ":" + number;
        return UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8));
    }

    private void migrateGuestPreferences(JsonObject guest, UUID legacyId) {
        UserProfile legacy = this.storedUsers.get(legacyId);
        if (legacy == null || legacy.type() != UserType.GUEST) {
            return;
        }
        if (!guest.has("icon") && legacy.icon() != null) {
            guest.addProperty("icon", legacy.icon().fileName());
        }
        if (!guest.has("skin") && !legacy.skinId().isEmpty()) {
            guest.addProperty("skin", legacy.skinId());
        }
        this.storedUsers.remove(legacyId);
    }

    private JsonObject guestSettings(int number) {
        JsonObject guests = child(this.settings, "guests");
        if (guests == null) {
            guests = new JsonObject();
            this.settings.add("guests", guests);
        }
        String key = Integer.toString(number);
        JsonObject guest = child(guests, key);
        if (guest == null) {
            guest = new JsonObject();
            guests.add(key, guest);
        }
        return guest;
    }

    private static @Nullable UUID readGuestId(JsonObject guest) {
        if (guest.get("id") instanceof JsonPrimitive value && value.isString()) {
            try {
                UUID id = UUID.fromString(value.getAsString());
                if (id.version() == 4 && id.variant() == 2) {
                    return id;
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
        return null;
    }

    private static @Nullable JsonObject child(@Nullable JsonObject object, String key) {
        return object != null && object.get(key) instanceof JsonObject child ? child : null;
    }

    private static @Nullable UserIcon readIcon(@Nullable JsonObject object) {
        return object != null && object.get("icon") instanceof JsonPrimitive value && value.isString()
            ? UserIcon.parse(value.getAsString()) : null;
    }

    private void save() {
        if (!this.loaded || !this.canSave) {
            return;
        }
        JsonArray users = new JsonArray();
        for (UserProfile profile : this.storedUsers.values()) {
            if (this.guestIds.contains(profile.id())) {
                continue;
            }
            JsonObject object = new JsonObject();
            object.addProperty("id", profile.id().toString());
            object.addProperty("display_name", profile.displayName());
            if (profile.icon() != null) {
                object.addProperty("icon", profile.icon().fileName());
            }
            object.addProperty("type", profile.type().name().toLowerCase(Locale.ROOT));
            object.add("options", new JsonObject());
            object.addProperty("skin", profile.skinId());
            object.addProperty("created_at", profile.createdAt());
            object.addProperty("last_used_at", profile.lastUsedAt());
            users.add(object);
        }
        this.settings.addProperty("minecraft_skin", this.minecraftSkinId);
        this.settings.add("users", users);
        JsonFileStore.write(this.file, this.settings);
    }

    private static @Nullable UserProfile readUser(JsonObject object) {
        try {
            UUID id = UUID.fromString(object.get("id").getAsString());
            String name = object.get("display_name").getAsString();
            UserIcon icon = readIcon(object);
            String savedType = object.get("type") instanceof JsonPrimitive value ? value.getAsString() : "";
            UserType type = switch (savedType) {
                case "minecraft" -> UserType.MINECRAFT;
                case "guest" -> UserType.GUEST;
                default -> UserType.LOCAL;
            };
            long createdAt = object.has("created_at")
                ? object.get("created_at").getAsLong()
                : System.currentTimeMillis();
            long lastUsedAt = object.has("last_used_at")
                ? object.get("last_used_at").getAsLong()
                : createdAt;
            String skinId = object.has("skin") ? object.get("skin").getAsString() : "";
            return new UserProfile(
                id,
                name,
                icon,
                type,
                new UserOptions(),
                skinId,
                createdAt,
                lastUsedAt
            );
        } catch (RuntimeException ignored) {
            return null;
        }
    }
}
