package patchbay.mods.device_window_helper;

import bml.preferences.Page;
import bml.preferences.PreferenceProvider;
import bml.preferences.Preferences;
import bml.preferences.Section;

/** Settings > Mods > Plug-in Window Helper (through Framework: Settings): one on/off checkbox, applied at once. */
public final class DeviceWindowSettings implements PreferenceProvider {
    @Override
    public void declare(final Preferences preferences) {
        final Page mods = preferences.page("mods", "Mods"); // the page every mod shares: this exact ID
        final Section section = preferences.section(mods, "device-window-helper", "Plug-in Window Helper");
        preferences.checkbox("open_on_load", "Open VST / CLAP plug-in windows on load")
                   .in(section)
                   .value(DeviceWindowHelper::openOnLoad, DeviceWindowHelper::setOpenOnLoad);
    }
}
