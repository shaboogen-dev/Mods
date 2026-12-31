package patchbay.mods.device_window_helper;

import bitwig.obf.OJv; // a Bitwig device with its own device window
import bitwig.obf.jsd; // a device, as the device widget knows it
import bitwig.obf.obZ; // the Device Inspector's selection of devices on one track
import bml.api.Arg;
import bml.api.At;
import bml.api.Bml;
import bml.api.Hook;
import bml.api.Settings;
import bml.api.This;
import com.bitwig.flt.document.core.master.device.HSu; // a device in the document
import com.bitwig.flt.widget.core.device.THR; // the device widget's actions
import com.bitwig.flt.widget.core.device.htp; // the device chain's widget actions

/**
 * Device: Plug-in Window Helper.
 *
 * - Bitwig opens a plug-in's window when an instrument or effect is inserted. Unless "Open VST / CLAP
 *   plug-in windows on load" is ticked on Settings > Mods (default unticked), it doesn't. Opening
 *   the window yourself is unchanged.
 * - With several devices selected on a track, showing or hiding one device's window does the same
 *   for the others ({@link SelectedWindows}). Always on: to open one window, select one device.
 */
public final class DeviceWindowHelper {
    static final Bml.Mod MOD = Bml.mod("device-window-helper");
    private static final Settings STORE = MOD.settings();
    private static final String OPEN_ON_LOAD = "open_on_load";
    private static volatile boolean openOnLoad = STORE.getBoolean(OPEN_ON_LOAD, false);

    private DeviceWindowHelper() {
    }

    static boolean openOnLoad() {
        return openOnLoad;
    }

    static void setOpenOnLoad(final Boolean value) {
        final boolean next = value != null && value;
        if (next == openOnLoad) {
            return;
        }
        openOnLoad = next;
        STORE.putBoolean(OPEN_ON_LOAD, next);
    }

    /** An instrument was inserted: leave its plug-in window closed unless the setting says open. */
    @Hook(target = HSu.class, method = "Rh1", at = At.REPLACE_CALL, id = "conditional-automatic-expanded-view-instrument",
          callOwner = HSu.class, call = "E3(Z)V", occurrence = 1)
    public static void openInstrumentWindow(HSu device, boolean flag) {
        if (openOnLoad) device.E3(flag); // Bitwig's own call: opens the plug-in window
    }

    /** An effect was inserted: leave its plug-in window closed unless the setting says open. */
    @Hook(target = HSu.class, method = "Ai", at = At.REPLACE_CALL, id = "conditional-automatic-expanded-view-effect",
          callOwner = HSu.class, call = "E3(Z)V", occurrence = 1)
    public static void openEffectWindow(HSu device, boolean flag) {
        if (openOnLoad) device.E3(flag); // Bitwig's own call: opens the plug-in window
    }

    /**
     * Notes the devices selected on one track whenever that selection changes (one small list per
     * selection of two or more devices, never per frame).
     */
    @Hook(target = obZ.class, method = "NC", at = At.ENTRY, id = "observe-native-same-track-device-selection")
    public static void noteSelection(@This obZ model) {
        SelectedWindows.noteSelection(model);
    }

    /**
     * The user toggles one device's window: toggle it on the other selected devices too. Bitwig's own code then toggles the clicked device, once.
     */
    @Hook(target = THR.class, method = "IwV(Ljsd;)V", at = At.ENTRY, id = "fan-out-selected-device-expanded-view-toggle")
    public static void toggleSelectedWindows(@This THR actions, @Arg(0) jsd clicked) {
        SelectedWindows.toggleOthers(actions, clicked);
    }

    /**
     * The device chain toggles a Bitwig device's window through the device's widget, without
     * THR.IwV (which it calls only for other devices, so each toggle fans out once).
     */
    @Hook(target = htp.class, method = "IwV(Ljsd;)V", at = At.ENTRY, id = "fan-out-selected-native-device-window-toggle")
    public static void toggleSelectedNativeWindows(@This htp chain, @Arg(0) jsd clicked) {
        if (clicked instanceof OJv) SelectedWindows.toggleOthers(chain, clicked);
    }
}
