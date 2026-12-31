package patchbay.mods.panel_sides;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import bitwig.obf.AQw; // a saved on/off value (here: a panel's "is shown")
import bitwig.obf.LJt; // a saved text value (here: a tab group's shown tab)
import bitwig.obf.aBW; // a window's project view
import bitwig.obf.ajF; // a tab group (several panels, one shown)
import bitwig.obf.ajS; // the device panel
import bitwig.obf.akC; // a display profile: its windows, modes and layouts
import bitwig.obf.akQ; // a panel
import bitwig.obf.akZ; // a splitter between two parts of a window's layout
import bitwig.obf.akn; // a mode (ARRANGE, MIX, EDIT)
import bitwig.obf.akq; // the main view area: one layout per mode
import bitwig.obf.akw; // a part of a window's layout
import bitwig.obf.akx; // a part of a layout that names the panel docked windows go to
import bitwig.obf.akz; // one mode's layout
import bitwig.obf.dAd; // a toggle button widget
import bitwig.obf.dVx; // which side of a splitter keeps its size
import bitwig.obf.dWb; // a row or column of widgets
import bitwig.obf.dmQ; // a clickable action that runs a Runnable
import bitwig.obf.dpN; // Bitwig's UI event loop
import bitwig.obf.dve; // a widget
import bitwig.obf.dws; // what a button runs when clicked
import bml.panels.Layout;
import com.bitwig.base.geom.IBe; // the bottom bar's row style
import com.bitwig.flt.document_view_settings.gJi; // a project's view settings for one display profile

/**
 * The device panel across the full width with View Mode Type "Original" (Bitwig's own modes). Applied
 * when Bitwig starts: the setting is read once, while the display profiles are built.
 *
 * Bitwig builds a device panel per mode, as a tab of the mode's lower tab group (Single Large
 * Monitor: ARRANGE Detail Editor / Devices / Mixer, MIX Detail Editor / Devices, EDIT Devices /
 * Mixer). With the setting on, while the profile is built (before any window exists), each of
 * those groups loses its device panel through Bitwig's own removal (ajF.cfM(akQ, int, boolean),
 * which keeps the group's lists in step), and one device panel goes under the whole window, above
 * the on-screen keyboard. The groups are Bitwig's own, so the mods' views get their tabs in them as
 * usual (Framework: Panels places them after the layout step). With the setting off nothing is
 * changed. Nothing is moved while Bitwig runs: a change applies at the next start.
 *
 * Saved values: the groups keep their names and places, so their shown tab and their tabs' values
 * are as in Bitwig. The shared device panel has new keys (its split's divider: its height; its
 * "is shown"), which Bitwig without the mod ignores. A group whose saved tab is the device panel
 * (from Bitwig's layout) is closed instead, and the shared device panel shown.
 */
final class OriginalFullWidth {
    private static final Map<akC, Profile> PROFILES = Collections.synchronizedMap(new IdentityHashMap<>());
    private static final ViewAction TOGGLE_DEVICES = new ViewAction("panel_sides_click_toggle_devices", "Show or hide the device panel");
    private static final String DEVICES = "devices"; // the device panel's name in Bitwig's groups

    /** One profile's shared device panel and the lower groups it took the device panel out of. */
    private record Profile(ajS devices, List<ajF> groups) {
    }

    private OriginalFullWidth() {
    }

    // ---------- Building (the layout phase, View Mode Type Original, setting on at startup) ----------

    /** With the setting on: the modes' lower groups without their device panel, and the shared one. */
    static void layout(Layout layout) {
        if (!PanelSides.deviceFullWidth()) return; // off: Bitwig's layout, untouched
        akC profile = (akC) layout.profile();
        try {
            if (profile.uWE() == 0) return;
            akw root = profile.cfM(0).TMF(); // the first window's layout
            akq main = Streamlined.findMain(root);
            akZ keyboardSplit = Streamlined.findKeyboardSplit(root);
            akn arrange = profile.IwV("ARRANGE");
            akn mix = profile.IwV("MIX");
            akn edit = profile.IwV("EDIT");
            if (main == null || keyboardSplit == null || arrange == null || mix == null || edit == null) {
                PanelSides.MOD.log("Display profile " + profile.MIO() + " has no ARRANGE / MIX / EDIT main area with the "
                        + "on-screen keyboard below; its device panel stays as Bitwig builds it.");
                return;
            }
            ajS devices = ajS.cfM(DEVICES);
            devices.lYc(true); // can be hidden: has its own "is shown"
            devices.TtY(true); // shown by default, as Bitwig's groups show it by default
            devices.Grk(true); // Bitwig's separator flag: a divider before its button (read as jFL())
            PassThroughSplitter split = PassThroughSplitter.create("panel_sides_devices_splitter", null);
            split.cfM(dVx.MRY); // the device panel keeps its height
            List<ajF> groups = new ArrayList<>();
            akQ dock = null;
            for (akn mode : new akn[] {arrange, mix, edit}) {
                ajF group = withoutDevices(profile, main, mode);
                if (group == null) continue;
                groups.add(group);
                if (dock == null) dock = group.wYK(); // ARRANGE's: expanded device views dock into the arranger
            }
            if (groups.isEmpty()) return; // nothing taken out: no second device panel either
            if (dock != null) ((akx) split).MRY(dock);
            akw upper = keyboardSplit.E3(); // the Inspector, main area and Browser panel
            keyboardSplit.MRY(Streamlined.standIn());
            split.MRY(upper);
            split.IwV(devices);
            keyboardSplit.MRY(split);
            PROFILES.put(profile, new Profile(devices, groups));
        } catch (Throwable failure) {
            PanelSides.MOD.log("Could not put the device panel across the full width in display profile "
                    + profile.MIO() + "; untick the setting and restart.", failure);
        }
    }

    /** Takes the device panel out of the mode's lower group; returns the group, or null if it stays as Bitwig builds it. */
    private static ajF withoutDevices(akC profile, akq main, akn mode) {
        try {
            akz modeLayout = main.cfM(mode);
            ajF group = modeLayout != null && modeLayout.TMF() != null ? devicesGroup(modeLayout.TMF()) : null;
            if (group == null) {
                PanelSides.MOD.log("Display profile " + profile.MIO() + ", mode " + mode.tSS()
                        + ": no lower panel with the device panel; this mode stays as Bitwig builds it.");
                return null;
            }
            List<?> tabs = group.lYc();
            for (int i = 0; i < tabs.size(); i++) {
                if (tabs.get(i) instanceof ajS panel) {
                    group.cfM((akQ) panel, i, false); // Bitwig's own removal of a tab
                    break;
                }
            }
            group.MRY(-1); // no tab by default (it was the device panel): the group starts closed
            return group;
        } catch (Throwable failure) {
            PanelSides.MOD.log("Display profile " + profile.MIO() + ", mode " + mode.tSS()
                    + ": could not take the device panel out of its lower panel.", failure);
            return null;
        }
    }

    /** The tab group with one device panel among its tabs, in a mode's layout. */
    private static ajF devicesGroup(akw node) {
        if (node instanceof ajF group) {
            int devices = 0;
            for (Object tab : group.lYc()) {
                if (tab instanceof ajS) devices++;
            }
            return devices == 1 && group.lYc().size() > 1 ? group : null;
        }
        if (!(node instanceof akZ splitter)) return null;
        ajF found = devicesGroup(splitter.E3());
        return found != null ? found : devicesGroup(splitter.wGc());
    }

    /** Whether the panel is a profile's shared device panel. */
    static boolean isDevices(Object panel) {
        synchronized (PROFILES) {
            for (Profile p : PROFILES.values()) {
                if (panel == p.devices()) return true;
            }
        }
        return false;
    }

    // ---------- The bottom bar's button, the action, and saved tabs ----------

    /**
     * With the device panel across the full width: Bitwig's own per-mode panel buttons (a card
     * stack, one row per mode, akC.MRY), with the device panel's button at the end of each mode's
     * row, after Bitwig's separator (ajF.cfM(row), as akQ.Hnt adds it for a panel whose separator
     * flag is set). Null otherwise (Bitwig's buttons alone).
     */
    static dve deviceButton(akC profile, aBW window, IBe style) {
        Profile p = PROFILES.get(profile);
        if (p == null) return null;
        closeDevicesTabs(p, window);
        dve bitwigButtons = profile.MRY(window, style); // Bitwig's per-mode panel buttons
        AQw shown = p.devices().cfM(window.RDJ());
        if (shown == null) return bitwigButtons;
        int rows = 0;
        if (bitwigButtons != null) {
            for (Object card : bitwigButtons.jm_()) { // its rows, one per mode
                if (!(card instanceof dWb row)) continue;
                if (p.devices().jFL()) ajF.cfM(row); // a divider, only after another button
                row.HL(button(p, window, shown));
                rows++;
            }
        }
        if (rows > 0) return bitwigButtons;
        dWb row = dWb.Hnt(style); // not laid out as expected: Bitwig's buttons, then the device panel's
        row.UNj(0.5F);
        if (bitwigButtons != null) row.HL(bitwigButtons);
        row.HL(button(p, window, shown));
        return row;
    }

    /** The device panel's button: Bitwig's own, which shows or hides the shared device panel in one click. */
    private static dAd button(Profile p, aBW window, AQw shown) {
        dAd button = p.devices().FzB(window); // the device panel's icon and style
        button.cfM((dws) dmQ.cfM(TOGGLE_DEVICES, (Runnable) () -> toggle(window)));
        button.z3I("Device panel: click to show or hide it");
        return Streamlined.lit(button, p.devices(), shown); // lit bound after the action is set
    }

    /** Shows or hides the shared device panel; false when the window's profile has none in place. */
    static boolean toggle(aBW window) {
        if (window == null) return false;
        Profile p = PROFILES.get(window.RDJ().IwV());
        if (p == null) return false;
        AQw shown = p.devices().cfM(window.RDJ());
        if (shown != null) shown.setBoolValue(!shown.getBoolValue());
        return true;
    }

    /**
     * A group whose saved tab is the device panel (saved in Bitwig's layout) would stand open with
     * nothing in it: it is closed instead, and the shared device panel shown. After the current
     * event, not while the bottom bar is being built.
     */
    private static void closeDevicesTabs(Profile p, aBW window) {
        dpN.TVZ().asyncExec(() -> {
            try {
                gJi settings = window.RDJ();
                boolean opened = false;
                for (ajF group : p.groups()) {
                    LJt tab = group.cfM(settings);
                    if (tab != null && DEVICES.equals(tab.getValue())) {
                        tab.setValue(""); // closed
                        opened = true;
                    }
                }
                if (opened) {
                    AQw shown = p.devices().cfM(settings);
                    if (shown != null) shown.setBoolValue(true);
                }
            } catch (Throwable failure) {
                PanelSides.MOD.log("Could not close a lower panel saved on the device panel", failure);
            }
        });
    }
}
