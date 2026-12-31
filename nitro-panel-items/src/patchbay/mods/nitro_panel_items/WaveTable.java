package patchbay.mods.nitro_panel_items;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A wavetable as the {@code waveform} item reads it: the frames of a .wt file, or of a .wav laid out as one, and a
 * lookup blended between frames as Bitwig's is. The file is read once, when the module's table changes; views of one table share it.
 * Pure: no Bitwig classes.
 */
final class WaveTable {
    /** The largest file read, and the most samples kept (Bitwig's largest usual table, 256 frames of 2048, is half a million). */
    static final long MAX_BYTES = 32L << 20;
    static final int MAX_SAMPLES = 4 << 20;
    /** The tables kept for views to share: the last few. */
    private static final int KEEP = 8;

    private static final Map<String, WaveTable> RECENT = new LinkedHashMap<>(16, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, WaveTable> e) { return size() > KEEP; }
    };

    final int size, count;          // samples per frame, frames
    private final float[] samples;  // frame after frame, -1 to 1
    private final double[] removed; // per frame, once asked for: its mean, its fundamental's cosine and sine part

    WaveTable(int size, int count, float[] samples) {
        this.size = size;
        this.count = count;
        this.samples = samples;
        removed = new double[3 * count];
        Arrays.fill(removed, Double.NaN);
    }

    /** The table in a file. Throws, in words, for one that can't be read or is too large. */
    static WaveTable read(File file) throws IOException {
        long length = file.length();
        if (length > MAX_BYTES) throw new IOException("larger than " + (MAX_BYTES >> 20) + " MB");
        String key = file.getPath() + '|' + length + '|' + file.lastModified();
        synchronized (RECENT) {
            WaveTable t = RECENT.get(key);
            if (t != null) return t;
        }
        WaveTable t = parse(Files.readAllBytes(file.toPath()), file);
        synchronized (RECENT) {
            RECENT.put(key, t);
        }
        return t;
    }

    static WaveTable parse(byte[] b, File file) throws IOException {
        ByteBuffer in = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);
        if (b.length >= 12 && tag(b, 0).equals("vawt")) {   // the frame's length, the number of frames, flags (4: 16-bit, else float; without 8, 16-bit numbers stand for twice as much)
            int flags = in.getShort(10);
            boolean small = (flags & 4) != 0;
            return samples(in, 12, b.length - 12, in.getInt(4), in.getShort(8) & 0xffff, small ? 2 : 4, !small, small && (flags & 8) == 0 ? 2 : 1);
        }
        if (b.length >= 12 && tag(b, 0).equals("RIFF") && tag(b, 8).equals("WAVE")) return wav(in, b, file);
        throw new IOException("not a wavetable file");
    }

    /** A .wav of one channel, its frames one after the other; their length as Bitwig finds it. */
    private static WaveTable wav(ByteBuffer in, byte[] b, File file) throws IOException {
        int format = 0, channels = 0, bits = 0, size = 0, data = -1, length = 0;
        for (long at = 12; at + 8 <= b.length; ) {
            int p = (int) at, n = in.getInt(p + 4), from = p + 8;
            if (n < 0) break;
            int held = Math.min(n, b.length - from);
            switch (tag(b, p)) {
                case "fmt " -> {
                    if (held >= 16) {
                        format = in.getShort(from) & 0xffff;
                        channels = in.getShort(from + 2);
                        bits = in.getShort(from + 14);
                        if (format == 0xFFFE && held >= 26) format = in.getShort(from + 24) & 0xffff;   // "extensible": the real format follows
                    }
                }
                case "clm " -> size = clm(new String(b, from, held, StandardCharsets.ISO_8859_1));
                case "uhWT" -> { if (size == 0) size = 2048; }
                case "data" -> { data = from; length = held; }
                default -> { }
            }
            at = at + 8 + n + (n & 1);
        }
        if (data < 0 || channels != 1 || !(format == 1 && (bits == 16 || bits == 24 || bits == 32) || format == 3 && bits == 32))
            throw new IOException("not a .wav with one channel of 16, 24 or 32 bits");
        int bytes = bits / 8, all = length / bytes;
        if (size == 0) size = file != null && file.getName().toLowerCase(java.util.Locale.ROOT).startsWith("vector_sprite_") ? 1024 : 256;
        return samples(in, data, length, size, all / size, bytes, format == 3, 1);
    }

    /** The frame's length in a "clm " chunk ({@code <!>2048 ...}), or 0. */
    private static int clm(String text) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^<!>(\\d{1,5})\\b").matcher(text);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    private static WaveTable samples(ByteBuffer in, int from, int length, int size, int count, int bytes, boolean real, double scale) throws IOException {
        if (size < 2 || count < 1) throw new IOException("no whole frame in it");
        long all = (long) size * count;
        if (all > MAX_SAMPLES) throw new IOException("more than " + MAX_SAMPLES + " samples");
        if (all * bytes > length) throw new IOException("shorter than it says");
        float[] s = new float[(int) all];
        for (int i = 0; i < s.length; i++) {
            int p = from + i * bytes;
            double v = real ? in.getFloat(p) : bytes == 2 ? in.getShort(p) / 32768.0
                    : bytes == 3 ? ((in.get(p) & 0xff) | (in.get(p + 1) & 0xff) << 8 | in.get(p + 2) << 16) / 8388608.0 : in.getInt(p) / 2147483648.0;
            v *= scale;
            s[i] = Double.isFinite(v) ? (float) Math.max(-8, Math.min(8, v)) : 0;
        }
        return new WaveTable(size, count, s);
    }

    private static String tag(byte[] b, int at) { return new String(b, at, 4, StandardCharsets.ISO_8859_1); }

    /**
     * The table's value at a place in the cycle (0 to 1) and a position between its first and last frame (0 to 1): blended
     * between the two frames nearest it, or with {@code steps} one frame, the range shared evenly between them.
     */
    double at(double phase, double position, boolean steps, boolean noMean, boolean noFundamental) {
        double p = Math.max(0, Math.min(1, position)), x = (phase - Math.floor(phase)) * size;
        if (!Double.isFinite(p) || !Double.isFinite(x)) return 0;
        if (steps) return frame((int) Math.min(count - 1, Math.floor(p * count)), x, noMean, noFundamental);
        double f = p * (count - 1);
        int k = (int) f;
        double low = frame(k, x, noMean, noFundamental);
        return f == k ? low : low + (frame(k + 1, x, noMean, noFundamental) - low) * (f - k);
    }

    private double frame(int k, double x, boolean noMean, boolean noFundamental) {
        int i = (int) x % size, from = k * size;
        double a = samples[from + i], v = a + (samples[from + (i + 1) % size] - a) * (x - Math.floor(x));
        if (!noMean && !noFundamental) return v;
        if (Double.isNaN(removed[3 * k])) measure(k);
        if (noMean) v -= removed[3 * k];
        double w = 2 * Math.PI * x / size;
        return noFundamental ? v - removed[3 * k + 1] * Math.cos(w) - removed[3 * k + 2] * Math.sin(w) : v;
    }

    private void measure(int k) {
        double mean = 0, cos = 0, sin = 0;
        for (int i = 0; i < size; i++) {
            double v = samples[k * size + i], w = 2 * Math.PI * i / size;
            mean += v;
            cos += v * Math.cos(w);
            sin += v * Math.sin(w);
        }
        removed[3 * k + 1] = 2 * cos / size;
        removed[3 * k + 2] = 2 * sin / size;
        removed[3 * k] = mean / size;
    }
}
