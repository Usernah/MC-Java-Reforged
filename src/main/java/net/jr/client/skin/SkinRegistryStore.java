package net.jr.client.skin;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.jr.Java_reforged;
import net.jr.api.client.resource.Asset;
import net.jr.api.client.skin.SkinDefinition;
import net.jr.api.skin.SkinIds;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;

public final class SkinRegistryStore {
    private static final String REGISTRY_FILE = "skins.registry";
    private static final Asset RELOAD_ID = Asset.MOD("skin_registry");
    private static volatile Map<String, SkinDefinition> definitions = Map.of();

    private SkinRegistryStore() {
    }

    public static void registerClientReloadListener(AddClientReloadListenersEvent event) {
        RELOAD_ID.registerReloadListener(event, new ReloadListener());
    }

    public static List<SkinDefinition> all() {
        return List.copyOf(definitions.values());
    }

    public static Optional<SkinDefinition> find(String id) {
        return id == null || id.isBlank()
            ? Optional.empty()
            : Optional.ofNullable(definitions.get(id));
    }

    private static Map<String, SkinDefinition> load(ResourceManager manager) {
        Map<String, SkinDefinition> loaded = new LinkedHashMap<>();
        for (PackResources pack : manager.listPacks().toList()) {
            var supplier = pack.getRootResource(REGISTRY_FILE);
            if (supplier == null) {
                continue;
            }
            try (InputStream input = supplier.get()) {
                String source = new String(input.readAllBytes(), StandardCharsets.UTF_8);
                for (Entry entry : new Parser(source, pack.packId()).parse()) {
                    resolveTexture(pack, entry).ifPresent(texture -> {
                        loaded.remove(entry.id());
                        loaded.put(entry.id(), new SkinDefinition(
                            entry.id(),
                            Component.literal(entry.name()),
                            texture,
                            entry.slim()
                        ));
                    });
                }
            } catch (Exception exception) {
                Java_reforged.LOGGER.error(
                    "Could not load {} from resource pack '{}'",
                    REGISTRY_FILE,
                    pack.packId(),
                    exception
                );
            }
        }
        Java_reforged.LOGGER.info("Loaded {} registered player skins", loaded.size());
        return Collections.unmodifiableMap(new LinkedHashMap<>(loaded));
    }

    private static Optional<Asset> resolveTexture(PackResources pack, Entry entry) {
        String path = "skins/" + entry.id() + ".png";
        List<Asset> matches = new ArrayList<>();
        for (String namespace : pack.getNamespaces(PackType.CLIENT_RESOURCES)) {
            Identifier location;
            try {
                location = Identifier.fromNamespaceAndPath(namespace, path);
            } catch (RuntimeException exception) {
                continue;
            }
            var supplier = pack.getResource(PackType.CLIENT_RESOURCES, location);
            if (supplier == null) {
                continue;
            }
            try (InputStream input = supplier.get(); NativeImage image = NativeImage.read(input)) {
                if (image.getWidth() != 64
                    || image.getHeight() != 64 && image.getHeight() != 32) {
                    Java_reforged.LOGGER.error(
                        "Skin '{}' in pack '{}' must be 64x64 or legacy 64x32, found {}x{}",
                        entry.id(), pack.packId(), image.getWidth(), image.getHeight()
                    );
                    continue;
                }
            } catch (IOException exception) {
                Java_reforged.LOGGER.error(
                    "Could not read skin '{}' from pack '{}'",
                    entry.id(), pack.packId(), exception
                );
                continue;
            }
            matches.add(new Asset(location));
        }
        if (matches.isEmpty()) {
            Java_reforged.LOGGER.error(
                "Skin '{}' in pack '{}' has no texture at assets/<namespace>/{}",
                entry.id(), pack.packId(), path
            );
            return Optional.empty();
        }
        if (matches.size() > 1) {
            Java_reforged.LOGGER.error(
                "Skin '{}' in pack '{}' is ambiguous because {} exists in multiple namespaces",
                entry.id(), pack.packId(), path
            );
            return Optional.empty();
        }
        return Optional.of(matches.getFirst());
    }

    private record Entry(String id, String name, boolean slim) {
    }

    private static final class ReloadListener
        extends SimplePreparableReloadListener<Map<String, SkinDefinition>> {
        @Override
        protected Map<String, SkinDefinition> prepare(
            ResourceManager manager,
            ProfilerFiller profiler
        ) {
            return load(manager);
        }

        @Override
        protected void apply(
            Map<String, SkinDefinition> loaded,
            ResourceManager manager,
            ProfilerFiller profiler
        ) {
            definitions = loaded;
            PlayerSkinAdapter.clear();
        }
    }

    private static final class Parser {
        private final String source;
        private final String packId;
        private int cursor;

        private Parser(String source, String packId) {
            this.source = source;
            this.packId = packId;
        }

        private List<Entry> parse() {
            List<Entry> entries = new ArrayList<>();
            while (true) {
                Token token = this.next();
                if (token.type == Type.EOF) {
                    return entries;
                }
                this.expect(token, Type.WORD, "skin");
                this.expect(this.next(), Type.OPEN, null);
                String id = null;
                String name = null;
                Boolean slim = null;
                while (true) {
                    Token field = this.next();
                    if (field.type == Type.CLOSE) {
                        break;
                    }
                    this.expect(field, Type.WORD, null);
                    this.expect(this.next(), Type.COLON, null);
                    Token value = this.next();
                    if (value.type != Type.WORD && value.type != Type.STRING) {
                        throw this.error("Expected a value for '" + field.value + "'");
                    }
                    switch (field.value) {
                        case "id" -> id = this.onlyOnce(id, value.value, "id");
                        case "name" -> name = this.onlyOnce(name, value.value, "name");
                        case "slim" -> {
                            if (slim != null) {
                                throw this.error("Duplicate field 'slim'");
                            }
                            if (!value.value.equals("true") && !value.value.equals("false")) {
                                throw this.error("Field 'slim' must be true or false");
                            }
                            slim = Boolean.parseBoolean(value.value);
                        }
                        default -> throw this.error("Unknown skin field '" + field.value + "'");
                    }
                }
                if (id == null || name == null || slim == null) {
                    throw this.error("Every skin requires id, name and slim fields");
                }
                if (!SkinIds.isValid(id)) {
                    throw this.error("Invalid skin id '" + id + "'");
                }
                entries.add(new Entry(id, name, slim));
            }
        }

        private String onlyOnce(String current, String value, String field) {
            if (current != null) {
                throw this.error("Duplicate field '" + field + "'");
            }
            return value;
        }

        private void expect(Token token, Type type, String value) {
            if (token.type != type || value != null && !value.equals(token.value)) {
                throw this.error(value == null
                    ? "Expected " + type.name().toLowerCase()
                    : "Expected '" + value + "'");
            }
        }

        private Token next() {
            this.skipWhitespaceAndComments();
            if (this.cursor >= this.source.length()) {
                return new Token(Type.EOF, "");
            }
            char value = this.source.charAt(this.cursor++);
            return switch (value) {
                case '{' -> new Token(Type.OPEN, "{");
                case '}' -> new Token(Type.CLOSE, "}");
                case ':' -> new Token(Type.COLON, ":");
                case '"' -> new Token(Type.STRING, this.readString());
                default -> {
                    int start = this.cursor - 1;
                    while (this.cursor < this.source.length()) {
                        char next = this.source.charAt(this.cursor);
                        if (Character.isWhitespace(next) || next == '{' || next == '}' || next == ':') {
                            break;
                        }
                        this.cursor++;
                    }
                    yield new Token(Type.WORD, this.source.substring(start, this.cursor));
                }
            };
        }

        private String readString() {
            StringBuilder value = new StringBuilder();
            while (this.cursor < this.source.length()) {
                char next = this.source.charAt(this.cursor++);
                if (next == '"') {
                    return value.toString();
                }
                if (next == '\\' && this.cursor < this.source.length()) {
                    char escaped = this.source.charAt(this.cursor++);
                    value.append(escaped == 'n' ? '\n' : escaped);
                } else {
                    value.append(next);
                }
            }
            throw this.error("Unterminated string");
        }

        private void skipWhitespaceAndComments() {
            while (this.cursor < this.source.length()) {
                char value = this.source.charAt(this.cursor);
                if (Character.isWhitespace(value)) {
                    this.cursor++;
                    continue;
                }
                if (value == '#') {
                    this.skipLine();
                    continue;
                }
                if (value == '/' && this.cursor + 1 < this.source.length()
                    && this.source.charAt(this.cursor + 1) == '/') {
                    this.cursor += 2;
                    this.skipLine();
                    continue;
                }
                return;
            }
        }

        private void skipLine() {
            while (this.cursor < this.source.length()
                && this.source.charAt(this.cursor) != '\n') {
                this.cursor++;
            }
        }

        private IllegalArgumentException error(String message) {
            int line = 1;
            for (int index = 0; index < this.cursor && index < this.source.length(); index++) {
                if (this.source.charAt(index) == '\n') {
                    line++;
                }
            }
            return new IllegalArgumentException(
                message + " in " + REGISTRY_FILE + " from pack '" + this.packId
                    + "' at line " + line
            );
        }

        private enum Type {
            WORD,
            STRING,
            OPEN,
            CLOSE,
            COLON,
            EOF
        }

        private record Token(Type type, String value) {
        }
    }
}
