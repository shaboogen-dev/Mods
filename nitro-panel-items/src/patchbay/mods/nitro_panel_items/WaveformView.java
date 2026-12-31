package patchbay.mods.nitro_panel_items;

import bml.nitro.PanelItem;
import bml.nitro.widget.Canvas;
import bml.nitro.widget.CustomWidget;
import bml.nitro.widget.ModuleContext;
import bml.nitro.widget.WidgetItem;

import java.io.File;
import java.util.Arrays;
import java.util.Objects;

/**
 * The {@code waveform} item: an oscillator's waveform worked out from its settings ({@link WaveRecipe}), so it shows with
 * nothing playing: one line on a dark display (or another background, or none), two cycles of C3 unless the settings say otherwise. It fills the item, whatever its size.
 * Behind it: a line at zero, a grid laid out as Bitwig's own oscillator displays', or nothing.
 *
 * <p>Bitwig draws a panel's widgets again on every display frame. Each time, the view reads the recipe's parameters
 * (their values with modulation, as a knob's ring shows it); it works the line out again only when one of them or the
 * size has changed, and otherwise strokes the line it has. A wavetable's file is read when the module has another one,
 * not at each drawing.
 */
public final class WaveformView extends CustomWidget {
    static final String C_BACK = "Display Background", C_STROKE = "Display Stroke", C_ZERO = "Grey 5", C_CURVE = "Automation Color", C_PANEL = "Dark Panel Sub-frame Fill";
    /** What the display's half-height stands for: a little over full scale. A louder line is drawn smaller, to fit. */
    static final double TOP = 1.15;
    /** Points worked out per pixel across, so a narrow pulse isn't missed, and the most in all. */
    static final int PER_PIXEL = 4, POINTS_MAX = 8192;
    /** How close the grid's lines may stand, in layout units (a panel cell is 4): as in Bitwig's Sawtooth and Pulse (3), less what rounding to pixels takes. */
    static final double GRID_CLOSE = 2.5;

    /** The kind's factory. A recipe that can't be read is logged, and the place keeps the file's empty group. */
    public static final class Factory extends WidgetItem {
        @Override
        protected CustomWidget widget(PanelItem.Place place) {
            try {
                return new WaveformView(WaveRecipe.parse(place.settings()), place.settings().get("color"), place.settings().get("back"), place.settings().get("lines"));
            } catch (IllegalArgumentException e) {
                Items.note("waveform: not drawn: " + e.getMessage());
                return null;
            }
        }
    }

    private final WaveRecipe recipe;
    private final String colour;                    // the line's: "module", a palette name, "#rrggbb", or null: the theme's curve colour
    private final String back;                      // the background's: the same, "none": nothing but the line, or null: the theme's display
    private final String lines;                     // behind the line: "grid", "centre" (at zero), "off", or null: centre, unless there is no background
    private final String[] names;
    private final double[] values, last, set, live; // the values drawn, those of the line it has, the settings as set and with modulation
    private final boolean[] still;                  // the modulated value hasn't followed the setting (see read)
    private final String[] tables;                  // the wavetable components the recipe reads
    private final File[] files;                     // the file each plays now, as last seen
    private final WaveTable[] read;                 // its frames, or null
    private final boolean[][] switches;             // each one's switches (SWITCHES)
    private static final String[] SWITCHES = { "disable_index_interpolation", "remove_dc", "remove_f0" };
    private double lastWidth = -1, lastHeight = -1;
    private double[] xs = new double[0], ys = xs;   // the line, in pixels
    private int points;
    private boolean usable;
    int worked;                                     // how often the line was worked out (tests)

    WaveformView(WaveRecipe recipe, String colour, String back, String lines) {
        this.recipe = recipe;
        this.lines = lines != null ? lines : "none".equals(back) ? "off" : "centre";
        this.colour = colour;
        this.back = back;
        names = recipe.params().toArray(String[]::new);
        values = new double[names.length];
        last = new double[names.length];
        set = new double[names.length];
        live = new double[names.length];
        still = new boolean[names.length];
        tables = recipe.tables().toArray(String[]::new);
        files = new File[tables.length];
        read = new WaveTable[tables.length];
        switches = new boolean[tables.length][SWITCHES.length];
    }

    @Override
    public void attach(ModuleContext ctx) {
        super.attach(ctx);
        StringBuilder missing = new StringBuilder();
        for (String n : names) if (!ctx.has(n)) missing.append(missing.isEmpty() ? "" : ", ").append(n);
        usable = missing.isEmpty();
        if (!usable) {
            Items.note("waveform: not drawn: the file has no parameter " + missing);
            return;
        }
        ctx.watch(names);
    }

    /** Only a picture: a press on it is the panel's. */
    @Override public boolean takes(Pointer p) { return false; }

    @Override
    public void paint(Canvas g) {
        double w = g.width(), h = g.height();
        int under = ctx.interfaceColor(C_PANEL, 0xFF434343);   // what the lines stand on: without a background, the module's panel
        if (!"none".equals(back)) {   // without one, the panel shows through, with no edge either
            int fill = under = pick(back, ctx.interfaceColor(C_BACK, 0xFF1C1C1C));
            g.fillRect(0, 0, w, h, fill);
            g.begin().rect(0.5, 0.5, w - 1, h - 1).color(ctx.interfaceColor(C_STROKE, 0x3C000000)).lineWidth(1).stroke();
        }
        if (lines.equals("centre")) {
            double zero = Math.round(h / 2) + 0.5;
            g.line(0, zero, w, zero, 1, back == null ? ctx.interfaceColor(C_ZERO, 0xFF494949) : light(under) ? 0x40000000 : 0x40FFFFFF);
        } else if (lines.equals("grid")) grid(g, w, h, under);
        if (!usable || w < 2 || h < 2) return;
        for (int i = 0; i < names.length; i++) values[i] = read(i);
        boolean other = tables();
        if (other || w != lastWidth || h != lastHeight || !Arrays.equals(values, last)) {
            work(w, h);
            System.arraycopy(values, 0, last, 0, values.length);
            lastWidth = w;
            lastHeight = h;
        }
        if (points < 2) return;
        g.begin().moveTo(xs[0], ys[0]);
        for (int i = 1; i < points; i++) g.lineTo(xs[i], ys[i]);
        g.color(pick(colour, ctx.interfaceColor(C_CURVE, 0xFFC8C8C8))).lineWidth(Math.max(1, g.unit() / 4)).stroke();
    }

    /**
     * The grid of Bitwig's own oscillator displays, over the whole box: a line at every quarter of a cycle and eight rows,
     * the ones at whole cycles and at zero stronger, and a frame on the box's edge. The waveform is where it is without
     * the grid, so full scale is a little inside the frame. Lines that would stand closer than Bitwig's do are left out.
     * Two strokes, whatever the number of lines.
     */
    private void grid(Canvas g, double w, double h, int under) {
        double close = GRID_CLOSE * g.unit() / 4, cycles = recipe.cycles(), column = 0.25;
        if (w < 4 || h < 4) return;
        int rows = 8;
        while (w * column / cycles < close) column *= 2;
        while (rows > 2 && h / rows < close) rows /= 2;
        double every = column < 1 ? 1 : 4 * column;   // whole cycles; with columns of whole cycles, every fourth
        for (int strong = 0; strong < 2; strong++) {
            g.begin();
            for (int i = 1; i * column < cycles - 1e-9; i++)
                if (Math.abs(Math.IEEEremainder(i * column, every)) < 1e-9 == (strong == 1)) upright(g, Math.min(w - 0.5, Math.round(w * i * column / cycles) + 0.5), h);
            for (int i = 1; i < rows; i++) if ((2 * i == rows) == (strong == 1)) level(g, Math.round(h * i / rows) + 0.5, w);   // zero: where the centre line is
            if (strong == 1) {
                upright(g, 0.5, h);
                upright(g, w - 0.5, h);
                level(g, 0.5, w);
                level(g, h - 0.5, w);
            }
            // on the theme's display Bitwig's own grey; elsewhere as far from the background as that is from the display
            g.color(back == null ? strong == 1 ? 0x66808080 : 0x26808080 : (strong == 1 ? 0x38000000 : 0x15000000) | (light(under) ? 0 : 0xFFFFFF)).lineWidth(1).stroke();
        }
    }

    private static void upright(Canvas g, double x, double h) {
        g.moveTo(x, 0).lineTo(x, h);
    }

    private static void level(Canvas g, double y, double w) {
        g.moveTo(0, y).lineTo(w, y);
    }

    /** Looks which tables the module plays and how their switches are set; whether one is another than at the last drawing. */
    private boolean tables() {
        boolean other = false;
        for (int i = 0; i < tables.length; i++) {
            File f = ctx.currentWavetable(tables[i]);
            if (!Objects.equals(f, files[i])) {
                files[i] = f;
                read[i] = null;
                other = true;
                if (f != null) try {
                    read[i] = WaveTable.read(f);
                } catch (java.io.IOException | RuntimeException e) {
                    Items.note("waveform: the wavetable " + f.getName() + " isn't drawn: " + e.getMessage());
                }
            }
            for (int k = 0; k < SWITCHES.length; k++) {
                boolean on = ctx.wavetableSwitch(tables[i], SWITCHES[k], false);
                other |= on != switches[i][k];
                switches[i][k] = on;
            }
        }
        return other;
    }

    /** The tables as the recipe reads them. One the module hasn't is silent, or a sine where the settings say so ({@code standin=sine}: the editor's picture). */
    private WaveRecipe.Table[] lookups() {
        WaveRecipe.Table[] out = new WaveRecipe.Table[tables.length];
        for (int i = 0; i < out.length; i++) {
            WaveTable t = read[i];
            boolean[] s = switches[i];
            if (t != null) out[i] = (phase, position) -> t.at(phase, position, s[0], s[1], s[2]);
            else if ("sine".equals(ctx.config("standin", ""))) out[i] = (phase, position) -> Math.sin(2 * Math.PI * phase);
        }
        return out;
    }

    /** A chosen colour, read at each drawing so it follows the theme and the module's own colour; {@code theme} without one. */
    private int pick(String name, int theme) {
        if (name == null) return theme;
        if (name.equals("module")) return ctx.moduleColor(theme);
        if (name.matches("#[0-9a-fA-F]{6}")) return 0xFF000000 | Integer.parseInt(name.substring(1), 16);
        return ctx.themeColor(name, theme);
    }

    /** Whether a background is light, so the line at zero is a darker shade of it. */
    private static boolean light(int c) {
        return 0.299 * (c >> 16 & 255) + 0.587 * (c >> 8 & 255) + 0.114 * (c & 255) > 110;
    }

    /**
     * A setting's value with modulation. Bitwig's audio engine keeps the modulated value up to date, so without it (engine
     * off, device deactivated) the modulated value stays where it was when the knob moves: then the setting itself, until
     * the modulated value moves again.
     */
    private double read(int i) {
        double s = ctx.number(names[i], Double.NaN), m = ctx.modulated(names[i], s);
        if (m != live[i]) still[i] = false;
        else if (s != set[i]) still[i] = true;
        set[i] = s;
        live[i] = m;
        return still[i] ? s : m;
    }

    /** The line for the values now. Points a straight stretch doesn't need are left out, so a pulse is a handful. */
    private void work(double w, double h) {
        worked++;
        int n = (int) Math.min(POINTS_MAX, Math.ceil(w * PER_PIXEL));
        double[] y = recipe.draw(values, lookups(), n);
        if (xs.length < n) {
            xs = new double[n];
            ys = new double[n];
        }
        double half = h / 2, peak = 0;
        for (double v : y) peak = Math.max(peak, Math.abs(v));
        // what the half-height stands for; oscillators added up can be louder than one: the whole line shows, smaller
        double top = Math.max(TOP, peak * TOP);
        for (int i = 0; i < n; i++) y[i] = half - y[i] / top * half;
        int p = 0, i = 0;
        double step = w / n;
        while (i < n) {
            xs[p] = i * step;
            ys[p++] = y[i];
            int end = i + 1;   // the furthest point whose line from here passes every point between within a tenth of a pixel
            double low = Double.NEGATIVE_INFINITY, high = Double.POSITIVE_INFINITY;
            for (int j = i + 1; j < n; j++) {
                double slope = (y[j] - y[i]) / (j - i);
                if (slope < low || slope > high) break;
                end = j;
                low = Math.max(low, (y[j] - y[i] - 0.1) / (j - i));
                high = Math.min(high, (y[j] - y[i] + 0.1) / (j - i));
            }
            i = end;
        }
        points = p;
    }
}
