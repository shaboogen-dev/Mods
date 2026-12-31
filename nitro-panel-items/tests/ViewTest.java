package patchbay.mods.nitro_panel_items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Offline test of the scope item's pure parts for Beat Oscilloscope 0.8: the window choices (Windows), the saved
 * selection of viewed instances (SourceIds), the big view's lanes (Lanes) and the menu's rules (Picks: what is drawn,
 * what a click saves, the labels).
 *
 *   javac -d out src/.../Windows.java src/.../SourceIds.java src/.../Lanes.java src/.../Picks.java tests/ViewTest.java
 *   java -cp out ...ViewTest
 *
 * Prints VIEW_OK, or the failures and exits 1.
 */
public final class ViewTest {
    static int failures;

    public static void main(String[] args) {
        windows();
        sourceIds();
        lanes();
        picks();
        if (failures > 0) {
            System.out.println("VIEW_FAIL " + failures);
            System.exit(1);
        }
        System.out.println("VIEW_OK");
    }

    static void windows() {
        Windows w = Windows.parse("0.25,0.5,1,2,1bar,2bar,4bar");
        expect(w != null && w.size() == 7, "windows: seven parsed");
        double[] in44 = {0.25, 0.5, 1, 2, 4, 8, 16}, in78 = {0.25, 0.5, 1, 2, 3.5, 7, 14};
        for (int i = 0; i < 7; i++) {
            expect(w.beats(i, 4) == in44[i], "windows: 4/4 choice " + i + " = " + w.beats(i, 4));
            expect(w.beats(i, Windows.barBeats(7, 8)) == in78[i], "windows: 7/8 choice " + i + " = " + w.beats(i, 3.5));
        }
        expect(Windows.barBeats(3, 4) == 3 && Windows.barBeats(4, 4) == 4 && Windows.barBeats(6, 8) == 3 && Windows.barBeats(0, 4) == 4,
               "windows: bar lengths 3/4, 4/4, 6/8, and 4 for a nonsense signature");
        expect(w.beats(-3, 4) == 0.25 && w.beats(99, 4) == 16, "windows: out-of-range choices clamp");
        expect(w.step(4, -1) == 5 && w.step(4, 1) == 3 && w.step(6, -1) == 6 && w.step(0, 1) == 0 && w.step(0, -9) == 6,
               "windows: wheel steps (down: longer), clamped");
        expect(Windows.parse("") == null && Windows.parse("1,x") == null && Windows.parse("0") == null && Windows.parse("1,-2bar") == null,
               "windows: empty or malformed lists refused");
        System.out.println("  ok   windows: 1/16 .. 4 bars in 4/4 and 7/8, wheel steps clamped, malformed lists refused");
    }

    static void sourceIds() {
        Random r = new Random(7);
        int trips = 0;
        for (int n = 0; n <= SourceIds.MAX; n++) {
            for (int rep = 0; rep < 200; rep++) {
                List<UUID> ids = new ArrayList<>();
                for (int i = 0; i < n; i++) ids.add(new UUID(r.nextLong(), r.nextLong()));
                ids.add(0, new UUID(-1L, -1L)); // all bits set
                if (ids.size() > SourceIds.MAX) ids.remove(ids.size() - 1);
                float[] a = SourceIds.encode(ids);
                boolean whole = a.length == SourceIds.SIZE;
                for (float f : a) whole &= f == Math.rint(f) && f >= 0 && f < (1 << 24);
                expect(whole, "ids: 48 floats of 24-bit whole numbers");
                expect(SourceIds.decode(a).equals(ids), "ids: round trip of " + ids.size());
                trips++;
            }
        }
        UUID a = UUID.fromString("6d41232d-e266-40cf-ab2e-56ee4b330783"), b = UUID.randomUUID();
        expect(SourceIds.decode(SourceIds.encode(List.of(a, b, a))).equals(List.of(a, b)), "ids: duplicates dropped");
        List<UUID> nine = new ArrayList<>();
        for (int i = 0; i < 9; i++) nine.add(UUID.randomUUID());
        expect(SourceIds.decode(SourceIds.encode(nine)).equals(nine.subList(0, 8)), "ids: at most eight kept, the first eight");
        expect(SourceIds.decode(new float[SourceIds.SIZE]).isEmpty() && SourceIds.decode(null).isEmpty() && SourceIds.decode(new float[5]).isEmpty(),
               "ids: an empty, missing or short array is no selection");
        float[] bad = SourceIds.encode(List.of(a, b));
        bad[1] = 0.5f;
        expect(SourceIds.decode(bad).equals(List.of(b)), "ids: a malformed slot is skipped, the rest kept");
        bad[1] = 1 << 24;
        expect(SourceIds.decode(bad).equals(List.of(b)), "ids: a value past 24 bits is malformed");
        float[] top = new float[SourceIds.SIZE];
        top[0] = 1 << 20; // a bit past 128
        expect(SourceIds.decode(top).isEmpty(), "ids: a slot past 128 bits is malformed");
        expect(SourceIds.encode(List.of(new UUID(0, 0))).length == 48 && SourceIds.decode(SourceIds.encode(List.of(new UUID(0, 0)))).isEmpty(),
               "ids: the nil UUID is never stored");
        System.out.println("  ok   ids: " + trips + " round trips (0 to 8 instances), duplicates, the ninth, malformed slots and the nil UUID");
    }

    static void lanes() {
        double[][] one = Lanes.bands(1, 10, 300, false), over = Lanes.bands(3, 10, 300, true);
        expect(one.length == 1 && one[0][0] == 10 && one[0][1] == 300, "lanes: one instance takes the plot");
        boolean whole = over.length == 3;
        for (double[] b : over) whole &= b[0] == 10 && b[1] == 300;
        expect(whole, "lanes: overlay, every instance over the whole plot");
        for (int n = 2; n <= 9; n++) {
            double[][] l = Lanes.bands(n, 10, 300, false);
            boolean ok = l.length == n && l[0][0] == 10 && Math.abs(l[n - 1][0] + l[n - 1][1] - 310) < 1e-9;
            for (int i = 1; i < n; i++) ok &= Math.abs(l[i][0] - (l[i - 1][0] + l[i - 1][1] + Lanes.GAP)) < 1e-9 && Math.abs(l[i][1] - l[0][1]) < 1e-9;
            expect(ok, "lanes: " + n + " equal bands, " + Lanes.GAP + " px apart, filling the plot");
        }
        double[][] tiny = Lanes.bands(8, 0, 10, false);
        boolean min = true;
        for (double[] b : tiny) min &= b[1] >= 1;
        expect(min, "lanes: no band under a pixel");
        expect(Lanes.bands(0, 0, 100, false).length == 0, "lanes: no instances, no bands");
        System.out.println("  ok   lanes: one instance, overlay, 2 to 9 lanes, tiny plots");
    }

    static void picks() {
        UUID self = new UUID(1, 1), a = new UUID(2, 2), b = new UUID(3, 3), c = new UUID(4, 4), gone = new UUID(5, 5);
        Map<UUID, String> present = new LinkedHashMap<>();
        present.put(a, "A");
        present.put(b, "B");
        present.put(c, "C");
        present.put(self, "SELF");
        // Drawn: saved order, present only, never itself, each once.
        expect(Picks.resolve(List.of(c, a), present, self).equals(List.of("C", "A")), "picks: drawn in saved order");
        expect(Picks.resolve(List.of(a, gone, b), present, self).equals(List.of("A", "B")), "picks: a deleted instance draws nothing, no crash");
        expect(Picks.resolve(List.of(self, a), present, self).equals(List.of("A")), "picks: never itself");
        expect(Picks.resolve(List.of(a, a, b), present, self).equals(List.of("A", "B")), "picks: no instance twice");
        expect(Picks.resolve(List.of(), present, self).isEmpty(), "picks: nothing saved, nothing extra drawn");
        // Saved through the array and back (the selection round trip as the item does it).
        expect(SourceIds.decode(SourceIds.encode(Picks.toggle(List.of(a), b, present.keySet()))).equals(List.of(a, b)),
               "picks: a click saves through the array and reads back");
        // A click: untick if saved, otherwise add at the end.
        expect(Picks.toggle(List.of(a, b), a, present.keySet()).equals(List.of(b)), "picks: a ticked row unticks");
        expect(Picks.toggle(List.of(a), b, present.keySet()).equals(List.of(a, b)), "picks: an unticked row ticks, at the end");
        expect(Picks.toggle(List.of(gone, a), b, present.keySet()).equals(List.of(gone, a, b)),
               "picks: an absent saved instance stays saved while there is room (undo brings it back)");
        List<UUID> full = new ArrayList<>();
        for (int i = 0; i < SourceIds.MAX; i++) full.add(new UUID(100, i));
        Set<UUID> fullPresent = new java.util.HashSet<>(full);
        UUID ninth = new UUID(200, 0);
        expect(Picks.toggle(full, ninth, fullPresent).equals(full), "picks: a ninth instance when eight present are ticked: unchanged");
        List<UUID> stale = new ArrayList<>(full);
        fullPresent.remove(full.get(2));
        List<UUID> after = Picks.toggle(stale, ninth, fullPresent);
        expect(after.size() == SourceIds.MAX && !after.contains(full.get(2)) && after.get(SourceIds.MAX - 1).equals(ninth),
               "picks: a full list makes room by dropping an absent instance");
        // Labels: the track's name, numbered when the track has more than one.
        Object t1 = new Object(), t2 = new Object();
        expect(Picks.labels(List.of(t1, t2, t1), java.util.Arrays.asList("Bass", "Drums", "Bass")).equals(List.of("Bass 1", "Drums", "Bass 2")),
               "picks: labels numbered on a track with two");
        expect(Picks.labels(List.of(t1, t2), java.util.Arrays.asList("Bass", "Bass")).equals(List.of("Bass", "Bass")),
               "picks: two tracks of the same name: each its name");
        expect(Picks.labels(List.of(t1), java.util.Arrays.asList((String) null)).equals(List.of("Track")), "picks: an unnamed track");
        // Duplicate instance IDs (a duplicate that kept its ID): the first is listed, the second left out.
        Map<UUID, String> firsts = Picks.firstOfEach(List.of(a, b, a), List.of("first", "B", "copy"));
        expect(firsts.size() == 2 && firsts.get(a).equals("first"), "picks: a second instance with the same ID is left out");
        System.out.println("  ok   picks: drawn in saved order, deleted and duplicate instances, clicks, the full list, labels");
    }

    static void expect(boolean ok, String what) {
        if (ok) return;
        failures++;
        System.out.println("  FAIL " + what);
    }
}
