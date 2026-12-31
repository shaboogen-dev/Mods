package patchbay.mods.grid_add_preset;

import java.io.File;

import bitwig.obf.zA; // a Bitwig preset result in the browser, which knows its device
import bml.actions.ActionContext;
import com.bitwig.base.io.z2y; // a path, as Bitwig keeps one
import com.bitwig.flt.app.CHR; // the application window controller (shows notifications)
import com.bitwig.flt.document.core.master.device.IcG; // a Grid

/**
 * Make Device and Fuse into Module on a Grid preset: the preset's file goes to Designer: Grid ({@link Designer}),
 * which opens its editor on it as a new device, or as a new module that its first Build puts in the open Grid. Each
 * says why when it can't (a locked preset, no Grid open).
 */
final class PresetDesigner {
    private PresetDesigner() {
    }

    static boolean offered(ActionContext context) {
        return AddPreset.gridPreset(context.item()) != null && Designer.installed();
    }

    static void makeDevice(ActionContext context) {
        File f = file(context);
        if (f == null) return;
        String why = Designer.openDevice(f.getAbsolutePath(), context.widget());
        if (why != null) tell("Make Device: can't open " + name(f) + ": " + why + ". Load it on a track instead, then right-click the device > Make Device.");
    }

    static void fuseIntoModule(ActionContext context) {
        File f = file(context);
        if (f == null) return;
        IcG grid = Editors.openGrid(context.widget());
        if (grid == null) {
            tell("Fuse into Module: open a Poly Grid, FX Grid or Note Grid first: the module goes into the open Grid.");
            return;
        }
        String why = Designer.openModule(f.getAbsolutePath(), grid, context.widget());
        if (why != null) tell("Fuse into Module: can't open " + name(f) + ": " + why + ". Load it on a track instead, select its modules and choose Fuse into Module.");
    }

    /** The right-clicked preset's file, or null. */
    private static File file(ActionContext context) {
        try {
            zA preset = AddPreset.gridPreset(context.item());
            z2y path = preset == null ? null : preset.tp2(); // tp2(): its file, as Bitwig's path
            return path == null ? null : path.cfM();          // cfM(): as a File
        } catch (Throwable t) {
            AddPreset.MOD.log("Can't read the preset's file", t);
            return null;
        }
    }

    private static String name(File f) {
        return f.getName().replaceAll("(?i)\\.bwpreset$", "");
    }

    private static void tell(String message) {
        try {
            CHR.Grk().hUR(message); // Bitwig's notification bar
        } catch (Throwable t) {
            AddPreset.MOD.log(message, t);
        }
    }
}
