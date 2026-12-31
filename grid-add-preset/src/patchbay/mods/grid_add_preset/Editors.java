package patchbay.mods.grid_add_preset;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

import bitwig.obf.dve; // a widget
import com.bitwig.flt.document.core.master.device.IcG; // a Grid: the modules and cables of a Grid device
import com.bitwig.flt.widget.core.device.kUM; // the Grid editor widget

/**
 * The Grid editors Bitwig has made, held weakly, and the choice of the open one. A Grid editor
 * can be in the device panel or in a window of its own, so it isn't always under the browser
 * that was right-clicked.
 */
final class Editors {
    private static final int MAX = 64;

    /** Newest last. Only touched on Bitwig's UI thread, but guarded anyway. */
    private static final List<WeakReference<kUM>> SEEN = new ArrayList<>();

    private Editors() {
    }

    static void note(kUM editor) {
        if (editor == null) return;
        synchronized (SEEN) {
            SEEN.removeIf(r -> r.get() == null || r.get() == editor);
            SEEN.add(new WeakReference<>(editor));
            while (SEEN.size() > MAX) SEEN.remove(0);
        }
    }

    /**
     * The Grid of the open Grid editor, or null when none is shown or it won't take pasted modules.
     * With several shown, the one in the same window as the right-clicked browser wins, then the
     * newest.
     */
    static IcG openGrid(Object clicked) {
        dve browserRoot = clicked instanceof dve w ? root(w) : null;
        IcG sameWindow = null;
        IcG newest = null;
        List<kUM> editors = new ArrayList<>();
        synchronized (SEEN) {
            SEEN.removeIf(r -> r.get() == null);
            for (WeakReference<kUM> r : SEEN) {
                kUM e = r.get();
                if (e != null) editors.add(e);
            }
        }
        for (kUM editor : editors) {
            try {
                IcG grid = editableGrid(editor);
                if (grid == null || !shown(editor)) continue;
                newest = grid;
                if (browserRoot != null && root(editor) == browserRoot) sameWindow = grid;
            } catch (Throwable t) {
                // an editor being torn down; not a candidate
            }
        }
        return sameWindow != null ? sameWindow : newest;
    }

    /** The editor's Grid, when it is in a project and takes pasted modules. */
    private static IcG editableGrid(kUM editor) {
        if (!(editor.MJs() instanceof IcG grid)) return null; // MJs(): the grid it shows; null once disposed
        if (grid.cc_() == null) return null;                  // cc_(): its document; null outside a project
        if (grid.qZj()) return null;                           // qZj(): a fixed Grid (Polymer, Filter+, Sweep), which refuses pastes
        return grid;
    }

    /** Shown, with every widget above it shown. */
    private static boolean shown(dve widget) {
        for (dve w = widget; w != null; w = w.RbC()) { // RbC(): the parent widget
            if (!w.Pfd()) return false;                // Pfd(): shown
        }
        return true;
    }

    private static dve root(dve widget) {
        dve top = widget;
        for (dve w = widget; w != null; w = w.RbC()) top = w;
        return top;
    }
}
