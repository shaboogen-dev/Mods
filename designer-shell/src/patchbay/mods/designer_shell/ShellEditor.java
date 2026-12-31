package patchbay.mods.designer_shell;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import bml.actions.ActionContext;
import bml.api.Bml;
import bml.editor.EditorProvider;
import bml.editor.EditorServer;
import bml.editor.Reply;
import bml.editor.Routes;
import bml.pluginpanels.Shells;

/**
 * "Edit Shell" in a plug-in device's right-click menu: opens the designer ({@code builder/}) in the default browser
 * through Framework: Editor Server, with the plug-in's parameter sheet and, when a shell that is on matches the
 * plug-in, the one used for it loaded (both from Framework: Shell, {@link Shells#edit}). Save posts the shell back,
 * and Framework: Shell checks it and saves it in a shell folder ({@link Shells#save}). Routes, under the mod's editor
 * address:
 * <ul>
 * <li>{@code GET api/edit?id=<id>}: {@code {"sheet": <sheet>, "panel": <shell file> | null, "panel_file": <name> | null}};</li>
 * <li>{@code POST api/save} (Bitwig's UI thread), the shell JSON: {@code {"ok": true, "message", "file"}}, or 400
 *     with {@code {"error": <why>}} when it isn't a valid shell.</li>
 * </ul>
 */
public final class ShellEditor implements EditorProvider {
    static final String MOD_ID = "designer-shell";
    static final Bml.Mod MOD = Bml.mod(MOD_ID);
    private static final int KEPT = 16; // the latest edits whose sheets a reloaded designer can still fetch

    private static final Map<String, Shells.Edit> EDITS = new LinkedHashMap<>(16, 0.75f, false) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Shells.Edit> eldest) {
            return size() > KEPT;
        }
    };

    @Override
    public void declare(Routes routes) {
        routes.get("edit", request -> {
            Shells.Edit e;
            synchronized (EDITS) {
                e = EDITS.get(String.valueOf(request.param("id")));
            }
            if (e == null) return Reply.error(404, "This editor link has expired: choose Edit Shell on the plug-in again.");
            return Reply.json("{\"sheet\":" + e.sheet() + ",\"panel\":" + (e.panel() == null ? "null" : e.panel())
                    + ",\"panel_file\":" + (e.panelFile() == null ? "null" : Reply.quote(e.panelFile())) + "}");
        });
        routes.postOnUiThread("save", request -> {
            Shells.Saved saved = Shells.save(request.body(), "Designer: Shell", "Designer: Shell");
            if (!saved.ok()) return Reply.error(400, saved.message());
            Shells.notify(saved.message());
            return Reply.json("{\"ok\":true,\"message\":" + Reply.quote(saved.message()) + ",\"file\":" + Reply.quote(saved.fileName()) + "}");
        });
    }

    static void edit(ActionContext context) {
        Shells.edit(context.device(), "Edit Shell", e -> {
            String id = UUID.randomUUID().toString();
            synchronized (EDITS) {
                EDITS.put(id, e);
            }
            try {
                EditorServer.open(MOD_ID, "index.html", Map.of("edit", id), context.widget());
                MOD.log("Edit Shell: designer opened for " + e.plugin() + (e.panelFile() == null ? "" : " with " + e.panelFile()));
            } catch (Throwable t) {
                MOD.log("Edit Shell couldn't open the designer", t);
                Shells.notify("Edit Shell couldn't open the designer: " + t.getMessage());
            }
        });
    }
}
