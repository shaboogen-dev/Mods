package patchbay.mods.nitro_panel_items;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Offline check of how evenly the scope item's sweep grows, against Bitwig's own scope, over one bar at 128 BPM (1.875 s,
 * 90,000 samples at 48 kHz) drawn 600 pixels wide.
 *
 * The model of the timing (as traced in Bitwig's engine and Java side; see the hand-over):
 * <ul>
 *   <li>The engine processes audio in blocks of B samples; a block's samples exist when it is processed, at its due time.</li>
 *   <li>Ours: 8 of Bitwig's oscilloscope atoms per signal take turns of 640 samples; atom j captures 675 samples from the
 *       start of its turn and is ready once the block holding its last sample is processed. The interface polls about 60
 *       times a second (with jitter) and takes every ready frame into ScopeModel; each frame repaints the item.</li>
 *   <li>Bitwig's Oscilloscope device: its lightweight atom publishes after every block while a long capture runs, and the
 *       display draws what was published at each poll.</li>
 * </ul>
 * Per repaint: how far the drawn end of the sweep moved, in pixels. Steps per second count the repaints where it moved.
 * "Before" is the item drawing up to the newest sample (0.1.0-dev.1); "now" draws up to ScopeModel.reveal().
 *
 *   javac -d out ScopeModel.java SmoothCheck.java && java -cp out patchbay.mods.nitro_panel_items.SmoothCheck
 *
 * Prints the numbers per block size and SMOOTH_OK, or SMOOTH_FAIL.
 */
public final class SmoothCheck {
    static final int SR = 48000, TURN = 640, POINTS = 675, ATOMS = 8, WIDTH = 600;
    static final double FPS = 60, JITTER_MS = 2;
    static final long BAR = 90000;
    static int failures;

    record Stats(double stepsPerSecond, double largest, double mean, double spread, int repaints) {
        @Override
        public String toString() {
            return String.format("%5.1f steps/s, largest jump %4.1f px, mean %4.2f px, spread (sd) %4.2f px", stepsPerSecond, largest, mean, spread);
        }
    }

    static Stats stats(List<Double> drawnSamples, double seconds) {
        List<Double> jumps = new ArrayList<>();
        for (int i = 1; i < drawnSamples.size(); i++) jumps.add((drawnSamples.get(i) - drawnSamples.get(i - 1)) * WIDTH / BAR);
        long moved = jumps.stream().filter(j -> j > 1e-9).count();
        double mean = jumps.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double sd = Math.sqrt(jumps.stream().mapToDouble(j -> (j - mean) * (j - mean)).average().orElse(0));
        return new Stats(moved / seconds, jumps.stream().mapToDouble(Double::doubleValue).max().orElse(0), mean, sd, jumps.size());
    }

    /** One run of a bar for an audio block of {@code block} samples. Returns before, now, Bitwig's. */
    static Stats[] run(int block, long seed) {
        Random random = new Random(seed);
        ScopeModel model = new ScopeModel();
        model.setRate(SR);
        long start = 2L * SR;                      // a second of history first, so the reveal has settled
        long end = start + BAR;
        double t = 0;
        long taken = 0;                            // ours: the next turn (frame) not yet taken, as an index
        List<Double> before = new ArrayList<>(), now = new ArrayList<>(), bitwig = new ArrayList<>();
        while (true) {
            t += 1 / FPS + (random.nextDouble() - 0.5) * JITTER_MS / 1000;
            long processed = (long) Math.floor(t * SR / block) * block;   // samples the engine has processed by the poll
            if (processed > end + 2 * SR) break;
            // Ours: every frame whose 675 samples are processed, in a shuffled order, both signals.
            List<long[]> ready = new ArrayList<>();
            for (; taken * TURN + POINTS <= processed; taken++) for (int sig = 0; sig < 2; sig++) ready.add(new long[]{taken, sig});
            Collections.shuffle(ready, random);
            long nanos = (long) (t * 1e9);
            for (long[] f : ready) model.ingest(frame(f[0]), new float[2 * POINTS], (int) f[1], nanos);
            long latest = model.latest() == ScopeModel.NONE ? -1 : model.latest() - (1L << 40);
            long cut = model.reveal(nanos);
            cut = cut == ScopeModel.NONE ? -1 : cut - (1L << 40);
            // Drawn within the bar [start, end): from its first sample to the drawn end.
            if (Math.min(latest, cut) >= start && Math.max(latest, cut) < end) {
                before.add((double) latest);
                now.add((double) cut);
            }
            long published = processed - 1;    // Bitwig's: what its atom published by this poll
            if (published >= start && published < end) bitwig.add((double) published);
        }
        double seconds = BAR / (double) SR;
        return new Stats[]{stats(before, seconds), stats(now, seconds), stats(bitwig, seconds)};
    }

    /** Input A of the frame of turn {@code turn}: 675 samples from the turn's start, as code words (no trigger). */
    static float[] frame(long turn) {
        float[] a = new float[2 * POINTS];
        for (int i = 0; i < POINTS; i++) {
            long pos = turn * TURN + i;
            float code = 1 + (pos % 262144) * 32 + (1 << 3);
            a[i] = code;
            a[POINTS + i] = code;
        }
        return a;
    }

    static void expect(boolean ok, String what) {
        if (ok) return;
        failures++;
        System.out.println("  FAIL " + what);
    }

    public static void main(String[] args) {
        System.out.println("One bar at 128 BPM, 600 px, the interface at about " + (int) FPS + " Hz (jitter " + JITTER_MS + " ms):");
        for (int block : new int[]{128, 256, 512, 1024}) {
            Stats[] s = run(block, block);
            System.out.println("  audio blocks of " + block + " samples");
            System.out.println("    before (0.1.0-dev.1)  " + s[0]);
            System.out.println("    now (steady reveal)   " + s[1]);
            System.out.println("    Bitwig's scope        " + s[2]);
            expect(s[1].stepsPerSecond >= 0.95 * FPS, block + ": the sweep moves at every repaint (" + s[1].stepsPerSecond + ")");
            expect(s[1].largest <= 1.3 * WIDTH * SR / FPS / BAR + 0.5, block + ": no jump much larger than a frame's worth (" + s[1].largest + " px)");
            expect(s[1].spread <= s[2].spread + 0.25, block + ": at least as even as Bitwig's scope (" + s[1].spread + " vs " + s[2].spread + " px)");
        }
        if (failures > 0) {
            System.out.println("SMOOTH_FAIL " + failures);
            System.exit(1);
        }
        System.out.println("SMOOTH_OK");
    }
}
