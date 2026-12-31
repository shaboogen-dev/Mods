package fixture;

import bml.nitro.PanelItem;
import bml.nitro.widget.Canvas;
import bml.nitro.widget.CustomWidget;
import bml.nitro.widget.DataArray;
import bml.nitro.widget.ModuleContext;
import bml.nitro.widget.WidgetItem;

/**
 * Test-only (never shipped): {@link ModuleContext#themeColor} and {@link ModuleContext#browse} on a real module. The left half
 * shows four swatches: red, blue and mint from Bitwig's palette, and a name the palette doesn't have, which shows the
 * fallback (a mid grey). The right half is a button that opens Bitwig's wavetable browser: each selection writes pattern A or
 * B ({@link RollPattern}) into ROLL and lets the program hear it (begin once, set and apply), confirm keeps it as one undo
 * step, cancel puts the roll back.
 */
public final class BrowseColours extends CustomWidget {
    static final String[] NAMES = { "red", "blue", "mint", "no-such-colour" };
    static final int FALLBACK = 0xFF808080;
    private double width = 1;
    private String status = "Browse wavetables";

    /** The kind's factory: one per place. */
    public static final class Factory extends WidgetItem {
        @Override
        protected CustomWidget widget(PanelItem.Place place) {
            return new BrowseColours();
        }
    }

    /** Writes pattern A or B (by the file's name) into the open edit and lets the program hear it; the edit stays open. */
    static void audition(DataArray roll, java.io.File f) {
        boolean b = (f.getName().hashCode() & 1) != 0;
        int n = roll.capacity() / 2;
        for (int s = 0; s < n; s++) {
            int[] p = b ? RollPattern.B : RollPattern.A;
            roll.set(s, p[(b ? s : s / 2) % p.length] * RollPattern.SEMITONE);
            roll.set(n + s, b || s % 2 == 0 ? 1 : 0.5);
        }
        roll.apply();
    }

    @Override
    public Drag press(Pointer p) {
        if (p.x() < width / 2) return TAKEN;
        DataArray roll = ctx.array("ROLL");
        if (roll == null) { status = "no ROLL array"; ctx.repaint(); return TAKEN; }
        boolean opened = ctx.browse("wavetables", new ModuleContext.Browsing() {
            @Override public void preview(java.io.File f) { roll.begin(); audition(roll, f); status = "Hearing " + f.getName(); ctx.repaint(); }
            @Override public void chosen(java.io.File f) { roll.commit(); status = "Kept " + f.getName(); ctx.repaint(); }
            @Override public void cancelled() { roll.cancel(); status = "Cancelled"; ctx.repaint(); }
        });
        if (!opened) { status = "browse refused"; ctx.repaint(); }
        return TAKEN;
    }

    @Override
    public void paint(Canvas g) {
        double w = g.width(), h = g.height(), sw = w / 2 / NAMES.length;
        width = w;
        for (int i = 0; i < NAMES.length; i++) g.fillRect(i * sw + 1, 1, sw - 2, h - 2, ctx.themeColor(NAMES[i], FALLBACK));
        g.fillRect(w / 2, 0, w / 2, h, Canvas.rgb(0.2, 0.2, 0.2));
        g.text(w / 2 + 4, h / 2 + 4, status, Canvas.rgb(0.9, 0.9, 0.9));
    }
}
