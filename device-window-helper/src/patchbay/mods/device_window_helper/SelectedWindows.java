package patchbay.mods.device_window_helper;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

import bitwig.obf.OJv; // a Bitwig device with its own device window
import bitwig.obf.jsd; // a device, as the device widget knows it
import bitwig.obf.obZ; // the Device Inspector's selection of devices on one track
import com.bitwig.flt.document.core.master.device.xlG; // a device in the document, with its plug-in window
import com.bitwig.flt.widget.core.device.L1F; // a Bitwig device's widget in the device chain
import com.bitwig.flt.widget.core.device.THR; // the device widget's actions
import com.bitwig.flt.widget.core.device.htp; // the device chain's widget actions

/**
 * Toggling the window of one of several devices selected on a track (a plug-in's window or a
 * Bitwig device's own window) toggles it on every selected device. Called from the hooks in
 * {@link DeviceWindowHelper}.
 */
final class SelectedWindows {
    private static final int MAX_SELECTIONS = 24;

    /**
     * The selections of two or more devices, newest first. Held weakly, so a closed project or a
     * deleted track or device isn't kept alive; a selection that drops below two is removed.
     */
    private static final List<Selection> SELECTIONS = new ArrayList<>();

    private SelectedWindows() {
    }

    private record Selection(WeakReference<obZ> model, List<WeakReference<Object>> devices) {
    }

    static void noteSelection(obZ model) {
        try {
            List<?> selected = (List<?>) model.bJ_(); // the selected devices
            synchronized (SELECTIONS) {
                SELECTIONS.removeIf(s -> {
                    obZ m = s.model.get();
                    return m == null || m == model;
                });
                if (selected == null || selected.size() < 2) return;
                List<WeakReference<Object>> devices = new ArrayList<>(selected.size());
                for (Object d : selected) devices.add(new WeakReference<>(d));
                SELECTIONS.add(0, new Selection(new WeakReference<>(model), devices));
                while (SELECTIONS.size() > MAX_SELECTIONS) SELECTIONS.remove(SELECTIONS.size() - 1);
            }
        } catch (Throwable t) {
            DeviceWindowHelper.MOD.log("reading the device selection failed", t);
        }
    }

    static void toggleOthers(THR actions, jsd clicked) {
        if (clicked == null) return;
        List<Object> selected = selectionContaining(clicked);
        if (selected == null) return;
        for (Object device : selected) {
            if (device == clicked) continue;
            try {
                toggle(actions, device);
            } catch (Throwable t) {
                DeviceWindowHelper.MOD.log("toggling a selected device's window failed", t);
            }
        }
    }

    /** Toggles one device's window as a click on it would. */
    private static void toggle(THR actions, Object device) {
        if (device instanceof OJv && device instanceof jsd d && actions instanceof htp chain) {
            L1F widget = chain.hUR(d); // the device's widget in this chain
            if (widget != null) {
                widget.LzO(); // toggle its device window, placed by its widget
                return;
            }
        }
        if (device instanceof xlG other) other.yj(); // toggle its window
    }

    /** The devices of the selection the device is in, or null when it isn't in one of two or more. */
    private static List<Object> selectionContaining(jsd device) {
        synchronized (SELECTIONS) {
            for (Selection s : SELECTIONS) {
                if (s.model.get() == null) continue;
                boolean found = false;
                List<Object> devices = new ArrayList<>(s.devices.size());
                for (WeakReference<Object> ref : s.devices) {
                    Object d = ref.get();
                    if (d == null) continue;
                    if (d == device) found = true;
                    devices.add(d);
                }
                if (found) return devices.size() < 2 ? null : devices;
            }
        }
        return null;
    }
}
