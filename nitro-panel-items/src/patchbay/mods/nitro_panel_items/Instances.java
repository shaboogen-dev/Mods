package patchbay.mods.nitro_panel_items;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import bitwig.obf.iok; // a colour
import com.bitwig.flt.document.core.master.TL; // a channel with a device chain (a track, a group, an effect track, the master)
import com.bitwig.flt.document.core.master.cXR; // a channel: its name and colour
import com.bitwig.flt.document.core.master.g2L; // a project
import com.bitwig.flt.document.core.master.device.AxS; // a device: its type and its contents
import com.bitwig.flt.document.core.master.device.Dgc; // a device's base: its instance ID
import com.bitwig.flt.document.core.master.device.ISf; // a device chain
import com.bitwig.flt.document.core.master.device.SaG; // a device's contents: its components and its slots
import com.bitwig.flt.document.core.master.device.i2s; // a module's contents: its components
import com.bitwig.flt.document.core.master.device.tSz; // a device's slot (a chain list, or a single slot)
import com.bitwig.flt.document.core.master.device.zTz; // a nested chain: a layer's, a pad's
import com.bitwig.ramona.core.oDc; // a document object (its parent: K_())

/**
 * Every instance of a device type in a project, as the big view's menu lists them: the project's channels in order
 * ({@code g2L.spd().E1b()}: tracks, groups, effect tracks, the master), each channel's devices in order
 * ({@code TL.KAS().HL()}), and the devices inside them (their slots' chains: layers, pads, FX slots). A device is an
 * instance when its type's UUID ({@code AxS.AVR().Hnt()}) is the device file's; it is known by its instance ID
 * ({@code Dgc.kFU()}, saved with the project).
 */
final class Instances {
    private static final int DEPTH = 8; // nested chains followed this deep

    /** One instance: its ID, its contents (the source's owner), its channel, and that channel's name and colour. */
    static final class Instance {
        final UUID id;
        final i2s contents;
        final Object channel;
        final String name;
        final iok colour; // may be null

        Instance(UUID id, i2s contents, Object channel, String name, iok colour) {
            this.id = id;
            this.contents = contents;
            this.channel = channel;
            this.name = name;
            this.colour = colour;
        }
    }

    private Instances() {
    }

    /** The instances of device type {@code type} in {@code project}, in the project's order. */
    static List<Instance> scan(g2L project, UUID type) {
        List<Instance> out = new ArrayList<>();
        if (project == null || type == null) return out;
        for (Object o : project.spd().E1b()) {
            if (o instanceof TL channel) chain(channel.KAS(), channel, type, out, 0);
        }
        return out;
    }

    private static void chain(ISf devices, TL channel, UUID type, List<Instance> out, int depth) {
        if (devices == null || depth > DEPTH) return;
        for (Object o : devices.HL()) if (o instanceof AxS d) device(d, channel, type, out, depth);
    }

    private static void device(AxS d, TL channel, UUID type, List<Instance> out, int depth) {
        SaG contents = d.puu();
        if (d.AVR() != null && type.equals(d.AVR().Hnt())) {
            out.add(new Instance(d.kFU(), contents, channel, name(channel), colour(channel)));
        }
        if (contents == null) return;
        for (Object slot : contents.E3()) { // its slots: chain lists (layers, pads) and single slots
            if (!(slot instanceof tSz s)) continue;
            for (Object x : s.MIO()) {
                if (x instanceof zTz nested) chain(nested.KAS(), channel, type, out, depth + 1);
                else if (x instanceof AxS inner) device(inner, channel, type, out, depth + 1);
            }
        }
    }

    /** The instance ID of the device whose contents are {@code contents}: its nearest device ({@code Dgc}) above it. */
    static UUID idOf(i2s contents) {
        for (Object o = contents; o != null; o = o instanceof oDc d ? d.K_() : null) {
            if (o instanceof Dgc device) return device.kFU();
        }
        return null;
    }

    /** The type UUID of the device whose contents are {@code contents}: its nearest device ({@code AxS}) above it. */
    static UUID typeOf(i2s contents) {
        for (Object o = contents; o != null; o = o instanceof oDc d ? d.K_() : null) {
            if (o instanceof AxS device) return device.AVR() != null ? device.AVR().Hnt() : null;
        }
        return null;
    }

    private static String name(cXR channel) {
        try {
            return channel.cb_();
        } catch (Throwable t) {
            return null;
        }
    }

    private static iok colour(cXR channel) {
        try {
            return channel.BDm() != null ? channel.BDm().cfM() : null;
        } catch (Throwable t) {
            return null;
        }
    }
}
