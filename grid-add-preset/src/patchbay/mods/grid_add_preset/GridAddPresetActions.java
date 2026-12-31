package patchbay.mods.grid_add_preset;

import bml.actions.ActionProvider;
import bml.actions.Actions;
import bml.actions.Menu;

/** The rows in a Grid preset's right-click menu in the browser. Menu only: they act on the right-clicked preset. */
public final class GridAddPresetActions implements ActionProvider {
    @Override
    public void declare(Actions actions) {
        actions.action("grid_add_preset_add", "Add to Open Grid")
               .in(Menu.BROWSER_ITEM)
               .menuOnly()
               .visibleWhen(AddPreset::offered)
               .onRun(AddPreset::run);
        // Designer: Grid's editor on the preset: only while Designer: Grid is installed
        actions.action("grid_add_preset_make_device", "Make Device")
               .in(Menu.BROWSER_ITEM)
               .menuOnly()
               .visibleWhen(PresetDesigner::offered)
               .onRun(PresetDesigner::makeDevice);
        actions.action("grid_add_preset_fuse_into_module", "Fuse into Module")
               .in(Menu.BROWSER_ITEM)
               .menuOnly()
               .visibleWhen(PresetDesigner::offered)
               .onRun(PresetDesigner::fuseIntoModule);
    }
}
