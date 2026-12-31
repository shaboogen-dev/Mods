package patchbay.mods.panel_sides;

import bml.panels.PanelProvider;
import bml.panels.Panels;

/**
 * Streamlined Views' registration with Framework: Panels: Bitwig's three views of the stack
 * (Tracks, Detail Editor, Mixer, with Bitwig's own icons, declared since they are no longer
 * Bitwig's own buttons), the browser side's four panels when Browser Panel Type is "Stacked"
 * ({@link BrowserColumns}), and the layout policy. They have no scale of their own: they and the
 * device panel follow Framework: Interface's panel scales (matched by Bitwig's panel classes).
 */
public final class StreamlinedPanels implements PanelProvider {
    @Override
    public void declare(Panels panels) {
        panels.bitwigView("tracks", "Tracks").icon("tracks_icon").scale(false); // scaled by Framework: Interface's Tracks panel scale
        panels.bitwigView("editor", "Detail Editor").icon("editor_icon").scale(false);
        panels.bitwigView("mixer", "Mixer").icon("mixer_icon").scale(false);
        BrowserColumns.declare(panels); // the browser side's four panels, with Browser Panel Type "Stacked" at startup
        panels.policy(new Streamlined(), true); // builds a view stack: the stack's split and Equalise actions
    }
}
