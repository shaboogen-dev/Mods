package patchbay.mods.notification_history;

import bml.api.Settings;

/**
 * The mod's three options, kept in its settings (Settings > Mods > Notifications), each applied at once,
 * and the dot menu's "Show notifications". All on until the user changes them.
 */
final class Options {
    private static final Settings STORE = Log.MOD.settings();
    private static final String HISTORY = "keep_history";
    private static final String POPUPS = "popups_in_centre";
    private static final String TIDY = "tidy_task_rows";
    private static final String OVERLAY = "show_overlay"; // the dot menu's item, not on the Settings page

    private static volatile boolean history = STORE.getBoolean(HISTORY, true);
    private static volatile boolean popups = STORE.getBoolean(POPUPS, true);
    private static volatile boolean tidy = STORE.getBoolean(TIDY, true);
    private static volatile boolean overlay = STORE.getBoolean(OVERLAY, true);

    private Options() { }

    /** The history and the dot's panel and menu. Off: the dot is Bitwig's and nothing is recorded. */
    static boolean history() {
        return history;
    }

    static void setHistory(Boolean value) {
        boolean next = value != null && value;
        if (next == history) return;
        history = next;
        STORE.putBoolean(HISTORY, next);
        if (!next) Recorder.history().clear(); // off: nothing kept
    }

    /** Pop-ups as centre messages. Off: Bitwig's pop-ups. */
    static boolean popups() {
        return popups;
    }

    static void setPopups(Boolean value) {
        boolean next = value != null && value;
        if (next == popups) return;
        popups = next;
        STORE.putBoolean(POPUPS, next);
    }

    /**
     * The dot menu's "Show notifications": whether new entries open the centre's overlay. Off: none
     * does until it is ticked again (they still reach the panel and the history). Kept across restarts.
     * Only while the history option is on (the menu is the history's).
     */
    static boolean overlay() {
        return overlay;
    }

    static void setOverlay(boolean next) {
        if (next == overlay) return;
        overlay = next;
        STORE.putBoolean(OVERLAY, next);
    }

    /** Task rows as title, status and progress bar. Off: rows Bitwig builds from now on are its own. */
    static boolean tidy() {
        return tidy;
    }

    static void setTidy(Boolean value) {
        boolean next = value != null && value;
        if (next == tidy) return;
        tidy = next;
        STORE.putBoolean(TIDY, next);
    }
}
