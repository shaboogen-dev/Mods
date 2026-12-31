package patchbay.mods.hibernate_tracks;

import bitwig.obf.tWF; // a project's view settings
import bitwig.obf.xJo; // a track
import bml.api.Settings;
import com.bitwig.flt.document.core.master.g2L; // a project

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Bitwig's hide deactivated tracks button. It's a setting of each project, so what this mod did is
 * remembered per project, by the project's own UUID, in the mod's settings. The project's file only
 * gets the setting Bitwig already saves.
 */
final class Hide {
    private static final Settings STORE = Tracks.MOD.settings();

    /** Projects whose hide a delete of their last hibernated tracks released this session: an Undo of that delete hides them again. */
    private static final Set<Object> RELEASED = Collections.newSetFromMap(Collections.synchronizedMap(new WeakHashMap<>()));

    private Hide() {
    }

    private static String key(g2L project) {
        return "turned_on_hide." + project.jFL();
    }

    /** After a Hibernate: hide them if they're showing, and remember it was this mod. If they're hidden already, nothing. */
    static void afterHibernate(g2L project) {
        if (!HibernateSettings.autoHide()) return;
        RELEASED.remove(project); // a new hibernated track: a released hide is history
        tWF view = project.EV();
        if (!view.SQN()) return; // SQN: deactivated tracks are shown
        view.Hnt(false);
        STORE.putBoolean(key(project), true);
        Tracks.MOD.log("hide deactivated tracks turned on");
    }

    /**
     * After a Wake, Make Permanent or delete: show them again only if this mod hid them and no
     * hibernated track is left in this project. Returns true if the mod's hide was released.
     */
    static boolean afterWake(g2L project) {
        if (!STORE.getBoolean(key(project), false)) return false;
        if (anyCopy(project)) return false;
        STORE.remove(key(project)); // the last hibernated track is gone: forget the project, even with the option off
        tWF view = project.EV();
        if (!HibernateSettings.autoHide()) return true;
        boolean hidden = !view.SQN();
        if (hidden) show(view);
        Tracks.MOD.log(hidden ? "hide deactivated tracks turned off" : "hide deactivated tracks was already off: left alone");
        return true;
    }

    /** After a delete of hibernated tracks: as {@link #afterWake}, remembering a release so an Undo of the delete can hide them again. */
    static void afterDelete(g2L project) {
        if (afterWake(project)) RELEASED.add(project);
    }

    /** Whether an Undo or Redo in this project may need the hide reconciled: the mod hid them, or a delete released its hide this session. */
    static boolean involved(g2L project) {
        return STORE.getBoolean(key(project), false) || RELEASED.contains(project);
    }

    /**
     * After an Undo or Redo (and again once the event is over, in case something shows them later):
     * the hide follows the hibernated tracks. Bitwig doesn't record the setting for Undo, so:
     * - hibernated tracks are there (still, or brought back by undoing a delete): deactivated tracks
     *   are hidden again if they were hidden when the Undo began, or if a delete had released the
     *   mod's hide; the mod owns the hide again;
     * - none is left (a Redo of a delete): the mod's hide is released, as after a Wake.
     * A hide the user turned off before the Undo stays off.
     */
    static void reconcile(g2L project, boolean hiddenAtStart, String what) {
        if (!HibernateSettings.autoHide()) return;
        boolean recorded = STORE.getBoolean(key(project), false);
        boolean released = RELEASED.contains(project);
        if (!recorded && !released) return;
        if (anyCopy(project)) {
            if (!hiddenAtStart && !released) return; // the user showed them: left alone
            tWF view = project.EV();
            if (view.SQN()) { // SQN: deactivated tracks are shown
                view.Hnt(false);
                Tracks.MOD.log(what + " showed deactivated tracks: hidden again");
            }
            if (!recorded) STORE.putBoolean(key(project), true);
            RELEASED.remove(project);
        } else if (afterWake(project)) {
            RELEASED.add(project);
        }
    }

    private static void show(tWF view) {
        view.Hnt(true);
    }

    private static boolean anyCopy(g2L project) {
        for (xJo track : Pairing.allTracks(project)) {
            if (Pairing.sourceId(track) != null) return true;
        }
        return false;
    }
}
