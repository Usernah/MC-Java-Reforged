package net.jr.client.runtime.player;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;

public final class SecondaryProfile {
    private static final int FIRST_SECONDARY_ORDINAL = 2;
    private static final int LAST_SECONDARY_ORDINAL = 4;
    private static final String GUEST_PROPERTY = "java_reforged_guest";

    private SecondaryProfile() {
    }

    public static GameProfile create(GameProfile primaryProfile, int ordinal) {
        validateOrdinal(ordinal);
        String internalName = primaryProfile.name() + "_" + ordinal;
        UUID uuid = UUID.nameUUIDFromBytes(internalName.getBytes(StandardCharsets.UTF_8));
        return new GameProfile(uuid, internalName);
    }

    public static GameProfile markGuest(GameProfile profile, int number) {
        Property property = new Property(GUEST_PROPERTY, Integer.toString(number));
        PropertyMap properties = new PropertyMap(ImmutableMultimap.of(GUEST_PROPERTY, property));
        return new GameProfile(profile.id(), profile.name(), properties);
    }

    public static int guestNumber(GameProfile profile) {
        for (Property property : profile.properties().get(GUEST_PROPERTY)) {
            String value = property.value();
            if (value.length() == 1 && value.charAt(0) >= '1' && value.charAt(0) <= '3') {
                return value.charAt(0) - '0';
            }
        }
        return -1;
    }

    public static int ordinal(GameProfile profile) {
        int guestNumber = guestNumber(profile);
        if (guestNumber > 0) {
            return guestNumber;
        }
        String internalName = profile.name();
        int separator = internalName.lastIndexOf('_');
        if (separator <= 0 || separator == internalName.length() - 1) {
            return -1;
        }

        int ordinal;
        try {
            ordinal = Integer.parseInt(internalName.substring(separator + 1));
        } catch (NumberFormatException ignored) {
            return -1;
        }
        if (ordinal < FIRST_SECONDARY_ORDINAL || ordinal > LAST_SECONDARY_ORDINAL) {
            return -1;
        }

        return ordinal;
    }

    @Nullable
    public static Component visibleName(GameProfile profile) {
        return visibleName(profile, ordinal(profile));
    }

    @Nullable
    public static Component visibleName(GameProfile profile, int ordinal) {
        String internalName = profile.name();
        int separator = internalName.lastIndexOf('_');
        if (ordinal < 0 || separator <= 0) {
            return null;
        }
        return Component.literal(formatName(internalName.substring(0, separator), ordinal));
    }

    public static String formatName(String baseName, int ordinal) {
        return baseName + " (" + ordinal + ")";
    }

    private static void validateOrdinal(int ordinal) {
        if (ordinal < FIRST_SECONDARY_ORDINAL || ordinal > LAST_SECONDARY_ORDINAL) {
            throw new IllegalArgumentException("Split player ordinal must be between 2 and 4: " + ordinal);
        }
    }
}
