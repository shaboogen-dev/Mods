package patchbay.mods.notification_history;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * What a past entry's row says. No Bitwig names, so it can be tested without Bitwig. The time goes in
 * the text, not in a part of the row, so a message-row layout can't clash with it.
 */
public final class PastText {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    public static final String SEPARATOR = " · ";

    private PastText() { }

    /** {@code millis} as the hour and minute on this computer's clock, e.g. "14:32". */
    public static String time(long millis, ZoneId zone) {
        return CLOCK.format(Instant.ofEpochMilli(millis).atZone(zone));
    }

    /** A message's text: "14:32 · text", or just the time when it had none. */
    public static String message(String time, String text) {
        String t = text == null ? "" : text.strip();
        return t.isEmpty() ? time : time + SEPARATOR + t;
    }

    /** A task's text: "Finished · 14:32" or "Cancelled · 14:32". */
    public static String task(boolean cancelled, String time) {
        return (cancelled ? "Cancelled" : "Finished") + SEPARATOR + time;
    }

    /** A row's text for an entry that came {@code count} times in a row: "14:32 · text (3 times)". */
    public static String repeated(String text, int count) {
        String t = text == null ? "" : text;
        return count > 1 ? t + " (" + count + " times)" : t;
    }

    /** What makes a message a repeat of another: severity, title and text, not the time. */
    public static String messageKey(String severity, String title, String text) {
        return "message\n" + severity + "\n" + strip(title) + "\n" + strip(text);
    }

    /** What makes a task a repeat of another: its title and how it ended, not the time. */
    public static String taskKey(boolean cancelled, String title) {
        return "task\n" + cancelled + "\n" + strip(title);
    }

    private static String strip(String s) {
        return s == null ? "" : s.strip();
    }
}
