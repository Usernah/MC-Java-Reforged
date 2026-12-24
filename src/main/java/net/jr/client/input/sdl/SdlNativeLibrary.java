package net.jr.client.input.sdl;

import dev.isxander.sdl3java.jna.SdlNativeLibraryLoader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.regex.Pattern;
import net.jr.Java_reforged;
import net.jr.api.platform.Platform;
import net.minecraft.client.Minecraft;

final class SdlNativeLibrary {
    private static final String WINDOWS_LIBRARY = "SDL3.dll";
    private static final String UNIX_LIBRARY = "libSDL3.so";
    private static boolean prepared;

    private SdlNativeLibrary() {
    }

    static synchronized void prepare() {
        if (prepared) {
            return;
        }
        if (Platform.isAndroid()) {
            loadAndroidLibrary();
        } else {
            String directory = bundledDirectory();
            if (directory != null) {
                loadBundledLibrary(directory, Platform.isWindows() ? WINDOWS_LIBRARY : UNIX_LIBRARY);
            } else {
                loadLibrary(SdlNativeLibraryLoader.SDL_LIBRARY_NAME);
            }
        }
        prepared = true;
    }

    private static String bundledDirectory() {
        if (Platform.isWindows() && Platform.architecture() == Platform.Architecture.X86_64) {
            return "windows-x86_64";
        }
        if (Platform.isLinux()) {
            return switch (Platform.architecture()) {
                case X86_64 -> "linux-x86_64";
                case AARCH64 -> "linux-aarch64";
                default -> null;
            };
        }
        return null;
    }

    private static void loadAndroidLibrary() {
        // Android launchers initialize SDL's Java bridge in their own runtime.
        // Reuse that instance instead of extracting a separate SDL library.
        Path launcherLibrary = libraryInDirectory(System.getenv("POJAV_NATIVEDIR"));
        if (launcherLibrary != null) {
            loadLibrary(launcherLibrary.toString());
            return;
        }
        for (String directory : System.getProperty("java.library.path", "").split(Pattern.quote(File.pathSeparator))) {
            Path library = libraryInDirectory(directory);
            if (library != null) {
                loadLibrary(library.toString());
                return;
            }
        }
        loadLibrary(SdlNativeLibraryLoader.SDL_LIBRARY_NAME);
    }

    private static Path libraryInDirectory(String directory) {
        if (directory == null || directory.isBlank()) return null;
        Path library = Path.of(directory).resolve(UNIX_LIBRARY).toAbsolutePath();
        return Files.isRegularFile(library) ? library : null;
    }

    private static void loadBundledLibrary(String directory, String fileName) {
        String resource = "/natives/" + directory + "/" + fileName;
        InputStream input = SdlGamepad.class.getResourceAsStream(resource);
        if (input == null) {
            Java_reforged.LOGGER.warn("No se encontro {} en el classpath. Se intentara cargar SDL3 desde el sistema.", resource);
            loadLibrary(SdlNativeLibraryLoader.SDL_LIBRARY_NAME);
            return;
        }
        try (input) {
            Path nativePath = resolvePath(directory, fileName);
            Files.createDirectories(nativePath.getParent());
            boolean updated = extractIfDifferent(input, nativePath);
            if (updated) {
                Java_reforged.LOGGER.info("SDL3 nativo actualizado en {}.", nativePath.toAbsolutePath());
            }
            loadLibrary(nativePath.toAbsolutePath().toString());
        } catch (IOException | UnsatisfiedLinkError bundledFailure) {
            Java_reforged.LOGGER.warn("No se pudo cargar SDL3 incluido para {}. Se intentara cargar desde el sistema.", directory, bundledFailure);
            try {
                loadLibrary(SdlNativeLibraryLoader.SDL_LIBRARY_NAME);
            } catch (UnsatisfiedLinkError systemFailure) {
                systemFailure.addSuppressed(bundledFailure);
                throw systemFailure;
            }
        }
    }

    private static void loadLibrary(String location) {
        try {
            SdlNativeLibraryLoader.loadLibSDL3FromFilePathNow(location);
            Java_reforged.LOGGER.info("SDL3 nativo cargado para {} {} desde {}.", Platform.os(), Platform.architecture(), location);
        } catch (IllegalStateException alreadyLoaded) {
            Java_reforged.LOGGER.debug("SDL3 ya estaba cargado antes de JavaReforged: {}", alreadyLoaded.getMessage());
        }
    }

    private static Path resolvePath(String directory, String fileName) {
        Minecraft minecraft = Minecraft.getInstance();
        Path baseDirectory = minecraft == null
            ? Path.of(System.getProperty("java.io.tmpdir"))
            : minecraft.gameDirectory.toPath();
        Path natives = baseDirectory.resolve(".javareforged").resolve("natives");
        return (Platform.isWindows() ? natives : natives.resolve(directory)).resolve(fileName);
    }

    private static boolean extractIfDifferent(InputStream input, Path nativePath) throws IOException {
        Path temporaryPath = Files.createTempFile(nativePath.getParent(), "SDL3-", ".tmp");
        try {
            Files.copy(input, temporaryPath, StandardCopyOption.REPLACE_EXISTING);

            if (Files.isRegularFile(nativePath) && Files.mismatch(temporaryPath, nativePath) == -1L) {
                return false;
            }

            try {
                Files.move(
                    temporaryPath,
                    nativePath,
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING
                );
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporaryPath, nativePath, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } finally {
            Files.deleteIfExists(temporaryPath);
        }
    }
}
