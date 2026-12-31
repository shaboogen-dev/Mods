package harness;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Compiles one Nitro program with Bitwig's own Nitro compiler and writes the LLVM IR it produces.
 * Offline test only (logic_test.py runs that IR). Written against Bitwig 6.1.7's names; check.py ports it.
 * Target: 48 kHz, blocks of 64 samples, not polyphonic, as Bitwig's own compile settings record.
 */
public class IrDump {
    /** Our program as Bitwig stores it in a module: storage version 0, then the text. */
    static class Source extends com.bitwig.nitro.vP2 {
        final byte[] code; final String name;
        Source(byte[] c, String n) { code = c; name = n; }
        protected byte[] beI() { return code; }
        public boolean Gef() { return false; }
        protected com.bitwig.nitro.nEh sCA() { return com.bitwig.nitro.nEh.beI; }
        public String MgQ() { return name; }
    }

    public static void dump(String program, String out) throws Throwable {
        byte[] text = Files.readAllBytes(Path.of(program));
        byte[] code = new byte[text.length + 1];
        System.arraycopy(text, 0, code, 1, text.length);
        com.bitwig.nitro.Tlo t = new com.bitwig.nitro.Tlo();
        t.beI = 1; t.Gef = 0; t.sCA = 64; t.MgQ = 48000; t.BBg = 48000.0; t.Anf = 0; t.unz = 1;
        t.byf = new com.bitwig.nitro.blr(false, false, false, false, false, false, false, false, false, false, false, false);
        com.bitwig.nitro.Hvv target = t.beI();
        com.bitwig.nitro.Vyh compiled = com.bitwig.nitro.tIb.beI("check", new Source(code, program), target, List.of(), List.of(), List.of(), List.of(), "");
        String ir = null;  // the compilation's longest text is its IR
        for (Class<?> c = compiled.getClass(); c != null; c = c.getSuperclass())
            for (Field f : c.getDeclaredFields()) {
                if (f.getType() != String.class || Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                String s = (String) f.get(compiled);
                if (s != null && (ir == null || s.length() > ir.length())) ir = s;
            }
        if (ir == null || !ir.contains("define external")) throw new IllegalStateException("no IR in the compilation");
        Files.writeString(Path.of(out), ir);
        System.out.println("IR_OK " + ir.length() + " chars");
    }
}
