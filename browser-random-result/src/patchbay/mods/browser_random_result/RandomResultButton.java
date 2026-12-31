package patchbay.mods.browser_random_result;

import bml.browser.Browser;
import bml.browser.BrowserProvider;

/**
 * The button at the right of every browser search field (the side browser of each window and the
 * pop-up browser): Bitwig's icon button with its dice icon, which selects a random result of that
 * browser.
 */
public final class RandomResultButton implements BrowserProvider {
    static final String LABEL = "Select Random Result";

    @Override
    public void declare(Browser browser) {
        browser.searchAccessory("button",
                field -> field.iconButton("dice_icon", LABEL, () -> RandomPick.pick(field.browser())));
    }
}
