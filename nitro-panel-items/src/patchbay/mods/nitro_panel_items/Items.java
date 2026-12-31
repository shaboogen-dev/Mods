package patchbay.mods.nitro_panel_items;

import bml.api.Bml;

/** This mod's log: one failure per session, and traces in Patchbay's Debug Mode. */
final class Items {
    static final Bml.Mod MOD = Bml.mod("nitro-panel-items");
    /** Debug Mode: Patchbay sets the session's mod log; the items then trace what they do. */
    static final boolean DEBUG = debugMode();
    private static boolean reported;

    private Items() {
    }

    private static boolean debugMode() {
        String log = System.getenv("PATCHBAY_MOD_LOG");
        if (log == null) log = System.getenv("BITWIG_RE_MOD_LOG"); // the name before 1.0, from loaders before 0.37.0-dev.41
        return log != null && !log.isBlank();
    }

    /** One trace line, in Debug Mode only: "[nitro-panel-items] item: <what>". */
    static void trace(String what) {
        if (!DEBUG) return;
        try {
            MOD.log("item: " + what);
        } catch (Throwable ignored) {
        }
    }

    /** Logs a failure once per session: the item then shows less, or Bitwig's own group; Bitwig keeps running. */
    static void report(String where, Throwable t) {
        if (reported) return;
        reported = true;
        try {
            MOD.log("panel items: " + where + " failed (further failures not logged)", t);
        } catch (Throwable ignored) {
        }
    }

    private static final java.util.Set<String> NOTED = new java.util.HashSet<>();

    /** Logs a line once per session: a file's settings that can't be used. At most 50 different lines. */
    static synchronized void note(String line) {
        if (NOTED.size() >= 50 || !NOTED.add(line)) return;
        try {
            MOD.log(line);
        } catch (Throwable ignored) {
        }
    }
}
