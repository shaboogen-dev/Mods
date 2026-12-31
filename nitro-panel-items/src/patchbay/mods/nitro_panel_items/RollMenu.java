package patchbay.mods.nitro_panel_items;

import bitwig.obf.dKW; // a right-click menu being built: ELS() a line
import bitwig.obf.dve; // a widget
import bitwig.obf.enQ; // the widgets under a point: cfM(widget, x, y, test) the one inside it that passes
import bitwig.obf.pCi; // a test of a widget
import com.bitwig.flt.widget.core.device.kUM; // the Grid editor

import bml.api.Arg;
import bml.api.At;
import bml.api.Hook;
import bml.api.This;

/** The piano roll's Copy, Paste and Clear Steps in the Grid: first in the module's own right-click menu, which stays whole. */
public final class RollMenu {
    private RollMenu() {
    }

    /** The Grid editor fills its right-click menu for the module under the pointer. */
    @Hook(target = kUM.class, method = "cfM(LdKW;DDLeoV;)V", at = At.ENTRY, id = "roll-menu")
    public static void menu(@This kUM editor, @Arg(0) dKW menu, @Arg(1) double x, @Arg(2) double y) {
        try {
            dve under = enQ.cfM(editor, x, y, (pCi) w -> w instanceof PianoRoll);
            if (!(under instanceof PianoRoll roll)) return;
            roll.rows(menu);
            menu.ELS();
        } catch (Throwable t) {
            Items.report("piano roll menu", t);
        }
    }
}
