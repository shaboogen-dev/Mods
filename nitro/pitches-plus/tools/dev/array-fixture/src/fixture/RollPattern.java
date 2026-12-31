package fixture;

import bml.nitro.PanelItem;
import bml.nitro.widget.Canvas;
import bml.nitro.widget.CustomWidget;
import bml.nitro.widget.DataArray;
import bml.nitro.widget.WidgetItem;

/**
 * Test-only (never shipped): a button that writes a whole note pattern into Pitches+'s ROLL array through
 * {@link DataArray}, as one undo step. Clicks alternate two patterns, A (rising, two-step notes) and B (falling, one-step
 * notes), so undo and redo are easy to see in the piano roll beside it.
 *
 * <p>ROLL holds 2 x N floats for N steps: {@code roll[s]} the pitch of step s (octaves / 10), {@code roll[N + s]} its
 * state (1 a note starts, 0.5 held, 0 rest).
 */
public final class RollPattern extends CustomWidget {
    static final double SEMITONE = 0.1 / 12;
    static final int[] A = { 0, 4, 7, 12 }, B = { 12, 7, 4, 0 };
    private boolean nextIsB;

    /** The kind's factory: one button per place. */
    public static final class Factory extends WidgetItem {
        @Override
        protected CustomWidget widget(PanelItem.Place place) {
            return new RollPattern();
        }
    }

    @Override
    public void attach(bml.nitro.widget.ModuleContext ctx) {
        super.attach(ctx);
        DataArray roll = ctx.array("ROLL");
        if (roll != null) roll.watch();
    }

    /** Writes pattern A or B into the array: every value in one edit (one undo step). */
    static void write(DataArray roll, boolean b) {
        int n = roll.capacity() / 2;
        roll.edit(() -> {
            for (int s = 0; s < n; s++) {
                int[] p = b ? B : A;
                if (b) {
                    roll.set(s, p[s % p.length] * SEMITONE);
                    roll.set(n + s, 1);
                } else {
                    roll.set(s, p[(s / 2) % p.length] * SEMITONE);
                    roll.set(n + s, s % 2 == 0 ? 1 : 0.5);
                }
            }
        });
    }

    @Override
    public Drag press(Pointer p) {
        DataArray roll = ctx.array("ROLL");
        if (roll == null) { ctx.log("test roll pattern: no ROLL array"); return TAKEN; }
        try {
            write(roll, nextIsB);
            nextIsB = !nextIsB;
        } catch (RuntimeException e) {
            ctx.log("test roll pattern: " + e.getMessage());
        }
        return TAKEN;
    }

    @Override
    public void paint(Canvas g) {
        double w = g.width(), h = g.height();
        DataArray roll = ctx.array("ROLL");
        g.fillRect(0, 0, w, h, Canvas.rgb(0.2, 0.2, 0.2));
        String text = roll == null ? "no ROLL array" : "Write pattern " + (nextIsB ? "B" : "A") + " (" + roll.capacity() + " values)";
        g.text(4, h / 2 + 4, text, Canvas.rgb(0.9, 0.9, 0.9));
    }
}
