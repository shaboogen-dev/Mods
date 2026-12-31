import com.bitwig.flt.document.core.master.device.SiG; import com.bitwig.ramona.core.qAF; import com.bitwig.ramona.expression.eval.Yk; import com.bitwig.base.geom.DoubleRectangle; import java.io.*; import com.bitwig.ramona.core.jyE; import com.bitwig.ramona.core.ytz; import com.bitwig.flt.document.core.master.device.utt; import com.bitwig.flt.document.core.master.device.ZFS; import com.bitwig.flt.document.core.master.device.EXx; import com.bitwig.base.geom.uXa; import com.bitwig.ramona.core.dEy; import com.bitwig.ramona.core.wh2; import com.bitwig.ramona.core.ClS; import com.bitwig.ramona.core.uDD; import com.bitwig.ramona.core.oey; import com.bitwig.flt.document.core.master.device.bNN; import com.bitwig.flt.document.core.master.device.nWI; import com.bitwig.flt.document.core.master.device.GJP; import com.bitwig.flt.document.core.master.lOk; import com.bitwig.ramona.core.ytz; import com.bitwig.flt.document.core.master.device.EXx; import com.bitwig.flt.document.core.master.device.ZFS; import com.bitwig.flt.document.core.master.device.utt; import com.bitwig.flt.control_surface.values.RangedValueTarget;
import java.io.*; import com.bitwig.ramona.core.jyE; import com.bitwig.ramona.core.dEy; import com.bitwig.ramona.core.wh2; import com.bitwig.ramona.core.ClS; import com.bitwig.ramona.core.uDD; import com.bitwig.ramona.core.oey; import com.bitwig.flt.document.core.master.device.bNN; import com.bitwig.flt.document.core.master.device.nWI; import com.bitwig.flt.document.core.master.device.GJP; import com.bitwig.flt.document.core.master.lOk; import com.bitwig.ramona.core.ytz; import com.bitwig.flt.document.core.master.device.EXx; import com.bitwig.flt.document.core.master.device.ZFS; import com.bitwig.flt.document.core.master.device.utt; import com.bitwig.flt.control_surface.values.RangedValueTarget;
import java.lang.reflect.*;
import com.bitwig.flt.document.file.JSA;
import com.bitwig.flt.file.format.FloatDocumentRelatedFileFormat;

/**
 * Offline test of Pitches+'s panels on Bitwig 6.1.7's objects (check/check.py runs it). Reads a Grid test device into
 * Bitwig's document model with its own undo history, swaps Pitches+ into slot 1, builds the module's panels with
 * Bitwig's panel factory (expressions evaluated by Bitwig's expression engine), searches presses, runs cell clicks
 * through Bitwig's click drag and handle drags through Bitwig's point drag (begin, move, release script, end), each
 * followed by undo, redo and undo in separate UI events. Also prints what Bitwig's script engine does with whole and
 * decimal numbers and with chained effects (the TYPE and CHAIN lines). Built on the harness of
 * grid-panel-host-trace.md (its Undo and SlotSizeProbe). Read-only: nothing is written outside its work folder.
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
    static fNU T; static utt D; static EXx G; static VIQ K; static dgR DOC; static int CH, EV, REBINDS, REC; static boolean PENDING; static String LOG = "";
    static Object A0; static Wrh BOUND; static final java.util.LinkedHashMap<Object, String> ATOMS = new java.util.LinkedHashMap<>();
    static final String P = "CONTENTS/MODULES/1/CONTENTS/ATTACK";
    static String h(Object o) { if (o == null) return "null"; if (o instanceof String s) return s; return ATOMS.computeIfAbsent(o, k -> "atom" + (ATOMS.size() + 1)); }
    static Object at(String p) { try { return ((LRP) (Object) D).beI(p, Object.class); } catch (Throwable t) { return t.getClass().getSimpleName(); } }
    static final NVD VL = e -> EV++;
    static RangedValueTarget target(Wrh w) throws Throwable {
        String cn = "com.bitwig.flt.control_surface.values." + (w instanceof G33 ? "Decimal" : w instanceof EaH ? "Boolean" : w instanceof xHY ? "Indexed" : "Integer") + "ValueAtomValueTarget";
        Constructor<?> k = Class.forName(cn).getDeclaredConstructors()[0]; k.setAccessible(true); return (RangedValueTarget) k.newInstance(w);
    }
    static void rebind() { try { PENDING = false; REBINDS++; if (BOUND instanceof ytz y && y.M_()) LOG += "(old disposed at rebind) "; Object o = at(P); Wrh n = o instanceof Wrh w ? w : null; if (n == BOUND) return;
        if (BOUND != null) target(BOUND).getValueChangedEventSource().removeListener(VL); BOUND = n; if (n != null) target(n).getValueChangedEventSource().addListener(VL); } catch (Throwable t) { System.out.println("rebind " + t); } }
    static int listeners(Object atom) throws Throwable { int n = 0; for (Class<?> c = atom.getClass(); c != null; c = c.getSuperclass()) for (Field f : c.getDeclaredFields()) if (!Modifier.isStatic(f.getModifiers()) && f.getType() == uLF.class) { f.setAccessible(true); if (f.get(atom) instanceof uLF l) n += l.getListenerCount(); } return n; }
    static void step(String name, Run r) throws Throwable {
        java.util.concurrent.CountDownLatch l = new java.util.concurrent.CountDownLatch(1); Throwable[] x = {null};
        T.asyncExec(() -> { try { r.run(); } catch (Throwable t) { x[0] = t instanceof InvocationTargetException i ? i.getCause() : t; } });
        for (int i = 0; i < 3; i++) { java.util.concurrent.CountDownLatch q = new java.util.concurrent.CountDownLatch(1); T.asyncExec(q::countDown); q.await(20, java.util.concurrent.TimeUnit.SECONDS); }
        if (x[0] != null) { System.out.println("  " + name + " THREW " + x[0]); StackTraceElement[] st = x[0].getStackTrace(); for (int i = 0; i < Math.min(10, st.length); i++) System.out.println("      at " + st[i]); }
        T.asyncExec(() -> { try { report(name); } catch (Throwable t) { System.out.println(" report " + t); } l.countDown(); });
        if (!l.await(20, java.util.concurrent.TimeUnit.SECONDS)) System.out.println("  TIMEOUT " + name);
    }
    static void report(String name) throws Throwable {
        Object a = at(P); String mods = ""; for (Object m : G.dvk()) mods += names.getOrDefault(((ZFS) m).MvA().unz().toString(), "?") + "#" + Integer.toHexString(System.identityHashCode(m)).substring(0, 3) + " ";
        String ls = ""; for (Object o : ATOMS.keySet()) if (o instanceof ytz y) ls += ATOMS.get(o) + ":" + (y.M_() ? "disposed" : (y.u2t() ? "in" : "out")) + "/" + listeners(o) + "L ";
        if (true) return; System.out.println("[" + name + "] modules " + mods + "\n     path " + h(a) + " bound " + h(BOUND) + (BOUND == null ? "" : String.format(" norm %.3f text %s", target(BOUND).getCurrentNormalizedValue(), BOUND.rcd())) + " (in module " + (a instanceof ytz ya && ya.BBg(ZFS.class) == G.Anf(1)) + ") | stored knob " + h(K.beI()) + " | modules_changed " + CH + " seen " + LOG + "| rebinds " + REBINDS + " value events " + EV + " recreate events " + REC + " | " + ls);
        CH = 0; LOG = ""; EV = 0; REC = 0; REBINDS = 0;
    }
    static final java.util.Map<String, String> names = java.util.Map.of("5b7ab937-4f09-41fc-a379-983fb597b2ff", "AD", "7e09068b-fee5-457e-afe4-7017661ebbd3", "ADSR", "4ae6d37a-5412-4691-aa8b-261e94e60c59", "Saw", "9eaf8e7d-b8f7-4134-85c1-c7c77dd9fe92", "AR");
    static File FILE; static ZlD NOTES, PITCHES;
    static String arr(ZlD a, int n) { float[] v = a.unz(); StringBuilder s = new StringBuilder(); for (int i = 0; i < n; i++) s.append(String.format("%.4f ", v[i])); return s.toString(); }
    static void show(String w) { System.out.println("  " + w + ": NOTES " + arr(NOTES, 8) + "| PITCHES " + arr(PITCHES, 8)); }
    static void reload() throws Throwable {
        Method sv = null; for (Method m : utt.class.getMethods()) if (m.getParameterCount() == 1 && m.getParameterTypes()[0] == uRr.class && m.getName().equals("beI") && m.getReturnType() == AnQ.class) sv = m; Object pr = sv.invoke(D, new uRr((bNN) (Object) D));
        GJP g2 = (GJP) (Object) JSA.MgQ().beI(FILE);
        utt d2 = utt.beI(g2);
        VIQ k = null; for (Object o : ((wue) ((hWm) d2.edx()).beI(0).byf()).beI()) if (o instanceof VIQ v) k = v;
        Object before = ((LRP) (Object) d2).beI(P, Object.class);
        System.out.println("  fresh device: stored knob follows path " + (k.beI() == before));
        Method ap = null; for (Method m : utt.class.getMethods()) if (m.getName().equals("beI") && m.getParameterCount() == 2 && m.getParameterTypes()[0] == AnQ.class && m.getParameterTypes()[1] == PCp.class) ap = m; ap.invoke(d2, pr, new PCp((bNN) (Object) d2, "", false));
        EXx g = (EXx) ((LRP) (Object) d2).beI("CONTENTS/MODULES", Object.class);
        Object after = ((LRP) (Object) d2).beI(P, Object.class);
        System.out.println("  after the saved state: module 1 " + names.get(((ZFS) g.Anf(1)).MvA().unz().toString()) + ", stored knob follows path " + (k.beI() == after) + ", path still the built-in atom " + (before == after) + ", value " + ((Wrh) after).rcd());
    }
    static void tx(String n, Run r) throws Throwable { Method b = jyE.class.getDeclaredMethod("beI", String.class, dEy[].class); b.setAccessible(true); Method x = jyE.class.getDeclaredMethod("xgz"); x.setAccessible(true); System.out.println("  tx begin " + b.invoke(G, n, new dEy[0])); try { r.run(); } finally { x.invoke(G); } }
    static void swapTo(String uuid) throws Throwable { ZFS cur = (ZFS) G.Anf(1), nw = ZFS.Bqk(java.util.UUID.fromString(uuid)); Method m = EXx.class.getDeclaredMethod("beI", ZFS.class, ZFS.class); m.setAccessible(true); m.invoke(G, cur, nw); }
    static Object alloc(String c) throws Throwable { Field u = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe"); u.setAccessible(true); return ((sun.misc.Unsafe) u.get(null)).allocateInstance(Class.forName(c)); }
    static void set(Object o, Class<?> c, String f, Object v) throws Throwable { Field q = c.getDeclaredField(f); q.setAccessible(true); q.set(o, v); }
    static void layout(dwF w) throws Throwable { Method m = dwF.class.getDeclaredMethod("iL_"); m.setAccessible(true); try { m.invoke(w); } catch (InvocationTargetException e) { System.out.println("    layout of " + w.getClass().getSimpleName() + ": " + e.getCause()); } for (int i = 0; i < w.KkD(); i++) layout(w.n_(i)); }
    static Object def(Class<?> r) { return r == boolean.class ? (Object) false : r == int.class ? (Object) 0 : r == long.class ? (Object) 0L : r == double.class ? (Object) 0.0 : r == float.class ? (Object) 0f : null; }
    static Qly Pfx_(Qly fs, String dir) throws Throwable { Method m = Class.forName("Pfx").getDeclaredMethod("beI", Qly.class, UhI.class); m.setAccessible(true); return (Qly) m.invoke(null, fs, fs.beI(new File(dir))); }
    static Object[] boot() throws Throwable {
        Object app = alloc("com.bitwig.flt.app.testing.Mlq");
        set(null, drf.class, "beI", app);
        Qly fs = KZC.Gef(); Qly res = Pfx_(fs, "C:/Program Files/Bitwig Studio/resources/fonts");
        for (Class<?> c = drf.class; c != null; c = c.getSuperclass()) for (Field q : c.getDeclaredFields()) if (q.getType() == Qly.class && !Modifier.isStatic(q.getModifiers())) { q.setAccessible(true); q.set(app, res);  }
        for (Class<?> c = app.getClass(); c != null; c = c.getSuperclass()) for (Field q : c.getDeclaredFields()) if (!Modifier.isStatic(q.getModifiers())) { q.setAccessible(true); if (q.get(app) != null) continue; Class<?> ft = q.getType(); try { if (ft.isInterface() && ft.getName().equals("Qij")) q.set(app, java.lang.reflect.Proxy.newProxyInstance(ft.getClassLoader(), new Class<?>[]{ft}, (px, m, a) -> m.getReturnType() == String.class ? (a != null && a.length > 0 && a[0] instanceof String s ? s : "") : def(m.getReturnType())));
            else if (ft == java.util.Map.class) q.set(app, new java.util.HashMap<>()); else if (ft == java.util.List.class) q.set(app, new java.util.ArrayList<>()); else if (ft == java.util.Set.class) q.set(app, new java.util.HashSet<>()); } catch (Throwable x) { } }
        for (Class<?> c = app.getClass(); c != null; c = c.getSuperclass()) for (Field q : c.getDeclaredFields()) if (!Modifier.isStatic(q.getModifiers()) && q.getType() == doC.class) { q.setAccessible(true); q.set(app, new doC()); }
        set(app, drf.class, "zzi", new JvD((FGj) app));
        for (Class<?> c = app.getClass(); c != null; c = c.getSuperclass()) for (Field q : c.getDeclaredFields()) if (!Modifier.isStatic(q.getModifiers()) && q.getType() == Yk.class) { q.setAccessible(true); if (q.get(app) == null) q.set(app, new Yk()); }
        Object theme = Class.forName("com.bitwig.flt.widget.theme.ClS").getMethod("unz").invoke(null);
        set(app, drf.class, "ZRB", theme);
        return new Object[]{app, theme};
    }
    // ---------------------------------------------------------------- Pitches+ 0.4: the self-contained roll
    static final String PP = "2f5b8477-c575-4cde-96d8-852a8a08e21a";
    static tzZ Z; static int FAILS;
    static void ok(boolean c, String what) { System.out.println((c ? "  ok   " : "  FAIL ") + what); if (!c) FAILS++; }
    static Object param(String id) throws Throwable { return ((LRP) (Object) Z).beI(id, Object.class); }
    static Object CTX;
    /** A parameter's value as panel expressions and scripts see it: evaluated by Bitwig's expression engine. */
    static double val(String id) throws Throwable { if (CTX == null) CTX = aRI.beI(Z.beI(0), false); Object v = ((uB1) drf.EO().beI(id, (aRJ) CTX)).getValue(); return v instanceof Boolean b ? (b ? 1 : 0) : ((Number) v).doubleValue(); }
    static String notes() throws Throwable { StringBuilder s = new StringBuilder(); for (int k = 0; k < 64; k++) { double l = val("L" + k); if (l > 0.5) s.append(k).append('+').append(fmt(l)).append('@').append(fmt(val("P" + k))).append(' '); } return s.toString().trim(); }
    static String moves() throws Throwable { StringBuilder s = new StringBuilder(); for (int k = 0; k < 64; k++) if (val("M" + k) != k) s.append("M").append(k).append('=').append(fmt(val("M" + k))).append(' '); return s.toString().trim(); }
    static String fmt(double v) { return v == Math.rint(v) ? String.valueOf((long) v) : String.format("%.3f", v); }
    static void all(dwF w, Class<?> c, java.util.List<dwF> out) { if (c.isInstance(w)) out.add(w); for (int i = 0; i < w.KkD(); i++) all(w.n_(i), c, out); }
    static void tree(dwF w, java.util.Map<String, Integer> h) { h.merge(w.getClass().getSimpleName(), 1, Integer::sum); for (int i = 0; i < w.KkD(); i++) tree(w.n_(i), h); }
    static double[] off(dwF w, dwF target, double x, double y) { if (w == target) return new double[]{x, y}; for (int i = 0; i < w.KkD(); i++) { dwF c = w.n_(i); double[] r = off(c, target, x + c.um(), y + c.KLw()); if (r != null) return r; } return null; }
    static void shownAll(dwF w, java.util.Set<dwF> out) { if (!w.KrW()) return; out.add(w); for (int i = 0; i < w.KkD(); i++) shownAll(w.n_(i), out); }
    static boolean shown(dwF root, dwF w) { java.util.Set<dwF> s = new java.util.HashSet<>(); shownAll(root, s); return s.contains(w); }
    static Object event(Class<?> type, double x, double y) throws Throwable { Object e = alloc(type.getName());
        try { Method w = type.getMethod("wGt"); Class<?> r = w.getReturnType(); for (Class<?> c = type; c != null; c = c.getSuperclass()) for (Field q : c.getDeclaredFields()) if (q.getType() == r && !Modifier.isStatic(q.getModifiers())) { q.setAccessible(true); q.set(e, alloc(r.getName())); } } catch (NoSuchMethodException n) { } Field fx = dLd.class.getDeclaredField("unz"), fy = dLd.class.getDeclaredField("Anf"); fx.setAccessible(true); fy.setAccessible(true); fx.setDouble(e, x); fy.setDouble(e, y); return e; }
    static void call0(Object o, String n) throws Throwable { for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) { try { Method m = c.getDeclaredMethod(n); m.setAccessible(true); m.invoke(o); return; } catch (NoSuchMethodException e) { } } throw new NoSuchMethodException(n); }
    static String inner(Object session) { if (session instanceof dtx) for (Field f : dtx.class.getDeclaredFields()) if (f.getType() == dtt.class) { try { f.setAccessible(true); Object d = f.get(session); return d == null ? "null" : d.getClass().getName(); } catch (Throwable e) { return "?"; } } return "-"; }

    /** One built panel: the root, the cells in row-major order, the handles (start, end per slot), the shader views. */
    static class Face { aRC root; dwF roll; long rw, rh; java.util.List<dwF> buttons = new java.util.ArrayList<>(); java.util.List<dwF> cells = new java.util.ArrayList<>(), points = new java.util.ArrayList<>(), shaders = new java.util.ArrayList<>(), lines = new java.util.ArrayList<>(); long buildMs, layoutMs; String name; }
    static Face build(int pi) throws Throwable {
        Face f = new Face(); t1D pp = Z.beI(pi); f.name = new String[]{"Main", "Inspector", "Embed", "Editor"}[pi];
        long t0 = System.nanoTime(); f.root = aRC.Anf(pp); f.root.a_(NrF.beI()); f.root.Gef(NrF.beI()); f.buildMs = (System.nanoTime() - t0) / 1000000;
        relayout(f, pp.ymo() * 4 + 1, pp.PJ3() * 4 + 1);
        all(f.root, aPD.class, f.cells); while (f.cells.size() > 64 * 97) f.buttons.add(0, f.cells.remove(f.cells.size() - 1)); all(f.root, aUl.class, f.points); all(f.root, aQO.class, f.shaders);
        if (!f.shaders.isEmpty()) { f.roll = common(f.root, f.cells.get(0), f.shaders.get(0)); long[] sz = pi == 0 ? new long[]{164, 132} : pi == 3 ? new long[]{400, 250} : new long[]{288, 152}; f.rw = sz[0]; f.rh = sz[1]; rollLayout(f); }
        return f;
    }
    static java.util.List<dwF> path(dwF w, dwF target) { if (w == target) { java.util.List<dwF> l = new java.util.ArrayList<>(); l.add(w); return l; } for (int i = 0; i < w.KkD(); i++) { java.util.List<dwF> l = path(w.n_(i), target); if (l != null) { l.add(0, w); return l; } } return null; }
    static dwF common(dwF root, dwF a, dwF b) { java.util.List<dwF> pa = path(root, a), pb = path(root, b); dwF c = root; for (int i = 0; i < Math.min(pa.size(), pb.size()) && pa.get(i) == pb.get(i); i++) c = pa.get(i); return c; }
    static dwF parentOf(dwF w, dwF child) { for (int i = 0; i < w.KkD(); i++) { if (w.n_(i) == child) return w; dwF r = parentOf(w.n_(i), child); if (r != null) return r; } return null; }
    /** The roll alone at a panel's size: the offline theme lacks the fonts the labels and fields around it measure with. */
    static void rollLayout(Face f) throws Throwable { f.roll.beI(0L, 0L, f.rw, f.rh); layout(f.roll); }
    static java.util.List<dwF> allOf(dwF r) { java.util.List<dwF> l = new java.util.ArrayList<>(); all(r, dwF.class, l); return l; }
    static void relayout(Face f, long w, long h) throws Throwable { long t0 = System.nanoTime(); f.root.beI(0L, 0L, w, h); layout(f.root); f.layoutMs = (System.nanoTime() - t0) / 1000000; }
    static int shownCount(Face f, java.util.List<dwF> l) { java.util.Set<dwF> s = new java.util.HashSet<>(); shownAll(f.root, s); int n = 0; for (dwF w : l) if (s.contains(w)) n++; return n; }
    static dwF cell(Face f, int k, int row) { return f.cells.get(row * 64 + k); }
    static double[] centre(Face f, dwF w) { double[] a = off(f.roll, w, 0, 0); return new double[]{a[0] + w.rtK() / 2.0, a[1] + w.cBV() / 2.0}; }
    static double[] handle(Face f, int k, boolean end) { aUl p = (aUl) f.points.get(2 * k + (end ? 1 : 0)); double[] a = off(f.roll, p, 0, 0); return new double[]{a[0] + p.Bqk(false), a[1] + p.ymo(false)}; }
    static String press(Face f, double[] at) { dwt s = f.roll.Gef(at[0], at[1], eqv.sCA, new DoubleRectangle(at[0] - 2, at[1] - 2, 4, 4), 1); dtt d = f.roll.sCA(eqw.beI, at[0], at[1], eqv.sCA, 1);
        return (s == null ? "none" : s.getClass().getSimpleName()) + "(" + inner(s) + ")/" + (d == null ? "none" : d.getClass().getSimpleName()); }
    /** A gesture as Bitwig runs it: the drag search's drag, bound by Bitwig's adapter, started, pressed, moved, released and ended. */
    static String gesture(Face f, double[] from, double[][] path) throws Throwable {
        dtt d = f.roll.sCA(eqw.beI, from[0], from[1], eqv.sCA, 1);
        if (d == null) return "no drag";
        dwF owner = null; for (Class<?> c = d.getClass(); c != null && owner == null; c = c.getSuperclass()) for (Field q : c.getDeclaredFields()) { if (Modifier.isStatic(q.getModifiers()) || !dwF.class.isAssignableFrom(q.getType())) continue; q.setAccessible(true); if (q.get(d) instanceof dwF w) { owner = w; break; } }
        if (owner == null) return d.getClass().getSimpleName() + " with no widget";
        double[] a = off(f.roll, owner, 0, 0);
        new dtx(owner, d, from[0] - a[0], from[1] - a[1], eqv.sCA);
        call0(d, "BBg");
        d.beI((dLf) event(dLf.class, from[0], from[1]));
        for (double[] p : path) d.beI((dLk) event(dLk.class, p[0], p[1]));
        try { d.beI((dLg) event(dLg.class, path.length > 0 ? path[path.length - 1][0] : from[0], path.length > 0 ? path[path.length - 1][1] : from[1])); } catch (Throwable t) { if (t instanceof InvocationTargetException i) t = i.getCause(); return d.getClass().getSimpleName() + " release THREW " + t; }
        call0(d, "unz");
        return d.getClass().getSimpleName();
    }
    static dtt DRAG;
    /** A handle drag as Bitwig's point drag (aTH) runs it, each part in its own UI event: begin (its named action and press
     *  script), the move (the drag's own value targets set, as its move handler does; offline the display's pixel scale
     *  isn't bound, so the values are given, not pixels), and the end (the release script, then the action ends). */
    static Run[] handleDrag(Face f, int k, boolean end, Double x, Double y) {
        return new Run[]{
            () -> { double[] h = handle(f, k, end); aUl w = (aUl) f.points.get(2 * k + (end ? 1 : 0)); DRAG = w.Gef(eqw.beI, h[0] - off(f.roll, w, 0, 0)[0], h[1] - off(f.roll, w, 0, 0)[1], eqv.sCA, 1);
                    if (DRAG == null) { qAF qx = null, qy = null; Method bx = aUl.class.getDeclaredMethod("BBg", eqv.class), by = aUl.class.getDeclaredMethod("MgQ", eqv.class); bx.setAccessible(true); by.setAccessible(true); qx = (qAF) bx.invoke(w, eqv.sCA); qy = (qAF) by.invoke(w, eqv.sCA); Method mk = aUl.class.getDeclaredMethod("beI", qAF.class, qAF.class); mk.setAccessible(true); DRAG = (dtt) mk.invoke(w, qx, qy); }
                    new dtx(w, DRAG, 1, 1, eqv.sCA); call0(DRAG, "BBg"); System.out.println("   drag " + DRAG.getClass().getSimpleName()); },
            () -> { // what the drag writes as the mouse moves (offline its own value targets aren't connected to the parameters)
                    // (L and P are integer parameters: a drag sets whole values; M is decimal)
                    if (end) { if (x != null) script(f, "L" + k + ".set_value(" + Math.round(x) + ")"); }
                    else { if (x != null) script(f, "M" + k + ".set_value(" + x + ")"); if (y != null) script(f, "P" + k + ".set_value(" + Math.round(y) + ")"); } },
            () -> call0(DRAG, "unz")};
    }
    /** A click on a widget (a button), as Bitwig runs it: the widget's own drag for a left press, begun, released, ended. */
    static String click(dwF w) throws Throwable { dtt d = w.Gef(eqw.beI, 2, 2, eqv.sCA, 1); if (d == null) return "no drag"; new dtx(w, d, 2, 2, eqv.sCA); call0(d, "BBg");
        d.beI((dLf) event(dLf.class, 2, 2)); d.beI((dLg) event(dLg.class, 2, 2)); call0(d, "unz"); return d.getClass().getSimpleName(); }
    static String script(Face f, String s) throws Throwable { Method u = aPD.class.getDeclaredMethod("unz", String.class); u.setAccessible(true); u.invoke(f.cells.get(0), s); return s; }
    static String pointScript(Face f, String s) throws Throwable { Method u = aTG.class.getDeclaredMethod("beI", String.class); u.setAccessible(true); u.invoke(f.points.get(0), s); return s; }

    static String shift(String notes, int by) { StringBuilder b = new StringBuilder(); for (String n : notes.split(" ")) { int at = n.indexOf('@'); b.append(n, 0, at + 1).append(Integer.parseInt(n.substring(at + 1)) + by).append(' '); } return b.toString().trim(); }
    static Face MAIN, EDITOR, EMBED; static String BEFORE;
    /** Each case: what to do (one UI event or a gesture), then undo, redo and undo, each in its own event. */
    static void undoable(String name, Run act, String want) throws Throwable { undoable(name, new Run[]{act}, want); }
    static void undoable(String name, Run[] acts, String want) throws Throwable {
        String[] got = new String[1];
        step(name, () -> BEFORE = notes());
        for (int i = 0; i < acts.length; i++) step(name + " part " + (i + 1), acts[i]);
        step(name + " result", () -> got[0] = notes());
        ok(got[0].equals(want), name + ": " + got[0] + (got[0].equals(want) ? "" : "   (expected " + want + ")"));
        ok(moves().isEmpty(), name + ": every start handle back on its own step " + moves());
        step("undo " + name, () -> DOC.mEL());
        step("check", () -> ok(notes().equals(BEFORE), name + ": one undo restores " + (notes().equals(BEFORE) ? "it" : "only part: " + notes())));
        step("redo " + name, () -> DOC.LYs());
        step("check", () -> ok(notes().equals(want), name + ": redo " + notes()));
        step("undo again " + name, () -> DOC.mEL());
        step("check", () -> ok(notes().equals(BEFORE), name + ": undo again"));
    }

    static long used() { for (int i = 0; i < 3; i++) System.gc(); Runtime r = Runtime.getRuntime(); return r.totalMemory() - r.freeMemory(); }
    static void timeScripts(String file) throws Throwable {
        for (String line : java.nio.file.Files.readAllLines(java.nio.file.Path.of(file))) { String[] kv = line.split("	", 2); final String sc = kv[1];
            boolean point = kv[0].startsWith("start dot") || kv[0].startsWith("end dot");
            for (int warm = 0; warm < 3; warm++) step("warm", () -> { if (point) pointScript(MAIN, "M0.set_value(63)"); if (point) pointScript(MAIN, sc); else script(MAIN, sc); });
            long[] best = {Long.MAX_VALUE}; long[] total = {0};
            for (int rep = 0; rep < 20; rep++) step("time", () -> { if (point) script(MAIN, "M0.set_value(63)"); long t0 = System.nanoTime(); if (point) pointScript(MAIN, sc); else script(MAIN, sc); long d = System.nanoTime() - t0; best[0] = Math.min(best[0], d); total[0] += d; });
            System.out.println(String.format("COST script %s (%d chars): best %.2f ms, mean %.2f ms", kv[0], sc.length(), best[0] / 1e6, total[0] / 20 / 1e6));
        }
    }
    static void run(Object inst) throws Throwable {
        D = (utt) inst; G = (EXx) at("CONTENTS/MODULES");
        T = new fNU("probe-ui"); T.start();
        step("realm", () -> { ClS realm = new wh2((ytz) (Object) D, false, 0, 0, "probe", T, true); uDD me = new uDD("me", 0); Method add = ClS.class.getDeclaredMethod("sCA", oey.class); add.setAccessible(true); add.invoke(realm, me); Method push = ClS.class.getDeclaredMethod("beI", oey.class); push.setAccessible(true); push.invoke(realm, me); });
        step("doc", () -> { File f = new File("undo-" + System.nanoTime()).getAbsoluteFile(); Field af = lOk.class.getDeclaredField("BBg"); af.setAccessible(true); DOC = new dgR((ytz) (Object) D, f, "probe", (arz) af.get(null)); });
        step("swap module 1 to Pitches+", () -> { long m0 = used(); long t0 = System.nanoTime(); tx("swap", () -> swapTo(PP)); long dt = (System.nanoTime() - t0) / 1000000; System.out.println("COST insert (read the module file, compile its Nitro, create the module): " + dt + " ms, " + (used() - m0) / 1000000 + " MB of memory"); });
        step("engine graph", () -> {
            // Bitwig's own network builder (uDy) over the Grid device's component network, as the document does when the
            // module is inserted: graph feedback (a cycle) throws eIz, an unconnected required input logs a rejection.
            Object o = G; while (o != null && !(o instanceof SiG)) o = ((ytz) o).L_();
            if (o == null) { System.out.println("GRAPH: no network above the modules"); return; }
            try { uDy g = new uDy((SiG) o); g.beI(new java.util.ArrayList<ca>()); ok(true, "Bitwig's network builder takes the module: no graph feedback"); }
            catch (Throwable t) { if (t instanceof InvocationTargetException i) t = i.getCause(); ok(false, "Bitwig's network builder refuses the module: " + t.getClass().getName() + (t.getClass().getName().equals("eIz") ? " (graph feedback)" : "")); }
        });
        if (System.getenv("PP_INSERT_ONLY") != null) System.exit(0);
        step("ui", () -> { boot(); Z = ((ZFS) G.Anf(1)).MvA(); });
        step("diagnose", () -> {
            Object a = param("L0"); System.out.println("DIAG L0 class " + a.getClass().getName());
            for (Class<?> c = a.getClass(); c != null; c = c.getSuperclass()) for (Method m : c.getDeclaredMethods()) if (m.getParameterCount() == 0 && (m.getReturnType() == double.class || m.getReturnType() == Object.class || m.getReturnType() == Double.class) && !Modifier.isStatic(m.getModifiers())) { try { m.setAccessible(true); System.out.println("DIAG   " + c.getName() + "." + m.getName() + " -> " + m.invoke(a)); } catch (Throwable t) {} }
            t1D pp = Z.beI(0); Object ctx = aRI.beI(pp, false);
            for (String e : new String[]{"STEPS > 3", "STEPS > 30", "L0 > 0.5 && STEPS > 0", "L1 > 0.5 && STEPS > 1", "ZOOM_Y * 24 >= 24", "ZOOM_Y * 24 >= 25", "P11", "(SCROLL_Y - ZOOM_Y) * 12 - 0.5", "STEPS"}) {
                try { Object v = drf.EO().beI(e, (aRJ) ctx); System.out.println("DIAG expr '" + e + "' -> " + ((uB1) v).getValue()); } catch (Throwable t) { if (t instanceof InvocationTargetException i) t = i.getCause(); System.out.println("DIAG expr '" + e + "' THREW " + t); }
            }
        });
        step("panels", () -> {
            System.out.println("PANELS " + Z.ccv());
            for (int pi = 0; pi < Z.ccv(); pi++) { long m0 = used(); Face f = build(pi); System.out.println("COST panel " + pi + ": " + (used() - m0) / 1000000 + " MB of memory while built");
                java.util.Map<String, Integer> h = new java.util.TreeMap<>(); tree(f.root, h);
                System.out.println("PANEL " + pi + " " + f.name + ": built in " + f.buildMs + " ms, laid out in " + f.layoutMs + " ms; " + allOf(f.root).size() + " widgets; clickables " + f.cells.size() + " (shown " + shownCount(f, f.cells) + "), points " + f.points.size() + " (shown " + shownCount(f, f.points) + "), shader views " + f.shaders.size());
                if (pi == 0) MAIN = f; if (pi == 2) EMBED = f; if (pi == 3) EDITOR = f;
            }
        });
        for (Face f : new Face[]{MAIN, EDITOR, EMBED}) { if (f == null) { ok(false, "a panel with the roll is missing"); continue; }
            final Face F = f;
            step("tree " + f.name, () -> { if (F == MAIN) { System.out.println("TREE roll " + F.roll.getClass().getSimpleName() + " " + F.roll.rtK() + "x" + F.roll.cBV()); for (int i = 0; i < F.roll.KkD(); i++) { dwF c = F.roll.n_(i); System.out.println("TREE  child " + i + " " + c.getClass().getSimpleName() + " at " + c.um() + "," + c.KLw() + " " + c.rtK() + "x" + c.cBV() + " kids " + c.KkD()); if (c.KkD() > 0) { dwF g = c.n_(0); System.out.println("TREE    first " + g.getClass().getSimpleName() + " at " + g.um() + "," + g.KLw() + " " + g.rtK() + "x" + g.cBV() + " kids " + g.KkD() + " pref " + g.ttX().MgQ() + "x" + g.ttX().BBg() + " min " + g.MrF().MgQ() + "x" + g.MrF().BBg()); if (g.KkD() > 0) { dwF h = g.n_(0); System.out.println("TREE      first " + h.getClass().getSimpleName() + " " + h.rtK() + "x" + h.cBV() + " pref " + h.ttX().MgQ() + "x" + h.ttX().BBg() + " min " + h.MrF().MgQ() + "x" + h.MrF().BBg() + " max " + h.uzt().MgQ()); } } } } });
            step("geometry " + f.name, () -> {
                ok(F.cells.size() == 64 * 97, F.name + ": 64 x 97 cells built");
                ok(shownCount(F, F.cells) == 16 * 25, F.name + ": 16 steps x 25 rows shown (Steps 16, Octaves 1): " + shownCount(F, F.cells));
                ok(F.points.size() == 128, F.name + ": two handles per slot built");
                ok(shownCount(F, F.points) == 12, F.name + ": handles shown for the 6 notes in 16 steps: " + shownCount(F, F.points));
                ok(F.shaders.size() == 2, F.name + ": two shader views");
                dwF c0 = cell(F, 0, 0), c1 = cell(F, 15, 24); double[] a = off(F.roll, c0, 0, 0), b = off(F.roll, c1, 0, 0);
                System.out.println("   " + F.name + ": cell (0,0) at " + fmt(a[0]) + "," + fmt(a[1]) + " " + c0.rtK() + "x" + c0.cBV() + "; cell (15,24) at " + fmt(b[0]) + "," + fmt(b[1]) + " " + c1.rtK() + "x" + c1.cBV());
                for (int k : new int[]{0, 4, 11}) { aUl pt = (aUl) F.points.get(2 * k), pe = (aUl) F.points.get(2 * k + 1); double[] po = off(F.roll, pt, 0, 0);
                    System.out.println("HANDLE " + F.name + " slot " + k + ": point widget at " + fmt(po[0]) + "," + fmt(po[1]) + " " + pt.rtK() + "x" + pt.cBV() + " start x " + fmt(pt.Bqk(false)) + " y " + fmt(pt.ymo(false)) + " | end x " + fmt(pe.Bqk(false)) + " y " + fmt(pe.ymo(false)) + " | cell centre " + fmt(centre(F, cell(F, k, 0))[0])); }
                double worst = 0; String where = "";
                int[][] heads = {{0, 0}, {3, 3}, {4, 7}, {8, 5}, {9, 3}, {11, 10}};
                for (int[] n : heads) { double[] h = handle(F, n[0], false), c = centre(F, cell(F, n[0], 12 - n[1])); double d = Math.max(Math.abs(h[0] - c[0]), Math.abs(h[1] - c[1])); if (d > worst) { worst = d; where = "note at step " + n[0]; } }
                System.out.println("   (offline the handles' values and the plot's range aren't bound, so this is not a check) " + F.name + ": start handles off their cells by up to " + fmt(Math.round(worst * 10) / 10.0) + " px (worst: " + where + ")");
                double[] e = handle(F, 11, true); dwF last = cell(F, 14, 2); double[] la = off(F.roll, last, 0, 0);
                System.out.println("   (not a check) " + F.name + ": the end handle of the note at step 11 on its last cell's right edge (" + fmt(e[0]) + "," + fmt(e[1]) + " vs " + fmt(la[0] + last.rtK()) + "," + fmt(la[1] + last.cBV() / 2.0) + ")");
                System.out.println("   " + F.name + " press at an empty cell (step 2, pitch 5): " + press(F, centre(F, cell(F, 2, 7))));
                System.out.println("   " + F.name + " press at a note's tail cell (step 5, pitch 7): " + press(F, centre(F, cell(F, 5, 5))));
                System.out.println("   " + F.name + " press on a start handle (step 4): " + press(F, handle(F, 4, false)));
                System.out.println("   " + F.name + " press on an end handle (step 11): " + press(F, handle(F, 11, true)));
                System.out.println("   " + F.name + " press at a hidden step (step 20): " + press(F, new double[]{off(F.roll, cell(F, 15, 7), 0, 0)[0] + 3 * cell(F, 15, 7).rtK(), centre(F, cell(F, 15, 7))[1]}));
            });
        }
        String start = "0+2@0 3+1@3 4+3@7 8+1@5 9+1@3 11+4@10 16+2@0 19+1@3 20+3@7 24+1@5 25+1@3 27+4@10 32+2@0 35+1@3 36+3@7 40+1@5 41+1@3 43+4@10 48+2@0 51+1@3 52+3@7 56+1@5 57+1@3 59+4@10";
        step("defaults", () -> ok(notes().equals(start), "the default pattern: " + notes()));
        String tail = start.substring("0+2@0 3+1@3 4+3@7 8+1@5 9+1@3 11+4@10".length());
        for (Face f : new Face[]{MAIN, EDITOR}) { final Face F = f; final String p = F.name + ": ";
            undoable(p + "click an empty cell (step 2, pitch 5): a note", () -> System.out.println("   " + gesture(F, centre(F, cell(F, 2, 7)), new double[0][])), "0+2@0 2+1@5 3+1@3 4+3@7 8+1@5 9+1@3 11+4@10" + tail);
            undoable(p + "click a note's tail (step 1, pitch 0): a new note there", () -> System.out.println("   " + gesture(F, centre(F, cell(F, 1, 12)), new double[0][])), "0+2@0 1+1@0 3+1@3 4+3@7 8+1@5 9+1@3 11+4@10" + tail);
            undoable(p + "click a start handle (step 3): deleted", handleDrag(F, 3, false, null, null), "0+2@0 4+3@7 8+1@5 9+1@3 11+4@10" + tail);
            undoable(p + "drag the note at step 4 to step 6, up to 9.3: moved, pitch snapped", handleDrag(F, 4, false, 6.0, 9.3), "0+2@0 3+1@3 6+3@9 8+1@5 9+1@3 11+4@10" + tail);
            undoable(p + "drag the note at step 8 up to 5.8: pitch only", handleDrag(F, 8, false, null, 5.8), "0+2@0 3+1@3 4+3@7 8+1@6 9+1@3 11+4@10" + tail);
            undoable(p + "drag the note at step 9 onto step 12, inside a later note's run: copied there", handleDrag(F, 9, false, 12.0, 3.1), "0+2@0 3+1@3 4+3@7 8+1@5 11+4@10 12+1@3" + tail);
            undoable(p + "drag the end of the note at step 11 to 13.4: shorter (2 steps)", handleDrag(F, 11, true, 2.4, null), "0+2@0 3+1@3 4+3@7 8+1@5 9+1@3 11+2@10" + tail);
            undoable(p + "drag the end of the note at step 3 past the last step: stops at it", handleDrag(F, 3, true, 40.0, null), "0+2@0 3+13@3 4+3@7 8+1@5 9+1@3 11+4@10" + tail);
            undoable(p + "drag the end of the note at step 0 to nothing: at least one step", handleDrag(F, 0, true, 0.2, null), "0+1@0 3+1@3 4+3@7 8+1@5 9+1@3 11+4@10" + tail);
        }
        undoable("Editor: up", () -> System.out.println("   " + click(EDITOR.buttons.get(0))), shift(start, 1));
        undoable("Editor: down", () -> System.out.println("   " + click(EDITOR.buttons.get(1))), shift(start, -1));
        undoable("Editor: Clear", () -> System.out.println("   " + click(EDITOR.buttons.get(2))), "");
        // Scripts on their own, in Bitwig's script engine (as a click runs them), and visibility after changing the view.
        step("steps 8, octaves 2, offset 1", () -> script(MAIN, "STEPS.set_value(8);ZOOM_Y.set_value(2);SCROLL_Y.set_value(1)"));
        step("rebuild", () -> { for (int pi : new int[]{0, 2, 3}) { Face f = build(pi);
            ok(shownCount(f, f.cells) == 8 * 49, f.name + ", rebuilt after Steps 8, Octaves 2: 8 steps x 49 rows shown: " + shownCount(f, f.cells));
            ok(shownCount(f, f.points) == 6, f.name + ", rebuilt: handles of the 3 notes in 8 steps: " + shownCount(f, f.points)); } });
        step("back", () -> script(MAIN, "STEPS.set_value(16);ZOOM_Y.set_value(1);SCROLL_Y.set_value(0)"));
        if (System.getProperty("pp.scripts") != null) timeScripts(System.getProperty("pp.scripts"));
        System.out.println("RESULT " + (FAILS == 0 ? "PANEL_OK" : "PANEL_FAIL " + FAILS));
        System.exit(0);
    }
    static String last;
    static java.util.Map<java.util.UUID, java.io.File> LIB;
    /** UUID -> installed library file (devices, modules, modulators), read with Bitwig's own metadata reader. */
    static synchronized java.util.Map<java.util.UUID, java.io.File> library() {
        if (LIB != null) return LIB;
        LIB = new java.util.HashMap<>();
        FloatDocumentRelatedFileFormat f = FloatDocumentRelatedFileFormat.PJ3();
        for (String sub : new String[]{"modules", "devices", "modulators"}) {
            java.io.File[] fs = new java.io.File(System.getProperty("installationRoot"), "Library/" + sub).listFiles();
            if (fs == null) continue;
            for (java.io.File x : fs) {
                try {
                    Object id = f.Gef(x).get("device_uuid");
                    if (id != null) LIB.put(java.util.UUID.fromString(id.toString()), x);
                } catch (Throwable t) { }
            }
        }
        LIB.put(java.util.UUID.fromString("2f5b8477-c575-4cde-96d8-852a8a08e21a"), new java.io.File(System.getProperty("roll.file")));
        System.out.println("library: " + LIB.size() + " files");
        return LIB;
    }
    public static void main(String[] a) throws Throwable {
        Class<?> dgaC = Class.forName("dga");
        Object dga = dgaC.getConstructor().newInstance();
        Method merge = dgaC.getMethod("beI", dgaC);
        java.util.List<String> todo = new java.util.ArrayList<>(java.nio.file.Files.readAllLines(java.nio.file.Path.of(a[0])));
        for (int pass = 0; pass < 4 && !todo.isEmpty(); pass++) {
            java.util.List<String> failed = new java.util.ArrayList<>();
            for (String c : todo) if (!call(c, dga)) failed.add(c);
            if (failed.size() == todo.size()) break;
            todo = failed;
        }
        if (!todo.isEmpty()) System.out.println("not registered: " + todo);
        try { Class.forName("com.bitwig.ramona.protocol.Pv").getMethod("sCA").invoke(null); } catch (Throwable t) { System.out.println("  protocol Pv: " + t); }
        try { Class.forName("qt").getMethod("beI").invoke(null); } catch (Throwable t) { System.out.println("  qt: " + (t instanceof InvocationTargetException ? t.getCause() : t)); }
        Method init = null;
        for (Method m : JSA.class.getMethods()) if (Modifier.isStatic(m.getModifiers()) && m.getParameterCount() == 1 && m.getParameterTypes()[0] == dgaC) init = m;
        init.invoke(null, dga);
        try {
            Class<?> nrg = Class.forName("NrG");
            Object stub = java.lang.reflect.Proxy.newProxyInstance(nrg.getClassLoader(), new Class<?>[]{nrg}, (px, m, args) -> {
                if (m.getName().equals("zNO") && m.getReturnType() == dgaC) return dga;
                if (args != null && args.length == 1 && args[0] instanceof java.util.UUID && m.getReturnType() == java.io.File.class) {
                    java.io.File f = library().get(args[0]);
                    if (System.getenv("STUBLOG") != null) System.out.println("  lookup " + args[0] + " -> " + f);
                    return f;
                }
                Class<?> r = m.getReturnType();
                if (r == boolean.class) return false;
                if (r == int.class || r == short.class || r == byte.class) return 0;
                if (r == long.class) return 0L; if (r == double.class) return 0.0; if (r == float.class) return 0f;
                if (r.getName().equals("NaA") || r.getName().equals("QqB")) {
                    Class<?> iig = Class.forName("iiG");
                    Object ip = java.lang.reflect.Proxy.newProxyInstance(iig.getClassLoader(), new Class<?>[]{iig}, (p2, m2, a2) -> {
                        Class<?> r2 = m2.getReturnType();
                        if (r2 == boolean.class) return false; if (r2 == int.class) return 0; if (r2 == long.class) return 0L; return null; });
                    return r.getConstructor(iig, int.class).newInstance(ip, 16);
                }
                if (r.getName().equals("Qij")) return java.lang.reflect.Proxy.newProxyInstance(r.getClassLoader(), new Class<?>[]{r}, (p3, m3, a3) -> m3.getReturnType() == String.class ? (a3 != null && a3.length > 0 && a3[0] instanceof String s0 ? s0 : "") : m3.getReturnType() == boolean.class ? (Object) false : null);
                if (r == java.util.Locale.class) return java.util.Locale.ENGLISH;
                if (r == String.class) return "";
                if (r == java.util.List.class) return new java.util.ArrayList<>();
                if (r == java.util.Collection.class) return new java.util.ArrayList<>();
                if (r == java.util.Map.class) return new java.util.HashMap<>();
                if (r == java.util.Set.class) return new java.util.HashSet<>();
                if (r == java.io.File.class) return new java.io.File("stubhome").getAbsoluteFile();
                if (r.getName().equals("Axk")) return r.getMethod("sCA").invoke(null);
                if (false) for (Method sm : r.getDeclaredMethods())
                    if (Modifier.isStatic(sm.getModifiers()) && Modifier.isPublic(sm.getModifiers()) && sm.getParameterCount() == 0 && sm.getReturnType() == r) {
                        Object v = sm.invoke(null);
                        if (v != null) { if (System.getenv("STUBLOG") != null) System.out.println("  stub call " + m.getName() + " -> " + r.getName() + "." + sm.getName() + "()"); return v; }
                    }
                if (System.getenv("STUBLOG") != null) System.out.println("  stub call " + m.getName() + " -> null (" + r.getName() + ")");
                return null;
            });
            Field g = Class.forName("XAe").getDeclaredField("Gef"); g.setAccessible(true); g.set(null, stub);
            Field d = Class.forName("DeC").getDeclaredField("Gef"); d.setAccessible(true); if (d.getType().isInstance(stub)) d.set(null, stub); else System.out.println("DeC.Gef not an NrG");
        } catch (Throwable t) { System.out.println("stub failed: " + t); }
        try {
            Field f = Class.forName("com.bitwig.nitro.tIb").getDeclaredField("BBg"); f.setAccessible(true);
            if (f.get(null) == null) Class.forName("com.bitwig.nitro.tIb").getMethod("beI", String.class).invoke(null, "6.1.7 - f60090b56c1383e412bafe47e51a6fd83e2a7911");
        } catch (Throwable t) { System.out.println("nitro cache version: " + t); }
        System.out.println("registry ready");
        for (String p : java.util.Arrays.copyOfRange(a, 1, a.length)) {
            System.out.println("== " + p);
            try {
                Object r = JSA.MgQ().beI(new File(p));
                System.out.println("read OK: " + (r == null ? null : r.getClass().getName()));
                if (System.getenv("NOCONVERT") == null) {
                    Class<?> gjp = Class.forName("com.bitwig.flt.document.core.master.device.GJP");
                    Method conv = Class.forName("com.bitwig.flt.document.core.master.device.utt").getMethod("beI", gjp);
                    Object inst = conv.invoke(null, r);
                    System.out.println("convert OK: " + (inst == null ? null : inst.getClass().getName()));
                    FILE = new File(p); run(inst);
                    String paths = System.getenv("PROBE_PATHS");
                    if (paths != null) for (String path : paths.split(";")) {
                        Object hit = null; String how = "";
                        for (Method m : inst.getClass().getMethods()) {
                            Class<?>[] ps = m.getParameterTypes();
                            if (ps.length == 2 && ps[0] == String.class && ps[1] == Class.class && m.getReturnType().getName().endsWith("YxJ")) {
                                try { hit = m.invoke(inst, path, Object.class); how = m.getDeclaringClass().getName() + "." + m.getName() + "(String,Class)"; }
                                catch (Throwable e) { how = m.getName() + " threw " + (e instanceof InvocationTargetException ? e.getCause() : e); }
                                break;
                            }
                        }
                        StringBuilder kinds = new StringBuilder();
                        if (hit != null) for (String k : new String[]{"Wrh", "G33", "xHY", "EaH", "NXx", "xdh"}) {
                            try { if (Class.forName(k).isInstance(hit)) kinds.append(k).append(' '); } catch (Throwable e) {}
                        }
                        System.out.println("  path " + path + " -> " + (hit == null ? "null" : hit.getClass().getName()) + " [" + kinds + "] via " + how);
                        try {
                            Object g = Class.forName("sgf").getMethod("Gef", String.class).invoke(inst, path);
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
