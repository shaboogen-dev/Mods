package patchbay.mods.nitro_panel_items;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Offline check of Oscilloscope+ and Beat Oscilloscope end to end, from the program to the scope item's history: the program's own output (as
 * Bitwig's compiler built it, written by program_test.py) goes into 16 models of Bitwig's oscilloscope atom (eight per
 * signal, A from the turn's code word, B from the signal: armed, capturing 675 points after A rises through 0, ready,
 * taken by the UI's poll, armed again, as traced in Bitwig's engine and Java side); the UI polls at 60 frames a second
 * with jitter and takes every ready frame in a shuffled order; each frame goes into Nitro: Panel Items' ScopeModel,
 * compiled from its source. Every trigger must be found at its own sample, every sample must be there and exact, and the
 * sample rate must be measured.
 *
 *   javac -d out ScopeModel.java ItemCheck.java && java -cp out patchbay.mods.nitro_panel_items.ItemCheck runs.json
 */
public final class ItemCheck {
    static final int K = 8, POINTS = 675, SR = 48000;
    static int failures;

    static final class Atom {
        int state; // 0 armed, 1 capturing, 2 ready
        float prev;
        int points;
        final float[] a = new float[2 * POINTS], b = new float[2 * POINTS];

        void sample(float x, float y) {
            if (state == 0 && prev < 0 && x >= 0) {
                state = 1;
                points = 0;
            }
            prev = x;
            if (state != 1) return;
            a[points] = x; a[POINTS + points] = x; // one sample per point: min and max the same (layout: mins, then maxes)
            b[points] = y; b[POINTS + points] = y;
            if (++points == POINTS) state = 2;
        }
    }

    public static void main(String[] args) throws IOException {
        String json = Files.readString(Path.of(args[0]));
        Matcher m = Pattern.compile("\\{\"name\": \"([^\"]+)\", \"file\": \"([^\"]+)\", \"samples\": (\\d+), \"triggers\": \\[([^\\]]*)\\](?:, \"hold\": \\[(\\d+), (\\d+)\\])?(?:, \"window\": ([0-9.eE+-]+))?\\}").matcher(json);
        int runs = 0;
        while (m.find()) {
            runs++;
            List<Long> triggers = new ArrayList<>();
            for (String t : m.group(4).split(",")) if (!t.isBlank()) triggers.add(Long.parseLong(t.trim()));
            long[] hold = m.group(5) == null ? null : new long[]{Long.parseLong(m.group(5)), Long.parseLong(m.group(6))};
            double window = m.group(7) == null ? -1 : Double.parseDouble(m.group(7));
            run(m.group(1), Path.of(m.group(2).replace("\\\\", "\\")), Integer.parseInt(m.group(3)), triggers, hold, window);
        }
        if (runs == 0) {
            System.out.println("ITEM_FAIL no runs in " + args[0]);
            System.exit(1);
        }
        if (failures > 0) {
            System.out.println("ITEM_FAIL " + failures);
            System.exit(1);
        }
        System.out.println("ITEM_OK");
    }

    /**
     * hold: [stop, play] when the transport stops after a sweep and plays on (the program holds: no atom captures in
     * between). Just before it plays on, the item must still draw the last sweep, from the last trigger before the stop,
     * with its samples there; after it, the history starts again and the trigger that restarts the sweep is found.
     */
    static void run(String name, Path file, int n, List<Long> triggers, long[] hold, double windowSeconds) throws IOException {
        ByteBuffer buf = ByteBuffer.wrap(Files.readAllBytes(file)).order(ByteOrder.LITTLE_ENDIAN);
        float[][] rows = new float[n][10];
        for (int t = 0; t < n; t++) for (int k = 0; k < 10; k++) rows[t][k] = buf.getFloat();
        ScopeModel model = new ScopeModel();
        Atom[][] atoms = new Atom[2][K];
        for (int s = 0; s < 2; s++) for (int j = 0; j < K; j++) atoms[s][j] = new Atom();
        Random random = new Random(11);
        double poll = 1 / 60.0, next = poll;
        List<Long> seen = new ArrayList<>();
        long base = 1L << 40; // the model's position of sample 0 (its first frame comes before the position wraps)
        long window = model.window(windowSeconds > 0 ? windowSeconds : triggers.isEmpty() ? 1.875 : 4 * 60.0 / (name.startsWith("90") ? 90 : 128));
        boolean holdChecked = false;
        for (int t = 0; t < n; t++) {
            float[] r = rows[t];
            for (int j = 0; j < K; j++) {
                atoms[0][j].sample(r[2 + j], r[0]);
                atoms[1][j].sample(r[2 + j], r[1]);
            }
            double now = (double) t / SR;
            if (hold != null && !holdChecked && t >= hold[1] - SR / 20) { // the hold, just before the transport plays on
                holdChecked = true;
                long last = -1;
                for (long x : triggers) if (x < hold[0]) last = x;
                long start = model.sweepStart(window) - base;
                float[] out = new float[2];
                long missing = 0;
                for (long x = last; x < Math.min(last + window, hold[0]); x++) if (!model.range(0, base + x, base + x + 1, out)) missing++;
                expect(name, start == last && !model.free() && missing == 0 && model.latest() - base < hold[0] + 2 * 640,
                       "held: the sweep from " + start + " (expected " + last + "), free " + model.free() + ", " + missing + " samples missing, newest " + (model.latest() - base));
                if (start == last && missing == 0) System.out.printf("  ok   %s: held while stopped, just before it plays on: the last sweep from %d, every sample there, nothing captured since%n", name, last);
            }
            if (now >= next) {
                List<int[]> ready = new ArrayList<>();
                for (int s = 0; s < 2; s++) for (int j = 0; j < K; j++) if (atoms[s][j].state == 2) ready.add(new int[]{s, j});
                Collections.shuffle(ready, random);
                for (int[] q : ready) {
                    Atom a = atoms[q[0]][q[1]];
                    model.ingest(a.a.clone(), a.b.clone(), q[0], (long) (now * 1e9));
                    a.state = 0;
                }
                long tr = model.trigger();
                if (tr != ScopeModel.NONE && (seen.isEmpty() || seen.get(seen.size() - 1) != tr - base)) seen.add(tr - base);
                next += poll + (random.nextDouble() - 0.5) * 0.004;
            }
        }
        // Triggers: every one the model can have seen, at its own sample, none extra.
        long newest = model.latest() - base;
        List<Long> want = new ArrayList<>();
        for (long t : triggers) if (t <= newest) want.add(t);
        expect(name, seen.equals(want), "triggers found " + seen + ", given " + want);
        expect(name, model.rate() == SR && model.rateKnown(), "sample rate " + model.rate());
        if (triggers.isEmpty()) expect(name, model.free(), "free running not reported");
        // The history: the last 4 s (from 1 s on; after a hold, from where it plays on), every sample there and exact, both signals.
        long from = Math.max(hold != null ? hold[1] : SR, newest - 4L * SR), missing = 0, wrong = 0, count = 0;
        float[] out = new float[2];
        for (long t = from; t <= newest; t++) {
            count++;
            for (int s = 0; s < ((model.shown() & 2) != 0 ? 2 : 1); s++) { // the signals drawn (Beat Oscilloscope: signal 1)
                if (!model.range(s, base + t, base + t + 1, out)) { missing++; continue; }
                if (out[0] != rows[(int) t][s] || out[1] != rows[(int) t][s]) wrong++;
            }
        }
        expect(name, missing == 0 && wrong == 0, missing + " samples missing, " + wrong + " wrong of " + 2 * count);
        // The sweep the item draws: from the last trigger (or the newest window, free running), one bar wide.
        long start = model.sweepStart(window) - base;
        long expected = triggers.isEmpty() ? newest - window + 1 : want.isEmpty() ? -1 : want.get(want.size() - 1);
        expect(name, start == expected, "sweep starts at " + start + ", expected " + expected);
        System.out.printf("  ok   %s: %d triggers, each found at its own sample; %d samples of both signals there and exact; window %d samples, sweep from %d%n",
                          name, seen.size(), count, window, start);
    }

    static void expect(String name, boolean ok, String what) {
        if (ok) return;
        failures++;
        System.out.println("  FAIL " + name + ": " + what);
    }
}
