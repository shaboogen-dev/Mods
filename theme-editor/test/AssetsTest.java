package patchbay.mods.theme_editor;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Offline test of what a Save does to a theme's fonts and overlays: which paths are taken, what is written and removed,
 * and how Bitwig's resources folder is found. Arguments: an empty folder to work in, and Bitwig's resources folder (read only).
 * Compile and run it with the mod's helper jar on the class path; it prints ASSETS_TEST_PASS.
 */
public final class AssetsTest {
    private static int failed;

    private static void check(boolean ok, String what) {
        if (!ok) failed++;
        System.out.println((ok ? "PASS " : "FAIL ") + what);
    }

    private static String refused(Map<String, String> theme, String path, List<Path> folders) {
        try {
            Assets.locate(theme, path, folders);
            return null;
        } catch (RuntimeException e) {
            return String.valueOf(e.getMessage());
        }
    }

    private static Path put(Path file, String text) throws Exception {
        Files.createDirectories(file.getParent());
        return Files.writeString(file, text);
    }

    public static void main(String[] args) throws Exception {
        Path work = Path.of(args[0]).toRealPath(), themes = Files.createDirectories(work.resolve("themes")), folder = Files.createDirectories(themes.resolve("A"));
        List<Path> folders = List.of(themes);
        Map<String, String> theme = new LinkedHashMap<>(Map.of("name", "A", "folder", folder.toString(), "overlays", ""));

        for (String bad : new String[] {"../x.ttf", "fonts/../../x.ttf", "/x.ttf", "C:/x.ttf", "fonts\\x.ttf", "fonts//x.ttf", "fonts/x.ttf:y.ttf", "", "fonts/x.exe", "A.bte", "interface.properties",
                "overlays/icons/../../../x.svg", "overlays/x.svg", "overlays/icons/x.exe", "overlays/images/x.svg", "overlays/icons/x.webp", "overlays/mod.json"})
            check(refused(theme, bad, folders) != null, "refused: " + bad);
        check(refused(theme, "fonts/My Sans.ttf", folders) == null && refused(theme, "overlays/icons/browser/all.svg", folders) == null && refused(theme, "overlays/images/library/a.webp", folders) == null, "a font, an icon and an image are taken");
        check(refused(new LinkedHashMap<>(Map.of("folder", "", "overlays", "")), "fonts/a.ttf", folders) != null, "a single .bte file is refused");
        check(refused(new LinkedHashMap<>(Map.of("folder", work.resolve("elsewhere").toString(), "overlays", "")), "fonts/a.ttf", folders) != null, "a folder outside the theme folders is refused");
        check(refused(new LinkedHashMap<>(Map.of("folder", folder.toString(), "overlays", work.toString())), "overlays/icons/a.svg", folders) != null, "an overlays folder outside the theme is refused");
        Path outside = Files.createDirectories(work.resolve("outside"));
        boolean linked;
        try { // needs no rights on Windows: a junction
            linked = System.getProperty("os.name").startsWith("Windows")
                    ? new ProcessBuilder("cmd", "/c", "mklink", "/J", folder.resolve("linked").toString(), outside.toString()).start().waitFor() == 0
                    : Files.createSymbolicLink(folder.resolve("linked"), outside) != null;
        } catch (Exception e) {
            linked = false;
        }
        check(linked && refused(theme, "linked/a.ttf", folders) != null, "a linked folder is refused");
        if (linked) Files.delete(folder.resolve("linked"));

        // files in parts, checked, written
        Path resources = Path.of(args[1]);
        byte[] font = Files.readAllBytes(resources.resolve("fonts/Lato-Regular.ttf")), otf = Files.readAllBytes(resources.resolve("fonts/CPMono_v07_Plain.otf"));
        check(Assets.isFont(font) && Assets.isFont(otf) && !Assets.isFont("hello hello hello".getBytes()) && !Assets.isFont(Arrays.copyOf(font, 400)), "a font is told from a text and from one cut short");
        Base64.Encoder b64 = Base64.getEncoder();
        Assets.upload("f", b64.encodeToString(Arrays.copyOfRange(font, 0, 1000)), true);
        Assets.upload("f", b64.encodeToString(Arrays.copyOfRange(font, 1000, font.length)), false);
        Assets.upload("i", b64.encodeToString("<svg/>".getBytes()), true);
        Assets.upload("t", b64.encodeToString("text".getBytes()), true);
        put(folder.resolve("overlays/icons/a/old.svg"), "<svg>old</svg>");
        put(folder.resolve("overlays/icons/b/keep.svg"), "<svg>keep</svg>");
        put(folder.resolve("overlays/icons/notes.txt"), "mine");
        theme.put("overlays", folder.resolve("overlays").toString());
        List<Object> files = new ArrayList<>(List.of(Map.of("path", "fonts/My Sans.ttf", "upload", "f"), Map.of("path", "overlays/icons/browser/all.svg", "upload", "i")));
        Assets.Plan plan = Assets.plan(theme, files, List.of("overlays/icons/a/old.svg"), folders, n -> null);
        check(Files.exists(folder.resolve("overlays/icons/a/old.svg")) && !Files.exists(folder.resolve("fonts")), "nothing is written while a save is checked");
        Assets.apply(plan, folder.resolve("overlays"), false);
        check(Arrays.equals(Files.readAllBytes(folder.resolve("fonts/My Sans.ttf")), font) && Files.readString(folder.resolve("overlays/icons/browser/all.svg")).equals("<svg/>"), "the files are written whole");
        check(!Files.exists(folder.resolve("overlays/icons/a")) && Files.exists(folder.resolve("overlays/icons/b/keep.svg")) && Files.exists(folder.resolve("overlays/icons/notes.txt")), "a removed icon goes with its empty folder; the rest stays");
        for (Object[] bad : new Object[][] {{List.of(Map.of("path", "fonts/t.ttf", "upload", "t")), null, "a text called .ttf"}, {List.of(Map.of("path", "overlays/icons/t.svg", "upload", "t")), null, "a text called .svg"},
                {List.of(Map.of("path", "overlays/images/t.webp", "upload", "t")), null, "a text called .webp"}, {List.of(Map.of("path", "fonts/t.ttf", "upload", "none")), null, "a file that didn't arrive"}, {null, List.of("fonts/My Sans.ttf"), "removing a font"}, {null, List.of("overlays/icons/notes.txt"), "removing a file of another kind"}}) {
            boolean no = false;
            try {
                Assets.plan(theme, bad[0], bad[1], folders, n -> null);
            } catch (IllegalArgumentException e) {
                no = true;
            }
            check(no, "refused: " + bad[2]);
        }

        // Save as: another theme's files, with the licence beside a font
        put(folder.resolve("fonts/OFL.txt"), "licence");
        Path copy = Files.createDirectories(themes.resolve("Copy"));
        Map<String, String> to = new LinkedHashMap<>(Map.of("name", "Copy", "folder", copy.toString(), "overlays", ""));
        Assets.apply(Assets.plan(to, List.of(Map.of("path", "fonts/My Sans.ttf", "from", "A"), Map.of("path", "overlays/icons/b/keep.svg", "from", "A"), Map.of("path", "fonts/gone.ttf", "from", "A")), null, folders, n -> n.equals("A") ? theme : null), copy.resolve("overlays"), false);
        check(Files.exists(copy.resolve("fonts/My Sans.ttf")) && Files.exists(copy.resolve("fonts/OFL.txt")) && Files.exists(copy.resolve("overlays/icons/b/keep.svg")), "another theme's files are copied, a font's licence with it");
        Path gone = copy.resolve("overlays/icons/b/keep.svg");
        to.put("overlays", copy.resolve("overlays").toString());
        Assets.apply(Assets.plan(to, null, List.of("overlays/icons/b/keep.svg"), folders, n -> null), copy.resolve("overlays"), true);
        check(!Files.exists(gone) && Files.isDirectory(copy.resolve("overlays")), "an icon set keeps its overlays folder");
        put(copy.resolve("mod.json"), "{}");
        to.put("overlays", "");
        check(refused(to, "overlays/icons/a.svg", folders) != null && refused(to, "fonts/a.ttf", folders) == null, "a theme mod whose mod.json names no overlays folder takes no icons");

        // reading
        Assets.resources(resources);
        check(Assets.bitwig().size() > 1000 && Assets.bitwig().containsKey("icons/browser/all.svg"), "Bitwig's icons are listed: " + Assets.bitwig().size());
        Map<String, Object> read = Assets.read(null, List.of("icons/browser/all.svg", "fonts/Lato-Light.ttf", "../bin/bitwig.jar", "icons/../../bin/bitwig.jar", "fonts/other.ttf"), folders);
        check(read.get("icons/browser/all.svg") != null && read.get("fonts/Lato-Light.ttf") != null && read.get("../bin/bitwig.jar") == null && read.get("icons/../../bin/bitwig.jar") == null && read.get("fonts/other.ttf") == null, "only Bitwig's icons, images and seven fonts are given out");
        check(new String(Base64.getDecoder().decode((String) Assets.read(theme, List.of("overlays/icons/b/keep.svg"), folders).get("overlays/icons/b/keep.svg")), StandardCharsets.UTF_8).contains("keep"), "a theme's file is read");

        // Bitwig's folder, as each system's install lays it out
        for (String[] l : new String[][] {{"win/Bitwig Studio/resources", "win/Bitwig Studio/bin/bitwig.jar"}, {"linux/opt/bitwig-studio/resources", "linux/opt/bitwig-studio/bin/bitwig.jar"},
                {"mac/Bitwig Studio.app/Contents/Resources", "mac/Bitwig Studio.app/Contents/Java/bitwig.jar"}, {"jre/resources", "jre/lib/jre"}}) {
            Path r = work.resolve(l[0]);
            Files.createDirectories(r.resolve("icons"));
            Files.createDirectories(r.resolve("fonts"));
            Path found = Assets.find(List.of(work.resolve(l[1])));
            check(found != null && Files.isSameFile(found, r), "found from " + l[1]);
        }
        check(Assets.find(List.of(themes.resolve("A"))) == null || !Assets.find(List.of(themes.resolve("A"))).startsWith(themes), "and not where there is none");
        System.out.println(failed == 0 ? "ASSETS_TEST_PASS" : "ASSETS_TEST_FAIL " + failed);
        if (failed > 0) System.exit(1);
    }
}
