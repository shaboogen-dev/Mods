"""Serves the designer as Editor Server does, at /<32 hex digits>/<mod>/<file>, and its test pages at
/<32 hex digits>/designer-shell/test/, from the source folders (this repository and the BML one beside it). Only then does the shared core's window.js run (Bitwig opening another item
in the same window), which questions.html needs; the other pages here work served either way.

    python serve.py [port, default 8767]

then open the address it prints. Nothing is written, and only this computer can reach it."""
import re
import sys
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import unquote, urlsplit

MOD = Path(__file__).resolve().parents[1]
MODS = MOD.parent
FOLDERS = {
    "designer-shell/test": MOD / "test",
    "designer-shell": MOD / "package/builder",
    "plugin-panels-framework": MODS.parent / "BML/frameworks/plugin-panels-framework/package/builder",
    "editor-server-framework": MODS.parent / "BML/frameworks/editor-server-framework/package/core",
}


class Handler(SimpleHTTPRequestHandler):
    def translate_path(self, path):
        m = re.fullmatch(r"/[0-9a-f]{32}/(.+)", unquote(urlsplit(path).path))
        name = next((n for n in FOLDERS if m and m.group(1).startswith(n + "/")), None)
        folder = FOLDERS.get(name)
        file = (folder / m.group(1)[len(name) + 1:]).resolve() if folder else None
        return str(file if file and file.is_relative_to(folder) and file.is_file() else MOD / "test" / "not-found")

    def end_headers(self):
        self.send_header("Cache-Control", "no-store")
        super().end_headers()

    def log_message(self, *args):
        pass


if __name__ == "__main__":
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 8767
    print(f"http://127.0.0.1:{port}/{'0' * 32}/designer-shell/test/questions.html?builder=../index.html%3Fedit=1", flush=True)
    ThreadingHTTPServer(("127.0.0.1", port), Handler).serve_forever()
