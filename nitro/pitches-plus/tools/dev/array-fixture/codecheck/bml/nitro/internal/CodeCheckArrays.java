package bml.nitro.internal;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Path;

/**
 * Test-only (never shipped): Nitro Devices' file check (CodeCheck, from its helper jar) on real files, read with
 * Bitwig's own readers outside Bitwig, set up by Pitches+'s check harness (ModuleCheck.setup).
 *
 *   CodeCheckArrays <groups.txt> <config.json> <file>=pass ...  <file>=refuse:<ID>:<size> ...  <file>=version ...
 *
 * pass: the file is allowed. refuse: it is refused, and the message names the array's ID and size. version: it is
 * refused because a program doesn't decode. Then, with the
 * config's Device Folders, each file is read with Bitwig's own reader for its kind, as Bitwig's document caches read it,
 * in the classes Patchbay prepared (the framework's hook is in the reader): Bitwig's read of a refused file must fail
 * with the refusal's message, and an allowed file must read. Without the prepared classes first on the class path the
 * refused files read, and this fails. Prints
 * CODE_CHECK_ARRAYS_OK, or the failures and exits 1.
 */
public final class CodeCheckArrays {
    public static void main(String[] a) throws Throwable {
        Class.forName("ModuleCheck").getMethod("setup", String.class).invoke(null, a[0]);
        var loaded = RegistrarConfig.class.getDeclaredField("loaded");
        var read = RegistrarConfig.class.getDeclaredMethod("read", Path.class);
        read.setAccessible(true);
        loaded.setAccessible(true);
        loaded.set(null, read.invoke(null, Path.of(a[1])));
        int n = 0, bad = 0;
        for (int i = 2; i < a.length; i++) {
            int eq = a[i].lastIndexOf('=');
            File file = new File(a[i].substring(0, eq));
            String expect = a[i].substring(eq + 1);
            CodeCheck.Refusal r = CodeCheck.refusal(file);
            boolean ok;
            if (expect.equals("pass")) {
                ok = r == null;
            } else if (expect.equals("version")) { // a program that doesn't decode
                ok = r != null && r.message().contains("made for another version of Bitwig");
            } else {
                String[] p = expect.split(":");
                ok = r != null && r.message().contains("data array " + p[1] + " holds " + p[2] + " values, more than the "
                    + CodeCheck.MAX_ARRAY_VALUES);
            }
            n++;
            if (!ok) bad++;
            System.out.println((ok ? "ok   " : "FAIL ") + file.getName() + ": " + (r == null ? "allowed" : r.message()));
            Object reader = CodeCheck.reader(DeviceScan.kindOf(file.getName()));
            Method readFile = null; // the reader's read of a file: Object read(File)
            for (Method m : reader.getClass().getMethods())
                if (!Modifier.isStatic(m.getModifiers()) && m.getParameterCount() == 1 && m.getParameterTypes()[0] == File.class
                    && m.getReturnType() == Object.class) readFile = m;
            String thrown = null;
            Object document = null;
            try {
                document = readFile.invoke(reader, file);
            } catch (InvocationTargetException e) {
                thrown = e.getCause() instanceof IOException ? e.getCause().getMessage() : "unexpected " + e.getCause();
            }
            boolean readOk = NitroRegistration.inListedFolder(file)
                && (r == null ? thrown == null && document != null : document == null && r.message().equals(thrown));
            n++;
            if (!readOk) bad++;
            System.out.println((readOk ? "ok   " : "FAIL ") + file.getName() + " read by Bitwig's reader in a listed folder: "
                + (thrown == null ? "reads" : "Bitwig's read fails: " + thrown));
        }
        System.out.println(bad == 0 ? "CODE_CHECK_ARRAYS_OK " + n + " checks" : "CODE_CHECK_ARRAYS_FAIL " + bad + " of " + n);
        System.exit(bad == 0 ? 0 : 1);
    }
}
