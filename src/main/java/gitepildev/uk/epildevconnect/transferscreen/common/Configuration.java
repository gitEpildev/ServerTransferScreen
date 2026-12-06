package gitepildev.uk.epildevconnect.transferscreen.common;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;

// Validate all active files before replacing the current settings.
public record Configuration(boolean enabled, boolean initialJoin, boolean bridge, boolean standalone,
                            boolean worldChanges, int beforeTransferMs, int timeoutMs, int arrivalFallbackMs, int worldJoinGraceMs,
                            String brand, Map<Phase, Template> phases, Map<String, String> names,
                            List<Route> routes, Map<String, String> admin) {
    private static final MiniMessage MM = MiniMessage.builder().strict(true).build();
    private static final List<String> FILES = List.of("config.yml", "messages.yml", "servers.yml");
    private static final List<String> LANGUAGES = List.of("en", "nl", "de", "es", "zh", "pl");
    private static final List<String> ADMIN_KEYS = List.of("help", "denied", "player-only", "reloaded",
            "reload-failed", "invalid-preview", "unavailable");

    public record Template(String title, String subtitle, String actionBar, String chat,
                           int fadeInMs, int stayMs, int fadeOutMs) {
        List<String> text() { return List.of(title, subtitle, actionBar, chat); }
    }
    public record Route(Pattern from, Pattern to, boolean enabled, Map<Phase, Template> phases) {
        boolean matches(TransferContext context) {
            return from.matcher(context.from()).matches() && to.matcher(context.to()).matches();
        }
    }

    public static Configuration loadCompatible(Path directory, Path legacyDirectory) throws IOException {
        // Reuse the existing profile, including files needing repair.
        boolean hasCurrent = FILES.stream().anyMatch(name -> Files.exists(directory.resolve(name)));
        boolean hasLegacy = FILES.stream().anyMatch(name -> Files.exists(legacyDirectory.resolve(name)));
        return load(!hasCurrent && hasLegacy ? legacyDirectory : directory);
    }

    public static Configuration load(Path directory) throws IOException {
        Files.createDirectories(directory);
        for (String file : FILES) {
            Path target = directory.resolve(file);
            if (!Files.exists(target)) {
                try (var source = Configuration.class.getResourceAsStream("/defaults/" + file)) {
                    if (source == null) throw new IOException("Missing bundled default: " + file);
                    Files.copy(source, target);
                }
            }
        }
        Files.createDirectories(directory.resolve("languages"));
        for (String language : LANGUAGES) {
            Path target = directory.resolve("languages/" + language + ".yml");
            if (!Files.exists(target)) {
                try (var source = Configuration.class.getResourceAsStream("/languages/" + language + ".yml")) {
                    if (source == null) throw new IOException("Missing bundled language: " + language);
                    Files.copy(source, target);
                }
            }
        }
        var settings = read(directory.resolve("config.yml"));
        var messages = messages(directory, settings);
        var servers = read(directory.resolve("servers.yml"));
        String mode = string(settings, "bukkit-mode");
        if (!Set.of("proxy", "standalone").contains(mode)) throw invalid("bukkit-mode must be proxy or standalone");
        var phaseMap = new EnumMap<Phase, Template>(Phase.class);
        var phaseInput = section(messages, "phases");
        for (Phase phase : Phase.values()) {
            phaseMap.put(phase, template(section(phaseInput, phase.name().toLowerCase(Locale.ROOT)), null));
        }
        var names = stringMap(section(servers, "names"));
        var admin = stringMap(section(messages, "admin"));
        for (String key : ADMIN_KEYS) string(admin, key);
        Object routeInput = servers.get("routes");
        if (!(routeInput instanceof List<?> list) || list.size() > 200) throw invalid("routes must be a list of up to 200 routes");
        var routes = new ArrayList<Route>();
        for (Object raw : list) {
            var item = map(raw, "route");
            var overrides = section(item, "phases");
            var merged = new EnumMap<Phase, Template>(phaseMap);
            for (var entry : overrides.entrySet()) {
                Phase phase = Phase.valueOf(entry.getKey().toUpperCase(Locale.ROOT));
                merged.put(phase, template(map(entry.getValue(), "route phase"), phaseMap.get(phase)));
            }
            routes.add(new Route(glob(string(item, "from")), glob(string(item, "to")), bool(item, "enabled"), Map.copyOf(merged)));
        }
        var config = new Configuration(bool(settings, "enabled"), bool(settings, "initial-join"),
                bool(settings, "backend-bridge"), mode.equals("standalone"), bool(settings, "world-changes"),
                number(settings, "before-transfer-ms", 0, 2000), number(settings, "transfer-timeout-ms", 3000, 60000),
                number(settings, "arrival-fallback-ms", 100, 5000),
                settings.containsKey("world-join-grace-ms") ? number(settings, "world-join-grace-ms", 0, 10000) : 1500,
                string(messages, "brand"),
                Map.copyOf(phaseMap), names, List.copyOf(routes), admin);
        config.validateText();
        return config;
    }

    private static Map<String, Object> messages(Path directory, Map<String, Object> settings) throws IOException {
        String language = settings.containsKey("language") ? string(settings, "language") : "custom";
        if (language.equals("custom")) return read(directory.resolve("messages.yml"));
        if (!language.matches("[a-z]{2,3}(?:_[a-zA-Z]{2})?")) throw invalid("Invalid language code");
        Path selected = directory.resolve("languages/" + language + ".yml");
        if (!Files.isRegularFile(selected)) throw invalid("Missing language file: " + selected.getFileName());
        var result = merge(bundledLanguage("en"), read(directory.resolve("languages/en.yml")));
        if (!language.equals("en")) {
            if (LANGUAGES.contains(language)) result = merge(result, bundledLanguage(language));
            result = merge(result, read(selected));
        }
        return result;
    }

    private static Map<String, Object> bundledLanguage(String language) throws IOException {
        try (var source = Configuration.class.getResourceAsStream("/languages/" + language + ".yml")) {
            if (source == null) throw new IOException("Missing bundled language: " + language);
            return readYaml(new InputStreamReader(source, StandardCharsets.UTF_8), language + ".yml");
        }
    }

    // Keep explicit values so invalid overrides fail validation.
    private static Map<String, Object> merge(Map<String, Object> fallback, Map<String, Object> overrides) {
        var result = new LinkedHashMap<>(fallback);
        overrides.forEach((key, value) -> {
            Object previous = result.get(key);
            result.put(key, previous instanceof Map<?, ?> && value instanceof Map<?, ?>
                    ? merge(map(previous, key), map(value, key)) : value);
        });
        return result;
    }

    public Optional<Display> display(Phase phase, TransferContext context) {
        if (!enabled) return Optional.empty();
        Route route = routes.stream().filter(r -> r.matches(context)).findFirst().orElse(null);
        if (route != null && !route.enabled()) return Optional.empty();
        Template template = (route == null ? phases : route.phases()).get(phase);
        TagResolver resolver = placeholders(context);
        return Optional.of(new Display(parse(template.title(), resolver), parse(template.subtitle(), resolver),
                parse(template.actionBar(), resolver), parse(template.chat(), resolver),
                template.fadeInMs(), template.stayMs(), template.fadeOutMs()));
    }

    public Component adminMessage(String key, String command) {
        return MM.deserialize(admin.get(key), Placeholder.unparsed("command", command),
                Placeholder.component("brand", MM.deserialize(brand)));
    }

    private TagResolver placeholders(TransferContext context) {
        return TagResolver.resolver(Placeholder.unparsed("player", context.player()),
                Placeholder.unparsed("from_id", context.from()), Placeholder.unparsed("to_id", context.to()),
                Placeholder.component("from_server", serverName(context.from())),
                Placeholder.component("to_server", serverName(context.to())),
                Placeholder.unparsed("reason", context.reason()), Placeholder.component("brand", MM.deserialize(brand)));
    }

    private Component serverName(String id) {
        return names.containsKey(id) ? MM.deserialize(names.get(id)) : Component.text(id);
    }

    private static Component parse(String text, TagResolver resolver) {
        return text.isEmpty() ? Component.empty() : MM.deserialize(text, resolver);
    }

    private void validateText() {
        MM.deserialize(brand);
        names.values().forEach(MM::deserialize);
        admin.keySet().forEach(k -> adminMessage(k, "transferscreen"));
        TagResolver resolver = placeholders(new TransferContext("Player", "from", "to", "Reason"));
        phases.values().forEach(t -> t.text().forEach(text -> parse(text, resolver)));
        routes.forEach(r -> r.phases().values().forEach(t -> t.text().forEach(text -> parse(text, resolver))));
    }

    private static Map<String, Object> read(Path path) throws IOException {
        if (Files.size(path) > 262144) throw invalid(path.getFileName() + " exceeds 256 KiB");
        try (var reader = Files.newBufferedReader(path)) {
            return readYaml(reader, path.getFileName().toString());
        }
    }

    private static Map<String, Object> readYaml(Reader reader, String name) throws IOException {
        var options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        options.setMaxAliasesForCollections(0);
        options.setNestingDepthLimit(20);
        options.setCodePointLimit(262144);
        try {
            var result = map(new Yaml(new SafeConstructor(options)).load(reader), name);
            number(result, "schema-version", 1, 1);
            return result;
        } catch (RuntimeException ex) {
            throw new IOException(name + ": invalid configuration", ex);
        }
    }

    private static Template template(Map<String, Object> input, Template fallback) {
        return new Template(text(input, "title", fallback == null ? null : fallback.title()),
                text(input, "subtitle", fallback == null ? null : fallback.subtitle()),
                text(input, "action-bar", fallback == null ? null : fallback.actionBar()),
                text(input, "chat", fallback == null ? null : fallback.chat()),
                timing(input, "fade-in-ms", fallback == null ? null : fallback.fadeInMs()),
                timing(input, "stay-ms", fallback == null ? null : fallback.stayMs()),
                timing(input, "fade-out-ms", fallback == null ? null : fallback.fadeOutMs()));
    }

    private static String text(Map<String, Object> input, String key, String fallback) {
        return input.containsKey(key) || fallback == null ? string(input, key) : fallback;
    }
    private static int timing(Map<String, Object> input, String key, Integer fallback) {
        return input.containsKey(key) || fallback == null ? number(input, key, 0, 60000) : fallback;
    }
    private static Pattern glob(String glob) {
        return Pattern.compile(Arrays.stream(glob.split("\\*", -1)).map(Pattern::quote)
                .collect(java.util.stream.Collectors.joining(".*")));
    }
    private static Map<String, String> stringMap(Map<String, Object> map) {
        var result = new LinkedHashMap<String, String>();
        map.keySet().forEach(k -> result.put(k, string(map, k)));
        return Map.copyOf(result);
    }
    private static Map<String, Object> section(Map<String, Object> map, String key) { return map(map.get(key), key); }
    private static Map<String, Object> map(Object raw, String name) {
        if (!(raw instanceof Map<?, ?> values)) throw invalid(name + " must be a YAML mapping");
        var result = new LinkedHashMap<String, Object>();
        values.forEach((key, value) -> {
            if (!(key instanceof String text)) throw invalid(name + " keys must be strings");
            result.put(text, value);
        });
        return result;
    }
    private static String string(Map<String, ?> map, String key) {
        if (!(map.get(key) instanceof String text) || text.length() > 2048) throw invalid(key + " must be text of up to 2048 characters");
        return text;
    }
    private static boolean bool(Map<String, Object> map, String key) {
        if (!(map.get(key) instanceof Boolean value)) throw invalid(key + " must be true or false");
        return value;
    }
    private static int number(Map<String, Object> map, String key, int min, int max) {
        if (!(map.get(key) instanceof Integer value) || value < min || value > max) throw invalid(key + " must be an integer from " + min + " to " + max);
        return value;
    }
    private static IllegalArgumentException invalid(String message) { return new IllegalArgumentException(message); }
}
