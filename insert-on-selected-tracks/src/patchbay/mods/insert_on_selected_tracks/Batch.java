package patchbay.mods.insert_on_selected_tracks;

import static patchbay.mods.insert_on_selected_tracks.InsertOnSelectedTracks.MOD;

import java.util.ArrayList;
import java.util.List;
import java.util.Timer;
import java.util.TimerTask;

import bitwig.obf.dpN; // the application (its UI event loop)
import com.bitwig.base.async.lBQ; // a result listener told "done" through taskCompleted()
import com.bitwig.base.async.oRV; // a result listener
import com.bitwig.flt.document.core.master.IOJ; // an undoable change with no locks
import com.bitwig.ramona.core.oDc; // an object in the project

/**
 * One fan-out. A file insert finishes later than the drop (Bitwig loads the file first), so the whole batch
 * sits inside one long-running Undo change: begun before the first insert, finished when every insert has
 * reported, or after a time limit so a load that never answers can't leave the step open. Bitwig's own
 * changes made while it is open join it, so one Undo removes every inserted device. Then the track
 * selection, which Bitwig narrows to one track when it selects an inserted device, is put back.
 */
final class Batch {
    private static final String UNDO_LABEL = "Insert on Selected Tracks";
    private static final long TIME_LIMIT_MS = 15_000;
    private static final long SECOND_RESTORE_MS = 400;
    private static final Timer TIMER = new Timer("insert-on-selected-tracks", true);
    private static boolean starting; // the batch's own inserts are being started (UI thread)

    private final InsertOnSelectedTracks.Plan plan;
    private final IOJ change = new IOJ();
    private boolean open; // the Undo change was begun
    private int waiting; // inserts that haven't reported
    private boolean allStarted;
    private boolean finished;
    private TimerTask limit;

    Batch(InsertOnSelectedTracks.Plan plan) {
        this.plan = plan;
    }

    /** True while a batch is starting its inserts: those must not fan out again. */
    static boolean running() {
        return starting;
    }

    /** Begins the long-running Undo change. If Bitwig refuses it, the inserts still run, each its own step. */
    void begin() {
        starting = true;
        try {
            Object project = plan.target.Ucl().apV(); // the project owns the change
            oDc owner = project instanceof oDc o ? o : (plan.target instanceof oDc t ? t : null);
            open = owner != null && change.cfM(owner, UNDO_LABEL, null, true); // true: long-running
            if (!open) MOD.log("Undo step not begun: each track's insert is its own step");
        } catch (Throwable t) {
            open = false;
            MOD.log("Undo step not begun: each track's insert is its own step", t);
        }
    }

    /** A listener for one insert: counts it until it reports, then passes the result on. */
    Report track(String what, oRV forward) {
        synchronized (this) {
            waiting++;
        }
        return new Report(what, forward);
    }

    InsertOnSelectedTracks.Plan plan() {
        return plan;
    }

    /** Setting up failed before any insert ran: close the Undo step if it was begun, change nothing else. */
    void cancel() {
        starting = false;
        finished = true;
        if (!open) return;
        try {
            change.MRY(); // finish
        } catch (Throwable t) {
            MOD.log("Finishing the Undo step failed", t);
        }
    }

    /** Every insert has been started; the change finishes when the last one reports. Never throws. */
    void allStarted() {
        starting = false;
        try {
            synchronized (this) {
                allStarted = true;
            }
            limit = new TimerTask() {
                @Override public void run() {
                    onUi(() -> finish(true));
                }
            };
            TIMER.schedule(limit, TIME_LIMIT_MS);
            maybeFinish();
        } catch (Throwable t) {
            MOD.log("Finishing the batch failed", t);
            finish(false);
        }
    }

    private void reported() {
        synchronized (this) {
            waiting--;
        }
        maybeFinish();
    }

    private void maybeFinish() {
        synchronized (this) {
            if (!allStarted || waiting > 0) return;
        }
        onUi(() -> finish(false)); // after the current event: Bitwig selects the inserted device after it reports
    }

    private void finish(boolean timedOut) {
        if (finished) return;
        finished = true;
        if (limit != null) limit.cancel();
        if (timedOut) MOD.log("Time limit reached with " + waiting + " insert(s) unanswered; closing the Undo step");
        if (open) {
            try {
                change.MRY(); // finish
            } catch (Throwable t) {
                MOD.log("Finishing the Undo step failed", t);
            }
        }
        restoreSelection();
        // Bitwig may narrow the selection once more when the last device's panel settles: check again shortly.
        try {
            TIMER.schedule(new TimerTask() {
                @Override public void run() {
                    onUi(Batch.this::restoreSelection);
                }
            }, SECOND_RESTORE_MS);
        } catch (Throwable t) {
            MOD.log("Second selection check not scheduled", t);
        }
    }

    /** Puts the track selection back as it was, with the drop's track as the current track. */
    private void restoreSelection() {
        try {
            List<Object> now = new ArrayList<>(plan.selection.FzB());
            Object current = plan.selection.Fsx().getValue(); // Fsx(): the current track
            if (sameItems(now, plan.chosen) && current == plan.target) return;
            plan.selection.cfM(plan.chosen); // sets exactly these tracks
            plan.selection.eLY(plan.target); // makes it current, the selection staying
        } catch (Throwable t) {
            MOD.log("Putting the track selection back failed", t);
        }
    }

    private static boolean sameItems(List<Object> a, List<Object> b) {
        if (a.size() != b.size()) return false;
        for (Object each : a) {
            boolean found = false;
            for (Object other : b) if (other == each) { found = true; break; }
            if (!found) return false;
        }
        return true;
    }

    /** Runs the task on the UI thread after the current event. Never throws (it also runs on the timer thread). */
    private static void onUi(Runnable task) {
        try {
            dpN app = dpN.TVZ(); // the application
            if (app != null) app.asyncExec(task);
        } catch (Throwable t) {
            MOD.log("Couldn't reach the UI thread", t);
        }
    }

    /**
     * Counts one insert's result once, and passes it to Bitwig's own listener, if there was one.
     *
     * It is an lBQ (a listener that is told "done" through taskCompleted()): nearly every kind of insert,
     * the converted insert a browser drop runs among them, casts its listener to lBQ. lBQ is an oRV, so
     * the Device Panel's load, which reports through cfM(Object), takes it too.
     */
    final class Report implements lBQ {
        private final String what;
        private final oRV forward;
        private boolean answered;

        Report(String what, oRV forward) {
            this.what = what;
            this.forward = forward;
        }

        @Override public void taskCompleted() {
            try {
                if (forward instanceof lBQ done) done.taskCompleted();
                else if (forward != null) forward.cfM((Object) null);
            } finally {
                answer();
            }
        }

        @Override public void cfM(Object result) {
            try {
                if (forward != null) forward.cfM(result);
            } finally {
                answer();
            }
        }

        @Override public void cfM(Exception problem) {
            try {
                MOD.log("Insert failed: " + what + ": " + problem);
                if (forward != null) forward.cfM(problem);
            } finally {
                answer();
            }
        }

        /** The insert threw instead of starting: stop waiting for it. */
        void abandon() {
            answer();
        }

        private void answer() {
            synchronized (this) {
                if (answered) return; // an insert can report more than once
                answered = true;
            }
            reported();
        }
    }
}
