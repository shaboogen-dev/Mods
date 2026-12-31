package patchbay.mods.nitro_panel_items;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Offline check of two conditions the user's Bitwig trace showed (0.9.0-dev.4, 28 Nov), which the other checks didn't
 * model: a viewer and a source (another device, another insertion time) through
 * - **a pause, with stale frames:** the transport stops for 3 s and plays again; for the first second after play, Bitwig
 *   also hands over the atoms' old buffers from before the stop;
 * - **bogus rate readings:** for 2.5 s the frames' clock runs at 3% speed (so a rate reading comes out near 1400 Hz,
 *   as the trace's 1386 and 1404), then normal again.
 * What must show:
 * - after the pause: the viewer draws within 0.25 s of play; the lane is lined up and drawn within a beat (0.47 s); it
 *   is never drawn misaligned; neither history starts again more than once (the pause itself); no lane missing after;
 * - through the bogus readings: neither history starts again; the lane stays drawn and lined up at every poll; the
 *   rate stays 48 kHz.
 * Only API that 0.9.0-dev.4's ScopeModel also has is used, so check.py runs this against a kept copy of dev.4's model as
 * the negative control (it must fail) as well as against the current one (it must pass).
 *
 *   java -cp out patchbay.mods.nitro_panel_items.RealCheck lanes.txt [--control]
 */
public final class RealCheck {
    static final int SR = 48000;
    static final long M = ScopeModel.TS_MOD - 1;
    static int failed;

    static float[][] read(Path file) throws IOException {
        ByteBuffer buf = ByteBuffer.wrap(Files.readAllBytes(file)).order(ByteOrder.LITTLE_ENDIAN);
        int n = buf.remaining() / 40;
        float[][] rows = new float[n][10];
        for (int t = 0; t < n; t++) for (int k = 0; k < 10; k++) rows[t][k] = buf.getFloat();
        return rows;
    }

    static float shift(float code, int k) {
        int c = (int) Math.abs(code) - 1;
        float v = 1 + (((c >>> 5) + k) & (int) M) * 32 + (c & 31) + (c & (1 << 23));
        return code < 0 ? -v : v;
    }

    public static void main(String[] args) throws IOException {
        boolean control = args.length > 1 && args[1].equals("--control");
        Map<String, float[][]> runs = new LinkedHashMap<>();
        for (String line : Files.readAllLines(Path.of(args[0]))) {
            String[] f = line.trim().split("\\s+");
            if (f.length >= 3 && !f[1].contains(":")) runs.put(f[2], read(Path.of(f[0])));
        }
        List<String> bad = new ArrayList<>();
        for (int k : new int[]{12345, 200001}) {
            String why = run("pause with stale frames, offset " + k, runs.get("pause_1_bar"), runs.get("pause_1/2"), k, true, false);
            if (why != null) bad.add(why);
            why = run("bogus rate readings, offset " + k, runs.get("1_bar"), runs.get("1/2"), k, false, true);
            if (why != null) bad.add(why);
        }
        if (control) {
            // dev.4's rules must fail both conditions (or the check proves nothing).
            boolean pause = bad.stream().anyMatch(b -> b.startsWith("pause")), rate = bad.stream().anyMatch(b -> b.startsWith("bogus"));
            for (String b : bad) System.out.println("  control: " + b);
            if (pause && rate) {
                System.out.println("  ok   negative control: 0.9.0-dev.4's rules fail both (the pause with stale frames, the bogus rate readings)");
                System.out.println("REAL_CONTROL_OK");
            } else {
                System.out.println("  FAIL negative control: 0.9.0-dev.4's rules passed " + (pause ? "" : "the pause ") + (rate ? "" : "the bogus rates"));
                System.out.println("REAL_CONTROL_FAIL");
                System.exit(1);
            }
            return;
        }
        for (String b : bad) System.out.println("  FAIL " + b);
        if (!bad.isEmpty()) {
            System.out.println("REAL_FAIL " + bad.size());
            System.exit(1);
        }
        System.out.println("  ok   a viewer and a source through a 3 s pause with Bitwig's old buffers handed over again after play, and through 2.5 s of "
                           + "bogus rate readings: the viewer draws soon after play, the lane lines up within a beat and is never misaligned, no history "
                           + "wiped for a rate, the rate stays 48 kHz");
        System.out.println("REAL_OK");
    }

    static ItemCheck.Atom[] atoms() {
        ItemCheck.Atom[] a = new ItemCheck.Atom[8];
        for (int j = 0; j < 8; j++) a[j] = new ItemCheck.Atom();
        return a;
    }

    static ScopeModel device() {
        ScopeModel m = new ScopeModel();
        m.indexSignal(1);
        return m;
    }

    /** Null when right, else what went wrong. */
    static String run(String name, float[][] v, float[][] s, int k, boolean pause, boolean bogus) {
        if (v == null || s == null) return name + ": no run";
        ScopeModel mv = device(), ms = device();
        ScopeModel.Lineup lineup = new ScopeModel.Lineup();
        ItemCheck.Atom[][] av = {atoms(), atoms()}, as = {atoms(), atoms()};
        List<Object[]> old = new ArrayList<>();   // frames handed over before the stop: {model, a, b, signal}
        Random random = new Random(k);
        double next = 0;
        long playAt = -1;
        boolean playing = false, was = false;
        long nanos = 0, lastClockT = 0;
        int epochV = 0, epochS = 0, startsAfterPlay = 0, gaps = 0, polls = 0;
        double viewerAt = -1, laneAt = -1;
        int n = Math.min(v.length, s.length);
        double slowFrom = 4.0, slowTo = 6.5;
        for (int t = 0; t < n; t++) {
            playing = false;
            for (int j = 0; j < 8; j++) if (v[t][2 + j] > 0) playing = true;
            if (playing && !was && t > SR) playAt = t;   // the play after the pause
            was = playing;
            for (int j = 0; j < 8; j++) {
                av[0][j].sample(v[t][2 + j], v[t][0]); av[1][j].sample(v[t][2 + j], v[t][1]);
                float c = shift(s[t][2 + j], k);
                as[0][j].sample(c, s[t][0]); as[1][j].sample(c, s[t][1]);
            }
            double now = t / (double) SR;
            if (now < next) continue;
            next += 1 / 60.0 + (random.nextDouble() - 0.5) * 0.006;
            // The frames' clock: normal, or at 3% speed through the bogus stretch.
            double speed = bogus && now >= slowFrom && now < slowTo ? 0.03 : 1.0;
            nanos += (long) ((t - lastClockT) / (double) SR * 1e9 * speed);
            lastClockT = t;
            for (int sig = 0; sig < 2; sig++) {
                List<Integer> ready = new ArrayList<>();
                for (int j = 0; j < 8; j++) if (av[sig][j].state == 2) ready.add(j);
                Collections.shuffle(ready, random);
                for (int j : ready) { float[] a = av[sig][j].a.clone(), b = av[sig][j].b.clone(); mv.ingest(a, b, sig, nanos); av[sig][j].state = 0; if (playAt < 0) remember(old, mv, a, b, sig); }
                ready.clear();
                for (int j = 0; j < 8; j++) if (as[sig][j].state == 2) ready.add(j);
                Collections.shuffle(ready, random);
                for (int j : ready) { float[] a = as[sig][j].a.clone(), b = as[sig][j].b.clone(); ms.ingest(a, b, sig, nanos); as[sig][j].state = 0; if (playAt < 0) remember(old, ms, a, b, sig); }
            }
            // After play: for a second, Bitwig hands over old buffers from before the stop again.
            if (pause && playAt >= 0 && t - playAt < SR && !old.isEmpty()) {
                Object[] f = old.get(random.nextInt(old.size()));
                ((ScopeModel) f[0]).ingest(((float[]) f[1]).clone(), ((float[]) f[2]).clone(), (int) f[3], nanos);
            }
            long window = mv.window(1.875);
            long cut = mv.reveal(nanos);
            long offset = lineup.offset(mv, ms, nanos);
            ScopeModel.Sweep own = ScopeModel.Sweep.plan(mv, window, cut, mv, 0, false, false);
            ScopeModel.Sweep lane = ScopeModel.Sweep.plan(mv, window, cut, ms, offset, false, false);
            if (lane != null && own != null && ((lane.start - own.start - k) & M) != 0)
                return String.format("%s: the lane drawn misaligned by %d samples at %.2f s", name, ((lane.start - own.start - k) & M), now);
            polls++;
            if (pause && playAt >= 0) {
                double since = (t - playAt) / (double) SR;
                if (mv.epoch() != epochV) startsAfterPlay++;
                if (ms.epoch() != epochS) startsAfterPlay++;
                if (own != null && viewerAt < 0 && ((own.start - playAt) & M) < (long) (0.5 * SR)) viewerAt = since;
                if (lane != null && own != null && laneAt < 0 && viewerAt >= 0) laneAt = since;
                if (laneAt >= 0 && own != null && lane == null) gaps++;
            }
            if (bogus && now > 2.0) {
                if (mv.epoch() != epochV || ms.epoch() != epochS) return String.format("%s: a history started again at %.2f s (rates %d and %d)", name, now, mv.rate(), ms.rate());
                if (own != null && lane == null) gaps++;
            }
            epochV = mv.epoch();
            epochS = ms.epoch();
        }
        if (pause) {
            if (viewerAt < 0 || viewerAt > 0.25) return String.format("%s: the viewer drew %s after play (want within 0.25 s)", name, viewerAt < 0 ? "nothing" : String.format("%.2f s", viewerAt));
            if (laneAt < 0 || laneAt > 0.47) return String.format("%s: the lane lined up %s after play (want within a beat, 0.47 s)", name, laneAt < 0 ? "never" : String.format("%.2f s", laneAt));
            if (startsAfterPlay > 2) return name + ": the histories started again " + startsAfterPlay + " times after play (want at most once each)";
            if (gaps > 0) return name + ": the lane missing at " + gaps + " polls after it lined up";
        }
        if (bogus) {
            if (gaps > 0) return name + ": the lane missing at " + gaps + " polls through the bogus readings";
            if (mv.rate() != SR || ms.rate() != SR) return name + ": the rate taken as " + mv.rate() + " and " + ms.rate();
        }
        return null;
    }

    static void remember(List<Object[]> old, ScopeModel m, float[] a, float[] b, int sig) {
        old.add(new Object[]{m, a, b, sig});
        if (old.size() > 64) old.remove(0);
    }
}
