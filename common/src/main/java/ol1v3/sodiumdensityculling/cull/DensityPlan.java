package ol1v3.sodiumdensityculling.cull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Decides which entities not to draw. No Minecraft classes: {@link DensityCuller} feeds it the eligible entities each
 * update and it returns the ids to hide. Unit tested in src/test.
 *
 * <ol>
 *   <li><b>Groups.</b> Every entity belongs to a 16x16x16 section, and with {@code per_type} only entities of the same
 *       type share a group (a cow in a sheep pen is never hidden because of the sheep).</li>
 *   <li><b>Sticky sections.</b> An entity keeps the section it was assigned until it is more than
 *       {@code boundary_margin} blocks outside it, so an animal pacing along a section border doesn't jump between
 *       groups (and make another one pop in and out) every few ticks.</li>
 *   <li><b>Distance tiers from section to section.</b> The distance is the gap between the camera's section and the
 *       group's section (0 for the same or a neighbouring section; 16 for one section in between...). It only changes
 *       when the camera crosses into another section, and every entity in a capped group is at least that far away.</li>
 *   <li><b>Stable choice.</b> In a group over its cap, the entities with the lowest rank (a hash of the UUID) are kept.
 *       The same input gives the same answer in every frame, whatever order the entities come in, and the 5 kept at the
 *       far tier are always among the 10 kept at the near tier, so stepping back a tier only removes animals.</li>
 * </ol>
 * Recomputing from scratch is cheap and can't go stale, so there's no cache to invalidate: it is the "list of hidden
 * entities" that only changes when the camera's section or a group's membership changes.
 */
public final class DensityPlan {
    /** One entity that may be hidden. {@code group}: its type id (or "" when not grouping by type). */
    public static final class Candidate {
        private final int id;
        private final double x, y, z;
        private final String group;
        private final long rank;

        public Candidate(int id, double x, double y, double z, String group, long rank) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.z = z;
            this.group = group;
            this.rank = rank;
        }

        public int id() {
            return id;
        }

        public double x() {
            return x;
        }

        public double y() {
            return y;
        }

        public double z() {
            return z;
        }

        public String group() {
            return group;
        }

        public long rank() {
            return rank;
        }
    }

    private static final class GroupKey {
        private final long section;
        private final String group;

        GroupKey(long section, String group) {
            this.section = section;
            this.group = group;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof GroupKey && ((GroupKey) o).section == section && ((GroupKey) o).group.equals(group);
        }

        @Override
        public int hashCode() {
            return 31 * Long.hashCode(section) + group.hashCode();
        }
    }

    private static final Comparator<Candidate> ORDER = Comparator.comparingLong(Candidate::rank).thenComparingInt(Candidate::id);

    private Map<Integer, Long> assigned = new HashMap<>();
    private int lastGroups, lastCrowded;

    public IntHashSet compute(List<Candidate> candidates, double camX, double camY, double camZ, CullConfig config) {
        if (!config.enabled() || config.tiers().isEmpty()) {
            assigned = new HashMap<>();
            lastGroups = lastCrowded = 0;
            return new IntHashSet();
        }
        Map<Integer, Long> next = new HashMap<>(candidates.size() * 2);
        Map<GroupKey, List<Candidate>> groups = new HashMap<>();
        double margin = config.boundaryMargin();
        for (Candidate c : candidates) {
            Long kept = assigned.get(c.id());
            long section = kept != null && inside(kept, c, margin) ? kept : sectionOf(c.x(), c.y(), c.z());
            next.put(c.id(), section);
            groups.computeIfAbsent(new GroupKey(section, c.group()), k -> new ArrayList<>()).add(c);
        }
        assigned = next;

        long camera = sectionOf(camX, camY, camZ);
        IntHashSet hidden = new IntHashSet(64);
        int crowded = 0;
        for (Map.Entry<GroupKey, List<Candidate>> e : groups.entrySet()) {
            List<Candidate> members = e.getValue();
            int cap = config.capAt(gap(camera, e.getKey().section));
            if (cap < 0 || members.size() <= cap) continue;
            crowded++;
            members.sort(ORDER);
            for (int i = cap; i < members.size(); i++) hidden.add(members.get(i).id());
        }
        lastGroups = groups.size();
        lastCrowded = crowded;
        return hidden;
    }

    public int lastGroups() {
        return lastGroups;
    }

    public int lastCrowdedGroups() {
        return lastCrowded;
    }

    /** The shortest distance in blocks between any two points of two sections: 0 when they touch. */
    public static double gap(long a, long b) {
        double dx = axisGap(sx(a), sx(b)), dy = axisGap(sy(a), sy(b)), dz = axisGap(sz(a), sz(b));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static double axisGap(int a, int b) {
        return Math.max(Math.abs(a - b) - 1, 0) * 16.0;
    }

    private static boolean inside(long section, Candidate c, double margin) {
        return inAxis(c.x(), sx(section), margin) && inAxis(c.y(), sy(section), margin) && inAxis(c.z(), sz(section), margin);
    }

    private static boolean inAxis(double v, int s, double margin) {
        return v >= s * 16.0 - margin && v < s * 16.0 + 16.0 + margin;
    }

    // sections packed like Minecraft's SectionPos: 22 bits x, 22 bits z, 20 bits y

    public static long sectionOf(double x, double y, double z) {
        return pack((int) Math.floor(x) >> 4, (int) Math.floor(y) >> 4, (int) Math.floor(z) >> 4);
    }

    public static long pack(int x, int y, int z) {
        return ((long) (x & 0x3FFFFF) << 42) | ((long) (z & 0x3FFFFF) << 20) | (y & 0xFFFFF);
    }

    static int sx(long s) {
        return (int) (s >> 42);
    }

    static int sz(long s) {
        return (int) (s << 22 >> 42);
    }

    static int sy(long s) {
        return (int) (s << 44 >> 44);
    }

    /** A well-mixed, stable ordering key from a UUID's two halves. */
    public static long rank(long uuidMost, long uuidLeast) {
        long z = uuidMost ^ Long.rotateLeft(uuidLeast, 32) ^ 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
