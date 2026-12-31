package patchbay.mods.notification_history;

import bitwig.obf.cpI; // a notification-centre entry
import bitwig.obf.dML; // the notification dot at the top right of the window
import bitwig.obf.dpN; // Bitwig's application
import bitwig.obf.yqe; // the notification centre's view
import bitwig.obf.drX; // a widget's press handler
import bitwig.obf.eoW; // a mouse button
import bml.api.Arg;
import bml.api.At;
import bml.api.Hook;
import bml.api.Return;

/**
 * The mod's hooks. Two on the dot's press-handler factory: the left button gets the panel, the right
 * button the dot's menu, everything else Bitwig's own handler. One on the centre's view adding an entry,
 * so that "Show notifications" off keeps the overlay hidden. Nothing they meet reaches Bitwig.
 */
public final class DotHooks {
    private DotHooks() { }

    /** The mouse button of the press the dot is making a handler for (UI thread; read by the next hook). */
    private static eoW button;

    /**
     * The dot's press-handler factory, on entry: notes which button was pressed. The method only makes
     * the handler (no branch, no stack-map frame), so an entry hook is safe there.
     */
    @Hook(target = dML.class, method = "MRY(LeoW;DDLeoV;I)LdrX;", at = At.ENTRY, id = "dot-press")
    public static void dotPress(@Arg(0) eoW pressed) {
        button = pressed;
    }

    /**
     * The dot's press handler, made on each press: for the left button the mod's handler (its click opens
     * or closes the notification panel), for the right button one whose press opens the dot's menu
     * ("Show notifications"); other buttons, "Keep notification history" off and any failure get Bitwig's
     * own.
     */
    @Hook(target = dML.class, method = "MRY(LeoW;DDLeoV;I)LdrX;", at = At.WRAP_RETURN, id = "dot-click")
    public static drX dotClick(@Return drX stock) {
        eoW pressed = button;
        button = null;
        try {
            DotRoute.Button which = pressed == eoW.cfM ? DotRoute.Button.LEFT    // the left button
                                  : pressed == eoW.Hnt ? DotRoute.Button.RIGHT   // the right button
                                  : DotRoute.Button.OTHER;
            switch (DotRoute.of(Options.history() && stock != null, which)) { // option off: Bitwig's own
                case PANEL -> {
                    return new DotClick();
                }
                case MENU -> {
                    return new DotMenu();
                }
                default -> {
                    return stock;
                }
            }
        } catch (Throwable t) {
            Log.MOD.log("the dot's click stays Bitwig's own", t);
            return stock;
        }
    }

    /**
     * The centre's view adding an entry asks the entry whether it opens the overlay, and if so shows it.
     * With "Show notifications" off (the dot's menu) the answer is no, and the overlay, which starts shown
     * in each session, is hidden: off stays off. Otherwise the entry's own answer, as in Bitwig.
     */
    @Hook(target = yqe.class, method = "cfM(LcpI;Z)V", at = At.REPLACE_CALL, id = "overlay-on-new-entry",
          callOwner = cpI.class, call = "ab_()Z", occurrence = 1)
    public static boolean opensOverlay(cpI entry) {
        if (Options.history() && !Options.overlay()) {
            try {
                yqe view = dpN.TVZ().YNG(); // the centre's view
                if (view != null) view.cfM().setBoolValue(false); // the overlay's shown flag
            } catch (Throwable t) {
                Log.MOD.log("could not keep the overlay hidden", t);
            }
            return false;
        }
        return entry.ab_(); // Bitwig's: whether this entry opens the overlay
    }
}
