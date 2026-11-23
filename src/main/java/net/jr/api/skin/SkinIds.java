package net.jr.api.skin;

public final class SkinIds {
    public static final int MAX_LENGTH = 128;

    private SkinIds() {
    }

    public static boolean isValid(String id) {
        if (id == null || id.isBlank() || id.length() > MAX_LENGTH
            || id.startsWith("/") || id.endsWith("/") || id.contains("..")) {
            return false;
        }
        for (int index = 0; index < id.length(); index++) {
            char value = id.charAt(index);
            if (!(value >= 'a' && value <= 'z')
                && !(value >= '0' && value <= '9')
                && value != '_' && value != '-' && value != '.' && value != '/') {
                return false;
            }
        }
        return true;
    }
}
