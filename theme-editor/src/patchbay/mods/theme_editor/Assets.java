package patchbay.mods.theme_editor;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitOption;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A theme's font files and its overlays (icons and images), and Bitwig's own of both, read from the user's install
 * for the page to show beside them. Bitwig's files are only ever read. A theme's file is named by its path in the
 * theme's folder ({@code fonts/My Sans.ttf}) or by {@code overlays/icons/...} and {@code overlays/images/...}.
 */
final class Assets {
    /** The one kind of file Bitwig has, and reads, in each of the two folders. */
    private static final Map<String, String> OVERLAY_TYPES = Map.of("icons", ".svg", "images", ".webp");
    static final String OVERLAYS = "overlays";
    /** Bitwig's own font files, one for each family a theme can change (Framework: Themes' ThemeFonts). */
    private static final Set<String> BITWIG_FONTS = Set.of("Lato-Light.ttf", "Lato-Regular.ttf", "Lato-Medium.ttf",
            "Lato-Semibold.ttf", "Lato-Italic.ttf", "CPMono_v07_Plain.otf", "SourceCodePro-Regular.ttf");
    private static final Pattern FONT = Pattern.compile("(?i).+\\.(ttf|otf|ttc)");
    /** A licence beside a font: it goes where the font goes. */
    private static final Pattern LICENCE = Pattern.compile("(?i).*(licen[cs]e|ofl|copying).*\\.(txt|md)|licen[cs]e|copying");
    /** The longest file taken, and what one answer holds before it leaves the rest for the next request. */
    static final int MAX_FILE = 64 * 1024 * 1024;
    private static final int ANSWER = 4 * 1024 * 1024;

    private static Path resources;
    private static boolean looked;
    private static Map<String, Long> bitwigFiles;
    /** Files on their way from the page, by its name for each: a request's body is limited, so they come in parts. */
    private static final Map<String, ByteArrayOutputStream> UPLOADS = new LinkedHashMap<>();

    private Assets() {
    }

    // ---------- Bitwig's own ----------

    /** Bitwig's resources folder, or null when it can't be found. */
    static synchronized Path resources() {
        if (!looked) {
            looked = true;
            resources = find(starts());
        }
        return resources;
    }

    /** For tests: the folder to take as Bitwig's. */
    static synchronized void resources(Path folder) {
        looked = true;
        resources = folder;
        bitwigFiles = null;
    }

    /** Places inside Bitwig's install: its jar, as a class of its says and on the class path; its Java; its program. */
    private static List<Path> starts() {
        List<Path> out = new ArrayList<>();
        try {
            out.add(Path.of(URI.create(bitwig.obf.dpN.class.getProtectionDomain().getCodeSource().getLocation().toString()))); // dpN: Bitwig's UI event loop, a class in its jar
        } catch (Throwable t) {
            // the next ones
        }
        for (String p : System.getProperty("java.class.path", "").split(Pattern.quote(System.getProperty("path.separator", ":"))))
            if (p.endsWith("bitwig.jar")) out.add(Path.of(p));
        out.add(Path.of(System.getProperty("java.home", "")));
        ProcessHandle.current().info().command().ifPresent(c -> out.add(Path.of(c)));
        return out;
    }

    /** The nearest folder above one of these that holds Bitwig's resources ({@code resources/}, or a macOS bundle's). */
    static Path find(List<Path> starts) {
        for (Path start : starts) {
            Path at = start.toAbsolutePath().normalize();
            for (int i = 0; at != null && i < 8; i++, at = at.getParent())
                for (String name : new String[] {"resources", "Resources", "Resources/resources"}) {
                    Path r = at.resolve(name);
                    if (Files.isDirectory(r.resolve("icons")) && Files.isDirectory(r.resolve("fonts"))) return r;
                }
        }
        return null;
    }

    /** Every icon and image Bitwig has, by path ({@code icons/browser/all.svg}), with its size. Read once. */
    static synchronized Map<String, Long> bitwig() {
        if (bitwigFiles == null) bitwigFiles = resources() == null ? Map.of() : overlays(resources());
        return bitwigFiles;
    }

    // ---------- a theme's ----------

    /** The files under {@code icons/} and {@code images/} of an overlay folder (or of Bitwig's resources), with their sizes. */
    static Map<String, Long> overlays(Path root) {
        Map<String, Long> out = new TreeMap<>();
        if (root == null) return out;
        for (String part : new String[] {"icons", "images"}) collect(root.resolve(part), root, 12, p -> true, out);
        return out;
    }

    /** The font files in a theme's folder, by path in it, with their sizes. */
    static Map<String, Long> fonts(Path folder) {
        Map<String, Long> out = new TreeMap<>();
        if (folder != null) collect(folder, folder, 4, p -> !p.startsWith(OVERLAYS + "/") && FONT.matcher(p).matches(), out);
        return out;
    }

    private static void collect(Path dir, Path root, int depth, java.util.function.Predicate<String> takes, Map<String, Long> out) {
        if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)) return;
        try (Stream<Path> files = Files.walk(dir, depth, new FileVisitOption[0])) {
            for (Path p : (Iterable<Path>) files::iterator) {
                if (!Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)) continue;
                String name = root.relativize(p).toString().replace('\\', '/');
                if (takes.test(name)) out.put(name, Files.size(p));
            }
        } catch (IOException | java.io.UncheckedIOException e) {
            ThemeEditor.MOD.log("Couldn't read all of " + dir + ": " + e);
        }
    }

    /** Throws unless this is a plain path going down: no {@code ..}, no drive, nothing a system reads its own way. */
    static void checkPath(String path) {
        if (path == null || path.isEmpty() || path.length() > 400) throw new IllegalArgumentException("Not a path in the theme: " + path);
        for (String part : path.split("/", -1))
            if (part.isBlank() || part.equals(".") || part.equals("..") || part.endsWith(".") || part.endsWith(" ") || part.matches(".*[\\\\:*?\"<>|\\x00-\\x1f].*"))
                throw new IllegalArgumentException("Not a path in the theme: " + path);
    }

    /**
     * Where the theme's file of that path is: a font in its folder, or a file in its overlay folder (which a theme's
     * mod.json may have put elsewhere). Throws unless it is of a kind a theme holds, inside a theme folder and reached without links.
     */
    static Path locate(Map<String, String> theme, String path, List<Path> folders) {
        checkPath(path);
        String f = theme.getOrDefault("folder", "");
        if (f.isBlank()) throw new IllegalArgumentException("This theme is a single .bte file. Turn it into a folder first, so it can hold fonts and icons.");
        Path folder = Path.of(f).toAbsolutePath().normalize(), file;
        if (path.startsWith(OVERLAYS + "/")) {
            String rest = path.substring(OVERLAYS.length() + 1);
            int slash = rest.indexOf('/');
            String type = slash < 0 ? null : OVERLAY_TYPES.get(rest.substring(0, slash));
            if (type == null || !rest.toLowerCase(Locale.ROOT).endsWith(type))
                throw new IllegalArgumentException("An icon is an .svg file under overlays/icons, an image a .webp file under overlays/images: " + path);
            String own = theme.getOrDefault("overlays", "");
            if (own.isBlank() && Files.exists(folder.resolve("mod.json")))
                throw new IllegalArgumentException("The theme's mod.json names no overlays folder, so Framework: Themes wouldn't read its icons. Name one there first.");
            file = (own.isBlank() ? folder.resolve(OVERLAYS) : Path.of(own)).resolve(rest);
        } else {
            if (!FONT.matcher(path).matches()) throw new IllegalArgumentException("A font is a .ttf, .otf or .ttc file: " + path);
            file = folder.resolve(path);
        }
        Path p = ThemeFiles.inside(file, folders);
        if (!p.startsWith(folder)) throw new IllegalArgumentException("Outside the theme's folder: " + path);
        return p;
    }

    // ---------- to and from the page ----------

    /** Files as base64, by path: the theme's, or Bitwig's when theme is null. One that can't be read is null; what is over one answer's size is left out. */
    static Map<String, Object> read(Map<String, String> theme, List<?> paths, List<Path> folders) {
        Map<String, Object> out = new LinkedHashMap<>();
        long total = 0;
        for (Object o : paths) {
            String path = String.valueOf(o);
            String data = null;
            try {
                Path file = theme == null ? bitwigFile(path) : locate(theme, path, folders);
                if (file != null && Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) && Files.size(file) <= MAX_FILE) {
                    long size = Files.size(file);
                    if (!out.isEmpty() && total + size > ANSWER) break;
                    total += size;
                    data = Base64.getEncoder().encodeToString(Files.readAllBytes(file));
                }
            } catch (IOException | IllegalArgumentException e) {
                // null: the page says it is missing
            }
            out.put(path, data);
        }
        return out;
    }

    /** Bitwig's own icon, image or font of that path in its resources, or null: nothing else of Bitwig's is given out. */
    private static Path bitwigFile(String path) {
        Path r = resources();
        if (r == null) return null;
        boolean font = path.startsWith("fonts/") && BITWIG_FONTS.contains(path.substring(6));
        return font || bitwig().containsKey(path) ? r.resolve(path) : null;
    }

    /** A part of a file from the page; {@code first} starts it. */
    static synchronized void upload(String id, String base64, boolean first) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("no id");
        if (first) UPLOADS.put(id, new ByteArrayOutputStream());
        ByteArrayOutputStream at = UPLOADS.get(id);
        if (at == null) throw new IllegalArgumentException("The file's start is missing; save again.");
        byte[] part = Base64.getDecoder().decode(base64 == null ? "" : base64);
        if ((long) at.size() + part.length > MAX_FILE) {
            UPLOADS.remove(id);
            throw new IllegalArgumentException("The file is over " + MAX_FILE / 1024 / 1024 + " MB.");
        }
        at.writeBytes(part);
    }

    static synchronized void forgetUploads() {
        UPLOADS.clear();
    }

    private static synchronized byte[] uploaded(String id) {
        ByteArrayOutputStream at = UPLOADS.get(id);
        if (at == null) throw new IllegalArgumentException("A file didn't arrive; save again.");
        return at.toByteArray();
    }

    // ---------- saving ----------

    /** What a Save does to a theme's files, checked as a whole before anything is written. */
    record Plan(Map<Path, byte[]> write, List<Path> remove, boolean overlays, boolean fonts) {
        boolean isEmpty() {
            return write.isEmpty() && remove.isEmpty();
        }
    }

    /**
     * files: [{path, upload: id}] from the page, or [{path, from: {theme}}] another theme's file of the same path (Save
     * as: with the licence beside a font). remove: [path], overlays only (a font's file stays: other lines may name it).
     */
    static Plan plan(Map<String, String> theme, Object files, Object remove, List<Path> folders, java.util.function.Function<String, Map<String, String>> find) throws IOException {
        Map<Path, byte[]> write = new LinkedHashMap<>();
        List<Path> gone = new ArrayList<>();
        boolean overlays = false, fonts = false;
        if (files instanceof List<?> list) for (Object o : list) {
            if (!(o instanceof Map<?, ?> f)) throw new IllegalArgumentException("files: not a list of files");
            String path = f.get("path") == null ? null : String.valueOf(f.get("path"));
            Path to = locate(theme, path, folders);
            byte[] bytes;
            if (f.get("from") != null) {
                Map<String, String> other = find.apply(String.valueOf(f.get("from")));
                if (other == null) throw new IllegalArgumentException("No theme called " + f.get("from") + ".");
                Path source = locate(other, path, folders);
                if (!Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) continue; // missing there too: the problems say so
                bytes = Files.readAllBytes(source);
                if (!path.startsWith(OVERLAYS + "/")) for (Map.Entry<Path, byte[]> l : licences(source, to).entrySet()) write.putIfAbsent(l.getKey(), l.getValue());
            } else {
                bytes = uploaded(String.valueOf(f.get("upload")));
                String why = wrong(path, bytes);
                if (why != null) throw new IllegalArgumentException(path.substring(path.lastIndexOf('/') + 1) + " " + why);
            }
            write.put(to, bytes);
            if (path.startsWith(OVERLAYS + "/")) overlays = true;
            else fonts = true;
        }
        if (remove instanceof List<?> list) for (Object o : list) {
            String path = String.valueOf(o);
            if (!path.startsWith(OVERLAYS + "/")) throw new IllegalArgumentException("Only an icon or image can be removed: " + path);
            gone.add(locate(theme, path, folders));
            overlays = true;
        }
        return new Plan(write, gone, overlays, fonts);
    }

    private static Map<Path, byte[]> licences(Path font, Path to) throws IOException {
        Map<Path, byte[]> out = new LinkedHashMap<>();
        try (Stream<Path> beside = Files.list(font.getParent())) {
            for (Path p : (Iterable<Path>) beside::iterator)
                if (LICENCE.matcher(p.getFileName().toString()).matches() && Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS) && Files.size(p) < 1024 * 1024)
                    out.put(to.resolveSibling(p.getFileName().toString()), Files.readAllBytes(p));
        }
        return out;
    }

    /**
     * Writes the plan. A folder left empty by a removal goes too, up to the overlay folder, which goes as well unless
     * {@code keepOverlays} (an icon set is one by having it).
     */
    static void apply(Plan plan, Path overlays, boolean keepOverlays) throws IOException {
        for (Map.Entry<Path, byte[]> e : plan.write.entrySet()) ThemeFiles.write(e.getKey(), e.getValue());
        for (Path p : plan.remove) {
            Files.deleteIfExists(p);
            for (Path dir = p.getParent(); dir != null && dir.startsWith(overlays) && !(keepOverlays && dir.equals(overlays)); dir = dir.getParent()) {
                try (Stream<Path> left = Files.list(dir)) {
                    if (left.findAny().isPresent()) break;
                } catch (IOException e) {
                    break;
                }
                Files.deleteIfExists(dir);
            }
        }
    }

    /** Why these bytes aren't what the path's ending says, or null when they are. */
    static String wrong(String path, byte[] b) {
        String p = path.toLowerCase(Locale.ROOT);
        if (p.endsWith(".svg")) return new String(b, 0, Math.min(b.length, 65536), StandardCharsets.UTF_8).contains("<svg") ? null : "isn't an SVG file.";
        if (p.endsWith(".webp"))
            return b.length > 12 && new String(b, 0, 4, StandardCharsets.US_ASCII).equals("RIFF") && new String(b, 8, 4, StandardCharsets.US_ASCII).equals("WEBP") ? null : "isn't a WebP image.";
        return isFont(b) ? null : "isn't a TrueType or OpenType font.";
    }

    /** Whether Framework: Themes can read this as a font: an sfnt (or a collection's first) with a character map. */
    static boolean isFont(byte[] bytes) {
        try {
            ByteBuffer b = ByteBuffer.wrap(bytes);
            int base = b.getInt(0) == 0x74746366 ? b.getInt(12) : 0, magic = b.getInt(base); // 'ttcf'
            if (magic != 0x00010000 && magic != 0x4F54544F && magic != 0x74727565) return false; // 'OTTO', 'true'
            for (int i = 0, n = b.getShort(base + 4) & 0xFFFF; i < n; i++) {
                int at = base + 12 + 16 * i;
                if (b.getInt(at) == 0x636D6170) return (b.getInt(at + 8) & 0xFFFFFFFFL) + 4 <= bytes.length; // 'cmap'
            }
            return false;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
