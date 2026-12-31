package patchbay.mods.nitro_panel_items;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Offline test of the scope item's history (ScopeModel) against a simulation of the whole path: the program's code
 * words (as Oscilloscope+'s program writes them), eight of Bitwig's oscilloscope atoms taking turns (armed, capturing
 * 675 points after an upward crossing of A, ready, taken by the UI's poll, armed again: the behaviour traced in
 * Bitwig's engine and Java side), and the UI polling at its frame rate with jitter and stalls.
 *
 *   javac -d out src/.../ScopeModel.java tests/ScopeModelTest.java && java -cp out ...ScopeModelTest
 *
 * Prints SCOPE_MODEL_OK, or the first failure and exits 1.
 */
public final class ScopeModelTest {
    static final int K = 8, L = 640, POINTS = 675;
    static int failures;

    public static void main(String[] args) {
        // Bar sync at 128 BPM (1.875 s) at 48 kHz, polls at 60 Hz: every trigger exact, every sample present.
        run("128 BPM bars, 48 kHz, 60 Hz polls", 48000, 1.0, 20, bars(48000, 128, 20), 1 / 60.0, 0.002, 0, false, false);
        run("90 BPM bars, 44.1 kHz", 44100, 1.0, 12, bars(44100, 90, 12), 1 / 60.0, 0.002, 0, false, false);
        run("16ths at 128 BPM, 96 kHz", 96000, 1.0, 6, bars(96000, 128 * 4, 6), 1 / 60.0, 0.002, 0, false, false);
        run("8 Hz clock, interleaved layout, 30 Hz polls", 48000, 1.0, 6, clock(48000, 8, 6), 1 / 30.0, 0.004, 0, true, false);
        run("1.19 samples per point (192 kHz)", 192000, 1.19, 4, clock(192000, 2, 4), 1 / 60.0, 0.002, 0, false, false);
        run("free running (no trigger)", 48000, 1.0, 4, new long[0], 1 / 60.0, 0.002, 0, false, true);
        // Stalls of the UI longer than the atoms can bridge: holes, and triggers in them found at the first sample after.
        run("UI stalls of 200 ms", 48000, 1.0, 10, clock(48000, 1, 10), 1 / 60.0, 0.002, 0.2, false, false);
        firstFramesOutOfOrder();
        update();
        if (failures > 0) {
            System.out.println("SCOPE_MODEL_FAIL " + failures);
            System.exit(1);
        }
        System.out.println("SCOPE_MODEL_OK");
    }

    static long[] bars(int rate, double bpm, double seconds) {
        List<Long> t = new ArrayList<>();
        double bar = 4 * 60.0 / bpm * rate;
        for (double x = 0.37 * rate; x < seconds * rate; x += bar) t.add((long) x);
        return t.stream().mapToLong(Long::longValue).toArray();
    }

    static long[] clock(int rate, double hz, double seconds) {
        List<Long> t = new ArrayList<>();
        for (double x = 0.25 * rate; x < seconds * rate; x += rate / hz) t.add((long) x);
        return t.stream().mapToLong(Long::longValue).toArray();
    }

    /**
     * A history's first poll brings two frames, the later one first: the trigger 16 samples into the earlier frame (as Beat
     * Oscilloscope clears the scope when the transport starts) must still be found, at its own sample.
     */
    static void firstFramesOutOfOrder() {
        ScopeModel m = new ScopeModel();
        m.setRate(48000);
        long clear = 6416;
        float[][] early = frame(6400, clear), late = frame(7040, clear);
        m.ingest(late[0], late[1], 0, 100_000_000L);
        m.ingest(early[0], early[1], 0, 100_000_000L);
        long first = 1L << 40; // the model's position of sample 0 (as the frames' positions are below the wrap)
        expect("first frames out of order", m.trigger() == first + clear, "trigger at " + (m.trigger() == ScopeModel.NONE ? "none" : m.trigger() - first) + ", expected " + clear);
        float[] out = new float[2];
        expect("first frames out of order", m.range(0, first + 6400, first + 6401, out), "the earlier frame's samples kept");
        if (failures == 0) System.out.println("  ok   first frames out of order: the trigger in the earlier frame found at its own sample");
    }

    /**
     * Update: the previous sweep's rest is kept right of the cursor, replaced as the cursor passes; a gap in the history
     * between the two triggers (a play from stop: nothing captured while stopped) drops it, so the clear on play blanks.
     */
    static void update() {
        int before = failures;
        long first = 1L << 40, window = 20000;
        ScopeModel m = new ScopeModel();
        m.setRate(48000);
        for (long t = 0; t + POINTS <= 40000; t += POINTS) { float[][] f = counted(t, 10000, 30000); m.ingest(f[0], f[1], 0, 100_000_000L + t * 20000); }
        expect("update", m.trigger() == first + 30000 && m.previous() == first + 10000, "triggers at 10000 and 30000");
        long[] r = m.remainder(window, first + 30000, first + 35000);
        expect("update", r != null && r[0] == first + 15000 && r[1] == first + 30000,
               "cursor 5000 samples in: the previous sweep kept from 15000 to 30000 (" + (r == null ? "none" : (r[0] - first) + " to " + (r[1] - first)) + ")");
        r = m.remainder(window, first + 30000, first + 39000);
        expect("update", r != null && r[0] == first + 19000, "cursor 9000 in: kept from 19000 (replaced up to the cursor)");
        r = m.remainder(window, first + 30000, first + 50000);
        expect("update", r == null, "cursor past the previous sweep's end: nothing kept");
        expect("update", m.remainder(window, first + 10000, first + 15000) == null, "drawing an older sweep (a newer trigger not yet drawn): nothing kept");
        // A play from stop: frames up to 20000, stopped (no capture) until 25000, the clear at 25016.
        ScopeModel g = new ScopeModel();
        g.setRate(48000);
        for (long t = 0; t + POINTS <= 20000; t += POINTS) { float[][] f = counted(t, 10000, 25016); g.ingest(f[0], f[1], 0, 100_000_000L + t * 20000); }
        for (long t = 25000; t + POINTS <= 40000; t += POINTS) { float[][] f = counted(t, 10000, 25016); g.ingest(f[0], f[1], 0, 100_000_000L + t * 20000); }
        expect("update", g.trigger() == first + 25016 && g.remainder(window, first + 25016, first + 26000) == null,
               "the clear on play after a stop: nothing of the sweep before kept");
        ScopeModel one = new ScopeModel();
        one.setRate(48000);
        for (long t = 0; t + POINTS <= 20000; t += POINTS) { float[][] f = counted(t, 10000, Long.MAX_VALUE); one.ingest(f[0], f[1], 0, 100_000_000L + t * 20000); }
        expect("update", one.remainder(window, first + 10000, first + 12000) == null, "the first sweep (inserted while playing): nothing before it to keep");
        if (failures == before) System.out.println("  ok   update: the previous sweep kept right of the cursor and replaced as it passes; dropped after a play from stop and before a second trigger");
    }

    /** One frame of 675 points from `start`: the trigger count 0, 1 from t1, 2 from t2; signal 1 drawn. */
    static float[][] counted(long start, long t1, long t2) {
        float[] a = new float[2 * POINTS], b = new float[2 * POINTS];
        for (int p = 0; p < POINTS; p++) {
            long t = start + p;
            float code = 1 + t * 32 + (t >= t2 ? 2 : t >= t1 ? 1 : 0) + 8;
            a[p] = a[POINTS + p] = code;
            b[p] = b[POINTS + p] = signal(t);
        }
        return new float[][] {a, b};
    }

    /** One frame of 675 points from position `start`, the trigger count stepping at `trigger`; signal 1 drawn. */
    static float[][] frame(long start, long trigger) {
        float[] a = new float[2 * POINTS], b = new float[2 * POINTS];
        for (int p = 0; p < POINTS; p++) {
            long t = start + p;
            float code = 1 + t * 32 + (t >= trigger ? 1 : 0) + 8;
            a[p] = a[POINTS + p] = code;
            b[p] = b[POINTS + p] = signal(t);
        }
        return new float[][] {a, b};
    }

    static float signal(long n) {
        return (float) (0.8 * Math.sin(n * 0.0137) + 0.1 * Math.sin(n * 0.31));
    }

    /** One of Bitwig's oscilloscope atoms in the default settings: trigger on A crossing 0 upward. */
    static final class Atom {
        final double spp; // samples per point
        int state;        // 0 armed, 1 capturing, 2 ready
        float prevA;
        int points;
        double acc;
        boolean open;
        float aMin, aMax, bMin, bMax;
        final float[] amin = new float[POINTS], amax = new float[POINTS], bmin = new float[POINTS], bmax = new float[POINTS];

        Atom(double spp) { this.spp = spp; }

        void sample(float a, float b) {
            if (state == 0 && prevA < 0 && a >= 0) {
                state = 1;
                points = 0;
                acc = 0;
                open = false;
            }
            prevA = a;
            if (state != 1) return;
            if (!open) {
                aMin = aMax = a;
                bMin = bMax = b;
                open = true;
            } else {
                aMin = Math.min(aMin, a); aMax = Math.max(aMax, a);
                bMin = Math.min(bMin, b); bMax = Math.max(bMax, b);
            }
            acc += 1;
            if (acc >= spp) {
                acc -= spp;
                amin[points] = aMin; amax[points] = aMax; bmin[points] = bMin; bmax[points] = bMax;
                open = false;
                if (++points == POINTS) state = 2;
            }
        }

        float[][] take(boolean interleaved) {
            float[] a = new float[2 * POINTS], b = new float[2 * POINTS];
            for (int p = 0; p < POINTS; p++) {
                int i = interleaved ? 2 * p : p, j = interleaved ? 2 * p + 1 : POINTS + p;
                a[i] = amin[p]; a[j] = amax[p]; b[i] = bmin[p]; b[j] = bmax[p];
            }
            state = 0;
            return new float[][] {a, b};
        }
    }

    static void run(String name, int rate, double spp, double seconds, long[] triggers, double pollSeconds, double jitter,
                    double stall, boolean interleaved, boolean free) {
        ScopeModel m = new ScopeModel();
        Atom[][] atoms = new Atom[2][K];
        for (int s = 0; s < 2; s++) for (int j = 0; j < K; j++) atoms[s][j] = new Atom(spp);
        Random random = new Random(7);
        long total = (long) (seconds * rate);
        double nextPoll = pollSeconds;
        int count = 0, ti = 0, polls = 0;
        boolean stalled = false;
        for (long n = 0; n < total; n++) {
            if (!free && ti < triggers.length && triggers[ti] == n) {
                count = (count + 1) & 3;
                ti++;
            }
            int flags = count | (free ? ScopeModel.FREE : 0) | 3 << ScopeModel.SHOWN_SHIFT;
            int code = 1 + (int) (n % ScopeModel.TS_MOD) * 32 + flags;
            int slot = (int) (n / L % K);
            for (int j = 0; j < K; j++) {
                float a = j == slot ? code : -code;
                atoms[0][j].sample(a, signal(n));
                atoms[1][j].sample(a, -signal(n));
            }
            double now = (double) n / rate;
            if (now >= nextPoll) {
                polls++;
                // A stall every 2 s, if asked: no polls for that long.
                boolean inStall = stall > 0 && (now % 2.0) > 1.0 && (now % 2.0) < 1.0 + stall;
                if (!inStall) {
                    List<int[]> ready = new ArrayList<>();
                    for (int s = 0; s < 2; s++) for (int j = 0; j < K; j++) if (atoms[s][j].state == 2) ready.add(new int[] {s, j});
                    Collections.shuffle(ready, random); // the poll's order isn't time order
                    for (int[] r : ready) {
                        float[][] f = atoms[r[0]][r[1]].take(interleaved);
                        m.ingest(f[0], f[1], r[0], (long) (now * 1e9));
                    }
                }
                stalled |= inStall;
                nextPoll += pollSeconds + (random.nextDouble() - 0.5) * jitter;
            }
        }
        // The sample rate: measured and snapped.
        expect(name, m.rateKnown() && m.rate() == rate, "sample rate " + m.rate() + " (known " + m.rateKnown() + "), expected " + rate);
        long base = 1L << 40; // the model's position of sample 0 (the first frame arrives before the counter wraps)
        long lag = (long) (POINTS * spp + 1.5 * pollSeconds * rate) + K * L;
        expect(name, m.latest() > base + total - lag, "newest position behind: " + (m.latest() - base) + " of " + total);
        // Triggers: the last two, exact unless a stall swallowed them.
        if (!free && triggers.length >= 2) {
            // The last two triggers the model can have seen: up to its newest sample.
            int k = triggers.length - 1;
            while (k > 1 && triggers[k] > m.latest() - base) k--;
            long last = triggers[k], before = triggers[k - 1];
            long got = m.trigger() - base, gotPrev = m.previous() - base;
            if (stall == 0) {
                expect(name, got == last && gotPrev == before, "triggers " + gotPrev + ", " + got + "; expected " + before + ", " + last);
            } else {
                expect(name, got >= last && got - last < (long) (stall * rate) + K * L, "trigger " + got + " for " + last);
            }
        }
        if (free) expect(name, m.free() && m.trigger() == ScopeModel.NONE, "free running not reported");
        // The history: every sample of the last 4 s (or what's there), exact where present.
        // From 1 s on: the sample rate is known by then (allocating for it clears the history once), and every atom has had its turn.
        long from = Math.max(rate, total - 4L * rate), checked = 0, present = 0, wrong = 0;
        float[] out = new float[2];
        long until = m.latest() - base;
        for (long n = from; n <= until; n++) {
            checked++;
            for (int s = 0; s < 2; s++) {
                if (!m.range(s, base + n, base + n + 1, out)) continue;
                if (s == 0) present++;
                float want = s == 0 ? signal(n) : -signal(n);
                // With more than one sample per point, a point's min and max land on its first and last sample.
                if (spp == 1.0 && (out[0] != want || out[1] != want)) wrong++;
            }
        }
        expect(name, wrong == 0, wrong + " samples differ");
        if (stall == 0 && spp == 1.0) expect(name, present == checked, "holes: " + (checked - present) + " of " + checked + " samples missing");
        // A column over many samples: min and max of the signal there.
        long t0 = until - 3000, t1 = until - 1000;
        float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
        for (long n = t0; n < t1; n++) { lo = Math.min(lo, signal(n)); hi = Math.max(hi, signal(n)); }
        if (m.range(0, base + t0, base + t1, out) && stall == 0 && spp == 1.0)
            expect(name, out[0] == lo && out[1] == hi, "column " + out[0] + ".." + out[1] + ", expected " + lo + ".." + hi);
        System.out.printf("  ok   %s: %d polls, %d frames, %d samples present of %d checked%s, rate %d%n", name, polls, m.frames, present,
                          checked, stalled ? " (stalls: holes allowed)" : "", m.rate());
    }

    static void expect(String name, boolean ok, String what) {
        if (ok) return;
        failures++;
        System.out.println("  FAIL " + name + ": " + what);
    }
}
