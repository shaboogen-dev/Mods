package patchbay.mods.designer_shell;

import bml.actions.ActionProvider;
import bml.actions.Actions;
import bml.actions.Menu;
import bml.pluginpanels.Shells;

/**
 * The right-click rows on a plug-in device, registered with Framework: Actions and Menus: Edit Shell (opens the
 * designer, {@link ShellEditor#edit}) and Generate Theme Sheet (Patchbay's Debug Mode only: a developer tool, for
 * regenerating the editor's default theme after a Bitwig update). The action IDs keep the names they had in
 * Framework: Shell. Both are menu rows only ({@code menuOnly}): each acts on the right-clicked device, which a shortcut
 * doesn't have.
 */
public final class ShellActions implements ActionProvider {
    @Override
    public void declare(Actions actions) {
        actions.action("plugin_panels_framework_copy_theme", "Generate Theme Sheet")
               .in(Menu.DEVICE)
               .menuOnly() // it acts on the right-clicked device: a shortcut has none
               .visibleWhen(context -> Shells.themeSheetOffered() && Shells.isPlugin(context.device()))
               .onRun(context -> Shells.themeSheet(context.widget()));
        actions.action("plugin_panels_framework_edit_panel", "Edit Shell")
               .in(Menu.DEVICE)
               .menuOnly()
               .visibleWhen(context -> Shells.isPlugin(context.device()))
               .onRun(ShellEditor::edit);
    }
}
