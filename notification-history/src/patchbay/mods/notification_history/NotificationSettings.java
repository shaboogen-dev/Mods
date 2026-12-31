package patchbay.mods.notification_history;

import bml.preferences.Page;
import bml.preferences.PreferenceProvider;
import bml.preferences.Preferences;
import bml.preferences.Section;

/** Settings > Mods > Notifications (through Framework: Settings): one checkbox per behaviour, applied at once. */
public final class NotificationSettings implements PreferenceProvider {
    @Override
    public void declare(final Preferences preferences) {
        final Page mods = preferences.page("mods", "Mods"); // the page every mod shares: this exact ID
        final Section section = preferences.section(mods, "notification_history", "Notifications");
        preferences.checkbox("keep_history", "Keep notification history")
                   .in(section)
                   .value(Options::history, Options::setHistory);
        preferences.checkbox("popups_in_centre", "Show pop-ups in the centre")
                   .in(section)
                   .value(Options::popups, Options::setPopups);
        preferences.checkbox("tidy_task_rows", "More organised notifications")
                   .in(section)
                   .value(Options::tidy, Options::setTidy);
    }
}
