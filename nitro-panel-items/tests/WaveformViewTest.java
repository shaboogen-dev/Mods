package patchbay.mods.nitro_panel_items;

import bml.nitro.widget.Canvas;
import bml.nitro.widget.ModuleContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Offline test of the waveform view (WaveformView) on an offline ModuleContext and a recording canvas: the line spans the
 * display and stays in it, it is worked out again only when a setting or the size changes, and a file without one of the
 * recipe's parameters gives an empty display.
 *
 *   javac -cp <this mod's helper.jar>;<Nitro Devices helper.jar> -d out tests/WaveformViewTest.java
 *   java -cp out;<this mod's helper.jar>;<Nitro Devices helper.jar>;<bitwig.jar>;<libs.jar>;<bml-api.jar> patchbay.mods.nitro_panel_items.WaveformViewTest
 *
 * Prints WAVEFORM_VIEW_OK, or the failures and exits 1.
 */
public final class WaveformViewTest {
    static int failures;

    static void ok(boolean c, String what) { if (!c) { failures++; System.out.println("FAIL " + what); } }

    static class Module implements ModuleContext.Offline {
        final Map<String, Object> values = new HashMap<>();
        @Override public Map<String, Object> values() { return values; }
        @Override public double[] range(String name) { return null; }
        @Override public float[] observer(int index) { return null; }
        @Override public int observerVoices(int index) { return 0; }
        @Override public int accent() { return 0; }
    }

    static final class Recorder implements Canvas.Surface {
        final List<List<double[]>> strokes = new ArrayList<>();
        List<double[]> path = new ArrayList<>();
        final List<Integer> fills = new ArrayList<>();   // the colours filled
        int now;
        @Override public void save() { }
        @Override public void restore() { }
        @Override public void newPath() { path = new ArrayList<>(); }
        @Override public void moveTo(double x, double y) { path.add(new double[] { x, y }); }
        @Override public void lineTo(double x, double y) { path.add(new double[] { x, y }); }
        @Override public void rect(double x, double y, double w, double h) { }
        @Override public void circle(double x, double y, double r) { }
        @Override public void color(int argb) { now = argb; }
        @Override public void gradient(double x0, double y0, double x1, double y1, double[] o, int[] c) { }
        @Override public void lineWidth(double w) { }
        @Override public void fill() { fills.add(now); }
        @Override public void stroke() { strokes.add(path); }
        @Override public void text(double x, double y, String s, int argb) { }
        @Override public double textWidth(String s) { return Double.NaN; }
    }

    /** The longest line of a paint: the waveform, or the two points of the zero line. */
    static List<double[]> line(WaveformView v, double w, double h) {
        Recorder r = new Recorder();
        v.paint(Canvas.on(r, w, h, 6));
        List<double[]> best = List.of();
        for (List<double[]> s : r.strokes) if (s.size() > best.size()) best = s;
        return best;
    }

    static WaveformView view(Module m, String settings) {
        Map<String, String> s = new HashMap<>(Map.of("node.a", settings, "out", "a", "cycles", "2.5"));
        WaveformView v = new WaveformView(WaveRecipe.parse(s), s.get("color"), s.get("back"), s.get("lines"));
        v.attach(ModuleContext.offline(m, s));
        return v;
    }

    public static void main(String[] args) {
        Module m = new Module();
        m.values.put("SHAPE", 0.5);
        WaveformView v = view(m, "saw,shape:SHAPE");
        List<double[]> l = line(v, 300, 90);
        ok(l.size() > 4 && l.size() < 40, "a straight saw is a handful of points: " + l.size());
        ok(l.get(0)[0] == 0 && l.get(l.size() - 1)[0] > 299, "the line spans the display");
        ok(l.stream().allMatch(p -> p[1] >= 0 && p[1] <= 90), "the line stays in the display");
        line(v, 300, 90);
        ok(v.worked == 1, "painted again unchanged: worked out once: " + v.worked);
        m.values.put("SHAPE", 0.0);
        line(v, 300, 90);
        line(v, 300, 90);
        ok(v.worked == 2, "a setting changed: once more: " + v.worked);
        line(v, 400, 90);
        ok(v.worked == 3, "the size changed: once more: " + v.worked);
        for (double[] size : new double[][] { { 4, 2 }, { 24, 24 }, { 60, 400 }, { 310, 55 }, { 2400, 900 } }) {   // any size: it fills it
            double w = size[0], h = size[1];
            List<double[]> at = line(view(m, "pulse,width:0.4"), w, h);
            ok(at.size() >= 4 && at.get(0)[0] == 0 && at.get(at.size() - 1)[0] >= w - 1
               && at.stream().allMatch(p -> p[0] <= w && p[1] >= 0 && p[1] <= h), "fills " + w + " x " + h + " and stays in it");
        }
        for (String back : new String[] { null, "none", "#3366cc" }) {
            Map<String, String> s = new HashMap<>(Map.of("node.a", "saw", "out", "a"));
            if (back != null) s.put("back", back);
            v = new WaveformView(WaveRecipe.parse(s), null, back, null);
            v.attach(ModuleContext.offline(m, s));
            Recorder r = new Recorder();
            v.paint(Canvas.on(r, 100, 40, 6));
            boolean none = "none".equals(back);
            ok(r.strokes.size() == (none ? 1 : 3), "background " + back + ": " + (none ? "nothing but the line" : "an edge, the line at zero and the line") + ": " + r.strokes.size());
            ok(none ? r.fills.isEmpty() : r.fills.size() == 1 && (back == null || r.fills.get(0) == 0xFF3366CC), "background " + back + " is filled with " + r.fills);
        }
        Map<String, String> loud = Map.of("node.p", "pulse", "node.a", "gain,in1:@p,gain:5", "out", "a");
        v = new WaveformView(WaveRecipe.parse(loud), null, null, null);
        v.attach(ModuleContext.offline(m, loud));
        l = line(v, 100, 100);
        ok(l.size() >= 4 && l.stream().allMatch(p -> Math.abs(Math.abs(p[1] - 50) - 50 / WaveformView.TOP) < 0.01), "a signal five times full scale shows whole, where full scale does: " + l.get(0)[1]);
        for (String back : new String[] { null, "none", "#3366cc", "#ffffff" }) for (double[] size : new double[][] { { 44, 36 }, { 240, 56 }, { 16, 16 }, { 1200, 300 }, { 3, 3 } }) {
            Map<String, String> s = new HashMap<>(Map.of("node.a", "saw", "out", "a", "lines", "grid", "cycles", "1"));
            if (back != null) s.put("back", back);
            v = new WaveformView(WaveRecipe.parse(s), null, back, "grid");
            v.attach(ModuleContext.offline(m, s));
            Recorder r = new Recorder();
            v.paint(Canvas.on(r, size[0], size[1], 4));
            String at = "grid, background " + back + ", " + size[0] + " x " + size[1];
            ok(r.strokes.stream().flatMap(List::stream).allMatch(p -> p[0] >= 0 && p[0] <= size[0] && p[1] >= 0 && p[1] <= size[1]), at + ": stays in the display");
            int first = "none".equals(back) ? 0 : 1;
            if (size[0] == 44) ok(r.strokes.size() == first + 3 && r.strokes.get(first).size() == 2 * (3 + 6) && r.strokes.get(first + 1).size() == 2 * (2 + 3), at + ": Bitwig's lines: 5 across, 9 up, the frame and zero strong");
            if (size[0] >= 4) for (double edge : new double[] { 0.5, size[0] - 0.5 }) ok(r.strokes.get(first + 1).stream().filter(p -> p[0] == edge).count() == 2, at + ": the frame is on the box's edge, " + edge);
            for (String other : new String[] { "centre", "off" }) {   // the waveform itself: the last stroke
                WaveformView o = new WaveformView(WaveRecipe.parse(s), null, back, other);
                o.attach(ModuleContext.offline(m, s));
                Recorder q = new Recorder();
                o.paint(Canvas.on(q, size[0], size[1], 4));
                ok(java.util.Arrays.deepEquals(q.strokes.get(q.strokes.size() - 1).toArray(), r.strokes.get(r.strokes.size() - 1).toArray()), at + ": the waveform is where it is with " + other);
            }
            if (size[0] == 16) ok(r.strokes.get(first).size() < 2 * 9, at + ": fewer lines in a small one: " + r.strokes.get(first).size() / 2);
        }
        for (String lines : new String[] { "off", "centre" }) for (String back : new String[] { "#3366cc", "none" }) {
            Map<String, String> s = Map.of("node.a", "saw", "out", "a");
            v = new WaveformView(WaveRecipe.parse(s), null, back, lines);
            v.attach(ModuleContext.offline(m, s));
            Recorder r = new Recorder();
            v.paint(Canvas.on(r, 100, 40, 4));
            ok(r.strokes.size() == 1 + (lines.equals("centre") ? 1 : 0) + (back.equals("none") ? 0 : 1), "lines " + lines + " on " + back + ": " + r.strokes.size());
        }
        java.io.File[] plays = { null };
        boolean[] asked = { false };
        Map<String, String> table = new HashMap<>(Map.of("node.a", "wavetable,table:M1_WAVETABLE,index:SHAPE", "out", "a", "cycles", "1"));
        Module w = new Module() {
            @Override public java.io.File currentWavetable(String c) { asked[0] |= !c.equals("M1_WAVETABLE"); return plays[0]; }
        };
        w.values.put("SHAPE", 0.0);
        v = new WaveformView(WaveRecipe.parse(table), null, null, null);
        v.attach(ModuleContext.offline(w, table));
        ok(line(v, 200, 80).stream().allMatch(p -> Math.abs(p[1] - 40) < 1) && !asked[0], "no table: a flat line");
        try {
            java.io.File f = java.io.File.createTempFile("waveform-view", ".wt");
            f.deleteOnExit();
            java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(12 + 2 * 64 * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            b.put("vawt".getBytes()).putInt(64).putShort((short) 2).putShort((short) 12);
            for (int k = 0; k < 2; k++) for (int i = 0; i < 64; i++) b.putShort((short) (k == 0 == i < 32 ? 32767 : -32767));
            java.nio.file.Files.write(f.toPath(), b.array());
            plays[0] = f;
            ok(line(v, 200, 80).get(0)[1] < 10 && v.worked == 2, "a table loaded: drawn at the next paint");
            line(v, 200, 80);
            ok(v.worked == 2, "and not read or worked out again: " + v.worked);
            w.values.put("SHAPE", 1.0);
            ok(line(v, 200, 80).get(0)[1] > 70, "Index moves through it");
            java.io.File bad = java.io.File.createTempFile("waveform-view", ".wt");
            bad.deleteOnExit();
            plays[0] = bad;
            ok(line(v, 200, 80).stream().allMatch(p -> Math.abs(p[1] - 40) < 1), "one that can't be read: a flat line");
        } catch (java.io.IOException e) {
            ok(false, "a file for the test: " + e);
        }
        table.put("standin", "sine");
        plays[0] = null;
        v = new WaveformView(WaveRecipe.parse(table), null, null, null);
        v.attach(ModuleContext.offline(w, table));
        ok(line(v, 200, 80).size() > 10, "the editor's picture without the table: a sine");
        ok(line(view(m, "saw,shape:GONE"), 300, 90).size() <= 2, "a parameter the file hasn't: no waveform");
        System.out.println(failures == 0 ? "WAVEFORM_VIEW_OK" : failures + " failures");
        if (failures > 0) System.exit(1);
    }
}
