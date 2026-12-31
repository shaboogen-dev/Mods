package fixture;

import bml.nitro.PanelItem;
import bml.nitro.widget.Canvas;
import bml.nitro.widget.CustomWidget;
import bml.nitro.widget.DataArray;
import bml.nitro.widget.WidgetItem;

/**
 * Test-only (never shipped), and it may stop Bitwig's audio engine: a double-click writes every value of the module's
 * BIG array (8208 floats in Array Oversize Test) in one {@link DataArray} edit, as the report that an array of 8208 floats
 * stopped the engine. A single click does nothing, so it can't be set off by accident.
 */
public final class OversizeButton extends CustomWidget {
    private int writes;

    /** The kind's factory. */
    public static final class Factory extends WidgetItem {
        @Override
        protected CustomWidget widget(PanelItem.Place place) {
            return new OversizeButton();
        }
    }

    /** Writes every value of the array in one edit: 0.5, then 0.25 on the next write, so each write changes them all. */
    static void write(DataArray big, float v) {
        big.edit(() -> { for (int i = 0; i < big.capacity(); i++) big.set(i, v); });
    }

    @Override
    public Drag press(Pointer p) {
        if (p.clicks() < 2) return TAKEN;
        DataArray big = ctx.array("BIG");
        if (big == null) { ctx.log("oversize test: no BIG array"); return TAKEN; }
        ctx.log("oversize test: writing " + big.capacity() + " values in one edit");
        write(big, writes++ % 2 == 0 ? 0.5f : 0.25f);
        return TAKEN;
    }

    @Override
    public void paint(Canvas g) {
        double w = g.width(), h = g.height();
        DataArray big = ctx.array("BIG");
        g.fillRect(0, 0, w, h, Canvas.rgb(0.45, 0.08, 0.08));
        String text = big == null ? "no BIG array"
                    : "OVERSIZE TEST (may stop audio): double-click writes " + big.capacity() + " values";
        g.text(4, h / 2 + 4, text, Canvas.rgb(1, 1, 1));
    }
}
