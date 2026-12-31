#!/usr/bin/env python3
"""Serves Designer: Shell from source, for trying a change without building the mod:

  python tools/serve.py [port]    then open http://127.0.0.1:8766/mods/designer-shell/builder/index.html

The three mods' package folders appear side by side under /mods/, as in an install (the designer needs Framework:
Editor Server's shared editor core and Framework: Shell's Shell-control kit). This computer only; no Bitwig, so no Edit Shell and no Save.
"""
import http.server, sys
from pathlib import Path

WORKSPACE = Path(__file__).resolve().parents[3]
MODS = {
    "designer-shell": WORKSPACE / "Mods/designer-shell/package",
    "plugin-panels-framework": WORKSPACE / "BML/frameworks/plugin-panels-framework/package",
    "editor-server-framework": WORKSPACE / "BML/frameworks/editor-server-framework/package",
}


class Handler(http.server.SimpleHTTPRequestHandler):
    def send_head(self):
        parts = self.path.split("?")[0].strip("/").split("/")
        if len(parts) < 2 or parts[0] != "mods" or parts[1] not in MODS:
            self.send_error(404)
            return None
        self.directory = str(MODS[parts[1]])
        self.path = "/" + "/".join(parts[2:])
        return super().send_head()  # keeps the path inside self.directory

    def end_headers(self):
        self.send_header("Cache-Control", "no-store")
        super().end_headers()


if __name__ == "__main__":
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 8766
    print(f"http://127.0.0.1:{port}/mods/designer-shell/builder/index.html")
    http.server.ThreadingHTTPServer(("127.0.0.1", port), Handler).serve_forever()
