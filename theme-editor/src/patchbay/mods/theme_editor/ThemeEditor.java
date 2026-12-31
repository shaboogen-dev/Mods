package patchbay.mods.theme_editor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import bitwig.obf.dpN; // Bitwig's UI event loop
import bml.api.Bml;
import bml.editor.EditorProvider;
import bml.editor.Reply;
import bml.editor.Request;
import bml.editor.Routes;

/**
 * The theme editor's routes (Framework: Editor Server). The page reads the themes and their files, saves
 * them into the theme's folder, and previews unsaved changes in Bitwig: colours through Framework: Themes'
 * preview entry point, interface keys through Framework: Interface's value(), Contrast values by writing
 * Bitwig's Contrast settings through Themes' previewContrast. A preview lasts while the page is open: Save,
 * Revert, closing the page, or no word from the page for {@value #GONE_MS} ms puts the theme's files back in
 * charge, and the Contrast settings back to what they were before the preview.
 */
public final class ThemeEditor implements EditorProvider {
    static final String MOD_ID = "theme-editor";
    static final Bml.Mod MOD = Bml.mod(MOD_ID);
    private static final long GONE_MS = 20_000;

    private static volatile long lastBeat = System.currentTimeMillis();
    /** Whether unsaved colours, or unsaved Contrast values, are shown in Bitwig; guarded by the class. */
    private static boolean coloursPreviewing, contrastPreviewing;
    private static ScheduledExecutorService watch;

    @Override
    public void declare(Routes routes) {
        routes.get("state", r -> Reply.json(state()));
        routes.get("colours", r -> Reply.json(colours()));
        routes.get("theme", r -> theme(r.param("name")));
        routes.get("assets", r -> assets());
        routes.post("read", ThemeEditor::readFiles);
        routes.post("upload", ThemeEditor::upload);
        routes.post("heartbeat", r -> {
            lastBeat = System.currentTimeMillis();
            return Reply.json("{\"ok\":true}");
        });
        routes.postOnUiThread("save", ThemeEditor::save);
        routes.postOnUiThread("preview", ThemeEditor::preview);
        routes.postOnUiThread("revert", r -> {
            boolean applied = revert();
            return Reply.json("{\"ok\":true,\"applied\":" + applied + "}");
        });
        routes.postOnUiThread("contrast", r -> {
            List<?> rows = Themes.contrast();
            return Reply.json(Json.write(java.util.Collections.singletonMap("contrast", rows)));
        });
        routes.postOnUiThread("choose", ThemeEditor::choose);
        routes.postOnUiThread("convert", ThemeEditor::convert);
        routes.postOnUiThread("create", ThemeEditor::create);
        startWatch();
    }

    // ---------- reading ----------

    private static String state() {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("themes_running", Themes.running());
        o.put("active", Themes.active());
        Path af = Themes.activeFolder();
        o.put("active_folder", af == null ? null : af.toString());
        o.put("interface_options", Themes.interfaceOptions());
        o.put("interface", InterfaceBridge.available());
        o.put("entry_points", Themes.entryPoints());
        o.put("bitwig", Bml.bitwigVersion());
        List<String> folders = new ArrayList<>();
        for (Path p : Themes.folders()) folders.add(p.toString());
        o.put("folders", folders);
        o.put("themes", Themes.themes());
        synchronized (ThemeEditor.class) {
            o.put("previewing", coloursPreviewing || contrastPreviewing || InterfaceBridge.previewing());
        }
        return Json.write(o);
    }

    private static String colours() {
        Map<String, Integer> c = Themes.colours();
        if (c == null) return "{\"colours\":null}";
        Map<String, Object> hex = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : c.entrySet()) {
            int v = e.getValue();
            hex.put(e.getKey(), String.format("#%02X%02X%02X%02X", v >>> 16 & 255, v >>> 8 & 255, v & 255, v >>> 24 & 255));
        }
        return Json.write(Map.of("colours", hex));
    }

    /** The theme of that name as Themes lists it, or null. */
    private static Map<String, String> find(String name) {
        if (name == null) return null;
        for (Map<String, String> t : Themes.themes()) if (name.equals(t.get("name"))) return t;
        return null;
    }

    /** Whether Save can write there (false for a read-only file or folder); null counts as writable. */
    private static boolean writable(Path p) {
        try {
            return p == null || Files.isWritable(p);
        } catch (SecurityException e) {
            return false;
        }
    }

    private static Path path(Map<String, String> t, String key) {
        String v = t.get(key);
        return v == null || v.isBlank() ? null : Path.of(v);
    }

    private static Reply theme(String name) {
        Map<String, String> t = find(name);
        if (t == null) return Reply.error(404, "No theme called " + name + " in the theme folders.");
        try {
            Map<String, Object> o = new LinkedHashMap<>();
            Path bte = path(t, "bte"), folder = path(t, "folder");
            o.put("name", name);
            o.put("active", name.equals(Themes.active()));
            o.put("lone", folder == null);
            o.put("bte_path", bte == null ? null : bte.toString());
            o.put("bte", ThemeFiles.read(bte));
            o.put("folder", folder == null ? null : folder.toString());
            o.put("interface", folder == null ? null : ThemeFiles.read(folder.resolve(ThemeFiles.INTERFACE)));
            o.put("fonts", folder == null ? null : ThemeFiles.read(folder.resolve(ThemeFiles.FONTS)));
            o.put("contrast", folder == null ? null : ThemeFiles.read(folder.resolve(ThemeFiles.CONTRAST)));
            o.put("overlays", t.getOrDefault("overlays", ""));
            o.put("font_files", Assets.fonts(folder));
            o.put("overlay_files", Assets.overlays(path(t, "overlays")));
            o.put("in", t.getOrDefault("in", ""));
            o.put("writable", writable(folder != null ? folder : bte == null ? null : bte.getParent()) && (bte == null || writable(bte)));
            return Reply.json(Json.write(o));
        } catch (Exception e) {
            return Reply.error(500, "Couldn't read the theme " + name + ": " + e.getMessage());
        }
    }

    /** Bitwig's own icons and images, with their sizes: null when its resources aren't found. */
    private static Reply assets() {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("files", Assets.resources() == null ? null : Assets.bitwig());
        return Reply.json(Json.write(o));
    }

    /** {from ("bitwig", or "theme" with its name), paths}: those files as base64. */
    private static Reply readFiles(Request r) {
        try {
            Map<String, Object> body = Json.object(r.body());
            Map<String, String> t = "bitwig".equals(Json.str(body, "from")) ? null : find(Json.str(body, "name"));
            if (t == null && !"bitwig".equals(Json.str(body, "from"))) return Reply.error(404, "No theme called " + Json.str(body, "name") + ".");
            List<?> paths = body.get("paths") instanceof List<?> l ? l : List.of();
            return Reply.json(Json.write(Map.of("files", Assets.read(t, paths, Themes.folders()))));
        } catch (RuntimeException e) {
            return Reply.error(400, e.getMessage());
        }
    }

    /** {id, data (base64), first}: a part of a font or icon file the next save writes. */
    private static Reply upload(Request r) {
        try {
            lastBeat = System.currentTimeMillis();
            Map<String, Object> body = Json.object(r.body());
            Assets.upload(Json.str(body, "id"), Json.str(body, "data"), Boolean.TRUE.equals(body.get("first")));
            return Reply.json("{\"ok\":true}");
        } catch (RuntimeException e) {
            return Reply.error(400, e.getMessage());
        }
    }

    // ---------- writing ----------

    /** The parts ("Fonts", "Icons and images") whose theme files this session has changed, as "part theme": see {@link #notice}. */
    private static final java.util.Set<String> CHANGED = new java.util.HashSet<>();

    /**
     * {name, bte (text or null: unchanged), interface and contrast (text, "" deletes the file, null unchanged)}.
     * Saving Bitwig's theme applies it again, and writes its Contrast values to Bitwig as choosing it does.
     * {fonts (fonts.properties, as interface), files, remove}: the fonts and overlays, see {@link Assets#plan};
     * they show after a restart, which Bitwig's own notice says.
     */
    private static Reply save(Request r) {
        try {
            Map<String, Object> body = Json.object(r.body());
            String name = Json.str(body, "name");
            Map<String, String> t = find(name);
            if (t == null) return Reply.error(404, "No theme called " + name + " in the theme folders.");
            List<Path> folders = Themes.folders();
            String bte = Json.str(body, "bte"), iface = Json.str(body, "interface"), contrast = Json.str(body, "contrast");
            Path bteFile = path(t, "bte"), folder = path(t, "folder");
            if (iface != null && folder == null && !iface.isBlank())
                return Reply.error(409, "This theme is a single .bte file. Turn it into a folder first, so it can hold interface.properties.");
            if (contrast != null && folder == null && !contrast.isBlank())
                return Reply.error(409, "This theme is a single .bte file. Turn it into a folder first, so it can hold contrast.properties.");
            String fonts = Json.str(body, "fonts");
            if (fonts != null && folder == null && !fonts.isBlank())
                return Reply.error(409, "This theme is a single .bte file. Turn it into a folder first, so it can hold fonts.properties.");
            Assets.Plan files = Assets.plan(t, body.get("files"), body.get("remove"), folders, ThemeEditor::find);
            if (bte != null) {
                if (bteFile == null) return Reply.error(409, "This is a font or icon set: it has no colours to save.");
                ThemeFiles.write(ThemeFiles.inside(bteFile, folders), bte);
            }
            if (iface != null && folder != null)
                ThemeFiles.write(ThemeFiles.inside(folder.resolve(ThemeFiles.INTERFACE), folders), iface.isBlank() ? null : iface);
            if (contrast != null && folder != null)
                ThemeFiles.write(ThemeFiles.inside(folder.resolve(ThemeFiles.CONTRAST), folders), contrast.isBlank() ? null : contrast);
            if (!files.isEmpty()) {
                String own = t.getOrDefault("overlays", "");
                Assets.apply(files, own.isBlank() ? folder.resolve(Assets.OVERLAYS) : Path.of(own), bteFile == null);
                Assets.forgetUploads();
            }
            if (fonts != null && folder != null) // a font set is one by having the file, so it keeps an empty one
                ThemeFiles.write(ThemeFiles.inside(folder.resolve(ThemeFiles.FONTS), folders), fonts.isBlank() && bteFile != null ? null : fonts);
            MOD.log("Saved theme " + name + (bte != null ? " (colours)" : "") + (iface != null ? " (interface)" : "") + (contrast != null ? " (contrast)" : "")
                    + (fonts != null ? " (fonts)" : "") + (files.overlays() ? " (icons: " + files.write().size() + " written, " + files.remove().size() + " removed)" : ""));
            boolean active = name.equals(Themes.active());
            boolean applied = active && revert();
            if (active && (fonts != null || files.overlays())) notice(name, t, fonts != null || files.fonts(), files.overlays());
            if (active) {
                try {
                    Themes.applyContrast();
                } catch (RuntimeException e) {
                    MOD.log("Writing the theme's Contrast values failed", e);
                }
            }
            return Reply.json("{\"ok\":true,\"applied\":" + applied + "}");
        } catch (IllegalArgumentException e) {
            return Reply.error(400, e.getMessage());
        } catch (Exception e) {
            MOD.log("Saving the theme failed", e);
            return Reply.error(500, "Saving failed: " + e.getMessage());
        }
    }

    /**
     * Bitwig's theme has new fonts or icons. Choosing it again makes Framework: Themes use them when the theme had none
     * (at From theme, its fonts and icons are the theme's), and shows the restart notice then. A theme that had some is
     * already chosen for them, so that notice is shown from here.
     */
    private static void notice(String name, Map<String, String> before, boolean fonts, boolean icons) {
        try {
            Themes.choose(name);
            if (!"theme".equals(Themes.interfaceOptions())) return; // Custom: the user's own choice of fonts and icons
            List<String> parts = new ArrayList<>();
            boolean hadFonts = "true".equals(before.get("fonts")), hadIcons = !before.getOrDefault("overlays", "").isBlank();
            Map<String, String> now = find(name);
            if (fonts && now != null && hadFonts == "true".equals(now.get("fonts")) | !CHANGED.add("Fonts " + name)) parts.add("Fonts");
            if (icons && now != null && hadIcons == !now.getOrDefault("overlays", "").isBlank() | !CHANGED.add("Icons " + name)) parts.add("Icons and images");
            if (!parts.isEmpty()) bml.preferences.Preferences.restartNotice(String.join(" and ", parts));
        } catch (RuntimeException e) {
            MOD.log("The restart notice couldn't be shown", e);
        }
    }

    /**
     * {bte: text}: unsaved colours; {interface: {key: value|null}, bars: text|null}: unsaved interface keys;
     * {contrast: text}: unsaved Contrast values (contrast.properties text), written to Bitwig until the preview ends.
     */
    @SuppressWarnings("unchecked")
    private static Reply preview(Request r) {
        try {
            Map<String, Object> body = Json.object(r.body());
            lastBeat = System.currentTimeMillis();
            boolean colours = false, iface = false;
            String bte = Json.str(body, "bte");
            if (bte != null) {
                colours = Themes.preview(bte);
                synchronized (ThemeEditor.class) {
                    coloursPreviewing |= colours;
                }
            }
            String contrast = Json.str(body, "contrast");
            boolean contrastShown = false;
            if (contrast != null) {
                contrastShown = Themes.previewContrast(contrast);
                synchronized (ThemeEditor.class) {
                    contrastPreviewing |= contrastShown;
                }
            }
            Object values = body.get("interface");
            if ((values instanceof Map || body.containsKey("bars")) && InterfaceBridge.available()) {
                Map<String, String> v = new LinkedHashMap<>();
                if (values instanceof Map<?, ?> m) for (Map.Entry<?, ?> e : m.entrySet()) v.put(String.valueOf(e.getKey()), e.getValue() == null ? null : String.valueOf(e.getValue()));
                InterfaceBridge.preview(v, body.containsKey("bars") ? (body.get("bars") == null ? "" : String.valueOf(body.get("bars"))) : null);
                iface = true;
            }
            return Reply.json("{\"ok\":true,\"colours\":" + colours + ",\"interface\":" + iface + ",\"contrast\":" + contrastShown + "}");
        } catch (IllegalArgumentException e) {
            return Reply.error(400, e.getMessage());
        } catch (Exception e) {
            MOD.log("Preview failed", e);
            return Reply.error(500, "Preview failed: " + e.getMessage());
        }
    }

    /**
     * Withdraws the editor's previews (Contrast settings back to what they were before the preview) and applies
     * the theme's files again. GUI thread. Returns whether Themes re-applied.
     */
    static boolean revert() {
        InterfaceBridge.withdraw();
        boolean contrast;
        synchronized (ThemeEditor.class) {
            coloursPreviewing = false;
            contrast = contrastPreviewing;
            contrastPreviewing = false;
        }
        if (contrast) {
            try {
                Themes.endContrastPreview();
            } catch (RuntimeException e) {
                MOD.log("Putting the Contrast settings back failed", e);
            }
        }
        try {
            return Themes.reapply();
        } catch (RuntimeException e) {
            MOD.log("Re-applying the theme failed", e);
            return false;
        }
    }

    private static Reply choose(Request r) {
        try {
            String name = Json.str(Json.object(r.body()), "name");
            revert();
            if (!Themes.choose(name == null ? "" : name))
                return Reply.error(409, "This Framework: Themes can't be switched from the editor; choose the theme in Settings > Appearance.");
            return Reply.json("{\"ok\":true}");
        } catch (Exception e) {
            return Reply.error(400, e.getMessage());
        }
    }

    private static Reply convert(Request r) {
        try {
            String name = Json.str(Json.object(r.body()), "name");
            Map<String, String> t = find(name);
            if (t == null) return Reply.error(404, "No theme called " + name + ".");
            if (path(t, "folder") != null) return Reply.error(409, name + " already has a folder.");
            Path bte = ThemeFiles.inside(path(t, "bte"), Themes.folders());
            Path folder = ThemeFiles.convert(bte);
            MOD.log("Theme " + name + " moved into its own folder " + folder);
            if (name.equals(Themes.active())) revert();
            return Reply.json(Json.write(Map.of("ok", true, "folder", folder.toString())));
        } catch (IllegalArgumentException e) {
            return Reply.error(400, e.getMessage());
        } catch (Exception e) {
            return Reply.error(500, "Couldn't make the folder: " + e.getMessage());
        }
    }

    /** {name, in (a theme folder), bte, interface, contrast, choose}: a new theme folder. */
    private static Reply create(Request r) {
        try {
            Map<String, Object> body = Json.object(r.body());
            String name = ThemeFiles.checkName(Json.str(body, "name"));
            if (find(name) != null) return Reply.error(409, "There is already a theme called " + name + ".");
            List<Path> folders = Themes.folders();
            String in = Json.str(body, "in");
            Path where = null;
            for (Path f : folders) if (in == null || f.toString().equals(in)) {
                where = f;
                break;
            }
            if (where == null) return Reply.error(400, "Choose one of the theme folders (Settings > Appearance > Theme folders).");
            Files.createDirectories(where);
            Path folder = ThemeFiles.create(where, name, Json.str(body, "bte"), Json.str(body, "interface"), Json.str(body, "contrast"));
            MOD.log("New theme " + name + " in " + folder);
            boolean chosen = !Boolean.FALSE.equals(body.get("choose")) && revertThenChoose(name);
            return Reply.json(Json.write(Map.of("ok", true, "folder", folder.toString(), "chosen", chosen)));
        } catch (IllegalArgumentException e) {
            return Reply.error(400, e.getMessage());
        } catch (Exception e) {
            return Reply.error(500, "Couldn't make the theme: " + e.getMessage());
        }
    }

    private static boolean revertThenChoose(String name) {
        revert();
        try {
            return Themes.choose(name);
        } catch (RuntimeException e) {
            MOD.log("Choosing the new theme failed", e);
            return false;
        }
    }

    // ---------- the page going away ----------

    private static synchronized void startWatch() {
        if (watch != null) return;
        watch = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "theme-editor-watch");
            t.setDaemon(true);
            return t;
        });
        watch.scheduleWithFixedDelay(() -> {
            boolean previewing;
            synchronized (ThemeEditor.class) {
                previewing = coloursPreviewing || contrastPreviewing || InterfaceBridge.previewing();
            }
            if (System.currentTimeMillis() - lastBeat > 10 * GONE_MS) Assets.forgetUploads();
            if (previewing && System.currentTimeMillis() - lastBeat > GONE_MS) {
                lastBeat = System.currentTimeMillis();
                MOD.log("The theme editor page is gone; its unsaved previews are withdrawn");
                dpN.TVZ().asyncExec(ThemeEditor::revert);
            }
        }, 5, 5, TimeUnit.SECONDS);
    }
}
