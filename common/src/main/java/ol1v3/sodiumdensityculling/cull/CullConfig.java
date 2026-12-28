package ol1v3.sodiumdensityculling.cull;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

/**
 * The settings, in {@code config/sodium_density_culling.properties}: a plain Java properties file, so there is no
 * config library to depend on and nothing the loaders handle differently.
 *
 * <p>Robustness rules: a missing file is created with every setting and its explanation; a value that doesn't parse is
 * reported and its default used, while the line is left alone for the player to fix; settings missing from an older
 * file are appended (with their explanation) without touching the rest; unknown keys are reported. The file is
 * re-read when it changes, so values can be tuned in game. No Minecraft classes (unit tested).
 */
public final class CullConfig {
    private final boolean enabled;
    private final List<Tier> tiers;
    private final boolean perType;
    private final boolean onlyLiving;
    private final boolean keepNamed;
    private final Set<String> excluded;
    private final double boundaryMargin;
    private final int updateTicks;
    private final boolean debug;

    public CullConfig(boolean enabled, List<Tier> tiers, boolean perType, boolean onlyLiving, boolean keepNamed,
                      Set<String> excluded, double boundaryMargin, int updateTicks, boolean debug) {
        this.enabled = enabled;
        this.tiers = tiers;
        this.perType = perType;
        this.onlyLiving = onlyLiving;
        this.keepNamed = keepNamed;
        this.excluded = excluded;
        this.boundaryMargin = boundaryMargin;
        this.updateTicks = updateTicks;
        this.debug = debug;
    }

    public boolean enabled() {
        return enabled;
    }

    public List<Tier> tiers() {
        return tiers;
    }

    public boolean perType() {
        return perType;
    }

    public boolean onlyLiving() {
        return onlyLiving;
    }

    public boolean keepNamed() {
        return keepNamed;
    }

    public Set<String> excluded() {
        return excluded;
    }

    public double boundaryMargin() {
        return boundaryMargin;
    }

    public int updateTicks() {
        return updateTicks;
    }

    public boolean debug() {
        return debug;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof CullConfig && toValues().equals(((CullConfig) o).toValues());
    }

    @Override
    public int hashCode() {
        return toValues().hashCode();
    }

    @Override
    public String toString() {
        return toValues().toString();
    }

    /** At {@code distance} blocks and farther, draw at most {@code max} entities per group. */
    public static final class Tier {
        private final double distance;
        private final int max;

        public Tier(double distance, int max) {
            this.distance = distance;
            this.max = max;
        }

        public double distance() {
            return distance;
        }

        public int max() {
            return max;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Tier && ((Tier) o).distance == distance && ((Tier) o).max == max;
        }

        @Override
        public int hashCode() {
            return 31 * Double.hashCode(distance) + max;
        }

        @Override
        public String toString() {
            return Fields.fmt(distance) + ":" + max;
        }
    }

    /** The tier presets of {@link Mode}; HIGH is the default. */
    public static final List<Tier> HIGH_TIERS = Arrays.asList(new Tier(16, 8), new Tier(32, 4), new Tier(64, 2));
    public static final List<Tier> LOW_TIERS = Arrays.asList(new Tier(16, 6), new Tier(32, 2), new Tier(64, 1));

    /**
     * {@code enabled} and {@code tiers} as one setting: OFF is enabled=false, LOW and HIGH are
     * the presets, CUSTOM is any other tiers from the file (kept as they are).
     */
    public enum Mode { OFF, LOW, HIGH, CUSTOM }

    public static final CullConfig DEFAULTS = new CullConfig(true, HIGH_TIERS, true, true, true,
        Collections.singleton("minecraft:armor_stand"), 2.0, 2, false);

    private static final class Key {
        private final String name, defaultValue, help;

        Key(String name, String defaultValue, String help) {
            this.name = name;
            this.defaultValue = defaultValue;
            this.help = help;
        }

        String name() {
            return name;
        }

        String defaultValue() {
            return defaultValue;
        }

        String help() {
            return help;
        }
    }

    private static final List<Key> KEYS = Arrays.asList(
        new Key("enabled", "true", "Turn the culling on or off."),
        new Key("tiers", "16:8, 32:4, 64:2",
            "Distance tiers as distance:max pairs. A group of entities whose 16x16x16 section is at least `distance` blocks\n"
                + "from the section you are in draws at most `max` of them; the farthest tier that applies wins.\n"
                + "The distance is measured between sections, so it only changes when you cross into another section.\n"
                + "Presets : high 16:8, 32:4, 64:2; low 16:6, 32:2, 64:1"),
        new Key("per_type", "true", "Count each entity type separately (a cow in a sheep pen never hides because of the sheep)."),
        new Key("only_living", "true", "Only cull living entities (animals, mobs). false: also item frames, dropped items, minecarts..."),
        new Key("keep_named", "true", "Never cull entities with a name tag."),
        new Key("excluded_entities", "minecraft:armor_stand", "Entity ids that are never culled, comma separated. Players never are."),
        new Key("boundary_margin", "2.0",
            "Blocks an entity may stray outside its section before it counts for the neighbouring one (stops entities on a\n"
                + "section border from switching groups back and forth). 0 to 8."),
        new Key("update_ticks", "2", "How often the hidden set is recomputed, in game ticks (20 per second). 1 to 20."),
        new Key("debug", "false", "Log how many entities are hidden every 5 seconds."));

    /** Max entities to draw at [gap] blocks, or -1 for no limit. */
    public int capAt(double gap) {
        int cap = -1;
        for (Tier t : tiers) if (gap >= t.distance()) cap = t.max();
        return cap;
    }

    public CullConfig withEnabled(boolean on) {
        return new CullConfig(on, tiers, perType, onlyLiving, keepNamed, excluded, boundaryMargin, updateTicks, debug);
    }

    public Mode mode() {
        if (!enabled) return Mode.OFF;
        if (tiers.equals(HIGH_TIERS)) return Mode.HIGH;
        if (tiers.equals(LOW_TIERS)) return Mode.LOW;
        return Mode.CUSTOM;
    }

    /** OFF keeps the tiers (so turning back on restores custom ones); CUSTOM keeps them and turns the culling on. */
    public CullConfig withMode(Mode mode) {
        List<Tier> t = mode == Mode.HIGH ? HIGH_TIERS : mode == Mode.LOW ? LOW_TIERS : tiers;
        return new CullConfig(mode != Mode.OFF, t, perType, onlyLiving, keepNamed, excluded, boundaryMargin, updateTicks, debug);
    }

    public CullConfig withPerType(boolean v) {
        return new CullConfig(enabled, tiers, v, onlyLiving, keepNamed, excluded, boundaryMargin, updateTicks, debug);
    }

    public CullConfig withOnlyLiving(boolean v) {
        return new CullConfig(enabled, tiers, perType, v, keepNamed, excluded, boundaryMargin, updateTicks, debug);
    }

    public CullConfig withKeepNamed(boolean v) {
        return new CullConfig(enabled, tiers, perType, onlyLiving, v, excluded, boundaryMargin, updateTicks, debug);
    }

    public CullConfig withExcluded(Set<String> v) {
        return new CullConfig(enabled, tiers, perType, onlyLiving, keepNamed, Collections.unmodifiableSet(new LinkedHashSet<>(v)), boundaryMargin, updateTicks, debug);
    }

    public CullConfig withBoundaryMargin(double v) {
        return new CullConfig(enabled, tiers, perType, onlyLiving, keepNamed, excluded, v, updateTicks, debug);
    }

    /** Every setting as it is written in the file (the inverse of {@link #parse}). */
    public Map<String, String> toValues() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("enabled", Boolean.toString(enabled));
        m.put("tiers", formatTiers(tiers));
        m.put("per_type", Boolean.toString(perType));
        m.put("only_living", Boolean.toString(onlyLiving));
        m.put("keep_named", Boolean.toString(keepNamed));
        m.put("excluded_entities", formatIds(excluded));
        m.put("boundary_margin", Double.toString(boundaryMargin));
        m.put("update_ticks", Integer.toString(updateTicks));
        m.put("debug", Boolean.toString(debug));
        return m;
    }

    /** The settings whose written value differs between this and [other]: what to write to go from this to [other]. */
    public Map<String, String> changesTo(CullConfig other) {
        Map<String, String> mine = toValues(), changed = new LinkedHashMap<>();
        other.toValues().forEach((k, v) -> {
            if (!v.equals(mine.get(k))) changed.put(k, v);
        });
        return changed;
    }

    public static String formatTiers(List<Tier> tiers) {
        StringBuilder b = new StringBuilder();
        for (Tier t : tiers) {
            if (b.length() > 0) b.append(", ");
            b.append(Fields.fmt(t.distance())).append(':').append(t.max());
        }
        return b.toString();
    }

    /** Sorted, comma separated. */
    public static String formatIds(Set<String> ids) {
        return String.join(", ", new TreeSet<>(ids));
    }

    /** "villager, mymod:thing" as a set of namespaced ids. */
    public static Set<String> parseIds(String text) {
        Set<String> out = new LinkedHashSet<>();
        for (String part : text.split(",")) {
            String id = part.trim().toLowerCase(Locale.ROOT);
            if (id.isEmpty()) continue;
            out.add(id.contains(":") ? id : "minecraft:" + id);
        }
        return Collections.unmodifiableSet(out);
    }

    /**
     * [text] (a settings file) with the given settings set: each one's {@code key=value} line is replaced in place,
     * keeping comments and every other line; a setting the file lacks is appended with its explanation.
     */
    public static String withValues(String text, Map<String, String> values) {
        List<String> lines = new ArrayList<>(Arrays.asList(text.split("\n", -1)));
        Set<String> done = new LinkedHashSet<>();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i), trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("!")) continue;
            int sep = firstSeparator(trimmed);
            String key = (sep < 0 ? trimmed : trimmed.substring(0, sep)).trim();
            if (!values.containsKey(key) || done.contains(key)) continue;
            String eol = line.endsWith("\r") ? "\r" : "";
            // a value continued on the next lines (a trailing backslash) is replaced as a whole
            while (continues(line) && i + 1 < lines.size()) line = lines.remove(i + 1);
            lines.set(i, key + "=" + values.get(key) + eol);
            done.add(key);
        }
        StringBuilder out = new StringBuilder(String.join("\n", lines));
        for (Key k : KEYS) {
            if (!values.containsKey(k.name()) || done.contains(k.name())) continue;
            if (out.length() > 0 && out.charAt(out.length() - 1) != '\n') out.append('\n');
            out.append(entry(k).replace(k.name() + "=" + k.defaultValue() + "\n", k.name() + "=" + values.get(k.name()) + "\n"));
        }
        return out.toString();
    }

    private static final char BACKSLASH = 92;

    private static boolean continues(String line) {
        String s = line.endsWith("\r") ? line.substring(0, line.length() - 1) : line;
        int n = 0;
        while (n < s.length() && s.charAt(s.length() - 1 - n) == BACKSLASH) n++;
        return n % 2 == 1;
    }

    private static int firstSeparator(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '=' || c == ':' || Character.isWhitespace(c)) return i;
        }
        return -1;
    }

    /** Parsed settings plus what was wrong with the text, one message per problem. */
    public static final class Parsed {
        private final CullConfig config;
        private final List<String> problems, missingKeys;

        Parsed(CullConfig config, List<String> problems, List<String> missingKeys) {
            this.config = config;
            this.problems = problems;
            this.missingKeys = missingKeys;
        }

        public CullConfig config() {
            return config;
        }

        public List<String> problems() {
            return problems;
        }

        public List<String> missingKeys() {
            return missingKeys;
        }
    }

    public static Parsed parse(String text) {
        Properties p = new Properties();
        List<String> problems = new ArrayList<>();
        try {
            p.load(new StringReader(text));
        } catch (IOException | IllegalArgumentException e) {
            problems.add("cannot read the file (" + e.getMessage() + "), using all defaults");
            p = new Properties();
        }
        List<String> missing = new ArrayList<>();
        for (Key k : KEYS) if (!p.containsKey(k.name())) missing.add(k.name());
        for (String name : p.stringPropertyNames()) {
            if (KEYS.stream().noneMatch(k -> k.name().equals(name))) problems.add("unknown setting '" + name + "' ignored");
        }
        Fields r = new Fields(p, problems);
        boolean enabled = r.bool("enabled");
        List<Tier> tiers = r.tiers("tiers");
        boolean perType = r.bool("per_type");
        boolean onlyLiving = r.bool("only_living");
        boolean keepNamed = r.bool("keep_named");
        Set<String> excluded = r.ids("excluded_entities");
        double margin = r.decimal("boundary_margin", 0, 8);
        int updateTicks = (int) r.decimal("update_ticks", 1, 20);
        boolean debug = r.bool("debug");
        return new Parsed(new CullConfig(enabled, tiers, perType, onlyLiving, keepNamed, excluded, margin, updateTicks, debug), problems, missing);
    }

    static String read(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    static void write(Path file, String text) throws IOException {
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }

    /** The whole file with every setting at its default, with explanations. */
    public static String defaultFile() {
        StringBuilder b = new StringBuilder("# Sodium Density Culling settings. Changes are picked up while the game runs.\n");
        for (Key k : KEYS) b.append(entry(k));
        return b.toString();
    }

    private static String entry(Key k) {
        return "\n# " + k.help().replace("\n", "\n# ") + "\n# default: " + k.defaultValue() + "\n" + k.name() + "=" + k.defaultValue() + "\n";
    }

    /**
     * Reads [file], creating it or appending missing settings as needed. Never throws: on any trouble the defaults are
     * used and the problem is in {@link Parsed#problems()}.
     */
    public static Parsed load(Path file) {
        try {
            if (!Files.exists(file)) {
                if (file.getParent() != null) Files.createDirectories(file.getParent());
                write(file, defaultFile());
            }
            Parsed parsed = parse(read(file));
            if (!parsed.missingKeys().isEmpty()) {
                StringBuilder add = new StringBuilder("\n# Added by a newer version of the mod:\n");
                for (Key k : KEYS) if (parsed.missingKeys().contains(k.name())) add.append(entry(k));
                write(file, read(file) + add);
            }
            return parsed;
        } catch (IOException | RuntimeException e) {
            return new Parsed(DEFAULTS, Collections.singletonList("cannot use " + file + " (" + e + "), using defaults"), Collections.emptyList());
        }
    }

    private static final class Fields {
        private final Properties p;
        private final List<String> problems;

        Fields(Properties p, List<String> problems) {
            this.p = p;
            this.problems = problems;
        }

        private String raw(String key) {
            String v = p.getProperty(key);
            return v == null ? KEYS.stream().filter(k -> k.name().equals(key)).findFirst().get().defaultValue() : v.trim();
        }

        private String fallback(String key, String why) {
            String def = KEYS.stream().filter(k -> k.name().equals(key)).findFirst().get().defaultValue();
            problems.add(key + ": " + why + ", using the default " + def);
            return def;
        }

        boolean bool(String key) {
            String v = raw(key).toLowerCase(Locale.ROOT);
            if (v.equals("true") || v.equals("false")) return Boolean.parseBoolean(v);
            return Boolean.parseBoolean(fallback(key, "'" + v + "' is not true or false"));
        }

        double decimal(String key, double min, double max) {
            String v = raw(key);
            try {
                double d = Double.parseDouble(v);
                if (d >= min && d <= max && !Double.isNaN(d)) return d;
                return Double.parseDouble(fallback(key, v + " is outside " + fmt(min) + " to " + fmt(max)));
            } catch (NumberFormatException e) {
                return Double.parseDouble(fallback(key, "'" + v + "' is not a number"));
            }
        }

        List<Tier> tiers(String key) {
            String v = raw(key);
            List<Tier> out = parseTiers(v);
            if (out == null) out = parseTiers(fallback(key, "'" + v + "' is not a list of distance:max pairs (like 16:8, 32:4)"));
            return out;
        }

        Set<String> ids(String key) {
            return parseIds(raw(key));
        }

        private static String fmt(double d) {
            return d == Math.rint(d) ? Long.toString((long) d) : Double.toString(d);
        }
    }

    /** "16:8, 32:4" sorted by distance; an empty string means no tiers (nothing culled); null when malformed. */
    static List<Tier> parseTiers(String text) {
        List<Tier> out = new ArrayList<>();
        for (String part : text.split(",")) {
            String s = part.trim();
            if (s.isEmpty()) continue;
            String[] dm = s.split(":");
            if (dm.length != 2) return null;
            try {
                double d = Double.parseDouble(dm[0].trim());
                int m = Integer.parseInt(dm[1].trim());
                if (d < 0 || m < 0 || Double.isNaN(d)) return null;
                out.add(new Tier(d, m));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        out.sort(Comparator.comparingDouble(Tier::distance));
        return Collections.unmodifiableList(out);
    }
}
