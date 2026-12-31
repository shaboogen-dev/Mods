#!/usr/bin/env python3
"""Serves the theme editor from source, with a stand-in for its routes, for trying a change without Bitwig:

  python tools/serve.py [port] [themes folder] [original]   (original: as if Bitwig shows Original)
  then open http://127.0.0.1:8767/00000000000000000000000000000000/theme-editor/index.html

The page and Framework: Editor Server's shared core are served at the addresses Editor Server gives them. The routes
work on a themes folder (default: a scratch folder with two sample themes) as the mod's do; "Bitwig" is
imaginary: previews are printed, the colours are the shared core's copy of Bitwig 6.1.4's. This computer only.
"""
import base64, http.server, json, os, re, sys, tempfile
from pathlib import Path

WORKSPACE = Path(__file__).resolve().parents[3]
TOKEN = "0" * 32
SITES = {
    "theme-editor": WORKSPACE / "Mods/theme-editor/package/editor",
    "editor-server-framework": WORKSPACE / "BML/frameworks/editor-server-framework/package/core",
}
FOLDER = Path(sys.argv[2]) if len(sys.argv) > 2 else Path(tempfile.gettempdir()) / "theme-editor-serve"
STATE = {"active": "Sample Dark", "options": "theme"}
if len(sys.argv) > 3:  # start as Bitwig with Original ("original") or that theme chosen
    STATE["active"] = "" if sys.argv[3] == "original" else sys.argv[3]

# Bitwig's own icons, images and fonts, read (never copied) from an install on this computer, if there is one
BITWIG = Path(os.environ.get("BITWIG_RESOURCES", r"C:\Program Files\Bitwig Studio\resources"))
UPLOADS = {}


def overlay_files(root):
    return {p.relative_to(root).as_posix(): p.stat().st_size for part in ("icons", "images") for p in sorted((root / part).rglob("*")) if p.is_file()} if root else {}


def font_files(folder):
    return {p.relative_to(folder).as_posix(): p.stat().st_size for p in sorted(folder.rglob("*")) if p.suffix.lower() in (".ttf", ".otf", ".ttc") and "overlays" not in p.parts} if folder else {}


def asset(t, path):  # the theme's file of that path; the mod checks much more (Assets.java)
    if ".." in path.split("/") or not t["folder"]:
        raise ValueError("not a path in the theme: " + path)
    return Path(t["folder"]) / path


# Bitwig's Contrast settings, as Framework: Themes writes them: a choice writes the rows the theme declares
# (Original: every default); a preview shows its rows over the values from before it, which revert puts back.
CONTRAST_ROWS = [("midtones", "Midtones", 50), ("black_level", "Black level", 50),
                 ("timeline_background", "Timeline Background", 0), ("beat_grid_lines", "Beat Grid Lines", 50)]
CONTRAST_DEFAULTS = {**{k: d for k, _, d in CONTRAST_ROWS}, "beat_grid_colour": "black"}
CONTRAST = {"now": dict(CONTRAST_DEFAULTS), "before": None}


def contrast_parse(text):
    out = {}
    for line in (text or "").splitlines():
        line = line.strip()
        if not line or line[0] in "#!" or "=" not in line:
            continue
        k, v = (s.strip() for s in line.split("=", 1))
        if k not in CONTRAST_DEFAULTS or not v:
            continue
        if k == "beat_grid_colour":
            if v.lower() in ("black", "white"):
                out[k] = v.lower()
        else:
            try:
                out[k] = max(0, min(100, round(float(v))))
            except ValueError:
                pass
    return out


def contrast_show(why):
    print("CONTRAST", why, json.dumps(CONTRAST["now"]), flush=True)


def contrast_choose(name):
    CONTRAST["before"] = None
    if not name:
        CONTRAST["now"] = dict(CONTRAST_DEFAULTS)
    else:
        t = find(name)
        p = Path(t["folder"]) / "contrast.properties" if t and t["folder"] else None
        CONTRAST["now"].update(contrast_parse(read(p)))
    contrast_show("choose " + (name or "Original"))


def contrast_preview(text):
    if CONTRAST["before"] is None:
        CONTRAST["before"] = dict(CONTRAST["now"])
    CONTRAST["now"] = {**CONTRAST["before"], **contrast_parse(text)}
    contrast_show("preview")


def contrast_end_preview():
    if CONTRAST["before"] is not None:
        CONTRAST["now"], CONTRAST["before"] = CONTRAST["before"], None
        contrast_show("revert")


def seed():
    if FOLDER.exists():
        return
    (FOLDER / "Sample Dark").mkdir(parents=True)
    (FOLDER / "Sample Dark" / "Sample Dark.bte").write_text(
        "// Sample Dark, for trying the editor\nGradient: true\nWindow background: #1E1F22\nAccent (default): #4AA3DF\n"
        "On: #4AA3DF   // an old name\nDark Timeline Background: #202124\nNot A Colour: #123456\n", encoding="utf-8")
    (FOLDER / "Sample Dark" / "interface.properties").write_text("# made by hand\nradius.scale = 1.5\nframe.Track\\ Header.radius = 12\n", encoding="utf-8")
    (FOLDER / "Lone.bte").write_text("Window background: #333333\n", encoding="utf-8")
    (FOLDER / "Clean Type").mkdir()
    (FOLDER / "Clean Type" / "fonts.properties").write_text("Regular.size = 1.1\n", encoding="utf-8")


def themes():
    out = []
    for e in sorted(FOLDER.iterdir(), key=lambda p: p.name.lower()):
        if e.is_file() and e.suffix.lower() == ".bte":
            out.append({"name": e.stem, "bte": str(e), "folder": "", "overlays": "", "fonts": "false", "in": str(FOLDER)})
        elif e.is_dir():
            btes = [f for f in e.iterdir() if f.suffix.lower() == ".bte"]
            if len(btes) > 1:
                continue
            fonts = (e / "fonts.properties").is_file()
            ov = (e / "overlays").is_dir()
            if not btes and not fonts and not ov:
                continue
            out.append({"name": e.name, "bte": str(btes[0]) if btes else "", "folder": str(e), "overlays": str(e / "overlays") if ov else "",
                        "fonts": str(fonts).lower(), "in": str(FOLDER)})
    return out


def stock():
    text = (SITES["editor-server-framework"] / "default-theme.js").read_text(encoding="utf-8")
    data = json.loads(text[text.index("{", text.index("defaultTheme")):].rstrip().rstrip(";"))
    out = {}
    for k, v in data["colors"].items():
        if isinstance(v, str) and re.fullmatch(r"#[0-9a-fA-F]{8}", v):
            out[k] = "#" + v[1:].upper()
    return out


def find(name):
    return next((t for t in themes() if t["name"] == name), None)


def read(p):
    return p.read_text(encoding="utf-8") if p and p.is_file() else None


class Handler(http.server.SimpleHTTPRequestHandler):
    def log_message(self, fmt, *args):
        pass

    def reply(self, status, obj):
        body = json.dumps(obj).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def route(self):
        parts = self.path.split("?")[0].strip("/").split("/")
        if len(parts) < 3 or parts[0] != TOKEN or parts[1] not in SITES:
            return None, None
        return parts[1], "/".join(parts[2:])

    def do_GET(self):
        site, rest = self.route()
        if site is None:
            return self.send_error(404)
        if site == "theme-editor" and rest.startswith("api/"):
            return self.api(rest[4:], None)
        self.directory = str(SITES[site])
        self.path = "/" + rest
        return super().do_GET()

    def do_POST(self):
        site, rest = self.route()
        if site != "theme-editor" or not rest.startswith("api/"):
            return self.send_error(404)
        n = int(self.headers.get("Content-Length") or 0)
        try:
            body = json.loads(self.rfile.read(n) or b"{}")
        except ValueError:
            return self.reply(400, {"error": "bad JSON"})
        return self.api(rest[4:], body)

    def end_headers(self):
        self.send_header("Cache-Control", "no-store")
        super().end_headers()

    def api(self, name, body):
        q = dict(re.findall(r"[?&]([^=&]+)=([^&]*)", self.path))
        from urllib.parse import unquote
        try:
            if name == "state":
                return self.reply(200, {"themes_running": True, "active": STATE["active"], "active_folder": None,
                                        "interface_options": STATE["options"], "interface": True, "bitwig": "6.1.10",
                                        "entry_points": {k: True for k in ("folders", "themes", "colours", "preview", "reapply", "choose", "contrast")},
                                        "folders": [str(FOLDER)], "themes": themes(), "previewing": CONTRAST["before"] is not None})
            if name == "colours":
                return self.reply(200, {"colours": stock()})
            if name == "contrast":  # Bitwig's Contrast rows, with the imaginary Bitwig's values now
                now = CONTRAST["now"]
                out = [{"key": k, "label": l, "type": "number", "default": d, "min": 0, "max": 100, "now": now[k]} for k, l, d in CONTRAST_ROWS]
                out.insert(3, {"key": "beat_grid_colour", "label": "Beat Grid Color", "type": "colour", "default": "black", "now": now["beat_grid_colour"]})
                return self.reply(200, {"contrast": out})
            if name == "theme":
                t = find(unquote(q.get("name", "")))
                if not t:
                    return self.reply(404, {"error": "no such theme"})
                folder = Path(t["folder"]) if t["folder"] else None
                bte = Path(t["bte"]) if t["bte"] else None
                return self.reply(200, {"name": t["name"], "active": t["name"] == STATE["active"], "lone": folder is None,
                                        "bte_path": str(bte) if bte else None, "bte": read(bte), "folder": str(folder) if folder else None,
                                        "interface": read(folder / "interface.properties") if folder else None,
                                        "contrast": read(folder / "contrast.properties") if folder else None,
                                        "fonts": read(folder / "fonts.properties") if folder else None, "overlays": t["overlays"], "in": t["in"],
                                        "font_files": font_files(folder), "overlay_files": overlay_files(Path(t["overlays"])) if t["overlays"] else {},
                                        "writable": os.access(folder or bte.parent, os.W_OK) and (bte is None or os.access(bte, os.W_OK))})
            if name == "assets":
                return self.reply(200, {"files": overlay_files(BITWIG) if BITWIG.is_dir() else None})
            if name == "read":
                out, total = {}, 0
                for path in body["paths"]:
                    p = BITWIG / path if body["from"] == "bitwig" else asset(find(body["name"]), path)
                    size = p.stat().st_size if p.is_file() else 0
                    if out and total + size > 4 << 20:
                        break
                    total += size
                    out[path] = base64.b64encode(p.read_bytes()).decode() if p.is_file() else None
                return self.reply(200, {"files": out})
            if name == "upload":
                UPLOADS[body["id"]] = (b"" if body.get("first") else UPLOADS[body["id"]]) + base64.b64decode(body["data"])
                return self.reply(200, {"ok": True})
            if name == "heartbeat":
                return self.reply(200, {"ok": True})
            if name == "preview":
                print("PREVIEW", json.dumps({k: (v if k != "bte" else f"<{len(v)} chars>") for k, v in body.items()}), flush=True)
                if body.get("contrast") is not None:
                    contrast_preview(body["contrast"])
                return self.reply(200, {"ok": True, "colours": "bte" in body, "interface": "interface" in body or "bars" in body,
                                        "contrast": "contrast" in body})
            if name == "revert":
                print("REVERT", flush=True)
                contrast_end_preview()
                return self.reply(200, {"ok": True, "applied": True})
            if name == "save":
                t = find(body.get("name"))
                if body.get("bte") is not None:
                    Path(t["bte"]).write_text(body["bte"], encoding="utf-8", newline="")
                for f in body.get("files") or []:
                    p = asset(t, f["path"])
                    p.parent.mkdir(parents=True, exist_ok=True)
                    p.write_bytes(asset(find(f["from"]), f["path"]).read_bytes() if f.get("from") else UPLOADS[f["upload"]])
                for path in body.get("remove") or []:
                    asset(t, path).unlink(missing_ok=True)
                for key, file in (("interface", "interface.properties"), ("contrast", "contrast.properties"), ("fonts", "fonts.properties")):
                    if body.get(key) is not None and t["folder"]:
                        p = Path(t["folder"]) / file
                        if body[key].strip():
                            p.write_text(body[key], encoding="utf-8", newline="")
                        elif p.exists():
                            p.unlink()
                print("SAVE", t["name"], flush=True)
                if t["name"] == STATE["active"]:  # as the mod: end the preview, then write the theme's rows
                    contrast_end_preview()
                    contrast_choose(t["name"])
                return self.reply(200, {"ok": True, "applied": t["name"] == STATE["active"]})
            if name == "choose":
                contrast_end_preview()
                STATE["active"] = body.get("name") or ""
                contrast_choose(STATE["active"])
                return self.reply(200, {"ok": True})
            if name == "convert":
                t = find(body.get("name"))
                b = Path(t["bte"])
                d = b.with_suffix("")
                d.mkdir()
                b.rename(d / b.name)
                return self.reply(200, {"ok": True, "folder": str(d)})
            if name == "create":
                n = (body.get("name") or "").strip()
                if not n or find(n):
                    return self.reply(409, {"error": "bad or taken name"})
                d = FOLDER / n
                d.mkdir()
                (d / (n + ".bte")).write_text(body.get("bte") or f"// {n}\nGradient: true\n", encoding="utf-8")
                if (body.get("interface") or "").strip():
                    (d / "interface.properties").write_text(body["interface"], encoding="utf-8")
                if (body.get("contrast") or "").strip():
                    (d / "contrast.properties").write_text(body["contrast"], encoding="utf-8")
                contrast_end_preview()
                STATE["active"] = n
                contrast_choose(n)
                return self.reply(200, {"ok": True, "folder": str(d), "chosen": True})
        except Exception as e:  # noqa: BLE001
            return self.reply(500, {"error": str(e)})
        return self.reply(404, {"error": "no route " + name})


if __name__ == "__main__":
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 8767
    seed()
    print(f"themes folder {FOLDER}")
    print(f"http://127.0.0.1:{port}/{TOKEN}/theme-editor/index.html", flush=True)
    http.server.ThreadingHTTPServer(("127.0.0.1", port), Handler).serve_forever()
