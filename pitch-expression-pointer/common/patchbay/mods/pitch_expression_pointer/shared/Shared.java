package patchbay.mods.pitch_expression_pointer.shared;

import bml.api.Bml;

/**
 * What the mod's parts share. This class names no Bitwig class, so it loads on every Bitwig version:
 * the main part notes Alt here and the 6.2 part reads it.
 */
public final class Shared {
    private static final Bml.Mod MOD = Bml.mod("pitch-expression-pointer");

    /** Whether Alt is held, for any window, as Bitwig last stored it. */
    public static volatile boolean altHeld;

    private static volatile boolean failureLogged;

    private Shared() {
    }

    /** Logs the first failure only: the hooks run during paint and on every mouse move. */
    public static void contain(String hook, Throwable t) {
        if (!failureLogged) {
            failureLogged = true;
            MOD.log(hook + ": failed, using Bitwig's own value", t);
        }
    }
}
