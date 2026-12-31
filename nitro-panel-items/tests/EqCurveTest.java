package patchbay.mods.nitro_panel_items;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Random;

/**
 * Offline test of the 3-band EQ view's curve (EqCurve): flat when the gains are equal; at each split the curve is halfway
 * (in dB) between the two bands, to within 0.01 dB when the splits are 3 octaves or more apart; each step goes from 10 % to
 * 90 % within an octave either side of its split; the axis and the status texts.
 *
 *   javac -d out src/patchbay/mods/nitro_panel_items/EqCurve.java tests/EqCurveTest.java
 *   java -cp out patchbay.mods.nitro_panel_items.EqCurveTest [--vectors <out.json>]
 *
 * With --vectors it also writes 500 random cases and the curve's dB at 8 frequencies each, for Plug-in Panels' builder
 * (builder/test/eq_parity.js checks its port, PPB.EQ3, gives the same numbers). Prints EQ_CURVE_OK, or the failures
 * and exits 1.
 */
public final class EqCurveTest {
    static int failures;

    public static void main(String[] args) throws Exception {
        // flat
        for (double g : new double[] { -12, 0, 7.5 }) for (double f : new double[] { 20, 300, 5000, 20000 })
            near(EqCurve.db(f, g, g, g, 300, 3000), g, 1e-9, "equal gains " + g + " are flat at " + f + " Hz");
        // centred on the splits: halfway in dB
        near(EqCurve.db(300, 3, -9, 5, 300, 3000), -3, 0.01, "Split 1 at 300 Hz: halfway between +3 and -9");
        near(EqCurve.db(3000, 3, -9, 5, 300, 3000), -2, 0.01, "Split 2 at 3 kHz: halfway between -9 and +5");
        near(EqCurve.db(100, 6, -6, 0, 100, 1e6), 0, 1e-9, "a single step is exactly halfway at its split");
        // width: 10 % to 90 % within an octave either side
        double lo = EqCurve.db(500, 0, 10, 10, 1000, 1e9), hi = EqCurve.db(2000, 0, 10, 10, 1000, 1e9);
        near(lo, 1, 0.05, "an octave below the split: 10 % of the step");
        near(hi, 9, 0.05, "an octave above the split: 90 % of the step");
        // the far ends reach the band levels
        near(EqCurve.db(20, 3, -9, 5, 300, 3000), 3, 0.05, "20 Hz: the low band (3.9 octaves below Split 1)");
        near(EqCurve.db(20000, 3, -9, 5, 300, 3000), 5, 0.05, "20 kHz: the high band (2.7 octaves above Split 2)");
        // axis
        near(EqCurve.frequencyAt(0), 20, 1e-9, "the axis starts at 20 Hz");
        near(EqCurve.frequencyAt(1), 20000, 1e-6, "and ends at 20 kHz");
        near(EqCurve.shareOf(EqCurve.frequencyAt(0.37)), 0.37, 1e-12, "share and frequency invert");
        near(EqCurve.span(Double.NaN), 24, 0, "no gain map: +-24 dB");
        near(EqCurve.span(100), 48, 0, "a wide map is kept to +-48 dB");
        near(EqCurve.span(3), 6, 0, "a narrow one to at least +-6 dB");
        same(EqCurve.hertz(300), "300 Hz", "300 Hz as text");
        same(EqCurve.hertz(3200), "3.20 kHz", "3.2 kHz as text");
        same(EqCurve.hertz(45.25), "45.3 Hz", "45.25 Hz as text");
        same(EqCurve.decibels(3), "+3.0 dB", "+3 dB as text");

        if (args.length == 2 && args[0].equals("--vectors")) vectors(Path.of(args[1]));
        if (failures > 0) {
            System.out.println("EQ_CURVE_FAIL " + failures);
            System.exit(1);
        }
        System.out.println("EQ_CURVE_OK");
    }

    static void vectors(Path out) throws Exception {
        Random r = new Random(7);
        double[] fs = { 20, 55, 180, 440, 1000, 2500, 8000, 20000 };
        StringBuilder s = new StringBuilder("[\n");
        for (int i = 0; i < 500; i++) {
            double low = r.nextDouble() * 48 - 24, mid = r.nextDouble() * 48 - 24, high = r.nextDouble() * 48 - 24;
            double s1 = EqCurve.frequencyAt(r.nextDouble()), s2 = EqCurve.frequencyAt(r.nextDouble());
            s.append(String.format(Locale.ROOT, "  {\"low\": %.17g, \"mid\": %.17g, \"high\": %.17g, \"s1\": %.17g, \"s2\": %.17g, \"db\": [", low, mid, high, s1, s2));
            for (int k = 0; k < fs.length; k++) s.append(k == 0 ? "" : ", ").append(String.format(Locale.ROOT, "[%s, %.17g]", fs[k], EqCurve.db(fs[k], low, mid, high, s1, s2)));
            s.append("]}").append(i < 499 ? ",\n" : "\n");
        }
        Files.writeString(out, s.append("]\n").toString());
    }

    static void near(double got, double want, double tol, String what) {
        if (!(Math.abs(got - want) <= tol)) { failures++; System.out.println("FAIL " + what + ": " + got + " (want " + want + ")"); }
    }

    static void same(String got, String want, String what) {
        if (!want.equals(got)) { failures++; System.out.println("FAIL " + what + ": " + got + " (want " + want + ")"); }
    }
}
