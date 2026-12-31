package patchbay.mods.nitro_panel_items;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Offline check of what the big view draws for itself and for the other instances it shows, poll by poll: the program's
 * output (written by device_test.py, one transport for every device) through models of Bitwig's oscilloscope atoms
 * (ItemCheck.Atom) into each instance's history, and the item's decision for each band (ScopeModel.Sweep.plan, with
 * ScopeModel.Lineup lining the histories up, as Scope.paint calls them).
 *
 * What must show (the user, 28 Nov):
 * - One instance, its Window changed while playing: exactly what it drew before other instances were added (the decision
 *   compared with 0.7.0-dev.1's at every poll); the change clears at once (the program resets there), and from the next
 *   grid line every sweep starts on the new grid, with the new window, at every poll: nothing to settle.
 * - Every other instance's band draws over the viewer's Window and starts on the viewer's grid lines, whatever its own
 *   Window (1/16, 1/2, 1 bar, 4 bars, under a viewer at 1 bar and at 1/2), its own position counter (another insertion time)
 *   or On Reset: its sweep is the same samples as the viewer's sweep, sample for sample, as is its previous sweep (Keep) and,
 *   with Update, the rest of its previous sweep. Never drawn anywhere else. Drawn at every poll from the first grid line both
 *   share after it is shown (from stop, the clear on play; added while playing, the viewer's next grid line, or the source's
 *   own next one when its window is the longer); nothing before that.
 * Each runs at 48 and 44.1 kHz (a new history starts at the rate another has measured, as Scope's sources do).
 *
 *   java -cp out patchbay.mods.nitro_panel_items.LaneCheck lanes.txt
 *   lanes.txt: per line "file seconds name" (a run at one window) or "file before:after:sample name" (a window change)
 */
public final class LaneCheck {
    static final int TURN = 640;
    static final long M = ScopeModel.TS_MOD - 1;
    static int runs, failed;

    public static void main(String[] args) throws IOException {
        Map<String, float[][]> windows = new LinkedHashMap<>();
        Map<String, Double> seconds = new LinkedHashMap<>();
        List<String[]> changes = new ArrayList<>();
        Map<String, float[][]> loops = new LinkedHashMap<>();   // the same windows under a 2-bar loop
        for (String line : Files.readAllLines(Path.of(args[0]))) {
            if (line.isBlank()) continue;
            String[] f = line.trim().split("\\s+");
            if (f[1].contains(":")) changes.add(f);
            else if (f[2].startsWith("pause_")) continue;   // (RealCheck.java's)
            else if (f[2].startsWith("loop_")) {
                loops.put(f[2].substring(5), ScenarioCheck.read(Path.of(f[0])));
                seconds.put(f[2], Double.parseDouble(f[1]));
            } else {
                windows.put(f[2], ScenarioCheck.read(Path.of(f[0])));
                seconds.put(f[2], Double.parseDouble(f[1]));
            }
        }
        // One instance: every window, and every window change, against 0.7.0-dev.1's decision.
        for (String w : windows.keySet()) for (int sr : new int[]{48000, 44100}) single(w, windows.get(w), seconds.get(w), seconds.get(w), -1, sr);
        for (String[] c : changes) {
            String[] g = c[1].split(":");
            for (int sr : new int[]{48000, 44100}) single(c[2], ScenarioCheck.read(Path.of(c[0])), Double.parseDouble(g[0]), Double.parseDouble(g[1]), Long.parseLong(g[2]), sr);
        }
        // Lanes.
        for (String v : new String[]{"1_bar", "1/2"}) {
            for (String s : windows.keySet()) {
                for (int k : new int[]{12345, 200001}) {
                    for (double attach : new double[]{0, 3.1, 5.55}) {
                        for (int sr : new int[]{48000, 44100}) {
                            for (boolean update : new boolean[]{false, true}) {
                                runs++;
                                String bad = lanes(v, s, windows.get(v), windows.get(s), seconds.get(v), k, attach, sr, update, 0);
                                if (bad != null) fail(bad);
                            }
                        }
                    }
                }
            }
        }
        // Negative controls: 0.8.0-dev.2's decision (each other instance from its own resets, up to its own reveal; only where
        // its sweeps start is compared) and an offset one sample off must fail.
        List<String> caught = new ArrayList<>();
        for (String s : windows.keySet()) {
            String why = lanes("1_bar", s, windows.get("1_bar"), windows.get(s), seconds.get("1_bar"), 12345, 0, 48000, false, CONTROL_OWN);
            if (why != null) caught.add(s);
            if (why != null) System.out.println("  control: " + why);
        }
        boolean off = lanes("1_bar", "1/2", windows.get("1_bar"), windows.get("1/2"), seconds.get("1_bar"), 12345, 0, 48000, false, CONTROL_OFF_BY_ONE) != null;
        if (!caught.containsAll(List.of("1/16", "1/2", "4_bars")) || !off) fail("negative controls: dev.2's lanes caught for " + caught + " (want at least 1/16, 1/2, 4_bars), off by one caught " + off);
        else System.out.println("  ok   negative controls: 0.8.0-dev.2's lanes (each from its own resets) fail under a 1-bar viewer for sources at " + caught
                                + " (at 1 bar, the same grid, only when its newest reset lags the viewer's); an offset one sample off fails");
        timings(windows, seconds, changes);
        offGrid(windows, seconds);
        stress(windows, loops, seconds);
        if (runs == 0 || failed > 0) {
            System.out.println("LANE_FAIL " + failed + " of " + runs);
            System.exit(1);
        }
        System.out.println("  ok   " + runs + " runs: one instance (every window, the window changed while playing) poll for poll as 0.7.0-dev.1, the new grid "
                           + "and window from the first grid line after a change; every other instance (1/16, 1/2, 1 bar, 4 bars under 1 bar and 1/2, "
                           + "other insertion times, from stop and added while playing, Clear and Update, 48 and 44.1 kHz) on the viewer's grid and "
                           + "window, the viewer's samples exactly, from the first grid line both share, nothing before");
        System.out.println("LANE_OK");
    }

    static void fail(String what) {
        failed++;
        if (failed <= 15) System.out.println("  FAIL " + what);
    }

    /** One device's code word, its position counter moved on by k (inserted at another time). */
    static float shift(float code, int k) {
        int c = (int) Math.abs(code) - 1;
        float v = 1 + (((c >>> 5) + k) & (int) M) * 32 + (c & 31) + (c & ScopeModel.TAG);   // (the transport tag kept: it is the transport's, not the counter's)
        return code < 0 ? -v : v;
    }

    static final class Poller {
        final Random random;
        double next;
        Poller(long seed, double from) { random = new Random(seed); next = from + random.nextDouble() / 60; }
        boolean due(double now) {
            if (now < next) return false;
            next += 1 / 60.0 + (random.nextDouble() - 0.5) * 0.006;
            return true;
        }
    }

    static ItemCheck.Atom[] atoms() {
        ItemCheck.Atom[] a = new ItemCheck.Atom[8];
        for (int j = 0; j < 8; j++) a[j] = new ItemCheck.Atom();
        return a;
    }

    /** A Beat Oscilloscope history: its signal 2 the transport's 1/16 count (the marker's count=2). */
    static ScopeModel device() {
        ScopeModel m = new ScopeModel();
        m.indexSignal(1);
        return m;
    }

    /** The second set of atoms' frames (the count) into a history. */
    static void deliver2(ItemCheck.Atom[] atoms, ScopeModel model, long nanos, Random random) {
        List<Integer> ready = new ArrayList<>();
        for (int j = 0; j < 8; j++) if (atoms[j].state == 2) ready.add(j);
        Collections.shuffle(ready, random);
        for (int j : ready) { model.ingest(atoms[j].a.clone(), atoms[j].b.clone(), 1, nanos); atoms[j].state = 0; }
    }

    static void deliver(ItemCheck.Atom[] atoms, ScopeModel model, long nanos, Random random) {
        List<Integer> ready = new ArrayList<>();
        for (int j = 0; j < 8; j++) if (atoms[j].state == 2) ready.add(j);
        Collections.shuffle(ready, random);
        for (int j : ready) { model.ingest(atoms[j].a.clone(), atoms[j].b.clone(), 0, nanos); atoms[j].state = 0; }
    }

    /** One instance alone: Window `before` seconds (at 128 BPM), from sample `at` (if any) `after`. */
    static void single(String name, float[][] rows, double before, double after, long at, int sr) {
        runs++;
        long[] resets = ScenarioCheck.resets(rows);
        ScopeModel model = new ScopeModel();
        ItemCheck.Atom[] atoms = atoms();
        Poller poll = new Poller(7, 0);
        int bad = 0, polls = 0;
        String first = null;
        long gridFrom = at < 0 ? Long.MAX_VALUE : ScenarioCheck.firstFrom(resets, at + 1); // the change's reset
        long newGrid = gridFrom == Long.MAX_VALUE ? Long.MAX_VALUE : ScenarioCheck.firstFrom(resets, gridFrom + 1); // the next grid line
        for (int t = 0; t < rows.length; t++) {
            for (int j = 0; j < 8; j++) atoms[j].sample(rows[t][2 + j], rows[t][0]);
            double now = t / (double) sr;
            if (!poll.due(now)) continue;
            long nanos = (long) (now * 1e9);
            deliver(atoms, model, nanos, poll.random);
            double secs = at >= 0 && t >= at ? after : before;
            long window = model.window(secs * 48000.0 / sr);
            long cut = model.reveal(nanos);
            ScopeModel.Sweep s = ScopeModel.Sweep.plan(model, window, cut, model, 0, true, true);
            // 0.7.0-dev.1's decision (Scope.paint then)
            long start = model.sweepStart(window, cut);
            String why = null;
            if (start == ScopeModel.NONE) { if (s != null) why = "drew where 0.7 drew nothing"; }
            else if (s == null) why = "drew nothing where 0.7 drew";
            else {
                long end = Math.min(start + window, cut + 1);
                if (!model.free() && start != model.trigger()) end = Math.min(end, model.trigger());
                long p = model.previousStart(cut);
                long[] rest = model.remainder(window, start, end);
                if (s.start != start || s.end != end) why = "sweep [" + s.start + ", " + s.end + ") not 0.7's [" + start + ", " + end + ")";
                else if (p != ScopeModel.NONE ? s.keepStart != p || s.keepEnd != Math.min(p + window, start) : s.keepStart != ScopeModel.NONE) why = "Keep not 0.7's";
                else if (!Arrays.equals(rest, s.rest) || s.previous != model.previous()) why = "Update not 0.7's";
                // From the change's next grid line on (once its frames are in), every sweep starts on a reset of the new grid.
                if (why == null && newGrid != Long.MAX_VALUE && t >= newGrid + 2400) {
                    long[] r = ScenarioCheck.resetAt(resets, t, start);
                    if (r == null || r[0] < newGrid) why = "sweep from " + (r == null ? "no reset" : "sample " + r[0]) + ", not the new grid (from " + newGrid + ")";
                }
            }
            polls++;
            if (why != null) { bad++; if (first == null) first = String.format("%s at %.2f s", why, now); }
        }
        if (bad > 0) fail(String.format("one instance, %s, %d Hz: %d of %d polls: %s", name, sr, bad, polls, first));
    }

    /** A viewer at window `vs` seconds and another instance, its program's position k samples on, shown from `attach` s. */
    static final int CONTROL_OWN = 1, CONTROL_OFF_BY_ONE = 2;

    // ---------- How long a lane takes to line up: 0.8.0-dev.3's rules against these ----------

    /** 0.8.0-dev.3's Lineup: dropped when either history starts again or the estimate drifts past the tolerance. */
    static final class Dev3Lineup {
        long offset = ScopeModel.NONE;
        int ve, oe;

        long offset(ScopeModel viewer, ScopeModel own, long nanos) {
            double rough = viewer.rate() == own.rate() ? viewer.estimate(nanos) - own.estimate(nanos) : Double.NaN;
            double tolerance = viewer.rate() / 40.0;
            if (viewer.epoch() != ve || own.epoch() != oe) offset = ScopeModel.NONE;
            ve = viewer.epoch();
            oe = own.epoch();
            long found = ScopeModel.offset(viewer.resets(), own.resets(), rough, tolerance);
            if (found != ScopeModel.NONE) offset = found;
            else if (offset != ScopeModel.NONE && !Double.isNaN(rough) && Math.abs(offset - rough) > tolerance) offset = ScopeModel.NONE;
            return offset;
        }
    }

    /** 0.9.0-dev.2's Lineup: resets, then the tag's flips, near the estimate (no 1/16 numbers); the offset kept modulo 2^18. */
    static final class Dev2Lineup {
        long offset = ScopeModel.NONE, mod;
        int ve = -1, oe = -1;

        Dev2Lineup(long mod) { this.mod = mod; }

        long offset(ScopeModel viewer, ScopeModel own, long nanos) {
            double rough = viewer.rate() == own.rate() ? viewer.estimate(nanos) - own.estimate(nanos) : Double.NaN;
            double tolerance = viewer.rate() / 40.0;
            if (viewer.epoch() != ve || own.epoch() != oe) offset = ScopeModel.NONE;
            ve = viewer.epoch();
            oe = own.epoch();
            long found = ScopeModel.offset(viewer.resets(), own.resets(), rough, tolerance);
            if (found == ScopeModel.NONE) found = ScopeModel.offset(viewer.tags(), own.tags(), rough, tolerance);
            if (found != ScopeModel.NONE) { offset = found; mod = found & M; }
            else if (offset == ScopeModel.NONE && mod != ScopeModel.NONE && !Double.isNaN(rough)) {
                long r = Math.round(rough), x = (mod - r) & M, d = r + (x >= ScopeModel.TS_MOD / 2 ? x - ScopeModel.TS_MOD : x);
                if (Math.abs(d - rough) <= tolerance) offset = d;
            }
            return offset;
        }
    }

    /** One timing run. Times in seconds; hide: both histories off screen [from, to) (the big view closed); late: the source's frames handed over `lateBy` s late in [from, to). */
    static final class Timing {
        float[][] v, s;
        double vs, showAt = 0, event, hideFrom = -1, hideTo = -1, lateFrom = -1, lateTo = -1, lateBy = 0;
        // Bitwig's handover, harsher than the 60 Hz polls: frames handed over only at batch boundaries (each side its own
        // phase; an atom not taken can't capture again, so it leaves a hole), and stalls with no handover at all.
        double batch = 0, phaseV = 0, phaseS = 0, stallEvery = 0, stallFor = 0;
        int k = 12345;
        boolean dev3, dev2;   // 0.8.0-dev.3's rules, 0.9.0-dev.2's rules; else these
        long known = ScopeModel.NONE;   // an offset modulo 2^18 remembered from before (these rules only)
        // Results: the first poll from `event` with the lane drawn exactly; polls from `event` + 2.5 s on where the viewer
        // draws and the lane doesn't; the viewer's own first sweep from `event`.
        double aligned = -1, viewerFrom = -1;
        int gaps;
        long mod = ScopeModel.NONE;
    }

    static Timing time(Timing c) {
        int sr = 48000;
        ScopeModel mv = device(), ms = null;
        Dev3Lineup old = new Dev3Lineup();
        Dev2Lineup dev2 = new Dev2Lineup(ScopeModel.NONE);
        ScopeModel.Lineup lineup = new ScopeModel.Lineup(c.known);
        ItemCheck.Atom[] av = atoms(), as = atoms(), av2 = atoms(), as2 = atoms();
        Poller poll = new Poller(5, 0);
        java.util.ArrayDeque<Object[]> late = new java.util.ArrayDeque<>();
        boolean reopened = false;
        int e0 = Integer.MIN_VALUE;
        long[] bv = {Long.MIN_VALUE}, bs = {Long.MIN_VALUE};
        int n = Math.min(c.v.length, c.s.length);
        for (int t = 0; t < n; t++) {
            double now = t / (double) sr;
            boolean hidden = now >= c.hideFrom && now < c.hideTo;
            if (hidden) {   // off screen: the atoms aren't observed
                for (int j = 0; j < 8; j++) { av[j].state = 0; av[j].prev = c.v[t][2 + j]; as[j].state = 0; as[j].prev = shift(c.s[t][2 + j], c.k); }
                continue;
            }
            if (c.hideTo > 0 && now >= c.hideTo && !reopened) {   // the big view reopened: its item made again (a new Lineup)
                reopened = true;
                old = new Dev3Lineup();
                dev2 = new Dev2Lineup(dev2.mod);
                lineup = new ScopeModel.Lineup(lineup.mod());
            }
            for (int j = 0; j < 8; j++) { av[j].sample(c.v[t][2 + j], c.v[t][0]); av2[j].sample(c.v[t][2 + j], c.v[t][1]); }
            if (now >= c.showAt) {
                if (ms == null) { ms = device(); if (mv.rateKnown()) ms.setRate(mv.rate()); }
                for (int j = 0; j < 8; j++) { float code = shift(c.s[t][2 + j], c.k); as[j].sample(code, c.s[t][0]); as2[j].sample(code, c.s[t][1]); }
            }
            if (!poll.due(now)) continue;
            if (c.stallEvery > 0 && now % c.stallEvery < c.stallFor) continue;   // a stall: nothing handed over, nothing painted
            long nanos = (long) (now * 1e9);
            boolean takeV = c.batch == 0 || batchDue(now + c.phaseV, c.batch, bv), takeS = c.batch == 0 || batchDue(now + c.phaseS, c.batch, bs);
            if (takeV) { deliver(av, mv, nanos, poll.random); deliver2(av2, mv, nanos, poll.random); }
            if (ms == null) continue;
            boolean isLate = now >= c.lateFrom && now < c.lateTo;
            for (int sig = 0; sig < 2; sig++) {
                ItemCheck.Atom[] set = sig == 0 ? as : as2;
                for (int j = 0; j < 8; j++) if (takeS && set[j].state == 2) {
                    late.add(new Object[]{set[j].a.clone(), set[j].b.clone(), now + (isLate ? c.lateBy : 0), sig});
                    set[j].state = 0;
                }
            }
            while (!late.isEmpty() && (double) late.peek()[2] <= now) { Object[] f = late.poll(); ms.ingest((float[]) f[0], (float[]) f[1], (int) f[3], nanos); }
            long window = mv.window(c.vs);
            long cut = mv.reveal(nanos);
            long offset = c.dev3 ? old.offset(mv, ms, nanos) : c.dev2 ? dev2.offset(mv, ms, nanos) : lineup.offset(mv, ms, nanos);
            ScopeModel.Sweep own = ScopeModel.Sweep.plan(mv, window, cut, mv, 0, false, false);
            ScopeModel.Sweep lane = ScopeModel.Sweep.plan(mv, window, cut, ms, offset, false, false);
            if (c.dev3 && lane != null && ms.first() > lane.start) lane = null;   // 0.8.0-dev.3: nothing until its history holds the sweep's start
            boolean exact = lane != null && own != null && ((lane.start - own.start - c.k) & M) == 0;
            if (lane != null && !exact) { c.aligned = -2; return c; }   // drawn misaligned: never acceptable
            if (now >= c.event) {
                if (e0 == Integer.MIN_VALUE) e0 = mv.epoch();
                if (own != null && c.viewerFrom < 0 && (c.hideTo < 0 || mv.epoch() != e0)) c.viewerFrom = now - c.event;   // (reopened: its new history's first sweep)
                if (exact && c.aligned < 0) c.aligned = now - c.event;
                if (own != null && lane == null && now >= c.event + 2.5) c.gaps++;
            }
        }
        c.mod = lineup.mod();
        return c;
    }

    /** Whether a new batch has begun since the last handover (and marks it taken). */
    static boolean batchDue(double now, double batch, long[] last) {
        long b = (long) Math.floor(now / batch);
        if (b == last[0]) return false;
        last[0] = b;
        return true;
    }

    static String secs(double x) {
        return x == -2 ? "MISALIGNED" : x < 0 ? "never" : String.format("%.2f s", x);
    }

    /** The waits, measured: each case under 0.8.0-dev.3's rules and these. Fails if these are ever slower or misaligned. */
    static void timings(Map<String, float[][]> windows, Map<String, Double> seconds, List<String[]> changes) throws IOException {
        float[][] v = windows.get("1_bar");
        double vs = seconds.get("1_bar"), play = 256 / 48000.0;
        List<String> lines = new ArrayList<>();
        java.util.function.BiConsumer<String, java.util.function.Function<Boolean, Timing>> both = (name, make) -> {
            Timing a = time(make.apply(true)), b = time(make.apply(false));
            lines.add(String.format("  TIMING %-58s 0.8.0-dev.3 %-10s now %-10s%s", name, secs(a.aligned), secs(b.aligned),
                                    (a.gaps + b.gaps > 0 ? String.format("  (lane missing after it: %d polls, now %d)", a.gaps, b.gaps) : "")
                                    + (name.contains("reopened") ? "  (the viewer's own first sweep: " + secs(b.viewerFrom) + ")" : "")));
            if (b.aligned == -2 || b.aligned < 0 || (a.aligned >= 0 && b.aligned > Math.max(a.aligned + 0.02, TARGET)) || b.aligned > BEAT_S || b.gaps > a.gaps)
                fail("timing: " + name + ": now " + secs(b.aligned) + " (gaps " + b.gaps + ") against 0.8.0-dev.3's " + secs(a.aligned) + " (gaps " + a.gaps + ")");
        };
        for (String s : windows.keySet()) {
            float[][] src = windows.get(s);
            both.accept("play from stop, source " + s, d -> { Timing c = new Timing(); c.v = v; c.s = src; c.vs = vs; c.dev3 = d; c.event = play; return c; });
            both.accept("ticked at 5.7 s, source " + s + ", first time", d -> { Timing c = new Timing(); c.v = v; c.s = src; c.vs = vs; c.dev3 = d; c.showAt = c.event = 5.7; return c; });
            for (double at : new double[]{5.7, 6.31, 7.02}) {   // lined up by the transport's 1/16 tag: within a 1/16 (117 ms at 128 BPM) and the frames' delay
                Timing c = new Timing(); c.v = v; c.s = src; c.vs = vs; c.showAt = c.event = at;
                time(c);
                if (!(c.aligned >= 0 && c.aligned <= 0.25)) fail("timing: source " + s + " ticked at " + at + " s: first lined up after " + secs(c.aligned) + ", want within 0.25 s (the 1/16 tag)");
                else if (at == 5.7) lines.add(String.format("  TIMING %-58s %s, %s", "ticked first time, by the 1/16 tag, source " + s, secs(c.aligned), "(also at 6.31 and 7.02 s: within 0.25 s)"));
            }
            Timing first = new Timing(); first.v = v; first.s = src; first.vs = vs; long mod = time(first).mod;   // found in an earlier showing
            both.accept("ticked again at 5.7 s, source " + s, d -> { Timing c = new Timing(); c.v = v; c.s = src; c.vs = vs; c.dev3 = d; c.showAt = c.event = 5.7; c.known = mod; return c; });
            both.accept("big view reopened after 2 s closed (6-8 s), source " + s, d -> { Timing c = new Timing(); c.v = v; c.s = src; c.vs = vs; c.dev3 = d; c.hideFrom = 6; c.hideTo = c.event = 8; return c; });
            both.accept("source's frames 40 ms late (4-7 s), source " + s, d -> { Timing c = new Timing(); c.v = v; c.s = src; c.vs = vs; c.dev3 = d; c.lateFrom = 4; c.lateTo = 7; c.lateBy = 0.04; c.event = 3; return c; });
        }
        for (String[] ch : changes) {
            if (!ch[2].startsWith("change_1_bar_to")) continue;
            float[][] vc = ScenarioCheck.read(Path.of(ch[0]));
            String[] g = ch[1].split(":");
            double at = Long.parseLong(g[2]) / 48000.0;
            both.accept("viewer's Window " + ch[2].substring(7).replace("_", " ") + " at 9.3 beats, source 1/2", d -> { Timing c = new Timing(); c.v = vc; c.s = windows.get("1/2"); c.vs = Double.parseDouble(g[0]); c.dev3 = d; c.event = at; return c; });
        }
        for (String l : lines) System.out.println(l);
        System.out.println("  (Lanes and Overlay: the band layout is the only thing View changes; no lane state is read or reset by it, so switching has no wait.)");
    }


    // ---------- First alignment under Bitwig's real handover (the user's "sometimes up to 4 bars") ----------

    static final double BEAT_S = 60.0 / 128;   // one beat at 128 BPM: the user's bound ("some lag ... but not whole bars")
    static final double TARGET = 0.15;

    /**
     * A newly ticked pair under handover conditions Bitwig can give, which the 60 Hz polls above don't: the source's
     * frames handed over 20 to 100 ms after the viewer's (other tracks' buffer timing, delay compensation), batches of
     * 40 and 50 ms at different phases, 150 ms stalls every second, a mix; plain and under a 2-bar loop; sources at
     * every window under a 1-Bar viewer; ticked at five moments. These rules must line every case up, on the right
     * 1/16 (never drawn misaligned), within a beat; 0.9.0-dev.2's rules (the negative control) must fail the skewed ones.
     */
    static void stress(Map<String, float[][]> windows, Map<String, float[][]> loops, Map<String, Double> seconds) {
        String[] names = {"plain", "20 ms later", "30 ms later", "40 ms later", "60 ms later", "100 ms later", "batches 40 ms", "batches 50 ms",
                          "stalls 150 ms", "batches 40 ms + 30 ms later", "500 ms later"};
        double worst = 0;
        String worstCase = "";
        int cases = 0, onTarget = 0, dev2Failed = 0, dev2Skewed = 0;
        List<Double> all = new ArrayList<>(), afterLine = new ArrayList<>();   // seconds to line up; and past the next 1/16 line after the tick
        List<String> rows = new ArrayList<>();
        for (boolean looped : new boolean[]{false, true}) {
            Map<String, float[][]> set = looped ? loops : windows;
            float[][] v = set.get("1_bar");
            if (v == null) { fail("stress: no " + (looped ? "loop " : "") + "1-bar run"); return; }
            for (String sName : set.keySet()) {
                for (int i = 0; i < names.length; i++) {
                    double rowWorst = 0;
                    int rowDev2 = 0;
                    for (double at : new double[]{5.7, 6.31, 7.02, 8.4, 9.13}) {
                        for (boolean d2 : new boolean[]{false, true}) {
                            Timing c = new Timing();
                            c.v = v; c.s = set.get(sName); c.vs = seconds.get("1_bar"); c.showAt = c.event = at; c.dev2 = d2;
                            switch (i) {
                                case 1 -> { c.lateFrom = 0; c.lateTo = 99; c.lateBy = 0.020; }
                                case 2 -> { c.lateFrom = 0; c.lateTo = 99; c.lateBy = 0.030; }
                                case 3 -> { c.lateFrom = 0; c.lateTo = 99; c.lateBy = 0.040; }
                                case 4 -> { c.lateFrom = 0; c.lateTo = 99; c.lateBy = 0.060; }
                                case 5 -> { c.lateFrom = 0; c.lateTo = 99; c.lateBy = 0.100; }
                                case 6 -> { c.batch = 0.040; c.phaseS = 0.020; }
                                case 7 -> { c.batch = 0.050; c.phaseS = 0.030; }
                                case 8 -> { c.stallEvery = 1; c.stallFor = 0.15; }
                                case 9 -> { c.batch = 0.040; c.phaseS = 0.020; c.lateFrom = 0; c.lateTo = 99; c.lateBy = 0.030; }
                                case 10 -> { c.lateFrom = 0; c.lateTo = 99; c.lateBy = 0.500; }   // (the user's first sync, 28 Nov: the estimate about 0.4 s off)
                            }
                            time(c);
                            double bound = i == 10 ? c.lateBy + TARGET : BEAT_S;   // (frames that arrive 0.5 s late can't line up sooner than they arrive)
                            boolean ok = c.aligned >= 0 && c.aligned <= bound;
                            if (d2) {
                                if (i >= 1 && i <= 5) { dev2Skewed++; if (!ok) { dev2Failed++; rowDev2++; } }
                                continue;
                            }
                            cases++;
                            if (!ok) fail(String.format("stress: %s%s source %s ticked at %.2f s: %s (want on the right 1/16 within %.2f s)",
                                                        looped ? "looped, " : "", names[i], sName, at, secs(c.aligned), bound));
                            if (c.aligned >= 0) {
                                if (c.aligned <= TARGET) onTarget++;
                                all.add(c.aligned);
                                double line = (PLAY + Math.ceil((at * 48000 - PLAY) / SIXTEENTH) * SIXTEENTH) / 48000.0;
                                afterLine.add(c.aligned - (line - at));
                                rowWorst = Math.max(rowWorst, c.aligned);
                                if (c.aligned > worst) { worst = c.aligned; worstCase = (looped ? "looped, " : "") + names[i] + ", source " + sName + ", ticked at " + at + " s"; }
                            }
                        }
                    }
                    if (sName.equals("1/16") || sName.equals("4_bars"))
                        rows.add(String.format("  STRESS %-8s %-28s source %-7s worst %.2f s%s", looped ? "loop" : "", names[i], sName, rowWorst,
                                               i >= 1 && i <= 5 ? String.format("  (0.9.0-dev.2's rules: %d of 5 ticks failed)", rowDev2) : ""));
                }
            }
        }
        for (String r : rows) System.out.println(r);
        Collections.sort(all);
        Collections.sort(afterLine);
        if (!all.isEmpty()) {
            java.util.function.BiFunction<List<Double>, Double, Double> q = (l, f) -> l.get(Math.min(l.size() - 1, (int) Math.floor(f * l.size())));
            System.out.printf("  SPREAD time to line up over %d cases: min %.3f s, median %.3f s, 90%% %.3f s, max %.3f s; after the next 1/16 line past the tick: median +%.0f ms, 90%% +%.0f ms, max +%.0f ms (a 1/16 is %.0f ms)%n",
                              all.size(), all.get(0), q.apply(all, 0.5), q.apply(all, 0.9), all.get(all.size() - 1),
                              1000 * q.apply(afterLine, 0.5), 1000 * q.apply(afterLine, 0.9), 1000 * afterLine.get(afterLine.size() - 1), 1000.0 * SIXTEENTH / 48000);
        }
        if (dev2Failed < dev2Skewed) fail("stress: negative control: 0.9.0-dev.2's rules lined up " + (dev2Skewed - dev2Failed) + " of " + dev2Skewed + " skewed cases within a beat");
        System.out.printf((failed == 0 ? "  ok   " : "  (with failures above) ") + "first alignment of a newly ticked pair: %d cases (skew 20-100 ms, batches, stalls, a 2-bar loop, every window, five moments), each required on the right 1/16 within a beat (0.47 s); %d within the 0.15 s target; worst %.2f s (%s). Negative control: 0.9.0-dev.2's rules failed %d of %d skewed cases%n",
                          cases, onTarget, worst, worstCase, dev2Failed, dev2Skewed);
    }

    // ---------- Off-grid content: drawn where it was played ----------

    static final int SIXTEENTH = 5625, PLAY = 6400, LATE = 336;   // a 1/16 at 128 BPM, 48 kHz; play at sample 6400 (beat 0, device_test.py's play); 7 ms

    /** A run's rows with the signal replaced: a transient (24 samples at 1) at every 1/16 line + 7 ms, silence elsewhere. */
    static float[][] transients(float[][] rows) {
        float[][] out = new float[rows.length][];
        for (int t = 0; t < rows.length; t++) {
            out[t] = rows[t].clone();
            int x = t - PLAY - LATE;
            float v = x >= 0 && x % SIXTEENTH < 24 ? 1f : 0f;
            out[t][0] = v;   // (column 1 stays the transport's count)
        }
        return out;
    }

    /** The first sample of a sweep [from, to) at 1 or more: its distance from `from`, or -1. */
    static long firstHit(ScopeModel m, long from, long to) {
        float[] o = new float[2];
        for (long x = from; x < to; x++) if (m.range(0, x, x + 1, o) && o[1] > 0.5f) return x - from;
        return -1;
    }

    /**
     * Content off the grid (a transient 7 ms after every 1/16 line, in the viewer and in each source) is drawn at exactly
     * the sample it was played, in the viewer's band and in every lane, at every poll: its distance from the sweep's
     * start is the played distance from the viewer's grid line (336 samples past a 1/16 line), never moved to the grid.
     * The transport's tag only lines histories up.
     */
    static void offGrid(Map<String, float[][]> windows, Map<String, Double> seconds) {
        float[][] v = transients(windows.get("1_bar"));
        double vs = seconds.get("1_bar");
        int checked = 0;
        for (String sName : windows.keySet()) {
            float[][] src = transients(windows.get(sName));
            for (double attach : new double[]{0, 5.7}) {
                runs++;
                int k = 12345, sr = 48000;
                ScopeModel mv = device(), ms = null;
                ScopeModel.Lineup lineup = new ScopeModel.Lineup();
                ItemCheck.Atom[] av = atoms(), as = atoms(), av2 = atoms(), as2 = atoms();
                Poller poll = new Poller(11, 0);
                String bad = null;
                int n = Math.min(v.length, src.length), polls = 0;
                for (int t = 0; t < n && bad == null; t++) {
                    for (int j = 0; j < 8; j++) { av[j].sample(v[t][2 + j], v[t][0]); av2[j].sample(v[t][2 + j], v[t][1]); }
                    double now = t / (double) sr;
                    if (now >= attach) {
                        if (ms == null) { ms = device(); if (mv.rateKnown()) ms.setRate(mv.rate()); }
                        for (int j = 0; j < 8; j++) { float code = shift(src[t][2 + j], k); as[j].sample(code, src[t][0]); as2[j].sample(code, src[t][1]); }
                    }
                    if (!poll.due(now)) continue;
                    long nanos = (long) (now * 1e9);
                    deliver(av, mv, nanos, poll.random); deliver2(av2, mv, nanos, poll.random);
                    if (ms == null) continue;
                    deliver(as, ms, nanos, poll.random); deliver2(as2, ms, nanos, poll.random);
                    long window = mv.window(vs), cut = mv.reveal(nanos);
                    long offset = lineup.offset(mv, ms, nanos);
                    ScopeModel.Sweep own = ScopeModel.Sweep.plan(mv, window, cut, mv, 0, false, false);
                    ScopeModel.Sweep lane = ScopeModel.Sweep.plan(mv, window, cut, ms, offset, false, false);
                    if (own == null || ++polls % 7 != 0) continue;
                    // The viewer's sweep start as a sample: its positions are the sample counter (inserted at sample 0).
                    long start = t - ((t - own.start) & M);
                    long want = -1;
                    for (long x = start; x < start + (own.end - own.start); x++) if (x - PLAY - LATE >= 0 && (x - PLAY - LATE) % SIXTEENTH == 0) { want = x - start; break; }
                    long gotOwn = firstHit(mv, own.start, own.end);
                    if (gotOwn != want) bad = String.format("the viewer's transient drawn %d samples into the sweep, played %d (at %.2f s)", gotOwn, want, now);
                    if (lane != null && bad == null) {
                        long gotLane = firstHit(ms, Math.max(lane.start, ms.first()), lane.end);
                        long laneFrom = Math.max(lane.start, ms.first()) - lane.start;
                        long wantLane = -1;
                        for (long x = start + laneFrom; x < start + (lane.end - lane.start); x++) if (x - PLAY - LATE >= 0 && (x - PLAY - LATE) % SIXTEENTH == 0) { wantLane = x - start - laneFrom; break; }
                        if (gotLane != wantLane) bad = String.format("source %s's transient drawn %d samples into the lane, played %d (at %.2f s)", sName, gotLane, wantLane, now);
                        else checked++;
                    }
                }
                if (bad != null) fail("off-grid content, source " + sName + " shown at " + attach + " s: " + bad);
            }
        }
        if (checked == 0) fail("off-grid content: no lane was checked");
        else System.out.println("  ok   off-grid content (a transient 7 ms, 336 samples, after every 1/16 line): drawn exactly where it was played in the viewer and in "
                                + "every lane (" + checked + " lane sweeps checked, sources 1/16, 1/2, 1 bar, 4 bars, from stop and ticked while playing): never moved to the grid");
    }

    /** dev.2's band for another instance: its own last trigger and its own reveal, the viewer's window. */
    static ScopeModel.Sweep dev2(ScopeModel ms, long window, long nanos) {
        long cut = ms.reveal(nanos), start = ms.sweepStart(window, cut);
        if (start == ScopeModel.NONE) return null;
        ScopeModel.Sweep x = new ScopeModel.Sweep();
        x.start = start;
        x.end = Math.min(start + window, cut + 1);
        if (start != ms.trigger()) x.end = Math.min(x.end, ms.trigger());
        return x;
    }

    /** Null when right, else what went wrong. */
    static String lanes(String vName, String sName, float[][] v, float[][] s, double vs, int k, double attach, int sr, boolean update, int control) {
        String name = String.format("viewer %s, source %s, offset %d, shown at %.2f s, %d Hz, %s", vName, sName, k, attach, sr, update ? "Update" : "Clear");
        long[] vr = ScenarioCheck.resets(v), sr2 = ScenarioCheck.resets(s);
        Set<Long> vset = new HashSet<>();
        for (long x : vr) vset.add(x);
        long shownAt = (long) (attach * sr);
        // The first reset both share once the source's atoms capture.
        long lock = Long.MAX_VALUE;
        for (long x : sr2) if (x >= shownAt + TURN && vset.contains(x)) { lock = x; break; }
        if (lock == Long.MAX_VALUE) return name + ": no shared reset in the run";
        ScopeModel mv = device();
        ScopeModel ms = null;
        ScopeModel.Lineup lineup = new ScopeModel.Lineup();
        ItemCheck.Atom[] av = atoms(), as = atoms(), av2 = atoms(), as2 = atoms();
        Poller poll = new Poller(k + (long) (attach * 100) + sr, 0);
        int bad = 0, polls = 0, drawnLanes = 0, kept = 0;
        String first = null;
        int n = Math.min(v.length, s.length);
        for (int t = 0; t < n; t++) {
            for (int j = 0; j < 8; j++) { av[j].sample(v[t][2 + j], v[t][0]); av2[j].sample(v[t][2 + j], v[t][1]); }
            if (t >= shownAt) {
                if (ms == null) {
                    ms = device();
                    if (mv.rateKnown()) ms.setRate(mv.rate()); // as Scope.Source.of
                }
                for (int j = 0; j < 8; j++) { float code = shift(s[t][2 + j], k); as[j].sample(code, s[t][0]); as2[j].sample(code, s[t][1]); }
            }
            double now = t / (double) sr;
            if (!poll.due(now)) continue;
            long nanos = (long) (now * 1e9);
            deliver(av, mv, nanos, poll.random); deliver2(av2, mv, nanos, poll.random);
            if (ms == null) continue;
            deliver(as, ms, nanos, poll.random); deliver2(as2, ms, nanos, poll.random);
            long window = mv.window(vs * 48000.0 / sr);
            long cut = mv.reveal(nanos);
            long offset = lineup.offset(mv, ms, nanos);
            ScopeModel.Grid grid = vName.equals("1/2") ? new ScopeModel.Grid(2, 0, 4) : new ScopeModel.Grid(0, 1, 4);   // the viewer's grid, as Scope passes it
            ScopeModel.Sweep own = ScopeModel.Sweep.plan(mv, window, cut, mv, 0, true, update, grid);
            ScopeModel.Sweep lane = control == CONTROL_OWN ? dev2(ms, window, nanos)
                                  : ScopeModel.Sweep.plan(mv, window, cut, ms, control == CONTROL_OFF_BY_ONE && offset != ScopeModel.NONE ? offset + 1 : offset, true, update, grid);
            polls++;
            String why = null;
            if (lane != null) {
                drawnLanes++;
                if (own == null) why = "a lane drawn while the viewer draws nothing";
                else if (((lane.start - own.start - k) & M) != 0) why = "lane starts " + (((lane.start - own.start - k) & M)) + " samples (mod 2^18) off the viewer's line";
                else if (control != CONTROL_OWN && lane.end - lane.start != own.end - own.start) why = "lane drawn to " + (lane.end - lane.start) + ", the viewer to " + (own.end - own.start);
                else if (lane.keepStart != ScopeModel.NONE && own.keepStart == ScopeModel.NONE) why = "Keep drawn without the viewer's";
                else if (lane.keepStart != ScopeModel.NONE && (((lane.keepStart - own.keepStart - k) & M) != 0 || lane.keepEnd - lane.keepStart != own.keepEnd - own.keepStart)) why = "Keep not the viewer's previous sweep";
                else if (lane.rest != null && (own.rest == null || lane.rest[0] - lane.previous != own.rest[0] - own.previous || lane.rest[1] - lane.previous != own.rest[1] - own.previous
                                               || ((lane.previous - own.previous - k) & M) != 0)) why = "Update's rest not the viewer's";
                else if (update && own.rest != null && lane.rest == null && lane.previous != ScopeModel.NONE && lane.previous >= ms.first()) why = "Update's rest missing";
                if (lane.rest != null) kept++;
            } else if (own != null && t >= lock + 2400) {
                // Drawn at every poll from the shared reset on (its frames in), while the viewer draws from that line on.
                long[] r = ScenarioCheck.resetAt(vr, t, own.start);
                if (r != null && r[0] >= lock) why = "no lane at " + String.format("%.3f", (t - lock) / (double) sr) + " s after the shared reset";
            }
            if (why != null) { bad++; if (first == null) first = String.format("%s at %.2f s", why, now); }
        }
        if (drawnLanes == 0) return name + ": the lane never drew";
        if (update && kept == 0) return name + ": Update never kept a previous sweep in the lane";
        return bad > 0 ? String.format("%s: %d of %d polls: %s", name, bad, polls, first) : null;
    }
}
