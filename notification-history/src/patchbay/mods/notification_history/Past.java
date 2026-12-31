package patchbay.mods.notification_history;

import bml.notifications.Severity;

/**
 * A past entry: what its history row shows. Compared by identity, so two entries with the same words
 * stay two rows unless {@link #merged} makes one of them.
 */
final class Past {
    final Severity severity;
    final String title;
    final String text;
    /** What makes a repeat: kind, severity, title and words, without the time. */
    final String key;
    /** How many times it came in a row (1 for a single entry). */
    final int count;
    /** The text without the count. */
    private final String once;

    Past(Severity severity, String title, String text, String key) {
        this(severity, title, text, key, 1);
    }

    private Past(Severity severity, String title, String once, String key, int count) {
        this.severity = severity == null ? Severity.INFORMATION : severity;
        this.title = title == null ? "" : title;
        this.once = once == null ? "" : once;
        this.key = key == null ? "" : key;
        this.count = count;
        this.text = PastText.repeated(this.once, count);
    }

    /** {@code newest} in {@code top}'s place, counted on, when it repeats it; else null. */
    static Past merged(Past newest, Past top) {
        if (newest == null || top == null || !newest.key.equals(top.key)) return null;
        return new Past(newest.severity, newest.title, newest.once, newest.key, top.count + 1);
    }

    @Override
    public String toString() {
        return title + " / " + text;
    }
}
