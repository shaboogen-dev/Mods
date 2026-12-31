package patchbay.mods.nitro_panel_items;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Offline check of what Beat Oscilloscope's scope shows, poll by poll, in the moments that went wrong in Bitwig: the device
 * inserted while the transport plays (the scope on screen at once, or a moment later), the transport stopped and played
 * again, and the scope off screen for a while (another track selected, the panel closed). The program's own output
 * (written by device_test.py) goes through the models of Bitwig's oscilloscope atoms (ItemCheck.Atom), which capture only
 * while the scope is on screen, into the scope item's history (Nitro: Panel Items' ScopeModel, from its source); at each
 * UI poll (60 a second, with jitter, the ready frames taken in a shuffled order) the item decides what it draws, as
 * Scope.paint does.
 *
 * What must show:
 * - playing: a sweep at every poll from the first reset of each play period on (a moment after it, for the frames to
 *   arrive); nothing before the first reset after an insertion. A scope that comes on screen with nothing in its history
 *   (just inserted, back after longer than the history bridges, or before anything was ever captured) is clear until
 *   the first reset it sees (an atom starts capturing at its next turn), as after an insertion. After a stop shorter
 *   than the item's hole limit (ScopeModel.SKIP samples) the clear is found once the hole is known not to fill;
 * - stopped: the last sweep, once one was shown, and from 0.3 s after the stop (the reveal catching up) exactly the same
 *   sweep at every poll.
 * - (0.9.0-dev.5) every sweep starts where the transport puts it: a reset of the program (a grid line, the clear, a jump),
 *   or a grid line the transport count crosses where the reset itself was missed (the scope draws from the latest grid
 *   line it holds instead of waiting for the next reset). Scope's own decision is used: ScopeModel.Sweep.plan with the
 *   device's grid.
 * Each scenario runs with On Reset at Clear and at Update. With Update, where the sweep starts at a play period's first
 * reset (the clear, or an insertion's first grid line) nothing is kept; at a later reset the scope saw whole, the previous
 * sweep is kept from exactly the cursor's place to its end, every sample there, and shrinks as the cursor moves.
 * The resets are read from the code words themselves, so this checks the item against whatever the program sends;
 * device_test.py checks where the program puts them.
 *
 *   java -cp out patchbay.mods.nitro_panel_items.ScenarioCheck scenarios.txt
 *   scenarios.txt: per line "file window_seconds [hide:from:to] name" (samples)
 */
public final class ScenarioCheck {
    static final int SR = 48000;
    static final int TURN = 640;   // an atom's turn: one starts capturing within this many samples of coming on screen
    static final double[] ON_SCREEN = {0, 0.08, 0.4};   // seconds after the insertion

    public static void main(String[] args) throws IOException {
        int runs = 0, failed = 0;
        for (String line : Files.readAllLines(Path.of(args[0]))) {
            if (line.isBlank()) continue;
            String[] f = line.trim().split("\\s+");
            float[][] rows = read(Path.of(f[0]));
            double window = Double.parseDouble(f[1]);
            long[] hide = null;
            int i = 2;
            if (f.length > 2 && f[2].startsWith("hide:")) {
                String[] h = f[2].split(":");
                hide = new long[]{Long.parseLong(h[1]), Long.parseLong(h[2])};
                i = 3;
            }
            String name = String.join(" ", Arrays.copyOfRange(f, i, f.length));
            for (boolean update : new boolean[]{false, true}) {
                for (double attach : ON_SCREEN) {
                    for (long seed = 1; seed <= 2; seed++) {
                        runs++;
                        String bad = run(rows, window, (long) (attach * SR), seed, hide, update, gridOf(window, name));
                        if (bad != null) {
                            failed++;
                            if (failed <= 12) System.out.printf("  FAIL %s, %s, on screen %.2f s after insertion, seed %d: %s%n", name,
                                                                update ? "Update" : "Clear", attach, seed, bad);
                        }
                    }
                }
            }
        }
        if (runs == 0 || failed > 0) {
            System.out.println("SCENARIO_FAIL " + failed + " of " + runs);
            System.exit(1);
        }
        System.out.println("  ok   " + runs + " scenarios (inserted while playing, stopped and played again, off screen; On Reset at Clear and at Update): "
                           + "a sweep at every poll from each play's first reset, nothing before an insertion's first reset, the same picture at every "
                           + "poll while stopped; with Update, the previous sweep kept right of the cursor from it on and replaced as it passes, "
                           + "nothing kept from before a play's clear or an insertion");
        System.out.println("SCENARIO_OK");
    }

    static float[][] read(Path file) throws IOException {
        ByteBuffer buf = ByteBuffer.wrap(Files.readAllBytes(file)).order(ByteOrder.LITTLE_ENDIAN);
        int n = buf.remaining() / 40;
        float[][] rows = new float[n][10];
        for (int t = 0; t < n; t++) for (int k = 0; k < 10; k++) rows[t][k] = buf.getFloat();
        return rows;
    }

    static boolean playing(float[] row) {
        for (int j = 0; j < 8; j++) if (row[2 + j] > 0) return true;
        return false;
    }

    static int count(float[] row) {
        return ((int) Math.abs(row[2]) - 1) & 3;
    }

    /** Every sample whose reset count differs from the sample before's. */
    static long[] resets(float[][] rows) {
        List<Long> out = new ArrayList<>();
        for (int t = 1; t < rows.length; t++) if (count(rows[t]) != count(rows[t - 1])) out.add((long) t);
        return out.stream().mapToLong(Long::longValue).toArray();
    }

    static long firstFrom(long[] resets, long t) {
        for (long x : resets) if (x >= t) return x;
        return Long.MAX_VALUE;
    }

    /** One scenario: null when every poll shows what it must, else what went wrong. */
    static final long MASK = ScopeModel.TS_MOD - 1;   // the model's positions and the samples agree modulo the counter's wrap

    /** The reset at or before sample t whose position matches p (modulo the wrap), and the one before it: {that, before}. */
    static long[] resetAt(long[] resets, long t, long p) {
        for (int i = resets.length - 1; i >= 0; i--) {
            if (resets[i] > t) continue;
            if ((resets[i] & MASK) == (p & MASK)) return new long[]{resets[i], i > 0 ? resets[i - 1] : Long.MIN_VALUE};
            if (t - resets[i] > ScopeModel.TS_MOD) break;
        }
        return null;
    }

    /** The scenario's grid, from its window (seconds at 128 BPM) and its bar ("in a bar of 3.5" in its name; else 4). */
    static ScopeModel.Grid gridOf(double seconds, String name) {
        double bar = 4;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("in_a_bar_of_([0-9.]+)").matcher(name);
        if (m.find()) bar = Double.parseDouble(m.group(1));
        double beats = seconds * 128 / 60;
        return beats >= bar - 1e-6 ? new ScopeModel.Grid(0, (int) Math.round(beats / bar), bar) : new ScopeModel.Grid(beats, 0, bar);
    }

    /**
     * Whether a sweep's start is where the transport puts it (0.9.0-dev.5: the first sweep from the last grid line, held
     * or placed from the count, instead of waiting for a reset): a reset of the program (a grid line, the clear, a jump), a
     * grid line the count crosses, or, for a line before the history's first sample, its place from the count (within a
     * 256th of a beat). Positions are the samples' row numbers modulo 2^18.
     */
    static boolean onGrid(float[][] rows, long[] resets, long start, int t, ScopeModel.Grid g) {
        // (A sweep start more than 2^18 samples back maps a counter wrap away: each wrap is tried.)
        for (long row = t - ((t - start) & MASK); row > -ScopeModel.TS_MOD; row -= ScopeModel.TS_MOD) if (onGridAt(rows, resets, row, g)) return true;
        return false;
    }

    static boolean onGridAt(float[][] rows, long[] resets, long row, ScopeModel.Grid g) {
        for (long r : resets) if (r == row) return true;
        int r0 = (int) Math.max(1, Math.min(rows.length - 1, row));
        if (row >= 1 && row < rows.length && g.index(rows[(int) row - 1][1]) != g.index(rows[(int) row][1])) return true;
        // Placed: the true line is where the count crosses into the grid step of the sample at r0, or before row 0.
        long idx = g.index(rows[r0][1]);
        int r = r0;
        while (r > 0 && g.index(rows[r - 1][1]) == idx) r--;
        double expected = r > 0 ? r : -(rows[0][1] - g.lineAtOrBefore(rows[0][1])) / 256.0 * 22500;
        int next = r0;   // (a line placed a sample early sits just before the step it starts)
        while (next < rows.length - 1 && g.index(rows[next + 1][1]) == idx) next++;
        return Math.abs(row - expected) <= 100 || Math.abs(row - (next + 1)) <= 100;
    }

    /** Where a sweep started, for a failure: its row, the nearest reset, the counts there, whether the line was placed. */
    static String where(float[][] rows, long[] resets, long start, int t, ScopeModel.Grid g, ScopeModel model) {
        long row = t - ((t - start) & MASK), near = Long.MAX_VALUE;
        for (long r : resets) if (Math.abs(r - row) < Math.abs(near - row)) near = r;
        int r0 = (int) Math.max(1, Math.min(rows.length - 1, row));
        return "row " + row + " at t " + t + ", nearest reset " + near + ", count " + rows[r0 - 1][1] + " -> " + rows[r0][1] + ", trigger " + model.trigger() + " start " + start + (model.lineEstimated() ? ", placed" : ", held") + ", epoch " + model.epoch() + ", stale " + model.staleFrames + ", first " + model.first();
    }

    static String run(float[][] rows, double windowSeconds, long attach, long seed, long[] hide, boolean update, ScopeModel.Grid grid) {
        long[] resets = resets(rows);
        ScopeModel model = new ScopeModel();
        model.indexSignal(1);   // Beat Oscilloscope's signal 2: the transport count
        ItemCheck.Atom[][] atoms = new ItemCheck.Atom[2][8];
        for (int s = 0; s < 2; s++) for (int j = 0; j < 8; j++) atoms[s][j] = new ItemCheck.Atom();
        Random random = new Random(seed);
        double poll = 1 / 60.0, next = attach / (double) SR + random.nextDouble() * poll;
        long hideFrom = hide == null ? -1 : hide[0], hideTo = hide == null ? -1 : hide[1];
        boolean longHide = hide != null && hideTo - hideFrom > (long) (1.3 * SR);   // longer than the history bridges
        int bad = 0, polls = 0, period = -1;
        boolean shown = false, was = false;
        long need = Long.MAX_VALUE, lateBy = 0, stopAt = Long.MIN_VALUE / 2, heldStart = ScopeModel.NONE, heldEnd = 0, heldFrom = 0;
        long periodFirst = Long.MAX_VALUE, playAt = 0;
        int kept = 0;
        List<String> when = new ArrayList<>();
        for (int t = 0; t < rows.length; t++) {
            boolean playing = playing(rows[t]);
            if (playing && !was) {   // a play period: from its first reset
                need = firstFrom(resets, t);
                periodFirst = need;
                playAt = t;
                // After a stop shorter than the item's hole limit, it waits for the hole to fill before it looks past it.
                lateBy = t - stopAt < ScopeModel.SKIP ? ScopeModel.SKIP : 0;
            }
            if (!playing && was) stopAt = t;
            if (playing && !was) period++;
            was = playing;
            if (t < attach) continue;
            // On screen with nothing in its history (just inserted, or back after longer than the history bridges, or before
            // anything was ever captured): clear until the first reset it sees.
            if (t == attach) need = Math.max(need, firstFrom(resets, attach + TURN));
            if (t >= hideFrom && t < hideTo) {   // off screen: the atoms aren't observed (armed, empty), no polls
                for (int s = 0; s < 2; s++) for (int j = 0; j < 8; j++) { atoms[s][j].state = 0; atoms[s][j].prev = rows[t][2 + j]; }
                next = hideTo / (double) SR + random.nextDouble() * poll;
                if (t == hideTo - 1 && (longHide || model.latest() == ScopeModel.NONE)) {
                    need = Math.max(need, firstFrom(resets, hideTo + TURN));
                    shown = false;   // its history starts again: nothing to keep until a sweep is shown
                }
                continue;
            }
            for (int j = 0; j < 8; j++) { atoms[0][j].sample(rows[t][2 + j], rows[t][0]); atoms[1][j].sample(rows[t][2 + j], rows[t][1]); }
            double now = t / (double) SR;
            if (now < next) continue;
            next += poll + (random.nextDouble() - 0.5) * 0.006;
            List<int[]> ready = new ArrayList<>();
            for (int s = 0; s < 2; s++) for (int j = 0; j < 8; j++) if (atoms[s][j].state == 2) ready.add(new int[]{s, j});
            Collections.shuffle(ready, random);
            long nanos = (long) (now * 1e9);
            for (int[] q : ready) { ItemCheck.Atom at = atoms[q[0]][q[1]]; model.ingest(at.a.clone(), at.b.clone(), q[0], nanos); at.state = 0; }
            // Scope.paint's decision (ScopeModel.Sweep.plan with this device's grid).
            long window = model.window(windowSeconds);
            long cut = model.reveal(nanos);
            ScopeModel.Sweep sw = ScopeModel.Sweep.plan(model, window, cut, model, 0, false, update, grid);
            long start = sw != null ? sw.start : ScopeModel.NONE, end = sw != null ? sw.end : 0;
            boolean drawn = false;
            if (sw != null) {
                float[] o = new float[2];
                drawn = end > start && model.range(0, start, end, o);
            }
            long[] rest = drawn ? sw.rest : null;   // Scope.paint's Update part
            polls++;
            String why = null;
            boolean settled = t >= attach + 2400 && (hide == null || t < hideFrom || t >= hideTo + 4800);
            if (playing) {
                heldStart = ScopeModel.NONE;
                if (t >= need + 2400 + lateBy && settled && !drawn) why = "nothing drawn while playing";
                // (A reset found in a hole is placed just after it, the known limit: model.approximate(); not checked here, nor
                // the previous trigger's sweep still drawn, checked when it was the trigger.)
                if (period == 0 && t < need && drawn && settled) why = "drawn before the first reset after the insertion";   // (back on screen, the old picture shows until the first new frame)
                if (drawn && settled && t >= attach + TURN && !(start == model.trigger() && model.approximate()) && start != model.previous() && !onGrid(rows, resets, start, t, grid)) why = "a sweep not from a grid line or the clear (" + where(rows, resets, start, t, grid, model) + ")";
                if (update && drawn && settled && start == model.trigger() && why == null) why = checkUpdate(model, resets, t, window, start, end, rest,
                        periodFirst, playAt, attach, hideFrom, hideTo);
                if (rest != null) kept++;
            } else if (shown) {
                if (!drawn) why = "nothing drawn while stopped";
                else if (heldStart == ScopeModel.NONE || t <= stopAt + (long) (0.3 * SR)) { heldStart = start; heldEnd = end; heldFrom = rest == null ? -1 : rest[0]; }
                else if (start != heldStart || end != heldEnd || (rest == null ? -1 : rest[0]) != heldFrom) why = "the picture changed while stopped";
            }
            if (why != null) { bad++; if (when.size() < 3) when.add(String.format("%s at %.2f s", why, now)); }
            if (drawn && settled) shown = true;
        }
        if (update && bad == 0 && kept == 0 && resets.length > 3) return "Update never kept a previous sweep";
        return bad == 0 ? null : bad + " of " + polls + " polls wrong: " + when;
    }

    /**
     * Update, at a poll drawing the sweep from the last trigger: nothing kept when that trigger is a play period's first
     * (the clear, or an insertion's first grid line); otherwise, when the scope saw the whole previous sweep, its rest kept
     * from exactly the cursor's place to its end, every sample there. Null when right, else what went wrong.
     */
    static String checkUpdate(ScopeModel model, long[] resets, long t, long window, long start, long end, long[] rest, long periodFirst,
                              long playAt, long attach, long hideFrom, long hideTo) {
        if (model.approximate()) return rest == null ? null : "Update: kept across a hole";   // a trigger missed in a hole, placed after it
        long[] at = resetAt(resets, t, start);
        if (at == null) return "Update: the sweep's start isn't a reset";
        if (at[0] < playAt) return null;   // still the picture from before the stop (the clear not found yet): held as it was
        if (at[0] == periodFirst || at[1] < playAt) return rest == null ? null : "Update: kept a sweep from before the play's clear or the insertion";
        boolean sawAll = at[1] >= attach + TURN && (hideTo < 0 || hideTo + TURN <= at[1] || hideFrom >= t);
        if (!sawAll) return null;
        long previous = model.previous();
        // (After a hole, the item can place a reset at the first sample it has after it, up to an atom's turn or two late, when
        // the frame holding the reset comes in after a later one.)
        if (previous == ScopeModel.NONE || ((previous - at[1]) & MASK) > 2 * TURN) return "Update: the previous trigger isn't the reset before";
        long cursor = end - start, length = Math.min(window, start - previous);
        if (cursor >= length) return rest == null ? null : "Update: kept past the previous sweep's end";
        if (rest == null) return "Update: the previous sweep not kept right of the cursor";
        if (rest[0] != previous + cursor || rest[1] != previous + length) return "Update: kept from " + (rest[0] - previous) + " to " + (rest[1] - previous)
                + ", expected the cursor's place " + cursor + " to " + length;
        float[] o = new float[2];
        for (long x = rest[0]; x < rest[1]; x += 64) if (!model.range(0, x, Math.min(x + 64, rest[1]), o)) return "Update: kept samples missing";
        return null;
    }
}
