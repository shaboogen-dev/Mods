package patchbay.mods.nitro_panel_items;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The instances a scope views, kept in a float array the device file holds (a data array, so the selection is saved with
 * the project and undone with it): up to {@link #MAX} UUIDs, each in {@link #FLOATS} floats of 24 bits (a float holds a
 * 24-bit whole number exactly), most significant first. A slot of all zeros is empty. Pure: no Bitwig classes.
 */
final class SourceIds {
    static final int MAX = 8;
    static final int FLOATS = 6;
    static final int SIZE = MAX * FLOATS; // 48
    private static final int BITS = 24;
    private static final long MASK = (1L << BITS) - 1;

    private SourceIds() {
    }

    /** The UUIDs in the array, in order, skipping empty and malformed slots (a value that isn't a 24-bit whole number). */
    static List<UUID> decode(float[] a) {
        List<UUID> out = new ArrayList<>();
        if (a == null) return out;
        for (int k = 0; k + FLOATS <= Math.min(a.length, SIZE); k += FLOATS) {
            long hi = 0, lo = 0;
            boolean ok = true, any = false;
            // 144 bits: the top 16 are zero; hi takes bits 64-127, lo bits 0-63.
            java.math.BigInteger v = java.math.BigInteger.ZERO;
            for (int i = 0; i < FLOATS; i++) {
                float f = a[k + i];
                long w = (long) f;
                if (w != f || w < 0 || w > MASK) {
                    ok = false;
                    break;
                }
                any |= w != 0;
                v = v.shiftLeft(BITS).or(java.math.BigInteger.valueOf(w));
            }
            if (!ok || !any || v.bitLength() > 128) continue;
            lo = v.longValue();
            hi = v.shiftRight(64).longValue();
            UUID id = new UUID(hi, lo);
            if (!out.contains(id)) out.add(id);
        }
        return out;
    }

    /** The array for these UUIDs (the first {@link #MAX}, duplicates dropped), empty slots after them. */
    static float[] encode(List<UUID> ids) {
        float[] a = new float[SIZE];
        List<UUID> seen = new ArrayList<>();
        int k = 0;
        for (UUID id : ids) {
            if (id == null || seen.contains(id) || (id.getMostSignificantBits() == 0 && id.getLeastSignificantBits() == 0)) continue;
            if (seen.size() == MAX) break;
            seen.add(id);
            java.math.BigInteger v = new java.math.BigInteger(1, bytes(id));
            for (int i = FLOATS - 1; i >= 0; i--) {
                a[k + i] = v.and(java.math.BigInteger.valueOf(MASK)).longValue();
                v = v.shiftRight(BITS);
            }
            k += FLOATS;
        }
        return a;
    }

    private static byte[] bytes(UUID id) {
        byte[] b = new byte[16];
        long hi = id.getMostSignificantBits(), lo = id.getLeastSignificantBits();
        for (int i = 0; i < 8; i++) {
            b[i] = (byte) (hi >>> (56 - 8 * i));
            b[8 + i] = (byte) (lo >>> (56 - 8 * i));
        }
        return b;
    }
}
