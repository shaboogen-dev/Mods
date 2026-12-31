package patchbay.mods.grid_add_preset;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import bitwig.obf.XPA; // loads a device file without changing the project
import bitwig.obf.XuI; // options for a paste
import bitwig.obf.xiW; // modules copied from a Grid, as Bitwig's clipboard holds them
import bitwig.obf.zA; // a Bitwig preset result in the browser, which knows its device
import bml.actions.ActionContext;
import bml.api.Bml;
import com.bitwig.base.async.lBQ; // a completion listener
import com.bitwig.base.async.oRV; // a result listener
import com.bitwig.flt.app.CHR; // the application window controller (shows notifications)
import com.bitwig.flt.document.core.iface.clipboard.module.ModuleGridInsertionPoint; // a place in a Grid to paste modules
import com.bitwig.flt.document.core.master.IG1; // what a load produced
import com.bitwig.flt.document.core.master.device.AxS; // a Bitwig device
import com.bitwig.flt.document.core.master.device.IcG; // a Grid
import com.bitwig.flt.document.core.master.device.rSf; // a Grid module
import com.bitwig.flt.document.core.master.device.xlG; // a device
import com.bitwig.flt.document.core.master.g2L; // a document: the project, or a hidden one

/**
 * Add to Open Grid: loads the preset into a hidden document, as Bitwig's own module copy does,
 * then pastes all of its modules into the open Grid through Bitwig's own paste. The paste keeps
 * the modules' layout, values and the cables between them, and is one Undo step.
 */
final class AddPreset {
    static final Bml.Mod MOD = Bml.mod("grid-add-preset");

    /** The Grid devices whose presets hold a patch the open Grid can take: Poly Grid, FX Grid, Note Grid. */
    private static final Set<UUID> GRID_DEVICES = Set.of(
            UUID.fromString("a33bba66-8cd4-4f89-aee5-68bf67f70a54"),  // Poly Grid
            UUID.fromString("d641f61b-d4db-4006-930e-cdd7aeb3e9d7"),  // FX Grid
            UUID.fromString("264d6f4e-5067-46c9-a4fa-a75a295d9e01")); // Note Grid

    /** Empty rows left between the open patch and the added one. */
    private static final int GAP = 1;

    private AddPreset() {
    }

    static boolean offered(ActionContext context) {
        return gridPreset(context.item()) != null && Editors.openGrid(context.widget()) != null;
    }

    static void run(ActionContext context) {
        zA preset = gridPreset(context.item());
        if (preset == null) return; // not a Grid preset
        IcG target = Editors.openGrid(context.widget());
        if (target == null) {
            tell("Open a Poly Grid, FX Grid or Note Grid first.");
            return;
        }
        g2L project = target.cc_(); // the open Grid's project
        if (project == null) return;
        try {
            project.cfM(preset.tp2(), new Load(project, target, preset)); // tp2(): the preset's file
        } catch (Throwable t) {
            MOD.log("Loading the preset failed: " + preset.tp2(), t);
            tell("Couldn't load the preset.");
        }
    }

    /** The clicked result, when it's a Bitwig preset of Poly Grid, FX Grid or Note Grid. */
    static zA gridPreset(Object item) {
        if (!(item instanceof zA preset)) return null;
        UUID device = preset.Z1C(); // Z1C(): its device's ID
        return device != null && GRID_DEVICES.contains(device) ? preset : null;
    }

    /** Runs when Bitwig has loaded the preset. Must never throw: Bitwig's loader doesn't expect it to. */
    private static final class Load extends XPA {
        private final IcG target;
        private final zA preset;
        private boolean answered;

        Load(g2L project, IcG target, zA preset) {
            super(project, false, new Listener("load " + preset.tp2()));
            this.target = target;
            this.preset = preset;
        }

        @Override
        public void cfM(IG1 result, oRV done) {
            if (answered) return; // a load can report more than once
            answered = true;
            try {
                xlG device = result.MRY() ? null : (xlG) result.cfM(0).MRY(); // MRY(): empty; cfM(0).MRY(): the first device
                paste(device, target, preset);
            } catch (Throwable t) {
                MOD.log("Adding the preset failed: " + preset.tp2(), t);
                tell("Couldn't add the preset to the Grid.");
            }
        }
    }

    private static void paste(xlG loaded, IcG target, zA preset) {
        if (!(loaded instanceof AxS device) || device.zmH() == null) { // zmH(): the device's Grid
            MOD.log("Not a Grid device: " + preset.tp2());
            tell("That preset has no Grid patch.");
            return;
        }
        if (target.cc_() == null || target.qZj()) { // gone from the project, or fixed, while loading
            MOD.log("The open Grid went away while the preset loaded");
            return;
        }

        // A hidden document holds the device, so its modules are in a real Grid, as Bitwig's copy makes them.
        g2L hidden = target.cc_().meo();         // meo(): a new hidden document of the project's kind
        hidden.spd().Lqt().KAS().MRY(device);    // its device chain gets the loaded device
        IcG source = device.zmH();
        List<rSf> modules = new ArrayList<>();
        for (Object o : source.Grk()) if (o instanceof rSf m) modules.add(m); // Grk(): the Grid's modules
        if (modules.isEmpty()) {
            tell("That preset's Grid is empty.");
            return;
        }

        int[] at = place(modules, target);
        rSf anchor = topLeft(modules);
        xiW copied = new xiW(source, anchor, modules);
        // The anchor lands on the insertion point; every module keeps its place relative to it.
        ModuleGridInsertionPoint point = target.MRY(at[0] + anchor.FzB() - at[2], at[1] + anchor.UNj() - at[3], null);
        boolean pasted = point.cfM(copied, XuI.cfM, new Listener("paste " + preset.tp2())); // Bitwig's paste: one Undo step
        if (!pasted) {
            MOD.log("Bitwig refused the paste: " + preset.tp2());
            tell("The open Grid didn't take the patch.");
        }
    }

    /**
     * Where the patch's top-left corner goes, and the patch's own top-left: {x, y, minX, minY}.
     * Into an empty Grid it goes where it was saved; otherwise below everything there, left-aligned
     * with it.
     */
    private static int[] place(List<rSf> modules, IcG target) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE;
        for (rSf m : modules) {
            minX = Math.min(minX, m.FzB()); // FzB(): column
            minY = Math.min(minY, m.UNj()); // UNj(): row
        }
        int left = Integer.MAX_VALUE, bottom = Integer.MIN_VALUE;
        for (Object o : target.Grk()) {
            if (!(o instanceof rSf m)) continue;
            left = Math.min(left, m.FzB());
            bottom = Math.max(bottom, m.UNj() + m.E1b()); // E1b(): height in rows
        }
        if (bottom == Integer.MIN_VALUE) return new int[] {minX, minY, minX, minY};
        return new int[] {left, bottom + GAP, minX, minY};
    }

    private static rSf topLeft(List<rSf> modules) {
        rSf best = modules.get(0);
        for (rSf m : modules) {
            if (m.UNj() < best.UNj() || (m.UNj() == best.UNj() && m.FzB() < best.FzB())) best = m;
        }
        return best;
    }

    private static void tell(String message) {
        try {
            CHR.Grk().hUR("Add to Open Grid: " + message); // Bitwig's notification bar
        } catch (Throwable t) {
            MOD.log(message, t);
        }
    }

    /** Logs a task's failure. */
    private static final class Listener implements lBQ {
        private final String task;

        Listener(String task) {
            this.task = task;
        }

        @Override
        public void taskCompleted() {
        }

        @Override
        public void cfM(Exception failure) {
            MOD.log("Failed: " + task, failure);
        }
    }
}
