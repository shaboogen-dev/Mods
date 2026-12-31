package harness;
/** Bitwig 6.0: parses Nitro text with its own parser (syntax only; 6.0 is not read or compiled by this check). */
public class Parse60 {
    public static void main(String[] a) throws Throwable {
        for (String p : a) {
            try {
                com.bitwig.nitro.NitroFile.r3B(new java.io.StringReader(java.nio.file.Files.readString(java.nio.file.Path.of(p))), "t");
                System.out.println("PARSE_OK " + p);
            } catch (Throwable t) { System.out.println("PARSE_FAIL " + p + " " + t); }
        }
        System.exit(0);
    }
}
