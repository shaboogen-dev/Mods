package patchbay.mods.grid_add_preset;

import bml.api.At;
import bml.api.Hook;
import bml.api.Return;
import com.bitwig.flt.widget.core.device.WMU; // the base of Bitwig's Grid editor widgets
import com.bitwig.flt.widget.core.device.kUM; // the Grid editor: the widget showing a Grid's modules and cables

/** The mod's hooks: they only note each Grid editor Bitwig makes, so the browser row can find the open one. */
public final class GridAddPreset {
    private GridAddPreset() {
    }

    /** Bitwig's factory for a Grid editor showing a grid. */
    @Hook(target = kUM.class, method = "cfM(LTIq;)Lcom/bitwig/flt/widget/core/device/kUM;", at = At.WRAP_RETURN,
          id = "note-grid-editor")
    public static kUM noteEditor(@Return kUM editor) {
        Editors.note(editor);
        return editor;
    }

    /** A copy of a Grid editor widget, for the case where Bitwig builds one by copying another. */
    @Hook(target = WMU.class, method = "clone", at = At.WRAP_RETURN, id = "note-copied-grid-editor")
    public static Object noteCopiedEditor(@Return Object copy) {
        if (copy instanceof kUM editor) Editors.note(editor);
        return copy;
    }
}
