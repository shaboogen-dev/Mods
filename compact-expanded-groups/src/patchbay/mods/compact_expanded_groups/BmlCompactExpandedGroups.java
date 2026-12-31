package patchbay.mods.compact_expanded_groups;

import bitwig.obf.btu; // a group track's arranger lane layout
import bitwig.obf.cNP; // a colour transform
import bitwig.obf.dns; // value bindings
import bitwig.obf.dXk; // a resizable widget: the group's lane
import bitwig.obf.foz; // a value listener
import bitwig.obf.FVE; // a group's display settings
import bitwig.obf.iok; // a colour
import bitwig.obf.rMe; // an observable value
import bitwig.obf.ujq; // an observable number
import bitwig.obf.VGL; // a value-changed event
import bml.api.At;
import bml.api.Bml;
import bml.api.Hook;
import bml.api.Settings;
import com.bitwig.base.geom.DlD; // a clip rectangle
import com.bitwig.flt.document.core.iface.kWY; // a group track
import com.bitwig.flt.widget.core.timeline.BAM; // a group track's arranger timeline
import com.bitwig.graphics.SYo; // a graphics context
import com.bitwig.graphics.WzZ; // a graphics context that transforms colours
import com.bitwig.ramona.core.lBQ; // a boolean value
import com.bitwig.ramona.core.pCj; // a bindable number
import com.bitwig.ramona.core.uzc; // a bindable value
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * While a group track is expanded, its arranger lane uses a compact height that can't be resized,
 * and the summary of its child clips is drawn faded. Collapsed groups keep Bitwig's own height,
 * resizing and summary. The two values are set on the Settings > Mods page
 * ({@link CompactExpandedGroupsSettings}) and kept in the mod's settings.
 */
public final class BmlCompactExpandedGroups {
    static final int MIN_HEIGHT = 14, MAX_HEIGHT = 64, DEFAULT_HEIGHT = 21, DEFAULT_OPACITY = 15;

    private static final Bml.Mod MOD = Bml.mod("compact-expanded-groups");
    private static final Settings STORE = MOD.settings();
    private static final String HEIGHT_KEY = "height_px", OPACITY_KEY = "opacity_percent";

    private static volatile int compactHeight =
        clamp(STORE.getInt(HEIGHT_KEY, DEFAULT_HEIGHT), MIN_HEIGHT, MAX_HEIGHT);
    private static volatile int expandedSummaryPercent =
        clamp(STORE.getInt(OPACITY_KEY, DEFAULT_OPACITY), 0, 100);

    /** Notifies the bound group heights when the compact height changes. */
    private static final HeightSetting HEIGHT_SETTING = new HeightSetting();
    private static final cNP SUMMARY_FADE = (r, g, b, a) ->
        new double[]{r, g, b, a * (expandedSummaryPercent / 100.0)};

    /** The group and the lane of the binding being made: set and used within one call of btu.QOl. */
    private static final ThreadLocal<kWY> HEIGHT_GROUP = new ThreadLocal<>();
    private static final ThreadLocal<dXk> HEIGHT_LANE = new ThreadLocal<>();

    /** Each group lane's bound height, which knows whether the compact height shows. Weak: never extends a lane's lifetime. */
    private static final Map<dXk, CompactHeightValue> GROUP_LANES =
        Collections.synchronizedMap(new WeakHashMap<>());

    /** The timelines that painted an expanded group, to repaint when the opacity changes. Weak: never extends their lifetime. */
    private static final Map<BAM, Boolean> GROUP_TIMELINES =
        Collections.synchronizedMap(new WeakHashMap<>());

    private BmlCompactExpandedGroups() {}

    // ---------------------------------------------------------------------
    // Hooks
    // ---------------------------------------------------------------------

    /** The group lane's height binding reads the group's display settings: note them for the binding below. */
    @Hook(target = btu.class, method = "QOl", at = At.REPLACE_CALL, callOwner = kWY.class, call = "nfq",
          id = "capture-group-display-settings")
    public static FVE captureGroupDisplaySettings(final kWY group) {
        final FVE settings = group == null ? null : group.nfq();
        HEIGHT_GROUP.set(settings == null ? null : group);
        return settings;
    }

    /** The lane whose height is bound next: note it, so its resize handle follows the compact height. */
    @Hook(target = btu.class, method = "QOl", at = At.REPLACE_CALL, callOwner = dXk.class, call = "qFI",
          id = "capture-group-lane")
    public static pCj captureGroupLane(final dXk lane) {
        HEIGHT_LANE.set(lane);
        return lane.qFI(); // the lane's height
    }

    /**
     * Binds the lane height. Bitwig's stored height is kept; only the bound value becomes compact
     * while the group is expanded. The lane offers no resize handle meanwhile ({@link #laneResizable}).
     */
    @Hook(target = btu.class, method = "QOl", at = At.REPLACE_CALL, callOwner = btu.class, call = "cfM",
          id = "bind-expanded-compact-height")
    public static void bindGroupHeight(final uzc destination, final rMe nativeHeightSource, final boolean flag) {
        final kWY group = HEIGHT_GROUP.get();
        final dXk lane = HEIGHT_LANE.get();
        HEIGHT_GROUP.remove();
        HEIGHT_LANE.remove();
        if (group == null) {
            dns.cfM(destination, nativeHeightSource, flag);
            return;
        }
        final lBQ expanded = group.nfq().FzB();
        // Bitwig's lane widget casts its height's source to a number when it writes the height back, so a
        // numeric source gets a numeric wrapper. In 6.1.4 both of Bitwig's sources here are numeric.
        final CompactHeightValue height = nativeHeightSource instanceof ujq numeric
            ? new NumericCompactHeightValue(numeric, expanded)
            : new CompactHeightValue(nativeHeightSource, expanded);
        dns.cfM(destination, height, flag);
        if (lane != null) GROUP_LANES.put(lane, height);
    }

    /**
     * The lane's pointer test asks whether vertical resizing is on before it offers the resize handle:
     * not while a group lane shows the compact height. Bitwig's "vertical resizing enabled" itself is
     * left alone: Bitwig's track lanes are made not to keep their resized height while resizing is off
     * (dXk.ejd(false) in btR), so turning it off would lay the lane out at its content's height.
     */
    @Hook(target = dXk.class, method = "cfM(LeoW;DDLeoV;I)LdrX;", at = At.REPLACE_CALL,
          callOwner = dXk.class, call = "bkb()Z", id = "compact-lane-no-resize-handle")
    public static boolean laneResizable(final dXk lane) {
        if (!lane.bkb()) return false; // Bitwig's own setting
        final CompactHeightValue height = GROUP_LANES.get(lane);
        return height == null || !height.compact();
    }

    /** The group timeline paints its child-clip summary twice (two passes); both go through here. */
    @Hook(target = BAM.class, method = "Hnt(Lcom/bitwig/graphics/SYo;DDLcom/bitwig/base/geom/DlD;)V",
          at = At.REPLACE_CALL, callOwner = BAM.class, call = "cfM", occurrence = 1,
          id = "fade-expanded-group-summary-1")
    public static void paintGroupChildSummary1(
            final BAM timeline, final SYo graphics, final kWY group,
            final double start, final double end, final DlD clip, final boolean pass) {
        paintGroupChildSummary(timeline, graphics, group, start, end, clip, pass);
    }

    @Hook(target = BAM.class, method = "Hnt(Lcom/bitwig/graphics/SYo;DDLcom/bitwig/base/geom/DlD;)V",
          at = At.REPLACE_CALL, callOwner = BAM.class, call = "cfM", occurrence = 2,
          id = "fade-expanded-group-summary-2")
    public static void paintGroupChildSummary2(
            final BAM timeline, final SYo graphics, final kWY group,
            final double start, final double end, final DlD clip, final boolean pass) {
        paintGroupChildSummary(timeline, graphics, group, start, end, clip, pass);
    }

    /**
     * Calls Bitwig's own summary painter without changing the document. Only the graphics context
     * changes, and only while this group is expanded: at 100 % nothing is wrapped, at 0 % the
     * summary isn't painted at all.
     */
    private static void paintGroupChildSummary(
            final BAM timeline, final SYo graphics, final kWY group,
            final double start, final double end, final DlD clip, final boolean pass) {
        final FVE settings = group == null ? null : group.nfq();
        if (settings == null || !settings.FzB().getBoolValue()) { // collapsed: Bitwig's own
            timeline.cfM(graphics, group, start, end, clip, pass);
            return;
        }
        GROUP_TIMELINES.put(timeline, Boolean.TRUE);
        final int percent = expandedSummaryPercent;
        if (percent <= 0) return;
        // Bitwig's colour-transform decorator: the painter still draws exactly the same content.
        timeline.cfM(percent >= 100 ? graphics : new AlphaGraphics(graphics), group, start, end, clip, pass);
    }

    /**
     * The decorator transforms colours set through the RGBA and pattern paths. Its separate
     * colour-object path forwards straight to the wrapped context, so fade that one here.
     */
    private static final class AlphaGraphics extends WzZ {
        AlphaGraphics(final SYo base) { super(base, SUMMARY_FADE); }
        @Override public void MRY(final iok colour) { // set the colour
            super.MRY(colour.cfM((float) (colour.hUR() * (expandedSummaryPercent / 100.0)))); // with alpha
        }
    }

    private static void repaintGroupTimelines() {
        final BAM[] snapshot;
        synchronized (GROUP_TIMELINES) {
            snapshot = GROUP_TIMELINES.keySet().toArray(new BAM[0]);
        }
        // The repaint the timeline's own group-model listener requests.
        for (BAM timeline : snapshot) timeline.qlO();
    }

    // ---------------------------------------------------------------------
    // Settings, read and written by CompactExpandedGroupsSettings
    // ---------------------------------------------------------------------

    static int height() {
        return compactHeight;
    }

    static int opacity() {
        return expandedSummaryPercent;
    }

    static void setHeight(final double proposed) {
        final int before = compactHeight, next = clamp((int) Math.round(proposed), MIN_HEIGHT, MAX_HEIGHT);
        if (before == next) return;
        compactHeight = next;
        STORE.putInt(HEIGHT_KEY, next);
        HEIGHT_SETTING.changed(before, next);
    }

    static void setOpacity(final double proposed) {
        final int next = clamp((int) Math.round(proposed), 0, 100);
        if (expandedSummaryPercent == next) return;
        expandedSummaryPercent = next;
        STORE.putInt(OPACITY_KEY, next);
        repaintGroupTimelines();
    }

    private static int clamp(final int value, final int min, final int max) { return Math.max(min, Math.min(max, value)); }

    /** The compact height as an observable value, so bound group heights update when it changes. */
    private static final class HeightSetting implements rMe {
        private final CopyOnWriteArrayList<foz> listeners = new CopyOnWriteArrayList<>();

        void changed(final int before, final int next) {
            if (listeners.isEmpty()) return;
            // Bitwig's listeners cast the event to its value-changed event: never pass the value itself.
            final VGL event = new VGL(this, Integer.valueOf(before), Integer.valueOf(next));
            for (foz listener : listeners) listener.eventOccurred(event);
        }

        @Override public Object getValue() { return Integer.valueOf(compactHeight); }
        @Override public boolean isSettable() { return false; }
        @Override public void setValue(final Object value) { }
        @Override public boolean isObservable() { return true; }
        @Override public void addListener(final foz listener) { if (listener != null) listeners.addIfAbsent(listener); }
        @Override public void removeListener(final foz listener) { listeners.remove(listener); }
    }

    /**
     * The lane height: the compact height while the group is expanded, else Bitwig's own. While the
     * compact height shows, writes leave Bitwig's stored height alone: the lane widget writes back the
     * height it is laid out at, and that is the compact one.
     */
    private static class CompactHeightValue implements rMe {
        private final rMe nativeSource;
        private final lBQ expanded;

        CompactHeightValue(final rMe nativeSource, final lBQ expanded) {
            this.nativeSource = nativeSource;
            this.expanded = expanded;
        }

        /** Whether the compact height shows: the group is expanded. */
        final boolean compact() { return expanded.getBoolValue(); }

        @Override public Object getValue() {
            return compact() ? Integer.valueOf(compactHeight) : nativeSource.getValue();
        }
        @Override public boolean isSettable() { return nativeSource.isSettable(); }
        @Override public void setValue(final Object value) { if (!compact()) nativeSource.setValue(value); }
        @Override public boolean isObservable() { return nativeSource.isObservable() || expanded.isObservable(); }
        @Override public void addListener(final foz listener) {
            nativeSource.addListener(listener);
            expanded.addListener(listener);
            HEIGHT_SETTING.addListener(listener);
        }
        @Override public void removeListener(final foz listener) {
            nativeSource.removeListener(listener);
            expanded.removeListener(listener);
            HEIGHT_SETTING.removeListener(listener);
        }
    }

    /**
     * The same for Bitwig's numeric height. The lane widget's height setter (dXn.IwV) casts the source
     * to a number and writes through it; a plain value made it throw (resizing, reordering, the action).
     */
    private static final class NumericCompactHeightValue extends CompactHeightValue implements ujq {
        private final ujq nativeNumber;

        NumericCompactHeightValue(final ujq nativeNumber, final lBQ expanded) {
            super(nativeNumber, expanded);
            this.nativeNumber = nativeNumber;
        }

        @Override public Number getMinValue() { return nativeNumber.getMinValue(); }
        @Override public Number getMaxValue() { return nativeNumber.getMaxValue(); }
        @Override public int getIntegerValue() { return compact() ? compactHeight : nativeNumber.getIntegerValue(); }
        @Override public long getLongValue() { return compact() ? compactHeight : nativeNumber.getLongValue(); }
        @Override public double getDoubleValue() { return compact() ? compactHeight : nativeNumber.getDoubleValue(); }
        @Override public void setIntegerValue(final int value) { if (!compact()) nativeNumber.setIntegerValue(value); }
        @Override public void setLongValue(final long value) { if (!compact()) nativeNumber.setLongValue(value); }
        @Override public void setFloatValue(final float value) { if (!compact()) nativeNumber.setFloatValue(value); }
        @Override public void setDoubleValue(final double value) { if (!compact()) nativeNumber.setDoubleValue(value); }
    }
}
