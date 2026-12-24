package net.jr.api.platform;

import java.util.Locale;

public final class Platform {
    public enum OperatingSystem {
        WINDOWS,
        LINUX,
        ANDROID,
        MACOS,
        UNKNOWN
    }

    public enum Architecture {
        X86_64,
        AARCH64,
        X86,
        ARM,
        UNKNOWN
    }

    private static final OperatingSystem OS = detectOperatingSystem();
    private static final Architecture ARCHITECTURE = detectArchitecture();

    private Platform() {
    }

    public static OperatingSystem os() {
        return OS;
    }

    public static Architecture architecture() {
        return ARCHITECTURE;
    }

    public static boolean isWindows() {
        return OS == OperatingSystem.WINDOWS;
    }

    public static boolean isLinux() {
        return OS == OperatingSystem.LINUX;
    }

    public static boolean isAndroid() {
        return OS == OperatingSystem.ANDROID;
    }

    public static boolean isMacOS() {
        return OS == OperatingSystem.MACOS;
    }

    private static OperatingSystem detectOperatingSystem() {
        String name = property("os.name");
        if (name.contains("android")
                || property("os.version").startsWith("android")
                || property("java.vm.name").equals("dalvik")
                || System.getenv("POJAV_NATIVEDIR") != null
                || (System.getenv("ANDROID_ROOT") != null && System.getenv("ANDROID_DATA") != null)) {
            return OperatingSystem.ANDROID;
        }
        if (name.startsWith("windows")) return OperatingSystem.WINDOWS;
        if (name.startsWith("linux")) return OperatingSystem.LINUX;
        if (name.startsWith("mac") || name.startsWith("darwin")) return OperatingSystem.MACOS;
        return OperatingSystem.UNKNOWN;
    }

    private static Architecture detectArchitecture() {
        return switch (property("os.arch")) {
            case "amd64", "x86_64", "x64" -> Architecture.X86_64;
            case "aarch64", "arm64", "arm64-v8a" -> Architecture.AARCH64;
            case "x86", "i386", "i486", "i586", "i686" -> Architecture.X86;
            case "arm", "armv7", "armv7l", "armeabi-v7a" -> Architecture.ARM;
            default -> Architecture.UNKNOWN;
        };
    }

    private static String property(String name) {
        return System.getProperty(name, "").toLowerCase(Locale.ROOT);
    }
}
