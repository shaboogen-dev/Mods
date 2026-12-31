package patchbay.mods.mix_map;

import bml.panels.PanelScale;
import bml.preferences.Page;
import bml.preferences.PreferenceProvider;
import bml.preferences.Preferences;
import bml.preferences.Section;

/**
 * Settings > Mods > Panel Scale: the panel's scale, a row labelled "Mix Map". The section is shared
 * with Panel: Scale Each Panel (same ID and title); either mod alone declares it. The value is
 * Framework: Panels' own (the same one the button's right-click menu sets), so a change applies at
 * once in every window.
 */
public final class MixMapSettings implements PreferenceProvider {
    @Override
    public void declare(Preferences preferences) {
        Page mods = preferences.page("mods", "Mods"); // the page every mod shares: this exact ID
        Section section = preferences.section(mods, "panel_scale", "Panel Scale"); // shared with Panel: Scale Each Panel
        preferences.dropdown("scale", "Mix Map", PanelScale.choices().toArray(String[]::new))
                   .in(section)
                   .value(() -> PanelScale.get(MixMapPanels.MOD_ID, MixMapPanels.VIEW_ID),
                          choice -> PanelScale.set(MixMapPanels.MOD_ID, MixMapPanels.VIEW_ID, choice));
    }
}
