package patchbay.mods.theme_editor;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import bml.panels.Interface;
import bml.panels.PanelProvider;
import bml.panels.Panels;

/**
 * The editor's say in Framework: Interface, for previewing a theme's interface.properties before it is
 * saved: each key goes through Interface's own {@code value()} (a mod's value comes before the theme's),
 * the bar order through {@code barOrder()}. Withdrawn on Save, Revert and when the editor is gone.
 * Registers no views and changes nothing until the editor previews.
 */
public final class InterfaceBridge implements PanelProvider {
    private static volatile Interface ui;
    /** The keys the editor has given a value; guarded by the class. */
    private static final Set<String> GIVEN = new LinkedHashSet<>();
    private static boolean barsGiven;

    @Override
    public void declare(Panels panels) {
        ui = panels.ui();
    }

    static boolean available() {
        return ui != null;
    }

    /**
     * Gives each key's value (null withdraws it), and the bar order when {@code bars} isn't null ("" withdraws
     * it). Call on Bitwig's GUI thread.
     */
    static synchronized void preview(Map<String, String> values, String bars) {
        Interface i = ui;
        if (i == null) return;
        for (Map.Entry<String, String> e : values.entrySet()) {
            String key = e.getKey(), value = e.getValue();
            if (key == null || key.isBlank() || key.equals("bars")) continue;
            i.value(key, value == null || value.isBlank() ? null : value.trim());
            if (value == null || value.isBlank()) GIVEN.remove(key);
            else GIVEN.add(key);
        }
        if (bars != null) {
            String[] rows = bars.isBlank() ? new String[0] : bars.split("\\s*,\\s*");
            i.barOrder(rows);
            barsGiven = rows.length > 0;
            Panels.refresh();
        }
    }

    /** Whether the editor has anything given. */
    static synchronized boolean previewing() {
        return !GIVEN.isEmpty() || barsGiven;
    }

    /** Withdraws everything the editor gave, so the theme's file (or the user's options) apply again. GUI thread. */
    static synchronized void withdraw() {
        Interface i = ui;
        if (i == null) return;
        for (String key : GIVEN) i.value(key, null);
        GIVEN.clear();
        if (barsGiven) {
            i.barOrder();
            barsGiven = false;
            Panels.refresh();
        }
    }
}
