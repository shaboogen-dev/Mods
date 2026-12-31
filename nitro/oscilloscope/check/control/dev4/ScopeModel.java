// 0.9.0-dev.4's ScopeModel (Nitro: Panel Items 0.2.0-dev.7), kept only as RealCheck.java's negative control: check.py --full
// compiles RealCheck against it and requires it to fail. Not shipped; never edit.
package patchbay.mods.nitro_panel_items;

import java.util.Arrays;

/**
 * The scope item's history: what the engine sent, stitched into one timeline per signal, the triggers in it, and the
 * sample rate. Plain Java with no Bitwig types, so it runs the same in Bitwig and in the offline test.
 *
 * <p>Every sample the program sends comes with its own position. Input A of each of Bitwig's oscilloscope atoms
 * carries a code word, positive during the atom's turn and negative otherwise; input B carries the signal. The code
 * (its magnitude) is {@code 1 + position * 32 + flags}, an integer below 2^23, so a float holds it exactly:
 * <ul>
 *   <li>position: the sample counter, modulo 2^18;</li>
 *   <li>flags: bits 0-1 the number of triggers so far, modulo 4; bit 2 ({@link #FREE}) free running (no trigger
 *       connected); bits 3-4 the signals to draw: 1 signal 1, 2 signal 2, 3 both, 0 none (Bitwig's own traces show
 *       instead).</li>
 *   <li>optionally plus 2^23 ({@link #TAG}, still below 2^24, so exact): a timing tag from the transport, flipping on the
 *       first sample past each 1/16 line of the song, the same sample in every instance on the transport. It only lines
 *       histories up ({@link #offset}); it never moves a sample. Beat Oscilloscope sends it; Oscilloscope+ doesn't.</li>
 * </ul>
 * Frames may overlap, arrive out of order, or leave holes (a capture the atom wasn't armed for); each sample lands at its
 * position, and a trigger is found where the trigger count changes from one sample to the next.
 *
 * <p>Frames arrive in bursts (a turn of an atom at a time, when the engine's block and the interface's poll allow), so
 * the newest sample jumps ahead unevenly. {@link #reveal(long)} gives what to draw instead: a position that moves on
 * with the clock at the sample rate, a little behind the earliest arrivals, so a sweep grows by the same amount at every
 * repaint.
 */
final class ScopeModel {
    static final int TS_BITS = 18, FLAG_BITS = 5;
    static final int TS_MOD = 1 << TS_BITS;
    static final int COUNT = 3, FREE = 4, SHOWN_SHIFT = 3;
    /** The transport's 1/16 tag in a code (bit 23), and where the meta track keeps it (bit 5 of its byte). */
    static final int TAG = 1 << 23, TAG_META = 1 << FLAG_BITS;
    /** The longest window, in seconds: the history holds two of them (the previous sweep, for Keep). */
    static final double MAX_SECONDS = 8;
    static final int[] RATES = {44100, 48000, 88200, 96000, 176400, 192000};
    static final long NONE = Long.MIN_VALUE;
    /** A hole older than this many samples behind the newest is not filled any more: triggers are looked for past it. */
    static final int SKIP = 8192;
    private static final int BLOCK_BITS = 6, BLOCK = 1 << BLOCK_BITS;

    private int capacity;
    private Track meta, one, two;  // two: created once the program asks for signal 2
    // The transport's count, when the program sends it as a signal instead of audio (indexSignal): its position in 256ths of
    // a beat at each sample, the same in every instance on the same sample, so its steps line instances up exactly.
    private Track index;
    private int indexSignal = -1;
    // The count's steps, newest last: the first sample of each new count, with that count, wherever both it and the sample
    // before have arrived (in any order, from any frames).
    static final int STEPS = 128;
    private final long[] stepAt = new long[STEPS];
    private final float[] stepValue = new float[STEPS];
    private int stepCount;
    private long latest = NONE;    // the newest position seen
    private long committed;        // triggers have been looked for up to here
    private int lastCount = -1;
    private int flags = FREE;
    private long trigger = NONE, previous = NONE;
    private boolean approximate;   // the last trigger fell in a hole: placed at the first sample after it
    private long lastNanos;
    // The sample rate: provisional until measured from positions against the clock.
    private int rate = 48000;
    private boolean rateKnown;
    private long anchorNanos, anchorPosition = NONE;
    long frames, samples;          // seen, for the offline check
    // Per signal, for the lane trace (Trace): frames, and the last frame's size, valid codes, arrival and first/last value.
    private final long[] framesBy = new long[2], lastNanosBy = new long[2];
    private final int[] lastSizeBy = new int[2], lastValidBy = new int[2];
    private final float[] lastFirstBy = new float[2], lastLastBy = new float[2];
    // The steady reveal: per arrival, how far ahead of the clock the newest sample was (in samples), over the last second.
    private static final int ARRIVALS = 512;
    private static final long ARRIVAL_SPAN = 1_000_000_000L;
    private final long[] arrivalNanos = new long[ARRIVALS];
    private final double[] arrivalLead = new double[ARRIVALS];
    private int arrivals, arrivalHead;
    private long originNanos;
    private long revealed = NONE;
    // The triggers found exactly (not placed after a hole), newest last: where other instances' histories line up with this.
    static final int RESETS = 32;
    private final long[] resets = new long[RESETS];
    private int resetCount;
    // The tag's flips found exactly (not across a hole), newest last: 1/16 lines of the transport, shared by every instance.
    static final int TAGS = 64;
    private final long[] tags = new long[TAGS];
    private int tagCount, lastTag = -1;
    private long first = NONE;     // the earliest position since the history started
    private int epoch;             // counts the history's starts: positions of different epochs don't compare

    ScopeModel() {
        allocate(capacityFor(rate));
    }

    // ---------- Input ----------

    /**
     * One frame of one atom: A's and B's buffers as Bitwig hands them over (the layout of points in them doesn't matter:
     * each entry pairs a code with a value). {@code signal} 0 or 1.
     */
    void ingest(float[] a, float[] b, int signal, long nanos) {
        if (a == null || b == null) return;
        if (latest != NONE && nanos - lastNanos > resetNanos()) reset(); // longer than the counter can bridge
        lastNanos = nanos;
        frames++;
        Track track = signal == indexSignal ? index : signal == 0 ? one : two;
        int n = Math.min(a.length, b.length);
        long earliest = NONE;
        int sig = signal == 0 ? 0 : 1, valid = 0;
        float firstValue = Float.NaN, lastValue = Float.NaN;
        for (int i = 0; i < n; i++) {
            float c = Math.abs(a[i]);
            if (!(c >= 1 && c < (1 << 24) + 1)) continue; // unwritten, or not ours
            int code = (int) c - 1;
            long t = unwrap((code >>> FLAG_BITS) & (TS_MOD - 1));
            meta.put(t, (code & ((1 << FLAG_BITS) - 1)) | ((code & TAG) != 0 ? TAG_META : 0));
            if (track != null) track.put(t, b[i]);
            if (track != null && track == index) step(t, b[i]);
            if (earliest == NONE || t < earliest) earliest = t;
            samples++;
            if (valid++ == 0) firstValue = b[i];
            lastValue = b[i];
        }
        framesBy[sig]++;
        lastNanosBy[sig] = nanos;
        lastSizeBy[sig] = n;
        lastValidBy[sig] = valid;
        lastFirstBy[sig] = firstValue;
        lastLastBy[sig] = lastValue;
        if (earliest != NONE && (first == NONE || earliest < first)) first = earliest;
        // A history's first frames can come in any order. Until its first trigger is found, a frame from before where the
        // looking started moves the start back to it, so a trigger in an earlier frame isn't passed over.
        if (earliest != NONE && trigger == NONE && previous == NONE && earliest <= committed && latest - earliest < SKIP) {
            committed = earliest - 1;
            lastCount = -1;
            lastTag = -1; // looked at again from here: a flip is only one seen between two samples in order
            tagCount = 0;
        }
        advance();
        measure(nanos);
        arrived(nanos);
    }

    private void arrived(long nanos) {
        if (arrivals == 0) originNanos = nanos;
        arrivalNanos[arrivalHead] = nanos;
        arrivalLead[arrivalHead] = latest - clock(nanos);
        arrivalHead = (arrivalHead + 1) % ARRIVALS;
        if (arrivals < ARRIVALS) arrivals++;
    }

    /** The clock in samples since the first arrival. */
    private double clock(long nanos) {
        return (nanos - originNanos) * (double) rate / 1e9;
    }

    /**
     * The newest position to draw at {@code nanos}: the clock at the sample rate plus the lead of the earliest arrivals
     * of the last second, less the spread of their leads (how late a frame can be), never past what has arrived and never
     * back. NONE before anything arrived.
     */
    long reveal(long nanos) {
        if (latest == NONE) return revealed = NONE;
        double most = Double.NEGATIVE_INFINITY, least = Double.POSITIVE_INFINITY;
        for (int k = 0; k < arrivals; k++) {
            int i = (arrivalHead - 1 - k + ARRIVALS) % ARRIVALS;
            if (nanos - arrivalNanos[i] > ARRIVAL_SPAN) break;
            most = Math.max(most, arrivalLead[i]);
            least = Math.min(least, arrivalLead[i]);
        }
        long r = latest;
        if (most > Double.NEGATIVE_INFINITY) {
            double lag = Math.max(128, Math.min(rate / 10.0, most - least + 64));
            r = Math.min(latest, (long) Math.floor(clock(nanos) + most - lag));
        }
        if (revealed != NONE && revealed <= latest && r < revealed) r = revealed; // never back
        return revealed = r;
    }

    /** What reveal gave last (NONE before the first). */
    long revealed() { return revealed; }

    /**
     * The sweep to draw up to {@code cut} (from {@link #reveal(long)}): free running, the window ending at cut;
     * triggered, from the last trigger at or before cut (the previous one, while a newer trigger is still ahead of what is
     * drawn). NONE when there is nothing to draw.
     */
    long sweepStart(long window, long cut) {
        if (latest == NONE || off() || cut == NONE) return NONE;
        if (free()) return cut - window + 1;
        if (trigger != NONE && trigger <= cut) return trigger;
        return previous != NONE && previous <= cut ? previous : NONE;
    }

    /**
     * Update (the old trace stays until the new sweep passes over it): the part of the previous sweep still to draw to
     * the right of the cursor, while the sweep from {@code start} (the last trigger) has been drawn up to {@code end}:
     * {@code [from, to)}, at the same place across the window as the samples of the new sweep that will replace them.
     * Null when there is none: before a second trigger, while a newer trigger isn't drawn yet, once the cursor has passed
     * the previous sweep's end, and when the history doesn't run without a gap from the previous trigger to this one. A
     * play from stop always leaves such a gap (nothing is captured while stopped, and the positions go on), so the clear
     * on play blanks the scope as it does without Update; so does a UI stall long enough to leave a hole.
     */
    long[] remainder(long window, long start, long end) {
        if (free() || off() || trigger == NONE || start != trigger || previous == NONE) return null;
        long from = previous + Math.max(0, end - start), to = Math.min(previous + window, trigger);
        if (from >= to || previous < latest - capacity + 1 || !meta.complete(previous, trigger)) return null;
        return new long[]{from, to};
    }

    /**
     * {@link #remainder(long, long, long)} for another instance's history drawn on this one's grid: {@code trigger} and
     * {@code previous} are this grid's last two lines, in the other history's positions.
     */
    long[] remainder(long window, long start, long end, long trigger, long previous) {
        if (off() || trigger == NONE || start != trigger || previous == NONE) return null;
        long from = previous + Math.max(0, end - start), to = Math.min(previous + window, trigger);
        if (from >= to || previous < latest - capacity + 1 || !meta.complete(previous, trigger)) return null;
        return new long[]{from, to};
    }

    /**
     * What one band draws, in the positions of the history it draws ({@code lane}): the sweep {@code [start, end)}, the
     * previous sweep for Keep {@code [keepStart, keepEnd)} (keepStart NONE: none) and, with Update, the rest of the previous
     * sweep {@code rest} (null: none) placed from {@code previous}. The grid is always the viewer's: its last trigger at or
     * before its cut, and its window. For the viewer itself ({@code lane == viewer}, offset 0) this is exactly what the
     * scope drew before other instances were added. For another instance, its positions are the viewer's less
     * {@code offset} ({@link #offset}): it draws the samples of the sweep it has (a lane added mid-sweep draws from where its
     * history starts).
     */
    static final class Sweep {
        long start, end, keepStart = NONE, keepEnd, previous = NONE;
        long[] rest;

        static Sweep plan(ScopeModel viewer, long window, long cut, ScopeModel lane, long offset, boolean keep, boolean update) {
            long start = viewer.sweepStart(window, cut);
            if (start == NONE || lane.latest == NONE || lane.off()) return null;
            Sweep s = new Sweep();
            long end = Math.min(start + window, cut + 1);
            if (!viewer.free() && start != viewer.trigger()) end = Math.min(end, viewer.trigger()); // the sweep before a trigger not yet drawn
            long previous = viewer.previousStart(cut);
            if (lane == viewer) {
                s.start = start;
                s.end = end;
                if (keep && previous != NONE) {
                    s.keepStart = previous;
                    s.keepEnd = Math.min(previous + window, start);
                }
                s.rest = update ? viewer.remainder(window, start, end) : null;
                s.previous = viewer.previous();
                return s;
            }
            if (offset == NONE) return null;
            s.start = start - offset;
            s.end = end - offset;
            if (lane.first == NONE || lane.first >= s.end) return null; // nothing of this sweep yet (the part before its history is empty)
            if (keep && previous != NONE && previous - offset >= lane.first) {
                s.keepStart = previous - offset;
                s.keepEnd = Math.min(previous + window, start) - offset;
            }
            long trigger = viewer.trigger() == NONE ? NONE : viewer.trigger() - offset;
            long before = viewer.previous() == NONE ? NONE : viewer.previous() - offset;
            s.rest = update && !viewer.free() && before != NONE && before >= lane.first ? lane.remainder(window, s.start, s.end, trigger, before) : null;
            s.previous = before;
            return s;
        }
    }

    /**
     * How another instance's history lines up with the viewer's: the offset to subtract from the viewer's positions to get
     * the other's (the same samples: both instances count the same engine's samples, each from its own start). Both reset
     * on the transport's grid, and the grids of every Window nest (a note value counts from each bar line, bars from the
     * song's start), so the coarser of the two grids' lines are lines of the finer one too: those resets fall on the same
     * sample in both. The offset is the one such coincidence gives: a viewer trigger less another's trigger, among the
     * pairs within {@code tolerance} samples of {@code rough} (the two histories' estimates of now, {@link #estimate}),
     * the value the most pairs share (the closest to rough on a tie). NONE when no pair is close enough.
     */
    static long offset(long[] viewer, long[] other, double rough, double tolerance) {
        if (Double.isNaN(rough)) return NONE;
        long best = NONE;
        int votes = 0;
        for (long v : viewer) {
            for (long o : other) {
                long c = v - o;
                if (Math.abs(c - rough) > tolerance) continue;
                int n = 0;
                for (long v2 : viewer) for (long o2 : other) if (v2 - o2 == c) n++;
                if (n > votes || (n == votes && Math.abs(c - rough) < Math.abs(best - rough))) {
                    best = c;
                    votes = n;
                }
            }
        }
        return best;
    }

    /**
     * One other instance's {@link #offset} against a viewer. Positions in a history are the program's sample counter
     * (modulo 2^18) whatever the history's start, so the offset modulo 2^18 ({@link #mod()}) holds for as long as both
     * programs run: it is kept when either history starts again (the big view reopened, a source ticked again: the caller
     * keeps it per pair) and placed in the new histories by their rough estimate, which only has to pick among values
     * 2^18 samples (5.5 s) apart. Within one history it never changes, so a drifting estimate doesn't drop it; a newer
     * coincidence always replaces it (a program that paused, say).
     */
    static final class Lineup {
        private long offset = NONE, mod = NONE;
        private int viewerEpoch = -1, ownEpoch = -1;
        // The last attempt's inputs, explained only when asked (the lane trace).
        private ScopeModel lastViewer, lastOwn;
        private double lastRough, lastTolerance;
        private boolean lastCounted;
        private long lastFound = NONE;

        /** The last attempt, in words (the lane trace). */
        String why() {
            return lastViewer == null ? "not tried yet" : explain(lastViewer, lastOwn, lastRough, lastTolerance, lastCounted, lastFound);
        }

        Lineup() {
        }

        /** Starting from an offset modulo 2^18 found before ({@link #mod()}), or NONE. */
        Lineup(long mod) {
            this.mod = mod;
        }

        /** The offset modulo 2^18, once found; NONE before. */
        long mod() {
            return mod;
        }

        /** Viewer positions less this = the other instance's positions, for the same sample; NONE until known. */
        long offset(ScopeModel viewer, ScopeModel own, long nanos) {
            // (Until both know the same rate, their clocks run apart: no estimate.)
            double rough = viewer.rate() == own.rate() ? viewer.estimate(nanos) - own.estimate(nanos) : Double.NaN;
            double tolerance = viewer.rate() / 40.0; // 25 ms
            if (viewer.epoch != viewerEpoch || own.epoch != ownEpoch) offset = NONE;
            viewerEpoch = viewer.epoch;
            ownEpoch = own.epoch;
            // First the 1/16 numbers, where both send them: exact with no estimate at all, so the two histories' timing
            // (each track's buffers, delay compensation, the UI's handover) doesn't matter. Then, for an instance without
            // them, coincidences near the estimate.
            boolean counted = viewer.indexSignal >= 0 && own.indexSignal >= 0;
            long found = counted ? ScopeModel.offsetByCount(viewer, own, rough) : NONE;
            lastViewer = viewer; lastOwn = own; lastRough = rough; lastTolerance = tolerance; lastCounted = counted; lastFound = found;
            if (found == NONE && !counted) found = ScopeModel.offset(viewer.resets(), own.resets(), rough, tolerance);
            // The transport's 1/16 tag: its flips are on the same samples in both, one every 1/16 (50 ms apart even at
            // 300 BPM, so one value within the 25 ms tolerance): lined up within a 1/16 of both showing.
            if (found == NONE && !counted) found = ScopeModel.offset(viewer.tags(), own.tags(), rough, tolerance);
            if (found != NONE) {
                offset = found;
                mod = found & (TS_MOD - 1);
            } else if (offset == NONE && mod != NONE && !Double.isNaN(rough)) {
                long r = Math.round(rough), d = r + signed((mod - r) & (TS_MOD - 1));
                if (Math.abs(d - rough) <= tolerance) offset = d;
            }
            return offset;
        }

        /** Why this attempt found what it found (the lane trace only). */
        private String explain(ScopeModel viewer, ScopeModel own, double rough, double tolerance, boolean counted, long found) {
            if (viewer.rate() != own.rate()) return "no estimate: the rates differ (viewer " + viewer.rate() + ", source " + own.rate() + ")";
            if (Double.isNaN(rough)) return "no estimate: " + (Double.isNaN(viewer.estimate(System.nanoTime())) ? "the viewer" : "the source") + " has no frames in the last second";
            if (!counted) return "not counted (count signal viewer " + viewer.indexSignal + ", source " + own.indexSignal + "): resets/tags near the estimate"
                                 + (offset != NONE ? ", have " + offset : ", none within " + Math.round(tolerance / viewer.rate() * 1000) + " ms");
            if (found != NONE) return String.format("by the count: offset %d, the estimate %.1f ms from it", found, (rough - found) / viewer.rate() * 1000);
            int vn = Math.min(viewer.stepCount, STEPS), on = Math.min(own.stepCount, STEPS), equal = 0;
            double nearest = Double.POSITIVE_INFINITY;
            for (int i = 0; i < vn; i++) for (int j = 0; j < on; j++) {
                if (viewer.stepValue[i] != own.stepValue[j]) continue;
                equal++;
                nearest = Math.min(nearest, Math.abs(viewer.stepAt[i] - own.stepAt[j] - rough));
            }
            String steps = "steps viewer " + viewer.stepCount + " (values " + range(viewer) + "), source " + own.stepCount + " (values " + range(own) + ")";
            if (vn == 0 || on == 0) return "waiting: no count steps yet in the " + (vn == 0 ? "viewer" : "source") + "; " + steps;
            if (equal == 0) return "waiting: no step number in both; " + steps;
            return String.format("rejected: %d equal-numbered pairs, the nearest %.1f ms from the estimate (limit %.0f ms); %s", equal, nearest / viewer.rate() * 1000, PLAUSIBLE * 1000, steps);
        }

        private static String range(ScopeModel m) {
            int n = Math.min(m.stepCount, STEPS);
            if (n == 0) return "-";
            float lo = Float.POSITIVE_INFINITY, hi = Float.NEGATIVE_INFINITY;
            for (int i = 0; i < n; i++) { lo = Math.min(lo, m.stepValue[i]); hi = Math.max(hi, m.stepValue[i]); }
            return (long) lo + ".." + (long) hi;
        }

        private static long signed(long x) {
            return x >= TS_MOD / 2 ? x - TS_MOD : x;
        }
    }

    /** The previous sweep's start for Keep, drawn up to cut: from the trigger before the sweep being drawn; NONE if none. */
    long previousStart(long cut) {
        if (free() || off() || trigger == NONE || trigger > cut) return NONE;
        return previous;
    }

    private long unwrap(int position) {
        if (latest == NONE) {
            latest = (1L << 40) + position;
            committed = latest - 1;
            return latest;
        }
        long t = (latest & ~(long) (TS_MOD - 1)) | position;
        if (t - latest > TS_MOD / 2) t -= TS_MOD;
        else if (latest - t > TS_MOD / 2) t += TS_MOD;
        if (t > latest) latest = t;
        return t;
    }

    /** Looks for triggers in the samples since the last look, in order; waits at a hole until it is old enough. */
    private void advance() {
        while (committed < latest) {
            long next = committed + 1;
            if (!meta.has(next)) {
                if (latest - committed <= SKIP) return; // may still arrive
                next = meta.nextValid(next, latest);
                if (next == NONE) {
                    committed = latest;
                    return;
                }
                step(next, true);
            } else {
                step(next, false);
            }
        }
    }

    private void step(long t, boolean afterHole) {
        int m = (int) meta.get(t);
        int tag = (m & TAG_META) != 0 ? 1 : 0, f = m & ((1 << FLAG_BITS) - 1);
        if (lastTag >= 0 && tag != lastTag && !afterHole) tags[tagCount++ % TAGS] = t;
        lastTag = tag;
        int count = f & COUNT;
        if (lastCount >= 0 && count != lastCount) {
            previous = trigger;
            trigger = t;
            approximate = afterHole;
            if (!afterHole) resets[resetCount++ % RESETS] = t;
        }
        lastCount = count;
        flags = f;
        committed = t;
        if ((f >> SHOWN_SHIFT & 2) != 0 && two == null) two = new Track(capacity, false);
    }

    private void measure(long nanos) {
        if (anchorPosition == NONE || nanos - anchorNanos > 3_000_000_000L) { // no frames for a while: start again
            anchorNanos = nanos;
            anchorPosition = latest;
            return;
        }
        double seconds = (nanos - anchorNanos) / 1e9;
        if (seconds < (rateKnown ? 2 : 0.5)) return;
        double measured = (latest - anchorPosition) / seconds;
        anchorNanos = nanos;
        anchorPosition = latest;
        if (measured < 1000) return;
        int best = (int) Math.round(measured);
        for (int r : RATES) if (Math.abs(measured / r - 1) < 0.04) best = r;
        setRate(best);
    }

    /** The sample rate, when known some other way (and in the offline test). */
    void setRate(int r) {
        rateKnown = true;
        if (r == rate) return;
        rate = r;
        arrivals = 0; // the leads were on the old rate's clock
        int c = capacityFor(r);
        if (c != capacity) {
            allocate(c);
            resetState();
        }
    }

    private static int capacityFor(int rate) {
        long need = (long) Math.ceil(2.2 * MAX_SECONDS * rate);
        int c = 1 << 16;
        while (c < need && c < (1 << 26)) c <<= 1;
        return c;
    }

    private void allocate(int c) {
        capacity = c;
        meta = new Track(c, true);
        one = new Track(c, false);
        index = indexSignal >= 0 ? new Track(c, false) : null;
        two = null;
    }

    private long resetNanos() {
        return (long) (0.25 * TS_MOD / rate * 1e9);
    }

    private void reset() {
        meta.clear();
        one.clear();
        if (index != null) index.clear();
        if (two != null) two.clear();
        resetState();
    }

    private void resetState() {
        latest = NONE;
        revealed = NONE;
        arrivals = 0;
        lastCount = -1;
        trigger = previous = NONE;
        approximate = false;
        resetCount = 0;
        stepCount = 0;
        tagCount = 0;
        lastTag = -1;
        first = NONE;
        epoch++;
    }

    /** The exact triggers still in the history, oldest first (at most {@link #RESETS}). */
    long[] resets() {
        int n = Math.min(resetCount, RESETS);
        long[] out = new long[n];
        for (int i = 0; i < n; i++) out[i] = resets[(resetCount - n + i) % RESETS];
        return out;
    }

    /**
     * Signal {@code s} carries the transport's count (Beat Oscilloscope's second signal, its position in 256ths of a beat,
     * never drawn) instead of audio:
     * kept for lining up, not drawn. (Set once, before frames arrive.)
     */
    void indexSignal(int s) {
        if (s == indexSignal) return;
        indexSignal = s;
        index = s >= 0 ? new Track(capacity, false) : null;
    }

    int indexSignal() { return indexSignal; }


    /**
     * The offset from tag flips that carry the same 1/16 number in both histories: exact, whatever the two histories'
     * timing. In a loop the same numbers come round again, one loop apart, and the right flip may not have arrived in one
     * history yet: so a candidate counts only within {@link #PLAUSIBLE} of the rough estimate (several times the worst
     * skew of two tracks' handover, delay compensation included, and well under a loop), the nearest one winning. NONE
     * when there is none yet, or no estimate.
     */
    /** How far, in seconds, a numbered match may lie from the rough estimate (see offsetByCount). */
    static final double PLAUSIBLE = 0.4;

    /**
     * The offset from the transport count's steps that carry the same number in both histories: exact, whatever the two
     * histories' timing. A count comes round again only after a loop jump (or its wrap), and the right step may not have
     * arrived in one history yet, so a candidate counts only within {@link #PLAUSIBLE} of the rough estimate (several
     * times the worst skew of two tracks' handover, delay compensation included, and well under a loop), the nearest one
     * winning. NONE when there is none yet, or no estimate.
     */
    static long offsetByCount(ScopeModel viewer, ScopeModel other, double rough) {
        if (Double.isNaN(rough)) return NONE;
        double plausible = PLAUSIBLE * viewer.rate();
        long best = NONE;
        int vn = Math.min(viewer.stepCount, STEPS), on = Math.min(other.stepCount, STEPS);
        for (int i = 0; i < vn; i++) {
            int vi = (viewer.stepCount - 1 - i) % STEPS;
            float nv = viewer.stepValue[vi];
            for (int j = 0; j < on; j++) {
                int oj = (other.stepCount - 1 - j) % STEPS;
                if (other.stepValue[oj] != nv) continue;
                long c = viewer.stepAt[vi] - other.stepAt[oj];
                if (Math.abs(c - rough) <= plausible && (best == NONE || Math.abs(c - rough) < Math.abs(best - rough))) best = c;
            }
        }
        return best;
    }

    /** The transport tag's exact flips still in the history, oldest first (at most {@link #TAGS}); none without the tag. */
    long[] tags() {
        int n = Math.min(tagCount, TAGS);
        long[] out = new long[n];
        for (int i = 0; i < n; i++) out[i] = tags[(tagCount - n + i) % TAGS];
        return out;
    }

    /** A count sample at t: a step where it differs from the sample before (t) or after (t + 1), when that is here too. */
    private void step(long t, float x) {
        if (index.has(t - 1) && index.get(t - 1) != x) addStep(t, x);
        if (index.has(t + 1) && index.get(t + 1) != x) addStep(t + 1, index.get(t + 1));
    }

    private void addStep(long t, float x) {
        int last = (stepCount - 1) % STEPS;
        if (stepCount > 0 && stepAt[last] == t) return; // found from both sides
        stepAt[stepCount % STEPS] = t;
        stepValue[stepCount % STEPS] = x;
        stepCount++;
    }

    /** Frames received for signal {@code s} (0 or 1), for the lane trace. */
    long framesOf(int s) { return framesBy[s]; }

    /** The count's steps found so far in this history (for the lane trace). */
    int stepsFound() { return stepCount; }

    /** The last frame of signal {@code s}, described for the lane trace. */
    String lastFrame(int s) {
        if (framesBy[s] == 0) return "none yet";
        return String.format("%d points, %d of ours, %.0f ms ago, values %s..%s", lastSizeBy[s], lastValidBy[s], (System.nanoTime() - lastNanosBy[s]) / 1e6,
                             fmt(lastFirstBy[s]), fmt(lastLastBy[s]));
    }

    private static String fmt(float v) {
        return Float.isNaN(v) ? "-" : v == Math.rint(v) && Math.abs(v) < 1e8 ? Long.toString((long) v) : String.format("%.3f", v);
    }

    /** The earliest position since the history started; NONE before anything arrived. */
    long first() { return first; }

    /** Counts the history's starts (a start again gives new positions). */
    int epoch() { return epoch; }

    /**
     * Where the newest sample is at {@code nanos} as the earliest arrivals of the last second place it (the clock plus
     * their lead; {@link #reveal(long)} less its lag), within a turn or so of the truth. NaN when nothing arrived lately.
     */
    double estimate(long nanos) {
        if (latest == NONE) return Double.NaN;
        double most = Double.NEGATIVE_INFINITY;
        for (int k = 0; k < arrivals; k++) {
            int i = (arrivalHead - 1 - k + ARRIVALS) % ARRIVALS;
            if (nanos - arrivalNanos[i] > ARRIVAL_SPAN) break;
            most = Math.max(most, arrivalLead[i]);
        }
        return most > Double.NEGATIVE_INFINITY ? clock(nanos) + most : Double.NaN;
    }

    // ---------- Output ----------

    int rate() { return rate; }
    boolean rateKnown() { return rateKnown; }
    long latest() { return latest; }
    long trigger() { return trigger; }
    long previous() { return previous; }
    boolean approximate() { return approximate; }
    int flags() { return flags; }
    boolean free() { return (flags & FREE) != 0; }
    /** The signals to draw: 1 signal 1, 2 signal 2, 3 both, 0 none. */
    int shown() { return flags >> SHOWN_SHIFT & 3; }
    boolean off() { return shown() == 0; }

    /** The longest window the history can show, in samples. */
    long maxWindow() {
        return capacity / 2 - SKIP;
    }

    /** A window in seconds as samples, between one sample and {@link #maxWindow()}. */
    long window(double seconds) {
        long w = Math.round(seconds * rate);
        return Math.max(1, Math.min(w, maxWindow()));
    }

    /**
     * The sweep to draw for a window: {@code [start, start + window)}. Free running, the newest window (it rolls);
     * triggered, from the last trigger, or none before the first trigger. NONE when there is nothing to draw.
     */
    long sweepStart(long window) {
        if (latest == NONE || off()) return NONE;
        if (free()) return latest - window + 1;
        return trigger;
    }

    /** The previous sweep's start, for Keep: from the trigger before; NONE if none. It ends at the last trigger. */
    long previousStart() {
        return free() || off() ? NONE : previous;
    }

    /** Min and max of a signal over positions [t0, t1) into out[0], out[1]; false if none of them has arrived. */
    boolean range(int signal, long t0, long t1, float[] out) {
        Track track = signal == 0 ? one : two;
        if (track == null || t1 <= t0 || latest == NONE) return false;
        if (t1 > latest + 1) t1 = latest + 1;
        if (t0 < latest - capacity + 1) t0 = latest - capacity + 1; // overwritten
        if (t1 <= t0) return false;
        return track.range(t0, t1, out);
    }

    /** One timeline: a ring of values with, per block of 64, which have arrived and their min and max. */
    static final class Track {
        private final int mask, blocks;
        private final float[] v;
        private final byte[] b;   // the meta track keeps flags in bytes
        private final long[] tag, bits;
        private final float[] lo, hi;

        Track(int capacity, boolean bytes) {
            mask = capacity - 1;
            blocks = capacity >> BLOCK_BITS;
            v = bytes ? null : new float[capacity];
            b = bytes ? new byte[capacity] : null;
            tag = new long[blocks];
            bits = new long[blocks];
            lo = new float[blocks];
            hi = new float[blocks];
            clear();
        }

        void clear() {
            Arrays.fill(tag, NONE);
            Arrays.fill(bits, 0);
        }

        void put(long t, float x) {
            long block = t >> BLOCK_BITS;
            int k = (int) (block & (blocks - 1));
            if (tag[k] != block) {
                tag[k] = block;
                bits[k] = 0;
                lo[k] = Float.POSITIVE_INFINITY;
                hi[k] = Float.NEGATIVE_INFINITY;
            }
            int i = (int) (t & mask);
            if (b != null) b[i] = (byte) x;
            else v[i] = x;
            bits[k] |= 1L << (t & (BLOCK - 1));
            if (x < lo[k]) lo[k] = x;
            if (x > hi[k]) hi[k] = x;
        }

        boolean has(long t) {
            long block = t >> BLOCK_BITS;
            int k = (int) (block & (blocks - 1));
            return tag[k] == block && (bits[k] >>> (t & (BLOCK - 1)) & 1) != 0;
        }

        float get(long t) {
            int i = (int) (t & mask);
            return b != null ? b[i] : v[i];
        }

        /** Whether every position in [t0, t1) has arrived (and isn't overwritten). */
        boolean complete(long t0, long t1) {
            for (long t = t0; t < t1; ) {
                long block = t >> BLOCK_BITS;
                int k = (int) (block & (blocks - 1));
                long blockEnd = (block + 1) << BLOCK_BITS;
                long need = -1L << (t & (BLOCK - 1));
                if (t1 < blockEnd) need &= -1L >>> (BLOCK - (t1 & (BLOCK - 1)));
                if (tag[k] != block || (bits[k] & need) != need) return false;
                t = blockEnd;
            }
            return true;
        }

        /** The first position in [from, to] that has arrived, or NONE. */
        long nextValid(long from, long to) {
            for (long t = from; t <= to; ) {
                long block = t >> BLOCK_BITS;
                int k = (int) (block & (blocks - 1));
                if (tag[k] == block) {
                    long m = bits[k] & (-1L << (t & (BLOCK - 1)));
                    if (m != 0) {
                        long found = (block << BLOCK_BITS) + Long.numberOfTrailingZeros(m);
                        return found <= to ? found : NONE;
                    }
                }
                t = (block + 1) << BLOCK_BITS;
            }
            return NONE;
        }

        boolean range(long t0, long t1, float[] out) {
            float min = Float.POSITIVE_INFINITY, max = Float.NEGATIVE_INFINITY;
            boolean any = false;
            long t = t0;
            while (t < t1) {
                long block = t >> BLOCK_BITS;
                int k = (int) (block & (blocks - 1));
                long blockEnd = (block + 1) << BLOCK_BITS;
                if (tag[k] != block || bits[k] == 0) { // nothing of this block
                    t = blockEnd;
                    continue;
                }
                if (t == block << BLOCK_BITS && blockEnd <= t1) { // the whole block: its summary
                    if (lo[k] < min) min = lo[k];
                    if (hi[k] > max) max = hi[k];
                    any = true;
                    t = blockEnd;
                    continue;
                }
                long end = Math.min(blockEnd, t1);
                for (; t < end; t++) {
                    if ((bits[k] >>> (t & (BLOCK - 1)) & 1) == 0) continue;
                    float x = v[(int) (t & mask)];
                    if (x < min) min = x;
                    if (x > max) max = x;
                    any = true;
                }
            }
            if (any) {
                out[0] = min;
                out[1] = max;
            }
            return any;
        }
    }
}
