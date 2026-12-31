package fixture;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import bml.nitro.widget.CustomWidget;
import bml.nitro.widget.ModuleContext;

/**
 * Offline check of the test button (no Bitwig launch), through Nitro Devices' public offline API only: a click writes
 * pattern A into a 128-float ROLL (Pitches+'s size), the next pattern B; the oversize button writes nothing on a single
 * click and all 8208 values of BIG on a double-click. Prints ROLL_PATTERN_OK, or the failures and exits 1.
 */
public final class RollPatternCheck {
    static int n, bad;

    static void ok(boolean c, String what) { n++; if (!c) { bad++; System.out.println("FAIL " + what); } }

    static ModuleContext context(float[] roll, List<String> log) {
        return ModuleContext.offline(new ModuleContext.Offline() {
            public Map<String, Object> values() { return new HashMap<>(); }
            public double[] range(String name) { return null; }
            public float[] observer(int index) { return null; }
            public int observerVoices(int index) { return 0; }
            public int accent() { return 0; }
            public float[] array(String name) { return "ROLL".equals(name) ? roll : null; }
        }, Map.of(), log::add);
    }

    public static void main(String[] a) {
        float[] roll = new float[128];
        List<String> log = new ArrayList<>();
        RollPattern w = new RollPattern();
        w.attach(context(roll, log));
        CustomWidget.Pointer click = new CustomWidget.Pointer(5, 5, 0, 0, 1);
        double st = RollPattern.SEMITONE;

        w.press(click);
        ok(roll[64] == 1f && roll[65] == 0.5f && roll[66] == 1f, "pattern A: two-step notes (states 1, 0.5, 1)");
        ok(near(roll[0], 0) && near(roll[2], 4 * st) && near(roll[4], 7 * st) && near(roll[6], 12 * st), "pattern A rises C E G C");
        w.press(click);
        ok(roll[64] == 1f && roll[65] == 1f && near(roll[0], 12 * st) && near(roll[1], 7 * st) && near(roll[3], 0), "the next click writes pattern B");
        ok(log.isEmpty(), "nothing logged: " + log);

        // the oversize button (offline only: nothing reaches an engine here): a single click does nothing, a double-click
        // writes all 8208 values in one edit
        float[] big = new float[8208];
        List<String> log2 = new ArrayList<>();
        OversizeButton o = new OversizeButton();
        o.attach(ModuleContext.offline(new ModuleContext.Offline() {
            public Map<String, Object> values() { return new HashMap<>(); }
            public double[] range(String name) { return null; }
            public float[] observer(int index) { return null; }
            public int observerVoices(int index) { return 0; }
            public int accent() { return 0; }
            public float[] array(String name) { return "BIG".equals(name) ? big : null; }
        }, Map.of(), log2::add));
        o.press(click);
        ok(big[0] == 0f && big[8207] == 0f, "oversize button: a single click writes nothing");
        o.press(new CustomWidget.Pointer(5, 5, 0, 0, 2));
        boolean all = true;
        for (float f : big) all &= f == 0.5f;
        ok(all && log2.size() == 1, "oversize button: a double-click writes all 8208 values in one edit: " + log2);

        // the browse and colours widget: offline the browser is refused and the roll untouched; an audition is one open edit
        float[] roll2 = new float[128];
        ModuleContext c3 = context(roll2, new ArrayList<>());
        BrowseColours bc = new BrowseColours();
        bc.attach(c3);
        bc.paint(bml.nitro.widget.Canvas.on(new bml.nitro.widget.Canvas.Surface() {
            public void save() { } public void restore() { } public void newPath() { } public void moveTo(double x, double y) { }
            public void lineTo(double x, double y) { } public void rect(double x, double y, double w, double h) { }
            public void circle(double x, double y, double r) { } public void color(int argb) { }
            public void gradient(double x0, double y0, double x1, double y1, double[] o, int[] c) { }
            public void lineWidth(double w) { } public void fill() { } public void stroke() { }
            public void text(double x, double y, String s, int argb) { } public double textWidth(String s) { return 0; }
            public double[] textBox(String s) { return new double[4]; }
        }, 200, 20, 4));
        ok(c3.themeColor("no-such-colour", BrowseColours.FALLBACK) == BrowseColours.FALLBACK, "an unknown colour name gives the fallback");
        bc.press(new CustomWidget.Pointer(150, 5, 0, 0, 1));
        ok(roll2[64] == 0f, "browse offline: refused, the roll untouched");
        bml.nitro.widget.DataArray r2 = c3.array("ROLL");
        r2.begin(); BrowseColours.audition(r2, new java.io.File("a.wav")); BrowseColours.audition(r2, new java.io.File("b.wav")); r2.cancel();
        ok(roll2[64] == 0f && roll2[0] == 0f, "two auditions then cancel: the roll as it was");
        r2.begin(); BrowseColours.audition(r2, new java.io.File("b.wav")); r2.commit();
        ok(roll2[64] == 1f, "an audition then commit: the pattern stays");

        System.out.println(bad == 0 ? "ROLL_PATTERN_OK " + n + " checks" : "ROLL_PATTERN_FAIL " + bad + " of " + n);
        System.exit(bad == 0 ? 0 : 1);
    }

    static boolean near(float a, double b) { return Math.abs(a - b) < 1e-6; }
}
