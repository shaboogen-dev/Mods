package patchbay.mods.nitro_panel_items;

/**
 * Where each viewed instance draws in the big view: in Lanes, one band per instance from the top (this device first),
 * split evenly with a gap between bands; in Overlay, every instance over the whole plot. Pure: no Bitwig classes.
 */
final class Lanes {
    /** The gap between lanes, in pixels. */
    static final double GAP = 2;

    private Lanes() {
    }

    /**
     * The bands, as {top, height} per instance, for {@code count} instances over a plot from {@code top}, {@code height}
     * high. Overlay (or a single instance): each the whole plot. Lanes: equal bands, GAP apart, none under 1 pixel.
     */
    static double[][] bands(int count, double top, double height, boolean overlay) {
        double[][] out = new double[Math.max(count, 0)][];
        if (count <= 0) return out;
        if (overlay || count == 1) {
            for (int i = 0; i < count; i++) out[i] = new double[]{top, height};
            return out;
        }
        double each = Math.max(1, (height - GAP * (count - 1)) / count);
        for (int i = 0; i < count; i++) out[i] = new double[]{top + i * (each + GAP), each};
        return out;
    }
}
