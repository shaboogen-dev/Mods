package patchbay.mods.nitro_panel_items;

import bml.nitro.PanelItem;
import bml.nitro.widget.Canvas;
import bml.nitro.widget.CustomWidget;
import bml.nitro.widget.ModuleContext;
import bml.nitro.widget.WidgetItem;

/**
 * The 3-band EQ display, a custom view (Framework: Nitro Devices' {@code custom_views}) for Plug-in Panels: the response
 * of a 3-band EQ (the curve: {@link EqCurve}) on a dark display, a 0 dB line, and a line per band split. Dragging a line,
 * anywhere along its height, sets that split's frequency, as one undo step and one automation touch; a double-click on it
 * sets the split to the plug-in's default, as a double-click on a panel knob does; the hovered line lights up, the dragged one takes the accent colour. Its five roles read their real
 * units through the view's maps (declared in panel-items.json, a panel's own over them).
 *
 * <p>Colours are the interface theme's, by name, read at each paint. The curve is worked out again only when a value or
 * the size changes; nothing is drawn while nothing changes (no levels, no timers).
 */
public final class EqView extends CustomWidget {
    static final String LOW = "Low gain", MID = "Mid gain", HIGH = "High gain", SPLIT1 = "Split 1", SPLIT2 = "Split 2";
    static final String[] ROLES = { LOW, MID, HIGH, SPLIT1, SPLIT2 };
    /** Where the curve's splits sit when a split has no parameter (no line is drawn for it then). */
    static final double DEFAULT_SPLIT1 = 200, DEFAULT_SPLIT2 = 2000;

    /** The kind's factory: one view per place. */
    public static final class Factory extends WidgetItem {
        @Override
        protected CustomWidget widget(PanelItem.Place place) {
            return new EqView();
        }
    }

    // the theme's colours (Plug-in Panels' theme sheet names), with Bitwig 6.1's defaults as fallbacks
    static final String C_BACK = "Display Background", C_STROKE = "Display Stroke", C_ZERO = "Grey 5", C_MARKER = "Subtle Light Text",
            C_HOVER = "Knob Line", C_ACCENT = "Accent (default)", C_CURVE = "Automation Color";

    private String hovered, dragged;   // the split under the pointer, the split being dragged (role names), or null
    private double[] curve;            // y per pixel column
    private String curveKey = "";

    @Override
    public void attach(ModuleContext ctx) {
        super.attach(ctx);
        ctx.watch(ROLES);
    }

    // ---- what is drawn

    private double gain(String role) { return ctx.real(role, 0); }

    private double split(String role) {
        double f = ctx.real(role, Double.NaN);
        return Double.isNaN(f) || f <= 0 ? (role.equals(SPLIT1) ? DEFAULT_SPLIT1 : DEFAULT_SPLIT2) : f;
    }

    /** The dB axis's half-height: the gains' widest end. */
    private double span() {
        double widest = Double.NaN;
        for (String r : new String[] { LOW, MID, HIGH }) {
            var u = ctx.units(r);
            if (u != null && u.usable()) widest = Double.isNaN(widest) ? Math.max(Math.abs(u.min()), Math.abs(u.max()))
                    : Math.max(widest, Math.max(Math.abs(u.min()), Math.abs(u.max())));
        }
        return EqCurve.span(widest);
    }

    private static double inset(Canvas g) { return 2 * g.unit(); }

    private static double x(Canvas g, double f) { return EqCurve.shareOf(f) * g.width(); }

    private static double y(Canvas g, double db, double span) {
        double half = g.height() / 2;
        return half - db / span * (half - inset(g));
    }

    @Override
    public void paint(Canvas g) {
        measure(g);
        double w = g.width(), h = g.height(), u = g.unit();
        int back = ctx.interfaceColor(ctx.config("background", "").isBlank() ? C_BACK : ctx.config("background", ""), // the item's background replaces the display's
                ctx.interfaceColor(C_BACK, 0xFF1C1C1C)), stroke = ctx.interfaceColor(C_STROKE, 0x3C000000),
            zero = ctx.interfaceColor(C_ZERO, 0xFF494949), marker = ctx.interfaceColor(C_MARKER, 0x78FFFFFF),
            hover = ctx.interfaceColor(C_HOVER, 0xFFF2F2F2), accent = ctx.interfaceColor(C_ACCENT, 0xFFFF8713),
            line = ctx.interfaceColor(C_CURVE, 0xFFC8C8C8);
        g.fillRect(0, 0, w, h, back);
        g.begin().rect(0.5, 0.5, w - 1, h - 1).color(stroke).lineWidth(1).stroke();
        double span = span();
        double zy = Math.round(y(g, 0, span)) + 0.5;
        g.line(0, zy, w, zy, 1, zero);

        double low = gain(LOW), mid = gain(MID), high = gain(HIGH), s1 = split(SPLIT1), s2 = split(SPLIT2);
        for (String role : new String[] { SPLIT1, SPLIT2 }) {
            if (!ctx.has(role)) continue;
            int c = role.equals(dragged) ? accent : role.equals(hovered) && dragged == null ? hover : marker;
            double lx = Math.round(x(g, role.equals(SPLIT1) ? s1 : s2)) + 0.5;
            g.line(lx, 0, lx, h, 1, c);
        }

        String key = w + "|" + h + "|" + span + "|" + low + "|" + mid + "|" + high + "|" + s1 + "|" + s2;
        if (!key.equals(curveKey)) {
            int n = (int) Math.ceil(w) + 1;
            curve = new double[n];
            for (int i = 0; i < n; i++) curve[i] = y(g, EqCurve.db(EqCurve.frequencyAt(i / w), low, mid, high, s1, s2), span);
            curveKey = key;
        }
        g.begin().moveTo(0, curve[0]);
        for (int i = 1; i < curve.length; i++) g.lineTo(i, curve[i]);
        g.color(line).lineWidth(u / 3).stroke(); // a third of a cell: 2 px at 150 %, as thin as a plug-in's own EQ curve
    }

    // ---- the mouse: a split's line is the target, anywhere along its height

    /** The split whose line is nearest a point, within reach, or null. */
    private String splitAt(double px) {
        if (ctx == null || canvasWidth <= 0) return null;
        String best = null;
        double bd = Math.max(4, reach);
        for (String role : new String[] { SPLIT1, SPLIT2 }) {
            if (!ctx.has(role)) continue;
            double d = Math.abs(px - EqCurve.shareOf(split(role)) * canvasWidth);
            if (d <= bd) { bd = d; best = role; }
        }
        return best;
    }

    private double canvasWidth, reach;   // the last paint's width and a line's reach (see measure)

    @Override
    public void hover(double x, double y) {
        String now = Double.isNaN(x) ? null : splitAt(x);
        if (!java.util.Objects.equals(now, hovered)) { hovered = now; ctx.repaint(); }
    }

    @Override public boolean takes(Pointer p) { return p.main() && splitAt(p.x()) != null; }

    @Override public String target(double x, double y) { return splitAt(x); }

    @Override public String cursor(double x, double y) { return splitAt(x) != null ? "resize-horizontal" : null; }

    @Override
    public String hint(Pointer p, Gesture gesture) {
        if (splitAt(p.x()) == null) return null;
        if (gesture == Gesture.DOUBLE_CLICK) return "Set to default"; // Bitwig's words for a knob's double-click
        if (gesture != Gesture.DRAG) return null;
        return p.shift() ? "Set frequency (fine)" : "Set frequency";
    }

    /** The status bar's value: the plug-in's own text for it ("220 Hz"), exact whatever its map; else the view's reading. */
    @Override
    public String valueText(String name) {
        String own = ctx.has(name) ? ctx.text(name) : null;
        if (own != null && !own.isBlank()) return own;
        if (SPLIT1.equals(name) || SPLIT2.equals(name)) return EqCurve.hertz(ctx.real(name, Double.NaN));
        if (LOW.equals(name) || MID.equals(name) || HIGH.equals(name)) return EqCurve.decibels(ctx.real(name, Double.NaN));
        return null;
    }

    @Override
    public Drag press(Pointer p) {
        String role = splitAt(p.x());
        if (role == null || canvasWidth <= 0) return null;
        if (p.clicks() >= 2) { // the second press of a double-click (Bitwig's count): the plug-in's default, one undo step
            ctx.reset(role);
            ctx.repaint();
            return TAKEN;
        }
        double w = canvasWidth;
        double[] at = { EqCurve.shareOf(split(role)) * w };   // the line's position: it follows the pointer's moves, not its point
        double[] last = { p.x() };
        boolean fine = p.shift();
        boolean[] begun = { false };   // the gesture begins at the first move: a click alone (a double-click's first) touches nothing
        dragged = role;
        ctx.repaint();
        return new Drag() {
            @Override public void move(double x, double y) {
                if (!begun[0]) { begun[0] = true; ctx.begin(role); }
                at[0] += (x - last[0]) * (fine ? 0.1 : 1);
                last[0] = x;
                at[0] = Math.max(0, Math.min(w, at[0]));
                ctx.setReal(role, EqCurve.frequencyAt(at[0] / w));
            }
            @Override public void release(double x, double y) { finish(); }
            @Override public void cancel() { finish(); }
            private void finish() {
                if (dragged == null) return;
                if (begun[0]) ctx.end(role);
                dragged = null;
                ctx.repaint();
            }
        };
    }

    @Override
    public void detach() {
        dragged = hovered = null;
    }

    /** At each paint: the width and a line's reach (half a cell either side) that the hit tests, which run outside painting, use. */
    private void measure(Canvas g) {
        canvasWidth = g.width();
        reach = Math.round(g.unit());
    }
}
