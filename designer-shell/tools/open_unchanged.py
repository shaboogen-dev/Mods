#!/usr/bin/env python3
"""Offline check: the designers open the user's saved files unchanged.

Copies each panel (Designer: Shell) and each layout (Designer: Grid) into a scratch folder, opens the copy in the real
designer page in headless Edge, the way Bitwig hands it over (Shell: Edit Shell's api/edit, with the plug-in's sheet;
Grid: Open, api/layout), presses Save, and compares what Save sends with the file. A stand-in server serves the pages as
Framework: Editor Server does (mods side by side under one address) and answers those routes; nothing reaches Bitwig.

  python open_unchanged.py --core <editor-server-framework/package/core> --kit <plugin-panels-framework/package/builder>
      [--shell <designer page folder> --shell-mod designer-shell --panels <folder> --sheets <folder>]
      [--grid <grid-device-builder editor folder> --layouts <folder>] --scratch <folder> [--edge <msedge.exe>] [--json <out>]

--shell-mod names the mod the Shell page is served under (plugin-panels-framework for the builder before the split, whose
page lived in the kit's folder). Prints one line per file, SAME or DIFF with the keys that differ, and OPEN_UNCHANGED_OK
when every file came back as it was, else OPEN_UNCHANGED_DIFF. --json writes what each Save sent, to compare two builds.
"""
import argparse, http.server, json, os, shutil, subprocess, sys, threading, urllib.parse
from pathlib import Path

TOKEN = "0123456789abcdef0123456789abcdef"  # the address's first part, as Editor Server's (32 hex digits)

HARNESS = r"""<!doctype html><meta charset="utf-8"><title>open check</title><body><pre id="o">running</pre><script>
(async function () {
  const jobs = %JOBS%, wait = (ms) => new Promise((r) => setTimeout(r, ms));
  for (const j of jobs) {
    try {
      for (const k of Object.keys(localStorage)) localStorage.removeItem(k);
      for (const k of Object.keys(sessionStorage)) sessionStorage.removeItem(k);
    } catch (e) { }
    const f = document.createElement("iframe"); f.style.cssText = "width:1500px;height:900px";
    document.body.append(f);
    f.src = j.page;
    await new Promise((r) => f.addEventListener("load", r, { once: true }));
    await wait(2500);
    const W = f.contentWindow;
    try {
      if (j.open) { await W.gdb.openLayout(j.name); await wait(800); }
      // Save as the user does: Shell's Save button, or Ctrl+S (Grid's Save is in its File menu)
      const b = W.document.getElementById("b-save");
      if (b) b.click(); else W.document.dispatchEvent(new W.KeyboardEvent("keydown", { key: "s", ctrlKey: true, bubbles: true, cancelable: true }));
    } catch (e) { await fetch("/__fail?name=" + encodeURIComponent(j.name) + "&why=" + encodeURIComponent(e.message)); }
    await wait(700);
    const go = W.document.querySelector("dialog.ed-ask[open] .buttons button"); if (go) go.click(); // a save that asks (errors in the shell) goes ahead
    await wait(800);
    f.remove();
  }
  await fetch("/__done"); document.title = "OPEN_CHECK_DONE";
})();
</script>"""


def diff_keys(a, b, at="", out=None):
    out = [] if out is None else out
    if type(a) != type(b):
        out.append(at or "/")
    elif isinstance(a, dict):
        for k in sorted(set(a) | set(b)):
            if k not in a or k not in b: out.append(f"{at}/{k}")
            else: diff_keys(a[k], b[k], f"{at}/{k}", out)
    elif isinstance(a, list):
        if len(a) != len(b): out.append(f"{at}[len {len(a)}->{len(b)}]")
        else:
            for i, (x, y) in enumerate(zip(a, b)): diff_keys(x, y, f"{at}[{i}]", out)
    elif a != b:
        out.append(at or "/")
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--core", required=True); ap.add_argument("--kit", required=True)
    ap.add_argument("--shell"); ap.add_argument("--shell-mod", default="designer-shell")
    ap.add_argument("--panels"); ap.add_argument("--sheets")
    ap.add_argument("--grid"); ap.add_argument("--layouts")
    ap.add_argument("--scratch", required=True)
    ap.add_argument("--edge", default=r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe")
    ap.add_argument("--json")
    a = ap.parse_args()

    scratch = Path(a.scratch); shutil.rmtree(scratch, ignore_errors=True); scratch.mkdir(parents=True)
    roots = {"editor-server-framework": Path(a.core), "plugin-panels-framework": Path(a.kit)}
    if a.shell: roots[a.shell_mod] = Path(a.shell)
    if a.grid: roots["grid-device-builder"] = Path(a.grid)

    files, sheets, jobs = {}, [], []
    if a.shell and a.panels:  # copies of the panels and sheets
        (scratch / "panels").mkdir(); (scratch / "sheets").mkdir()
        for p in sorted(Path(a.panels).glob("*.json")):
            shutil.copy2(p, scratch / "panels" / p.name)
            files["shell:" + p.stem] = (scratch / "panels" / p.name).read_text(encoding="utf-8")
        if a.sheets:
            for p in sorted(Path(a.sheets).glob("*.json")):
                shutil.copy2(p, scratch / "sheets" / p.name)
                try: sheets.append(json.loads((scratch / "sheets" / p.name).read_text(encoding="utf-8")))
                except ValueError: pass
        for k in files:
            if k.startswith("shell:"):
                jobs.append({"name": k, "page": f"/{TOKEN}/{a.shell_mod}/index.html?edit=" + urllib.parse.quote(k)})
    if a.grid and a.layouts:
        (scratch / "layouts").mkdir()
        for p in sorted(Path(a.layouts).glob("*.json")):
            shutil.copy2(p, scratch / "layouts" / p.name)
            files["grid:" + p.stem] = (scratch / "layouts" / p.name).read_text(encoding="utf-8")
        for k in files:
            if k.startswith("grid:"):
                jobs.append({"name": k[5:], "key": k, "open": True, "page": f"/{TOKEN}/grid-device-builder/index.html"})

    def sheet_for(panel_text):
        try: m = json.loads(panel_text)
        except ValueError: return None
        lay = (m.get("layouts") or [m])[0] if isinstance(m, dict) else {}
        want = str(((lay or {}).get("match") or {}).get("name", "")).lower()
        for s in sheets:
            if str(((s.get("plugin") or {}).get("name", ""))).lower() == want: return s
        return sheets[0] if sheets else {"sheet": "plugin-panels-parameter-sheet", "version": 1, "plugin": {"name": want or "Plug-in", "format": "VST3"}, "parameters": []}

    saved, fails, done = {}, {}, threading.Event()
    current = {"grid": None}

    class H(http.server.BaseHTTPRequestHandler):
        def log_message(self, *x): pass

        def send(self, code, body, ctype="application/json"):
            b = body.encode("utf-8") if isinstance(body, str) else body
            self.send_response(code); self.send_header("Content-Type", ctype); self.send_header("Cache-Control", "no-store")
            self.send_header("Content-Length", str(len(b))); self.end_headers(); self.wfile.write(b)

        def do_GET(self):
            u = urllib.parse.urlparse(self.path); q = urllib.parse.parse_qs(u.query)
            if u.path == "/harness.html": return self.send(200, HARNESS.replace("%JOBS%", json.dumps(jobs)), "text/html; charset=utf-8")
            if u.path == "/__done": done.set(); return self.send(200, "{}")
            if u.path == "/__fail": fails[q["name"][0]] = q["why"][0]; return self.send(200, "{}")
            parts = u.path.strip("/").split("/")
            if len(parts) < 3 or parts[0] != TOKEN or parts[1] not in roots: return self.send(404, '{"error":"not found"}')
            mod, rest = parts[1], parts[2:]
            if rest[0] == "api":
                route = "/".join(rest[1:])
                if route == "edit":
                    k = q.get("id", [""])[0]
                    if k not in files: return self.send(404, '{"error":"This editor link has expired"}')
                    return self.send(200, json.dumps({"sheet": sheet_for(files[k]), "panel": json.loads(files[k]), "panel_file": k[6:] + ".json"}))
                if route == "layout":
                    n = q.get("name", [""])[0]; current["grid"] = "grid:" + n
                    return self.send(200, files["grid:" + n]) if "grid:" + n in files else self.send(404, '{"error":"no layout"}')
                if route == "layouts": return self.send(200, json.dumps([k[5:] for k in files if k.startswith("grid:")]))
                return self.send(404, json.dumps({"error": "not served offline: " + route}))
            f = (roots[mod] / "/".join(rest)).resolve()
            if roots[mod].resolve() not in f.parents or not f.is_file(): return self.send(404, '{"error":"not found"}')
            ext = f.suffix.lower()
            ct = {".html": "text/html; charset=utf-8", ".js": "text/javascript; charset=utf-8", ".css": "text/css", ".json": "application/json", ".svg": "image/svg+xml", ".png": "image/png"}.get(ext, "application/octet-stream")
            return self.send(200, f.read_bytes(), ct)

        def do_POST(self):
            u = urllib.parse.urlparse(self.path); n = int(self.headers.get("Content-Length") or 0); body = self.rfile.read(n).decode("utf-8")
            parts = u.path.strip("/").split("/")
            if parts[-2:] == ["api", "save"]:
                if parts[1] == "grid-device-builder": key = current["grid"]
                else:  # Shell: the page's own edit id, from its address
                    ref = urllib.parse.urlparse(self.headers.get("Referer", "")); key = urllib.parse.parse_qs(ref.query).get("edit", [None])[0]
                saved[key] = body
                return self.send(200, json.dumps({"ok": True, "message": "saved (offline check)", "file": "x.json", "name": "x"}))
            return self.send(404, '{"error":"not served offline"}')

    srv = http.server.ThreadingHTTPServer(("127.0.0.1", 0), H)
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    url = f"http://127.0.0.1:{srv.server_address[1]}/harness.html"
    prof = scratch / "edge-profile"
    # Edge's launcher can hand the page to another process and return at once: wait for the harness's own end instead
    subprocess.Popen([a.edge, "--headless=new", "--disable-gpu", f"--user-data-dir={prof}", "--virtual-time-budget=" + str(20000 * max(1, len(jobs))),
                      "--window-size=1600,1000", "--screenshot=" + str(scratch / "harness.png"), url], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    done.wait(60 + 30 * len(jobs))
    srv.shutdown()

    bad = 0
    for k, text in files.items():
        got = saved.get(k)
        if got is None:
            bad += 1; print(f"NOT SAVED {k}: {fails.get(k[5:] if k.startswith('grid:') else k, 'no Save arrived')}"); continue
        d = diff_keys(json.loads(text), json.loads(got))
        if d: bad += 1; print(f"DIFF {k}: {', '.join(d[:8])}{' …' if len(d) > 8 else ''} ({len(d)} places)")
        else: print(f"SAME {k}")
    if a.json: Path(a.json).write_text(json.dumps(saved, indent=1, sort_keys=True), encoding="utf-8")
    print(("OPEN_UNCHANGED_OK" if not bad and done.is_set() else "OPEN_UNCHANGED_DIFF") + f" files={len(files)} unchanged={len(files) - bad}" + ("" if done.is_set() else " (harness didn't finish)"))
    return 0 if not bad else 1


if __name__ == "__main__":
    sys.exit(main())
