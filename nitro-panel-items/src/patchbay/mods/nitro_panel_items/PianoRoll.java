package patchbay.mods.nitro_panel_items;

import java.util.BitSet;
import java.util.List;

import bitwig.obf.Igl; // an integer parameter (steps, offset, range)
import bitwig.obf.dJH; // a drag: its press
import bitwig.obf.dJM; // a drag: a move
import bitwig.obf.dKW; // a context menu being built
import bitwig.obf.drX; // a drag, as Bitwig's step rows make one
import bitwig.obf.dsb; // Bitwig's adapter from a drag to a press session
import bitwig.obf.dtS; // Bitwig's plain pane: a widget the panel factory can place and bind
import bitwig.obf.duU; // a press session of a widget
import bitwig.obf.dve; // a widget
import bitwig.obf.eoV; // the modifier keys of a mouse event
import bitwig.obf.eoW; // a drag kind (cfM: the left button)
import bitwig.obf.foz; // a listener
import bitwig.obf.imU; // the data array component itself; qoU(): a copy of it that belongs to no project
import bitwig.obf.iok; // a colour
import bitwig.obf.mUf; // a polyphonic observer: one value per voice
import bitwig.obf.w2G; // a data array: Bitwig's own begin / set / apply / end edits and its listeners
import com.bitwig.base.geom.DoubleRectangle;
import com.bitwig.base.geom.tfK; // a widget size
import com.bitwig.flt.app.CHR; // the application: its clipboard
import com.bitwig.flt.widget.core.device.kUM; // the Grid editor
import com.bitwig.graphics.SYo; // Bitwig's drawing surface

import bml.nitro.PanelItem;
import patchbay.mods.nitro_panel_items.RollModel.Note;

/**
 * Panel item {@code piano-roll}: steps across, semitones up, notes as bars over the steps they last, edited with the
 * mouse. It edits a float array of the file (layout in {@link RollModel}) through Bitwig's own edit calls, so undo,
 * saving, the engine and other views follow. The playhead of every voice is shown as Bitwig's Pitches shows it.
 *
 * <p>Settings (all optional): {@code array} the array's ID (ROLL), {@code steps} the integer parameter with the step
 * count (STEPS; without it, all the array's steps), {@code offset} the integer parameter with the display offset in
 * octaves (SCROLL_Y; 0), {@code range} the integer parameter with the octaves shown either side (ZOOM_Y; 1),
 * {@code playhead} the polyphonic observer of the step each voice plays (PLAYHEAD; else the owner's first one).
 *
 * <p>It keeps Bitwig's own objects, never a copy: the same file may be shown in several places, and each widget reads
 * the array when it paints.
 */
public final class PianoRoll extends dtS {
    static final String KIND = "piano-roll";

    /** The factory Framework: Nitro Devices makes for the kind (this mod's registration, panel-items.json). */
    public static final class Factory implements PanelItem {
        @Override
        public Object create(Place place) {
            return PianoRoll.create(place);
        }
    }
    // Bitwig's own pitch row in the default theme, measured from a screenshot of it.
    private static final iok WHITE_KEY = iok.cfM("#292929"), BLACK_KEY = iok.cfM("#1c1c1c"), C_LINE = iok.cfM("#3b3b3b");
    private static final iok NOTE_FILL = iok.cfM("#8d4d19"), NOTE_EDGE = iok.cfM("#ff7f17"), PLAYING = iok.cfM("#c7631c");
    private static final iok STEP_LINE = iok.cfM("#161616"), PLAYHEAD = iok.cfM("#ffffff");
    private static final boolean[] BLACK = {false, true, false, true, false, false, true, false, true, false, true, false};

    private final w2G roll;
    private final Igl steps, offset, range; // each may be null
    private final mUf playhead;              // null when there is none
    private final int capacity;
    private final foz changed = event -> jbi();               // repaint
    private final foz voices = event -> playheadMoved();
    private BitSet shownSteps = new BitSet();
    private boolean observing;

    private PianoRoll(w2G roll, Igl steps, Igl offset, Igl range, mUf playhead) {
        this.roll = roll;
        this.steps = steps;
        this.offset = offset;
        this.range = range;
        this.playhead = playhead;
        this.capacity = RollModel.capacity(roll.UNj().length);
    }

    /** The roll for a marker, or null when its array isn't there. */
    static dve create(PanelItem.Place m) {
        w2G roll = m.find(m.setting("array", "ROLL"), w2G.class);
        if (roll == null || RollModel.capacity(roll.UNj().length) < 1) {
            Items.trace("piano-roll: no float array '" + m.setting("array", "ROLL") + "' in the panel's owner");
            return null;
        }
        Igl steps = m.find(m.setting("steps", "STEPS"), Igl.class);
        Igl offset = m.find(m.setting("offset", "SCROLL_Y"), Igl.class);
        Igl range = m.find(m.setting("range", "ZOOM_Y"), Igl.class);
        mUf playhead = m.find(m.setting("playhead", "PLAYHEAD"), mUf.class);
        if (playhead == null) {
            List<mUf> observers = m.components(mUf.class); // the item's own module's
            if (!observers.isEmpty()) playhead = observers.get(0);
        }
        PianoRoll w = new PianoRoll(roll, steps, offset, range, playhead);
        w.H_(); // Bitwig's initialisation
        w.listen();
        return w;
    }

    private void listen() {
        roll.cfM(changed);
        for (Igl p : new Igl[]{steps, offset, range}) if (p != null) p.Hnt(changed);
        if (playhead != null) playhead.cfM(voices);
    }

    @Override
    public void iy_() { // disposed
        try {
            roll.MRY(changed);
            for (Igl p : new Igl[]{steps, offset, range}) if (p != null) p.FzB(changed);
            if (playhead != null) {
                playhead.MRY(voices);
                stopObserving();
            }
        } catch (Throwable t) {
            Items.report("dispose", t);
        }
        super.iy_();
    }

    @Override
    public void iA_() { // shown: the engine sends the playheads
        super.iA_();
        if (playhead != null && !observing) {
            playhead.FzB().cfM();
            observing = true;
        }
    }

    @Override
    public void iB_() { // hidden
        stopObserving();
        super.iB_();
    }

    private void stopObserving() {
        if (observing) {
            observing = false;
            playhead.FzB().FzB();
        }
    }

    @Override
    public tfK mL_() {
        return new tfK(eLY(20), eLY(16)); // minimum
    }

    @Override
    public tfK iH_() {
        return new tfK(eLY(124), eLY(100)); // preferred: what the panel gives it
    }

    @Override
    public tfK nj_() {
        return tfK.MRY(); // unbounded
    }

    @Override
    public tfK iI_() {
        return tfK.MRY(); // unbounded
    }

    // ---------- Geometry ----------

    int count() {
        return RollModel.clampSteps(steps != null ? steps.kIh() : capacity, capacity);
    }

    /** The lowest and highest semitone shown, as Pitches: the offset in octaves, plus and minus the range. */
    private int low() {
        return 12 * (octaves(offset, 0) - Math.max(1, octaves(range, 1)));
    }

    private int high() {
        return 12 * (octaves(offset, 0) + Math.max(1, octaves(range, 1)));
    }

    private static int octaves(Igl p, int fallback) {
        return p != null ? p.kIh() : fallback;
    }

    private double stepWidth() {
        return Sxo() / (double) count();
    }

    private double rowHeight() {
        return yiX() / (double) (high() - low() + 1);
    }

    int stepAt(double x) {
        return (int) Math.floor(x / stepWidth());
    }

    int semitoneAt(double y) {
        return high() - (int) Math.floor(y / rowHeight());
    }

    /** Whether {@code x} is on the right end of a note at step {@code s}: its last step's right part. */
    boolean nearEnd(double x, int s) {
        Note n = RollModel.at(RollModel.decode(roll.UNj(), count()), s);
        if (n == null || s != n.end()) return false;
        double w = stepWidth(), left = n.end() * w;
        return x - left >= Math.max(w * 0.5, w - eLY(3));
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
        if (w < 4 || h < 4) return;
        int count = count(), low = low(), high = high();
        double sw = w / count, rh = h / (high - low + 1);
        g.qoU(); // save
        for (int st = low; st <= high; st++) { // lanes, white and black keys as a piano
            double y = (high - st) * rh;
            rect(g, 0, y, w, rh, BLACK[Math.floorMod(st, 12)] ? BLACK_KEY : WHITE_KEY);
            if (Math.floorMod(st, 12) == 0) rect(g, 0, y + rh - 1, w, 1, C_LINE); // under each C
        }
        // where the steps are narrow (many of them, or a small roll), only the lines of the beats, then of the bars: a line a
        // step would leave nothing between them
        int every = sw >= eLY(3) ? 1 : sw >= eLY(3) / 2.0 ? 4 : 16;
        for (int s = every; s < count; s += every) rect(g, Math.round(s * sw), 0, 1, h, s % 4 == 0 ? C_LINE : STEP_LINE);
        BitSet playing = playingSteps(count);
        for (int s = playing.nextSetBit(0); s >= 0; s = playing.nextSetBit(s + 1)) rect(g, s * sw, 0, sw, h, PLAYHEAD.cfM(0.08F));
        double gap = Math.max(1, eLY(1) / 2.0), side = Math.min(gap, sw / 4), least = eLY(2);
        for (Note n : RollModel.decode(roll.UNj(), count)) {
            int st = n.semitone();
            if (st < low || st > high) continue;
            double x = n.start() * sw + side, y = (high - st) * rh + gap / 2;
            double nw = Math.max(1, n.length() * sw - 2 * side), nh = rh - gap;
            boolean thin = nh < least;
            if (thin) { // never thinner than can be seen, around the middle of its row
                nh = least;
                y = (high - st + 0.5) * rh - nh / 2;
            }
            if (thin || nw < eLY(3)) { // no room for an edge around a fill: the edge's colour alone
                rect(g, x, y, nw, nh, NOTE_EDGE);
                continue;
            }
            boolean on = false;
            for (int s = n.start(); s <= n.end(); s++) on |= playing.get(s);
            rect(g, x, y, nw, nh, on ? PLAYING : NOTE_FILL);
            g.nVd(); // new path
            g.MRY(x + 0.5, y + 0.5, nw - 1, nh - 1); // rectangle
            g.Hnt(NOTE_EDGE);
            g.IwV(1.0); // line width
            g.hbP(); // stroke
        }
        g.ucQ(); // restore
    }

    private static void rect(SYo g, double x, double y, double w, double h, iok colour) {
        g.nVd(); // new path
        g.MRY(x, y, w, h); // rectangle
        g.Hnt(colour);
        g.wGc(); // fill
    }

    /** The steps where a voice's playhead is, as Pitches highlights them. */
    private BitSet playingSteps(int count) {
        BitSet b = new BitSet(count);
        if (playhead == null) return b;
        for (int v = 0; v < playhead.cfM(); v++) {
            int s = (int) Math.floor(playhead.cfM(v, 0));
            if (s >= 0 && s < count) b.set(s);
        }
        return b;
    }

    private void playheadMoved() {
        BitSet now = playingSteps(count());
        if (!now.equals(shownSteps)) {
            shownSteps = now;
            jbi(); // repaint
        }
    }

    // ---------- Mouse ----------

    /**
     * A drag of the left button (drag kind {@code eoW.cfM}) on a step: our drag, as Bitwig's own step rows answer it.
     * Inside a Grid module's panel this is what keeps the press from moving the module.
     */
    @Override
    public drX MRY(eoW kind, double x, double y, eoV keys, int clicks) {
        try {
            if (kind == eoW.cfM && stepAt(x) >= 0 && stepAt(x) < count()) return new Drag(this);
        } catch (Throwable t) {
            Items.report("drag", t);
        }
        return super.MRY(kind, x, y, keys, clicks);
    }

    /** A press: the same drag, wrapped by Bitwig's own adapter, as its step rows do. */
    @Override
    public duU cfM(double x, double y, eoV keys, DoubleRectangle area, int clicks) {
        drX drag = MRY(eoW.cfM, x, y, keys, clicks);
        return drag != null ? new dsb(this, drag, x, y, keys) : super.cfM(x, y, keys, area, clicks);
    }

    /** The array, as a gesture edits it: Bitwig's own begin, set, apply and end. */
    RollGesture.Target target() {
        return new RollGesture.Target() {
            public float[] read() { return roll.UNj(); }
            public int steps() { return count(); }
            public void begin() { roll.Hnt(); }
            public void write(float[] values) {
                float[] now = roll.UNj();
                boolean any = false;
                for (int i = 0; i < now.length && i < values.length; i++) {
                    if (now[i] != values[i]) {
                        roll.cfM(i, values[i]);
                        any = true;
                    }
                }
                if (any) roll.FzB(); // apply: the engine hears it while dragging
            }
            public void end() { roll.IwV(); }
        };
    }

    /** One press to its release, as Bitwig delivers a drag: the press, moves, then the end. */
    static final class Drag extends drX {
        private final PianoRoll roll;
        private RollGesture gesture;

        Drag(PianoRoll roll) {
            this.roll = roll;
        }

        @Override
        public void cfM(dJH press) { // the press, in the roll's coordinates
            super.cfM(press);
            press(press.hbP(), press.Grk());
        }

        @Override
        public void cfM(dJM move) {
            super.cfM(move);
            move(move.hbP(), move.Grk());
        }

        @Override
        public void UNj() { // the drag ends (released or cancelled)
            super.UNj();
            finish();
        }

        @Override
        public boolean jC_() {
            return true; // wants the moves
        }

        @Override
        public boolean lE_() {
            return false;
        }

        @Override
        public boolean jS_() {
            return false;
        }

        void press(double x, double y) {
            try {
                if (gesture != null) return;
                int s = roll.stepAt(x);
                gesture = new RollGesture(roll.target(), s, roll.semitoneAt(y), roll.nearEnd(x, s));
            } catch (Throwable t) {
                Items.report("press", t);
            }
        }

        void move(double x, double y) {
            try {
                if (gesture != null) gesture.move(roll.stepAt(x), roll.semitoneAt(y));
            } catch (Throwable t) {
                Items.report("drag", t);
            }
        }

        void finish() {
            RollGesture g = gesture;
            gesture = null;
            if (g == null) return;
            try {
                g.release();
            } catch (Throwable t) {
                Items.report("release", t);
            }
        }
    }

    // ---------- Menu: Bitwig's own step commands ----------

    /**
     * Whether a right-click is for this widget (Bitwig asks the innermost one that says so for the menu). Not in the Grid
     * editor: the module's menu would be a short one there, without what mods add; {@link RollMenu} puts the rows in it.
     */
    @Override
    public boolean hDc() {
        return TMF(kUM.class) == null; // TMF(class): the widget of that class it is in
    }

    @Override
    public void cfM(dKW menu, double x, double y, eoV keys) {
        super.cfM(menu, x, y, keys);
        rows(menu);
    }

    void rows(dKW menu) {
        // Bitwig's clipboard keeps the object it is given: a copy of the array, so what happens to the roll later doesn't change it
        menu.cfM("Copy Steps", () -> CHR.Grk().cfM(((imU) roll).qoU()));
        menu.cfM("Paste Steps", () -> {
            Object pasted = CHR.Grk().cfM(roll.getClass());
            if (pasted instanceof w2G other) replace(RollModel.paste(roll.UNj(), other.UNj()));
        });
        menu.cfM("Clear Steps", () -> replace(RollModel.clear(roll.UNj())));
    }

    private void replace(float[] values) {
        RollGesture.Target t = target();
        t.begin();
        try {
            t.write(values);
        } finally {
            t.end();
        }
    }
}
