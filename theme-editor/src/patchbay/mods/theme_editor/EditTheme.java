package patchbay.mods.theme_editor;

import java.util.Map;

import bml.actions.ActionProvider;
import bml.actions.Actions;
import bml.editor.EditorServer;
import bml.notifications.Notifications;

/** "Edit Theme": opens the theme editor in the browser (Commander, shortcut). */
public final class EditTheme implements ActionProvider {
    @Override
    public void declare(Actions actions) {
        actions.action("theme_editor_edit", "Edit Theme")
                .onRun(context -> open(context.widget()));
    }

    static void open(Object widget) {
        try {
            EditorServer.open(ThemeEditor.MOD_ID, "index.html", Map.of(), widget);
            ThemeEditor.MOD.log("Theme editor opened");
        } catch (Throwable t) {
            ThemeEditor.MOD.log("Edit Theme couldn't open the editor", t);
            Notifications.toast("Edit Theme couldn't open the editor: " + t.getMessage());
        }
    }
}
