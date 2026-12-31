package patchbay.mods.panel_sides;

import bml.preferences.Page;
import bml.preferences.PreferenceProvider;
import bml.preferences.Preferences;
import bml.preferences.Section;

/**
 * Settings > Mods > Streamlined Views (through Framework: Settings), in this order (the framework
 * keeps a mod's rows in the order it declares them): Full Width Device Panel (applied at once with
 * the stack; at the next start with View Mode Type Original, and labelled so), Browser Panel Type
 * (Original, Bitwig's tabs, or Stacked, a column each; applied at the next start) and View Mode
 * Type (Original or Streamlined, applied at the next start). The control IDs and stored keys are
 * those of earlier versions, so choices carry over.
 */
public final class PanelSidesSettings implements PreferenceProvider {
    @Override
    public void declare(Preferences preferences) {
        Page mods = preferences.page("mods", "Mods"); // the page every mod shares: this exact ID
        Section section = preferences.section(mods, "streamlined_views", "Streamlined Views");
        String fullWidth = PanelSides.streamlinedActive()
                ? "Full width device panel"                // applied at once
                : "Full width device panel (needs restart)"; // View mode type Original
        preferences.checkbox("device-panel-full-width", fullWidth)
                   .in(section)
                   .value(PanelSides::deviceFullWidth, PanelSides::setDeviceFullWidth);
        preferences.choice("browser-panels", "Browser panel type (needs restart)", "Original", "Stacked")
                   .in(section)
                   .value(PanelSides::browserPanels, PanelSides::setBrowserPanels);
        preferences.choice("view-type", "View mode type (needs restart)", "Original", "Streamlined")
                   .in(section)
                   .value(PanelSides::viewType, PanelSides::setViewType);
    }
}
