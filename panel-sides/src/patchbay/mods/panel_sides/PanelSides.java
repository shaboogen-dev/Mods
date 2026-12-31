package patchbay.mods.panel_sides;

import bitwig.obf.aBW; // a window's project view (its layout widgets and bottom bar)
import bitwig.obf.akC; // a display profile: its windows and their layouts
import bitwig.obf.akQ; // a panel
import bitwig.obf.akn; // a mode of the main view area (ARRANGE, MIX, EDIT)
import bitwig.obf.dWb; // a row or column of widgets
import bitwig.obf.dve; // a widget
import bml.api.Arg;
import bml.api.At;
import bml.api.Bml;
import bml.api.Settings;
import bml.api.Hook;
import bml.api.Return;
import bml.api.This;
import bml.panels.Panels;
import com.bitwig.base.geom.IBe; // the bottom bar's row style
import com.bitwig.flt.document_view_settings.rsB; // the base of a project's view settings: holds the current mode

/**
 * Panel: Streamlined Views (mod ID panel-sides). The helper class: the hooks and the setting.
 *
 * Bitwig builds each display profile as a tree of splitters at startup. Framework: Panels runs this
 * mod's layout policy (Streamlined) on each profile: the view stack in place of the main area's
 * modes, and the device panel inside the main area or across the full width. The hooks here make
 * Bitwig's modes presets of the stack and give the bottom bar the device panel's button. A change
 * of the setting rebuilds the window at once.
 */
public final class PanelSides {
    static final Bml.Mod MOD = Bml.mod("panel-sides");
    private static final Settings STORE = MOD.settings();
    private static final String FULL_WIDTH_KEY = "device_panel_full_width";
    private static final String VIEW_TYPE_KEY = "view_type";
    private static final String BROWSER_PANELS_KEY = "browser_panels";

    static final int ORIGINAL = 0;
    static final int STREAMLINED = 1;

    static final int TABS = 0;     // Browser Panel Type "Original": Bitwig's tab group (the default)
    static final int SEPARATE = 1; // Browser Panel Type "Stacked": a column each

    /**
     * The view type this session runs with, read once at startup: Framework: Panels and Actions and
     * Menus take their declarations before any window exists, so a change applies at the next start.
     */
    private static final boolean STREAMLINED_ACTIVE = storedViewType() == STREAMLINED;

    /** Whether this session has the browser side's separate columns: read once at startup, as the View Mode Type. */
    private static final boolean SEPARATE_ACTIVE = storedBrowserPanels() == SEPARATE;

    /** The layout this session uses: read at startup, then changed with the setting. */
    private static volatile boolean deviceFullWidth = STORE.getBoolean(FULL_WIDTH_KEY, false);

    private PanelSides() {
    }

    // ---------- The settings ----------

    /** Whether this session has the view stack (View Mode Type "Streamlined" when Bitwig started). */
    static boolean streamlinedActive() {
        return STREAMLINED_ACTIVE;
    }

    /** The stored View Mode Type: the one the next start uses. */
    static int viewType() {
        return storedViewType();
    }

    static void setViewType(int type) {
        if (type != ORIGINAL && type != STREAMLINED) return;
        STORE.putInt(VIEW_TYPE_KEY, type); // applies at the next start
    }

    private static int storedViewType() {
        int type = STORE.getInt(VIEW_TYPE_KEY, STREAMLINED);
        return type == ORIGINAL ? ORIGINAL : STREAMLINED;
    }

    /** Whether this session shows the browser side's panels as separate columns (Browser Panel Type "Stacked" at startup). */
    static boolean separateBrowserPanelsActive() {
        return SEPARATE_ACTIVE;
    }

    /** The stored Browser Panel Type: the one the next start uses. */
    static int browserPanels() {
        return storedBrowserPanels();
    }

    static void setBrowserPanels(int choice) {
        if (choice != TABS && choice != SEPARATE) return;
        STORE.putInt(BROWSER_PANELS_KEY, choice); // applies at the next start
    }

    private static int storedBrowserPanels() {
        return STORE.getInt(BROWSER_PANELS_KEY, TABS) == SEPARATE ? SEPARATE : TABS;
    }

    static boolean deviceFullWidth() {
        return deviceFullWidth;
    }

    /**
     * With the view stack: applied at once (the device panel moves and the window is rebuilt).
     * With View Mode Type "Original": stored only, applied at the next start, since Bitwig's lower
     * groups are changed only while the profiles are built.
     */
    static void setDeviceFullWidth(boolean full) {
        STORE.putBoolean(FULL_WIDTH_KEY, full);
        boolean changed = full != deviceFullWidth;
        deviceFullWidth = full; // with Original, only shown in Settings until the next start
        if (STREAMLINED_ACTIVE && changed) Panels.refresh(); // the policy's arrange places the device panel again
    }

    // ---------- Hooks: the view stack's modes and the device panel ----------

    /** Every mode change (chooser, "Switch to Mode", controllers, project load) passes here: its preset. */
    @Hook(target = rsB.class, method = "Hnt(Lakn;)V", at = At.ENTRY, id = "mode-preset")
    public static void modeChosen(@This rsB settings, @Arg(0) akn mode) {
        try {
            Streamlined.modeChosen(settings, mode);
        } catch (Throwable failure) {
            MOD.log("Could not apply the views of mode " + (mode == null ? null : mode.tSS()), failure);
        }
    }

    /**
     * Bitwig's Toggle maximized editing mode asks the display profile for the mode to switch to:
     * the next toggle-back mode after the current one, or null to go back to the project's previous
     * mode (gJi.UNj()). Only that action asks. With the view stack EDIT is a plain mode, so the
     * answer comes from here: EDIT, or null while in EDIT.
     */
    @Hook(target = akC.class, method = "cfM(Lakn;)Lakn;", at = At.WRAP_RETURN, allReturns = true,
          id = "edit-view-toggle")
    public static akn editViewToggle(@Return akn next, @This akC profile, @Arg(0) akn currentMode) {
        try {
            return Streamlined.editViewToggle(profile, currentMode, next);
        } catch (Throwable failure) {
            MOD.log("Could not answer Toggle maximized editing mode; Bitwig's own answer is used.", failure);
            return next;
        }
    }

    /** After every mode change: on entering EDIT, the toggle's way back is the mode it came from. */
    @Hook(target = rsB.class, method = "Hnt(Lakn;)V", at = At.BEFORE_RETURN, id = "edit-view-toggle-back")
    public static void modeChanged(@This rsB settings) {
        try {
            Streamlined.modeChanged(settings);
        } catch (Throwable failure) {
            MOD.log("Could not keep the mode Toggle maximized editing mode goes back to", failure);
        }
    }

    /**
     * The bottom bar's left group: a panel outside the main area gets Bitwig's button there. The
     * device panel across the full width is outside it, and has its own button already.
     */
    @Hook(target = akQ.class, method = "cfM(LdWb;LaBW;)V", at = At.REPLACE_CALL, id = "left-group-button",
          callOwner = akQ.class, call = "Hnt(LdWb;LaBW;)V", occurrence = 1)
    public static void leftGroupButton(akQ panel, dWb row, aBW window) {
        sideGroupButton(panel, row, window);
    }

    /** The bottom bar's right group: as the left group. */
    @Hook(target = akQ.class, method = "MRY(LdWb;LaBW;)V", at = At.REPLACE_CALL, id = "right-group-button",
          callOwner = akQ.class, call = "Hnt(LdWb;LaBW;)V", occurrence = 1)
    public static void rightGroupButton(akQ panel, dWb row, aBW window) {
        sideGroupButton(panel, row, window);
    }

    private static void sideGroupButton(akQ panel, dWb row, aBW window) {
        boolean devices;
        try {
            devices = Streamlined.isDevices(panel) || OriginalFullWidth.isDevices(panel);
        } catch (Throwable failure) {
            devices = false;
        }
        if (!devices) panel.Hnt(row, window); // Bitwig's button for the panel
    }

    /** The bottom bar: the device panel's button in place of the per-mode panel buttons. */
    @Hook(target = aBW.class, method = "LEd()Ldve;", at = At.REPLACE_CALL, id = "device-button",
          callOwner = akC.class, call = "MRY(LaBW;Lcom/bitwig/base/geom/IBe;)Ldve;", occurrence = 1)
    public static dve deviceButton(akC profile, aBW window, IBe style) {
        try {
            dve row = Streamlined.deviceButton(profile, window, style);
            if (row == null) row = OriginalFullWidth.deviceButton(profile, window, style); // View Mode Type "Original"
            if (row != null) return row;
        } catch (Throwable failure) {
            MOD.log("Could not build the device panel button; the bottom bar keeps Bitwig's panel buttons.", failure);
        }
        return profile.MRY(window, style); // Bitwig's per-mode panel buttons
    }
}
