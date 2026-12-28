package ol1v3.sodiumdensityculling.cull;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class DensityPlanTest {
    /** Fixed tiers (not the defaults, which may change): 16 blocks keep 10, 32 blocks keep 5. */
    private static final CullConfig CFG = new CullConfig(true, Arrays.asList(new CullConfig.Tier(16, 10), new CullConfig.Tier(32, 5)),
        true, true, true, CullConfig.DEFAULTS.excluded(), CullConfig.DEFAULTS.boundaryMargin(), CullConfig.DEFAULTS.updateTicks(), false);

    /** [n] entities of [type] spread over the 6x6 inside of a pen at section (0, -4, 0), ids from [firstId]. */
    private static List<DensityPlan.Candidate> pen(int firstId, int n, String type, double baseX) {
        List<DensityPlan.Candidate> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int id = firstId + i;
            out.add(new DensityPlan.Candidate(id, baseX + 1.5 + i % 5, -60, 1.5 + i / 5, type, DensityPlan.rank(id * 31L, id * 17L)));
        }
        return out;
    }

    private static int[] hide(DensityPlan plan, List<DensityPlan.Candidate> c, double camX) {
        return plan.compute(c, camX, -60, 4.5, CFG).sorted();
    }

    @Test
    void tiersByDistance() {
        List<DensityPlan.Candidate> sheep = pen(1, 20, "minecraft:sheep", 0);
        assertEquals(0, hide(new DensityPlan(), sheep, 4).length, "same section: nothing hidden");
        assertEquals(0, hide(new DensityPlan(), sheep, -12).length, "neighbouring section: nothing hidden");
        assertEquals(10, hide(new DensityPlan(), sheep, -24).length, "one section between: 16 blocks, keep 10");
        assertEquals(15, hide(new DensityPlan(), sheep, -40).length, "two sections between: 32 blocks, keep 5");
        assertEquals(0, hide(new DensityPlan(), pen(1, 10, "minecraft:sheep", 0), -24).length, "at the cap: nothing hidden");
    }

    @Test
    void farTierKeepsASubsetOfTheNearTier() {
        List<DensityPlan.Candidate> sheep = pen(1, 20, "minecraft:sheep", 0);
        List<Integer> near = keptIds(sheep, hide(new DensityPlan(), sheep, -24));
        List<Integer> far = keptIds(sheep, hide(new DensityPlan(), sheep, -40));
        assertEquals(10, near.size());
        assertEquals(5, far.size());
        assertTrue(near.containsAll(far), "stepping back a tier only removes entities: " + near + " / " + far);
    }

    @Test
    void sameAnswerWhateverTheOrder() {
        List<DensityPlan.Candidate> sheep = pen(1, 20, "minecraft:sheep", 0);
        int[] first = hide(new DensityPlan(), sheep, -24);
        Random r = new Random(7);
        for (int i = 0; i < 20; i++) {
            List<DensityPlan.Candidate> shuffled = new ArrayList<>(sheep);
            Collections.shuffle(shuffled, r);
            assertArrayEquals(first, hide(new DensityPlan(), shuffled, -24));
        }
    }

    @Test
    void movingInsideTheSectionOrTheCameraSectionChangesNothing() {
        DensityPlan plan = new DensityPlan();
        List<DensityPlan.Candidate> sheep = pen(1, 20, "minecraft:sheep", 0);
        int[] first = hide(plan, sheep, -24);
        // the animals walk around inside the pen
        List<DensityPlan.Candidate> moved = new ArrayList<>();
        for (DensityPlan.Candidate c : sheep) {
            moved.add(new DensityPlan.Candidate(c.id(), 7 - (c.x() - 1), c.y(), 7 - (c.z() - 1), c.group(), c.rank()));
        }
        assertArrayEquals(first, hide(plan, moved, -24));
        // the camera moves but stays in its section (-32..-17)
        assertArrayEquals(first, hide(plan, moved, -18.5));
        assertArrayEquals(first, hide(plan, moved, -31.9));
    }

    @Test
    void bordersAreSticky() {
        DensityPlan plan = new DensityPlan();
        List<DensityPlan.Candidate> sheep = new ArrayList<>(pen(1, 20, "minecraft:sheep", 0));
        int[] first = hide(plan, sheep, -40);
        // one kept sheep steps 1.5 blocks over the section border (x 16 -> 17.5): still counts for its old section
        int keptId = keptIds(sheep, first).get(0);
        DensityPlan.Candidate c = sheep.get(keptId - 1);
        sheep.set(keptId - 1, new DensityPlan.Candidate(c.id(), 17.5, c.y(), c.z(), c.group(), c.rank()));
        assertArrayEquals(first, hide(plan, sheep, -40));
        // 3 blocks over (more than boundary_margin 2): it now belongs to the next section; the pen promotes another
        sheep.set(keptId - 1, new DensityPlan.Candidate(c.id(), 19.5, c.y(), c.z(), c.group(), c.rank()));
        assertEquals(14, hide(plan, sheep, -40).length, "19 left in the pen keep 5, the stray one is alone");
    }

    @Test
    void typesAreCountedSeparately() {
        List<DensityPlan.Candidate> mixed = new ArrayList<>(pen(1, 15, "minecraft:sheep", 0));
        mixed.addAll(pen(100, 15, "minecraft:cow", 0));
        assertEquals(10, hide(new DensityPlan(), mixed, -24).length, "15 sheep keep 10, 15 cows keep 10");
        CullConfig together = new CullConfig(true, CFG.tiers(), false, true, true, CFG.excluded(), 2, 2, false);
        List<DensityPlan.Candidate> untyped = new ArrayList<>();
        for (DensityPlan.Candidate c : mixed) untyped.add(new DensityPlan.Candidate(c.id(), c.x(), c.y(), c.z(), "", c.rank()));
        assertEquals(20, new DensityPlan().compute(untyped, -24, -60, 4.5, together).size(), "30 together keep 10");
    }

    @Test
    void disabledOrNoTiersHidesNothing() {
        List<DensityPlan.Candidate> sheep = pen(1, 50, "minecraft:sheep", 0);
        assertEquals(0, new DensityPlan().compute(sheep, -100, -60, 4.5, CFG.withEnabled(false)).size());
        CullConfig noTiers = new CullConfig(true, Collections.emptyList(), true, true, true, CFG.excluded(), 2, 2, false);
        assertEquals(0, new DensityPlan().compute(sheep, -100, -60, 4.5, noTiers).size());
    }

    @Test
    void sectionPackingRoundTrips() {
        for (int[] s : new int[][] {{0, -4, 0}, {-1, 19, 7}, {123456, -2048, -654321}}) {
            long p = DensityPlan.pack(s[0], s[1], s[2]);
            assertEquals(s[0], DensityPlan.sx(p));
            assertEquals(s[1], DensityPlan.sy(p));
            assertEquals(s[2], DensityPlan.sz(p));
        }
        assertEquals(16.0, DensityPlan.gap(DensityPlan.pack(0, 0, 0), DensityPlan.pack(-2, 0, 0)));
        assertEquals(0.0, DensityPlan.gap(DensityPlan.pack(0, 0, 0), DensityPlan.pack(1, 1, 1)));
    }

    private static List<Integer> keptIds(List<DensityPlan.Candidate> all, int[] hidden) {
        List<Integer> kept = new ArrayList<>();
        for (DensityPlan.Candidate c : all) if (java.util.Arrays.binarySearch(hidden, c.id()) < 0) kept.add(c.id());
        return kept;
    }
}
