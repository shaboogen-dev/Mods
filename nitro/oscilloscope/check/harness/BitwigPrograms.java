package harness;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Offline check only: the programs a module of Bitwig's stores (compiled, binary), compiled by Bitwig's own Nitro
 * compiler to LLVM IR, one file per program named after it (<out>/<name>.ll). check.py links them with ours to compare
 * the two modules sample by sample. Nothing of Bitwig's is written anywhere but the check's temporary folder.
 * Written against Bitwig 6.1.10's names; used on 6.1.10 only (NEWEST in check.py).
 */
public class BitwigPrograms {
    /** A stored program as Bitwig's module reader holds it: binary. */
    static class Stored extends com.bitwig.nitro.SEN {
        final byte[] code; final String name;
        Stored(byte[] c, String n) { code = c; name = n; }
        protected byte[] sxw() { return code; }
        public boolean PDZ() { return true; }
        protected com.bitwig.nitro.bWb oUy() { return com.bitwig.nitro.bWb.PDZ; }
        public String upb() { return name; }
    }

    /** The byte arrays of the module's Nitro atoms (TLG and its subclasses), found by walking what the reader built. */
    static List<byte[]> programs(Object root) {
        List<byte[]> codes = new ArrayList<>();
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        ArrayDeque<Object> work = new ArrayDeque<>();
        work.add(root);
        while (!work.isEmpty()) {
            Object o = work.poll();
            if (o == null || !seen.add(o)) continue;
            Class<?> t = o.getClass();
            if (t.isArray()) {
                if (!t.getComponentType().isPrimitive()) for (Object x : (Object[]) o) work.add(x);
                continue;
            }
            if (o instanceof Map<?, ?> m) { work.addAll(m.values()); continue; }
            if (o instanceof Collection<?> c) { work.addAll(c); continue; }
            String n = t.getName();
            if (n.startsWith("java.") || n.startsWith("jdk.") || n.startsWith("sun.") || o instanceof Class || o instanceof Enum) continue;
            boolean atom = n.equals("uVJ") || t.getSuperclass() != null && t.getSuperclass().getName().equals("uVJ");
            for (Class<?> c = t; c != null && c != Object.class; c = c.getSuperclass())
                for (Field f : c.getDeclaredFields()) {
                    if (Modifier.isStatic(f.getModifiers())) continue;
                    try {
                        f.setAccessible(true);
                        Object v = f.get(o);
                        if (v == null) continue;
                        if (f.getType() == byte[].class) { if (atom) codes.add((byte[]) v); }
                        else if (!f.getType().isPrimitive()) work.add(v);
                    } catch (Throwable e) { }
                }
        }
        return codes;
    }

    public static void dump(Object module, String out) throws Throwable {
        for (byte[] code : programs(module)) {
            String name = com.bitwig.nitro.NitroFile.sxw(com.bitwig.nitro.NitroFile.sxw, code).byo().Nr();
            com.bitwig.nitro.rJ t = new com.bitwig.nitro.rJ();
            t.sxw = 1; t.PDZ = 0; t.oUy = 64; t.upb = 48000; t.FUU = 48000.0; t.t3 = 0; t.cyM = 1;
            t.VWV = new com.bitwig.nitro.LSr(false, false, false, false, false, false, false, false, false, false, false, false);
            com.bitwig.nitro.vWa compiled = com.bitwig.nitro.Qi.sxw("check", new Stored(code, name), t.sxw(), List.of(), List.of(), List.of(), List.of(), "");
            String ir = null;  // the compilation's longest text is its IR
            for (Class<?> c = compiled.getClass(); c != null; c = c.getSuperclass())
                for (Field f : c.getDeclaredFields()) {
                    if (f.getType() != String.class || Modifier.isStatic(f.getModifiers())) continue;
                    f.setAccessible(true);
                    String s = (String) f.get(compiled);
                    if (s != null && (ir == null || s.length() > ir.length())) ir = s;
                }
            if (ir == null || !ir.contains("define external")) throw new IllegalStateException("no IR for " + name);
            Files.writeString(Path.of(out, name + ".ll"), ir);
            System.out.println("BITWIG_IR " + name + " " + ir.length());
        }
    }
}
