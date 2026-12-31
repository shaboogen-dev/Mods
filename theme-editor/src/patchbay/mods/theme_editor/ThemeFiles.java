package patchbay.mods.theme_editor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Reading and writing a theme's files. Every write goes to a file inside one of Themes' theme folders,
 * never through a link, and replaces the file in one step (a temporary file beside it, then a move).
 */
final class ThemeFiles {
    static final String INTERFACE = "interface.properties", FONTS = "fonts.properties", CONTRAST = "contrast.properties";
    /** Characters a theme name can't have: it becomes a file or folder name on every system. */
    private static final Pattern BAD_NAME = Pattern.compile("[\\\\/:*?\"<>|\\x00-\\x1f]");

    private ThemeFiles() {
    }

    /** The one .bte file directly in a folder, or null (none, or more than one). */
    static Path findBte(Path folder) {
        Path found = null;
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(folder)) {
            for (Path e : entries) {
                String n = e.getFileName().toString();
                if (n.toLowerCase(Locale.ROOT).endsWith(".bte") && Files.isRegularFile(e, LinkOption.NOFOLLOW_LINKS)) {
                    if (found != null) return null;
                    found = e;
                }
            }
        } catch (IOException e) {
            return null;
        }
        return found;
    }

    /** The file's text (UTF-8), or null when it doesn't exist. */
    static String read(Path file) throws IOException {
        if (file == null || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) return null;
        return Files.readString(file, StandardCharsets.UTF_8);
    }

    /** Throws unless the name can be a file or folder name. */
    static String checkName(String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("The theme needs a name.");
        String n = name.trim();
        if (BAD_NAME.matcher(n).find() || n.equals(".") || n.equals("..") || n.endsWith(".") || n.length() > 120)
            throw new IllegalArgumentException("A theme's name can't contain \\ / : * ? \" < > | or end with a dot.");
        if (n.equalsIgnoreCase("Original")) throw new IllegalArgumentException("\"Original\" is Bitwig's own look; choose another name.");
        return n;
    }

    /** Throws unless {@code path} is inside one of the theme folders, with no link on the way. */
    static Path inside(Path path, List<Path> folders) {
        Path p = path.toAbsolutePath().normalize();
        for (Path f : folders) {
            Path root = f.toAbsolutePath().normalize();
            if (!p.startsWith(root) || p.equals(root)) continue;
            Path at = root;
            for (Path part : root.relativize(p)) {
                at = at.resolve(part);
                if (Files.isSymbolicLink(at) || elsewhere(at)) throw new IllegalArgumentException("The theme's files are reached through a link: " + at);
            }
            return p;
        }
        throw new IllegalArgumentException("Not inside a theme folder: " + p);
    }

    /** Whether a path that exists is really in another folder than its parent: a Windows junction, which isn't a symbolic link to Java. */
    private static boolean elsewhere(Path at) {
        try {
            return Files.exists(at) && !at.getParent().toRealPath().equals(at.toRealPath().getParent());
        } catch (IOException e) {
            return true;
        }
    }

    /** Replaces the file's text in one step; null deletes it. */
    static void write(Path file, String text) throws IOException {
        write(file, text == null ? null : text.getBytes(StandardCharsets.UTF_8));
    }

    /** Replaces the file in one step; null deletes it. */
    static void write(Path file, byte[] bytes) throws IOException {
        if (bytes == null) {
            Files.deleteIfExists(file);
            return;
        }
        Path dir = file.getParent();
        Files.createDirectories(dir);
        Path tmp = Files.createTempFile(dir, ".theme-editor-", ".tmp");
        try {
            Files.write(tmp, bytes);
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    /**
     * A .bte file directly in a theme folder becomes a folder of the same name holding it, so the theme
     * keeps its name (and the user's choice of it). Returns the new folder.
     */
    static Path convert(Path bte) throws IOException {
        String file = bte.getFileName().toString();
        String name = file.substring(0, file.length() - 4);
        Path folder = bte.resolveSibling(name);
        if (Files.exists(folder, LinkOption.NOFOLLOW_LINKS)) throw new IllegalArgumentException("A file or folder named \"" + name + "\" is already beside it.");
        Files.createDirectory(folder);
        try {
            Files.move(bte, folder.resolve(file));
        } catch (IOException e) {
            Files.deleteIfExists(folder);
            throw e;
        }
        return folder;
    }

    /** A new theme folder {@code <in>/<name>/} with {@code <name>.bte} and, when given, interface.properties and contrast.properties. */
    static Path create(Path in, String name, String bte, String iface, String contrast) throws IOException {
        Path folder = in.resolve(name);
        if (Files.exists(folder, LinkOption.NOFOLLOW_LINKS) || Files.exists(in.resolve(name + ".bte"), LinkOption.NOFOLLOW_LINKS))
            throw new IllegalArgumentException("There is already a theme called \"" + name + "\" in " + in + ".");
        Files.createDirectory(folder);
        write(folder.resolve(name + ".bte"), bte == null || bte.isBlank() ? "// " + name + "\nGradient: true\n" : bte);
        if (iface != null && !iface.isBlank()) write(folder.resolve(INTERFACE), iface);
        if (contrast != null && !contrast.isBlank()) write(folder.resolve(CONTRAST), contrast);
        return folder;
    }
}
