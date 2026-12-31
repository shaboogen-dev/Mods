import com.bitwig.graphics.mew; import com.bitwig.flt.document.core.master.device.kuH; import com.bitwig.ramona.core.Myd; import com.bitwig.ramona.expression.eval.h1p; import com.bitwig.base.geom.DoubleRectangle; import java.io.*; import com.bitwig.ramona.core.BCN; import com.bitwig.ramona.core.hjh; import com.bitwig.flt.document.core.master.device.OnC; import com.bitwig.flt.document.core.master.device.Uek; import com.bitwig.flt.document.core.master.device.uGQ; import com.bitwig.base.geom.PPh; import com.bitwig.ramona.core.fIB; import com.bitwig.ramona.core.TBX; import com.bitwig.ramona.core.znd; import com.bitwig.ramona.core.PBA; import com.bitwig.ramona.core.voa; import com.bitwig.flt.document.core.master.device.A1A; import com.bitwig.flt.document.core.master.device.mcM; import com.bitwig.flt.document.core.master.device.VyR; import com.bitwig.flt.document.core.master.nk; import com.bitwig.ramona.core.hjh; import com.bitwig.flt.document.core.master.device.uGQ; import com.bitwig.flt.document.core.master.device.Uek; import com.bitwig.flt.document.core.master.device.OnC; import com.bitwig.flt.control_surface.values.RangedValueTarget;
import java.io.*; import com.bitwig.ramona.core.BCN; import com.bitwig.ramona.core.fIB; import com.bitwig.ramona.core.TBX; import com.bitwig.ramona.core.znd; import com.bitwig.ramona.core.PBA; import com.bitwig.ramona.core.voa; import com.bitwig.flt.document.core.master.device.A1A; import com.bitwig.flt.document.core.master.device.mcM; import com.bitwig.flt.document.core.master.device.VyR; import com.bitwig.flt.document.core.master.nk; import com.bitwig.ramona.core.hjh; import com.bitwig.flt.document.core.master.device.uGQ; import com.bitwig.flt.document.core.master.device.Uek; import com.bitwig.flt.document.core.master.device.OnC; import com.bitwig.flt.control_surface.values.RangedValueTarget;
import java.lang.reflect.*;
import com.bitwig.flt.document.file.jkG;
import com.bitwig.flt.file.format.FloatDocumentRelatedFileFormat;

/**
 * Offline test of Framework: Nitro Devices' piano-roll item in Pitches+'s panels on Bitwig 6.1.10's objects (check/check.py
 * runs it, with the framework's helper jar as the loader translated it for 6.1.10). The factory's builder for groups is
 * wrapped the way the framework's hook patches the call. Earlier text, from PanelCheck: Offline test of Pitches+'s panels on Bitwig 6.1.10's objects (check/check.py runs it). Reads a Grid test device into
 * Bitwig's document model with its own undo history, swaps Pitches+ into slot 1, builds the module's panels with
 * Bitwig's panel factory (expressions evaluated by Bitwig's expression engine), searches presses, runs cell clicks
 * through Bitwig's click drag and handle drags through Bitwig's point drag (begin, move, release script, end), each
 * followed by undo, redo and undo in separate UI events. Also prints what Bitwig's script engine does with whole and
 * decimal numbers and with chained effects (the TYPE and CHAIN lines). Built on the harness of
 * grid-panel-host-trace.md (its Undo and SlotSizeProbe). Read-only: nothing is written outside its work folder.
 */
public class ItemCheck {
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

    static void run(Object inst) throws Throwable {
        D = (OnC) inst; G = (uGQ) at("CONTENTS/MODULES");
        T = new bjJ("probe-ui"); T.start();
        step("realm", () -> { znd realm = new TBX((hjh) (Object) D, false, 0, 0, "probe", T, true); PBA me = new PBA("me", 0); Method add = znd.class.getDeclaredMethod("oUy", voa.class); add.setAccessible(true); add.invoke(realm, me); Method push = znd.class.getDeclaredMethod("sxw", voa.class); push.setAccessible(true); push.invoke(realm, me); });
        step("doc", () -> { File f = new File("undo-" + System.nanoTime()).getAbsoluteFile(); Field af = nk.class.getDeclaredField("FUU"); af.setAccessible(true); DOC = new dgS((hjh) (Object) D, f, "probe", (BKY) af.get(null)); });
        step("swap module 1 to Pitches+", () -> tx("swap", () -> swapTo(PP)));
        step("ui", () -> { boot(); for (Class<?> c = Class.forName("dqY"); c != null; c = c.getSuperclass()) for (Field q : c.getDeclaredFields()) if (!Modifier.isStatic(q.getModifiers()) && q.getType() == h1p.class) { q.setAccessible(true); if (q.get(dqY.qXe()) == null) q.set(dqY.qXe(), new h1p()); }
            Z = ((Uek) G.t3(1)).voz(); ROLLA = (Izn) ((KDh) (Object) Z).sxw("ROLL", Object.class); });
        step("engine graph", () -> { Object o = G; while (o != null && !(o instanceof kuH)) o = ((hjh) o).L_();
            try { new IxE((kuH) o).sxw(new java.util.ArrayList<MKE>()); ok(true, "Bitwig's network builder takes the module: no graph feedback"); }
            catch (Throwable t) { if (t instanceof InvocationTargetException i) t = i.getCause(); ok(false, "Bitwig's network builder refuses the module: " + t); } });
        java.util.Map<Integer, aRl> map = factoryMap(); aRl original = map.get(1681); Hooked hooked = new Hooked(original);
        Face[] faces = new Face[4];
        step("faces", () -> { map.put(1681, hooked);
            long[][] sizes = {{164, 132}, {0, 0}, {288, 152}, {400, 250}};
            for (int pi : new int[]{0, 2, 3}) { Face f = build(pi, sizes[pi][0], sizes[pi][1]); faces[pi] = f;
                ok(f.roll != null && named(f.root, "PianoRoll").size() == 1, f.name + ": the framework's piano roll built for the marker (1 roll), in " + f.ms + " ms");
                if (f.roll == null) continue;
                int[] n = {0}; mew g = (mew) java.lang.reflect.Proxy.newProxyInstance(mew.class.getClassLoader(), new Class<?>[]{mew.class}, (p, m, a) -> { n[0]++; return def(m.getReturnType()); });
                f.roll.sxw(g); ok(n[0] > 100, f.name + ": painted (" + n[0] + " canvas calls)");
                double sw = f.roll.vN() / 16.0, rh = f.roll.COd() / 25.0;
                System.out.println("   " + f.name + " press on an empty cell: " + press(f, 2.5 * sw, (12 - 5 + 0.5) * rh));
                ok(press(f, 2.5 * sw, (12 - 5 + 0.5) * rh).contains("PianoRoll$Drag)/patchbay.mods.nitro_panel_items.PianoRoll$Drag"), f.name + ": Bitwig's press and drag searches end in the roll's drag");
            }
            Face help = new Face(); wAV pp = Z.sxw(0); // a marker outside a module's contents (no owner): Bitwig's group
            map.put(1681, original);
        });
        step("other items", () -> { map.put(1681, hooked); hooked.calls = 0; Face f = build(1, 0, 0); ok(named(f.root, "PianoRoll").isEmpty(), "Inspector: no roll (no marker), " + hooked.calls + " groups left to Bitwig"); map.put(1681, original); });
        step("octave labels", () -> { Object ctx = aRl.sxw(Z.sxw(3), false); String got = "";
            for (String e : new String[]{"((SCROLL_Y+ZOOM_Y)*12+60).midiKey", "(SCROLL_Y*12+60).midiKey", "((SCROLL_Y-ZOOM_Y)*12+60).midiKey"}) got += ((lUw) dqY.qXe().sxw(e, (aRm) ctx)).getValue() + " ";
            ok(got.trim().equals("C4 C3 C2"), "Editor: the octave labels' expressions give " + got.trim() + " at the defaults, as Pitches shows (C4 C3 C2)"); });
        String start = "0+2@0 3+1@3 4+3@7 8+1@5 9+1@3 11+4@10";
        step("defaults", () -> ok(notes().equals(start), "the default pattern: " + notes()));
        for (int pi : new int[]{0, 3, 2}) { final Face f = faces[pi]; if (f == null || f.roll == null) continue; final String p = f.name + ": ";
            final double sw = f.roll.vN() / 16.0, rh = f.roll.COd() / 25.0;
            java.util.function.DoubleUnaryOperator X = s -> (s + 0.3) * sw; java.util.function.DoubleUnaryOperator Y = st -> (12 - st + 0.5) * rh;
            undoable(p + "click an empty cell (step 2, semitone 5): a note", () -> System.out.println("   " + gesture(f, new double[][]{{X.applyAsDouble(2), Y.applyAsDouble(5)}})), "0+2@0 2+1@5 3+1@3 4+3@7 8+1@5 9+1@3 11+4@10");
            undoable(p + "click a note (step 12): deleted", () -> gesture(f, new double[][]{{X.applyAsDouble(12), Y.applyAsDouble(10)}}), "0+2@0 3+1@3 4+3@7 8+1@5 9+1@3");
            undoable(p + "drag the end of the note at step 0 to step 2: stretched over the rest", () -> gesture(f, new double[][]{{1.95 * sw, Y.applyAsDouble(0)}, {X.applyAsDouble(2), Y.applyAsDouble(0)}}), "0+3@0 3+1@3 4+3@7 8+1@5 9+1@3 11+4@10");
            undoable(p + "drag the note at step 4 up two semitones", () -> gesture(f, new double[][]{{X.applyAsDouble(5), Y.applyAsDouble(7)}, {X.applyAsDouble(5), Y.applyAsDouble(8)}, {X.applyAsDouble(5), Y.applyAsDouble(9)}}), "0+2@0 3+1@3 4+3@9 8+1@5 9+1@3 11+4@10");
            undoable(p + "drag the note at step 8 to step 10: moved in time", () -> gesture(f, new double[][]{{X.applyAsDouble(8), Y.applyAsDouble(5)}, {X.applyAsDouble(10), Y.applyAsDouble(5)}}), "0+2@0 3+1@3 4+3@7 9+1@3 10+1@5 11+4@10");
        }
        // The hook's cost for everything that isn't a marker: the framework's check on Bitwig's own items, against no check.
        step("cost", () -> { aRl stub = new aRl() { public dws sxw(aPC i, aRz h) { return null; } public String sxw(aPC i) { return ""; } };
            java.util.List<aPC> items = new java.util.ArrayList<>(); collect(Z.sxw(0).VWV(), items); collect(Z.sxw(1).VWV(), items); items.removeIf(i -> i.i3E().startsWith("nitro.item:"));
            Method build = Class.forName("bml.nitro.internal.items.PanelItems").getMethod("build", aRl.class, aPC.class, aRz.class);
            long best = Long.MAX_VALUE, base = Long.MAX_VALUE; int reps = 20000;
            for (int round = 0; round < 7; round++) {
                long t0 = System.nanoTime(); for (int r = 0; r < reps; r++) for (aPC i : items) build.invoke(null, stub, i, null); long t1 = System.nanoTime();
                for (int r = 0; r < reps; r++) for (aPC i : items) stub.sxw(i, null); long t2 = System.nanoTime();
                best = Math.min(best, t1 - t0); base = Math.min(base, t2 - t1); }
            long calls = (long) reps * items.size();
            System.out.println(String.format("COST hook per unmarked item: %.1f ns through the framework (reflective call included) vs %.1f ns direct, over %d of Pitches+' own items; a %d ms panel build, for comparison", best / (double) calls, base / (double) calls, items.size(), faces[0].ms));
        });
        System.out.println("RESULT " + (FAILS == 0 ? "ITEM_OK" : "ITEM_FAIL " + FAILS));
        System.exit(0);
    }
    static void collect(Object o, java.util.List<aPC> out) { if (o instanceof aPC z) { out.add(z); for (Method m : o.getClass().getMethods()) if (m.getParameterCount() == 0 && java.util.List.class.isAssignableFrom(m.getReturnType())) { try { for (Object c : (java.util.List<?>) m.invoke(o)) if (c instanceof aPC) collect(c, out); } catch (Throwable t) { } } } }
    static String last;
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
        LIB.put(java.util.UUID.fromString("2f5b8477-c575-4cde-96d8-852a8a08e21a"), new java.io.File(System.getProperty("roll.file")));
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
        try { Class.forName("qp").getMethod("beI").invoke(null); } catch (Throwable t) { System.out.println("  qt: " + (t instanceof InvocationTargetException ? t.getCause() : t)); }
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
