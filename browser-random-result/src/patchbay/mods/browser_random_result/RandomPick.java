package patchbay.mods.browser_random_result;

import java.util.concurrent.ThreadLocalRandom;

import bml.browser.Results;

/**
 * Selects a random result in one browser, through Framework: Browser: never the result already
 * selected when there are at least two, nothing with none. Selecting only: Bitwig previews the
 * result as it previews any selected result, and nothing is inserted. The results list then has the
 * keyboard focus, so Enter inserts the pick, the arrow keys move from it, and a shortcut without a
 * modifier works again (it would type into the search field).
 */
final class RandomPick {
    private RandomPick() {
    }

    /** Selects a random result of {@code browser} (a side or pop-up browser); does nothing for null. */
    static void pick(Object browser) {
        if (browser == null) return;
        int count = Results.count(browser);
        if (count <= 0) return;
        int current = Results.selected(browser);
        int index;
        if (count == 1) {
            index = 0;
        } else if (current >= 0 && current < count) {
            index = ThreadLocalRandom.current().nextInt(count - 1); // every result but the selected one
            if (index >= current) index++;
        } else {
            index = ThreadLocalRandom.current().nextInt(count);
        }
        Results.select(browser, index);
        Results.focus(browser);
    }
}
