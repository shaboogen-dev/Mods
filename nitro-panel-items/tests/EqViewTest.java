package patchbay.mods.nitro_panel_items;

import bml.nitro.widget.Canvas;
import bml.nitro.widget.CustomWidget;
import bml.nitro.widget.ModuleContext;
import bml.nitro.widget.ViewSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Offline test of the 3-band EQ view (EqView) on a test ViewSource, painted on a recording canvas, as Plug-in Panels
 * hosts it: what it draws (background, 0 dB line, a line per assigned split and no handles, the curve halfway between the
 * bands at each split), the hover and drag looks, the hit tests and texts, and a drag: one begin and one end around the
 * values it sets, the line following the pointer's moves (a tenth of them with Shift).
 *
 *   javac -cp <Nitro Devices helper.jar> -d out src/.../EqCurve.java src/.../EqView.java tests/EqViewTest.java
 *   java -cp out;<Nitro Devices helper.jar>;<bitwig.jar>;<libs.jar>;<bml-api.jar> patchbay.mods.nitro_panel_items.EqViewTest
 *
 * Prints EQ_VIEW_OK, or the failures and exits 1.
 */
public final class EqViewTest {
    static int failures;
    static final double W = 330, H = 165, UNIT = 6; // Bitwig's canvas unit at 150 %: a panel cell (4 layout units)
    static final int MARKER = 0x78FFFFFF, HOVER = 0xFFF2F2F2, ACCENT = 0xFFFF8713, CURVE = 0xFFC8C8C8, ZERO = 0xFF494949;

    /** A view source as Plug-in Panels gives one: the roles' 0..1 values, their units (the declared ones), and the gestures. */
    static final class Source implements ViewSource {
        final Map<String, Double> values = new HashMap<>();
        final Map<String, Units> units = new HashMap<>();
        final List<String> log = new ArrayList<>();
        final Map<String, String> texts = new HashMap<>();   // the plug-in's own display texts
        final Map<String, Double> defaults = new HashMap<>();
        @Override public String text(String role) { return texts.get(role); }
        @Override public boolean reset(String role) { Double d = defaults.get(role); if (d == null || !has(role)) return false; values.put(role, d); log.add("reset " + role); return true; }
        @Override public boolean has(String role) { return values.containsKey(role); }
        @Override public double normalized(String role) { Double v = values.get(role); return v == null ? Double.NaN : v; }
        @Override public boolean setNormalized(String role, double v) { if (!has(role)) return false; values.put(role, v); log.add("set " + role); return true; }
        @Override public void begin(String role) { log.add("begin " + role); }
        @Override public void end(String role) { log.add("end " + role); }
        @Override public Units units(String role) { return units.get(role); }
        @Override public double level(String which, boolean peak) { return Double.NaN; }
    }

    /** One stroke or fill: its colour, line width and points. */
    record Shape(String op, int color, double width, List<double[]> points) { }

    static final class Recorder implements Canvas.Surface {
        final List<Shape> shapes = new ArrayList<>();
        List<double[]> path = new ArrayList<>();
        int color;
        double width = 1;
        @Override public void save() { }
        @Override public void restore() { }
        @Override public void newPath() { path = new ArrayList<>(); }
        @Override public void moveTo(double x, double y) { path.add(new double[] { x, y }); }
        @Override public void lineTo(double x, double y) { path.add(new double[] { x, y }); }
        @Override public void rect(double x, double y, double w, double h) { path.add(new double[] { x, y }); path.add(new double[] { x + w, y + h }); }
        @Override public void circle(double x, double y, double r) { }
        @Override public void color(int argb) { color = argb; }
        @Override public void gradient(double x0, double y0, double x1, double y1, double[] o, int[] c) { }
        @Override public void lineWidth(double w) { width = w; }
        @Override public void fill() { shapes.add(new Shape("fill", color, width, path)); }
        @Override public void stroke() { shapes.add(new Shape("stroke", color, width, path)); }
        @Override public void text(double x, double y, String s, int argb) { }
        @Override public double textWidth(String s) { return Double.NaN; }
    }

    static Recorder paint(EqView v) {
        Recorder r = new Recorder();
        v.paint(Canvas.on(r, W, H, UNIT));
        return r;
    }

    static final ViewSource.Units GAIN = new ViewSource.Units(-24, 24, "linear", "dB"), FREQ = new ViewSource.Units(20, 20000, "log", "Hz");

    public static void main(String[] args) {
        Source src = new Source();
        for (String g : new String[] { EqView.LOW, EqView.MID, EqView.HIGH }) src.units.put(g, GAIN);
        for (String s : new String[] { EqView.SPLIT1, EqView.SPLIT2 }) src.units.put(s, FREQ);
        src.values.put(EqView.LOW, GAIN.normalized(3));
        src.values.put(EqView.MID, GAIN.normalized(-9));
        src.values.put(EqView.HIGH, GAIN.normalized(5));
        src.values.put(EqView.SPLIT1, FREQ.normalized(300));
        src.values.put(EqView.SPLIT2, FREQ.normalized(3000));
        EqView v = new EqView();
        v.attach(ModuleContext.offlineView(src, Map.of()));

        Recorder r = paint(v);
        double x1 = EqCurve.shareOf(300) * W, x2 = EqCurve.shareOf(3000) * W;
        double half = H / 2, inset = 2 * UNIT, span = 24;
        java.util.function.DoubleUnaryOperator y = db -> half - db / span * (half - inset);
        // the 0 dB line
        expect(r.shapes.stream().anyMatch(s -> s.op.equals("stroke") && s.color == ZERO && Math.abs(s.points.get(0)[1] - (Math.round(y.applyAsDouble(0)) + 0.5)) < 1e-9),
               "the 0 dB line, across at 0 dB");
        // a line per split, in the marker colour, and no handles
        List<Shape> lines = verticals(r, MARKER);
        expect(lines.size() == 2, "two split lines: " + lines.size());
        expect(lines.size() == 2 && Math.abs(lines.get(0).points.get(0)[0] - (Math.round(x1) + 0.5)) < 1e-9 && Math.abs(lines.get(1).points.get(0)[0] - (Math.round(x2) + 0.5)) < 1e-9,
               "at 300 Hz and 3 kHz on the log axis");
        expect(r.shapes.stream().noneMatch(s -> s.op.equals("fill") && s.color == MARKER), "no handles");
        // the curve: a point per pixel column, halfway between the bands at each split
        Shape curve = r.shapes.stream().filter(s -> s.op.equals("stroke") && s.color == CURVE).findFirst().orElse(null);
        expect(curve != null && curve.points.size() == (int) Math.ceil(W) + 1, "the curve: a point per pixel column");
        expect(curve != null && Math.abs(curve.width - 2) < 1e-9, "the curve a third of a unit wide (2 px at 150 %)");
        if (curve != null) {
            double atSplit1 = curve.points.get((int) Math.round(x1))[1], atSplit2 = curve.points.get((int) Math.round(x2))[1];
            expect(Math.abs(atSplit1 - y.applyAsDouble(-3)) < 1.0, "at Split 1 the curve is halfway between +3 and -9 dB: y " + atSplit1 + " vs " + y.applyAsDouble(-3));
            expect(Math.abs(atSplit2 - y.applyAsDouble(-2)) < 1.0, "at Split 2 halfway between -9 and +5 dB: y " + atSplit2 + " vs " + y.applyAsDouble(-2));
            expect(Math.abs(curve.points.get(0)[1] - y.applyAsDouble(3)) < 0.3 && Math.abs(curve.points.get(curve.points.size() - 1)[1] - y.applyAsDouble(5)) < 0.3, "flat at the band levels at both ends");
        }

        // hit tests and texts
        expect(EqView.SPLIT1.equals(v.target(x1 + 3, 80)), "the line is the target, its whole height (3 px off)");
        expect(EqView.SPLIT1.equals(v.target(x1 - 5, 1)), "at its top too, within half a cell");
        expect(v.target(x1 + 8, 80) == null, "not further than half a cell (6 px at 150 %)");
        expect(v.target((x1 + x2) / 2, 80) == null, "between the lines: nothing");
        expect("resize-horizontal".equals(v.cursor(x2, 50)), "a resize cursor over a line");
        expect(v.takes(new CustomWidget.Pointer(x2, 50, 0, 0, 0)) && !v.takes(new CustomWidget.Pointer(5, 50, 0, 0, 0)), "takes a press on a line only");
        expect("300 Hz".equals(v.valueText(EqView.SPLIT1)) && "3.00 kHz".equals(v.valueText(EqView.SPLIT2)), "split texts: " + v.valueText(EqView.SPLIT1) + ", " + v.valueText(EqView.SPLIT2));
        expect("-9.0 dB".equals(v.valueText(EqView.MID)), "a gain's text: " + v.valueText(EqView.MID));
        expect("Set frequency".equals(v.hint(new CustomWidget.Pointer(x1, 50, 0, 0, 0), CustomWidget.Gesture.DRAG)), "the drag hint");

        // hover
        v.hover(x2, 60);
        expect(verticals(paint(v), HOVER).size() == 1, "hovering a line lights it");
        v.hover(Double.NaN, Double.NaN);
        expect(verticals(paint(v), HOVER).isEmpty(), "leaving puts it back");

        // a click alone (no move) touches nothing: no gesture, so a double-click's first click leaves no undo step
        src.log.clear();
        CustomWidget.Drag c = v.press(new CustomWidget.Pointer(x1 + 2, 60, 0, 0, 1));
        c.release(x1 + 2, 60);
        expect(c != null && src.log.isEmpty() && verticals(paint(v), ACCENT).isEmpty(), "a click alone: no gesture, no accent left: " + src.log);

        // a drag: begin at the first move, the values, end; the line follows the moves
        src.log.clear();
        CustomWidget.Drag d = v.press(new CustomWidget.Pointer(x1 + 2, 60, 0, 0, 1));
        expect(d != null && src.log.isEmpty(), "a press on a line alone begins nothing yet: " + src.log);
        expect(verticals(paint(v), ACCENT).size() == 1, "the pressed line takes the accent colour");
        d.move(x1 + 2 + 40, 70);
        expect(src.log.get(0).equals("begin " + EqView.SPLIT1), "the first move begins one gesture: " + src.log);
        double got = FREQ.real(src.values.get(EqView.SPLIT1));
        expect(Math.abs(got - EqCurve.frequencyAt((x1 + 40) / W)) < 1e-6 * got, "the split follows the move, not the pointer's point: " + got + " Hz");
        d.move(x1 + 2 + 60, 10);
        d.release(x1 + 2 + 60, 10);
        expect(src.log.get(src.log.size() - 1).equals("end " + EqView.SPLIT1) && src.log.stream().filter(s -> s.startsWith("begin")).count() == 1
               && src.log.stream().filter(s -> s.startsWith("end")).count() == 1, "one end at the release: " + src.log);
        expect(verticals(paint(v), ACCENT).isEmpty(), "released: no accent line");
        expect(Math.abs(src.values.get(EqView.LOW) - GAIN.normalized(3)) < 1e-12, "the gains are untouched");

        // Shift: a tenth of the move
        double before = EqCurve.shareOf(FREQ.real(src.values.get(EqView.SPLIT2))) * W;
        d = v.press(new CustomWidget.Pointer(before, 60, 0, 1, 1));
        d.move(before + 50, 60);
        d.cancel();
        double after = EqCurve.shareOf(FREQ.real(src.values.get(EqView.SPLIT2))) * W;
        expect(Math.abs(after - before - 5) < 1e-6, "Shift-drag moves a tenth as far: " + (after - before) + " px");

        // a double-click on a line: the plug-in's default, as a panel knob's double-click; named in the status bar hint
        src.defaults.put(EqView.SPLIT1, FREQ.normalized(250));
        double lx = EqCurve.shareOf(FREQ.real(src.values.get(EqView.SPLIT1))) * W;
        expect("Set to default".equals(v.hint(new CustomWidget.Pointer(lx, 50, 0, 0, 0), CustomWidget.Gesture.DOUBLE_CLICK)), "the double-click hint: Bitwig's words");
        expect(v.hint(new CustomWidget.Pointer(lx + 30, 50, 0, 0, 0), CustomWidget.Gesture.DOUBLE_CLICK) == null, "no hint off a line");
        // the sequence a double-click is: press (clicks 1), release, press (clicks 2: Bitwig's second press), release
        src.log.clear();
        CustomWidget.Drag first = v.press(new CustomWidget.Pointer(lx, 50, 0, 0, 1));
        first.release(lx, 50);
        expect(src.log.isEmpty(), "the first click of a double-click changes nothing: " + src.log);
        CustomWidget.Drag second = v.press(new CustomWidget.Pointer(lx, 50, 0, 0, 2));
        expect(second == CustomWidget.TAKEN && src.log.equals(List.of("reset " + EqView.SPLIT1)), "the second press resets the split, once: " + src.log);
        second.release(lx, 50);
        expect(src.log.equals(List.of("reset " + EqView.SPLIT1)), "and its release starts no drag: " + src.log);
        expect(Math.abs(FREQ.real(src.values.get(EqView.SPLIT1)) - 250) < 1e-6, "Split 1 at its default, 250 Hz");
        expect("250 Hz".equals(v.valueText(EqView.SPLIT1)), "and the status bar says so: " + v.valueText(EqView.SPLIT1));
        expect(verticals(paint(v), ACCENT).isEmpty(), "no line left in the drag colour");
        src.texts.put(EqView.SPLIT1, "220 Hz");
        expect("220 Hz".equals(v.valueText(EqView.SPLIT1)), "the plug-in's own text first, exact whatever its map: " + v.valueText(EqView.SPLIT1));
        src.texts.clear();

        // the item's background (the host's "background" setting) replaces the display colour; written out or by name
        EqView bgView = new EqView();
        bgView.attach(ModuleContext.offlineView(src, Map.of("background", "#203040")));
        Shape bgFill = paint(bgView).shapes.get(0);
        expect(bgFill.op.equals("fill") && bgFill.color == 0xFF203040, "a background #203040 fills the display: " + Integer.toHexString(bgFill.color));
        EqView bgAlpha = new EqView();
        bgAlpha.attach(ModuleContext.offlineView(src, Map.of("background", "#20304080")));
        expect(paint(bgAlpha).shapes.get(0).color == 0x80203040, "#rrggbbaa: alpha last, as layouts write it");
        expect(paint(v).shapes.get(0).color == 0xFF1C1C1C, "no background: Display Background (offline: its fallback)");
        // and with a background the gestures are the same: hover, a drag, a double-click's reset
        double bx = EqCurve.shareOf(FREQ.real(src.values.get(EqView.SPLIT2))) * W;
        bgView.hover(bx, 60);
        expect(verticals(paint(bgView), HOVER).size() == 1, "with a background: hovering a line lights it");
        bgView.hover(Double.NaN, Double.NaN);
        src.log.clear();
        CustomWidget.Drag bd = bgView.press(new CustomWidget.Pointer(bx, 60, 0, 0, 1));
        expect(src.log.isEmpty(), "with a background: a press alone begins nothing yet");
        bd.move(bx + 10, 60);
        bd.release(bx + 10, 60);
        expect(src.log.equals(List.of("begin " + EqView.SPLIT2, "set " + EqView.SPLIT2, "end " + EqView.SPLIT2)), "with a background: a drag: " + src.log);
        src.defaults.put(EqView.SPLIT2, FREQ.normalized(5000));
        bx = EqCurve.shareOf(FREQ.real(src.values.get(EqView.SPLIT2))) * W;
        src.log.clear();
        bgView.press(new CustomWidget.Pointer(bx, 60, 0, 0, 1)).release(bx, 60);
        expect(bgView.press(new CustomWidget.Pointer(bx, 60, 0, 0, 2)) == CustomWidget.TAKEN && src.log.equals(List.of("reset " + EqView.SPLIT2))
               && Math.abs(FREQ.real(src.values.get(EqView.SPLIT2)) - 5000) < 1e-6, "with a background: a double-click resets: " + src.log);

        // a split with no parameter: no line, and the curve's step at its default place
        src.values.remove(EqView.SPLIT2);
        expect(verticals(paint(v), MARKER).size() == 1, "an unassigned split draws no line");
        expect(v.target(EqCurve.shareOf(EqView.DEFAULT_SPLIT2) * W, 50) == null, "and can't be dragged");

        // a panel's own gain range: the dB axis follows the widest gain end
        for (String g : new String[] { EqView.LOW, EqView.MID, EqView.HIGH }) src.units.put(g, new ViewSource.Units(-12, 12, "linear", "dB"));
        src.values.put(EqView.LOW, 1.0); // +12 dB: the top, 2 units in
        Shape c2 = paint(v).shapes.stream().filter(s -> s.op.equals("stroke") && s.color == CURVE).findFirst().orElse(null);
        expect(c2 != null && Math.abs(c2.points.get(0)[1] - inset) < 0.3, "+-12 dB gains: +12 dB reaches the top inset: " + (c2 == null ? "none" : c2.points.get(0)[1]));

        if (failures > 0) {
            System.out.println("EQ_VIEW_FAIL " + failures);
            System.exit(1);
        }
        System.out.println("EQ_VIEW_OK");
    }

    /** The vertical lines (strokes from top to bottom) in a colour. */
    static List<Shape> verticals(Recorder r, int color) {
        List<Shape> out = new ArrayList<>();
        for (Shape s : r.shapes)
            if (s.op.equals("stroke") && s.color == color && s.points.size() == 2 && s.points.get(0)[0] == s.points.get(1)[0] && s.points.get(1)[1] - s.points.get(0)[1] >= H - 1e-9) out.add(s);
        return out;
    }

    static void expect(boolean ok, String what) {
        if (!ok) { failures++; System.out.println("FAIL " + what); }
    }
}
