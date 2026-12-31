package patchbay.mods.nitro_panel_items;

import java.util.List;

import patchbay.mods.nitro_panel_items.RollModel.Note;

/**
 * One mouse gesture in the piano roll, from press to release, as one edit of the array: Bitwig's own begin, set and
 * end around it, so it is one undo step. Plain Java over {@link Target}, so it runs the same on Bitwig's array and in
 * a test.
 *
 * <ul>
 *   <li>Press on an empty cell: a note there, one step long; dragging right stretches it.</li>
 *   <li>Press on the right end of a note: dragging stretches or shortens it. Notes it grows over are removed, or cut
 *       to start after it.</li>
 *   <li>Press on a note and drag: it moves, in time and pitch.</li>
 *   <li>Press on a note and release without dragging: the note is deleted.</li>
 * </ul>
 * Every step of the gesture is computed from the notes as they were at the press, so dragging back undoes what
 * dragging forward did.
 */
final class RollGesture {
    /** The array being edited. */
    interface Target {
        float[] read();
        int steps();
        void begin();
        void write(float[] values); // only what differs is set
        void end();
    }

    private enum Mode { STRETCH, BODY }

    private final Target target;
    private final float[] before;
    private final int count;
    private final List<Note> notes;      // as at the press
    private final Note note;             // the note the gesture works on, as at the press (after adding it)
    private final int pressStep, pressSemitone;
    private final Mode mode;
    private boolean changed;             // the gesture has moved to another step or row
    private int lastStep, lastSemitone;

    RollGesture(Target target, int step, int semitone, boolean nearEnd) {
        this.target = target;
        target.begin();
        before = target.read().clone();
        count = RollModel.clampSteps(target.steps(), RollModel.capacity(before.length));
        List<Note> start = RollModel.decode(before, count);
        Note hit = RollModel.at(start, step);
        Mode m;
        if (hit == null) {
            start = RollModel.add(start, step, RollModel.pitchOf(semitone), count);
            hit = RollModel.at(start, step);
            m = Mode.STRETCH;
            changed = true; // a new note stays, even without dragging
            write(start);
        } else {
            m = nearEnd ? Mode.STRETCH : Mode.BODY;
        }
        mode = m;
        notes = start;
        note = hit;
        pressStep = step;
        pressSemitone = semitone;
        lastStep = step;
        lastSemitone = semitone;
    }

    void move(int step, int semitone) {
        if (note == null || (step == lastStep && semitone == lastSemitone)) return;
        lastStep = step;
        lastSemitone = semitone;
        changed = true;
        switch (mode) {
            case STRETCH -> write(RollModel.stretch(notes, note, step, count));
            case BODY -> write(RollModel.move(notes, note, note.start() + step - pressStep,
                                              RollModel.pitchOf(note.semitone() + semitone - pressSemitone), count));
        }
    }

    void release() {
        try {
            if (note != null && !changed) write(RollModel.remove(notes, note)); // a click on a note deletes it
        } finally {
            target.end();
        }
    }

    private void write(List<Note> result) {
        target.write(RollModel.encode(before, count, result));
    }
}
