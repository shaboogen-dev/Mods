package patchbay.mods.pitch_expression_pointer.v62;

import bitwig.obf.Lvk; // the piano roll's mode settings, as the note grid reads them
import bitwig.obf.dEe; // a set of modifier keys
import bitwig.obf.dct; // a mouse press, drag or release
import bitwig.obf.tel; // the expressions the piano roll can edit
import bml.api.At;
import bml.api.Hook;
import com.bitwig.flt.widget.core.timeline.bqR; // the piano roll's note grid
import com.bitwig.flt.widget.core.timeline.yTT; // shared curve-editing helpers
import patchbay.mods.pitch_expression_pointer.shared.Shared;

/**
 * The two hooks whose methods Bitwig 6.2 changed, in 6.2's names. The main part has the same hooks for
 * earlier versions, and does everything else on every version.
 */
public final class Hooks62 {
    private Hooks62() {
    }

    /** The note grid's "which expression": pitch while Alt is held with the pointer tool. */
    @Hook(target = bqR.class, method = "h1j()LCPc;", at = At.REPLACE_CALL, id = "selected-expression-62",
          callOwner = Lvk.class, call = "zT", occurrence = 1)
    public static tel selectedExpression(Lvk settings) {
        tel original = settings.zT(); // selected_piano_roll_expression
        try {
            return Shared.altHeld && settings.Ori().Ni2() ? tel.KYe : original; // the pointer tool: pitch (TRANSPOSE)
        } catch (Throwable t) {
            Shared.contain("selected-expression", t);
            return original;
        }
    }

    /** Alt's "no pitch snap" during a drag: not for this mod's gestures. */
    @Hook(target = yTT.class, method = "dHm(DLdct;LDIw;DLzD2;DLcom/bitwig/flt/widget/core/timeline/Ylp;)D",
          at = At.REPLACE_CALL, id = "normal-snap-62", callOwner = dct.class, call = "pBI", occurrence = 1)
    public static dEe modsForSnap(dct event) {
        dEe original = event.pBI();
        try {
            if (original.KYe() && event.Ori() instanceof bqR grid && !grid.SXT().dvY()) { // Alt, our grid, mode off
                if (original.KXC()) return original; // Ctrl or Cmd: leave Alt in, so Bitwig skips its own pitch snap
                return original.KYe(dEe.dvY); // the same modifiers less the Alt bit
            }
        } catch (Throwable t) {
            Shared.contain("normal-snap", t);
        }
        return original;
    }
}
