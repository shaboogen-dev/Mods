package patchbay.mods.nitro_panel_items;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The piano roll's data as notes, and the edits it makes. Plain Java: no Bitwig code.
 *
 * <p>The array holds 2 x N floats for N steps: index {@code s} is the pitch of step {@code s} (octaves / 10, as Bitwig's
 * Pitches stores pitch), index {@code N + s} its state: 1 a note starts, 0.5 held from the step before, 0 a rest. A held
 * step after a rest, or on the first step, starts a note. A note plays the pitch of its first step; writing a note gives
 * all its steps that pitch. A rest keeps whatever pitch its step had. Steps at or after the step count are never touched.
 */
final class RollModel {
    static final double SEMITONE = 0.1 / 12;

    /** A note: first step, length in steps, pitch (as stored). */
    record Note(int start, int length, float pitch) {
        int end() { return start + length - 1; } // its last step
        boolean covers(int s) { return s >= start && s <= end(); }
        int semitone() { return RollModel.semitone(pitch); }
    }

    private RollModel() {
    }

    /** The number of steps an array of this length holds. */
    static int capacity(int arrayLength) {
        return arrayLength / 2;
    }

    static int semitone(float pitch) {
        return (int) Math.round(pitch / SEMITONE);
    }

    static float pitchOf(int semitone) {
        return (float) (semitone * SEMITONE);
    }

    static int clampSteps(int count, int capacity) {
        return Math.max(1, Math.min(capacity, count));
    }

    /** The notes in the first {@code count} steps, in order. */
    static List<Note> decode(float[] roll, int count) {
        int n = capacity(roll.length);
        count = clampSteps(count, n);
        List<Note> notes = new ArrayList<>();
        int start = -1;
        for (int s = 0; s < count; s++) {
            float v = roll[n + s];
            if (v < 0.25f) {
                if (start >= 0) notes.add(new Note(start, s - start, roll[start]));
                start = -1;
            } else if (v >= 0.75f || s == 0 || roll[n + s - 1] < 0.25f) {
                if (start >= 0) notes.add(new Note(start, s - start, roll[start]));
                start = s;
            }
        }
        if (start >= 0) notes.add(new Note(start, count - start, roll[start]));
        return notes;
    }

    /** {@code roll} with its first {@code count} steps holding exactly {@code notes} (which must not overlap). */
    static float[] encode(float[] roll, int count, List<Note> notes) {
        int n = capacity(roll.length);
        count = clampSteps(count, n);
        float[] out = Arrays.copyOf(roll, roll.length);
        for (int s = 0; s < count; s++) out[n + s] = 0f;
        for (Note note : notes) {
            for (int j = 0; j < note.length && note.start + j < count; j++) {
                out[note.start + j] = note.pitch;
                out[n + note.start + j] = j == 0 ? 1f : 0.5f;
            }
        }
        return out;
    }

    /** The note playing at step {@code s}, or null. */
    static Note at(List<Note> notes, int s) {
        for (Note n : notes) if (n.covers(s)) return n;
        return null;
    }

    /** Adds a one-step note at {@code s}; nothing when a note is there. */
    static List<Note> add(List<Note> notes, int s, float pitch, int count) {
        if (s < 0 || s >= count || at(notes, s) != null) return notes;
        List<Note> out = new ArrayList<>(notes);
        out.add(new Note(s, 1, pitch));
        sort(out);
        return out;
    }

    static List<Note> remove(List<Note> notes, Note note) {
        List<Note> out = new ArrayList<>(notes);
        out.remove(note);
        return out;
    }

    /**
     * {@code note} ending at step {@code last} (never before its own start, never past the step count).
     * Notes it grows over are removed, or cut to start after it when they reach further.
     */
    static List<Note> stretch(List<Note> notes, Note note, int last, int count) {
        last = Math.max(note.start, Math.min(count - 1, last));
        return place(remove(notes, note), new Note(note.start, last - note.start + 1, note.pitch));
    }

    /**
     * {@code note} moved to start at {@code start} (kept inside the steps, its length cut at the last step) and to
     * {@code pitch}. The notes it lands on are cut or removed, as a stretch does.
     */
    static List<Note> move(List<Note> notes, Note note, int start, float pitch, int count) {
        start = Math.max(0, Math.min(count - 1, start));
        int length = Math.min(note.length, count - start);
        return place(remove(notes, note), new Note(start, length, pitch));
    }

    /** {@code note} at another pitch. */
    static List<Note> repitch(List<Note> notes, Note note, float pitch) {
        List<Note> out = new ArrayList<>();
        for (Note n : notes) out.add(n.equals(note) ? new Note(n.start, n.length, pitch) : n);
        return out;
    }

    /** {@code note} added among {@code others}: one that starts before it is cut at its start, one inside it removed or cut. */
    private static List<Note> place(List<Note> others, Note note) {
        List<Note> out = new ArrayList<>();
        for (Note n : others) {
            if (n.end() < note.start || n.start > note.end()) {
                out.add(n);
            } else if (n.start < note.start) {
                out.add(new Note(n.start, note.start - n.start, n.pitch));
            } else if (n.end() > note.end()) {
                out.add(new Note(note.end() + 1, n.end() - note.end(), n.pitch));
            }
        }
        out.add(note);
        sort(out);
        return out;
    }

    /** What Paste Steps writes: an array of the same layout as it is; a shorter one (Pitches) as one note per step. */
    static float[] paste(float[] roll, float[] pasted) {
        int n = capacity(roll.length);
        float[] out = Arrays.copyOf(roll, roll.length);
        if (pasted.length >= roll.length) {
            System.arraycopy(pasted, 0, out, 0, roll.length);
        } else {
            for (int s = 0; s < n; s++) {
                out[s] = s < pasted.length ? pasted[s] : 0f;
                out[n + s] = 1f;
            }
        }
        return out;
    }

    /** What Clear Steps writes: every step a rest; pitches stay. */
    static float[] clear(float[] roll) {
        int n = capacity(roll.length);
        float[] out = Arrays.copyOf(roll, roll.length);
        for (int s = 0; s < n; s++) out[n + s] = 0f;
        return out;
    }

    private static void sort(List<Note> notes) {
        notes.sort((a, b) -> Integer.compare(a.start, b.start));
    }
}
