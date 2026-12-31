import com.bitwig.graphics.mew;
import com.bitwig.flt.control_surface.values.RangedValueTarget;
import com.bitwig.flt.document.core.master.device.VyR;
import com.bitwig.flt.document.core.master.device.CbA;
import com.bitwig.flt.document.core.master.device.kuH;
import com.bitwig.flt.document.core.master.device.RFi;
import com.bitwig.flt.document.core.master.device.OnC;
import com.bitwig.flt.document.file.jkG;
import com.bitwig.ramona.core.znd;
import com.bitwig.ramona.core.voa;
import com.bitwig.ramona.core.PBA;
import com.bitwig.ramona.core.TBX;
import com.bitwig.ramona.core.hjh;
import java.io.File;
import java.lang.reflect.*;

/**
 * Offline test of Beat Oscilloscope on Bitwig 6.1.10's objects, run by PanelCheck after the module's checks (the
 * same start-up, UI thread and framework). Reads the device file with Bitwig's device reader into Bitwig's model and
 * builds its Main and Maximized panels with Bitwig's panel factory, through Framework: Nitro Devices' hook: the scope
 * item in both displays of both panels, one history for the device, bound to its 16 oscilloscope atoms and five
 * parameters; Bitwig's model gives the Maximized panel as the device's maximized panel; Window as Bitwig reads it;
 * Bitwig's network builder takes the device. Then the big view's paint cost, at window sizes up to 4K.
 */
public class DeviceCheck {
    static final int MAIN_W = 85; // the Main panel's width in cells, as the file declares it
    static void ok(boolean c, String what) { PanelCheck.ok(c, what); }

    /** PanelCheck's step on the UI thread; a throw in it is a failure of the check. */
    static void step(String name, PanelCheck.Run r) throws Throwable {
        PanelCheck.step(name, () -> { try { r.run(); } catch (Throwable t) {
            Throwable c = t instanceof InvocationTargetException i ? i.getCause() : t;
            ok(false, name + " threw " + c); StackTraceElement[] st = c.getStackTrace();
            for (int k = 0; k < Math.min(8, st.length); k++) System.out.println("      at " + st[k]); } });
    }

    /** An object's own method by name (the item's package-private methods). */
    static Method method(Object o, String name) throws Throwable {
        for (Method m : o.getClass().getDeclaredMethods()) if (m.getName().equals(name)) { m.setAccessible(true); return m; }
        throw new NoSuchMethodException(name);
    }

    /** Its own realm and user, as PanelCheck gives the test device: Bitwig's model needs both to build panels. */
    static void realm(OnC d) throws Throwable {
        znd realm = new TBX((hjh) (Object) d, false, 0, 0, "device", PanelCheck.T, true);
        PBA me = new PBA("me", 0);
        Method add = znd.class.getDeclaredMethod("oUy", voa.class); add.setAccessible(true); add.invoke(realm, me);
        Method push = znd.class.getDeclaredMethod("sxw", voa.class); push.setAccessible(true); push.invoke(realm, me);
    }

    /** A panel of a device model built by Bitwig's factory and laid out at w x h. */
    static aRf built(RFi c, int panel, long w, long h) throws Throwable {
        aRf root = aRf.t3(c.sxw(panel)); root.a_(Ggd.sxw()); root.PDZ(Ggd.sxw()); root.sxw(0L, 0L, w, h); PanelCheck.layout(root);
        return root;
    }

    /** The colours of each display of a painted panel, inset by 2 px (the display's outline is Bitwig's to draw). */
    static java.util.List<java.util.List<int[]>> displayColours(String name, dws root, PixelCheck.Picture pic) throws Throwable {
        java.util.List<java.util.List<int[]>> out = new java.util.ArrayList<>();
        for (double[] r : PixelCheck.displays(root)) {
            int x = (int) Math.ceil(r[0]) + 2, y = (int) Math.ceil(r[1]) + 2, w = (int) Math.floor(r[2]) - 4, h = (int) Math.floor(r[3]) - 4;
            if (w < 4 || h < 4 || x + w > pic.w || y + h > pic.h) continue;
            java.util.List<int[]> hist = PixelCheck.histogram(pic, x, y, w, h);
            System.out.println(String.format("PIXELS %s: display at %d,%d %dx%d: %s", name, x, y, w, h, PixelCheck.describe(hist, w * h, 4)));
            out.add(hist);
        }
        return out;
    }

    /**
     * As PanelCheck.feed, with what Beat Oscilloscope sends since 0.9.0-dev.3: the transport's 1/16 tag in each code word
     * (bit 23, where the 1/16 is odd) and its count of 256ths of a beat as signal 2 (88 samples each, 128 BPM at 48 kHz).
     */
    static void feedDevice(Object model, long from, long to, java.util.function.LongToIntFunction flags) throws Throwable {
        Method ingest = model.getClass().getDeclaredMethod("ingest", float[].class, float[].class, int.class, long.class); ingest.setAccessible(true);
        for (long f = from; f < to; f += 675) {
            for (int sig = 0; sig < 2; sig++) { float[] a = new float[1350], b = new float[1350];
                for (int i = 0; i < 675 && f + i < to; i++) { long t = f + i, n = t / 88;
                    float code = 1 + (t % 262144) * 32 + flags.applyAsInt(t) + ((t / 5625) % 2 == 1 ? 8388608 : 0);
                    float v = sig == 0 ? (float) (0.8 * Math.sin(t * 0.003)) : (float) n;
                    a[i] = code; a[675 + i] = code; b[i] = v; b[675 + i] = v; }
                ingest.invoke(model, a, b, sig, PanelCheck.NANOS); }
            PanelCheck.NANOS += (long) (675 / 48000.0 * 1e9); }
    }

    static String hexes(java.util.Set<Integer> s) {
        StringBuilder b = new StringBuilder("[");
        for (int v : s) b.append(b.length() > 1 ? " " : "").append(String.format("%06x", v));
        return b.append("]").toString();
    }

    static void run(File file) throws Throwable {
        Object[] dev = new Object[3];
        step("device read", () -> {
            VyR g = (VyR) (Object) jkG.upb().sxw(file);
            OnC d = OnC.sxw(g);
            dev[0] = d; dev[1] = d.fKj(); dev[2] = g;
            realm(d);
            ok(dev[1] instanceof RFi, "the device read by Bitwig's device reader into Bitwig's model (" + g.getClass().getName() + ")"); });
        if (!(dev[1] instanceof RFi c)) return;
        step("device panels", () -> {
            wAV main = c.sxw(0), big = c.sxw(1), inspector = c.sxw(2);
            ok(main != null && big != null && inspector != null, "three panels: Main, Maximized and Inspector");
            String getter = null;
            for (Method m : CbA.class.getMethods()) if (m.getParameterCount() == 0 && m.getReturnType() == wAV.class && m.invoke(c) == big) getter = m.getName();
            ok(getter != null, "Bitwig's model gives the Maximized panel as the device's maximized panel (JHy." + getter + "(), maximized_panel)");
            RangedValueTarget t = PanelCheck.target((opH) ((KDh) (Object) c).sxw("WINDOW", Object.class));
            ok(java.util.Arrays.asList(t.discreteValueNames()).equals(java.util.List.of("1/16", "1/8", "1/4", "1/2", "1 Bar", "2 Bars", "4 Bars"))
               && t.getCurrentValue() == 4, "Window as Bitwig reads it: " + java.util.Arrays.toString(t.discreteValueNames()) + ", starting at "
               + t.getPopupNotificationValueText() + " (" + t.getCurrentValue() + ")");
            for (String gone : new String[]{"TRIGGER", "MODE", "STEREO", "KEEP", "Y_AXIS_MODE", "Y_RANGE_LIN", "ZOOM_MODE", "WINDOW_BEATS", "WINDOW_HZ"}) {
                Object o = null; try { o = ((KDh) (Object) c).sxw(gone, Object.class); } catch (Throwable x) { }
                ok(o == null, gone + ": not in the device");
            } });

        java.util.Map<Integer, aRl> map = PanelCheck.factoryMap(); aRl original = map.get(1681); PanelCheck.Hooked hooked = new PanelCheck.Hooked(original);
        java.util.List<dws> items = new java.util.ArrayList<>(); java.util.List<dws> bigItems = new java.util.ArrayList<>();
        dws[] bigRoot = new dws[1];
        step("device items", () -> { map.put(1681, hooked);
            try {
                for (int pi = 0; pi < 3; pi++) {
                    long w = pi == 0 ? 85 * 6 : pi == 1 ? 1920 : 39 * 6, h = pi == 0 ? 53 * 6 : pi == 1 ? 1080 : 33 * 6;
                    long t0 = System.nanoTime();
                    aRf root = aRf.t3(c.sxw(pi)); root.a_(Ggd.sxw()); root.PDZ(Ggd.sxw()); root.sxw(0L, 0L, w, h); PanelCheck.layout(root);
                    long ms = (System.nanoTime() - t0) / 1000000;
                    int total = PanelCheck.census(root).values().stream().mapToInt(Integer::intValue).sum();
                    java.util.List<dws> found = PanelCheck.named(root, "nitro_panel_items.Scope");
                    String name = new String[]{"Main", "Maximized", "Inspector"}[pi];
                    ok(total > 3, name + ": built by Bitwig's factory, " + total + " widgets, laid out at " + w + "x" + h + ", " + ms + " ms");
                    if (pi == 2) { ok(found.isEmpty(), "Inspector: Window, Colour, On Reset and View, no scope (" + PanelCheck.census(root) + ")"); continue; }
                    ok(found.size() == 1, name + ": the scope item in its display, through the hook (" + found.size() + ")");
                    boolean inDisplay = found.stream().allMatch(x -> { try { return x.VWV(aPP.class) != null; } catch (Throwable e) { return false; } });
                    ok(inDisplay, name + ": each scope item sits in Bitwig's display (its range and margins)");
                    items.addAll(found);
                    if (pi == 1) { bigItems.addAll(found); bigRoot[0] = root; }
                }
            } finally { map.put(1681, original); } });
        if ("safety".equals(System.getProperty("tier"))) {   // check.py's safety tier: the panels built with the item (above), then the network
            step("device network", () -> {
                System.out.println("NETWORK device");
                try { new IxE((kuH) (Object) c).sxw(new java.util.ArrayList<MKE>()); ok(true, "Bitwig's network builder takes the device: no graph feedback"); }
                catch (Throwable t) { if (t instanceof InvocationTargetException i) t = i.getCause(); ok(false, "Bitwig's network builder refuses the device: " + t); }
                System.out.println("NETWORK END"); });
            ok(!PanelCheck.reported(), "nothing logged by the items");
            return;
        }
        // Real pixels: Bitwig's Oscilloscope device and ours painted by Bitwig's own code through its own Cairo renderer, under
        // the same theme; the display's colours sampled and compared.
        step("display pixels", () -> {
            File dir = new File(System.getProperty("pixels.dir", "pixels"));
            VyR bwg = (VyR) (Object) jkG.upb().sxw(new File(System.getProperty("installationRoot"), "Library/devices/Oscilloscope.bwdevice"));
            OnC bu = OnC.sxw(bwg); realm(bu);
            RFi bw = (RFi) bu.fKj();
            aRf theirs = built(bw, 0, 128 * 6, 53 * 6);
            PixelCheck.Picture theirPic = PixelCheck.paint(theirs, 128 * 6, 53 * 6, new File(dir, "bitwig-oscilloscope-main.png"));
            java.util.List<java.util.List<int[]>> b = displayColours("Bitwig's Oscilloscope, Main", theirs, theirPic);
            map.put(1681, hooked);
            java.util.List<java.util.List<int[]>> o, big;
            PixelCheck.Picture ourPic;
            try {
                aRf ours = built(c, 0, MAIN_W * 6, 53 * 6);
                ourPic = PixelCheck.paint(ours, MAIN_W * 6, 53 * 6, new File(dir, "beat-oscilloscope-main.png"));
                o = displayColours("Beat Oscilloscope, Main", ours, ourPic);
                aRf max = built(c, 1, 960, 540);
                big = displayColours("Beat Oscilloscope, big view", max, PixelCheck.paint(max, 960, 540, new File(dir, "beat-oscilloscope-big-view.png")));
            } finally { map.put(1681, original); }
            aRf bare = built(c, 0, MAIN_W * 6, 53 * 6);
            java.util.List<java.util.List<int[]>> n = displayColours("Beat Oscilloscope, Main, without Nitro: Panel Items", bare, PixelCheck.paint(bare, MAIN_W * 6, 53 * 6, new File(dir, "beat-oscilloscope-main-without-panel-items.png")));
            ok(!b.isEmpty() && !o.isEmpty() && !big.isEmpty() && !n.isEmpty(), "every panel painted, its displays found (Bitwig's " + b.size() + ", ours " + o.size() + ", big view " + big.size() + ", without the items " + n.size() + ")");
            if (b.isEmpty() || o.isEmpty() || big.isEmpty() || n.isEmpty()) return;
            // Bitwig's display that is shown: the one painted opaque (its Wide and Mini views share a place; one is hidden).
            java.util.List<int[]> ref = b.stream().filter(h -> h.get(0)[0] >>> 24 == 255).findFirst().orElse(b.get(0));
            int bg = ref.get(0)[0];
            int lum = ((bg >> 16 & 255) * 299 + (bg >> 8 & 255) * 587 + (bg & 255) * 114) / 1000;
            ok(lum < 40, "Bitwig's Oscilloscope's display background is black or nearly: " + PixelCheck.hex(bg) + " (luminance " + lum + " of 255)");
            for (String[] k : new String[][]{{"0", "in the chain"}, {"1", "in the big view"}, {"2", "without Nitro: Panel Items"}}) {
                java.util.List<java.util.List<int[]>> l = k[0].equals("0") ? o : k[0].equals("1") ? big : n;
                boolean same = l.stream().allMatch(h -> h.get(0)[0] == bg);
                ok(same, "our display's background " + k[1] + " is Bitwig's Oscilloscope's: " + PixelCheck.hex(l.get(0).get(0)[0]) + " against " + PixelCheck.hex(bg));
            }
            // The grid: the second most frequent colour of the display, Bitwig's lines.
            int grid = ref.stream().filter(e -> e[0] != bg && e[0] >>> 24 == 255).map(e -> e[0]).findFirst().orElse(bg);
            boolean lines = o.get(0).stream().anyMatch(e -> e[0] == grid) && big.get(0).stream().anyMatch(e -> e[0] == grid);
            ok(lines, "Bitwig's grid line colour " + PixelCheck.hex(grid) + " is drawn in ours, in the chain and the big view");
            // The bar under the display against Bitwig's control rows under its display: the bottom 5 cells inside the box.
            // (This renderer paints the display's own black but not the box's fill, so both show the same transparent ground;
            // the box itself, brightness 3 as Bitwig's, is structure.py's. What this proves: our bar paints nothing Bitwig's
            // rows don't, no button fill of its own.)
            java.util.List<int[]> ourBar = PixelCheck.histogram(ourPic, 12, 47 * 6, MAIN_W * 6 - 24, 5 * 6), theirRows = PixelCheck.histogram(theirPic, 12, 47 * 6, 128 * 6 - 24, 5 * 6);
            System.out.println("PIXELS Beat Oscilloscope, Main, the bar: " + PixelCheck.describe(ourBar, (MAIN_W * 6 - 24) * 30, 4));
            System.out.println("PIXELS Bitwig's Oscilloscope, Main, its control rows: " + PixelCheck.describe(theirRows, (128 * 6 - 24) * 30, 4));
            boolean opaque = ourBar.stream().anyMatch(e -> e[0] >>> 24 != 0 && theirRows.stream().noneMatch(t -> t[0] == e[0]));
            ok(ourBar.get(0)[0] == theirRows.get(0)[0] && !opaque,
               "the bar paints as Bitwig's Oscilloscope's control rows: the same ground " + PixelCheck.hex(ourBar.get(0)[0]) + " (Bitwig's " + PixelCheck.hex(theirRows.get(0)[0])
               + "), no colour of its own that Bitwig's rows don't have (no grey button: the drop-downs flat)"); });
        if (items.size() != 2) return;
        java.util.Set<Object> sources = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (dws w : items) sources.add(PanelCheck.field(w, "source"));
        Object source = PanelCheck.field(items.get(0), "source"), model = PanelCheck.field(source, "model");
        Object[] atoms = (Object[]) PanelCheck.field(source, "atoms");
        ok(sources.size() == 1, "one history for the device, shared by the scope in the chain and in the big view (" + sources.size() + ")");
        ok(atoms.length == 16, "the item is bound to the device's 16 oscilloscope atoms (" + atoms.length + ", " + atoms[0].getClass().getName() + ")");
        boolean params = PanelCheck.field(source, "window") != null && PanelCheck.field(source, "update") != null
                         && PanelCheck.field(source, "windows") != null;
        for (String n : new String[]{"sync", "beats", "hz", "time", "stereo", "keep"}) params &= PanelCheck.field(source, n) == null;
        ok(params, "the item is bound to the device's Window (its seven choices) and On Reset (WINDOW, ON_RESET), nothing else");
        // On Reset as a fresh insert has it: Clear, and the item reads it as Clear (update off).
        RangedValueTarget onReset = PanelCheck.target((opH) ((KDh) (Object) c).sxw("ON_RESET", Object.class));
        Method flag = source.getClass().getDeclaredMethod("flag", PanelCheck.field(source, "update").getClass()); flag.setAccessible(true);
        boolean updateOff = !(boolean) flag.invoke(source, PanelCheck.field(source, "update"));
        onReset.setCurrentValue(1); boolean updateOn = (boolean) flag.invoke(source, PanelCheck.field(source, "update")); onReset.setCurrentValue(0);
        ok(java.util.Arrays.asList(onReset.discreteValueNames()).equals(java.util.List.of("Clear", "Update")) && onReset.getCurrentValue() == 0 && updateOff && updateOn,
           "On Reset as a fresh insert has it: " + java.util.Arrays.toString(onReset.discreteValueNames()) + ", at Clear; the item reads Clear as off, Update as on");
        // Window as a fresh insert has it: 1 Bar once the panels are built and their scope items made (nothing on the way sets it).
        RangedValueTarget fresh = PanelCheck.target((opH) ((KDh) (Object) c).sxw("WINDOW", Object.class));
        ok(fresh.getCurrentValue() == 4, "Window as a fresh insert has it, with its panels built and its scope items made: "
           + fresh.getPopupNotificationValueText());
        // The item's window in seconds from the choice: no project here, so its fallbacks (120 BPM, a bar of 4 beats).
        Method seconds = source.getClass().getDeclaredMethod("seconds"); seconds.setAccessible(true);
        step("the window in seconds", () -> {
            double[] want = {0.125, 0.25, 0.5, 1, 2, 4, 8}; boolean all = true; StringBuilder got = new StringBuilder();
            for (int i = 0; i < 7; i++) { fresh.setCurrentValue(i); double sec = (double) seconds.invoke(source); all &= Math.abs(sec - want[i]) < 1e-9; got.append(sec).append(' '); }
            fresh.setCurrentValue(4);
            ok(all, "the item's window follows Window: 1/16 to 4 Bars at 120 BPM in 4/4 give " + got.toString().trim() + " s"); });
        // The wheel does nothing to the scope (0.9): every scope item leaves it to Bitwig, and a wheel over one leaves Window as
        // it was (the item's handler is Bitwig's own, not one that steps Window).
        step("the wheel", () -> {
            boolean allOff = true; for (dws w : items) allOff &= (boolean) PanelCheck.field(w, "wheelOff");
            Method handler = null;
            dws big0 = bigItems.get(0);
            for (Method m : big0.getClass().getDeclaredMethods()) { Class<?>[] q = m.getParameterTypes(); if (q.length == 4 && q[0] == double.class && q[1] == double.class && m.getReturnType() != void.class) handler = m; }
            double before = fresh.getCurrentValue(); String got;
            try { handler.setAccessible(true); Object h = handler.invoke(big0, 10.0, 10.0, null, null); got = h == null ? "none" : h.getClass().getName(); }
            catch (InvocationTargetException e) { got = "Bitwig's (" + e.getCause().getClass().getSimpleName() + " on an empty event)"; }
            ok(allOff && !got.contains("nitro_panel_items") && fresh.getCurrentValue() == before,
               "the wheel: left to Bitwig by the scope in the chain and in the big view (handler " + got + "), Window unchanged at " + fresh.getPopupNotificationValueText()); });
        boolean colours = true; for (dws w : items) colours &= (int) PanelCheck.field(w, "colour1") == 1 && (int) PanelCheck.field(w, "colour2") == 1;
        ok(colours, "the item draws in Bitwig's Oscilloscope device's theme colour 1 (its orange)");

        // Colour (0.9): as a fresh insert has it, saved with the device through Bitwig's own writer and read back, and what
        // the item draws in.
        RangedValueTarget colourT = PanelCheck.target((opH) ((KDh) (Object) c).sxw("COLOUR", Object.class));
        step("colour", () -> {
            ok(java.util.Arrays.asList(colourT.discreteValueNames()).equals(java.util.List.of("Red", "Orange", "Yellow", "Lime", "Green", "Mint", "Turquoise", "Blue", "Purple", "White"))
               && colourT.getCurrentValue() == 1,
               "Colour as Bitwig reads it: " + java.util.Arrays.toString(colourT.discreteValueNames()) + ", a fresh insert at " + colourT.getPopupNotificationValueText());
            colourT.setCurrentValue(7);
            byte[] bytes = jkG.upb().PDZ(dev[2]);
            VyR back = (VyR) jkG.upb().sxw(bytes); OnC db = OnC.sxw(back); realm(db);
            RangedValueTarget reread = PanelCheck.target((opH) ((KDh) (Object) db.fKj()).sxw("COLOUR", Object.class));
            double again = reread.getCurrentValue();
            colourT.setCurrentValue(1);
            ok(again == 7, "Colour set to Blue, the device written by Bitwig's writer (" + bytes.length + " bytes) and read back: " + reread.getPopupNotificationValueText());
            Method pal = source.getClass().getDeclaredMethod("paletteColour", int.class); pal.setAccessible(true);
            int orange = (int) pal.invoke(source, -1); colourT.setCurrentValue(7); int blue = (int) pal.invoke(source, -1); colourT.setCurrentValue(1);
            ok(orange == 1 && blue == 4 && java.util.Arrays.equals((int[]) PanelCheck.field(source, "palette"), new int[]{0, 1, 2, 9, 3, 10, 11, 4, 5, 6}),
               "the item reads Colour through Bitwig's display colours in their own order: Orange is display colour " + orange + ", Blue " + blue); });

        // The big view, painted on a counting canvas: the scope item's own paint, the linear display's.
        dws lin = bigItems.get(0);
        Method own = null; for (Method m : lin.getClass().getDeclaredMethods()) if (m.getParameterCount() == 1 && m.getParameterTypes()[0] == mew.class) own = m;
        own.setAccessible(true); final Method paint = own;
        java.util.function.ToIntFunction<dws> rects = w -> { int[] n = {0}; mew g = (mew) Proxy.newProxyInstance(mew.class.getClassLoader(), new Class<?>[]{mew.class}, (px, m, x) -> { if (m.getParameterCount() == 4 && m.getParameterTypes()[0] == double.class) n[0]++; return PanelCheck.def(m.getReturnType()); });
            try { paint.invoke(w, g); } catch (Throwable t) { throw new RuntimeException(t); } return n[0]; };
        java.util.function.LongToIntFunction bars = t -> (t >= 24000 ? 1 : 0) + (t >= 114000 ? 1 : 0) + (1 << 3);   // signal 1 drawn
        // The colours a paint draws with (RGB, the alpha left out): every argument of the canvas's colour type.
        Method colourOf = method(lin, "colour");
        Class<?> colourType = colourOf.getReturnType();
        java.lang.reflect.Field argb = null; for (java.lang.reflect.Field f : colourType.getDeclaredFields()) if (f.getType() == int.class && !Modifier.isStatic(f.getModifiers())) argb = f;
        argb.setAccessible(true); final java.lang.reflect.Field packed = argb;
        java.util.function.ToIntFunction<Object> rgb = col -> { try { return packed.getInt(col) & 0xFFFFFF; } catch (Throwable t) { throw new RuntimeException(t); } };
        java.util.function.IntUnaryOperator theme = id -> { try { return rgb.applyAsInt(colourOf.invoke(lin, null, id)); } catch (Throwable t) { throw new RuntimeException(t); } };
        java.util.function.Function<dws, java.util.Set<Integer>> drawnIn = w -> { java.util.Set<Integer> out = new java.util.TreeSet<>();
            mew g = (mew) Proxy.newProxyInstance(mew.class.getClassLoader(), new Class<?>[]{mew.class}, (px, m, x) -> { if (x != null) for (Object o : x) if (colourType.isInstance(o)) out.add(rgb.applyAsInt(o)); return PanelCheck.def(m.getReturnType()); });
            try { paint.invoke(w, g); } catch (Throwable t) { throw new RuntimeException(t); } return out; };
        step("big view", () -> {
            ok(rects.applyAsInt(lin) == 0, "the big view before any frame: nothing drawn");
            feedDevice(model, 0, 240000, bars);   // (what the device sends: signal 2 its transport count)
            lin.sxw(0L, 0L, 1880L, 1000L);
            int n = rects.applyAsInt(lin);
            ok(n > 1880 && !PanelCheck.reported(), "the big view at 1880 px draws the sweep across the width (" + n + " rectangles)");
            // Colour reaches the chain's scope and the big view's: Orange as inserted, Blue once chosen.
            dws chain = null; for (dws w : items) if (!bigItems.contains(w)) chain = w;
            chain.sxw(0L, 0L, 480L, 200L);
            java.util.Set<Integer> o1 = drawnIn.apply(lin), o2 = drawnIn.apply(chain);
            colourT.setCurrentValue(7); java.util.Set<Integer> b1 = drawnIn.apply(lin), b2 = drawnIn.apply(chain); colourT.setCurrentValue(1);
            int orange = theme.applyAsInt(1), blue = theme.applyAsInt(4);
            ok(orange != blue && o1.equals(java.util.Set.of(orange)) && o2.equals(java.util.Set.of(orange)) && b1.equals(java.util.Set.of(blue)) && b2.equals(java.util.Set.of(blue)),
               String.format("Colour reaches the trace in the chain and the big view: Orange draws %06x only (big view %s, chain %s); Blue %06x only (big view %s, chain %s)",
                             orange, hexes(o1), hexes(o2), blue, hexes(b1), hexes(b2))); });
        step("big view cost", () -> {
            for (long[] s : new long[][]{{480, 200}, {940, 500}, {1880, 1000}, {2520, 1350}, {3800, 2050}}) {
                lin.sxw(0L, 0L, s[0], s[1]);
                mew g = (mew) Proxy.newProxyInstance(mew.class.getClassLoader(), new Class<?>[]{mew.class}, (px, m, x) -> PanelCheck.def(m.getReturnType()));
                for (int i = 0; i < 50; i++) paint.invoke(lin, g);
                long best = Long.MAX_VALUE;
                for (int r = 0; r < 5; r++) { long t0 = System.nanoTime(); for (int i = 0; i < 20; i++) paint.invoke(lin, g); best = Math.min(best, System.nanoTime() - t0); }
                System.out.println(String.format("COST device: the scope item at %dx%d px" + (s[0] == 480 ? " (its place in the chain)" : " (the big view)") + ", two signals, a 1.875 s window: %d rectangles, %.3f ms per paint through a counting canvas (Java side)",
                                                 s[0], s[1], rects.applyAsInt(lin), best / 20 / 1e6));
            }
            ok(!PanelCheck.reported(), "no failures logged by the items"); });
        // Other instances (0.8): the device as the scanner sees it, SOURCES and VIEW as Bitwig reads them, the selection
        // saved through Bitwig's own array class and read back, two instances drawn in Lanes and in Overlay, and a viewed
        // instance deleted. The scanner's walk of a real project, the title bar and the menu need Bitwig itself.
        step("other instances", () -> {
            OnC d = (OnC) dev[0];
            java.util.UUID type = java.util.UUID.fromString("6d41232d-e266-40cf-ab2e-56ee4b330783");
            ok(type.equals(d.Zsc().oUy()), "the device's type UUID as Bitwig reads it (AxS.AVR().Hnt()) is the file's device_uuid: " + d.Zsc().oUy());
            Class<?> inst = Class.forName("patchbay.mods.nitro_panel_items.Instances", true, lin.getClass().getClassLoader());
            Method idOf = null, typeOf = null; for (Method m : inst.getDeclaredMethods()) { if (m.getName().equals("idOf")) idOf = m; if (m.getName().equals("typeOf")) typeOf = m; }
            idOf.setAccessible(true); typeOf.setAccessible(true);
            java.util.UUID selfId = (java.util.UUID) idOf.invoke(null, c), selfType = (java.util.UUID) typeOf.invoke(null, c);
            ok(selfId != null && selfId.equals(d.i()) && type.equals(selfType),
               "the item finds its own device from its contents: instance ID " + selfId + " (Dgc.kFU()), type " + selfType);
            VyR g2 = (VyR) (Object) jkG.upb().sxw(file); OnC d2 = OnC.sxw(g2); realm(d2);
            ok(d2.i() != null && !d2.i().equals(d.i()), "a second read of the file is a second instance: its own instance ID (" + d2.i() + ")");
            // SOURCES and VIEW as Bitwig reads them.
            Object arr = ((KDh) (Object) c).sxw("SOURCES", Object.class);
            float[] empty = arr instanceof cN3 w ? w.cyM() : null;
            boolean zeros = empty != null && empty.length == 48; if (zeros) for (float f : empty) zeros &= f == 0;
            ok(zeros, "SOURCES as Bitwig's reader gives it: Bitwig's float array (" + (arr == null ? null : arr.getClass().getName()) + "), 48 floats, all empty");
            RangedValueTarget view = PanelCheck.target((opH) ((KDh) (Object) c).sxw("VIEW", Object.class));
            ok(java.util.Arrays.asList(view.discreteValueNames()).equals(java.util.List.of("Lanes", "Overlay")) && view.getCurrentValue() == 0,
               "View as Bitwig reads it: " + java.util.Arrays.toString(view.discreteValueNames()) + ", at " + view.getPopupNotificationValueText());
            // Only the big view's item is a viewer; the item is a title-bar widget (aBr) Bitwig's window looks for.
            boolean chainNot = true; for (dws w : items) if (!bigItems.contains(w)) chainNot &= PanelCheck.field(w, "picks") == null;
            ok(PanelCheck.field(lin, "picks") == arr && PanelCheck.field(lin, "view") != null && chainNot && lin instanceof aCl,
               "the big view's item reads SOURCES and View (the chain's does not), and is a title-bar widget for its window (" + aCl.class.getName() + ")");
            // The selection through Bitwig's array class: saved, read back by the item.
            Method save = method(lin, "save"), saved = method(lin, "saved"), sync = method(lin, "sync");
            save.invoke(lin, java.util.List.of(d2.i()));
            float[] written = ((cN3) arr).cyM();
            ok(java.util.List.of(d2.i()).equals(saved.invoke(lin)) && written[0] != 0 && written[6] == 0,
               "a choice saved through Bitwig's own array edits (begin, set, apply, end) reads back: " + saved.invoke(lin));
            // Two instances: the project as the scanner would give it (this device, then the second).
            Class<?> ic = Class.forName("patchbay.mods.nitro_panel_items.Instances$Instance", true, inst.getClassLoader());
            java.lang.reflect.Constructor<?> k = ic.getDeclaredConstructors()[0]; k.setAccessible(true);
            Object me = k.newInstance(selfId, c, "track 1", "Drums", null), other = k.newInstance(d2.i(), d2.fKj(), "track 2", "Bass", null);
            java.util.List<?> viewed = (java.util.List<?>) PanelCheck.field(lin, "viewed");
            sync.invoke(lin, java.util.List.of(me, other), selfId);
            ok(viewed.size() == 1, "the saved instance is shown: " + viewed.size() + " viewed");
            if (viewed.size() != 1) return;
            Object src2 = PanelCheck.field(viewed.get(0), "source");
            ok(src2 != source && PanelCheck.field(src2, "owner") == d2.fKj(), "its own source, opened from the second device's contents");
            // Both histories fed together, as Bitwig hands both over: the same samples at the same moments, ending now (the item
            // lines the two up from the resets they share, near where their clocks place them).
            // Syncing up (0.9.0-dev.6): the viewed lane, opened but not lined up yet, is greyed; once lined up, not.
            feedDevice(model, 0, 2000, bars);
            lin.sxw(0L, 0L, 1880L, 1000L);
            java.util.Set<Integer> waitingColours = drawnIn.apply(lin);
            int greyRgb = theme.applyAsInt(13);
            PanelCheck.NANOS = System.nanoTime() - (long) (240000 / 48000.0 * 1e9);
            long start = PanelCheck.NANOS;
            feedDevice(model, 0, 240000, bars);
            PanelCheck.NANOS = start;
            feedDevice(PanelCheck.field(src2, "model"), 0, 240000, bars);
            lin.sxw(0L, 0L, 1880L, 1000L);
            int lanes = rects.applyAsInt(lin);
            java.util.Set<Integer> alignedColours = drawnIn.apply(lin);
            ok(waitingColours.contains(greyRgb) && !alignedColours.contains(greyRgb),
               String.format("syncing up: the viewed lane greyed (%06x) while it isn't lined up (%s), not once it is (%s)", greyRgb, hexes(waitingColours), hexes(alignedColours)));
            view.setCurrentValue(1); int overlay = rects.applyAsInt(lin); view.setCurrentValue(0);
            boolean overlayRead = false; view.setCurrentValue(1); overlayRead = (boolean) method(lin, "overlay").invoke(lin); view.setCurrentValue(0);
            ok(lanes > 0 && overlay > 0 && overlayRead && !PanelCheck.reported(),
               "two instances drawn: Lanes " + lanes + " rectangles, Overlay " + overlay + " (against this device alone below); View at Overlay reads as Overlay");
            // Each instance in its own Colour, in Lanes and Overlay: the viewed one's read from its own parameter.
            RangedValueTarget colour2 = PanelCheck.target((opH) ((KDh) (Object) d2.fKj()).sxw("COLOUR", Object.class));
            colourT.setCurrentValue(7); colour2.setCurrentValue(4);
            java.util.Set<Integer> inLanes = drawnIn.apply(lin); view.setCurrentValue(1); java.util.Set<Integer> inOverlay = drawnIn.apply(lin); view.setCurrentValue(0);
            colour2.setCurrentValue(1); java.util.Set<Integer> defaults = drawnIn.apply(lin); colourT.setCurrentValue(1);
            java.util.Set<Integer> both = java.util.Set.of(theme.applyAsInt(4), theme.applyAsInt(3));
            ok(inLanes.equals(both) && inOverlay.equals(both) && defaults.equals(java.util.Set.of(theme.applyAsInt(4), theme.applyAsInt(1))),
               String.format("each instance in its own Colour: this one Blue, the viewed one Green, in Lanes %s and Overlay %s; the viewed one back at Orange: %s",
                             hexes(inLanes), hexes(inOverlay), hexes(defaults)));
            // Labels are on the instances: the menu's rows.
            ok(java.util.List.of("Bass").equals(method(lin, "rowLabels").invoke(lin)) && (boolean) method(lin, "chosen").invoke(lin, 0),
               "the menu's rows: the other instance by its track's name, ticked");
            method(lin, "toggle").invoke(lin, 0);
            ok(((java.util.List<?>) saved.invoke(lin)).isEmpty() && ((cN3) arr).cyM()[0] == 0, "a click on a ticked row unticks it, saved");
            sync.invoke(lin, java.util.List.of(me, other), selfId);
            ok(viewed.isEmpty(), "unticked: no longer shown");
            method(lin, "toggle").invoke(lin, 0);
            sync.invoke(lin, java.util.List.of(me, other), selfId);
            ok(viewed.size() == 1, "ticked again: shown");
            // The viewed instance deleted: gone from the scan, dropped, nothing crashes; still saved (undo brings it back).
            sync.invoke(lin, java.util.List.of(me), selfId);
            int alone = rects.applyAsInt(lin);
            ok(viewed.isEmpty() && java.util.List.of(d2.i()).equals(saved.invoke(lin)) && alone > 0 && !PanelCheck.reported(),
               "the viewed instance deleted: dropped from the view (" + alone + " rectangles, this device alone), still saved, nothing logged");
            ok(lanes > 1.9 * alone && overlay > 1.9 * alone,
               "two instances each drew their own sweep: Lanes " + lanes + " and Overlay " + overlay + " rectangles, about twice this device alone (" + alone + ")");
            sync.invoke(lin, java.util.List.of(me, other), selfId);
            ok(viewed.size() == 1, "and back (undo): shown again");
            save.invoke(lin, java.util.List.of());
            sync.invoke(lin, java.util.List.of(me, other), selfId); });
        // The menu, clicked as Bitwig clicks a menu row: the row's own activation (dKG.emh(), 6.1.7 mYH()), which runs the
        // row's action and then flips the row's own tick. Built in Bitwig's popup menu (dKW.FzB, 6.1.7 dMt.MgQ), for the
        // title bar's button and for the scope's right-click.
        step("menu clicks", () -> {
            OnC d = (OnC) dev[0];
            VyR g3 = (VyR) (Object) jkG.upb().sxw(file); OnC d3 = OnC.sxw(g3); realm(d3);
            Class<?> ic = Class.forName("patchbay.mods.nitro_panel_items.Instances$Instance", true, lin.getClass().getClassLoader());
            java.lang.reflect.Constructor<?> k = ic.getDeclaredConstructors()[0]; k.setAccessible(true);
            Object me = k.newInstance(d.i(), c, "track 1", "Drums", null), other = k.newInstance(d3.i(), d3.fKj(), "track 2", "Snare", null);
            Method save = method(lin, "save"), saved = method(lin, "saved"), sync = method(lin, "sync");
            RangedValueTarget view = PanelCheck.target((opH) ((KDh) (Object) c).sxw("VIEW", Object.class));
            for (String path : new String[]{"title bar", "right-click"}) {
                save.invoke(lin, java.util.List.of()); view.setCurrentValue(0);
                sync.invoke(lin, java.util.List.of(me, other), d.i());
                int[] seen = new int[1];
                java.util.function.Supplier<java.util.List<dLw>> rows = () -> {
                    try {
                        dMg menu = dMg.upb(lin);
                        if (path.equals("title bar")) method(lin, "fill").invoke(lin, menu);
                        else { Method r = null; for (Method m : lin.getClass().getDeclaredMethods()) { Class<?>[] p = m.getParameterTypes(); if (p.length == 4 && p[0] == dMg.class && p[1] == double.class) r = m; }
                               r.setAccessible(true); r.invoke(lin, menu, 10.0, 10.0, null); }
                        java.util.List<dws> all = new java.util.ArrayList<>(); PanelCheck.all(menu, dLw.class, all);
                        java.util.List<dLw> out = new java.util.ArrayList<>(); for (dws w : all) out.add((dLw) w); seen[0] = out.size(); return out.size() > 1 ? out.subList(out.size() - 1, out.size()) : out;
                    } catch (Throwable t) { throw new RuntimeException(t); } };
                java.util.List<dLw> r1 = rows.get();
                // Only the other instances (no Lanes or Overlay: View is the Inspector's): the title bar's menu has the one row,
                // and on the right-click the last row, after Bitwig's, is the instance (the click below ticks it).
                ok(r1.size() == 1 && (!path.equals("title bar") || seen[0] == 1), path + ": the menu's checkable rows: only the other instance, last ("
                   + seen[0] + " checkable rows in all)");
                if (r1.size() != 1) continue;
                r1.get(0).E1x(); // a click on the instance's row
                ok(java.util.List.of(d3.i()).equals(saved.invoke(lin)), path + ": a click on the instance's row, through Bitwig's row activation, ticks it: saved " + saved.invoke(lin));
                rows.get().get(0).E1x();
                ok(((java.util.List<?>) saved.invoke(lin)).isEmpty(), path + ": a second click unticks it: saved " + saved.invoke(lin));
            }
            // View, through the Inspector's parameter: the item draws Overlay at its second choice, Lanes at its first.
            Method overlay = method(lin, "overlay");
            view.setCurrentValue(1);
            boolean o1 = (Boolean) overlay.invoke(lin);
            view.setCurrentValue(0);
            boolean o2 = (Boolean) overlay.invoke(lin);
            ok(o1 && !o2, "View through its parameter: Overlay draws overlaid (" + o1 + "), Lanes in lanes (" + !o2 + ")");
            save.invoke(lin, java.util.List.of()); view.setCurrentValue(0);
            ok(!PanelCheck.reported(), "menu clicks: nothing logged by the items"); });
        step("device network", () -> {
            System.out.println("NETWORK device");
            try { new IxE((kuH) (Object) c).sxw(new java.util.ArrayList<MKE>()); ok(true, "Bitwig's network builder takes the device: no graph feedback"); }
            catch (Throwable t) { if (t instanceof InvocationTargetException i) t = i.getCause(); ok(false, "Bitwig's network builder refuses the device: " + t); }
            System.out.println("NETWORK END"); });
    }
}
