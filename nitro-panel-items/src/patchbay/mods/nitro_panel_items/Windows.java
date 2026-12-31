package patchbay.mods.nitro_panel_items;

import java.util.ArrayList;
import java.util.List;

/**
 * The scope item's windows when a choice parameter picks them (the item's {@code window} and {@code windows} settings):
 * one entry per choice, in order, each a length in beats ({@code 0.25}) or in bars of the project's time signature
 * ({@code 2bar}). Pure: no Bitwig classes, so tests can use it.
 */
final class Windows {
    private final double[] lengths;
    private final boolean[] bars;

    private Windows(double[] lengths, boolean[] bars) {
        this.lengths = lengths;
        this.bars = bars;
    }

    /** The list a {@code windows} setting gives ("0.25,0.5,1bar"), or null when it is empty or malformed. */
    static Windows parse(String setting) {
        if (setting == null || setting.isBlank()) return null;
        List<Double> l = new ArrayList<>();
        List<Boolean> b = new ArrayList<>();
        for (String part : setting.split(",")) {
            String p = part.trim();
            boolean bar = p.endsWith("bar");
            if (bar) p = p.substring(0, p.length() - 3).trim();
            double v;
            try {
                v = Double.parseDouble(p);
            } catch (NumberFormatException e) {
                return null;
            }
            if (!(v > 0)) return null;
            l.add(v);
            b.add(bar);
        }
        double[] lengths = new double[l.size()];
        boolean[] bars = new boolean[l.size()];
        for (int i = 0; i < lengths.length; i++) {
            lengths[i] = l.get(i);
            bars[i] = b.get(i);
        }
        return new Windows(lengths, bars);
    }

    int size() {
        return lengths.length;
    }

    /** Choice {@code index}'s window in beats, with a bar {@code barBeats} long (the index clamped to the list). */
    double beats(int index, double barBeats) {
        int i = Math.max(0, Math.min(lengths.length - 1, index));
        return bars[i] ? lengths[i] * barBeats : lengths[i];
    }

    /** {@code n} wheel steps from choice {@code now}: positive zooms in (an earlier, shorter entry), clamped to the list. */
    /** Whether choice {@code index} is whole bars (counted from the song's start) rather than a note value (counted from each bar line). */
    boolean isBars(int index) {
        return bars[Math.max(0, Math.min(bars.length - 1, index))];
    }

    /** Choice {@code index}'s length: in beats for a note value, in bars for bars. */
    double length(int index) {
        return lengths[Math.max(0, Math.min(lengths.length - 1, index))];
    }

    int step(int now, int n) {
        return Math.max(0, Math.min(lengths.length - 1, now - n));
    }

    /** A time signature's bar in beats (quarter notes): 4 in 4/4, 3 in 3/4, 3.5 in 7/8; 4 for a signature that makes no sense. */
    static double barBeats(int numerator, int denominator) {
        return numerator > 0 && denominator > 0 ? numerator * 4.0 / denominator : 4;
    }
}
