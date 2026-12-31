import com.bitwig.graphics.cairo.CairoBitmap;
import com.bitwig.graphics.cairo.CairoGraphicsSystem;
import com.bitwig.graphics.cairo.uZU;
import com.bitwig.graphics.mew;
import com.bitwig.flt.app.OMF;
import com.bitwig.flt.prefs.OzW;
import com.bitwig.flt.prefs.EWi;
import com.bitwig.flt.prefs.pao;
import java.io.File;
import java.lang.reflect.Proxy;

/**
 * Real pixels: paints a panel Bitwig's factory built, with Bitwig's own painting code, into a bitmap through Bitwig's own
 * Cairo renderer (its native library, read-only), and samples it. DeviceCheck uses it to compare Beat Oscilloscope's
 * display with Bitwig's Oscilloscope device's, pixel by pixel, under the same theme.
 */
final class PixelCheck {
    private static CairoGraphicsSystem system;

    private PixelCheck() {
    }

    /** One painted panel: its pixels as 0xAARRGGBB, row by row. */
    static final class Picture {
        final int w, h;
        final int[] argb;

        Picture(int w, int h, int[] argb) {
            this.w = w;
            this.h = h;
            this.argb = argb;
        }

        int at(int x, int y) {
            return argb[y * w + x];
        }
    }

    /** Paints root (laid out at w x h) into a bitmap, saves it as a PNG when png isn't null, and returns its pixels. */
    static Picture paint(dws root, int w, int h, File png) throws Throwable {
        if (system == null) {
            uZU fonts = (uZU) Proxy.newProxyInstance(uZU.class.getClassLoader(), new Class<?>[]{uZU.class}, (p, m, a) -> null);
            system = new CairoGraphicsSystem(fonts);
            preferences();
        }
        CairoBitmap bitmap = new CairoBitmap(system, w, h);
        mew g = bitmap.byo();
        root.oUy(g);
        bitmap.Nr().oUy();
        int[] argb = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                iK c = bitmap.Nr().sxw(x, y);
                argb[y * w + x] = pack(c);
            }
        }
        if (png != null) {
            png.getParentFile().mkdirs();
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            img.setRGB(0, 0, w, h, argb, 0, w);
            javax.imageio.ImageIO.write(img, "png", png);
        }
        return new Picture(w, h, argb);
    }

    /**
     * The test app has no preferences, and Bitwig's knobs read their style from them while painting. A bare stand-in with
     * only that value, at its default: never Bitwig's real preferences object, which reads and saves the user's settings.
     */
    private static void preferences() throws Throwable {
        Object app = dqY.qXe();
        java.lang.reflect.Field hov = OMF.class.getDeclaredField("VUj");
        hov.setAccessible(true);
        if (hov.get(app) != null) return;
        Object prefs = PanelCheck.alloc("com.bitwig.flt.prefs.jaY"), general = PanelCheck.alloc("com.bitwig.flt.prefs.fIP");
        PanelCheck.set(general, OzW.class, "G3A", EWi.sxw);
        PanelCheck.set(prefs, pao.class, "hHo", general);
        hov.set(app, prefs);
        // The app's on/off settings painting reads (none of them colours): off.
        for (Class<?> c = app.getClass(); c != null; c = c.getSuperclass()) {
            for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) || f.getType() != rp2.class) continue;
                f.setAccessible(true);
                if (f.get(app) == null) f.set(app, Proxy.newProxyInstance(rp2.class.getClassLoader(), new Class<?>[]{rp2.class}, (p, m, a) -> PanelCheck.def(m.getReturnType())));
            }
        }
    }

    private static int pack(iK c) {
        String s = c.toString(); // Color[red=..,green=..,blue=..,alpha=..]
        double[] v = new double[4];
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("=([0-9.Ee-]+)").matcher(s);
        for (int i = 0; i < 4 && m.find(); i++) v[i] = Double.parseDouble(m.group(1));
        int r = (int) Math.round(v[0] * 255), gg = (int) Math.round(v[1] * 255), b = (int) Math.round(v[2] * 255), a = (int) Math.round(v[3] * 255);
        return a << 24 | r << 16 | gg << 8 | b;
    }

    static String hex(int argb) {
        return String.format("#%06X", argb & 0xFFFFFF) + ((argb >>> 24) == 255 ? "" : String.format("/a%d", argb >>> 24));
    }

    /** The colours inside [x, x+w) x [y, y+h), most frequent first, with their share. */
    static java.util.List<int[]> histogram(Picture p, int x0, int y0, int w, int h) {
        java.util.Map<Integer, Integer> n = new java.util.HashMap<>();
        for (int y = y0; y < y0 + h; y++) for (int x = x0; x < x0 + w; x++) n.merge(p.at(x, y), 1, Integer::sum);
        java.util.List<int[]> out = new java.util.ArrayList<>();
        n.forEach((c, k) -> out.add(new int[]{c, k}));
        out.sort((a, b) -> b[1] - a[1]);
        return out;
    }

    static String describe(java.util.List<int[]> hist, int total, int top) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < Math.min(top, hist.size()); i++) {
            if (i > 0) b.append(", ");
            b.append(hex(hist.get(i)[0])).append(String.format(" %.1f%%", 100.0 * hist.get(i)[1] / total));
        }
        return b.toString();
    }

    /** The places of a panel's display widgets (Bitwig's display_panel_item): x, y, w, h; one per place. */
    static java.util.List<double[]> displays(dws root) throws Throwable {
        java.util.List<dws> all = new java.util.ArrayList<>();
        PanelCheck.all(root, aPP.class, all);
        java.util.List<double[]> out = new java.util.ArrayList<>();
        for (dws d : all) {
            double[] at = PanelCheck.off(root, d, 0, 0);
            double dw = d.YkL() - d.lAq(), dh = d.bRR() - d.k3h(); // right edge less x, bottom less y
            if (at == null || dw <= 4 || dh <= 4) continue;
            double[] r = {at[0], at[1], dw, dh};
            if (out.stream().noneMatch(o -> java.util.Arrays.equals(o, r))) out.add(r);
        }
        return out;
    }
}
