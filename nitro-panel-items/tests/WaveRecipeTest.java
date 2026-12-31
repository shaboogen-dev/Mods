package patchbay.mods.nitro_panel_items;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Offline test of the waveform recipe (WaveRecipe): each module type's shape at points worked out by hand from how
 * Bitwig's modules behave, the way modules are joined, and what a recipe that can't be read says. No Bitwig needed.
 *
 *   javac -d out src/.../WaveRecipe.java tests/WaveRecipeTest.java
 *   java -cp out patchbay.mods.nitro_panel_items.WaveRecipeTest
 *
 * Prints WAVE_RECIPE_OK, or the failures and exits 1.
 */
public final class WaveRecipeTest {
    static int failures;

    static void ok(boolean c, String what) { if (!c) { failures++; System.out.println("FAIL " + what); } }

    static Map<String, String> map(String... kv) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put(kv[i], kv[i + 1]);
        return m;
    }

    /** One cycle in 1000 points, all settings plain numbers. */
    static double[] draw(String... kv) {
        WaveRecipe r = WaveRecipe.parse(map(kv));
        ok(r.params().isEmpty(), "plain numbers read no parameters: " + r.params());
        return r.draw(new double[0], 1, 1000);
    }

    static double[] shown(String... kv) {
        return WaveRecipe.parse(map(kv)).draw(new double[0], 4000);
    }

    /** How often the picture jumps, its right edge joined to its left. */
    static int edges(String... kv) {
        double[] y = shown(kv);
        int n = 0;
        for (int i = 0; i < y.length; i++) if (Math.abs(y[(i + 1) % y.length] - y[i]) > 0.5) n++;
        return n;
    }

    static void at(double[] y, int i, double want, String what) { ok(Math.abs(y[i] - want) < 0.02, what + " at " + i + ": " + y[i] + ", expected " + want); }

    static void refused(String what, String... kv) {
        try { WaveRecipe.parse(map(kv)); ok(false, what + " is refused"); }
        catch (IllegalArgumentException e) { ok(e.getMessage() != null && !e.getMessage().isBlank(), what + ": says why"); }
    }

    /** One cycle of an oscillator at sixteen even points. */
    static void points(String what, String node, double... want) {
        double[] y = WaveRecipe.parse(map("node.a", node, "out", "a")).draw(new double[0], 1, 16);
        for (int i = 0; i < 16; i++) if (!(Math.abs(y[i] - want[i]) < 2e-4)) { ok(false, what + " at " + i + "/16: " + y[i] + ", not " + want[i]); return; }
        ok(true, what);
    }

    /** A module's output for inputs that stand still. */
    static void value(String what, String node, double want) {
        double y = WaveRecipe.parse(map("node.a", node, "out", "a")).draw(new double[0], 1, 1)[0];
        ok(Math.abs(y - want) < 1e-5, what + ": " + y + ", not " + want);
    }

    /** The window follows an oscillator: a pitch every oscillator shares leaves the picture as it is. */
    static void followed() {
        WaveRecipe f = WaveRecipe.parse(map("node.a", "saw,pitch:P,shape:0.3", "node.b", "pulse,pitch:P,num:3,den:2", "node.c", "sub,octave:-1,note:@n", "node.n", "transpose,semitones:P",
                "node.m", "sum,in1:@a,in2:@b,in3:@c", "out", "m", "follow", "a", "cycles", "2"));
        double[] still = f.draw(new double[] { 0 }, 960);
        for (double p : new double[] { -24, -7.3, 0.01, 5, 12, 31.77 }) {
            double[] y = f.draw(new double[] { p }, 960);
            double most = 0;
            for (int i = 0; i < y.length; i++) most = Math.max(most, Math.abs(y[i] - still[i]));
            ok(most < 1e-6, "followed, all moved " + p + " semitones: the same picture: " + most);
        }
        int[] octaves = { edges("node.a", "pulse,pitch:12", "node.b", "pulse,pitch:0", "node.m", "blend,in1:@a,in2:@b,mix:0", "out", "m", "follow", "a"),
                edges("node.a", "pulse,pitch:12", "node.b", "pulse,pitch:0", "node.m", "blend,in1:@a,in2:@b,mix:1", "out", "m", "follow", "a") };
        ok(octaves[0] == 4 && octaves[1] == 2, "two cycles of the one followed, one of the other an octave below it: " + octaves[0] + ", " + octaves[1] + " steps");
        for (String odd : new String[] { "saw,num:0", "saw,pitch:-400", "saw,hz:-261.6255653", "saw,hz:-9000" }) {
            double[] y = shown("node.a", odd, "out", "a", "follow", "a");
            boolean fine = true;
            for (double v : y) fine &= Double.isFinite(v) && Math.abs(v) <= 1.2;
            ok(fine, "followed " + odd + ": finite, in bounds");
        }
    }

    public static void main(String[] args) {
        double[] y = draw("node.a", "saw,shape:0.5", "out", "a");
        at(y, 250, -0.5, "saw"); at(y, 750, 0.5, "saw");
        y = draw("node.a", "saw,shape:0", "out", "a");
        double top = 0;
        for (double v : y) top = Math.max(top, v);
        ok(Math.abs(top - 1.0887) < 0.001, "saw at Shape 0 peaks at 1.0887: " + top);
        y = draw("node.a", "saw,num:2", "out", "a");
        at(y, 250, 0, "saw 2:1"); at(y, 750, 0, "saw 2:1");
        y = draw("node.a", "saw,sync:12", "out", "a");
        at(y, 250, 0, "saw, an octave of Sync"); at(y, 450, 0.8, "saw, an octave of Sync");
        y = draw("node.a", "pulse,width:0.75", "out", "a");   // low for 75 %, centred
        at(y, 60, 1, "pulse"); at(y, 500, -1, "pulse"); at(y, 940, 1, "pulse"); at(y, 200, -1, "pulse"); at(y, 800, -1, "pulse");

        String[] select = { "node.a", "value,value:0.2", "node.b", "value,value:0.4", "node.c", "value,value:0.8" };
        for (double[] t : new double[][] { { 0, .2 }, { .5, .4 }, { 1, .8 }, { .75, .6 } }) {   // linear: in between, both
            y = draw(select[0], select[1], select[2], select[3], select[4], select[5], "node.m",
                    "merge,count:3,interp:1,wrap:0,normalize:1,select:" + t[0] + ",in1:@a,in2:@b,in3:@c", "out", "m");
            at(y, 10, t[1], "merge at " + t[0]);
        }
        y = draw(select[0], select[1], select[4], select[5], "node.x", "blend,mix:0.25,mode:0,in1:@a,in2:@c", "out", "x");
        at(y, 10, 0.35, "blend");

        WaveRecipe r = WaveRecipe.parse(map("node.a", "saw,from:M3", "out", "a"));
        ok(r.params().contains("M3_TIMBRE") && r.params().contains("M3_WRAP"), "from: the module's own parameters: " + r.params());
        double[] odd = new double[r.params().size()];
        for (double v : new double[] { Double.NaN, Double.POSITIVE_INFINITY, -1e300, 1e300, 0 }) {
            java.util.Arrays.fill(odd, v);
            for (double s : r.draw(odd, 4, 500)) if (!Double.isFinite(s)) { ok(false, "a finite line for settings of " + v); break; }
        }

        // a scope at C3 over two of its cycles: a pulse, its rising and falling edges counted (two a cycle; the jump back to its start too)
        String[][] counts = { { "pulse", "4" }, { "pulse,pitch:12", "8" }, { "pulse,pitch:-12", "2" }, { "pulse,pitch:7", "6" }, { "pulse,num:3,den:2", "6" }, { "pulse,num:3,den:2,pitch:-12", "4" },
                { "pulse,hz:261.6256", "8" }, { "pulse,hz:-261.6256", "0" }, { "pulse,pitch:12,hz:-261.6256", "4" }, { "sub,wave:3,octave:-1", "2" } };
        for (String[] c : counts) ok(edges("node.a", c[0], "out", "a") == Integer.parseInt(c[1]), c[0] + ": " + edges("node.a", c[0], "out", "a") + " edges in two cycles of C3, not " + c[1]);
        ok(edges("node.a", "pulse", "out", "a", "cycles", "1") == 2, "a window of one cycle");
        ok(java.util.Arrays.equals(shown("node.a", "pulse,pitch:7", "out", "a"), shown("node.a", "pulse,pitch:7", "out", "a", "cycles", "repeat", "pitch", "exact", "main", "b")), "settings of earlier dev builds: read, not used");

        // the points Bitwig 6.1.10's own programs put out for these settings (sixteenths of a cycle)
        points("sine", "sine", -1, -.92388, -.7071, -.38269, 0, .38269, .7071, .92388, 1, .92388, .7071, .38269, 0, -.38269, -.7071, -.92388);
        points("sine, one-sided", "sine,bipolar:0", 0, .03806, .14645, .30866, .5, .69134, .85355, .96194, 1, .96194, .85355, .69134, .5, .30866, .14645, .03806);
        points("sine, skewed", "sine,skew:0.2", -1, -.55557, .38269, .98078, .98078, .90399, .77301, .5957, .38269, .14672, -.09801, -.33689, -.55557, -.74095, -.88193, -.97003);
        points("sine, skewed and folded", "sine,skew:0.2,fold:12", 0, -.92388, .7071, .38269, .38269, .77301, .98078, .95694, .7071, .29029, -.19509, -.63439, -.92388, -.99518, -.83147, -.4714);
        points("triangle, skew at its end", "triangle,skew:0", -1, .87688, .75175, .62663, .5015, .37638, .25125, .12613, .001, -.12412, -.24925, -.37437, -.4995, -.62462, -.74975, -.87487);
        points("triangle, folded", "triangle,fold:7.01955", -.5, -.875, -.75, -.375, 0, .375, .75, .875, .5, .875, .75, .375, 0, -.375, -.75, -.875);
        points("triangle, folded twice", "triangle,fold:24", 0, 1, 0, -1, 0, 1, 0, -1, 0, -1, 0, 1, 0, -1, 0, 1);
        points("sub, half-sine, inverted", "sub,wave:1,invert:1", 0, -.38268, -.70711, -.92388, -1, -.92388, -.70711, -.38268, 0, 0, 0, 0, 0, 0, 0, 0);
        points("sub, triangle, one-sided", "sub,wave:2,bipolar:0", 0, .125, .25, .375, .5, .625, .75, .875, 1, .875, .75, .625, .5, .375, .25, .125);
        points("sub, pulse 25%", "sub,wave:4", 1, 1, 1, 1, 1, 1, 1, -1, -1, -1, 1, 1, 1, 1, 1, 1);
        points("sub, sawtooth, inverted, one-sided", "sub,wave:5,invert:1,bipolar:0", 0, .0625, .125, .1875, .25, .3125, .375, .4375, .5, .5625, .625, .6875, .75, .8125, .875, .9375);
        ok(edges("node.a", "pulse", "node.s", "sub,wave:3,octave:-1", "node.b", "mixer,in1:@a,in2:@s,level2:0", "out", "b") == 4, "a Sub an octave down, silent: the pulse's two cycles");
        value("mixer", "mixer,in1:0.01,in2:0.02,in3:0.04,in4:0.08,in5:0.16,in6:0.32", .63);
        value("mixer, one off", "mixer,in1:0.01,in2:0.02,in3:0.04,in4:0.08,in5:0.16,in6:0.32,on1:0", .62);
        value("mixer, two soloed", "mixer,in1:0.01,in2:0.02,in3:0.04,in4:0.08,in5:0.16,in6:0.32,solo2:1,solo3:1", .06);
        value("mixer, the soloed one off", "mixer,in1:0.01,in2:0.02,solo2:1,on2:0", 0);
        value("mixer, level", "mixer,in1:0.1,level1:1.259", .1259);
        value("AM/RM", "ring,in1:0.8,in2:-0.5,depth:0.25", .5);
        value("gain", "gain_db,in1:0.5,gain:6.0206", 1);
        value("bias", "bias,in1:0.5,amount:0.2", .7);
        value("invert", "invert,in1:0.5", -.5);
        value("invert, right only", "invert,in1:0.5,side:2", .5);
        value("select in, below", "select,in1:0.3,in2:0.5,select:0.4999", .3);
        value("select in", "select,in1:0.3,in2:0.5,select:0.5", .5);
        value("rectifier, below 0", "rectifier,in1:-1.5,positive:0.5,negative:-0.5", -.75);
        value("rectifier, above 0", "rectifier,in1:1.3125,positive:0.5,negative:-0.5", .65625);
        value("hard clip", "clip,in1:-0.375,drive:6.0206", -.75);
        value("wavefolder", "folder,in1:-1.5,drive:0", -.5);
        value("wavefolder, driven", "folder,in1:0.9375,drive:12.0412", -.25);

        // an oscillator's pitch input, by the numbers Bitwig 6.1.10's pitch programs put out
        value("octaver", "octaver,in1:0.25,octave:-3", -.05);
        value("octaver, right only", "octaver,in1:0.25,octave:1,side:2", .25);
        value("transpose", "transpose,in1:0.25,semitones:7", .30833333);
        value("ratio", "ratio,in1:0.25,num:3,den:2", .3084963);
        value("semitone quantize", "semitone,in1:0.1042", .1083333);
        value("pitch", "pitch,value:12", .1);
        value("through", "through,in1:0.3", .3);
        value("the note, at C3", "note", 0);
        String[] up = { "node.n", "note", "node.o", "octaver,in1:@n,octave:1", "node.a", "pulse", "node.s", "pulse,note:@o,amount:1", "node.b", "blend,in1:@a,in2:@s,mix:1", "out", "b" };
        ok(edges(up) == 8, "an Octaver up on its pitch: four cycles");
        String[] down = up.clone();
        down[3] = "octaver,in1:@n,octave:-1";
        ok(edges(down) == 2 && java.util.Arrays.equals(shown(down), shown("node.a", "pulse", "node.s", "pulse,pitch:-12", "node.b", "blend,in1:@a,in2:@s,mix:1", "out", "b")), "an Octaver down: as a pitch offset of an octave, one cycle");
        String[] none = up.clone();
        none[7] = "pulse,note:@o,amount:0";
        ok(edges(none) == 4, "with the pitch input's amount at 0 it does nothing");
        none[7] = "pulse,note:@o,amount:-1";
        ok(java.util.Arrays.equals(shown(none), shown(down)), "at -100 % it goes the other way");
        none[7] = "sub,wave:3,octave:-1,note:@o,amount:1";
        ok(edges(none) == 4, "a Sub's octave and its pitch input add up");

        refused("cycles below 0", "node.a", "saw", "out", "a", "cycles", "-1");
        refused("no recipe");
        refused("no out", "node.a", "saw");
        refused("an out that isn't there", "node.a", "saw", "out", "b");
        refused("an unknown module type", "node.a", "wobble", "out", "a");
        refused("an unknown setting", "node.a", "saw,colour:3", "out", "a");
        refused("a module that isn't there", "node.a", "blend,in1:@zz", "out", "a");
        refused("a loop", "node.a", "blend,in1:@b", "node.b", "blend,in1:@a", "out", "a");

        refused("an oscillator to follow that isn't there", "node.a", "saw", "out", "a", "follow", "b");
        refused("a mix to follow", "node.a", "saw", "node.b", "gain,in1:@a", "out", "b", "follow", "b");
        followed();

        System.out.println(failures == 0 ? "WAVE_RECIPE_OK" : failures + " failures");
        if (failures > 0) System.exit(1);
    }
}
