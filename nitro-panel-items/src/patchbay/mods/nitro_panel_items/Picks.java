package patchbay.mods.nitro_panel_items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The big view's choice of other instances, as rules: which saved instances are drawn, what a menu click saves, and the
 * menu's labels. Pure: no Bitwig classes (the scanner, {@link Instances}, supplies what is in the project).
 */
final class Picks {
    private Picks() {
    }

    /**
     * The instances to draw, in saved order: those of {@code saved} present in the project ({@code present}, by
     * instance ID), never this device itself ({@code self}), each once. Saved IDs not present stay saved (an instance
     * deleted and brought back by undo, a project opened with a track missing) but draw nothing.
     */
    static <T> List<T> resolve(List<UUID> saved, Map<UUID, T> present, UUID self) {
        List<T> out = new ArrayList<>();
        List<UUID> seen = new ArrayList<>();
        for (UUID id : saved) {
            if (id == null || id.equals(self) || seen.contains(id)) continue;
            seen.add(id);
            T t = present.get(id);
            if (t != null) out.add(t);
        }
        return out;
    }

    /**
     * The saved list after a click on instance {@code id}'s row: unticked if saved, otherwise added at the end. When the
     * list is full ({@link SourceIds#MAX}), saved IDs not in {@code present} make room first, oldest first; with no room
     * left the list is unchanged.
     */
    static List<UUID> toggle(List<UUID> saved, UUID id, Set<UUID> present) {
        List<UUID> out = new ArrayList<>(saved);
        if (out.remove(id)) return out;
        for (int i = 0; out.size() >= SourceIds.MAX && i < out.size(); ) {
            if (!present.contains(out.get(i))) out.remove(i);
            else i++;
        }
        if (out.size() < SourceIds.MAX) out.add(id);
        return out;
    }

    /**
     * The menu's labels, one per instance in order: its track's name ({@code names}, by track {@code tracks}), with its
     * number on that track ("Bass 2") when the track has more than one; "Track" for an unnamed track.
     */
    static List<String> labels(List<Object> tracks, List<String> names) {
        Map<Object, Integer> total = new HashMap<>(), counted = new HashMap<>();
        for (Object t : tracks) total.merge(t, 1, Integer::sum);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < tracks.size(); i++) {
            Object t = tracks.get(i);
            String name = names.get(i) == null || names.get(i).isBlank() ? "Track" : names.get(i).trim();
            int n = counted.merge(t, 1, Integer::sum);
            out.add(total.get(t) > 1 ? name + " " + n : name);
        }
        return out;
    }

    /** The first of each ID, in order: a second instance with an ID already seen is left out (it can't be told apart). */
    static <T> Map<UUID, T> firstOfEach(List<UUID> ids, List<T> items) {
        Map<UUID, T> out = new LinkedHashMap<>();
        for (int i = 0; i < ids.size(); i++) if (ids.get(i) != null) out.putIfAbsent(ids.get(i), items.get(i));
        return out;
    }
}
