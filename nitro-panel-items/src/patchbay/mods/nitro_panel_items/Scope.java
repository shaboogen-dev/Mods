package patchbay.mods.nitro_panel_items;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TimerTask;
import java.util.UUID;
import java.util.WeakHashMap;

import bitwig.obf.AQw; // a boolean value that can be watched and set (a menu row's tick)
import bitwig.obf.AlY; // a palette colour (a port's colour)
import bitwig.obf.Fbf; // a boolean parameter
import bitwig.obf.SSO; // an oscilloscope atom's data: input A's and B's buffers, its frame listeners
import bitwig.obf.aBr; // a widget that adds to its device window's title bar (left: cfM, right: MRY)
import bitwig.obf.aOY; // Bitwig's display (display_panel_item): its y range and margins
import bitwig.obf.aQG; // the theme's colour for a palette colour
import bitwig.obf.anM; // Bitwig's oscilloscope atom (oscilloscope_atom): its data and the engine's stream of it
import bitwig.obf.dAa; // a push button
import bitwig.obf.dJN; // a wheel event: its amount, in steps or pixels
import bitwig.obf.dKW; // a popup menu
import bitwig.obf.dOZ; // an edge of a popup's anchor
import bitwig.obf.dPi; // where a popup goes: next to its anchor
import bitwig.obf.dWb; // a title bar's row, as a window builds it
import bitwig.obf.dpN; // Bitwig's application: its event loop and timer
import bitwig.obf.dsc; // a widget's wheel handler
import bitwig.obf.dtS; // Bitwig's plain pane: a widget the panel factory can place and bind
import bitwig.obf.dve; // a widget
import bitwig.obf.eoV; // the modifier keys of a mouse event
import bitwig.obf.eph; // a wheel event's unit (cfM: steps, MRY: pixels)
import bitwig.obf.foz; // a listener
import bitwig.obf.off; // a document object that resolves a parameter or component by its ID
import bitwig.obf.hSh; // a decimal parameter
import bitwig.obf.iok; // a colour
import bitwig.obf.jqE; // a time signature (numerator E3, denominator MIO), from the master track's uva()
import bitwig.obf.tF; // the engine's stream of an atom's data
import bitwig.obf.v3U; // a parameter (a value atom)
import bitwig.obf.w2G; // a data array: Bitwig's own begin / set / apply / end edits and its listeners
import bitwig.obf.zKO; // a choice parameter
import com.bitwig.flt.widget.core.device.kUM; // the Grid editor
import com.bitwig.base.geom.IBe; // a wheel event's direction
import com.bitwig.base.geom.tfK; // a widget size
import com.bitwig.flt.control_surface.values.RangedValueTarget; // a parameter's value, as controllers read and set it
import com.bitwig.flt.control_surface.values.ValueAtomParameterTarget; // a parameter, as controllers adjust it
import com.bitwig.flt.document.core.master.device.Oez; // a port: its colour as shown (taken from its source when it colourises)
import com.bitwig.flt.document.core.master.device.i2s; // a module's contents: its components
import com.bitwig.flt.document.core.master.g2L; // a project: its transport
import com.bitwig.graphics.Hpk; // a font
import com.bitwig.graphics.SYo; // Bitwig's drawing surface
import com.bitwig.ramona.core.oDc; // a document object (its parent: K_())

import bml.nitro.PanelItem;

/**
 * Panel item {@code scope}: an oscilloscope over a time window that the file's parameters set, independent of the
 * item's size: a wider item only shows more detail. A trigger restarts the sweep at its own sample, every time.
 *
 * <p>The samples come from Bitwig's oscilloscope atoms ({@code oscilloscope_atom}) in the panel's owner, read as Bitwig's
 * own display for them reads them: the item starts each atom's stream while it is shown and takes every frame Bitwig
 * hands over. The first half of the atoms carry signal 1, the second half signal 2. Each sample carries its own
 * position and the trigger count in input A (layout in {@link ScopeModel}), so frames are stitched into one history
 * whatever order they come in. The item draws from that history; it is shared by every item of the same owner (the
 * linear and log displays, the Embed panel).
 *
 * <p>Settings (all optional): {@code scale} {@code linear} or {@code log} (dB); {@code in1}, {@code in2} the ports whose
 * colours the signals take (IN, IN2); {@code stereo} the parameter that makes signal 2 the right side, drawn in Bitwig's
 * right-hand colour (STEREO); {@code keep} the parameter that draws the previous sweep, faded (KEEP); {@code update} the
 * parameter (a toggle, or a choice whose second value means it) that keeps the previous sweep to the right of the cursor
 * until the new sweep draws over it, instead of clearing at each trigger (UPDATE); {@code sync} the
 * parameter choosing the window in beats (WINDOW_SYNC): a toggle (on: beats) or a choice, beats at the value
 * {@code sync_beats} (1); {@code time} the window in milliseconds (WINDOW_MS); {@code hz} instead, the window as one period
 * of a frequency (a pitch parameter shown in Hz, as Bitwig's own scope's Scaling: semitones, 69 being 440 Hz);
 * {@code beats} the window in beats of the project's tempo (WINDOW_BEATS); instead of all of these, {@code window} a choice
 * parameter and {@code windows} its choices in order, each a length in beats or {@code <n>bar} bars of the project's time
 * signature ({@code 0.25,0.5,1,2,1bar,2bar,4bar}; {@link Windows}); {@code color1}, {@code color2} palette colours
 * of signal 1 and of signal 2 (or the right-hand side in stereo), for a file whose signals have no ports (signal 1: the
 * port's colour, else palette 0; signal 2: its port's colour, else palette 6); instead, {@code colour} a choice parameter
 * and {@code colours} the palette colours of its choices in order (Bitwig's display colours, as {@code 0,1,2,9,3}): both
 * signals in the chosen one, here and wherever another instance's big view shows this one. The mouse wheel over the item sets the window,
 * unless {@code wheel} is {@code off} (for an item in a device chain, where the wheel scrolls the chain).
 *
 * <p>Other instances, for an item in a device's own window (its big view): {@code sources} a float array of the file
 * (48 floats, {@link SourceIds}) that saves which other instances of the same device the item also draws, and
 * {@code view} a choice parameter, Lanes or Overlay. With both, the window's title bar gets a button (Bitwig's
 * {@code aBr}) whose menu, also on the item's right-click, ticks the project's other instances ({@link Instances}).
 * Each instance draws its own history in a band of its own (Lanes) or over the whole plot (Overlay), labelled with its
 * track's name, always on this device's grid: this device's window, and every sweep from this device's grid lines,
 * whatever the other instance's own Window or On Reset ({@link ScopeModel#offset} lines the histories up). The choice is
 * saved through Bitwig's own array edits, so it is undoable.
 *
 * <p>The sweep grows steadily: it is drawn up to {@link ScopeModel#reveal(long)}, which moves on with the clock, and the
 * item repaints at the screen's rate while there is more to reveal.
 */
public final class Scope extends dtS implements aBr {
    static final String KIND = "scope";

    /** The factory Framework: Nitro Devices makes for the kind (this mod's registration, panel-items.json). */
    public static final class Factory implements PanelItem {
        @Override
        public Object create(Place place) {
            return Scope.create(place);
        }
    }
    private static final int RIGHT_COLOUR = 6; // Bitwig's right-hand trace in stereo
    /** A wheel step in Hz: a quarter octave, in the pitch the parameter holds. */
    static final double HZ_STEP = 3;
    private static final double DEFAULT_SECONDS = 1.875; // one bar at 128 BPM, when the file names no window
    /** The windows a wheel step goes through, in beats: 1/16 beat to 4 bars. */
    static final double[] BEAT_STEPS = {0.0625, 0.125, 0.25, 0.5, 1, 2, 4, 8, 16};
    /** A wheel step in milliseconds: a quarter octave. */
    static final double TIME_STEP = Math.pow(2, 0.25);
    private static final double PIXELS_PER_STEP = 40;

    private final Source source;
    private final boolean log;
    private boolean wheelOff; // the marker's wheel=off: the wheel passes to Bitwig (in a device chain, it scrolls the chain)
    private final Oez port1, port2; // each may be null
    private final int colour1, colour2; // palette colours: signal 1 without a port, the right-hand side in stereo
    private final foz recolour = event -> jbi();
    private boolean attached;
    private double wheelPixels;
    // Per pixel: min and max of each signal, and whether anything arrived there.
    private float[] lo = new float[0], hi = new float[0];
    private boolean[] has = new boolean[0];
    private final float[] range = new float[2];
    private ScopeModel drawn; // the history being drawn (this device's, or a viewed instance's)
    private final List<Viewed> viewed = new ArrayList<>(); // other instances this big view shows, in order
    private w2G picks; // the marker's sources: the saved choice of other instances (the big view only)
    private Param view; // the marker's view: Lanes or Overlay
    private final foz picked = event -> resync(); // the saved choice changed (a menu click, undo, redo)
    private TimerTask scanning; // the rescan while shown
    private List<Instances.Instance> others = List.of(); // the project's other instances, at the last scan
    private List<String> labels = List.of(); // their menu labels
    private Instances.Instance self; // this device as the last scan found it (its track's name and colour)
    /** How often the big view looks for instances added, removed or renamed, while it shows (4 times a second). */
    static final long SCAN_MS = 250;

    private Scope(Source source, boolean log, Oez port1, Oez port2, int colour1, int colour2) {
        this.source = source;
        this.log = log;
        this.port1 = port1;
        this.port2 = port2;
        this.colour1 = colour1;
        this.colour2 = colour2;
    }

    private static int palette(PanelItem.Place m, String key, int fallback) {
        try {
            return Integer.parseInt(m.setting(key, Integer.toString(fallback)).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** The scope for a marker, or null when its owner has no oscilloscope atoms. */
    static dve create(PanelItem.Place m) {
        if (!(m.owner() instanceof i2s module)) {
            Items.trace("scope: the panel's owner isn't a module's contents");
            return null;
        }
        Source source = Source.of(module, m);
        if (source == null) {
            Items.trace("scope: no oscilloscope atoms in the panel's owner");
            return null;
        }
        Scope s = new Scope(source, "log".equals(m.setting("scale", "linear")), m.find(m.setting("in1", "IN"), Oez.class),
                            m.find(m.setting("in2", "IN2"), Oez.class), palette(m, "color1", 0), palette(m, "color2", RIGHT_COLOUR));
        s.wheelOff = "off".equals(m.setting("wheel", "on").trim());
        String sources = m.setting("sources", "").trim();
        String view = m.setting("view", "").trim();
        if (!sources.isEmpty() && !view.isEmpty()) { // a viewer: its saved choice and its view
            s.picks = m.find(sources, w2G.class);
            s.view = Param.of(m, "view", "");
            if (s.picks == null || s.view == null) {
                Items.trace("scope: no float array '" + sources + "' or choice '" + view + "' in the panel's owner");
                s.picks = null;
                s.view = null;
            }
        }
        s.H_(); // Bitwig's initialisation
        for (Oez p : new Oez[]{s.port1, s.port2}) if (p != null) p.TtY(s.recolour);
        s.source.listen(s.source.colour, s.recolour, true);
        if (s.picks != null) {
            s.picks.cfM(s.picked);
            s.resync();
        }
        return s;
    }

    @Override
    public void iy_() { // disposed
        try {
            for (Oez p : new Oez[]{port1, port2}) if (p != null) p.fJR(recolour);
            source.listen(source.colour, recolour, false);
            for (Viewed v : viewed) v.source.listen(v.source.colour, recolour, false);
            detach();
            if (picks != null) picks.MRY(picked);
            for (Viewed v : viewed) v.source.release();
            viewed.clear();
            source.release();
        } catch (Throwable t) {
            Items.report("dispose", t);
        }
        super.iy_();
    }

    @Override
    public void iA_() { // shown: the engine sends the atoms' data
        super.iA_();
        if (!attached) {
            attached = true;
            source.attach(this);
            for (Viewed v : viewed) v.source.attach(this);
            startScanning();
        }
    }

    @Override
    public void iB_() { // hidden
        detach();
        super.iB_();
    }

    private void detach() {
        if (attached) {
            attached = false;
            source.detach(this);
            for (Viewed v : viewed) v.source.detach(this);
        }
        if (scanning != null) {
            scanning.cancel();
            scanning = null;
        }
    }

    @Override
    public tfK mL_() {
        return new tfK(eLY(10), eLY(8)); // minimum
    }

    @Override
    public tfK iH_() {
        return new tfK(eLY(50), eLY(25)); // preferred: what the display gives it
    }

    @Override
    public tfK nj_() {
        return tfK.MRY(); // unbounded
    }

    @Override
    public tfK iI_() {
        return tfK.MRY(); // unbounded
    }

    // ---------- The wheel: the window ----------

    @Override
    public dsc cfM(double x, double y, IBe direction, eoV keys) {
        if (wheelOff || !source.zoomable()) return super.cfM(x, y, direction, keys);
        return new dsc(this) {
            @Override
            public void cfM(dJN event) {
                try {
                    wheel(event.cfM(), event.MRY() == eph.cfM);
                } catch (Throwable t) {
                    Items.report("scope wheel", t);
                }
            }
        };
    }

    /** Up (a negative amount, as Bitwig's knobs read it) zooms in: a shorter window. */
    private void wheel(int amount, boolean steps) {
        int n;
        if (steps) {
            n = -amount;
        } else {
            wheelPixels -= amount;
            n = (int) (wheelPixels / PIXELS_PER_STEP);
            wheelPixels -= n * PIXELS_PER_STEP;
        }
        if (n != 0) source.zoom(n);
    }

    // ---------- Painting ----------

    @Override
    public void cfM(SYo g) {
        try {
            paint(g);
        } catch (Throwable t) {
            Items.report("paint", t);
        }
    }

    private void paint(SYo g) {
        double w = Sxo(), h = yiX();
        if (w < 2 || h < 2) return;
        aOY display = (aOY) TMF(aOY.class); // the display this sits in: its range and margins
        double min = display != null ? display.SI() : (log ? -60 : -1), max = display != null ? display.bB() : (log ? 0 : 1);
        double top = display != null ? display.Dah() : 0, bottom = display != null ? display.QOl() : 0;
        double plot = h - top - bottom;
        if (plot < 1 || max <= min) return;
        int count = (int) Math.floor(w);
        if (lo.length < count) {
            lo = new float[count];
            hi = new float[count];
            has = new boolean[count];
        }
        List<Source> all = drawnSources(); // this device's, then the instances it views (the big view only)
        double[][] bands = Lanes.bands(all.size(), top, plot, overlay());
        // Every band on this device's grid: its window, and its sweep from this device's last grid line (its trigger), up to
        // where this device's history is revealed. Other instances' histories are lined up with this one (ScopeModel.offset).
        ScopeModel own = source.model;
        long window = own.window(source.seconds());
        long cut = own.reveal(System.nanoTime()); // drawn up to here: steady, whatever the frames' bursts
        if (cut != ScopeModel.NONE && cut < own.latest()) repaint(); // more to reveal: again at the next frame
        boolean keep = source.flag(source.keep), update = source.flag(source.update);
        ScopeModel.Grid grid = source.grid(); // this device's grid lines, found in the transport count
        g.qoU(); // save
        boolean[] waiting = new boolean[all.size()]; // lanes not lined up yet (no offset): shown as syncing
        for (int i = 0; i < all.size(); i++) {
            ScopeModel model = all.get(i).model;
            long offset = 0;
            if (i > 0) {
                Viewed v = viewed.get(i - 1);
                offset = v.lineup.offset(own, model, System.nanoTime());
                remember(source.owner, v.source.owner, v.lineup.mod());
                waiting[i] = offset == ScopeModel.NONE;
            }
            ScopeModel.Sweep sweep = ScopeModel.Sweep.plan(own, window, cut, model, offset, keep, update, grid);
            if (sweep != null) draw(g, model, sweep, i, bands[i][0], bands[i][1], min, max, count, window);
        }
        boolean overlay = overlay();
        if (all.size() > 1 && !overlay) labels(g, bands, false); // names in Lanes only: over the traces in Overlay they get in the way
        syncing(g, bands, waiting, overlay, count);
        g.ucQ(); // restore
    }

    static final String SYNCING = "Syncing up\u2026";

    /**
     * While a lane isn't lined up yet (its exact offset not found): that lane greyed in Lanes, or the whole display in
     * Overlay while any is, with "Syncing up..." in Bitwig's label colour. Gone the moment the offset is found.
     */
    private void syncing(SYo g, double[][] bands, boolean[] waiting, boolean overlay, int count) {
        boolean any = false;
        for (boolean b : waiting) any |= b;
        if (!any) return;
        iok grey = colour(null, 13).cfM(0.55F), text = colour(null, 8);
        var fonts = kI_(); // none outside a window: the grey alone
        Hpk font = fonts != null ? fonts.cfM(MrC(), this) : null;
        for (int i = 0; i < waiting.length; i++) {
            if (!waiting[i] && !overlay) continue;
            if (overlay && i > 0) break;
            double top = bands[overlay ? 0 : i][0], height = bands[overlay ? 0 : i][1];
            g.nVd();
            g.MRY(0, top, count, height);
            g.Hnt(grey);
            g.wGc();
            if (font != null) {
                double ascent = font.cfM().cfM(), width = SYNCING.length() * ascent * 0.55;
                g.cfM(font);
                g.cfM(Math.max(eLY(4), (count - width) / 2), top + (height + ascent) / 2, SYNCING, text);
            }
            if (overlay) break;
        }
    }

    /**
     * One instance's sweep in its band, as {@link ScopeModel.Sweep#plan} places it: its own samples on this device's grid,
     * with this device's window and settings (Keep, On Reset, stereo).
     */
    private void draw(SYo g, ScopeModel model, ScopeModel.Sweep s, int index, double top, double plot, double min, double max, int count,
                      long window) {
        drawn = model;
        Mapping y = v -> top + (1 - (v - min) / (max - min)) * plot;
        boolean stereo = source.flag(source.stereo);
        int shown = model.shown(); // 1 signal 1, 2 signal 2, 3 both
        iok c1, c2;
        if (index == 0 && !source.coloured()) {
            c1 = colour(port1, colour1);
            c2 = stereo || port2 == null ? colour(null, colour2) : colour(port2, colour2);
        } else {
            c1 = c2 = colour(null, paletteOf(index)); // the instance's own Colour (both signals)
        }
        if (s.keepStart != ScopeModel.NONE) { // the previous sweep, faded, up to the last trigger
            if ((shown & 1) != 0) signal(g, 0, s.keepStart, s.keepEnd, window, count, c1, y, top, top + plot, 0.35F);
            if ((shown & 2) != 0) signal(g, 1, s.keepStart, s.keepEnd, window, count, c2, y, top, top + plot, 0.35F);
        }
        if (s.rest != null) { // Update: the previous sweep, right of the cursor, until the new sweep replaces it
            if ((shown & 1) != 0) signal(g, 0, s.previous, s.rest[0], s.rest[1], window, count, c1, y, top, top + plot, 1F);
            if ((shown & 2) != 0) signal(g, 1, s.previous, s.rest[0], s.rest[1], window, count, c2, y, top, top + plot, 1F);
        }
        if ((shown & 1) != 0) signal(g, 0, s.start, s.end, window, count, c1, y, top, top + plot, 1F);
        if ((shown & 2) != 0) signal(g, 1, s.start, s.end, window, count, c2, y, top, top + plot, 1F);
    }

    // ---------- Other instances, in the big view ----------

    /**
     * Each pair's offset modulo 2^18 (ScopeModel.Lineup), viewer's contents to viewed contents, kept while both exist: a
     * reopened big view or a source ticked again is lined up at once. (Weak keys: deleted devices drop out.)
     */
    private static final Map<i2s, Map<i2s, Long>> LINEUPS = new WeakHashMap<>();

    static synchronized void remember(i2s viewer, i2s other, long mod) {
        if (mod != ScopeModel.NONE) LINEUPS.computeIfAbsent(viewer, k -> new WeakHashMap<>()).put(other, mod);
    }

    static synchronized long remembered(i2s viewer, i2s other) {
        Map<i2s, Long> m = LINEUPS.get(viewer);
        Long mod = m != null ? m.get(other) : null;
        return mod != null ? mod : ScopeModel.NONE;
    }

    /** Theme palette colours of viewed instances in turn (this device's own trace is colour1). */
    static final int[] VIEWED_COLOURS = {6, 3, 4, 2, 5, 7, 0, 8};

    /** This device's source, then the sources of the instances its big view shows (none in the chain). */
    private List<Source> drawnSources() {
        if (viewed.isEmpty()) return List.of(source);
        List<Source> all = new ArrayList<>(1 + viewed.size());
        all.add(source);
        for (Viewed v : viewed) all.add(v.source);
        return all;
    }

    /** The view setting's parameter at its second choice (Overlay); otherwise Lanes. */
    boolean overlay() {
        return source.flag(view);
    }

    /** Whether this item views other instances: its marker names a float array and a view choice that are there. */
    boolean viewer() {
        return picks != null;
    }

    /** An instance this big view shows: its source (one user of it, released when no longer shown) and where it is. */
    static final class Viewed {
        final Source source;
        final Instances.Instance instance;
        String label;

        ScopeModel.Lineup lineup = new ScopeModel.Lineup(); // how its history lines up with this device's

        Viewed(Source source, Instances.Instance instance) {
            this.source = source;
            this.instance = instance;
        }
    }

    /** The saved choice, as instance IDs. */
    List<UUID> saved() {
        return picks != null ? SourceIds.decode(picks.UNj()) : List.of();
    }

    /** Saves a choice through Bitwig's own edits of the array (begin, set, apply, end): one undo step. */
    void save(List<UUID> ids) {
        if (picks == null) return;
        float[] now = picks.UNj(), next = SourceIds.encode(ids);
        picks.Hnt(); // begin
        try {
            boolean any = false;
            for (int i = 0; i < now.length && i < next.length; i++) {
                if (now[i] != next[i]) {
                    picks.cfM(i, next[i]);
                    any = true;
                }
            }
            if (any) picks.FzB(); // apply
        } finally {
            picks.IwV(); // end
        }
    }

    /** Rescans the project and brings the shown instances in step with the saved choice. */
    void resync() {
        try {
            g2L project = source.project();
            if (project == null) return; // not in a project yet: nothing to scan, the last scan stands
            sync(Instances.scan(project, Instances.typeOf(source.owner)), Instances.idOf(source.owner));
        } catch (Throwable t) {
            Items.report("scope instances", t);
        }
    }

    /**
     * Brings the shown instances in step with the saved choice, given the project's instances ({@code all}, this device's
     * ID {@code selfId}): an instance no longer chosen or no longer there is released; a newly chosen one is opened (and
     * attached while this item shows). Repaints when anything changed.
     */
    void sync(List<Instances.Instance> all, UUID selfId) {
        Instances.Instance me = null;
        List<UUID> ids = new ArrayList<>();
        List<Instances.Instance> rest = new ArrayList<>();
        for (Instances.Instance i : all) {
            if (i.id != null && i.id.equals(selfId)) {
                if (me == null) me = i;
                continue;
            }
            ids.add(i.id);
            rest.add(i);
        }
        Map<UUID, Instances.Instance> present = Picks.firstOfEach(ids, rest);
        List<Instances.Instance> listed = new ArrayList<>(present.values());
        List<Object> tracks = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (Instances.Instance i : listed) {
            tracks.add(i.channel);
            names.add(i.name);
        }
        List<String> nextLabels = Picks.labels(tracks, names);
        List<Instances.Instance> want = Picks.resolve(saved(), present, selfId);
        boolean changed = !nextLabels.equals(labels) || !same(me, self);
        others = listed;
        labels = nextLabels;
        self = me;
        List<Viewed> next = new ArrayList<>();
        for (Instances.Instance i : want) {
            Viewed v = null;
            for (Viewed old : viewed) if (old.instance.contents == i.contents && old.instance.id.equals(i.id)) v = old;
            if (v != null) {
                Viewed old = v;
                v = new Viewed(v.source, i); // the same source, the instance as scanned now (its name, its colour)
                v.lineup = old.lineup;
            } else {
                Source s = Source.of(i.contents, null);
                if (s == null) continue; // no oscilloscope atoms
                s.colourLike(source);
                s.listen(s.colour, recolour, true);
                if (attached) s.attach(this);
                v = new Viewed(s, i);
                v.lineup = new ScopeModel.Lineup(remembered(source.owner, s.owner)); // lined up at once if this pair was before
                changed = true;
            }
            v.label = nextLabels.get(listed.indexOf(i));
            next.add(v);
        }
        for (Viewed old : viewed) {
            boolean kept = false;
            for (Viewed v : next) kept |= v.source == old.source;
            if (kept) continue;
            if (attached) old.source.detach(this);
            old.source.listen(old.source.colour, recolour, false);
            old.source.release();
            changed = true;
        }
        if (next.size() != viewed.size()) changed = true;
        viewed.clear();
        viewed.addAll(next);
        if (changed) repaint();
    }

    private static boolean same(Instances.Instance a, Instances.Instance b) {
        if (a == null || b == null) return a == b;
        return java.util.Objects.equals(a.name, b.name) && java.util.Objects.equals(a.colour, b.colour);
    }

    /** The rescan, on Bitwig's event loop, while this viewer shows. */
    private void startScanning() {
        if (picks == null || scanning != null) return;
        try {
            scanning = dpN.TVZ().cfM(this::resync, SCAN_MS, SCAN_MS); // dpN.TVZ(): the application; its timer runs it on the event loop
        } catch (Throwable t) {
            Items.report("scope scan", t);
        }
    }

    /** The other instances' rows: label and whether each is shown. */
    List<String> rowLabels() {
        return labels;
    }

    /** Whether row {@code i}'s instance is chosen. */
    boolean chosen(int i) {
        return i >= 0 && i < others.size() && saved().contains(others.get(i).id);
    }

    /** A click on row {@code i}: tick or untick its instance, saved. */
    void toggle(int i) {
        if (i < 0 || i >= others.size()) return;
        Set<UUID> present = new HashSet<>();
        for (Instances.Instance o : others) present.add(o.id);
        save(Picks.toggle(saved(), others.get(i).id, present));
    }

    /** The menu's rows: one checkable row per other instance (View is the Inspector's, not the menu's). */
    void fill(dKW menu) {
        resync();
        // Each row: its action, run by Bitwig's row activation (dKG.emh() -> pYg() runs the row's Runnable), and its tick,
        // read once when the menu is built (a boolean that isn't observable is copied, not bound: the row's own tick then
        // flips on a click, and the menu closes).
        for (int i = 0; i < labels.size(); i++) {
            int row = i;
            menu.cfM(labels.get(i), () -> toggle(row), tick(chosen(row)));
        }
    }

    /** A menu row's tick as the menu opens: Bitwig copies it into the row. */
    private static AQw tick(boolean on) {
        return new AQw() {
            public boolean getBoolValue() { return on; }
            public void setBoolValue(boolean v) { }
            public Object getValue() { return on; }
            public boolean isSettable() { return false; }
            public void setValue(Object v) { }
            public boolean isObservable() { return false; }
            public void addListener(foz l) { }
            public void removeListener(foz l) { }
        };
    }

    /** The title bar's left side, after the device's name (Bitwig's window asks once, when it is built). */
    @Override
    public void cfM(dWb bar) {
        if (picks == null) return;
        try {
            dAa button = dAa.mtS(); // Bitwig's push button, as the Grid editor puts in its title bar
            button.TMF("track_list.svg"); // Bitwig's own icon
            button.tp2("Hover Icon button"); // Bitwig's style for title-bar icon buttons
            button.Hnt(() -> {
                try {
                    dKW menu = dKW.FzB(button); // Bitwig's popup menu for that button
                    fill(menu);
                    menu.cfM(new dPi(button, dOZ.MRY, dOZ.IwV), true); // below the button, as Bitwig shows a button's menu
                } catch (Throwable t) {
                    Items.report("scope menu", t);
                }
            });
            bar.HL(button);
        } catch (Throwable t) {
            Items.report("scope title bar", t);
        }
    }

    /**
     * Whether a right-click is for this widget (Bitwig asks the innermost one that says so for the menu): with a menu of
     * other instances, in a window. Not in the Grid editor, where it would replace the module's menu by a short one.
     */
    @Override
    public boolean hDc() {
        return picks != null && TMF(kUM.class) == null; // TMF(class): the widget of that class it is in
    }

    /** The right-click: Bitwig's rows, then the same rows as the title bar's menu. */
    @Override
    public void cfM(dKW menu, double x, double y, eoV keys) {
        super.cfM(menu, x, y, keys);
        if (picks == null) return;
        try {
            fill(menu);
        } catch (Throwable t) {
            Items.report("scope menu", t);
        }
    }

    /** Each instance's track name at the top left of its band (Lanes), or one under another (Overlay), in its colour. */
    private void labels(SYo g, double[][] bands, boolean overlay) {
        var fonts = kI_(); // the widget's fonts: none outside a window (then no labels)
        if (fonts == null) return;
        Hpk font = fonts.cfM(MrC(), this); // the widget's font (as a label's)
        if (font == null) return;
        double ascent = font.cfM().cfM();
        double line = ascent + eLY(4), swatch = Math.max(2, ascent - 2), left = eLY(4);
        g.cfM(font);
        for (int i = 0; i < bands.length; i++) {
            Instances.Instance inst = i == 0 ? self : viewed.get(i - 1).instance;
            String text = i == 0 ? (self != null ? Picks.labels(List.of(self.channel), java.util.Collections.singletonList(self.name)).get(0) : "This device")
                                 : viewed.get(i - 1).label;
            double y = overlay ? bands[0][0] + eLY(2) + i * line : bands[i][0] + eLY(2);
            if (inst != null && inst.colour != null) { // the track's colour
                g.MRY(left, y + (ascent - swatch) / 2, swatch, swatch);
                g.Hnt(inst.colour);
                g.wGc();
            }
            g.cfM(left + swatch + eLY(4), y + ascent, text, i == 0 && !source.coloured() ? colour(port1, colour1) : colour(null, paletteOf(i))); // the trace's colour
        }
    }

    /**
     * The palette colour band {@code index} draws in: the instance's own Colour (this device's for 0, else the viewed
     * instance's, read from its own parameter); without one, colour1 for this device and a colour of its own per viewed one.
     */
    private int paletteOf(int index) {
        Source s = index == 0 ? source : viewed.get(index - 1).source;
        return s.paletteColour(index == 0 ? colour1 : viewedColour(index));
    }

    static int viewedColour(int index) {
        return VIEWED_COLOURS[(index - 1) % VIEWED_COLOURS.length];
    }

    interface Mapping {
        double y(double value);
    }

    /** One signal's sweep from {@code start}, up to {@code end} (exclusive), {@code window} samples across the width. */
    private void signal(SYo g, int s, long start, long end, long window, int count, iok colour, Mapping y, double top, double bottom,
                        float strength) {
        signal(g, s, start, start, end, window, count, colour, y, top, bottom, strength);
    }

    /** As above, with only the samples from {@code from} on (the sweep's place across the window still set by start). */
    private void signal(SYo g, int s, long start, long from, long end, long window, int count, iok colour, Mapping y, double top,
                        double bottom, float strength) {
        boolean any = false;
        for (int x = 0; x < count; x++) {
            long t0 = start + (long) Math.floor(x * (double) window / count);
            long t1 = Math.max(t0 + 1, start + (long) Math.floor((x + 1) * (double) window / count));
            if (t0 < from) t0 = from;
            if (t1 > end) t1 = end;
            has[x] = t0 < end && drawn.range(s, t0, t1, range);
            if (has[x]) {
                lo[x] = range[0];
                hi[x] = range[1];
                any = true;
            }
        }
        if (any) trace(g, count, colour, y, top, bottom, strength);
    }

    /**
     * One signal as Bitwig's scope items draw it: linear, a fill from zero to the signal at half opacity, the signal
     * itself (each pixel's min to max) at full opacity and the zero line at a quarter; log (dB), a fill from the bottom
     * at a quarter and the signal's level. Pixels where nothing arrived stay empty.
     */
    private void trace(SYo g, int count, iok colour, Mapping y, double top, double bottom, float strength) {
        if (log) {
            g.nVd();
            for (int x = 0; x < count; x++) {
                if (!has[x]) continue;
                double level = clamp(y.y(db(lo[x], hi[x])), top, bottom);
                g.MRY(x, level, 1, bottom - level);
            }
            g.Hnt(colour.cfM(0.25F * strength));
            g.wGc(); // fill
            g.nVd();
            for (int x = 0; x < count; x++) if (has[x]) g.MRY(x, clamp(y.y(db(lo[x], hi[x])), top, bottom - 1), 1, 1);
            g.Hnt(colour.cfM(strength));
            g.wGc();
            return;
        }
        double zero = clamp(y.y(0), top, bottom);
        g.nVd(); // the fill, zero to the signal
        for (int x = 0; x < count; x++) {
            if (!has[x]) continue;
            double a = clamp(y.y(Math.max(hi[x], 0)), top, bottom), b = clamp(y.y(Math.min(lo[x], 0)), top, bottom);
            if (b > a) g.MRY(x, a, 1, b - a);
        }
        g.Hnt(colour.cfM(0.5F * strength));
        g.wGc();
        if (strength >= 1) {
            g.nVd(); // the zero line
            g.MRY(0, Math.min(zero, bottom - 1), count, 1);
            g.Hnt(colour.cfM(0.25F));
            g.wGc();
        }
        g.nVd(); // the signal: min to max of each pixel, at least one pixel tall
        for (int x = 0; x < count; x++) {
            if (!has[x]) continue;
            double a = clamp(y.y(hi[x]), top, bottom - 1), b = clamp(y.y(lo[x]), top, bottom - 1);
            g.MRY(x, a, 1, Math.max(1, b - a));
        }
        g.Hnt(colour.cfM(strength));
        g.wGc();
    }

    private static double db(float lo, float hi) {
        double v = Math.max(Math.abs(lo), Math.abs(hi));
        return v > 1e-10 ? 20 * Math.log10(v) : -200;
    }

    private static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : Math.min(v, hi);
    }

    /** A port's colour as shown (its source's when it colourises), or a palette colour, in the widget's theme. */
    private iok colour(Oez port, int palette) {
        AlY c = port != null ? port.Ktv() : AlY.cfM(Math.max(palette, 0));
        return aQG.cfM(c, PEn()).cfM(this);
    }

    void repaint() {
        jbi();
    }

    /**
     * One owner's atoms (in a fused module, one inner module's), their streams and the history they fill, shared by its scope items: the streams run
     * while any of them is shown, and the source is dropped when the last of them is disposed.
     */
    static final class Source {
        /** Whose signals a source has: an owner's, or in a fused module those of one inner module (the marker's scope). */
        private record Key(i2s owner, String scope) {
            @Override
            public boolean equals(Object o) {
                return o instanceof Key k && k.owner == owner && k.scope.equals(scope);
            }

            @Override
            public int hashCode() {
                return System.identityHashCode(owner) * 31 + scope.hashCode();
            }
        }

        private static final Map<Key, Source> SOURCES = new HashMap<>();
        final ScopeModel model = new ScopeModel();
        private final i2s owner;
        private final Key key;
        private final anM[] atoms;
        private final SSO[] data;
        private final foz[] frames;
        // The settings of the owner's own scope marker, each may be null: bound by the owner's first item. A source opened
        // only to be viewed from another device's big view (of() without a marker) has none until such an item is made.
        Param stereo, keep, update, sync, time, hz, beats, window;
        private int syncBeats = 1; // the value of sync that means beats
        Windows windows; // the window's choices, when window names a choice
        Param colour; // the instance's Colour: a choice whose value picks from palette
        int[] palette; // palette colours (Bitwig's display colours) in the choice's order
        private String colourId; // colour's ID, for the same device's other instances
        private boolean bound;
        private final List<Scope> shown = new ArrayList<>();
        private g2L project;
        private int items; // users: items made and not yet disposed, and other devices' big views viewing it
        private boolean running;
        long received; // frames, for the offline check

        private Source(Key key, anM[] atoms, PanelItem.Place m) {
            this.key = key;
            owner = key.owner;
            this.atoms = atoms;
            data = new SSO[atoms.length];
            frames = new foz[atoms.length];
            for (int i = 0; i < atoms.length; i++) {
                int index = i;
                frames[i] = event -> frame(index);
            }
            if (m != null) bind(m);
        }

        /** The settings the owner's scope marker names. */
        private void bind(PanelItem.Place m) {
            bound = true;
            stereo = Param.of(m, "stereo", "STEREO");
            keep = Param.of(m, "keep", "KEEP");
            update = Param.of(m, "update", "UPDATE");
            sync = Param.of(m, "sync", "WINDOW_SYNC");
            int b = 1;
            try {
                b = Integer.parseInt(m.setting("sync_beats", "1"));
            } catch (NumberFormatException ignored) {
            }
            syncBeats = b;
            time = Param.of(m, "time", "WINDOW_MS");
            hz = Param.of(m, "hz", "WINDOW_HZ");
            beats = Param.of(m, "beats", "WINDOW_BEATS");
            Windows w = Windows.parse(m.setting("windows", ""));
            Param p = w != null ? Param.of(m, "window", "") : null;
            window = w != null && p != null ? p : null;
            windows = window != null ? w : null;
            // count=2: the program's signal 2 is the transport's 1/16 count, for lining instances up (never drawn).
            if ("2".equals(m.setting("count", "").trim())) model.indexSignal(1);
            int[] pal = palette(m.setting("colours", ""));
            Param c = pal != null ? Param.of(m, "colour", "") : null;
            if (c != null) {
                colour = c;
                palette = pal;
                colourId = m.setting("colour", "").trim();
            }
        }

        /**
         * The owner's source, made at its first user: null when the owner has no oscilloscope atoms. Each call counts a
         * user, to be ended with {@link #release()}: the owner's own items (with their marker {@code m}) and the big views
         * of other devices viewing it ({@code m} null).
         */
        static Source of(i2s owner, PanelItem.Place m) {
            Key key = new Key(owner, m == null ? "" : m.setting("scope", ""));
            synchronized (SOURCES) {
                Source s = SOURCES.get(key);
                if (s == null) {
                    List<anM> found = new ArrayList<>();
                    if (m != null) found.addAll(m.components(anM.class));
                    else for (Object c : owner.SQN()) if (c instanceof anM a) found.add(a);
                    if (found.isEmpty()) return null;
                    s = new Source(key, found.toArray(new anM[0]), m);
                    // One engine, one sample rate: a new history starts at the rate another has measured, not the guess.
                    for (Source other : SOURCES.values()) {
                        if (other.model.rateKnown()) {
                            s.model.setRate(other.model.rate());
                            break;
                        }
                    }
                    SOURCES.put(key, s);
                    Items.trace("scope: " + found.size() + " oscilloscope atoms");
                } else if (!s.bound && m != null) {
                    s.bind(m);
                }
                s.items++;
                return s;
            }
        }

        /** A user of this source is done (an item disposed, a viewer no longer viewing it): the last one drops it. */
        void release() {
            synchronized (SOURCES) {
                if (--items <= 0) {
                    stop();
                    SOURCES.remove(key);
                }
            }
        }

        void attach(Scope s) {
            if (shown.isEmpty()) start();
            if (!shown.contains(s)) shown.add(s);
        }

        void detach(Scope s) {
            shown.remove(s);
            if (shown.isEmpty()) stop();
        }

        private void start() {
            if (running) return;
            running = true;
            for (int i = 0; i < atoms.length; i++) {
                data[i] = atoms[i].FzB();
                if (data[i] != null) data[i].cfM(frames[i]);
                tF stream = atoms[i].iCS();
                if (stream != null) stream.cfM(); // the engine writes the atom's frames while this runs
            }
        }

        private void stop() {
            if (!running) return;
            running = false;
            for (int i = 0; i < atoms.length; i++) {
                try {
                    tF stream = atoms[i].iCS();
                    if (stream != null) stream.FzB();
                    if (data[i] != null) data[i].MRY(frames[i]);
                } catch (Throwable t) {
                    Items.report("scope stop", t);
                }
                data[i] = null;
            }
        }

        /** Bitwig has handed over a new frame of atom {@code i}: into the history, and repaint. */
        private void frame(int i) {
            try {
                SSO d = data[i];
                if (d == null) return;
                received++;
                model.ingest(d.cfM(), d.FzB(), i < atoms.length / 2 || atoms.length == 1 ? 0 : 1, System.nanoTime());
                for (Scope s : shown) s.repaint();
            } catch (Throwable t) {
                Items.report("scope frame", t);
            }
        }

        boolean flag(Param p) {
            try {
                RangedValueTarget v = p != null ? p.value() : null;
                return v != null && v.getCurrentNormalizedValue() > 0.5;
            } catch (Throwable t) {
                return false;
            }
        }

        private static double value(Param p, double fallback) {
            try {
                RangedValueTarget v = p != null ? p.value() : null;
                return v != null ? v.getCurrentValue() : fallback;
            } catch (Throwable t) {
                return fallback;
            }
        }

        /** The window, in seconds: in beats of the project's tempo when synced, otherwise in milliseconds. */
        double seconds() {
            if (window != null) {
                double bpm = tempo();
                return windows.beats(choice(), barBeats()) * 60 / (bpm > 0 ? bpm : 120);
            }
            if (synced()) {
                double bpm = tempo();
                if (bpm > 0) return value(beats, 4) * 60 / bpm;
            }
            if (hz != null) return 1 / hertz(value(hz, pitch(1 / DEFAULT_SECONDS)));
            if (time != null) return value(time, DEFAULT_SECONDS * 1000) / 1000;
            return DEFAULT_SECONDS;
        }

        /** The project's tempo, or 0. */
        double tempo() {
            try {
                g2L p = project();
                return p != null ? p.tHK().qm() : 0;
            } catch (Throwable t) {
                return 0;
            }
        }

        /** The bar's length in beats in the project's time signature (4 in 4/4, 3.5 in 7/8); 4 when there is none. */
        double barBeats() {
            try {
                g2L p = project();
                jqE signature = p != null ? p.tHK().uva() : null;
                return signature != null ? Windows.barBeats(signature.E3(), signature.MIO()) : 4;
            } catch (Throwable t) {
                return 4;
            }
        }

        private g2L project() {
            if (project == null) {
                for (Object o = owner; o != null; o = o instanceof oDc d ? d.K_() : null) {
                    if (o instanceof g2L p) {
                        project = p;
                        break;
                    }
                }
            }
            return project;
        }

        /** A comma-separated list of palette colours, or null. */
        static int[] palette(String list) {
            if (list == null || list.isBlank()) return null;
            String[] parts = list.split(",");
            int[] out = new int[parts.length];
            try {
                for (int i = 0; i < parts.length; i++) out[i] = Integer.parseInt(parts[i].trim());
            } catch (NumberFormatException e) {
                return null;
            }
            return out;
        }

        /** Whether this instance has a Colour of its own. */
        boolean coloured() {
            return colour != null && palette != null;
        }

        /** The palette colour this instance's Colour picks; {@code fallback} without one. */
        int paletteColour(int fallback) {
            if (!coloured()) return fallback;
            int i = (int) Math.round(value(colour, -1));
            return i >= 0 && i < palette.length ? palette[i] : fallback;
        }

        /**
         * For a source opened only to be viewed (no marker of its own): what the viewer's marker says of the same device:
         * its Colour, by the viewer's parameter ID in its own contents, with the viewer's palette; and which signal carries
         * the transport's 1/16 count.
         */
        void colourLike(Source viewer) {
            if (model.indexSignal() < 0 && viewer.model.indexSignal() >= 0) model.indexSignal(viewer.model.indexSignal());
            if (colour != null || viewer.colourId == null || viewer.colourId.isEmpty()) return;
            Param c = Param.byId(owner, viewer.colourId);
            if (c != null) {
                colour = c;
                palette = viewer.palette;
            }
        }

        /** Adds or removes a listener to a parameter's changes (a repaint), when there is one. */
        void listen(Param p, foz listener, boolean add) {
            try {
                RangedValueTarget v = p != null ? p.value() : null;
                if (v == null) return;
                if (add) v.getValueChangedEventSource().addListener(listener);
                else v.getValueChangedEventSource().removeListener(listener);
            } catch (Throwable t) {
                Items.report("scope listen", t);
            }
        }

        /** This device's grid (its Window's note value from each bar line, or its bars), or null without a Window choice. */
        ScopeModel.Grid grid() {
            if (window == null || windows == null) return null;
            int c = choice();
            double bar = barBeats();
            return windows.isBars(c) ? new ScopeModel.Grid(0, (int) Math.round(windows.length(c)), bar) : new ScopeModel.Grid(windows.length(c), 0, bar);
        }

        /** The window parameter's choice. */
        int choice() {
            return (int) Math.round(value(window, 0));
        }

        /** Whether the window is in beats: the sync parameter at the value that means beats (on, for a toggle). */
        boolean synced() {
            return sync != null && beats != null && Math.round(value(sync, -1)) == syncBeats;
        }

        boolean zoomable() {
            return window != null || (sync != null && beats != null) || time != null || hz != null;
        }

        /** A pitch in semitones (69: A, 440 Hz) as Hz, as Bitwig shows its scope's Scaling. */
        static double hertz(double pitch) {
            return 440 * Math.pow(2, (pitch - 69) / 12);
        }

        static double pitch(double hertz) {
            return 69 + 12 * Math.log(hertz / 440) / Math.log(2);
        }

        /** {@code n} wheel steps: positive zooms in (a shorter window). In beats through {@link #BEAT_STEPS}. */
        void zoom(int n) {
            if (window != null) { // a choice: one step per notch, shorter windows first in the list
                int now = choice(), next = windows.step(now, n);
                if (next != now) window.set(next);
                return;
            }
            boolean synced = synced();
            Param p = synced ? beats : hz != null ? hz : time;
            RangedValueTarget v = p != null ? p.value() : null;
            if (v == null) return;
            double now = v.getCurrentValue();
            double next = synced ? beatStep(now, n) : p == hz ? now + HZ_STEP * n : now * Math.pow(TIME_STEP, -n);
            double lo = v.normalizedValueToValue(0), hi = v.normalizedValueToValue(1);
            next = Math.max(Math.min(lo, hi), Math.min(Math.max(lo, hi), next));
            if (next != now) p.set(next);
        }

        /** The beat window {@code n} steps from {@code now} (positive: shorter), snapping to the ladder. */
        static double beatStep(double now, int n) {
            int i = 0;
            for (int k = 0; k < BEAT_STEPS.length; k++) if (Math.abs(Math.log(BEAT_STEPS[k] / now)) < Math.abs(Math.log(BEAT_STEPS[i] / now))) i = k;
            boolean on = Math.abs(BEAT_STEPS[i] - now) < 1e-6;
            if (!on) { // between steps: the first step counts to the neighbour in that direction
                if (n > 0 && BEAT_STEPS[i] > now && i > 0) i--;
                if (n < 0 && BEAT_STEPS[i] < now && i < BEAT_STEPS.length - 1) i++;
                n -= Integer.signum(n);
            }
            i = Math.max(0, Math.min(BEAT_STEPS.length - 1, i - n));
            return BEAT_STEPS[i];
        }
    }

    /**
     * One of the file's parameters, read and set as Bitwig's controllers do: through Bitwig's parameter target when the
     * parameter belongs to a document (automation, modulation and one undo step per change), otherwise through its plain
     * value target.
     */
    static final class Param {
        private final v3U atom;
        private ValueAtomParameterTarget target;
        private RangedValueTarget plain;

        private Param(v3U atom) {
            this.atom = atom;
        }

        /** A parameter of a module's contents by its ID (as the framework resolves a marker's names there), or null. */
        static Param byId(i2s owner, String id) {
            if (!(owner instanceof off paths)) return null;
            for (String path : new String[]{id, "CONTENTS/" + id}) {
                try {
                    Object found = paths.cfM(path, Object.class);
                    if (found instanceof hSh || found instanceof Fbf || found instanceof zKO) return new Param((v3U) found);
                } catch (Exception notThere) { // an unknown path: try the next
                }
            }
            return null;
        }

        static Param of(PanelItem.Place m, String key, String fallback) {
            v3U atom = m.find(m.setting(key, fallback), v3U.class);
            return atom != null && (atom instanceof hSh || atom instanceof Fbf || atom instanceof zKO) ? new Param(atom) : null;
        }

        private ValueAtomParameterTarget target() {
            if (target == null) target = ValueAtomParameterTarget.createForAtom(atom); // null until the parameter is in a document
            return target;
        }

        RangedValueTarget value() {
            ValueAtomParameterTarget t = target();
            if (t != null) return t.getValueTarget();
            if (plain == null) plain = plain(atom);
            return plain;
        }

        /**
         * Bitwig's value target for a parameter outside a document: Decimal-, Indexed- or BooleanValueAtomValueTarget, the classes
         * the parameter target itself reads through. They aren't public, so they are made by name.
         */
        private static RangedValueTarget plain(v3U atom) {
            try {
                String name = "com.bitwig.flt.control_surface.values." + (atom instanceof hSh ? "Decimal" : atom instanceof zKO ? "Indexed" : "Boolean")
                              + "ValueAtomValueTarget";
                java.lang.reflect.Constructor<?> k = Class.forName(name).getDeclaredConstructors()[0];
                k.setAccessible(true);
                return (RangedValueTarget) k.newInstance(atom);
            } catch (Throwable t) {
                Items.report("scope parameter", t);
                return null;
            }
        }

        void set(double v) {
            RangedValueTarget value = value();
            if (value == null || !value.isSettable()) return;
            ValueAtomParameterTarget t = target();
            if (t != null) t.startedAdjusting(false, true);
            value.setCurrentValue(v);
            if (t != null) t.finishedAdjusting(false, true);
        }
    }
}
