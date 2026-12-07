package io.github.olivia.sodiumdensityculling.cull;

/** A small open-addressing set of ints, so the per-entity, per-frame check doesn't box. Not thread-safe; never shrinks. */
public final class IntHashSet {
    private static final int EMPTY = Integer.MIN_VALUE;
    private int[] slots;
    private int size;

    public IntHashSet() {
        this(16);
    }

    public IntHashSet(int expected) {
        int cap = 16;
        while (cap < expected * 2) cap <<= 1;
        slots = new int[cap];
        java.util.Arrays.fill(slots, EMPTY);
    }

    public boolean add(int value) {
        if (value == EMPTY) throw new IllegalArgumentException("Integer.MIN_VALUE is reserved");
        if ((size + 1) * 2 > slots.length) grow();
        int i = index(value, slots.length);
        while (slots[i] != EMPTY) {
            if (slots[i] == value) return false;
            i = (i + 1) & (slots.length - 1);
        }
        slots[i] = value;
        size++;
        return true;
    }

    public boolean contains(int value) {
        if (size == 0) return false;
        int i = index(value, slots.length);
        while (slots[i] != EMPTY) {
            if (slots[i] == value) return true;
            i = (i + 1) & (slots.length - 1);
        }
        return false;
    }

    public int size() {
        return size;
    }

    /** The values in ascending order (for tests and comparisons). */
    public int[] sorted() {
        int[] out = new int[size];
        int n = 0;
        for (int v : slots) if (v != EMPTY) out[n++] = v;
        java.util.Arrays.sort(out);
        return out;
    }

    private void grow() {
        int[] old = slots;
        slots = new int[old.length * 2];
        java.util.Arrays.fill(slots, EMPTY);
        size = 0;
        for (int v : old) if (v != EMPTY) add(v);
    }

    private static int index(int value, int length) {
        int h = value * 0x9E3779B9;
        return (h ^ (h >>> 16)) & (length - 1);
    }
}
