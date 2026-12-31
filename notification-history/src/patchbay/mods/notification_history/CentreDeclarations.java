package patchbay.mods.notification_history;

import bml.notifications.Centre;
import bml.notifications.CentreProvider;

/**
 * What the mod declares with Framework: Notifications (through the registration,
 * {@code notification-centre.properties}): the history's watcher, the pop-ups' toast handler and the
 * tidy task-row layout. Each follows its own option, checked every time, so changing an option needs no
 * restart.
 */
public final class CentreDeclarations implements CentreProvider {
    @Override
    public void declare(Centre centre) {
        centre.watch(new Recorder());
        centre.toasts(new Popups());
        centre.taskRows(TidyRows::tidy);
    }
}
