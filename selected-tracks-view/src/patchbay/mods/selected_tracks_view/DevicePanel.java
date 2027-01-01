package patchbay.mods.selected_tracks_view;

import bitwig.obf.AQw; // a saved on/off value (a panel's "is shown")
import bitwig.obf.LJt; // a saved text value (a tab group's choice)
import bitwig.obf.aBW; // a main window's project view
import bitwig.obf.ajF; // a tab group (several panels, one shown)
import bitwig.obf.ajS; // the device panel's layout node
import bitwig.obf.akQ; // a panel's layout node
import com.bitwig.flt.document_view_settings.gJi; // a screen layout's view settings in a project

/**
 * The window's device panel shown or hidden, through Bitwig's own toggle: aBW.cfM(ajS.class, false),
 * what Toggle Device Panel runs (through aBW.UNj(false), which Bitwig 6.0 doesn't have). It flips the panel's own
 * "is shown" when it has one, or, for a tab of a tab group (the device panel in ARRANGE, MIX and EDIT
 * of the stock layouts), chooses the tab or closes the group ("" as its choice). Whether the panel
 * is shown is read the same way, from the window's view settings (aBW.RDJ()).
 *
 * ARRANGE, MIX and EDIT each have a device panel node of their own, with its own value in the view
 * settings. The toggle only reaches the current mode's, so a panel hidden in another mode is shown
 * again through its own value.
 */
final class DevicePanel {
    private DevicePanel() {
    }

    /** The device panel's node in the window's current mode, or null. */
    private static akQ node(aBW window) {
        Object node = window.cfM(ajS.class); // as Bitwig's toggle finds it: the current mode first
        return node instanceof akQ panel ? panel : null;
    }

    /** Bitwig's Toggle Device Panel. */
    private static void toggle(aBW window) {
        window.cfM(ajS.class, false);
    }

    /** Whether the panel is shown: TRUE, FALSE, or null when it can't be told. */
    private static Boolean shown(gJi settings, akQ panel) {
        AQw own = panel.cfM(settings); // its own "is shown", if it has one
        if (own != null) return own.getBoolValue();
        Object group = panel.IwV(ajF.class); // the tab group holding it
        if (group instanceof ajF tabs) {
            LJt choice = tabs.cfM(settings); // the group's chosen tab
            if (choice != null) return panel.tSS().equals(choice.getValue());
        }
        return null;
    }

    /**
     * Hides the device panel if it is shown. Returns what this call hid, null when the panel
     * was already hidden, can't be told or didn't hide (Bitwig's toggle only focuses a tab of a group
     * that can't close).
     */
    static Hidden hide(aBW window) {
        try {
            akQ panel = node(window);
            if (panel == null) return null;
            gJi settings = window.RDJ();
            Boolean before = shown(settings, panel);
            if (!Boolean.TRUE.equals(before)) return null; // already hidden, or can't be told: left as it is
            toggle(window);
            if (Boolean.FALSE.equals(shown(settings, panel))) return new Hidden(panel, settings);
            SelectedTracksView.MOD.log("Bitwig's toggle didn't hide the device panel");
        } catch (Throwable t) {
            SelectedTracksView.MOD.log("could not hide the device panel", t);
        }
        return null;
    }

    /**
     * Shows the device panel this view hid, if it is still hidden. When the window is in another mode
     * by now, that mode's own device panel is left as it is.
     */
    static void restore(aBW window, Hidden hidden) {
        try {
            if (node(window) != hidden.panel || window.RDJ() != hidden.settings) showElsewhere(hidden);
            else if (Boolean.FALSE.equals(shown(hidden.settings, hidden.panel))) toggle(window);
        } catch (Throwable t) {
            SelectedTracksView.MOD.log("could not show the device panel again", t);
        }
    }

    /**
     * Shows a panel of a mode that isn't the window's current one, as the toggle would there but
     * without the focus. A tab group is only opened when it is still closed: a tab chosen since stays.
     */
    private static void showElsewhere(Hidden hidden) {
        AQw own = hidden.panel.cfM(hidden.settings);
        if (own != null) {
            own.setBoolValue(true);
            return;
        }
        Object group = hidden.panel.IwV(ajF.class);
        if (group instanceof ajF tabs) {
            LJt choice = tabs.cfM(hidden.settings);
            if (choice != null && "".equals(choice.getValue())) choice.setValue(hidden.panel.tSS());
        }
    }

    /** A device panel a view hid: its node, and the view settings that say whether it is shown. */
    record Hidden(akQ panel, gJi settings) {
    }
}
