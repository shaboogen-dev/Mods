package patchbay.mods.browser_random_result;

import bitwig.obf.aCp; // a project window
import bitwig.obf.cCk; // a browser (side or pop-up)
import bml.actions.ActionProvider;
import bml.actions.Actions;
import bml.browser.Results;

/**
 * Select Random Result, in Bitwig's Browser category (Settings > Shortcuts and the Commander). Bound
 * on the browsers and on the project window: inside a browser (the side browser or the pop-up), the
 * browser's own binding is found first and the action works on that browser; anywhere else in the
 * window, on the window's side browser when it is on screen.
 */
public final class RandomResultAction implements ActionProvider {
    static final String ACTION_ID = "browser_random_result_select";

    @Override
    public void declare(Actions actions) {
        actions.action(ACTION_ID, RandomResultButton.LABEL)
               .category("browser") // Bitwig's own Browser category
               .bindOn(cCk.class, aCp.class)
               .onRun(context -> RandomPick.pick(Results.browserOf(context.widget())));
    }
}
