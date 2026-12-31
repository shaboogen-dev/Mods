package patchbay.mods.theme_editor;

import bml.preferences.Page;
import bml.preferences.PreferenceProvider;
import bml.preferences.Preferences;
import bml.preferences.Section;

/**
 * "Edit Theme" on Settings > Appearance, under the Theme option: a row of its own without a label,
 * between Framework: Themes' Theme (200) and Framework: Interface's Appearance options (300), so the
 * button sits under the Theme dropdown. It opens the editor as the action does.
 */
public final class SettingsButton implements PreferenceProvider {
    /** Between Theme (200) and Appearance options (300) on the page Themes and Interface share. */
    static final int POSITION = 250;

    @Override
    public void declare(Preferences preferences) {
        Section row = preferences.section(Page.of("appearance"), "theme-editor.edit", POSITION);
        preferences.button("edit_theme", "Edit Theme", () -> EditTheme.open(null)).in(row);
    }
}
