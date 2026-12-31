package patchbay.mods.nitro_panel_items;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Map;
import java.util.Random;

/** The wavetable's file formats, its lookup and its limits: {@link WaveTable}, and the {@code wavetable} node. */
public final class WaveTableTest {
    private static int failures;

    private static void ok(boolean ok, String what) {
        if (!ok) failures++;
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
    }

    private static byte[] wt(int size, int count, int flags, double[][] frames) {
        ByteBuffer b = ByteBuffer.allocate(12 + size * count * ((flags & 4) != 0 ? 2 : 4)).order(ByteOrder.LITTLE_ENDIAN);
        b.put("vawt".getBytes()).putInt(size).putShort((short) count).putShort((short) flags);
        for (double[] f : frames) for (double v : f) if ((flags & 4) != 0) b.putShort((short) Math.round(v * 32767)); else b.putFloat((float) v);
        return b.array();
    }

    private static byte[] wav(int bits, String chunk, byte[] held, double[] v) {
        int bytes = bits / 8;
        ByteBuffer b = ByteBuffer.allocate(200 + v.length * bytes).order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes()).putInt(0).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) (bits == 32 ? 3 : 1)).putShort((short) 1).putInt(44100).putInt(0).putShort((short) bytes).putShort((short) bits);
        if (chunk != null) b.put(chunk.getBytes()).putInt(held.length).put(held);
        b.put("data".getBytes()).putInt(v.length * bytes);
        for (double x : v) if (bits == 32) b.putFloat((float) x); else if (bits == 16) b.putShort((short) (x * 32767)); else { int i = (int) (x * 8388607); b.put((byte) i).put((byte) (i >> 8)).put((byte) (i >> 16)); }
        return java.util.Arrays.copyOf(b.array(), b.position());
    }

    private static String refused(byte[] b) {
        try { WaveTable.parse(b, null); return null; } catch (IOException e) { return e.getMessage(); }
    }

    private static boolean near(double a, double b) { return Math.abs(a - b) < 2e-3; }

    public static void main(String[] args) throws Exception {
        int n = 64;
        double[][] f = new double[3][n];
        for (int i = 0; i < n; i++) {
            f[0][i] = 0.5 * Math.sin(2 * Math.PI * i / n);
            f[1][i] = 0.25 + 0.25 * Math.sin(2 * Math.PI * i / n) + 0.25 * Math.sin(4 * Math.PI * i / n);
            f[2][i] = -0.5;
        }
        for (int flags : new int[] { 12, 4, 0 }) {
            WaveTable t = WaveTable.parse(wt(n, 3, flags, f), null);
            double s = flags == 4 ? 2 : 1;
            ok(t.size == n && t.count == 3 && near(t.at(0.25, 0, false, false, false), 0.5 * s) && near(t.at(0.25, 1, false, false, false), -0.5 * s), "flags " + flags + ": its frames, at " + s + " times the numbers");
            ok(near(t.at(0.25, 0.25, false, false, false), 0.5 * s), "half way between the first two frames");
            ok(near(t.at(0.25, 0.75, false, false, false), 0), "and between the last two");
        }
        WaveTable t = WaveTable.parse(wt(n, 3, 12, f), null);
        ok(near(t.at(0.1, 0.32, true, false, false), t.at(0.1, 0, true, false, false)) && near(t.at(0.1, 0.34, true, false, false), t.at(0.1, 0.5, false, false, false)) && near(t.at(0.1, 1, true, false, false), -0.5), "without interpolation: one frame, the range shared evenly");
        ok(near(t.at(0.125, 0.5, false, true, false), 0.25 * Math.sqrt(0.5) + 0.25) && near(t.at(0.3, 1, false, true, false), 0), "Remove DC Offset: the frame's mean is gone");
        ok(near(t.at(0.125, 0.5, false, false, true), 0.5) && near(t.at(0.125, 0.5, false, true, true), 0.25), "Remove Fundamental: its first harmonic is gone");
        ok(near(t.at(0.999, 1, false, false, false), -0.5) && near(t.at(-0.75, 0, false, false, false), 0.5) && near(t.at(1, 7, false, false, false), -0.5) && t.at(Double.NaN, 0, false, false, false) == 0 && t.at(0, Double.NaN, false, false, false) == 0, "outside its range: its ends, and round the cycle; never NaN");

        double[] long2 = new double[4096];
        for (int i = 0; i < 4096; i++) long2[i] = i < 2048 ? 0.5 : -0.5;
        for (int bits : new int[] { 16, 24, 32 }) {
            t = WaveTable.parse(wav(bits, "clm ", "<!>2048 10000000 wavetable".getBytes(), long2), null);
            ok(t.size == 2048 && t.count == 2 && near(t.at(0.5, 0, false, false, false), 0.5) && near(t.at(0.5, 1, false, false, false), -0.5), ".wav, " + bits + " bits: its frames");
        }
        t = WaveTable.parse(wav(16, null, null, long2), null);
        ok(t.size == 256 && t.count == 16, ".wav that doesn't say: frames of 256");

        ok(refused(new byte[0]) != null && refused("hello world, hello".getBytes()) != null, "not a wavetable: refused");
        ok(refused(java.util.Arrays.copyOf(wt(n, 3, 12, f), 100)) != null, "cut short: refused");
        for (int[] z : new int[][] { { 0, 3 }, { -5, 3 }, { Integer.MAX_VALUE, 65535 }, { 1 << 20, 100 }, { 64, 0 } }) {
            byte[] b = wt(n, 3, 12, f);
            ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).putInt(4, z[0]).putShort(8, (short) z[1]);
            ok(refused(b) != null, "a header of " + z[0] + " x " + z[1] + ": refused");
        }
        Random r = new Random(5);
        boolean only = true;
        byte[][] from = { wt(n, 3, 12, f), wt(n, 3, 0, f), wav(24, "clm ", "<!>2048 1".getBytes(), long2) };
        for (int i = 0; i < 20000; i++) {
            byte[] b = from[i % 3].clone();
            for (int k = 0; k < 1 + i % 6; k++) b[r.nextInt(k % 2 == 0 ? Math.min(60, b.length) : b.length)] = (byte) r.nextInt();
            try {
                WaveTable x = WaveTable.parse(b, null);
                only &= Double.isFinite(x.at(r.nextDouble(), r.nextDouble(), i % 5 == 0, i % 2 == 0, i % 3 == 0)) && (long) x.size * x.count <= WaveTable.MAX_SAMPLES;
            } catch (IOException e) { /* refused, in words */ }
        }
        ok(only, "20000 damaged files: refused, or finite values within the limit");

        WaveRecipe w = WaveRecipe.parse(Map.of("node.m", "value,value:0.5", "node.w", "wavetable,table:M1_WAVETABLE,index:0.25,select:@m,mod:0.5,pitch:12", "out", "w", "cycles", "1"));
        ok(w.tables().equals(java.util.List.of("M1_WAVETABLE")) && w.params().isEmpty(), "a node names its table: " + w.tables());
        double[][] got = { null };
        double[] y = w.draw(new double[0], new WaveRecipe.Table[] { (p, at) -> { got[0] = new double[] { p, at }; return p; } }, 8);
        ok(near(y[1], 0.25) && near(y[4], 0) && near(got[0][1], 0.5), "an octave up, twice through the cycle; the signal on Index counts by its amount");
        ok(java.util.Arrays.stream(w.draw(new double[0], 8)).allMatch(v -> v == 0), "no table: silent");
        try { WaveRecipe.parse(Map.of("node.w", "wavetable,index:0", "out", "w")); ok(false, "a wavetable without its table: refused"); } catch (IllegalArgumentException e) { ok(true, "a wavetable without its table: refused"); }

        System.out.println(failures == 0 ? "WAVE_TABLE_OK" : failures + " failures");
        if (failures > 0) System.exit(1);
    }
}
