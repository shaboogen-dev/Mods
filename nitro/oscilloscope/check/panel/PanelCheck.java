import com.bitwig.graphics.mew; import com.bitwig.flt.document.core.master.device.kuH; import com.bitwig.ramona.core.Myd; import com.bitwig.ramona.expression.eval.h1p; import com.bitwig.base.geom.DoubleRectangle; import java.io.*; import com.bitwig.ramona.core.BCN; import com.bitwig.ramona.core.hjh; import com.bitwig.flt.document.core.master.device.OnC; import com.bitwig.flt.document.core.master.device.Uek; import com.bitwig.flt.document.core.master.device.uGQ; import com.bitwig.base.geom.PPh; import com.bitwig.ramona.core.fIB; import com.bitwig.ramona.core.TBX; import com.bitwig.ramona.core.znd; import com.bitwig.ramona.core.PBA; import com.bitwig.ramona.core.voa; import com.bitwig.flt.document.core.master.device.A1A; import com.bitwig.flt.document.core.master.device.mcM; import com.bitwig.flt.document.core.master.device.VyR; import com.bitwig.flt.document.core.master.nk; import com.bitwig.ramona.core.hjh; import com.bitwig.flt.document.core.master.device.uGQ; import com.bitwig.flt.document.core.master.device.Uek; import com.bitwig.flt.document.core.master.device.OnC; import com.bitwig.flt.control_surface.values.RangedValueTarget;
import java.io.*; import com.bitwig.ramona.core.BCN; import com.bitwig.ramona.core.fIB; import com.bitwig.ramona.core.TBX; import com.bitwig.ramona.core.znd; import com.bitwig.ramona.core.PBA; import com.bitwig.ramona.core.voa; import com.bitwig.flt.document.core.master.device.A1A; import com.bitwig.flt.document.core.master.device.mcM; import com.bitwig.flt.document.core.master.device.VyR; import com.bitwig.flt.document.core.master.nk; import com.bitwig.ramona.core.hjh; import com.bitwig.flt.document.core.master.device.uGQ; import com.bitwig.flt.document.core.master.device.Uek; import com.bitwig.flt.document.core.master.device.OnC; import com.bitwig.flt.control_surface.values.RangedValueTarget;
import com.bitwig.flt.control_surface.values.ValueAtomParameterTarget;
import java.lang.reflect.*;
import com.bitwig.flt.document.file.jkG;
import com.bitwig.flt.file.format.FloatDocumentRelatedFileFormat;

/**
 * Offline test of Oscilloscope+'s panels on Bitwig 6.1.10's objects (check/check.py runs it). Reads a Grid test device into
 * Bitwig's document model, swaps Bitwig's own Oscilloscope into slot 1 and builds its panel and Inspector with Bitwig's
 * panel factory, then swaps Oscilloscope+ in and builds its panel, Inspector and Embed panel the same way (laid out and
 * painted on a counting canvas), and runs Bitwig's network builder on the device with Oscilloscope+ in it. The face must
 * build Bitwig's Oscilloscope's widgets plus the two scope markers (Bitwig's own empty groups without the framework), the
 * Inspector the same plus Keep Previous Trace and the window. Then Framework: Nitro Devices' scope item, through its hook
 * on the factory (prepared for 6.1.10 by Patchbay), in every display: bound to the 16 atoms and the five parameters, fed a
 * history, painted, zoomed through Bitwig's parameters. Read-only: nothing is written outside its work folder.
 */
public class PanelCheck {
    static boolean call(String cls, Object dga) {
        try {
            Class<?> c = Class.forName(cls);
            for (Method m : c.getDeclaredMethods())
                if (Modifier.isStatic(m.getModifiers()) && m.getParameterCount() == 1 && m.getParameterTypes()[0] == dga.getClass() && m.getReturnType() == void.class) {
                    m.setAccessible(true); m.invoke(null, dga); return true;
                }
            return false;
        } catch (Throwable t) { last = cls + ": " + (t instanceof InvocationTargetException ? t.getCause() : t); return false; }
    }
    interface Run { void run() throws Throwable; }
    static bjJ T; static OnC D; static uGQ G; static H3N K; static dgS DOC; static int CH, EV, REBINDS, REC; static boolean PENDING; static String LOG = "";
    static Object A0; static opH BOUND; static final java.util.LinkedHashMap<Object, String> ATOMS = new java.util.LinkedHashMap<>();
    static final String P = "CONTENTS/MODULES/1/CONTENTS/ATTACK";
    static String h(Object o) { if (o == null) return "null"; if (o instanceof String s) return s; return ATOMS.computeIfAbsent(o, k -> "atom" + (ATOMS.size() + 1)); }
    static Object at(String p) { try { return ((KDh) (Object) D).sxw(p, Object.class); } catch (Throwable t) { return t.getClass().getSimpleName(); } }
    static final BVh VL = e -> EV++;
    static RangedValueTarget target(opH w) throws Throwable {
        String cn = "com.bitwig.flt.control_surface.values." + (w instanceof mTC ? "Decimal" : w instanceof Jzi ? "Boolean" : w instanceof dwK ? "Indexed" : "Integer") + "ValueAtomValueTarget";
        Constructor<?> k = Class.forName(cn).getDeclaredConstructors()[0]; k.setAccessible(true); return (RangedValueTarget) k.newInstance(w);
    }
    static void rebind() { try { PENDING = false; REBINDS++; if (BOUND instanceof hjh y && y.M_()) LOG += "(old disposed at rebind) "; Object o = at(P); opH n = o instanceof opH w ? w : null; if (n == BOUND) return;
        if (BOUND != null) target(BOUND).getValueChangedEventSource().removeListener(VL); BOUND = n; if (n != null) target(n).getValueChangedEventSource().addListener(VL); } catch (Throwable t) { System.out.println("rebind " + t); } }
    static int listeners(Object atom) throws Throwable { int n = 0; for (Class<?> c = atom.getClass(); c != null; c = c.getSuperclass()) for (Field f : c.getDeclaredFields()) if (!Modifier.isStatic(f.getModifiers()) && f.getType() == xKW.class) { f.setAccessible(true); if (f.get(atom) instanceof xKW l) n += l.getListenerCount(); } return n; }
    static void step(String name, Run r) throws Throwable {
        java.util.concurrent.CountDownLatch l = new java.util.concurrent.CountDownLatch(1); Throwable[] x = {null};
        T.asyncExec(() -> { try { r.run(); } catch (Throwable t) { x[0] = t instanceof InvocationTargetException i ? i.getCause() : t; } });
        for (int i = 0; i < 3; i++) { java.util.concurrent.CountDownLatch q = new java.util.concurrent.CountDownLatch(1); T.asyncExec(q::countDown); q.await(20, java.util.concurrent.TimeUnit.SECONDS); }
        if (x[0] != null) { System.out.println("  " + name + " THREW " + x[0]); StackTraceElement[] st = x[0].getStackTrace(); for (int i = 0; i < Math.min(10, st.length); i++) System.out.println("      at " + st[i]); }
        T.asyncExec(() -> { try { report(name); } catch (Throwable t) { System.out.println(" report " + t); } l.countDown(); });
        if (!l.await(20, java.util.concurrent.TimeUnit.SECONDS)) System.out.println("  TIMEOUT " + name);
    }
    static void report(String name) throws Throwable {
        Object a = at(P); String mods = ""; for (Object m : G.beK()) mods += names.getOrDefault(((Uek) m).voz().cyM().toString(), "?") + "#" + Integer.toHexString(System.identityHashCode(m)).substring(0, 3) + " ";
        String ls = ""; for (Object o : ATOMS.keySet()) if (o instanceof hjh y) ls += ATOMS.get(o) + ":" + (y.M_() ? "disposed" : (y.bkj() ? "in" : "out")) + "/" + listeners(o) + "L ";
        if (true) return; System.out.println("[" + name + "] modules " + mods + "\n     path " + h(a) + " bound " + h(BOUND) + (BOUND == null ? "" : String.format(" norm %.3f text %s", target(BOUND).getCurrentNormalizedValue(), BOUND.rrw())) + " (in module " + (a instanceof hjh ya && ya.FUU(Uek.class) == G.t3(1)) + ") | stored knob " + h(K.sxw()) + " | modules_changed " + CH + " seen " + LOG + "| rebinds " + REBINDS + " value events " + EV + " recreate events " + REC + " | " + ls);
        CH = 0; LOG = ""; EV = 0; REC = 0; REBINDS = 0;
    }
    static final java.util.Map<String, String> names = java.util.Map.of("5b7ab937-4f09-41fc-a379-983fb597b2ff", "AD", "7e09068b-fee5-457e-afe4-7017661ebbd3", "ADSR", "4ae6d37a-5412-4691-aa8b-261e94e60c59", "Saw", "9eaf8e7d-b8f7-4134-85c1-c7c77dd9fe92", "AR");
    static File FILE; static Izn NOTES, PITCHES;
    static String arr(Izn a, int n) { float[] v = a.cyM(); StringBuilder s = new StringBuilder(); for (int i = 0; i < n; i++) s.append(String.format("%.4f ", v[i])); return s.toString(); }
    static void show(String w) { System.out.println("  " + w + ": NOTES " + arr(NOTES, 8) + "| PITCHES " + arr(PITCHES, 8)); }
    static void reload() throws Throwable {
        Method sv = null; for (Method m : OnC.class.getMethods()) if (m.getParameterCount() == 1 && m.getParameterTypes()[0] == PMv.class && m.getName().equals("sxw") && m.getReturnType() == XDY.class) sv = m; Object pr = sv.invoke(D, new PMv((A1A) (Object) D));
        VyR g2 = (VyR) (Object) jkG.upb().sxw(FILE);
        OnC d2 = OnC.sxw(g2);
        H3N k = null; for (Object o : ((zD3) ((EaV) d2.fKj()).sxw(0).VWV()).sxw()) if (o instanceof H3N v) k = v;
        Object before = ((KDh) (Object) d2).sxw(P, Object.class);
        System.out.println("  fresh device: stored knob follows path " + (k.sxw() == before));
        Method ap = null; for (Method m : OnC.class.getMethods()) if (m.getName().equals("sxw") && m.getParameterCount() == 2 && m.getParameterTypes()[0] == XDY.class && m.getParameterTypes()[1] == QR.class) ap = m; ap.invoke(d2, pr, new QR((A1A) (Object) d2, "", false));
        uGQ g = (uGQ) ((KDh) (Object) d2).sxw("CONTENTS/MODULES", Object.class);
        Object after = ((KDh) (Object) d2).sxw(P, Object.class);
        System.out.println("  after the saved state: module 1 " + names.get(((Uek) g.t3(1)).voz().cyM().toString()) + ", stored knob follows path " + (k.sxw() == after) + ", path still the built-in atom " + (before == after) + ", value " + ((opH) after).rrw());
    }
    static void tx(String n, Run r) throws Throwable { Method b = BCN.class.getDeclaredMethod("sxw", String.class, fIB[].class); b.setAccessible(true); Method x = BCN.class.getDeclaredMethod("uUm"); x.setAccessible(true); System.out.println("  tx begin " + b.invoke(G, n, new fIB[0])); try { r.run(); } finally { x.invoke(G); } }
    static void swapTo(String uuid) throws Throwable { Uek cur = (Uek) G.t3(1), nw = Uek.KvU(java.util.UUID.fromString(uuid)); Method m = uGQ.class.getDeclaredMethod("sxw", Uek.class, Uek.class); m.setAccessible(true); m.invoke(G, cur, nw); }
    static Object alloc(String c) throws Throwable { Field u = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe"); u.setAccessible(true); return ((sun.misc.Unsafe) u.get(null)).allocateInstance(Class.forName(c)); }
    static void set(Object o, Class<?> c, String f, Object v) throws Throwable { Field q = c.getDeclaredField(f); q.setAccessible(true); q.set(o, v); }
    static void layout(dws w) throws Throwable { Method m = dws.class.getDeclaredMethod("iL_"); m.setAccessible(true); try { m.invoke(w); } catch (InvocationTargetException e) { System.out.println("    layout of " + w.getClass().getSimpleName() + ": " + e.getCause()); } for (int i = 0; i < w.mg(); i++) layout(w.n_(i)); }
    static Object def(Class<?> r) { return r == boolean.class ? (Object) false : r == int.class ? (Object) 0 : r == long.class ? (Object) 0L : r == double.class ? (Object) 0.0 : r == float.class ? (Object) 0f : null; }
    static jcs Pfx_(jcs fs, String dir) throws Throwable { Method m = Class.forName("uDn").getDeclaredMethod("sxw", jcs.class, foD.class); m.setAccessible(true); return (jcs) m.invoke(null, fs, fs.sxw(new File(dir))); }
    static Object[] boot() throws Throwable {
        Object app = alloc("com.bitwig.flt.app.testing.FaI");
        set(null, dqY.class, "sxw", app);
        jcs fs = KDI.PDZ(); jcs res = Pfx_(fs, "C:/Program Files/Bitwig Studio/resources/fonts");
        for (Class<?> c = dqY.class; c != null; c = c.getSuperclass()) for (Field q : c.getDeclaredFields()) if (q.getType() == jcs.class && !Modifier.isStatic(q.getModifiers())) { q.setAccessible(true); q.set(app, res);  }
        for (Class<?> c = app.getClass(); c != null; c = c.getSuperclass()) for (Field q : c.getDeclaredFields()) if (!Modifier.isStatic(q.getModifiers())) { q.setAccessible(true); if (q.get(app) != null) continue; Class<?> ft = q.getType(); try { if (ft.isInterface() && ft.getName().equals("nCL")) q.set(app, java.lang.reflect.Proxy.newProxyInstance(ft.getClassLoader(), new Class<?>[]{ft}, (px, m, a) -> m.getReturnType() == String.class ? (a != null && a.length > 0 && a[0] instanceof String s ? s : "") : def(m.getReturnType())));
            else if (ft == java.util.Map.class) q.set(app, new java.util.HashMap<>()); else if (ft == java.util.List.class) q.set(app, new java.util.ArrayList<>()); else if (ft == java.util.Set.class) q.set(app, new java.util.HashSet<>()); } catch (Throwable x) { } }
        for (Class<?> c = app.getClass(); c != null; c = c.getSuperclass()) for (Field q : c.getDeclaredFields()) if (!Modifier.isStatic(q.getModifiers()) && q.getType() == dow.class) { q.setAccessible(true); q.set(app, new dow()); }
        set(app, dqY.class, "VhU", new VTB((QEV) app));
        for (Class<?> c = app.getClass(); c != null; c = c.getSuperclass()) for (Field q : c.getDeclaredFields()) if (!Modifier.isStatic(q.getModifiers()) && q.getType() == h1p.class) { q.setAccessible(true); if (q.get(app) == null) q.set(app, new h1p()); }
        Object theme = Class.forName("com.bitwig.flt.widget.theme.znd").getMethod("cyM").invoke(null);
        set(app, dqY.class, "Dmn", theme);
        return new Object[]{app, theme};
    }
    // ---------------------------------------------------------------- Pitches+ 0.5: Framework: Nitro Devices' piano-roll item
    static final String PP = "2f5b8477-c575-4cde-96d8-852a8a08e21a";
    static IkP Z; static int FAILS;
    static void ok(boolean c, String what) { System.out.println((c ? "  ok   " : "  FAIL ") + what); if (!c) FAILS++; }
    static void all(dws w, Class<?> c, java.util.List<dws> out) { if (c.isInstance(w)) out.add(w); for (int i = 0; i < w.mg(); i++) all(w.n_(i), c, out); }
    static java.util.List<dws> named(dws w, String simple) { java.util.List<dws> l = new java.util.ArrayList<>(); all(w, dws.class, l); l.removeIf(x -> !x.getClass().getName().endsWith(simple)); return l; }
    static double[] off(dws w, dws target, double x, double y) { if (w == target) return new double[]{x, y}; for (int i = 0; i < w.mg(); i++) { dws c = w.n_(i); double[] r = off(c, target, x + c.lAq(), y + c.k3h()); if (r != null) return r; } return null; }
    static String inner(Object session) { if (session instanceof dtl) for (Field f : dtl.class.getDeclaredFields()) if (f.getType() == dtg.class) { try { f.setAccessible(true); Object d = f.get(session); return d == null ? "null" : d.getClass().getName(); } catch (Throwable e) { return "?"; } } return "-"; }
    static Object event(Class<?> type, double x, double y) throws Throwable { Object e = alloc(type.getName());
        try { Method w = type.getMethod("Cwy"); Class<?> r = w.getReturnType(); for (Class<?> c = type; c != null; c = c.getSuperclass()) for (Field q : c.getDeclaredFields()) if (q.getType() == r && !Modifier.isStatic(q.getModifiers())) { q.setAccessible(true); q.set(e, alloc(r.getName())); } } catch (NoSuchMethodException n) { }
        Field fx = dKU.class.getDeclaredField("cyM"), fy = dKU.class.getDeclaredField("t3"); fx.setAccessible(true); fy.setAccessible(true); fx.setDouble(e, x); fy.setDouble(e, y); return e; }
    static void call0(Object o, String n) throws Throwable { for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) { try { Method m = c.getDeclaredMethod(n); m.setAccessible(true); m.invoke(o); return; } catch (NoSuchMethodException e) { } } throw new NoSuchMethodException(n); }
    static Izn ROLLA;
    /** The notes in ROLL's first 16 steps as "start+length@semitone" (as 0.3's harness wrote them). */
    static String notes() { float[] v = ROLLA.cyM(); int n = v.length / 2; StringBuilder b = new StringBuilder(); int start = -1;
        for (int s = 0; s <= 16; s++) { float st = s < 16 ? v[n + s] : 0f; boolean begins = st >= 0.75f || (st >= 0.25f && (s == 0 || v[n + s - 1] < 0.25f));
            if (start >= 0 && (st < 0.25f || begins)) { b.append(start).append('+').append(s - start).append('@').append(Math.round(v[start] / (0.1 / 12))).append(' '); start = -1; }
            if (begins) start = s; }
        return b.toString().trim(); }

    /** Stands in for the framework's hook: REPLACE_CALL of the builder's call inside the factory, as the loader patches it. */
    static class Hooked extends aRj { final aRl old; long calls; Hooked(aRl old) { this.old = old; } public int sxw() { return 1681; } public String PDZ() { return "hooked"; }
        public dws sxw(aPC item, aRz host) { calls++; try { return (dws) Class.forName("bml.nitro.internal.items.PanelItems").getMethod("build", aRl.class, aPC.class, aRz.class).invoke(null, old, item, host); }
            catch (Throwable t) { if (t instanceof InvocationTargetException i) t = i.getCause(); System.out.println("   hook threw " + t); return old.sxw(item, host); } } }
    static java.util.Map<Integer, aRl> factoryMap() throws Throwable { Field f = aRx.class.getDeclaredField("sxw"); f.setAccessible(true); Object rr = f.get(null); Field mf = aRx.class.getDeclaredField("PDZ"); mf.setAccessible(true); @SuppressWarnings("unchecked") java.util.Map<Integer, aRl> m = (java.util.Map<Integer, aRl>) mf.get(rr); return m; }

    static class Face { aRf root; dws roll; String name; long ms; }
    static Face build(int pi, long w, long h) throws Throwable { Face f = new Face(); wAV pp = Z.sxw(pi); f.name = new String[]{"Main", "Inspector", "Embed", "Editor"}[pi];
        long t0 = System.nanoTime(); f.root = aRf.t3(pp); f.root.a_(Ggd.sxw()); f.root.PDZ(Ggd.sxw()); f.ms = (System.nanoTime() - t0) / 1000000;
        java.util.List<dws> rolls = named(f.root, "PianoRoll"); f.roll = rolls.isEmpty() ? null : rolls.get(0);
        if (f.roll != null) { f.roll.sxw(0L, 0L, w, h); layout(f.roll); } return f; }
    static String press(Face f, double x, double y) { dwi s = f.roll.sxw(x, y, eqI.oUy, new DoubleRectangle(x - 2, y - 2, 4, 4), 1); dtg d = f.roll.PDZ(eqJ.sxw, x, y, eqI.oUy, 1);
        return (s == null ? "none" : s.getClass().getSimpleName()) + "(" + inner(s) + ")/" + (d == null ? "none" : d.getClass().getName()); }
    /** A gesture as Bitwig runs it on the roll: its drag for a left press, bound by Bitwig's adapter, pressed, moved, ended. */
    static String gesture(Face f, double[][] path) throws Throwable {
        dtg d = f.roll.PDZ(eqJ.sxw, path[0][0], path[0][1], eqI.oUy, 1);
        if (d == null) return "no drag";
        new dtl(f.roll, d, path[0][0], path[0][1], eqI.oUy);
        d.sxw((dKW) event(dKW.class, path[0][0], path[0][1]));
        for (int i = 1; i < path.length; i++) d.sxw((dLb) event(dLb.class, path[i][0], path[i][1]));
        call0(d, "cyM");
        return d.getClass().getSimpleName();
    }
    static String BEFORE;
    static void undoable(String name, Run act, String want) throws Throwable {
        String[] got = new String[1];
        step(name, () -> { BEFORE = notes(); act.run(); got[0] = notes(); });
        ok(got[0].equals(want), name + ": " + got[0] + (got[0].equals(want) ? "" : "   (expected " + want + ")"));
        step("undo " + name, () -> DOC.z31());
        step("check", () -> ok(notes().equals(BEFORE), name + ": one undo restores " + (notes().equals(BEFORE) ? "it" : "only part: " + notes())));
        step("redo " + name, () -> DOC.gou());
        step("check", () -> ok(notes().equals(want), name + ": redo " + notes()));
        step("undo again " + name, () -> DOC.z31());
        step("check", () -> ok(notes().equals(BEFORE), name + ": undo again"));
    }

    static final String OSC = "0a3b591d-a9b5-44dd-a6ee-a00794df4dc5";   // Bitwig's Oscilloscope, built the same way for comparison
    static final String OP = "6116aa52-3961-493b-938a-8e1e2b5739d7";    // Oscilloscope+
    /** Widget classes of a built panel, counted, and whether layout and paint went through. */
    static java.util.TreeMap<String, Integer> census(dws root) { java.util.List<dws> l = new java.util.ArrayList<>(); all(root, dws.class, l);
        java.util.TreeMap<String, Integer> m = new java.util.TreeMap<>(); for (dws w : l) m.merge(w.getClass().getName(), 1, Integer::sum); return m; }
    static int paint(dws w) throws Throwable { int[] n = {0}; mew g = (mew) java.lang.reflect.Proxy.newProxyInstance(mew.class.getClassLoader(), new Class<?>[]{mew.class}, (p, m, a) -> { n[0]++; return def(m.getReturnType()); });
        w.sxw(g); return n[0]; }
    static final java.util.List<dws> ROOTS = new java.util.ArrayList<>();
    static final String[] IDS = {"IN", "IN2", "GATE_IN", "OUT", "OUT2", "DISPLAY_MODE", "STEREO", "MODE", "Y_BIPOLAR", "Y_RANGE_LIN", "Y_AXIS_MODE", "RANGE_Y_DB", "MAX_Y_DB", "OSC"};
    static final java.util.Map<String, java.util.Map<String, String>> PARAMS = new java.util.LinkedHashMap<>();
    /** What Bitwig's model says about an atom: its class and every value-like field, its type's too (no identities). */
    static String describe(Object o) {
        if (o == null) return "null";
        StringBuilder b = new StringBuilder(o.getClass().getName());
        java.util.Set<Object> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        fields(o, b, 0, seen);
        return b.toString();
    }
    static void fields(Object o, StringBuilder b, int depth, java.util.Set<Object> seen) {
        if (o == null || depth > 2 || !seen.add(o)) return;
        for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass())
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                try { f.setAccessible(true); Object v = f.get(o);
                    if (v == null) continue;
                    Class<?> t = v.getClass();
                    if (v instanceof String) b.append(' ').append(f.getName()).append("=\u00ab").append(v).append("\u00bb"); // text, marked: names and descriptions are our own words
                    else if (t.isPrimitive() || v instanceof Number || v instanceof Boolean || v instanceof Character || v instanceof Enum) b.append(' ').append(f.getName()).append('=').append(v);
                    else if (depth < 2 && !(v instanceof hjh) && !t.isArray() && !t.getName().startsWith("java.") && !(v instanceof java.util.Collection) && !(v instanceof java.util.Map)) { b.append(' ').append(f.getName()).append("={"); fields(v, b, depth + 1, seen); b.append('}'); }
                } catch (Throwable e) { }
            }
    }
    static java.util.Map<String, java.util.TreeMap<String, Integer>> built(String module, int[] panels, long[][] sizes) throws Throwable {
        java.util.Map<String, java.util.TreeMap<String, Integer>> out = new java.util.LinkedHashMap<>();
        step("swap module 1 to " + module, () -> tx("swap", () -> swapTo(module)));
        step("ids " + module, () -> { Z = ((Uek) G.t3(1)).voz();
            for (String id : IDS) { Object o; try { o = ((KDh) (Object) Z).sxw(id, Object.class); } catch (Throwable t) { o = t; } PARAMS.computeIfAbsent(module, k -> new java.util.LinkedHashMap<>()).put(id, describe(o)); } });
        step("build " + module, () -> { Z = ((Uek) G.t3(1)).voz();
            for (int k = 0; k < panels.length; k++) { int pi = panels[k]; wAV pp = Z.sxw(pi);
                long t0 = System.nanoTime(); aRf root = aRf.t3(pp); root.a_(Ggd.sxw()); root.PDZ(Ggd.sxw()); long ms = (System.nanoTime() - t0) / 1000000;
                root.sxw(0L, 0L, sizes[k][0], sizes[k][1]); layout(root); ROOTS.add(root);
                java.util.TreeMap<String, Integer> c = census(root); out.put(pp.toString() + "#" + pi, c);
                int total = c.values().stream().mapToInt(Integer::intValue).sum();
                ok(total > 5, (module.equals(OP) ? "Oscilloscope+" : "Bitwig's Oscilloscope") + " panel " + pi + " built by Bitwig's factory: " + total + " widgets, laid out at " + sizes[k][0] + "x" + sizes[k][1] + ", " + ms + " ms"); } });
        return out;
    }

    /** Bitwig's network builder on the device as it is; Bitwig logs components it leaves out of the network. */
    static void network(String what) throws Throwable {
        step("engine graph " + what, () -> { Object o = G; while (o != null && !(o instanceof kuH)) o = ((hjh) o).L_();
            System.out.println("NETWORK " + what);
            try { new IxE((kuH) o).sxw(new java.util.ArrayList<MKE>()); ok(true, "Bitwig's network builder takes " + what + ": no graph feedback"); }
            catch (Throwable t) { if (t instanceof InvocationTargetException i) t = i.getCause(); ok(false, "Bitwig's network builder refuses " + what + ": " + t); }
            System.out.println("NETWORK END"); });
    }

    static void run(Object inst) throws Throwable {
        D = (OnC) inst; G = (uGQ) at("CONTENTS/MODULES");
        T = new bjJ("probe-ui"); T.start();
        step("realm", () -> { znd realm = new TBX((hjh) (Object) D, false, 0, 0, "probe", T, true); PBA me = new PBA("me", 0); Method add = znd.class.getDeclaredMethod("oUy", voa.class); add.setAccessible(true); add.invoke(realm, me); Method push = znd.class.getDeclaredMethod("sxw", voa.class); push.setAccessible(true); push.invoke(realm, me); });
        step("doc", () -> { File f = new File("undo-" + System.nanoTime()).getAbsoluteFile(); Field af = nk.class.getDeclaredField("FUU"); af.setAccessible(true); DOC = new dgS((hjh) (Object) D, f, "probe", (BKY) af.get(null)); });
        step("ui", () -> { boot(); for (Class<?> c = Class.forName("dqY"); c != null; c = c.getSuperclass()) for (Field q : c.getDeclaredFields()) if (!Modifier.isStatic(q.getModifiers()) && q.getType() == h1p.class) { q.setAccessible(true); if (q.get(dqY.qXe()) == null) q.set(dqY.qXe(), new h1p()); } });
        if ("safety".equals(System.getProperty("tier"))) {   // check.py's safety tier: Bitwig takes the module and the device, the helper loads
            built(OP, new int[]{0}, new long[][]{{140, 136}});
            network("Oscilloscope+");
            step("registration", () -> { Class<?> panelItems = Class.forName("bml.nitro.internal.items.PanelItems");
                Method kinds = panelItems.getDeclaredMethod("kinds"); kinds.setAccessible(true);
                java.util.Map<?, ?> k = (java.util.Map<?, ?>) kinds.invoke(null);
                ok(k.containsKey("scope") && k.get("scope").getClass().getName().equals("patchbay.mods.nitro_panel_items.Scope$Factory"),
                   "the Panel Items helper (prepared by Patchbay) loads and registers its scope: " + k.keySet()); });
            String device = System.getProperty("device.file");
            if (device != null) DeviceCheck.run(new File(device));
            System.out.println("RESULT " + (FAILS == 0 ? "PANEL_OK" : "PANEL_FAIL " + FAILS));
            System.exit(0);
        }
        if ("safety".equals(System.getProperty("tier"))) {   // check.py's safety tier: Bitwig takes the module and the device, the helper loads
            built(OP, new int[]{0}, new long[][]{{140, 136}});
            network("Oscilloscope+");
            step("registration", () -> { Class<?> panelItems = Class.forName("bml.nitro.internal.items.PanelItems");
                Method kinds = panelItems.getDeclaredMethod("kinds"); kinds.setAccessible(true);
                java.util.Map<?, ?> k = (java.util.Map<?, ?>) kinds.invoke(null);
                ok(k.containsKey("scope") && k.get("scope").getClass().getName().equals("patchbay.mods.nitro_panel_items.Scope$Factory"),
                   "the Panel Items helper (prepared by Patchbay) loads and registers its scope: " + k.keySet()); });
            String device = System.getProperty("device.file");
            if (device != null) DeviceCheck.run(new File(device));
            System.out.println("RESULT " + (FAILS == 0 ? "PANEL_OK" : "PANEL_FAIL " + FAILS));
            System.exit(0);
        }
        // Bitwig's own Oscilloscope first, then ours in the same slot: the face and Inspector must build the same widgets
        // (ours: one more toggle in the Inspector, Keep Previous Trace).
        java.util.Map<String, java.util.TreeMap<String, Integer>> theirs = built(OSC, new int[]{0, 1}, new long[][]{{140, 136}, {156, 168}});
        network("Bitwig's Oscilloscope");
        java.util.Map<String, java.util.TreeMap<String, Integer>> ours = built(OP, new int[]{0, 1, 2}, new long[][]{{140, 136}, {156, 196}, {320, 180}});
        network("Oscilloscope+");
        java.util.List<java.util.TreeMap<String, Integer>> a = new java.util.ArrayList<>(theirs.values()), b = new java.util.ArrayList<>(ours.values());
        // The face: Bitwig's widgets plus the two scope markers, Bitwig's own empty groups without the framework's hook.
        java.util.TreeMap<String, Integer> markers = new java.util.TreeMap<>(b.get(0)); a.get(0).forEach((k, v) -> markers.merge(k, -v, Integer::sum)); markers.values().removeIf(v -> v == 0);
        ok(a.size() == 2 && b.size() == 3 && !markers.isEmpty() && markers.values().stream().allMatch(v -> v == 2),
           "face: Bitwig's Oscilloscope's widgets plus the two scope markers, each Bitwig's empty group (" + markers + "; Bitwig's: " + a.get(0) + ")");
        java.util.TreeMap<String, Integer> extra = new java.util.TreeMap<>(b.get(1)); a.get(1).forEach((k, v) -> extra.merge(k, -v, Integer::sum)); extra.values().removeIf(v -> v == 0);
        int added = extra.values().stream().mapToInt(Integer::intValue).sum();
        ok(added > 8, "Inspector: Bitwig's widgets plus Keep Previous Trace and the window, Mode with two values instead of three (" + extra + ")");
        java.util.Set<String> shared = new java.util.TreeSet<>(b.get(2).keySet()); shared.retainAll(b.get(0).keySet());
        ok(b.get(2).values().stream().mapToInt(Integer::intValue).sum() > 8 && shared.size() >= b.get(2).size() - 1, "Embed: the face's displays, built: " + b.get(2));
        java.util.Map<String, String> pa = PARAMS.get(OSC), pb = PARAMS.get(OP);
        // (The atom's own serial number, last, differs by nature. Text is left out: the IDs, types, ranges and defaults
        // must be Bitwig's; names and descriptions are written in our own words.)
        java.util.function.UnaryOperator<String> plain = x -> x.replaceAll(" oUy=\\d{3,}", "").replaceAll(" \\w+=\u00ab[^\u00bb]*\u00bb", "");
        for (String id : IDS) { String x = plain.apply(pa.get(id)), y = plain.apply(pb.get(id)); boolean same = x.equals(y);
            if (id.equals("MODE")) continue; // ours: Time and Pitch (checked below)
            ok(same, id + (same ? ": as Bitwig's Oscilloscope's, apart from its text" : ":\n      theirs " + pa.get(id) + "\n      ours   " + pb.get(id))); }
        step("parameters", () -> { Z = ((Uek) G.t3(1)).voz();
            RangedValueTarget mode = target((opH) ((KDh) (Object) Z).sxw("MODE", Object.class));
            ok(java.util.Arrays.asList(mode.discreteValueNames()).equals(java.util.List.of("Time", "Pitch")) && mode.getCurrentValue() == 0,
               "MODE: Time and Pitch, starting in Time (" + java.util.Arrays.toString(mode.discreteValueNames()) + ", " + mode.getCurrentValue() + ")");
            RangedValueTarget hz = target((opH) ((KDh) (Object) Z).sxw("WINDOW_HZ", Object.class)), beats = target((opH) ((KDh) (Object) Z).sxw("WINDOW_BEATS", Object.class));
            RangedValueTarget sync = target((opH) ((KDh) (Object) Z).sxw("ZOOM_MODE", Object.class)), keep = target((opH) ((KDh) (Object) Z).sxw("KEEP", Object.class));
            ok(Math.abs(1 / hertz(hz.getCurrentValue()) - 1.875) < 1e-9 && hz.normalizedValueToValue(0) == -72 && hz.normalizedValueToValue(1) == 84,
               "WINDOW_HZ: " + hz.getPopupNotificationValueText() + " (a 1.875 s window) as Bitwig shows it, from " + String.format("%.3f", hertz(-72)) + " to " + String.format("%.0f", hertz(84)) + " Hz");
            ok(beats.getCurrentValue() == 4 && beats.normalizedValueToValue(0) == 0.0625 && beats.normalizedValueToValue(1) == 16, "WINDOW_BEATS: 4 beats, 1/16 to 16");
            ok(java.util.Arrays.asList(sync.discreteValueNames()).equals(java.util.List.of("Beats", "Time")) && sync.getCurrentValue() == 0 && keep.getCurrentNormalizedValue() == 0,
               "ZOOM_MODE: Beats and Time, starting in Beats (" + java.util.Arrays.toString(sync.discreteValueNames()) + "); KEEP off"); });
        scopeItem();
        String device = System.getProperty("device.file");
        if (device != null) DeviceCheck.run(new File(device));
        System.out.println("RESULT " + (FAILS == 0 ? "PANEL_OK" : "PANEL_FAIL " + FAILS));
        System.exit(0);
    }

    // ---------------------------------------------------------------- Framework: Nitro Devices' scope item
    static Object field(Object o, String name) throws Throwable { for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) { try { Field f = c.getDeclaredField(name); f.setAccessible(true); return f.get(o); } catch (NoSuchFieldException e) { } } throw new NoSuchFieldException(name); }
    static Object invoke(Object o, String name, Class<?>[] types, Object... args) throws Throwable { for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) { try { Method m = c.getDeclaredMethod(name, types); m.setAccessible(true); return m.invoke(o, args); } catch (NoSuchMethodException e) { } } throw new NoSuchMethodException(name); }
    static boolean reported() throws Throwable { Field f = Class.forName("patchbay.mods.nitro_panel_items.Items").getDeclaredField("reported"); f.setAccessible(true); return f.getBoolean(null); }
    static long NANOS;
    /** Frames as Bitwig's atoms hand them over (675 points, mins then maxes), positions [from, to), both signals. */
    static void feed(Object model, long from, long to, java.util.function.LongToIntFunction flags) throws Throwable {
        Method ingest = model.getClass().getDeclaredMethod("ingest", float[].class, float[].class, int.class, long.class); ingest.setAccessible(true);
        for (long f = from; f < to; f += 675) {
            for (int sig = 0; sig < 2; sig++) { float[] a = new float[1350], b = new float[1350];
                for (int i = 0; i < 675 && f + i < to; i++) { long t = f + i; float code = 1 + (t % 262144) * 32 + flags.applyAsInt(t); float v = (float) ((sig == 0 ? 0.8 : -0.5) * Math.sin(t * 0.003));
                    a[i] = code; a[675 + i] = code; b[i] = v; b[675 + i] = v; }
                ingest.invoke(model, a, b, sig, NANOS); }
            NANOS += (long) (675 / 48000.0 * 1e9); }
    }
    static void scopeItem() throws Throwable {
        Class<?> panelItems = Class.forName("bml.nitro.internal.items.PanelItems");
        step("registration", () -> { Method kinds = panelItems.getDeclaredMethod("kinds"); kinds.setAccessible(true);
            java.util.Map<?, ?> k = (java.util.Map<?, ?>) kinds.invoke(null);
            ok(k.keySet().containsAll(java.util.Set.of("piano-roll", "scope")) && k.get("scope").getClass().getName().equals("patchbay.mods.nitro_panel_items.Scope$Factory"),
               "the kinds come from the mods' registrations (Patchbay's mod bindings): " + k.keySet() + ", scope from " + k.get("scope").getClass().getName());
            Method load = panelItems.getDeclaredMethod("load", java.util.List.class); load.setAccessible(true);
            java.util.List<String[]> dup = java.util.List.of(new String[]{"nitro-panel-items", "piano-roll", "patchbay.mods.nitro_panel_items.PianoRoll$Factory"},
                new String[]{"nitro-panel-items", "scope", "patchbay.mods.nitro_panel_items.Scope$Factory"}, new String[]{"other-items", "scope", "patchbay.mods.nitro_panel_items.Scope$Factory"});
            java.util.Map<?, ?> d = (java.util.Map<?, ?>) load.invoke(null, dup);
            ok(d.keySet().equals(java.util.Set.of("piano-roll")), "a kind two mods register is refused for both, the other kinds kept: " + d.keySet()); });
        java.util.Map<Integer, aRl> map = factoryMap(); aRl original = map.get(1681); Hooked hooked = new Hooked(original);
        java.util.List<dws> scopes = new java.util.ArrayList<>(); java.util.Set<Object> sources = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        step("scope items", () -> { map.put(1681, hooked);
            for (int pi : new int[]{0, 2}) { wAV pp = Z.sxw(pi);
                aRf root = aRf.t3(pp); root.a_(Ggd.sxw()); root.PDZ(Ggd.sxw()); root.sxw(0L, 0L, pi == 0 ? 140 : 320, pi == 0 ? 136 : 180); layout(root);
                java.util.List<dws> found = named(root, "items.Scope");
                ok(found.size() == 2, (pi == 0 ? "Panel" : "Embed") + ": Bitwig's factory, through the hook, builds the scope item in both displays (" + found.size() + ")");
                boolean inDisplay = found.stream().allMatch(w -> { try { return w.VWV(aPP.class) != null; } catch (Throwable t) { return false; } });
                ok(inDisplay, (pi == 0 ? "Panel" : "Embed") + ": each scope item sits in Bitwig's display (its range and margins)");
                for (dws w : found) sources.add(field(w, "source"));
                if (pi == 0) scopes.addAll(found); }
            map.put(1681, original); });
        if (scopes.isEmpty()) return;
        dws lin = scopes.get(0), logItem = scopes.get(1);
        Object source = field(lin, "source"), model = field(source, "model");
        Object[] atoms = (Object[]) field(source, "atoms");
        ok(sources.size() == 1, "one history for the module, shared by its four items (" + sources.size() + ")");
        ok(atoms.length == 16 && java.util.Arrays.stream(atoms).allMatch(x -> x.getClass().getName().equals(atoms[0].getClass().getName())),
           "the item is bound to the module's 16 oscilloscope atoms (" + atoms.length + ", " + atoms[0].getClass().getName() + ")");
        boolean params = true; for (String n : new String[]{"stereo", "keep", "sync", "hz", "beats"}) params &= field(source, n) != null;
        ok(params && field(source, "time") == null, "the item is bound to STEREO, KEEP, ZOOM_MODE, WINDOW_HZ and WINDOW_BEATS");
        step("atom data", () -> { Object data = null; for (Method m : atoms[0].getClass().getMethods()) if (m.getParameterCount() == 0 && m.getReturnType().getName().length() <= 4 && m.getReturnType().isInterface() && !m.getReturnType().getName().startsWith("java")) {
                try { Object d = m.invoke(atoms[0]); if (d != null) for (Method g : d.getClass().getMethods()) if (g.getParameterCount() == 0 && g.getReturnType() == float[].class) { float[] f = (float[]) g.invoke(d); if (f != null && f.length == 1350) data = d; } } catch (Throwable ignored) { } }
            ok(data != null, "Bitwig's atom data holds A and B as 1350 floats each: 675 points, min and max (" + (data == null ? null : data.getClass().getName()) + ")"); });
        Method seconds = source.getClass().getDeclaredMethod("seconds"), tempo = source.getClass().getDeclaredMethod("tempo"); seconds.setAccessible(true); tempo.setAccessible(true);
        // The canvas: counts rectangles (a Java proxy, slower than Bitwig's canvas: an upper bound for the Java side).
        Method own = null; for (Method m : lin.getClass().getDeclaredMethods()) if (m.getParameterCount() == 1 && m.getParameterTypes()[0] == mew.class) own = m;
        own.setAccessible(true); final Method paint = own;
        java.util.function.ToIntFunction<dws> rects = w -> { int[] n = {0}; mew g = (mew) java.lang.reflect.Proxy.newProxyInstance(mew.class.getClassLoader(), new Class<?>[]{mew.class}, (px, m, x) -> { if (m.getParameterCount() == 4 && m.getParameterTypes()[0] == double.class) n[0]++; return def(m.getReturnType()); });
            try { paint.invoke(w, g); } catch (Throwable t) { throw new RuntimeException(t); } return n[0]; };
        java.util.function.LongToIntFunction bars = t -> (t >= 24000 ? 1 : 0) + (t >= 114000 ? 1 : 0) + (3 << 3); // triggers at 24000 and 114000 (1.875 s apart), both signals
        step("history", () -> {
            ok(rects.applyAsInt(lin) == 0, "before any frame: the item draws nothing");
            feed(model, 0, 144000, bars);
            double bpm = (double) tempo.invoke(source), sec = (double) seconds.invoke(source);
            ok(Math.abs(sec - 1.875) < 1e-9 && (boolean) invoke(source, "synced", new Class<?>[0]), "the window: " + sec + " s (Zoom Mode is Beats, read from the choice; the tempo offline is " + bpm + ", so it falls back to WINDOW_HZ, 0.533 Hz)");
            ok((int) invoke(model, "rate", new Class<?>[0]) == 48000, "the sample rate measured from the frames: 48000");
            ok((long) invoke(model, "trigger", new Class<?>[0]) - (1L << 40) == 114000 && (long) invoke(model, "previous", new Class<?>[0]) - (1L << 40) == 24000, "triggers found at their samples (24000, 114000)");
            lin.sxw(0L, 0L, 300L, 100L);
            int part = rects.applyAsInt(lin);
            ok(part > 2 * 95 && part < 2 * 2 * 110 && !reported(), "a sweep 30000 samples into a 90000-sample window draws a third of 300 px, both signals (" + part + " rectangles)");
            feed(model, 144000, 240000, bars);
            int whole = rects.applyAsInt(lin);
            ok(whole > 2 * 300 && whole > 2.5 * part && !reported(), "a full sweep draws the width, both signals (" + whole + " rectangles at 300 px: a line per pixel each, and their fills)"); });
        step("keep", () -> { Object keep = field(source, "keep");
            invoke(keep, "set", new Class<?>[]{double.class}, 1.0); int with = rects.applyAsInt(lin); invoke(keep, "set", new Class<?>[]{double.class}, 0.0);
            ok(with > rects.applyAsInt(lin) && !reported(), "Keep: the previous sweep too, faded (" + with + " rectangles)"); });
        step("log", () -> { logItem.sxw(0L, 0L, 1160L, 300L); int n = rects.applyAsInt(logItem);
            ok(n >= 2 * 1160 && !reported(), "the log display's item draws in dB at 1160 px (" + n + " rectangles)"); });
        step("zoom", () -> {
            Object beatsP = field(source, "beats"), timeP = field(source, "hz"), syncP = field(source, "sync");
            RangedValueTarget beats = (RangedValueTarget) invoke(beatsP, "value", new Class<?>[0]), time = (RangedValueTarget) invoke(timeP, "value", new Class<?>[0]);
            Method wheelTarget = null; for (Method m : lin.getClass().getDeclaredMethods()) if (m.getParameterCount() == 4 && m.getParameterTypes()[0] == double.class && m.getParameterTypes()[1] == double.class) wheelTarget = m;
            wheelTarget.setAccessible(true);
            Object handler = wheelTarget.invoke(lin, 10.0, 10.0, null, null);
            ok(handler != null, "the item takes the wheel (" + (handler == null ? null : handler.getClass().getSuperclass().getName()) + ")");
            Method wheel = lin.getClass().getDeclaredMethod("wheel", int.class, boolean.class); wheel.setAccessible(true);
            wheel.invoke(lin, -1, true); double b1 = beats.getCurrentValue();
            wheel.invoke(lin, 2, true); double b2 = beats.getCurrentValue();
            wheel.invoke(lin, -1, true); double b3 = beats.getCurrentValue();
            ok(b1 == 2 && b2 == 8 && b3 == 4, "the wheel, synced: up zooms in through Bitwig's WINDOW_BEATS, 4 -> 2, down twice -> 8, up -> 4 (" + b1 + ", " + b2 + ", " + b3 + ")");
            invoke(syncP, "set", new Class<?>[]{double.class}, 1.0); // Zoom Mode: Time
            ok(!(boolean) invoke(source, "synced", new Class<?>[0]), "Zoom Mode Time: the window as one period in Hz");
            double m0 = time.getCurrentValue();
            wheel.invoke(lin, -1, true); double m1 = time.getCurrentValue();
            for (int i = 0; i < 60; i++) wheel.invoke(lin, -1, true); double m2 = time.getCurrentValue();
            wheel.invoke(lin, 0, false); for (int i = 0; i < 3; i++) wheel.invoke(lin, 40, false); double m3 = time.getCurrentValue();
            ok(Math.abs(hertz(m1) / hertz(m0) - Math.pow(2, 0.25)) < 1e-9 && m2 == 84 && Math.abs(m3 - (84 - 9)) < 1e-9,
               "the wheel in Hz: up a quarter octave a step (" + String.format("%.4f to %.4f Hz", hertz(m0), hertz(m1)) + "), clamped at "
               + String.format("%.0f Hz", hertz(m2)) + ", trackpad pixels in 40-pixel steps (" + String.format("%.1f Hz", hertz(m3)) + ")");
            double sec = (double) seconds.invoke(source);
            ok(Math.abs(sec - 1 / hertz(m3)) < 1e-12, "the window follows WINDOW_HZ: one period, " + sec + " s");
            invoke(timeP, "set", new Class<?>[]{double.class}, m0); invoke(syncP, "set", new Class<?>[]{double.class}, 0.0);
            ok(beats.getCurrentValue() == 4, "each zoom mode keeps its own amount: back in Beats, still 4 beats"); });
        step("modes", () -> {
            feed(model, 240000, 241350, t -> 2 + (0 << 3)); // Pitch mode: nothing to draw
            ok(rects.applyAsInt(lin) == 0 && !reported(), "Pitch mode: the item draws nothing, Bitwig's traces show");
            feed(model, 241350, 340000, t -> 4 + (1 << 3)); // Trigger In unplugged, signal 1 only
            lin.sxw(0L, 0L, 300L, 100L);
            int roll = rects.applyAsInt(lin);
            ok(roll > 300 && roll < 2 * 310 && (boolean) invoke(model, "free", new Class<?>[0]), "free running: the newest window, the width, signal 1 only (" + roll + " rectangles)"); });
        step("paint cost", () -> {
            feed(model, 340000, 600000, bars);
            for (int width : new int[]{300, 1160, 3840}) {
                lin.sxw(0L, 0L, width, 300L);
                mew g = (mew) java.lang.reflect.Proxy.newProxyInstance(mew.class.getClassLoader(), new Class<?>[]{mew.class}, (px, m, x) -> def(m.getReturnType()));
                for (int i = 0; i < 50; i++) paint.invoke(lin, g);
                long best = Long.MAX_VALUE;
                for (int r = 0; r < 5; r++) { long t0 = System.nanoTime(); for (int i = 0; i < 20; i++) paint.invoke(lin, g); best = Math.min(best, System.nanoTime() - t0); }
                System.out.println(String.format("COST scope item paint at %d px, two signals, a 1.875 s window (90000 samples each): %d rectangles, %.3f ms per paint through a counting canvas (Java side)", width, rects.applyAsInt(lin), best / 20 / 1e6));
            }
            Method ingest = model.getClass().getDeclaredMethod("ingest", float[].class, float[].class, int.class, long.class); ingest.setAccessible(true);
            float[] a = new float[1350], b = new float[1350]; for (int i = 0; i < 675; i++) { a[i] = a[675 + i] = 1 + ((700000 + i) % 262144) * 32 + 24; }
            long best = Long.MAX_VALUE; for (int r = 0; r < 5; r++) { long t0 = System.nanoTime(); for (int i = 0; i < 1000; i++) ingest.invoke(model, a, b, 0, NANOS); best = Math.min(best, System.nanoTime() - t0); }
            System.out.println(String.format("COST one frame into the history (675 points): %.1f us; at 48 kHz, 142 frames a second for two signals: %.2f ms a second", best / 1000 / 1e3, best / 1000 / 1e6 * 142));
            ok(!reported(), "no failures logged by the items"); });
    }
    static String last;
    /** WINDOW_HZ's pitch (semitones, 69: 440 Hz) as Hz, as Bitwig shows its scope's Scaling. */
    static double hertz(double pitch) { return 440 * Math.pow(2, (pitch - 69) / 12); }
    static java.util.Map<java.util.UUID, java.io.File> LIB;
    /** UUID -> installed library file (devices, modules, modulators), read with Bitwig's own metadata reader. */
    static synchronized java.util.Map<java.util.UUID, java.io.File> library() {
        if (LIB != null) return LIB;
        LIB = new java.util.HashMap<>();
        FloatDocumentRelatedFileFormat f = FloatDocumentRelatedFileFormat.cAX();
        for (String sub : new String[]{"modules", "devices", "modulators"}) {
            java.io.File[] fs = new java.io.File(System.getProperty("installationRoot"), "Library/" + sub).listFiles();
            if (fs == null) continue;
            for (java.io.File x : fs) {
                try {
                    Object id = f.PDZ(x).get("device_uuid");
                    if (id != null) LIB.put(java.util.UUID.fromString(id.toString()), x);
                } catch (Throwable t) { }
            }
        }
        LIB.put(java.util.UUID.fromString("6116aa52-3961-493b-938a-8e1e2b5739d7"), new java.io.File(System.getProperty("module.file")));
        System.out.println("library: " + LIB.size() + " files");
        return LIB;
    }
    public static void main(String[] a) throws Throwable {
        Class<?> dgaC = Class.forName("dfV");
        Object dga = dgaC.getConstructor().newInstance();
        Method merge = dgaC.getMethod("sxw", dgaC);
        java.util.List<String> todo = new java.util.ArrayList<>(java.nio.file.Files.readAllLines(java.nio.file.Path.of(a[0])));
        for (int pass = 0; pass < 4 && !todo.isEmpty(); pass++) {
            java.util.List<String> failed = new java.util.ArrayList<>();
            for (String c : todo) if (!call(c, dga)) failed.add(c);
            if (failed.size() == todo.size()) break;
            todo = failed;
        }
        if (!todo.isEmpty()) System.out.println("not registered: " + todo);
        try { Class.forName("com.bitwig.ramona.protocol.jQN").getMethod("oUy").invoke(null); } catch (Throwable t) { System.out.println("  protocol Pv: " + t); }
        try { Class.forName("qp").getMethod("sxw").invoke(null); } catch (Throwable t) { System.out.println("  qt: " + (t instanceof InvocationTargetException ? t.getCause() : t)); }
        Method init = null;
        for (Method m : jkG.class.getMethods()) if (Modifier.isStatic(m.getModifiers()) && m.getParameterCount() == 1 && m.getParameterTypes()[0] == dgaC) init = m;
        init.invoke(null, dga);
        try {
            Class<?> nrg = Class.forName("mM1");
            Object stub = java.lang.reflect.Proxy.newProxyInstance(nrg.getClassLoader(), new Class<?>[]{nrg}, (px, m, args) -> {
                if (m.getName().equals("Cim") && m.getReturnType() == dgaC) return dga;
                if (args != null && args.length == 1 && args[0] instanceof java.util.UUID && m.getReturnType() == java.io.File.class) {
                    java.io.File f = library().get(args[0]);
                    if (System.getenv("STUBLOG") != null) System.out.println("  lookup " + args[0] + " -> " + f);
                    return f;
                }
                Class<?> r = m.getReturnType();
                if (r == boolean.class) return false;
                if (r == int.class || r == short.class || r == byte.class) return 0;
                if (r == long.class) return 0L; if (r == double.class) return 0.0; if (r == float.class) return 0f;
                if (r.getName().equals("RD3") || r.getName().equals("HYH")) {
                    Class<?> iig = Class.forName("s2o");
                    Object ip = java.lang.reflect.Proxy.newProxyInstance(iig.getClassLoader(), new Class<?>[]{iig}, (p2, m2, a2) -> {
                        Class<?> r2 = m2.getReturnType();
                        if (r2 == boolean.class) return false; if (r2 == int.class) return 0; if (r2 == long.class) return 0L; return null; });
                    return r.getConstructor(iig, int.class).newInstance(ip, 16);
                }
                if (r.getName().equals("nCL")) return java.lang.reflect.Proxy.newProxyInstance(r.getClassLoader(), new Class<?>[]{r}, (p3, m3, a3) -> m3.getReturnType() == String.class ? (a3 != null && a3.length > 0 && a3[0] instanceof String s0 ? s0 : "") : m3.getReturnType() == boolean.class ? (Object) false : null);
                if (r == java.util.Locale.class) return java.util.Locale.ENGLISH;
                if (r == String.class) return "";
                if (r == java.util.List.class) return new java.util.ArrayList<>();
                if (r == java.util.Collection.class) return new java.util.ArrayList<>();
                if (r == java.util.Map.class) return new java.util.HashMap<>();
                if (r == java.util.Set.class) return new java.util.HashSet<>();
                if (r == java.io.File.class) return new java.io.File("stubhome").getAbsoluteFile();
                if (r.getName().equals("oqb")) return r.getMethod("oUy").invoke(null);
                if (false) for (Method sm : r.getDeclaredMethods())
                    if (Modifier.isStatic(sm.getModifiers()) && Modifier.isPublic(sm.getModifiers()) && sm.getParameterCount() == 0 && sm.getReturnType() == r) {
                        Object v = sm.invoke(null);
                        if (v != null) { if (System.getenv("STUBLOG") != null) System.out.println("  stub call " + m.getName() + " -> " + r.getName() + "." + sm.getName() + "()"); return v; }
                    }
                if (System.getenv("STUBLOG") != null) System.out.println("  stub call " + m.getName() + " -> null (" + r.getName() + ")");
                return null;
            });
            Field g = Class.forName("eKH").getDeclaredField("PDZ"); g.setAccessible(true); g.set(null, stub);
            Field d = Class.forName("Qns").getDeclaredField("PDZ"); d.setAccessible(true); if (d.getType().isInstance(stub)) d.set(null, stub); else System.out.println("DeC.Gef not an NrG");
        } catch (Throwable t) { System.out.println("stub failed: " + t); }
        try {
            Field f = Class.forName("com.bitwig.nitro.Qi").getDeclaredField("FUU"); f.setAccessible(true);
            if (f.get(null) == null) Class.forName("com.bitwig.nitro.Qi").getMethod("sxw", String.class).invoke(null, "6.1.10 - cbeae014e98837276fda94e175f5c63e66770d79");
        } catch (Throwable t) { System.out.println("nitro cache version: " + t); }
        System.out.println("registry ready");
        for (String p : java.util.Arrays.copyOfRange(a, 1, a.length)) {
            System.out.println("== " + p);
            try {
                Object r = jkG.upb().sxw(new File(p));
                System.out.println("read OK: " + (r == null ? null : r.getClass().getName()));
                if (System.getenv("NOCONVERT") == null) {
                    Class<?> gjp = Class.forName("com.bitwig.flt.document.core.master.device.VyR");
                    Method conv = Class.forName("com.bitwig.flt.document.core.master.device.OnC").getMethod("sxw", gjp);
                    Object inst = conv.invoke(null, r);
                    System.out.println("convert OK: " + (inst == null ? null : inst.getClass().getName()));
                    FILE = new File(p); run(inst);
                    String paths = System.getenv("PROBE_PATHS");
                    if (paths != null) for (String path : paths.split(";")) {
                        Object hit = null; String how = "";
                        for (Method m : inst.getClass().getMethods()) {
                            Class<?>[] ps = m.getParameterTypes();
                            if (ps.length == 2 && ps[0] == String.class && ps[1] == Class.class && m.getReturnType().getName().endsWith("hWq")) {
                                try { hit = m.invoke(inst, path, Object.class); how = m.getDeclaringClass().getName() + "." + m.getName() + "(String,Class)"; }
                                catch (Throwable e) { how = m.getName() + " threw " + (e instanceof InvocationTargetException ? e.getCause() : e); }
                                break;
                            }
                        }
                        StringBuilder kinds = new StringBuilder();
                        if (hit != null) for (String k : new String[]{"opH", "mTC", "dwK", "Jzi", "FXO", "Az"}) {
                            try { if (Class.forName(k).isInstance(hit)) kinds.append(k).append(' '); } catch (Throwable e) {}
                        }
                        System.out.println("  path " + path + " -> " + (hit == null ? "null" : hit.getClass().getName()) + " [" + kinds + "] via " + how);
                        try {
                            Object g = Class.forName("PdY").getMethod("PDZ", String.class).invoke(inst, path);
                            System.out.println("    sgf.Gef -> " + (g == null ? "null" : g.getClass().getName()) + (g == hit ? " (same object)" : ""));
                        } catch (Throwable e) { System.out.println("    sgf.Gef threw " + (e instanceof InvocationTargetException ? e.getCause() : e)); }
                    }
                }
            } catch (Throwable t) {
                if (t instanceof InvocationTargetException) t = t.getCause();
                System.out.println("FAIL: " + t);
                for (Throwable c = t; c != null; c = c.getCause()) {
                    if (c != t) System.out.println(" cause: " + c);
                    StackTraceElement[] st = c.getStackTrace();
                    for (int i = 0; i < Math.min(12, st.length); i++) System.out.println("   at " + st[i]);
                }
            }
        }
        System.exit(0);
    }
}
