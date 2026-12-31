import java.io.*;
import java.lang.reflect.*;
import com.bitwig.flt.document.file.JSA;
import com.bitwig.flt.file.format.FloatDocumentRelatedFileFormat;

/**
 * Offline check of our module files with Bitwig's own code, outside Bitwig. Read-only: nothing is written
 * to Bitwig's install. Written against Bitwig 6.1.7's names; check.py ports it to other versions.
 *
 *   ModuleCheck <groups.txt> <file.bwmodule>...     read each file with Bitwig's module reader (a .bwdevice with its
 *                                                   device reader); reading compiles its Nitro text (errors are logged
 *                                                   by Bitwig)
 *   ModuleCheck <groups.txt> <program.nitro> <out.ll>   compile a program with Bitwig's Nitro compiler
 *                                                   and write the LLVM IR it produces (IrDump)
 *   ModuleCheck <groups.txt> --bitwig <file.bwmodule> <out folder>   read one of Bitwig's own modules and
 *                                                   write the IR of each program it stores (BitwigPrograms,
 *                                                   6.1.7 only; for comparing with ours, never shipped)
 *
 * Start-up: registers the document schema groups Bitwig registers at start (groups.txt), the protocol,
 * then the document file formats; library lookups are answered from the install's own Library folder.
 */
public class ModuleCheck {
    static boolean call(String cls, Object groups) {
        try {
            Class<?> c = Class.forName(cls);
            for (Method m : c.getDeclaredMethods())
                if (Modifier.isStatic(m.getModifiers()) && m.getParameterCount() == 1 && m.getParameterTypes()[0] == groups.getClass()
                        && m.getReturnType() == void.class) {
                    m.setAccessible(true); m.invoke(null, groups); return true;
                }
            return false;
        } catch (Throwable t) { return false; }
    }

    static java.util.Map<java.util.UUID, File> LIB;

    /** UUID -> installed library file, read with Bitwig's own metadata reader. */
    static synchronized java.util.Map<java.util.UUID, File> library() {
        if (LIB != null) return LIB;
        LIB = new java.util.HashMap<>();
        FloatDocumentRelatedFileFormat f = FloatDocumentRelatedFileFormat.PJ3();
        for (String sub : new String[]{"modules", "devices", "modulators"}) {
            File[] fs = new File(System.getProperty("installationRoot"), "Library/" + sub).listFiles();
            if (fs == null) continue;
            for (File x : fs) {
                try {
                    Object id = f.Gef(x).get("device_uuid");
                    if (id != null) LIB.put(java.util.UUID.fromString(id.toString()), x);
                } catch (Throwable t) { }
            }
        }
        return LIB;
    }

    static Object stub(Class<?> nrg, Object groups, Class<?> groupsClass) {
        return Proxy.newProxyInstance(nrg.getClassLoader(), new Class<?>[]{nrg}, (px, m, args) -> {
            if (m.getName().equals("zNO") && m.getReturnType() == groupsClass) return groups;
            if (args != null && args.length == 1 && args[0] instanceof java.util.UUID && m.getReturnType() == File.class) return library().get(args[0]);
            Class<?> r = m.getReturnType();
            if (r == boolean.class) return false;
            if (r == int.class || r == short.class || r == byte.class) return 0;
            if (r == long.class) return 0L;
            if (r == double.class) return 0.0;
            if (r == float.class) return 0f;
            if (r.getName().equals("NaA") || r.getName().equals("QqB")) {
                Class<?> iig = Class.forName("iiG");
                Object ip = Proxy.newProxyInstance(iig.getClassLoader(), new Class<?>[]{iig}, (p2, m2, a2) -> {
                    Class<?> r2 = m2.getReturnType();
                    if (r2 == boolean.class) return false;
                    if (r2 == int.class) return 0;
                    if (r2 == long.class) return 0L;
                    return null;
                });
                return r.getConstructor(iig, int.class).newInstance(ip, 16);
            }
            if (r == java.util.Locale.class) return java.util.Locale.ENGLISH;
            if (r == String.class) return "";
            if (r == java.util.List.class || r == java.util.Collection.class) return new java.util.ArrayList<>();
            if (r == java.util.Map.class) return new java.util.HashMap<>();
            if (r == java.util.Set.class) return new java.util.HashSet<>();
            if (r == File.class) return new File(System.getProperty("java.io.tmpdir"));
            if (r.getName().equals("Axk")) return r.getMethod("sCA").invoke(null);
            return null;
        });
    }

    public static void main(String[] a) throws Throwable {
        Class<?> groupsClass = Class.forName("dga");
        Object groups = groupsClass.getConstructor().newInstance();
        java.util.List<String> todo = new java.util.ArrayList<>(java.nio.file.Files.readAllLines(java.nio.file.Path.of(a[0])));
        for (int pass = 0; pass < 4 && !todo.isEmpty(); pass++) {
            java.util.List<String> failed = new java.util.ArrayList<>();
            for (String c : todo) if (!call(c, groups)) failed.add(c);
            if (failed.size() == todo.size()) break;
            todo = failed;
        }
        if (!todo.isEmpty()) System.out.println("HARNESS not registered: " + todo);
        Class.forName("com.bitwig.ramona.protocol.Pv").getMethod("sCA").invoke(null);
        Class.forName("qt").getMethod("beI").invoke(null);
        for (Method m : JSA.class.getMethods())
            if (Modifier.isStatic(m.getModifiers()) && m.getParameterCount() == 1 && m.getParameterTypes()[0] == groupsClass) m.invoke(null, groups);
        Object s = stub(Class.forName("NrG"), groups, groupsClass);
        Field g = Class.forName("XAe").getDeclaredField("Gef"); g.setAccessible(true); g.set(null, s);
        Field d = Class.forName("DeC").getDeclaredField("Gef"); d.setAccessible(true); if (d.getType().isInstance(s)) d.set(null, s);
        Field v = Class.forName("com.bitwig.nitro.tIb").getDeclaredField("BBg"); v.setAccessible(true);
        if (v.get(null) == null) Class.forName("com.bitwig.nitro.tIb").getMethod("beI", String.class).invoke(null, "6.1.7 - f60090b56c1383e412bafe47e51a6fd83e2a7911");
        System.out.println("HARNESS ready");

        if (a[1].equals("--bitwig")) {
            Object r = JSA.unz().beI(new File(a[2]));
            Class.forName("harness.BitwigPrograms").getMethod("dump", Object.class, String.class).invoke(null, r, a[3]);
            System.exit(0);
        }
        if (a[1].endsWith(".nitro")) {
            harness.IrDump.dump(a[1], a[2]);
            System.exit(0);
        }
        for (String p : java.util.Arrays.copyOfRange(a, 1, a.length)) {
            System.out.println("== " + p);
            try {
                // A device file goes through Bitwig's device reader, a module file through its module reader.
                Object r = p.endsWith(".bwdevice") ? JSA.MgQ().beI(new File(p)) : JSA.unz().beI(new File(p));
                System.out.println("READ_OK " + (r == null ? null : r.getClass().getName()));
            } catch (Throwable t) {
                if (t instanceof InvocationTargetException) t = t.getCause();
                System.out.println("READ_FAIL " + t);
                for (Throwable c = t; c != null; c = c.getCause()) {
                    if (c != t) System.out.println(" cause: " + c);
                    StackTraceElement[] st = c.getStackTrace();
                    for (int i = 0; i < Math.min(8, st.length); i++) System.out.println("   at " + st[i]);
                }
            }
        }
        System.exit(0);
    }
}
