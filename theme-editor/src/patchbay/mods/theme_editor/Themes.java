package patchbay.mods.theme_editor;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Framework: Themes, reached by reflection: its system properties, and the editor's entry points on
 * {@code ThemeEvents} (folders, themes, colours, preview, reapply, choose; contrast, previewContrast,
 * endContrastPreview, applyContrast) when this Themes has them.
 * Without them the editor still works on the active theme's folder: Save writes the files, and the user
 * chooses the theme again in Settings to see them.
 */
final class Themes {
    /** Framework: Themes' editor API (its name from 0.18.0-dev.4, the minimum this mod requires). */
    static final String[] EVENTS = {"bml.themes.ThemeEvents"};
    static final String ACTIVE = "patchbay.themes.colours", FOLDER = "patchbay.themes.folder";
    static final String OPTIONS = "patchbay.interface.options";

    private static Class<?> events;
    private static boolean looked;

    private Themes() {
    }

    /** Whether Framework: Themes is running (its property is set). */
    static boolean running() {
        return System.getProperty(ACTIVE) != null;
    }

    /** The active theme's name, "" for Original, null when Themes isn't running. */
    static String active() {
        return System.getProperty(ACTIVE);
    }

    /** The active theme's own folder, or null (Original, or a .bte with no folder). */
    static Path activeFolder() {
        String f = System.getProperty(FOLDER, "").trim();
        return f.isEmpty() ? null : Path.of(f);
    }

    /** "theme" or "custom" while Framework: Interface runs, else null. */
    static String interfaceOptions() {
        return System.getProperty(OPTIONS);
    }

    private static synchronized Class<?> events() {
        if (!looked) {
            looked = true;
            for (ClassLoader l : new ClassLoader[] {Themes.class.getClassLoader(), Thread.currentThread().getContextClassLoader()}) {
                for (String name : EVENTS) {
                    try {
                        events = Class.forName(name, true, l);
                        return events;
                    } catch (Throwable t) {
                        // next name, then next loader
                    }
                }
            }
        }
        return events;
    }

    private static Method method(String name, Class<?>... types) {
        Class<?> c = events();
        if (c == null) return null;
        try {
            return c.getMethod(name, types);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    private static Object call(Method m, Object... args) {
        try {
            return m.invoke(null, args);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            throw new IllegalStateException(cause.getMessage() == null ? cause.toString() : cause.getMessage(), cause);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Which entry points this Themes has, by name. */
    static Map<String, Boolean> entryPoints() {
        Map<String, Boolean> out = new LinkedHashMap<>();
        out.put("folders", method("folders") != null);
        out.put("themes", method("themes") != null);
        out.put("colours", method("colours") != null);
        out.put("preview", method("preview", String.class) != null);
        out.put("reapply", method("reapply") != null);
        out.put("choose", method("choose", String.class) != null);
        out.put("contrast", method("contrast") != null && method("previewContrast", String.class) != null
                && method("endContrastPreview") != null && method("applyContrast") != null);
        return out;
    }

    /** The theme folders, in order; without the entry point, the active theme's parent folder (if any). */
    static List<Path> folders() {
        Method m = method("folders");
        List<Path> out = new ArrayList<>();
        if (m != null) {
            for (Object o : (List<?>) call(m)) if (o instanceof Path p) out.add(p.toAbsolutePath().normalize());
            return out;
        }
        Path f = activeFolder();
        if (f != null && f.getParent() != null) out.add(f.getParent().toAbsolutePath().normalize());
        return out;
    }

    /**
     * Every theme, font set and icon set as Themes lists them: name, bte, folder, overlays, fonts, in.
     * Without the entry point, the active theme alone, when it has a folder.
     */
    static List<Map<String, String>> themes() {
        Method m = method("themes");
        List<Map<String, String>> out = new ArrayList<>();
        if (m != null) {
            for (Object o : (List<?>) call(m)) {
                if (!(o instanceof Map<?, ?> raw)) continue;
                Map<String, String> t = new LinkedHashMap<>();
                for (Map.Entry<?, ?> e : raw.entrySet()) t.put(String.valueOf(e.getKey()), e.getValue() == null ? "" : String.valueOf(e.getValue()));
                out.add(t);
            }
            return out;
        }
        String name = active();
        Path folder = activeFolder();
        if (name != null && !name.isEmpty() && folder != null) {
            Path bte = ThemeFiles.findBte(folder);
            Map<String, String> t = new LinkedHashMap<>();
            t.put("name", name);
            t.put("bte", bte == null ? "" : bte.toString());
            t.put("folder", folder.toString());
            t.put("overlays", java.nio.file.Files.isDirectory(folder.resolve("overlays")) ? folder.resolve("overlays").toString() : "");
            t.put("fonts", String.valueOf(java.nio.file.Files.isRegularFile(folder.resolve("fonts.properties"))));
            t.put("in", folder.getParent() == null ? "" : folder.getParent().toString());
            out.add(t);
        }
        return out;
    }

    /** Every colour name Bitwig has registered, with Bitwig's own value (packed ARGB); null without the entry point. */
    static Map<String, Integer> colours() {
        Method m = method("colours");
        if (m == null) return null;
        Map<String, Integer> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : ((Map<?, ?>) call(m)).entrySet()) if (e.getValue() instanceof Integer v) out.put(String.valueOf(e.getKey()), v);
        return out;
    }

    /** Shows these colours (a .bte text) as the active theme's, without writing anything. GUI thread. */
    static boolean preview(String bte) {
        Method m = method("preview", String.class);
        if (m == null) return false;
        call(m, bte);
        return true;
    }

    /** Reads the active theme's files again and applies them. GUI thread. */
    static boolean reapply() {
        Method m = method("reapply");
        if (m == null) return false;
        call(m);
        return true;
    }

    /** Bitwig's Contrast rows (key, label, type, default, min, max, now); null without the entry point. GUI thread. */
    static List<?> contrast() {
        Method m = method("contrast");
        return m == null ? null : (List<?>) call(m);
    }

    /** Writes these Contrast values (contrast.properties text) to Bitwig, until endContrastPreview. GUI thread. */
    static boolean previewContrast(String properties) {
        Method m = method("previewContrast", String.class);
        if (m == null) return false;
        call(m, properties);
        return true;
    }

    /** Puts back the Contrast values from before the preview; false when nothing was previewed. GUI thread. */
    static boolean endContrastPreview() {
        Method m = method("endContrastPreview");
        return m != null && Boolean.TRUE.equals(call(m));
    }

    /** Writes the chosen theme's Contrast values to Bitwig, as choosing it does. GUI thread. */
    static boolean applyContrast() {
        Method m = method("applyContrast");
        if (m == null) return false;
        call(m);
        return true;
    }

    /** Makes the theme of that name Bitwig's Theme ("" for Original). GUI thread. */
    static boolean choose(String name) {
        Method m = method("choose", String.class);
        if (m == null) return false;
        Object r = call(m, name);
        return !(r instanceof Boolean b) || b;
    }
}
