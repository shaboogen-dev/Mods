package patchbay.mods.pre_5_style_side_browser;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import bitwig.obf.BY; // the Device Type filter
import bitwig.obf.Cb; // a device type, as a value of the Device Type filter
import bitwig.obf.DC; // a browser filter
import bitwig.obf.DJ; // a query's step: which filters take an index file's results, and what each counts
import bitwig.obf.Dt; // a list filter (one or more values chosen, or Any)
import bitwig.obf.M22; // a query
import bitwig.obf.Os; // an index file whose results have a device type (the current result's)
import bitwig.obf.Ow; // the query for one file kind
import bitwig.obf.Ph; // an index file of one file kind
import bitwig.obf.pAe; // an index file, as a query reads it
import bitwig.obf.qD; // a file kind
import bitwig.obf.qF; // a device type
import bitwig.obf.zvZ; // a query matching any of its parts

/**
 * Samples and Other as two more values of Bitwig's Device Type filter ({@code BY}), so the pane's
 * type column is Bitwig's own filter column ({@code cDp}) with Bitwig's rows, counts, Any and
 * chip: Any, Instrument, Audio FX, Note FX, Samples, Other. Only for the side browser while the
 * pane is in effect ({@link PaneHost#deviceTypeApplies}); everywhere else Device Type is Bitwig's.
 * <ul>
 *   <li><b>Samples:</b> audio files, Bitwig's Samples and Music kinds (not impulses, wavetables,
 *       multi-samples or sliced audio, which have kinds of their own).</li>
 *   <li><b>Other:</b> every file kind that is neither a sample kind nor a device kind (devices,
 *       plug-ins and their presets, which the device type rows cover).</li>
 * </ul>
 * <p>A list filter counts as Bitwig's query reads the index files. For each file it is a step
 * ({@code DJ.cfM(pAe)}, once per file, from {@code pAe.cfM(sTA)}): each filter is asked whether it
 * takes the file's results ({@code DC.cfM(pAe)}; Device Type takes files whose results have a device
 * type, {@code Os}, and keeps the file, {@code BY.Ucl}). Then for each result of the file that passes
 * the other filters, each filter that took the file counts it ({@code DJ.MRY()}: {@code DC.RDJ()},
 * then {@code BY.hS_()}, which counts it under its device type's index, {@code Dt.UNj(int)}, read
 * from the file's current result). Device Type also takes a file without device types that is a
 * sample kind or another kind: it is added to the filters that took the file ({@code DJ.Hnt[i]} and
 * the step's list, before Bitwig checks the list is empty), and {@code hS_} counts each of its
 * results under {@link #SAMPLES} or {@link #OTHER} (its three calls that read the device type are
 * answered for it; Bitwig's {@code BY.Ucl} is still the last device file and is not read). After the
 * query Bitwig makes a value for each counted index it has none for ({@code BY.MRY(int, int)}, which
 * knows only device types): {@link Row} for these two. A row's query is its file kinds
 * ({@code Ow.cfM(qD)}, as the file-kind filter's values), so choosing it narrows the results as a
 * device type does. The counts are Bitwig's: each value counts the results narrowed by the other
 * filters, and Any counts every result the filter took.
 */
final class TypeRows {
    /** The rows' value indices, past Bitwig's device types. */
    static final int SAMPLES = 100, OTHER = 101;

    /** Audio files: Bitwig's file kinds for samples and music (wav, aiff, flac, mp3, ...). */
    private static final Set<String> SAMPLE_KINDS = Set.of("SAMPLES", "MUSIC");
    /** The file kinds whose items have a device type: the device type rows cover them. */
    private static final Set<String> DEVICE_KINDS = Set.of("DEVICES", "PLUGINS", "PRESETS", "PLUGIN_PRESETS");

    /**
     * A Device Type filter's state on one thread: the row it took the current index file for, or -1
     * (Bitwig's own, or not taken), and whether it is the side pane's. The row holds for all the
     * file's results: it is set at the file's step and replaced at the next. Per filter: one pass
     * over the index files steps each session's query in turn (dev.40: a thread-wide mark counted
     * samples under the last device type read).
     */
    private static final class Mark {
        int row = -1;
        boolean applies;
        int asked = -1; // the generation applies was asked in
    }

    /**
     * This thread's state: each file's step and the counting of its results run on the thread that
     * reads the file, so nothing here needs a lock.
     */
    private static final class Local {
        final Map<BY, Mark> marks = new WeakHashMap<>();
        int counting = -1; // the row of the result BY.hS_() is counting, or -1
        DJ step; // the current step and its file (DJ.cfM(pAe))
        pAe file;
        int making; // the index Bitwig makes a value for (BY.MRY(int, int))

        Mark mark(BY filter) {
            Mark mark = marks.get(filter);
            if (mark == null) marks.put(filter, mark = new Mark());
            return mark;
        }
    }

    private static final ThreadLocal<Local> LOCAL = ThreadLocal.withInitial(Local::new);
    /** Bumped when a value in effect changes: each filter asks again whether the pane applies. */
    private static volatile int generation;

    private static boolean logged;

    private TypeRows() {
    }

    /** A value for Samples or Other: Bitwig's device type value, with its own name, icon and query. */
    static final class Row extends Cb {
        private final String icon;
        private M22 query;

        Row(String name, String icon, int index, int count, Dt filter) {
            this.icon = icon;
            cfM(name, index, count, filter); // a value's name, index, count and filter (Dw), as Cb's own
            E3();
        }

        @Override
        public M22 lYc() {
            if (query == null) {
                List<M22> kinds = new ArrayList<>();
                for (qD kind : qD.values()) {
                    if (rowOf(kind) == rGR()) kinds.add(Ow.cfM(kind));
                }
                query = zvZ.cfM((Collection<M22>) kinds); // any of them (the Collection overload: a List would pick M22's own cfM(List))
            }
            return query;
        }

        @Override
        public String Ucl() { // its icon, by name
            return icon;
        }
    }

    /** The row a file kind is counted under: {@link #SAMPLES}, {@link #OTHER}, or -1 for a device kind. */
    static int rowOf(qD kind) {
        String name = kind.name();
        if (SAMPLE_KINDS.contains(name)) return SAMPLES;
        return DEVICE_KINDS.contains(name) ? -1 : OTHER;
    }

    /** A value in effect changed (the side pane, or the active view): whether the pane applies is asked again. */
    static void featuresChanged() {
        generation++;
    }

    private static boolean applies(BY filter, Mark mark) {
        int now = generation;
        if (mark.asked != now) {
            mark.applies = PaneHost.deviceTypeApplies(filter.zpW());
            mark.asked = now;
        }
        return mark.applies;
    }

    /** A query step starts on an index file. */
    static void step(DJ step, pAe file) {
        Local local = LOCAL.get();
        local.step = step;
        local.file = file;
    }

    /**
     * The step asks whether any filter took the file ({@code taken.isEmpty()}): Device Type also
     * takes a file of samples or another kind, where its rows apply, to count its results under its
     * row. Once per index file.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    static boolean noneTook(List taken) {
        Local local = LOCAL.get();
        DJ step = local.step;
        Object file = local.file;
        local.step = null;
        local.file = null;
        if (step != null && file instanceof Ph index) {
            DC[] filters = step.MRY; // the query's filters
            boolean[] took = step.Hnt; // which of them took the file
            for (int i = 0; i < filters.length; i++) {
                if (!(filters[i] instanceof BY types) || types instanceof TabFilter) continue; // Device Type, not a tab's filter
                Mark mark = local.mark(types);
                mark.row = -1; // a new file
                if (!applies(types, mark)) break; // not the side pane's
                if (took[i] || types.gfw()) break; // taken as Bitwig's, or not counting
                qD kind = index.SQN();
                int row = kind == null ? -1 : rowOf(kind);
                if (row < 0) break;
                took[i] = true;
                taken.add(types);
                mark.row = row;
                break;
            }
        }
        return taken.isEmpty();
    }

    /** {@code BY.hS_()} starts counting a result: its calls below read the filter's row for the file. */
    static void counting(BY filter) {
        Local local = LOCAL.get();
        Mark mark = local.marks.get(filter);
        local.counting = mark == null ? -1 : mark.row;
    }

    /**
     * {@code hS_} reads the result's device type: none to read for a row's result. A result with a
     * device type's interface but none set ({@code Os.HL()} null: seen with BY KIND Samples + Clips
     * in a loop package, pane31) is counted under Other: Bitwig's {@code hS_} would count it under
     * {@code qF.cfM()} of null and crash (dev.49 crashed in {@link #index}). Bitwig never counts
     * Device Type in Everything; the side pane makes it count there.
     */
    static qF type(Os result) {
        Local local = LOCAL.get();
        if (local.counting >= 0) return qF.values()[0];
        qF type = result == null ? null : result.HL();
        if (type != null) return type;
        local.counting = OTHER; // no device type: counted under Other, and no other device types read
        return qF.values()[0];
    }

    /** {@code hS_} counts under the device type's index: the row's index for a row's result. */
    static int index(qF type) {
        int row = LOCAL.get().counting;
        return row >= 0 ? row : type == null ? OTHER : type.cfM();
    }

    /** {@code hS_} reads the result's other device types: none for a row's result. */
    static int others(Os result) {
        Local local = LOCAL.get();
        if (local.counting < 0) return result.MJ();
        local.counting = -1;
        return 0;
    }

    static void making(int index) {
        LOCAL.get().making = index;
    }

    /**
     * {@code BY.MRY(int, int)} looks up the index's device type ({@code qF.cfM(int)}) and returns
     * null without one: a row's index gets a stand-in, so Bitwig goes on to make the value
     * ({@link #value}). dev.39 wrapped the method's return, which misses that early null: Bitwig
     * added a null value and crashed sorting its values.
     */
    static qF lookup(int index) {
        return index == SAMPLES || index == OTHER ? qF.values()[0] : qF.cfM(index);
    }

    /** {@code BY.MRY(int, int)} makes its value ({@code Cb.cfM(qF, int, Dt)}): a row's value for a row's index. */
    static Cb value(qF type, int count, Dt filter) {
        int index = LOCAL.get().making;
        if (index != SAMPLES && index != OTHER) return Cb.cfM(type, count, filter);
        Row row = index == SAMPLES ? new Row("Samples", "browser/audio_file.svg", SAMPLES, count, filter)
                : new Row("Other", "browser/file_type.svg", OTHER, count, filter);
        row.H_();
        if (!logged) Store.LOG.log("pane: type rows Samples and Other added to Device Type");
        logged = true;
        return row;
    }

    /** Bitwig's order of device types ({@code BY.IwV()}), then Samples, then Other. */
    private static Comparator<Object> order;

    @SuppressWarnings({"rawtypes", "unchecked"})
    static Comparator order(Comparator bitwig) {
        if (order == null) {
            Comparator<Object> types = bitwig;
            order = (a, b) -> {
                boolean ra = a instanceof Row, rb = b instanceof Row;
                if (!ra && !rb) return types.compare(a, b);
                if (ra && rb) return Integer.compare(((Row) a).rGR(), ((Row) b).rGR());
                return ra ? 1 : -1;
            };
        }
        return order;
    }
}
