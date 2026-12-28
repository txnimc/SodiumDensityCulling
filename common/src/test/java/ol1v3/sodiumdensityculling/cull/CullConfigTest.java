package ol1v3.sodiumdensityculling.cull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class CullConfigTest {
    private static java.util.Map<String, String> map(String... pairs) {
        java.util.Map<String, String> m = new java.util.LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) m.put(pairs[i], pairs[i + 1]);
        return m;
    }

    @Test
    void defaultFileParsesToTheDefaults() {
        CullConfig.Parsed p = CullConfig.parse(CullConfig.defaultFile());
        assertEquals(CullConfig.DEFAULTS, p.config());
        assertTrue(p.problems().isEmpty(), p.problems().toString());
        assertTrue(p.missingKeys().isEmpty());
    }

    @Test
    void tiersAreSortedAndCapsPicked() {
        CullConfig c = CullConfig.parse("tiers = 64:2, 16:10,32:5\n").config();
        assertEquals(Arrays.asList(new CullConfig.Tier(16, 10), new CullConfig.Tier(32, 5), new CullConfig.Tier(64, 2)), c.tiers());
        assertEquals(-1, c.capAt(0));
        assertEquals(-1, c.capAt(15.9));
        assertEquals(10, c.capAt(16));
        assertEquals(5, c.capAt(45));
        assertEquals(2, c.capAt(1000));
        assertTrue(CullConfig.parse("tiers=\n").config().tiers().isEmpty(), "empty: no culling");
    }

    @Test
    void badValuesFallBackAndAreReported() {
        CullConfig.Parsed p = CullConfig.parse("enabled=yes\ntiers=16-10\nboundary_margin=99\nupdate_ticks=abc\nmystery=1\n");
        assertEquals(CullConfig.DEFAULTS.enabled(), p.config().enabled());
        assertEquals(CullConfig.DEFAULTS.tiers(), p.config().tiers());
        assertEquals(2.0, p.config().boundaryMargin());
        assertEquals(2, p.config().updateTicks());
        assertEquals(5, p.problems().size(), p.problems().toString());
        assertTrue(p.problems().stream().anyMatch(s -> s.contains("mystery")));
    }

    @Test
    void entityIdsGetANamespace() {
        CullConfig c = CullConfig.parse("excluded_entities= Villager, minecraft:armor_stand ,,mymod:thing\n").config();
        assertEquals(new java.util.HashSet<>(Arrays.asList("minecraft:villager", "minecraft:armor_stand", "mymod:thing")), c.excluded());
    }

    @Test
    void loadCreatesTheFileAndAppendsMissingSettings() throws Exception {
        Path dir = Files.createTempDirectory("sdc");
        Path f = dir.resolve("sub/sodium_density_culling.properties");
        CullConfig.Parsed first = CullConfig.load(f);
        assertEquals(CullConfig.DEFAULTS, first.config());
        assertEquals(CullConfig.HIGH_TIERS, first.config().tiers());
        assertTrue(CullConfig.read(f).contains("tiers=16:8, 32:4, 64:2"));

        CullConfig.write(f, "# mine\ntiers=24:8\n");
        CullConfig.Parsed second = CullConfig.load(f);
        assertEquals(Arrays.asList(new CullConfig.Tier(24, 8)), second.config().tiers());
        String text = CullConfig.read(f);
        assertTrue(text.startsWith("# mine\ntiers=24:8\n"), "the player's lines stay as they were");
        assertTrue(text.contains("enabled=true") && text.contains("update_ticks=2"), "missing settings were appended");
        assertFalse(CullConfig.load(f).problems().stream().anyMatch(s -> s.contains("unknown")));
        assertTrue(CullConfig.load(f).missingKeys().isEmpty());
    }

    @Test
    void modeMergesEnabledAndTiers() {
        CullConfig d = CullConfig.DEFAULTS;
        assertEquals(CullConfig.Mode.HIGH, d.mode(), "the default is the HIGH preset");
        assertEquals(Arrays.asList(new CullConfig.Tier(16, 6), new CullConfig.Tier(32, 2), new CullConfig.Tier(64, 1)),
            d.withMode(CullConfig.Mode.LOW).tiers());
        assertEquals(CullConfig.Mode.LOW, d.withMode(CullConfig.Mode.LOW).mode());
        assertEquals(CullConfig.Mode.HIGH, d.withMode(CullConfig.Mode.LOW).withMode(CullConfig.Mode.HIGH).mode());

        CullConfig off = d.withMode(CullConfig.Mode.OFF);
        assertFalse(off.enabled());
        assertEquals(CullConfig.Mode.OFF, off.mode());
        assertEquals(CullConfig.HIGH_TIERS, off.tiers(), "OFF keeps the tiers");

        CullConfig custom = CullConfig.parse("tiers=24:8\n").config();
        assertEquals(CullConfig.Mode.CUSTOM, custom.mode());
        CullConfig back = custom.withMode(CullConfig.Mode.OFF).withMode(CullConfig.Mode.CUSTOM);
        assertTrue(back.enabled());
        assertEquals(Arrays.asList(new CullConfig.Tier(24, 8)), back.tiers(), "OFF then CUSTOM restores the custom tiers");
        assertEquals(CullConfig.Mode.CUSTOM, CullConfig.parse("tiers=16:8, 32:4, 64:3\n").config().mode());
        assertEquals(CullConfig.Mode.HIGH, CullConfig.parse("tiers=64:2,32:4,16:8\n").config().mode(), "order doesn't matter");
    }

    @Test
    void valuesRoundTripThroughTheFile() {
        CullConfig c = CullConfig.DEFAULTS.withMode(CullConfig.Mode.LOW).withPerType(false).withOnlyLiving(false)
            .withKeepNamed(false).withExcluded(new java.util.HashSet<>(Arrays.asList("minecraft:villager", "mymod:thing"))).withBoundaryMargin(3.5);
        String text = CullConfig.withValues(CullConfig.defaultFile(), c.toValues());
        CullConfig.Parsed p = CullConfig.parse(text);
        assertEquals(c, p.config());
        assertTrue(p.problems().isEmpty(), p.problems().toString());
        assertTrue(text.contains("tiers=16:6, 32:2, 64:1\n"));
        assertTrue(text.contains("excluded_entities=minecraft:villager, mymod:thing\n"), "ids are sorted");
    }

    @Test
    void changesToListsOnlyWhatDiffers() {
        CullConfig d = CullConfig.DEFAULTS;
        assertTrue(d.changesTo(d).isEmpty());
        assertEquals(map("tiers", "16:6, 32:2, 64:1"), d.changesTo(d.withMode(CullConfig.Mode.LOW)));
        assertEquals(map("enabled", "false"), d.changesTo(d.withMode(CullConfig.Mode.OFF)));
        assertEquals(map("boundary_margin", "0.5"), d.changesTo(d.withBoundaryMargin(0.5)));
    }

    @Test
    void withValuesKeepsTheRestOfTheFile() {
        String file = "# my notes\r\nenabled = true\r\n! old style comment\r\ntiers : 24:8, \\\r\n   48:2\r\nper_type=false\r\n";
        String out = CullConfig.withValues(file, map("tiers", "16:6, 32:2, 64:1", "keep_named", "false"));
        assertEquals("# my notes\r\nenabled = true\r\n! old style comment\r\ntiers=16:6, 32:2, 64:1\r\nper_type=false\r\n"
            + "\n# Never cull entities with a name tag.\n# default: true\nkeep_named=false\n", out);
        CullConfig c = CullConfig.parse(out).config();
        assertEquals(CullConfig.LOW_TIERS, c.tiers());
        assertFalse(c.perType());
        assertFalse(c.keepNamed());
        // a commented-out setting is not the setting
        assertEquals("#tiers=1:1\ntiers=16:6, 32:2, 64:1\n", CullConfig.withValues("#tiers=1:1\ntiers=24:8\n", map("tiers", "16:6, 32:2, 64:1")));
    }
}
