/*
 * Designer: Themes: the Fonts and Icons tabs. A theme's fonts.properties with the font files it names, and its overlays
 * (icons and images that replace Bitwig's file of the same path). Bitwig's own are read from the user's install, to show
 * beside them, and go nowhere else. Files chosen in the page are kept in it until Save; Bitwig reads all of this at its start.
 *
 *   ThemeAssets(app)   app: {S, doc, ed, edit, settled, say, render, postJson, getJson, mark, card, actions, slider, still, warn}
 *
 * In the document: fonts {key: value}, as fonts.properties has them; icons {path: id}, the theme's overlays by path
 * (icons/browser/all.svg), id "disk" for the file as it was when the theme was opened, "#1", "#2"... for one chosen here.
 */
(function (root) {
  "use strict";
  const EC = root.EditorCore, K = root.ThemeKeys, TF = root.ThemeFiles;
  const { el, esc, $ } = EC;
  const has = (o, k) => Object.prototype.hasOwnProperty.call(o, k);
  const base = (path) => path.slice(path.lastIndexOf("/") + 1);
  const sorted = (o) => Object.keys(o).sort().map((k) => [k, o[k]]);
  const same = (a, b) => JSON.stringify(sorted(a)) === JSON.stringify(sorted(b));
  const PART = 1024 * 1024; // what one upload request carries

  root.ThemeAssets = (app) => {
    const S = app.S;
    const chosen = new Map(); // "#n": {name, bytes}, an icon or image chosen here
    const newFonts = new Map(); // fonts/My Sans.ttf: {name, bytes}, a font chosen here
    let count = 0, bitwigFiles = null, saved = {}; // bitwigFiles: Bitwig's icons and images {path: size}; saved: icons as last saved

    // ---------- files' contents ----------

    const got = new Map(); // key: {bytes, url} once here, null when there is none
    const wanted = new Map(); // key: [resolve] while asked for
    let asking = false;
    const MIME = { svg: "image/svg+xml", webp: "image/webp" };
    const bytesOf = (b64) => Uint8Array.from(atob(b64), (c) => c.charCodeAt(0));
    function b64Of(bytes) {
      let s = "";
      for (let i = 0; i < bytes.length; i += 32768) s += String.fromCharCode.apply(null, bytes.subarray(i, i + 32768));
      return btoa(s);
    }
    const entryOf = (path, b64) => ({ bytes: bytesOf(b64), url: "data:" + (MIME[path.split(".").pop().toLowerCase()] || "font/ttf") + ";base64," + b64 });
    /** The contents of "bitwig:path" or "theme:path", read from disk the first time. */
    function fetched(key) {
      if (got.has(key)) return Promise.resolve(got.get(key));
      return new Promise((resolve) => {
        if (wanted.has(key)) return wanted.get(key).push(resolve);
        wanted.set(key, [resolve]);
        if (!asking) { asking = true; setTimeout(ask, 20); }
      });
    }
    async function ask() {
      while (wanted.size) {
        const from = [...wanted.keys()][0].split(":")[0], keys = [...wanted.keys()].filter((k) => k.startsWith(from + ":")).slice(0, 200), theme = S.theme;
        let files = {};
        try { files = (await app.postJson("read", { from, name: theme ? theme.name : "", paths: keys.map((k) => k.slice(from.length + 1)) })).files; } catch (e) { for (const k of keys) files[k.slice(from.length + 1)] = null; }
        if (from === "theme" && theme !== S.theme) continue; // another theme meanwhile: asked again, of that one
        let any = false;
        for (const k of keys) {
          const path = k.slice(from.length + 1);
          if (!has(files, path)) continue; // over one answer's size: in the next
          any = true;
          got.set(k, files[path] === null ? null : entryOf(path, files[path]));
          const waiting = wanted.get(k);
          wanted.delete(k);
          for (const f of waiting) f(got.get(k));
        }
        if (!any) { for (const k of keys) { got.set(k, null); for (const f of wanted.get(k)) f(null); wanted.delete(k); } }
      }
      asking = false;
    }
    /** Where an overlay's contents are, by its id in the document. */
    const keyOf = (path, id) => (id === "disk" ? "theme:overlays/" + path : id);
    const contents = (key) => (chosen.has(key) ? Promise.resolve(chosen.get(key)) : fetched(key));

    /** An image of an icon's contents, filled in when they are here. `size` gets its width and height. */
    function picture(key, size) {
      const img = el("img");
      img.alt = "";
      img.draggable = false;
      if (size) img.addEventListener("load", () => size(img.naturalWidth, img.naturalHeight));
      const show = (c) => { if (c) img.src = c.url; else img.classList.add("missing"); };
      const now = chosen.get(key) || got.get(key);
      if (now) show(now); else contents(key).then(show);
      return img;
    }

    // ---------- choosing a file ----------

    let onFile = null;
    function choose(accept, fn) {
      let i = $("te-file");
      if (!i) {
        i = Object.assign(el("input"), { type: "file", id: "te-file", hidden: true });
        i.addEventListener("change", () => { const f = i.files[0]; i.value = ""; if (f && onFile) onFile(f); });
        document.body.append(i);
      }
      i.accept = accept;
      onFile = fn;
      i.click();
    }
    const read = async (file) => new Uint8Array(await file.arrayBuffer());
    const ascii = (b, at, n) => String.fromCharCode(...b.subarray(at, at + n));
    const isFont = (b) => b.length > 12 && (["OTTO", "true", "ttcf", "\0\x01\0\0"].includes(ascii(b, 0, 4)));
    const TOO_BIG = 64 * 1024 * 1024;

    async function useFont(family, file) {
      if (!/\.(ttf|otf|ttc)$/i.test(file.name)) return app.say("A font is a .ttf, .otf or .ttc file: " + file.name + " isn't one.", "refused");
      if (file.size > TOO_BIG) return app.say(file.name + " is over 64 MB.", "refused");
      const bytes = await read(file);
      if (!isFont(bytes)) return app.say(file.name + " isn't a TrueType or OpenType font.", "refused");
      const clean = file.name.replace(/[\\/:*?"<>|\x00-\x1f]/g, "_"), dot = clean.lastIndexOf(".");
      // a name of its own in the theme's fonts folder, unless the very same file is there already
      const there = Object.keys((S.theme && S.theme.font_files) || {});
      let path = "fonts/" + clean, is = false;
      for (let n = 2; ; n++) {
        const disk = there.find((p) => p.toLowerCase() === path.toLowerCase()), mine = [...newFonts.keys()].find((p) => p.toLowerCase() === path.toLowerCase());
        const other = mine ? newFonts.get(mine) : disk ? await fetched("theme:" + disk) : null;
        if (!mine && !disk) break;
        if (other && other.bytes.length === bytes.length && other.bytes.every((x, i) => x === bytes[i])) { path = mine || disk; is = true; break; }
        path = "fonts/" + clean.slice(0, dot) + "-" + n + clean.slice(dot);
      }
      if (!is) newFonts.set(path, { name: file.name, bytes });
      await app.answered();
      app.edit((d) => { d.fonts[family] = path; });
    }

    async function useIcon(path, file) {
      const type = path.split(".").pop().toLowerCase();
      if (!file.name.toLowerCase().endsWith("." + type)) return app.say((type === "svg" ? "Bitwig's icons are SVG files" : "Bitwig's images are WebP files") + ": " + file.name + " isn't one.", "refused");
      if (file.size > TOO_BIG) return app.say(file.name + " is over 64 MB.", "refused");
      const bytes = await read(file);
      if (type === "svg" ? !new TextDecoder().decode(bytes.subarray(0, 65536)).includes("<svg") : !(ascii(bytes, 0, 4) === "RIFF" && ascii(bytes, 8, 4) === "WEBP"))
        return app.say(file.name + " isn't " + (type === "svg" ? "an SVG file." : "a WebP image."), "refused");
      const id = "#" + ++count;
      chosen.set(id, { name: file.name, bytes, url: "data:" + MIME[type] + ";base64," + b64Of(bytes) });
      await app.answered();
      app.edit((d) => { d.icons[path] = id; });
    }

    // ---------- fonts ----------

    const savedFonts = () => TF.props.read(S.saved.fonts).values;
    const faces = new Map(); // key: {family} once loaded, "loading", or "bad"
    /** The CSS family of a font file ("bitwig:fonts/...", "theme:..." or "new:..."), or "loading", "bad" or "missing". */
    function face(key) {
      const f = faces.get(key);
      if (f) return f;
      faces.set(key, "loading");
      const from = key.startsWith("new:") ? Promise.resolve(newFonts.get(key.slice(4))) : fetched(key);
      from.then(async (c) => {
        let to = "missing";
        if (c) {
          const name = "te-font-" + faces.size + "-" + ++count;
          try { const ff = new FontFace(name, c.bytes); await ff.load(); document.fonts.add(ff); to = { family: name }; } catch (e) { to = "bad"; }
        }
        faces.set(key, to);
        app.render();
      });
      return "loading";
    }
    const fontKey = (path) => (newFonts.has(path) ? "new:" + path : "theme:" + path);
    const family = (name) => K.fonts.find((f) => f.name === name);
    const sizeOf = (name) => { const v = app.doc.fonts[name + ".size"]; if (v === undefined) return 1; const n = Number(v); return isNaN(n) || !String(v).trim() ? 1 : Math.max(0.5, Math.min(2, n)); };
    const there = (path) => newFonts.has(path) || !!(S.theme && has(S.theme.font_files || {}, path));
    const tidy = (path) => String(path).trim().replace(/\\/g, "/").replace(/^(\.\/)+/, "");

    function listFonts(q, which) {
      const v = app.doc.fonts, was = savedFonts();
      const kids = K.fonts.filter((f) => !q || f.name.toLowerCase().includes(q) || f.used.includes(q) || (v[f.name] || "").toLowerCase().includes(q)).map((f) => {
        const size = f.name + ".size", set = has(v, f.name) || has(v, size), unsaved = v[f.name] !== was[f.name] || v[size] !== was[size];
        return { path: ["font", f.name], name: f.name, dim: !set, mark: app.mark(set, unsaved), badge: [has(v, f.name) ? base(v[f.name]) : "", has(v, size) ? "\u00d7" + v[size] : ""].filter(Boolean).join(" "),
          title: f.name + ": " + f.used + (has(v, f.name) ? "\n" + v[f.name] : "") };
      }).filter((r) => which !== "set" || !r.dim);
      return [{ id: "fonts", name: "Fonts (needs restart)", title: "Bitwig's font families. A change shows after Bitwig restarts", kids }];
    }

    function sample(f, css, size, what) {
      const box = el("div", "te-sample"), text = el("div", "te-sample-text");
      box.append(el("div", "te-sample-of", what));
      for (const px of [13, 24]) { const l = el("div", "", f.sample); l.style.fontSize = (px * size).toFixed(2) + "px"; l.style.fontFamily = css; text.append(l); }
      box.append(text);
      return box;
    }
    function canvasFonts(box, s) {
      app.card(box, "", `<h2>Fonts <span class="tag">fonts.properties</span></h2><p>A font file for each of Bitwig's font families, and a size for each. Bitwig reads them when it starts: <b>a change shows after a restart</b>.</p>
        <p>Characters a font doesn't have are drawn in Bitwig's own. Bitwig lays out much of its interface at fixed heights, so a taller font or a larger size can be cut off.</p>`);
      for (const f of K.fonts) {
        const on = !!s && s.name === f.name, path = app.doc.fonts[f.name], size = sizeOf(f.name), own = face("bitwig:fonts/" + f.file);
        const c = app.card(box, " ig-card" + (on ? " on" : ""), `<h2>${esc(f.name)} <span class="tag">${esc(f.used)}</span></h2>`);
        const stock = typeof own === "object" ? "'" + own.family + "'" : f.css;
        if (path !== undefined || size !== 1) {
          const mine = path === undefined ? null : !there(tidy(path)) ? "missing" : face(fontKey(tidy(path)));
          const why = mine === "missing" ? "The file isn't in the theme's folder: Bitwig's own font is used" : mine === "bad" ? "This browser can't show the font: check it in Bitwig" : "";
          c.append(sample(f, (mine && mine.family ? "'" + mine.family + "', " : "") + stock, size, "This theme" + (size !== 1 ? ", \u00d7" + size : "") + (path !== undefined ? ": " + base(path) : "")));
          if (why) c.append(app.warn(why + "."));
        }
        c.append(sample(f, stock, 1, "Bitwig's: " + f.own + (own === "missing" ? " (not found here: shown in a font like it)" : "")));
        c.addEventListener("click", () => { if (!on) app.ed.select(["font", f.name]); });
      }
    }

    function inspectFont(box, name) {
      const U = app.ed.fields, f = family(name), v = app.doc.fonts, was = savedFonts(), size = name + ".size", set = has(v, name) || has(v, size);
      if (!f) { box.append(U.section("", U.help(name + " isn't one of Bitwig's font families."))); return name; }
      const back = (d) => { for (const k of [name, size]) if (has(was, k)) d.fonts[k] = was[k]; else delete d.fonts[k]; };
      app.actions(box, [
        ["Choose a font\u2026", () => choose(".ttf,.otf,.ttc", (file) => useFont(name, file)), "A .ttf, .otf or .ttc file from the computer. Save copies it into the theme's fonts folder"],
        set && ["Leave to Bitwig", () => app.edit((d) => { delete d.fonts[name]; delete d.fonts[size]; }), "Take the font and its size out of the theme. A font file already in its folder stays there"],
        (v[name] !== was[name] || v[size] !== was[size]) && ["Back to saved", () => app.edit(back), "The font and size as last saved"],
      ]);
      const num = U.input("number", v[size], "1");
      Object.assign(num, { min: 0.5, max: 2, step: 0.05, className: "te-num" });
      const put = (x) => app.edit((d) => { if (x === "" || Number(x) === 1) delete d.fonts[size]; else d.fonts[size] = String(x); }, "font-" + name);
      const range = app.slider(0.5, 2, 1, (x) => { put(x); num.value = x; }, 1);
      range.step = 0.05; range.value = sizeOf(name); range.redraw();
      num.addEventListener("input", () => { put(num.value); range.value = sizeOf(name); range.redraw(); });
      num.addEventListener("change", app.settled);
      box.append(U.section("In the theme",
        U.changed(U.field("Font", app.still(has(v, name) ? v[name] : "Not set", has(v, name) ? "te-path" : ""), "The file, by its path in the theme's folder"), has(v, name)),
        U.changed(U.field("Size", [range, num], "Times Bitwig's own text size, 0.5 to 2"), has(v, size)),
        U.help("Ship only fonts whose licence lets you pass them on (the SIL Open Font License, for example), with the licence file beside them.")));
      box.append(U.section("Where it's used", U.field("Used for", app.still(f.used)), U.field("Bitwig's own", app.still(f.own), "The font Bitwig uses when the theme doesn't set one")));
      box.append(U.section("Behaviour", U.field("On a change", app.still("Needs restart"), "Bitwig builds its fonts when it starts")));
      return name + " font";
    }

    // ---------- icons and images ----------

    const folderOf = (path) => path.split("/").slice(0, -1).slice(0, 2).join("/"); // a file in no folder: "icons" or "images" itself
    const IMAGES = /^images\//;
    /** A folder's name for people: icons/audio_import is "audio import". */
    const folderName = (id) => id.replace(/^icons\//, "").replace(/^images\//, "images: ").replace(/_/g, " ");
    let byFolder = null; // [[folder, [paths]]] of Bitwig's files
    function folders() {
      if (byFolder) return byFolder;
      const m = new Map();
      for (const p of Object.keys(bitwigFiles || {}).sort()) { const f = folderOf(p); if (!m.has(f)) m.set(f, []); m.get(f).push(p); }
      return (byFolder = [...m].sort((a, b) => (a[0] < b[0] ? -1 : 1)));
    }
    const isBitwigs = (path) => has(bitwigFiles || {}, path);
    const others = () => Object.keys(app.doc.icons).filter((p) => !isBitwigs(p)).sort();
    /** Bitwig's files an overlay replaces: the one of its path, else (the framework's rule) every one whose path ends with it. */
    function replaces(path) {
      if (isBitwigs(path)) return [path];
      const rest = "/" + path.split("/").slice(1).join("/");
      return Object.keys(bitwigFiles || {}).filter((p) => p.endsWith(rest));
    }
    const short = (path) => path.split("/").slice(2).join("/") || base(path);

    function passes(path, q, which) {
      if (q && !path.toLowerCase().includes(q) && !path.toLowerCase().replace(/_/g, " ").includes(q)) return false;
      if (which === "set") return has(app.doc.icons, path);
      if (which === "changed") return app.doc.icons[path] !== saved[path];
      return true;
    }
    function listIcons(q, which) {
      const v = app.doc.icons;
      const row = (path) => {
        const set = has(v, path), unsaved = v[path] !== saved[path];
        return { path: ["icon", path], name: short(path).replace(/\.(svg|webp)$/, ""), dim: !set, mark: app.mark(set, unsaved), badge: set ? "replaced" : "", title: path };
      };
      // an icon taken out of the theme but not saved yet is still listed, with its dot
      const extra = [...new Set(others().concat(Object.keys(saved).filter((p) => !isBitwigs(p) && !has(v, p))))].sort();
      const out = folders().map(([id, paths]) => ({ id, name: folderName(id), paths })).concat(extra.length ? [{ id: "others", name: "Not Bitwig's", title: "Files in the theme's overlays that aren't at one of Bitwig's paths. They are kept as they are", paths: extra }] : []);
      return out.map((g) => {
        const kids = g.paths.filter((p) => passes(p, q, which)).map(row), set = g.paths.some((p) => has(v, p)), unsaved = g.paths.some((p) => v[p] !== saved[p]);
        return { id: g.id, name: g.name, title: g.title || "resources/" + g.id, shut: true, mark: set || unsaved ? app.mark(set, unsaved) : null, kids };
      });
    }

    // the Folder chooser over the canvas
    const pick = Object.assign(el("select"), { id: "te-folder" });
    const folderPick = EC.labelled("Folder", pick, "The folder of Bitwig's icons the canvas shows. While searching it shows what is found", "te-folder-picker");
    let folder = null, pickedFor = null;
    pick.addEventListener("change", () => { folder = pick.value; app.render(); });

    const SHOWN = 400; // the most tiles at once
    function canvasIcons(box, s) {
      const q = ($("outline-filter").value || "").trim().toLowerCase(), which = $("outline-which").value || "all", narrowed = !!q || which !== "all";
      const list = folders(), ids = list.map(([id]) => id).concat(others().length ? ["others"] : []);
      if (s && pickedFor !== s.name) { folder = isBitwigs(s.name) ? folderOf(s.name) : "others"; pickedFor = s.name; } // an icon picked: its folder
      if (!s) pickedFor = null;
      if (!ids.includes(folder)) folder = ids.includes("icons/device") ? "icons/device" : ids[0];
      const key = ids.join();
      if (pick.dataset.list !== key) { pick.dataset.list = key; pick.innerHTML = ""; for (const id of ids) pick.add(new Option(id === "others" ? "Not Bitwig's" : folderName(id), id)); }
      pick.value = folder;
      pick.disabled = narrowed;
      if (!bitwigFiles) app.card(box, "", "<h2>Icons</h2><p>Bitwig's own icons couldn't be found in its install, so only the theme's are listed.</p>");
      const all = narrowed ? list.flatMap(([, p]) => p).concat(others()) : folder === "others" ? others() : (list.find(([id]) => id === folder) || [0, []])[1];
      const paths = all.filter((p) => passes(p, q, which)), grid = el("div", "ic-grid");
      const seen = new IntersectionObserver((es) => { for (const e of es) if (e.isIntersecting) { seen.unobserve(e.target); fill(e.target); } }, { root: $("stage"), rootMargin: "200px" });
      const fill = (t) => { const p = t.dataset.icon, id = app.doc.icons[p]; t.querySelector(".ic-box").append(picture(id !== undefined ? keyOf(p, id) : "bitwig:" + p)); };
      for (const p of paths.slice(0, SHOWN)) {
        const set = has(app.doc.icons, p), unsaved = app.doc.icons[p] !== saved[p], t = el("div", "ic-tile" + (IMAGES.test(p) ? " image" : "") + (s && s.name === p ? " on" : ""));
        t.dataset.icon = p;
        t.title = p + (set ? "\nReplaced by the theme" : "");
        const name = el("div", "ic-name", short(p).replace(/\.(svg|webp)$/, "")), m = app.mark(set, unsaved);
        if (m) { const d = el("span", "on-mark " + m[0]); d.title = m[1]; name.prepend(d); }
        t.append(el("div", "ic-box"), name);
        t.addEventListener("click", () => app.ed.pick(["icon", p], {}));
        grid.append(t);
        seen.observe(t);
      }
      box.append(grid);
      if (!paths.length) grid.append(el("div", "empty-note", "Nothing matches."));
      app.ed.surface.note((paths.length > SHOWN ? `The first ${SHOWN} of ${paths.length}. ` : "") + "Bitwig's own icons, from this computer's Bitwig, with the theme's in place of those it replaces. A change shows after Bitwig restarts.");
    }

    function inspectIcon(box, path) {
      const U = app.ed.fields, v = app.doc.icons, set = has(v, path), type = IMAGES.test(path) ? "webp" : "svg", own = isBitwigs(path);
      app.actions(box, [
        [set ? "Replace\u2026" : "Choose a file\u2026", () => choose("." + type, (file) => useIcon(path, file)), "Your own " + (type === "svg" ? ".svg" : ".webp") + " file from the computer. Save copies it into the theme's overlays folder"],
        set && [own ? "Leave to Bitwig" : "Remove", () => app.edit((d) => { delete d.icons[path]; }), "Take it out of the theme. Save deletes the theme's file" + (own ? ": Bitwig's own is used" : "")],
        v[path] !== saved[path] && ["Back to saved", () => app.edit((d) => { if (has(saved, path)) d.icons[path] = saved[path]; else delete d.icons[path]; }), "As last saved"],
      ]);
      const pair = el("div", "ic-pair"), sizes = {};
      const side = (what, key) => {
        const c = el("div"), b = el("div", "ic-box big" + (type === "webp" ? " image" : "")), n = el("div", "ic-name", what), size = el("div", "ic-size");
        if (key) b.append(picture(key, (w, h) => { size.textContent = w + " \u00d7 " + h; })); else b.append(el("span", "muted", "None"));
        sizes[what] = size;
        c.append(b, n, size);
        pair.append(c);
      };
      side("Bitwig's", own ? "bitwig:" + path : null);
      side("This theme's", set ? keyOf(path, v[path]) : null);
      box.append(U.section(type === "svg" ? "Icon" : "Image", pair, U.help("Use your own artwork: a theme must not ship copies of Bitwig's files. Keep Bitwig's proportions.")));
      const id = v[path], where = U.section("In the theme", U.changed(U.field("File", app.still(!set ? "Not set" : chosen.has(id) ? chosen.get(id).name : base(path)), "The theme's file, or the one Save copies in"), set),
        U.field("Path", app.still("overlays/" + path, "te-path"), "Where it goes in the theme's folder: the path of Bitwig's file"));
      if (!own) { const n = bitwigFiles ? replaces(path).length : 0; where.append(U.help(n ? "Not one of Bitwig's paths, but it replaces " + n + (n === 1 ? " file" : " files") + " whose path ends the same way." : "Bitwig has no file at this path, so it does nothing on this version.")); }
      box.append(where);
      box.append(U.section("Behaviour", U.field("On a change", app.still("Needs restart"), "Bitwig loads its icons once, when it starts")));
      return base(path).replace(/\.(svg|webp)$/, "");
    }

    // ---------- the theme's files ----------

    const self = {
      folderPick,
      /** The document's parts for a theme just opened (api/theme), and the last one's files forgotten. */
      open(t) {
        for (const k of [...got.keys()]) if (k.startsWith("theme:")) got.delete(k);
        for (const k of [...faces.keys()]) if (!k.startsWith("bitwig:")) faces.delete(k);
        chosen.clear();
        newFonts.clear();
        saved = {};
        for (const p of Object.keys((t && t.overlay_files) || {})) saved[p] = "disk";
        return { fonts: TF.props.read((t && t.fonts) || "").values, icons: { ...saved } };
      },
      async start() {
        if (!S.server) return;
        try { bitwigFiles = (await app.getJson("assets")).files; } catch (e) { bitwigFiles = null; }
      },
      key: (d) => [sorted(d.fonts || {}), sorted(d.icons || {})],
      fontsText: () => TF.props.write(S.saved.fonts, app.doc.fonts),
      dirtyFonts: () => !same(app.doc.fonts, savedFonts()),
      dirtyIcons: () => !same(app.doc.icons, saved),
      list: (side, q, which) => (side === "fonts" ? listFonts(q, which) : listIcons(q, which)),
      canvas: (side, box, s) => (side === "fonts" ? canvasFonts(box, s && s.kind === "font" ? s : null) : canvasIcons(box, s && s.kind === "icon" ? s : null)),
      inspectFont, inspectIcon,
      /** A file dropped on the page with a family or an icon selected. */
      dropped(s, file) {
        if (s && s.kind === "font") { useFont(s.name, file); return true; }
        if (s && s.kind === "icon") { useIcon(s.name, file); return true; }
        return false;
      },

      /** For Save: the files chosen here sent over, and what the save route writes and removes. `copyOf`: everything, into a copy of that theme. */
      async parts(copyOf) {
        const d = app.doc, files = [], remove = [], out = {};
        const send = async (path, bytes) => {
          const id = "u" + ++count;
          for (let at = 0; at === 0 || at < bytes.length; at += PART) await app.postJson("upload", { id, data: b64Of(bytes.subarray(at, at + PART)), first: at === 0 });
          files.push({ path, upload: id });
        };
        if (copyOf || self.dirtyFonts()) {
          out.fonts = self.fontsText();
          for (const path of new Set(K.fonts.map((f) => d.fonts[f.name]).filter((p) => p !== undefined).map(tidy))) {
            if (newFonts.has(path)) await send(path, newFonts.get(path).bytes);
            else if (copyOf && there(path)) files.push({ path, from: copyOf });
          }
        }
        if (copyOf || self.dirtyIcons()) {
          // what a save replaces or removes is kept here first, so that Undo, and another Save, can bring it back
          const kept = Object.keys(saved).filter((p) => saved[p] === "disk" && d.icons[p] !== "disk").map((p) => fetched(keyOf(p, "disk")));
          await Promise.all(copyOf ? [] : kept);
          for (const [p, id] of Object.entries(d.icons)) {
            if (copyOf ? id === "disk" && saved[p] === "disk" : id === saved[p]) { if (copyOf) files.push({ path: "overlays/" + p, from: copyOf }); continue; }
            const c = await contents(keyOf(p, id));
            if (c) await send("overlays/" + p, c.bytes);
          }
          if (!copyOf) for (const p of Object.keys(saved)) if (!has(d.icons, p)) remove.push("overlays/" + p);
        }
        if (files.length) out.files = files;
        if (remove.length) out.remove = remove;
        return out;
      },
      /** Saved: what is on disk now. */
      done() {
        saved = { ...app.doc.icons };
        if (!S.theme) return;
        for (const [p, f] of [...newFonts]) if (K.fonts.some((x) => tidy(app.doc.fonts[x.name] || "") === p)) { // a file of the theme's from here on
          (S.theme.font_files = S.theme.font_files || {})[p] = f.bytes.length;
          got.set("theme:" + p, { bytes: f.bytes });
          if (faces.has("new:" + p)) faces.set("theme:" + p, faces.get("new:" + p));
          newFonts.delete(p);
          faces.delete("new:" + p);
        }
      },

      problems(P) {
        const v = app.doc.fonts;
        for (const [k, x] of Object.entries(v)) {
          const name = k.replace(/\.size$/, ""), f = family(name), at = f ? { kind: "font", name } : null;
          if (!f) { P("info", "fonts.properties names " + k + ", which isn't one of Bitwig's font families: it is left out."); continue; }
          if (k !== name) {
            const n = Number(x);
            if (!String(x).trim()) continue;
            if (isNaN(n)) P("warning", "The size of " + name + " is " + x + ": it takes a number from 0.5 to 2, so it stays 1.", at);
            else if (n < 0.5 || n > 2) P("warning", "The size of " + name + " is " + x + ": it takes 0.5 to 2, and is limited to that.", at);
            continue;
          }
          const path = tidy(x);
          if (!path) continue;
          if (/(^|\/)\.\.(\/|$)|^\/|^[a-z]:/i.test(path)) P("error", "The font of " + name + " is outside the theme's folder (" + x + "): Bitwig's own is used.", at);
          else if (!/\.(ttf|otf|ttc)$/i.test(path)) P("error", "The font of " + name + " isn't a .ttf, .otf or .ttc file (" + x + ").", at);
          else if (!there(path)) P("error", "The font of " + name + " isn't in the theme's folder (" + x + "): Bitwig's own is used.", at);
          else if (faces.get(fontKey(path)) === "bad") P("warning", base(path) + " can't be shown in this browser: check it in Bitwig.", at);
        }
        if (bitwigFiles) for (const p of others()) if (!replaces(p).length) P("info", "overlays/" + p + " isn't at one of this Bitwig's paths: it does nothing, and is kept.", { kind: "icon", name: p });
        const any = Object.keys(v).length || Object.keys(app.doc.icons).length;
        if (any && S.theme && S.theme.lone) P("info", "This theme is a single .bte file. Save makes it a folder of the same name, so it can hold its fonts and icons.");
        if (any && S.info && S.info.interface_options === "custom") P("info", "Appearance options is Custom: Bitwig uses the Fonts and the Icons and images chosen in Settings > Appearance, which may not be this theme's.");
      },
    };
    return self;
  };
})(window);
