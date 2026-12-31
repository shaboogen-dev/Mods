package patchbay.mods.nitro_panel_items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the {@code waveform} item draws: a small graph of oscillators and the modules that combine them, read from the
 * item's settings, and worked out from the settings' values alone (no audio): what an oscilloscope would show there while
 * C3 is played. Pure: no Bitwig classes.
 *
 * <p>One setting per node, {@code node.<name>=<type>,<key>:<value>,...}, and {@code out=<name>}; {@code cycles} says how
 * long a stretch is drawn. A value is a number, the
 * name of one of the file's parameters, or {@code @<name>}: another node's output. {@code from:<prefix>} names the module
 * a node stands for, as a fused module's parameters are prefixed ({@code from:M3}): the keys left out are then read from
 * that module's own parameters ({@code M3_TIMBRE}).
 *
 * <p>Time is counted in cycles of C3, the note always played: an oscillator without a pitch offset repeats once per unit,
 * one an octave up twice. Every pitch setting counts at its real value, and the time drawn doesn't depend on them, unless
 * {@code follow=<name>} names an oscillator: then it is counted in that one's cycles, so a pitch they share doesn't change
 * the picture, and the others keep their relation to it. Every oscillator starts its cycle at 0, as in a new voice. The shapes are the ones the modules put out, without
 * the rounding of their steps at high pitches; tests/WaveRecipeTest.java holds them to known points. An oscillator's
 * {@code note} is its pitch input: a pitch signal, as the pitch modules (Octaver, Transpose, ...) put it out.
 *
 * <p>A {@code wavetable} names its table too, {@code table:<component>}, the module's wavetable component in the file
 * ({@link #tables}); the view hands the recipe the table it finds there.
 *
 * <p>A new step (a warp of an oscillator's phase) is a new {@link Type}.
 */
final class WaveRecipe {
    /** The most nodes a recipe may have. */
    static final int MAX_NODES = 64;

    /** What a node does: its keys, each with the module's parameter it is read from and the value without one. */
    enum Type {
        VALUE("value", "VALUE", 0) {
            @Override double at(double t, double[] a) { return a[0]; }
        },
        SAW("pitch", "PITCH", 0, "num", "NUMERATOR", 1, "den", "DENOMINATOR", 1, "sync", "WRAP", 0, "bipolar", "BIPOLAR", 1, "shape", "TIMBRE", 0.5, "note", null, 0, "amount", null, 1, "hz", "DETUNE", 0) {
            @Override double at(double t, double[] a) { return saw(phase(t, a), a[5], a[4] >= 0.5); }
        },
        PULSE("pitch", "PITCH", 0, "num", "NUMERATOR", 1, "den", "DENOMINATOR", 1, "sync", "WRAP", 0, "bipolar", "BIPOLAR", 1, "width", "TIMBRE", 0.5, "note", null, 0, "amount", null, 1, "hz", "DETUNE", 0) {
            @Override double at(double t, double[] a) { return pulse(phase(t, a), a[5], a[4] >= 0.5); }
        },
        MERGE("select", null, 0, "count", "COUNT", 2, "interp", "INTERPOLATION", 1, "wrap", "WRAP", 0, "normalize", "NORMALIZE", 1,
                "in1", null, 0, "in2", null, 0, "in3", null, 0, "in4", null, 0, "in5", null, 0, "in6", null, 0, "in7", null, 0, "in8", null, 0) {
            @Override double at(double t, double[] a) { return merge(a); }
        },
        BLEND("in1", null, 0, "in2", null, 0, "mix", "DEPTH", 0.5, "mode", "MODE", 0) {
            @Override double at(double t, double[] a) { return blend(a[0], a[1], a[2], a[3] >= 0.5); }
        },
        SINE("pitch", "PITCH", 0, "num", "NUMERATOR", 1, "den", "DENOMINATOR", 1, "fold", "WRAP", 0, "bipolar", "BIPOLAR", 1, "skew", "TIMBRE", 0.5, "note", null, 0, "amount", null, 1, "hz", "DETUNE", 0) {
            @Override double at(double t, double[] a) { return bipolar(Math.sin(Math.PI / 2 * ramp(t, a)), a[4]); }
        },
        TRIANGLE("pitch", "PITCH", 0, "num", "NUMERATOR", 1, "den", "DENOMINATOR", 1, "fold", "WRAP", 0, "bipolar", "BIPOLAR", 1, "skew", "TIMBRE", 0.5, "note", null, 0, "amount", null, 1, "hz", "DETUNE", 0) {
            @Override double at(double t, double[] a) { return bipolar(fold(ramp(t, a)), a[4]); }
        },
        /** Its octave is its pitch ({@link #keys}): it has no pitch offset or ratio of its own. */
        SUB("pitch", null, 0, "num", null, 1, "den", null, 1, "octave", "OCTAVE", 0, "bipolar", "BIPOLAR", 1, "wave", "WAVEFORM", 0, "invert", "INVERT", 0, "note", null, 0, "amount", null, 1, "hz", null, 0) {
            @Override double at(double t, double[] a) {
                double y = sub(turn(t, a), (int) Math.rint(a[5]));
                return bipolar(a[6] >= 0.5 ? -y : y, a[4]);
            }
        },
        /** Wavetable: its table at Index, moved by the signal {@code select} times {@code mod}. Worked out in {@link #draw}, with the table. */
        WAVETABLE("pitch", "PITCH", 0, "num", "NUMERATOR", 1, "den", "DENOMINATOR", 1, "index", "TABLE_INDEX", 0, "select", null, 0, "mod", "TABLE_MOD", 0, "note", null, 0, "amount", null, 1, "hz", "DETUNE", 0) {
            @Override double at(double t, double[] a) { return 0; }
        },
        MIXER("in1", null, 0, "in2", null, 0, "in3", null, 0, "in4", null, 0, "in5", null, 0, "in6", null, 0,
                "level1", "LEVEL_1", 1, "level2", "LEVEL_2", 1, "level3", "LEVEL_3", 1, "level4", "LEVEL_4", 1, "level5", "LEVEL_5", 1, "level6", "LEVEL_6", 1,
                "on1", "ENABLE_1", 1, "on2", "ENABLE_2", 1, "on3", "ENABLE_3", 1, "on4", "ENABLE_4", 1, "on5", "ENABLE_5", 1, "on6", "ENABLE_6", 1,
                "solo1", "SOLO_1", 0, "solo2", "SOLO_2", 0, "solo3", "SOLO_3", 0, "solo4", "SOLO_4", 0, "solo5", "SOLO_5", 0, "solo6", "SOLO_6", 0) {
            @Override double at(double t, double[] a) { return mixer(a); }
        },
        GAIN_DB("in1", null, 0, "gain", "GAIN", 0) {
            @Override double at(double t, double[] a) { return a[0] * Math.pow(10, a[1] / 20); }
        },
        GAIN("in1", null, 0, "gain", "DRIVE", 1) {
            @Override double at(double t, double[] a) { return a[0] * a[1]; }
        },
        /** Attenuate and Amplify. */
        SCALE("in1", null, 0, "amount", "VALUE", 1) {
            @Override double at(double t, double[] a) { return a[0] * a[1]; }
        },
        BIAS("in1", null, 0, "amount", "VALUE", 0) {
            @Override double at(double t, double[] a) { return a[0] + a[1]; }
        },
        LEVEL("value", "LEVEL", 1) {
            @Override double at(double t, double[] a) { return a[0]; }
        },
        /** {@code side}: 0 only the left channel, 1 both, 2 only the right. The left one is drawn. */
        INVERT("in1", null, 0, "on", "INVERT", 1, "side", "STEREONESS", 1) {
            @Override double at(double t, double[] a) { return a[1] >= 0.5 && a[2] < 1.5 ? -a[0] : a[0]; }
        },
        ADD("in1", null, 0, "in2", null, 0) {
            @Override double at(double t, double[] a) { return a[0] + a[1]; }
        },
        SUBTRACT("in1", null, 0, "in2", null, 0) {
            @Override double at(double t, double[] a) { return a[0] - a[1]; }
        },
        MULTIPLY("in1", null, 0, "in2", null, 0) {
            @Override double at(double t, double[] a) { return a[0] * a[1]; }
        },
        SUM("in1", null, 0, "in2", null, 0, "in3", null, 0, "in4", null, 0, "in5", null, 0, "in6", null, 0, "in7", null, 0, "in8", null, 0) {
            @Override double at(double t, double[] a) {
                double sum = 0;
                for (double x : a) sum += x;
                return sum;
            }
        },
        /** AM/RM: the first input, multiplied by the second as far as Modulation Depth says. */
        RING("in1", null, 0, "in2", null, 0, "depth", "DEPTH", 0.5) {
            @Override double at(double t, double[] a) { return a[0] * (1 - a[2] + a[2] * a[1]); }
        },
        /** Select In: the second input while {@code select} is 0.5 or more. */
        SELECT("in1", null, 0, "in2", null, 0, "select", null, 0) {
            @Override double at(double t, double[] a) { return a[2] >= 0.5 ? a[1] : a[0]; }
        },
        RECTIFIER("in1", null, 0, "positive", "POSITIVE", 0, "negative", "NEGATIVE", 0) {
            @Override double at(double t, double[] a) { return Math.abs(a[0]) * (a[0] > 0 ? a[1] : a[2]); }
        },
        CLIP("in1", null, 0, "drive", "DRIVE", 0) {
            @Override double at(double t, double[] a) { return Math.max(-1, Math.min(1, a[0] * Math.pow(10, a[1] / 20))); }
        },
        FOLDER("in1", null, 0, "drive", "DRIVE", 0) {
            @Override double at(double t, double[] a) { return fold(a[0] * Math.pow(10, a[1] / 20)); }
        },
        /** What comes in, as it is: one copy of a module that adds copies, or one whose change the picture leaves out. */
        THROUGH("in1", null, 0) {
            @Override double at(double t, double[] a) { return a[0]; }
        },
        /** The played note, as a pitch signal: the picture is the one at C3, where that signal is 0. */
        NOTE() {
            @Override double at(double t, double[] a) { return 0; }
        },
        /** The module Pitch: a fixed pitch, in semitones from C3. Pitch signals count a tenth per octave. */
        PITCH("value", "VALUE", 0) {
            @Override double at(double t, double[] a) { return a[0] / 120; }
        },
        /** {@code side}, here and below: 0 only the left channel, 1 both, 2 only the right. The left one is drawn. */
        OCTAVER("in1", null, 0, "octave", "OCTAVE", 1, "side", "STEREONESS", 1) {
            @Override double at(double t, double[] a) { return a[2] < 1.5 ? a[0] + a[1] / 10 : a[0]; }
        },
        TRANSPOSE("in1", null, 0, "semitones", "VALUE", 0, "side", "STEREONESS", 1) {
            @Override double at(double t, double[] a) { return a[2] < 1.5 ? a[0] + a[1] / 120 : a[0]; }
        },
        RATIO("in1", null, 0, "num", "NUMERATOR", 1, "den", "DENOMINATOR", 1, "side", "STEREONESS", 1) {
            @Override double at(double t, double[] a) { return a[3] < 1.5 ? a[0] + Math.log(Math.max(1, a[1]) / Math.max(1, a[2])) / Math.log(2) / 10 : a[0]; }
        },
        /** Semitone Quantize: the nearest semitone. */
        SEMITONE("in1", null, 0) {
            @Override double at(double t, double[] a) { return Math.rint(a[0] * 120) / 120; }
        };

        final String[] keys, params;
        final double[] defaults;

        Type(Object... spec) {
            int n = spec.length / 3;
            keys = new String[n];
            params = new String[n];
            defaults = new double[n];
            for (int i = 0; i < n; i++) {
                keys[i] = (String) spec[3 * i];
                params[i] = (String) spec[3 * i + 1];
                defaults[i] = ((Number) spec[3 * i + 2]).doubleValue();
            }
        }

        /** The node's output at time {@code t} (cycles), its keys' values in {@code a}. */
        abstract double at(double t, double[] a);

        static Type of(String name) {
            for (Type t : values()) if (t.name().toLowerCase(java.util.Locale.ROOT).equals(name)) return t;
            return null;
        }

        int key(String name) {
            for (int i = 0; i < keys.length; i++) if (keys[i].equals(name)) return i;
            return -1;
        }
    }

    /** A node: per key, the parameter it reads (an index into {@link #params}) or -1, the node it reads or -1, else a number; its table (an index into {@link #tables}) or -1. */
    private record Node(String name, Type type, int[] param, int[] input, double[] number, int table) { }

    /** A table as a node reads it: its value at a place in the cycle and a position among its frames, each 0 to 1. */
    interface Table { double at(double phase, double position); }

    /** How much time is drawn, in cycles of C3: without a setting, and at most. */
    static final double CYCLES = 2, CYCLES_MAX = 64;

    /** C3, the note played, in Hz: Bitwig's middle C. */
    static final double C3 = 440 * Math.pow(2, -0.75);

    private final List<Node> order;      // a node after every node it reads; the last is the output
    private final List<String> params, tables;
    private final double cycles;         // the time drawn, in cycles of C3, or of the oscillator followed
    private final int follow;            // that oscillator, an index into order, or -1

    private WaveRecipe(List<Node> order, List<String> params, List<String> tables, double cycles, int follow) {
        this.order = order;
        this.params = params;
        this.tables = tables;
        this.cycles = cycles;
        this.follow = follow;
    }

    /** How many cycles are drawn: of C3, or of the oscillator followed. */
    double cycles() {
        return cycles;
    }

    /** The file's parameters the recipe reads, in the order {@link #at} takes their values. */
    List<String> params() {
        return params;
    }

    /** The file's wavetable components the recipe reads, in the order {@link #draw(double[], Table[], int)} takes their tables. */
    List<String> tables() {
        return tables;
    }

    // ---- reading it

    /** The recipe in an item's settings. Throws IllegalArgumentException, in words, for one that can't be drawn. */
    static WaveRecipe parse(Map<String, String> settings) {
        Map<String, String> source = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : settings.entrySet())
            if (e.getKey().startsWith("node.")) source.put(e.getKey().substring(5), e.getValue());
        String out = settings.get("out");
        if (source.isEmpty()) throw new IllegalArgumentException("no node.<name> setting");
        if (source.size() > MAX_NODES) throw new IllegalArgumentException(source.size() + " nodes, more than " + MAX_NODES);
        if (out == null) throw new IllegalArgumentException("no out setting");
        List<Node> order = new ArrayList<>();
        List<String> params = new ArrayList<>(), tables = new ArrayList<>();
        add(out, source, order, params, tables, new LinkedHashSet<>());
        String text = settings.getOrDefault("cycles", "repeat");   // "repeat", and pitch and main: written by dev builds, no longer used
        double cycles = text.equals("repeat") ? CYCLES : number("cycles", text);
        if (!(cycles > 0)) throw new IllegalArgumentException("cycles is a number above 0, not \"" + text + "\"");
        int follow = -1;
        String followed = settings.get("follow");
        if (followed != null) {
            for (int i = 0; i < order.size(); i++) if (order.get(i).name.equals(followed) && order.get(i).type.key("hz") >= 0) follow = i;
            if (follow < 0) throw new IllegalArgumentException("follow: \"" + followed + "\" isn't an oscillator in what is drawn");
        }
        return new WaveRecipe(List.copyOf(order), List.copyOf(params), List.copyOf(tables), Math.min(CYCLES_MAX, cycles), follow);
    }

    /** Adds a node after the ones it reads, and returns its index. */
    private static int add(String name, Map<String, String> source, List<Node> order, List<String> params, List<String> tables, Set<String> open) {
        for (int i = 0; i < order.size(); i++) if (order.get(i).name.equals(name)) return i;
        String text = source.get(name);
        if (text == null) throw new IllegalArgumentException("there is no node \"" + name + "\"");
        if (!open.add(name)) throw new IllegalArgumentException("node \"" + name + "\" reads its own output");
        String[] parts = text.split(",", -1);
        Type type = Type.of(parts[0]);
        if (type == null) throw new IllegalArgumentException("node \"" + name + "\": unknown type \"" + parts[0] + "\"");
        int n = type.keys.length;
        int[] param = new int[n], input = new int[n];
        double[] number = type.defaults.clone();
        boolean[] set = new boolean[n];
        java.util.Arrays.fill(param, -1);
        java.util.Arrays.fill(input, -1);
        String from = null;
        int table = -1;
        for (int i = 1; i < parts.length; i++) {
            int colon = parts[i].indexOf(':');
            String key = colon < 0 ? parts[i] : parts[i].substring(0, colon), value = colon < 0 ? "" : parts[i].substring(colon + 1);
            if (value.isEmpty()) throw new IllegalArgumentException("node \"" + name + "\": \"" + parts[i] + "\" isn't <key>:<value>");
            if (key.equals("from")) {
                from = value;
                continue;
            }
            if (key.equals("table") && type == Type.WAVETABLE) {
                table = param(value, tables);
                continue;
            }
            int k = type.key(key);
            if (k < 0) throw new IllegalArgumentException("node \"" + name + "\": " + parts[0] + " has no \"" + key + "\"");
            if (set[k]) throw new IllegalArgumentException("node \"" + name + "\": \"" + key + "\" is given twice");
            set[k] = true;
            if (value.charAt(0) == '@') input[k] = add(value.substring(1), source, order, params, tables, open);
            else if (Character.isLetter(value.charAt(0)) || value.charAt(0) == '_') param[k] = param(value, params);
            else number[k] = number("node \"" + name + "\"", value);
        }
        if (from != null)
            for (int k = 0; k < n; k++) if (!set[k] && type.params[k] != null) param[k] = param(from + "_" + type.params[k], params);
        if (type == Type.WAVETABLE && table < 0) throw new IllegalArgumentException("node \"" + name + "\": a wavetable needs its table:<component>");
        open.remove(name);
        order.add(new Node(name, type, param, input, number, table));
        return order.size() - 1;
    }

    private static int param(String name, List<String> params) {
        int i = params.indexOf(name);
        if (i >= 0) return i;
        params.add(name);
        return params.size() - 1;
    }

    private static double number(String where, String value) {
        try {
            double v = Double.parseDouble(value);
            if (Double.isFinite(v)) return v;
        } catch (NumberFormatException ignored) {
        }
        throw new IllegalArgumentException(where + ": \"" + value + "\" isn't a number");
    }

    // ---- working it out

    /** The picture the settings ask for, at {@code n} evenly spaced points. Always finite. */
    double[] draw(double[] values, int n) {
        return draw(values, new Table[0], n);
    }

    /** As above, with the tables of {@link #tables}, in their order; a null one (none loaded, or not readable) is silent. */
    double[] draw(double[] values, Table[] found, int n) {
        double[][] keys = keys(values);
        if (follow < 0) return draw(keys, cycles, n, found, 0);
        double rate = Math.abs(rate(keys[follow]));
        // half a point in: what starts together at a cycle's start then starts at the same point at every pitch, however it is rounded
        return draw(keys, cycles / (rate > 1e-4 && rate < 1e4 ? rate : 1), n, found, 0.5);   // one that stands still has no cycles: C3's
    }

    /** The output at {@code n} evenly spaced times from 0 up to {@code cycles} (excluded). Always finite. */
    double[] draw(double[] values, double cycles, int n) {
        return draw(keys(values), cycles, n, new Table[0], 0);
    }

    /**
     * Each node's keys for these parameter values (in {@link #params}' order); a key read from a node keeps its default. An
     * oscillator's pitch includes what its pitch input adds: the signal there, steady, times its amount. Key tracking makes no
     * difference: it adds the note, or with it off leaves it out, and at C3 the note is 0.
     */
    private double[][] keys(double[] values) {
        int count = order.size();
        double[][] keys = new double[count][];
        double[] steady = new double[count];
        for (int i = 0; i < count; i++) {
            Node d = order.get(i);
            keys[i] = d.number.clone();
            for (int k = 0; k < keys[i].length; k++)
                if (d.param[k] >= 0 && Double.isFinite(values[d.param[k]])) keys[i][k] = values[d.param[k]];
            if (d.type == Type.SUB) keys[i][0] = 12 * Math.rint(keys[i][3]);
            int note = d.type.key("note");
            if (note >= 0 && d.input[note] >= 0) {
                double moved = 120 * steady[d.input[note]] * keys[i][note + 1];
                if (Double.isFinite(moved)) keys[i][0] += moved;
            }
            double[] a = keys[i].clone();
            for (int k = 0; k < a.length; k++) if (d.input[k] >= 0) a[k] = steady[d.input[k]];
            double v = d.type.at(0, a);
            steady[i] = Double.isFinite(v) ? v : 0;
        }
        return keys;
    }

    private double[] draw(double[][] keys, double cycles, int n, Table[] found, double offset) {
        int count = order.size();
        double[] result = new double[n], now = new double[count];
        for (int s = 0; s < n; s++) {
            double t = cycles * (s + offset) / n;
            for (int i = 0; i < count; i++) {
                Node d = order.get(i);
                for (int k = 0; k < keys[i].length; k++) if (d.input[k] >= 0) keys[i][k] = now[d.input[k]];
                double[] a = keys[i];
                Table table = d.table >= 0 && d.table < found.length ? found[d.table] : null;
                double v = table == null ? d.type.at(t, a) : table.at(turn(t, a), a[3] + a[4] * a[5]);
                now[i] = Double.isFinite(v) ? v : 0;
            }
            result[s] = now[count - 1];
        }
        return result;
    }

    static double wrap(double x) {
        return x - Math.floor(x);
    }

    /** An oscillator's place in its cycle, then Sync (semitones), which restarts with the cycle. */
    static double phase(double t, double[] a) {
        return wrap(turn(t, a) * Math.pow(2, a[3] / 12));
    }

    /** An oscillator's place in its cycle: its ratio and pitch offset, then its offset in Hz (its last key), which can run it backwards, as Bitwig's. */
    private static double turn(double t, double[] a) {
        return wrap(t * rate(a));
    }

    /** How many cycles an oscillator makes in one of C3; below 0 it runs backwards. */
    private static double rate(double[] a) {
        return a[1] / Math.max(1, a[2]) * Math.pow(2, a[0] / 12) + a[a.length - 1] / C3;
    }

    /** Sine's and Triangle's line before it is bent: up from -1 to 1 until Skew's place in the cycle, then down, times Fold (semitones). */
    private static double ramp(double t, double[] a) {
        double p = turn(t, a), skew = Math.max(0.001, Math.min(0.999, a[5]));
        return (p < skew ? 2 * p / skew - 1 : 1 - 2 * (p - skew) / (1 - skew)) * Math.pow(2, a[3] / 12);
    }

    /** What goes past 1 or -1, turned back at it as often as it takes. */
    static double fold(double x) {
        return 1 - Math.abs(4 * wrap(x / 4 + 0.25) - 2);
    }

    /** A signal between -1 and 1, or, with Bipolar off, moved up to between 0 and 1. */
    private static double bipolar(double y, double on) {
        return on >= 0.5 ? y : (y + 1) / 2;
    }

    /** Sub's waveforms, in its own order: Sine, Half-sine, Triangle, Pulse 50%, Pulse 25%, Sawtooth (falling). */
    static double sub(double phase, int wave) {
        return switch (wave) {
            case 1 -> Math.max(0, Math.sin(2 * Math.PI * phase));
            case 2 -> 1 - Math.abs(4 * phase - 2);
            case 3 -> phase < 0.5 ? 1 : -1;
            case 4 -> Math.abs(phase - 0.5) < 0.125 ? -1 : 1;
            case 5 -> 1 - 2 * phase;
            default -> Math.sin(2 * Math.PI * phase);
        };
    }

    /** Mixer: each enabled channel at its level; with a channel soloed, only those. Pan isn't drawn. */
    private static double mixer(double[] a) {
        boolean solo = false;
        for (int i = 0; i < 6; i++) solo |= a[18 + i] >= 0.5;
        double sum = 0;
        for (int i = 0; i < 6; i++) if (a[12 + i] >= 0.5 && (!solo || a[18 + i] >= 0.5)) sum += a[i] * a[6 + i];
        return sum;
    }

    /** Sawtooth: a rising line at Shape 0.5, bent towards an S below it and flattened in the middle above it. */
    static double saw(double phase, double shape, boolean bipolar) {
        double u = bipolar ? 2 * phase - 1 : phase;
        return u + (1 - 2 * shape) * (u - u * u * u);
    }

    /** Pulse: low for Pulse Width's share of the cycle, around its middle; never less than a hundredth high or low. */
    static double pulse(double phase, double width, boolean bipolar) {
        return Math.abs(phase - 0.5) < Math.max(0.01, Math.min(0.99, width)) / 2 ? bipolar ? -1 : 0 : 1;
    }

    /** Merge: the inputs picked by Select, with everything past the ends silent (Linear) or the last input (Nearest). */
    static double merge(double[] a) {
        int count = (int) Math.max(2, Math.min(8, Math.rint(a[1])));
        boolean linear = a[2] >= 0.5, wrap = a[3] >= 0.5, normalize = a[4] >= 0.5;
        double x = a[0] * (normalize ? linear && !wrap ? count - 1 : count : 1);
        if (wrap) x -= count * Math.floor(x / count);
        double floor = Math.floor(x);
        if (floor < -1) return 0;
        if (!linear) return floor < 0 ? 0 : a[5 + (int) Math.min(count - 1, floor)];
        if (floor >= count) return 0;
        int i = (int) floor;
        double low = i < 0 ? 0 : a[5 + i], high = i + 1 < count ? a[6 + i] : wrap ? a[5] : 0;
        return low + (high - low) * (x - floor);
    }

    /** Blend: from the first input to the second, by equal gain or Bitwig's equal power curve. */
    static double blend(double first, double second, double mix, boolean power) {
        return first * share(1 - mix, power) + second * share(mix, power);
    }

    private static double share(double x, boolean power) {
        return power ? x + x * x - x * x * x : x;
    }
}
