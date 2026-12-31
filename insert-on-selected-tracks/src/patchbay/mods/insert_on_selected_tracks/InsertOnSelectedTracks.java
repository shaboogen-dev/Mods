package patchbay.mods.insert_on_selected_tracks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import bitwig.obf.FAu; // a device chain
import bitwig.obf.IkS; // files to insert: what a drag from the browser carries
import bitwig.obf.OFG; // a plug-in file's type (VST2, VST3, CLAP)
import bitwig.obf.SbG; // a file's type
import bitwig.obf.XuI; // the modifier keys of a drop
import bitwig.obf.aYz; // the Device Panel's view
import bitwig.obf.dIN; // a drop location: one data source over one drop target
import bitwig.obf.huU; // a plug-in preset file's type
import bitwig.obf.iCC; // the track selection (with its current track)
import bitwig.obf.j2e; // an insert, ready to run
import bitwig.obf.pI;  // a Bitwig device file's type
import bitwig.obf.pT;  // a Bitwig preset file's type
import bitwig.obf.qIC; // a drop's data source
import bml.api.At;
import bml.api.Bml;
import bml.api.Hook;
import com.bitwig.base.async.oRV; // a result listener
import com.bitwig.base.io.z2y; // a file path
import com.bitwig.flt.document.core.iface.RYd; // a track (also an effect track, the master)
import com.bitwig.flt.document.core.iface.clipboard.device.DeviceChainInsertionPoint; // a place in a chain
import com.bitwig.flt.document.core.iface.clipboard.device.DeviceInsertionPoint; // a place for devices
import com.bitwig.flt.document.core.iface.clipboard.device.IntelligentDeviceInsertionPoint; // a chain, no position
import com.bitwig.flt.document.core.iface.pHd; // a project
import com.bitwig.flt.document.core.master.device.ISf; // a device chain in the project

/**
 * Device: Insert on All Selected Tracks.
 *
 * A device, preset or plug-in dropped from the browser on one of several selected tracks (a Mixer strip, its
 * device section, an Arranger track header, the Device Panel) goes on every selected track. Bitwig's own
 * double-click or Enter on a browser result does the same. Each other track gets what a drop on its header
 * would give it, with Bitwig's own rules for where a device goes. The whole batch is one Undo step, and the
 * track selection is put back afterwards.
 */
public final class InsertOnSelectedTracks {
    static final Bml.Mod MOD = Bml.mod("insert-on-selected-tracks");

    private InsertOnSelectedTracks() {
    }

    // ---------- Hook 1: a drop ----------

    /** Every drop in Bitwig runs its insert here. Fans out a browser drop on one of several selected tracks. */
    @Hook(target = dIN.class, method = "cfM(LdJB;)Lcom/bitwig/windowing_system/Wkj;", at = At.REPLACE_CALL,
          id = "fan-out-drop", callOwner = j2e.class, call = "MRY(Lcom/bitwig/base/async/oRV;)V", occurrence = 1)
    public static void runDrop(j2e request, oRV listener) {
        // Everything before Bitwig's own insert may fail: then Bitwig's drop runs unchanged, once.
        Batch batch = null;
        Batch.Report own = null;
        z2y[] files = null;
        Map<?, ?> details = null;
        XuI keys = null;
        Object place = null;
        boolean plain;
        try {
            Plan plan = planDrop(request);
            plain = plan == null;
            if (!plain) {
                IkS dropped = browserFiles(request.UNj()); // read before the insert runs
                files = dropped.fJR(); // the dropped files
                details = dropped.iHb(); // what the drag carried with them (the browser's session)
                keys = request.TMF(); // the drop's modifier keys
                place = request.hUR(); // where it was dropped: a track, or a place in a chain
                batch = new Batch(plan);
                batch.begin();
                own = batch.track("drop track", listener);
            }
        } catch (Throwable t) {
            MOD.log("Drop not fanned out: setting it up failed; Bitwig's own drop runs", t);
            if (batch != null) batch.cancel(); // closes the Undo step it may have begun
            plain = true;
        }
        if (plain) {
            request.MRY(listener); // Bitwig's own drop, unchanged
            return;
        }
        final Batch.Report mine = own;
        try {
            runOwn(mine, () -> request.MRY(mine)); // the drop track first, as Bitwig would; exactly once
            for (RYd track : batch.plan().others) {
                try {
                    insertDrop(batch, track, files, details, keys, place);
                } catch (Throwable t) {
                    MOD.log("Track skipped: " + name(track), t);
                }
            }
        } finally {
            batch.allStarted();
        }
    }

    /**
     * Runs Bitwig's own insert, which has been tried once whatever happens. If it throws, the error is
     * logged rather than taking Bitwig down from the GUI thread, and the batch stops waiting for it.
     */
    private static void runOwn(Batch.Report own, Runnable insert) {
        try {
            insert.run();
        } catch (Throwable t) {
            MOD.log("Bitwig's own insert threw", t);
            own.abandon();
        }
    }

    /** What a drop of fresh copies of the files on the track's header does. */
    private static void insertDrop(Batch batch, RYd track, z2y[] files, Map<?, ?> details, XuI keys,
                                   Object place) {
        FAu chain = usableChain(track);
        if (chain == null) return;
        // A data source keeps what it loaded, so every track needs its own; reusing one would move the device.
        IkS data = new IkS(new ArrayList<>(Arrays.asList(files)), details);
        DeviceInsertionPoint point = place instanceof DeviceChainInsertionPoint at
                ? samePlace(at, chain) // the same position in this track's chain
                : new IntelligentDeviceInsertionPoint(chain); // no position: Bitwig picks the place
        j2e insert = point.cfM(data, keys); // null if this track refuses it
        if (insert == null) {
            MOD.log("Track refused the drop: " + name(track));
            return;
        }
        Batch.Report report = batch.track(name(track), null);
        try {
            insert.MRY(report);
        } catch (Throwable t) {
            report.abandon();
            throw t;
        }
    }

    /**
     * The drop's position, in another track's main chain: the same index, or the end of the chain if it has
     * fewer devices. A drop onto a device (the index names an existing device, and a side of it) stays onto
     * the device at that index when there is one; otherwise it goes at the end.
     */
    private static DeviceChainInsertionPoint samePlace(DeviceChainInsertionPoint at, FAu chain) {
        int count = chain.rGR(); // rGR(): how many devices the chain holds
        int index = at.fJR(); // fJR(): the index, at most the dropped-on chain's length
        MOD.log("Position: index " + index + (at.FzB() ? " (onto a device)" : "") + ", this chain holds " + count);
        if (at.FzB() && index < count) { // FzB(): onto an existing device
            return new DeviceChainInsertionPoint(chain, index, true, at.nVd(), null); // nVd(): which side, as dropped
        }
        return new DeviceChainInsertionPoint(chain, Math.min(index, count), false, false, null);
    }

    /**
     * The plan for a drop, or null to leave it to Bitwig: browser files of the allowed kinds, landing on the
     * main chain of a track that is one of two or more selected tracks. A drop between tracks (a new track),
     * into a nested chain or of existing devices is left alone.
     */
    private static Plan planDrop(j2e request) {
        if (Batch.running()) {
            MOD.log("Drop not fanned out: it is one of the mod's own inserts");
            return null; // the mod's own inserts never fan out again
        }
        qIC source = request.UNj();
        IkS dropped = browserFiles(source);
        if (dropped == null) {
            MOD.log("Drop not fanned out: not files from the browser (" + className(source) + ")");
            return null; // existing devices, clips, ...
        }
        List<z2y> files = Arrays.asList(dropped.fJR());
        if (!allowed(files)) {
            MOD.log("Drop not fanned out: file types not devices, presets or plug-ins " + types(files));
            return null;
        }
        Object place = request.hUR();
        FAu chain;
        if (place instanceof IntelligentDeviceInsertionPoint point) chain = point.TtY(); // onto a track
        else if (place instanceof DeviceChainInsertionPoint point) chain = point.TtY(); // a place in a chain
        else {
            MOD.log("Drop not fanned out: not a device chain place (" + className(place) + ")");
            return null;
        }
        return Plan.of(chain, chain == null ? null : chain.apV(), "drop"); // apV(): the chain's project
    }

    /**
     * The browser's file list behind a drop's data source. While the pointer hovers, Bitwig converts the
     * dragged files (loading the device), and the drop then carries the converted source, which leads back
     * to the files through Hnt() (what it was converted from).
     */
    private static IkS browserFiles(qIC source) {
        for (int depth = 0; source != null && depth < 16; depth++) {
            if (source instanceof IkS files) return files;
            source = source.Hnt(); // Hnt(): the source this one was converted from, or null
        }
        return null;
    }

    // ---------- Hook 2: double-click or Enter on a browser result ----------

    /** Bitwig's own activation of a browser result loads it into the chain the Device Panel shows. */
    @Hook(target = aYz.class, method = "cfM(Lcom/bitwig/base/io/z2y;Z)V", at = At.REPLACE_CALL,
          id = "fan-out-activate", callOwner = FAu.class, call = "cfM(Ljava/lang/String;ZLcom/bitwig/base/async/oRV;)V",
          occurrence = 1)
    public static void runActivate(FAu chain, String path, boolean flag, oRV listener) {
        // Everything before Bitwig's own load may fail: then Bitwig's activation runs unchanged, once.
        Batch batch = null;
        Batch.Report own = null;
        boolean plain;
        try {
            Plan plan = planActivate(chain, path);
            plain = plan == null;
            if (!plain) {
                batch = new Batch(plan);
                batch.begin();
                own = batch.track("shown track", listener);
            }
        } catch (Throwable t) {
            MOD.log("Activation not fanned out: setting it up failed; Bitwig's own activation runs", t);
            if (batch != null) batch.cancel(); // closes the Undo step it may have begun
            plain = true;
        }
        if (plain) {
            chain.cfM(path, flag, listener); // Bitwig's own activation, unchanged
            return;
        }
        final Batch.Report mine = own;
        try {
            runOwn(mine, () -> chain.cfM(path, flag, mine)); // exactly once
            for (RYd track : batch.plan().others) {
                Batch.Report report = null;
                try {
                    FAu other = usableChain(track);
                    if (other == null) continue;
                    report = batch.track(name(track), null);
                    other.cfM(path, flag, report); // the same load, there
                } catch (Throwable t) {
                    if (report != null) report.abandon();
                    MOD.log("Track skipped: " + name(track), t);
                }
            }
        } finally {
            batch.allStarted();
        }
    }

    private static Plan planActivate(FAu chain, String path) {
        if (Batch.running()) {
            MOD.log("Activation not fanned out: it is one of the mod's own inserts");
            return null;
        }
        if (chain == null || path == null) {
            MOD.log("Activation not fanned out: no chain or no path");
            return null;
        }
        List<z2y> files = List.of(z2y.MRY(path));
        if (!allowed(files)) {
            MOD.log("Activation not fanned out: file type not a device, preset or plug-in " + types(files));
            return null;
        }
        return Plan.of(chain, chain.apV(), "activate"); // apV(): the chain's project
    }

    // ---------- Shared ----------

    /** Only devices, presets and plug-ins. Samples, multi-samples, modulators, clips and the rest are left alone. */
    private static boolean allowed(List<z2y> files) {
        if (files.isEmpty()) return false;
        for (z2y file : files) {
            SbG type = file == null ? null : file.MRY(); // MRY(): its type
            if (!(type instanceof pI || type instanceof pT || type instanceof OFG || type instanceof huU)) return false;
        }
        return true;
    }

    /** The track's device chain, or null if it has none or it is frozen. */
    private static FAu usableChain(RYd track) {
        FAu chain = track.Ucl(); // Ucl(): its main device chain
        if (chain == null) return null;
        if (chain instanceof ISf projectChain && projectChain.qZj()) { // qZj(): frozen
            MOD.log("Track skipped, frozen: " + name(track));
            return null;
        }
        return chain;
    }

    /** The files' type classes, for the log. */
    private static String types(List<z2y> files) {
        List<String> names = new ArrayList<>();
        for (z2y file : files) names.add(file == null ? "null" : className(file.MRY()));
        return names.toString();
    }

    static String className(Object o) {
        return o == null ? "null" : o.getClass().getName();
    }

    static String name(RYd track) {
        try {
            return String.valueOf(track);
        } catch (Throwable t) {
            return "a track";
        }
    }

    /** The tracks of one fan-out, read before anything changes. */
    static final class Plan {
        final iCC selection;
        final List<Object> chosen; // the selection as it was
        final RYd target; // the track the drop or activation is for
        final List<RYd> others; // the other selected tracks, in selection order

        private Plan(iCC selection, List<Object> chosen, RYd target, List<RYd> others) {
            this.selection = selection;
            this.chosen = chosen;
            this.target = target;
            this.others = others;
        }

        /** Null unless the chain is the main chain of one of two or more selected tracks. */
        static Plan of(FAu chain, pHd project, String what) {
            if (chain == null || project == null) {
                MOD.log("Not fanned out (" + what + "): no chain or no project");
                return null;
            }
            iCC selection = project.wIw().E3(); // wIw(): the display settings; E3(): the track selection
            if (selection == null) {
                MOD.log("Not fanned out (" + what + "): no track selection");
                return null;
            }
            List<Object> chosen = new ArrayList<>(selection.FzB()); // FzB(): the selected tracks
            if (chosen.size() < 2) {
                MOD.log("Not fanned out (" + what + "): " + chosen.size() + " track(s) selected");
                return null;
            }
            RYd target = null;
            List<RYd> others = new ArrayList<>();
            for (Object item : chosen) {
                if (!(item instanceof RYd track)) continue;
                if (track.Ucl() == chain) target = track;
                else others.add(track);
            }
            if (target == null) { // not on a selected track, or a nested chain
                MOD.log("Not fanned out (" + what + "): the chain isn't the main chain of a selected track ("
                        + chosen.size() + " selected: " + classNames(chosen) + ")");
                return null;
            }
            if (others.isEmpty()) {
                MOD.log("Not fanned out (" + what + "): no other selected track (" + classNames(chosen) + ")");
                return null;
            }
            MOD.log("Fan-out (" + what + "): " + chosen.size() + " selected tracks");
            return new Plan(selection, chosen, target, others);
        }

        private static String classNames(List<Object> items) {
            List<String> names = new ArrayList<>();
            for (Object item : items) names.add(className(item));
            return names.toString();
        }
    }
}
