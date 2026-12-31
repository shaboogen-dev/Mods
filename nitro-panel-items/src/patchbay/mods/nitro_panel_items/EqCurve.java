package patchbay.mods.nitro_panel_items;

/**
 * The 3-band EQ view's curve and axes, with nothing of Bitwig's (Plug-in Panels' builder draws its preview with a 1:1
 * port, PPB.eq3 in its layout.js; tests/EqCurveTest.java checks both give the same numbers).
 *
 * <p>The curve is three flat band levels joined by two smooth steps in log frequency, each centred on its split, in dB:
 * {@code low + (mid - low)·S(log2(f / split1) / W) + (high - mid)·S(log2(f / split2) / W)}, with
 * {@code S(x) = (1 + tanh x) / 2}. At a split S is 1/2, so the curve passes the split's line halfway (in dB) between
 * the two bands. {@link #WIDTH} 0.91: each step goes from 10 % to 90 % within an octave either side of its split
 * (tanh(1 / 0.91) = 0.8), about two octaves in all, the look of a 24 dB/oct crossover.
 */
final class EqCurve {
    private EqCurve() {
    }

    /** The steps' width, in octaves per unit of tanh's argument. */
    static final double WIDTH = 0.91;
    /** The frequency axis: 20 Hz to 20 kHz, log. */
    static final double F_MIN = 20, F_MAX = 20000;
    /** The dB axis: plus and minus the gains' widest end, kept between these. */
    static final double SPAN_MIN = 6, SPAN_MAX = 48, SPAN_DEFAULT = 24;

    private static final double LN2 = Math.log(2);

    static double step(double x) {
        return (1 + Math.tanh(x)) / 2;
    }

    /** The curve at frequency {@code f} (Hz), in dB. */
    static double db(double f, double low, double mid, double high, double split1, double split2) {
        return low + (mid - low) * step(Math.log(f / split1) / LN2 / WIDTH) + (high - mid) * step(Math.log(f / split2) / LN2 / WIDTH);
    }

    /** The frequency at a share (0..1) of the axis. */
    static double frequencyAt(double share) {
        return F_MIN * Math.pow(F_MAX / F_MIN, share);
    }

    /** A frequency's share (0..1, not clamped) of the axis. */
    static double shareOf(double f) {
        return Math.log(f / F_MIN) / Math.log(F_MAX / F_MIN);
    }

    /** The dB axis's half-height for gains whose ends reach {@code widest} dB (NaN: not known). */
    static double span(double widest) {
        return Double.isNaN(widest) ? SPAN_DEFAULT : Math.max(SPAN_MIN, Math.min(SPAN_MAX, widest));
    }

    /** A frequency as the status bar shows it: "300 Hz", "3.20 kHz". */
    static String hertz(double f) {
        if (Double.isNaN(f)) return null;
        if (f < 1000) return String.format(java.util.Locale.ROOT, f < 100 ? "%.1f Hz" : "%.0f Hz", f);
        return String.format(java.util.Locale.ROOT, f < 10000 ? "%.2f kHz" : "%.1f kHz", f / 1000);
    }

    /** A gain as the status bar shows it: "+3.0 dB". */
    static String decibels(double db) {
        return Double.isNaN(db) ? null : String.format(java.util.Locale.ROOT, "%+.1f dB", db);
    }
}
