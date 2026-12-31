/*
 * Designer: Themes: the page. Edits the active theme's colours (.bte), its fonts and icons (assets.js), Framework: Interface's keys
 * (interface.properties) and Bitwig's Contrast settings (contrast.properties), shows unsaved changes in Bitwig as
 * they are made (always live in Bitwig), and saves into the theme's folder. Opened from disk with no Bitwig, it edits a .bte file opened from the computer instead, against
 * the shared editor core's copy of Bitwig's default colours.
 */
(function () {
  "use strict";
  const EC = window.EditorCore, K = window.ThemeKeys, TF = window.ThemeFiles, F = window.ThemeFormat, C = window.ThemeColors;
  const { el, esc, $ } = EC;
  const has = (o, k) => Object.prototype.hasOwnProperty.call(o, k);
  const SERVED = location.protocol === "http:" && /^\/[0-9a-f]{32}\//.test(location.pathname);

  // ---------- state ----------

  const S = {
    server: SERVED,          // the page's routes are there (opened by Bitwig)
    info: null,              // api/state
    stock: {},               // Bitwig's own colours, by name (#RRGGBBAA)
    stockFrom: "none",       // "bitwig" (the running Bitwig), "core" (the core's copy of 6.1.4's), "none"
    theme: null,             // api/theme: the theme being edited
    saved: { bte: "", iface: "", contrast: "", fonts: "" }, // the files as last read or saved
    contrastRows: null,      // api/contrast: Bitwig's Contrast rows, with the value in Bitwig now
    savedDoc: null,          // the document they give (for Not saved)
    live: true,
  };
  const extraByName = new Map(K.extra.map((x) => [x.name, x]));
  const neutral = () => C.defaults();
  let doc = { colours: {}, gradient: null, adjust: neutral(), iface: {}, contrast: {}, fonts: {}, icons: {} };

  let ed = null; // the shared editor core's editor (EC.editor), once the page is there

  // ---------- colours ----------

  const OPTIONS = { target: "", excludeGrays: false, excludeNames: false, bitwigs: undefined }; // what the adjustments hold that changes no colour by itself
  const isNeutral = (a) => JSON.stringify({ ...a, ...OPTIONS }) === JSON.stringify({ ...neutral(), ...OPTIONS });
  /** The adjustments with the sliders back; the ticks stay. */
  const slidersBack = (a) => ({ ...neutral(), excludeGrays: a.excludeGrays, excludeNames: a.excludeNames, ...(a.bitwigs === undefined ? {} : { bitwigs: a.bitwigs }) });

  /** Whether the adjustments work on Bitwig's own colours too: as ticked, else while the theme sets none. */
  const bitwigsToo = (d = doc) => (d.adjust.bitwigs !== undefined ? d.adjust.bitwigs : !Object.keys(d.colours).length);
  /** Bitwig's own colours the theme doesn't set, by either of their names: [name, colour]. */
  function unset(d) {
    const old = new Set(Object.keys(d.colours).filter((n) => has(K.oldNames, n)).map((n) => K.oldNames[n]));
    return Object.entries(S.stock).filter(([n, hex]) => !has(d.colours, n) && !old.has(n) && TF.norm(hex)).map(([n, hex]) => [n, TF.norm(hex)]);
  }

  let made = { key: "", stock: null, colours: {} }; // the adjusted colours as last worked out: one change asks for them several times
  /** The colours the theme will hold: the set colours, through the adjustments when any are on, with those of Bitwig's they change. Not for changing. */
  function colours() {
    if (isNeutral(doc.adjust)) return doc.colours;
    const key = JSON.stringify([doc.adjust, doc.colours]);
    if (made.key === key && made.stock === S.stock) return made.colours;
    const out = {};
    for (const [name, hex] of Object.entries(doc.colours)) {
      try { out[name] = C.transform({ name, color: F.parseColor(hex) }, doc.adjust, S.stock[name] || undefined); } catch (e) { out[name] = hex; }
    }
    if (bitwigsToo()) for (const [name, hex] of unset(doc)) {
      const to = TF.norm(C.transform({ name, color: F.parseColor(hex) }, doc.adjust, hex));
      if (to && to !== hex) out[name] = to;
    }
    made = { key, stock: S.stock, colours: out };
    return out;
  }

  /** Makes the adjusted colours the set colours and the adjustments neutral (inside an edit). The tick stays as it was used. */
  function bake(d) {
    if (isNeutral(d.adjust)) return;
    if (bitwigsToo(d)) d.adjust.bitwigs = true;
    d.colours = { ...colours() };
    d.adjust = slidersBack(d.adjust);
  }

  /** A colour as Bitwig shows it: the theme's, else what the key falls back to, else Bitwig's own. */
  function resolve(name, cs = colours()) {
    const old = Object.entries(K.oldNames).find(([o, n]) => n === name && !K.oldAndOwn.has(o) && has(cs, o));
    if (has(cs, name)) return cs[name];
    if (old) return cs[old[0]];
    if (K.fallsBackTo[name]) return resolve(K.fallsBackTo[name], cs);
    return S.stock[name] || null;
  }

  const css = (hex) => { try { const c = F.parseColor(hex); return `rgba(${c.r},${c.g},${c.b},${(c.a / 255).toFixed(3)})`; } catch (e) { return "transparent"; } };

  // ---------- the files ----------

  const bteText = () => TF.bte.write(S.saved.bte, colours(), doc.gradient);
  const ifaceText = () => TF.props.write(S.saved.iface, doc.iface);
  const contrastText = () => TF.props.write(S.saved.contrast, doc.contrast);
  const docKey = (d) => JSON.stringify({ c: d === doc ? colours() : d.colours, g: d.gradient, i: d.iface, k: d.contrast, a: assets.key(d) });
  const dirty = () => !!S.savedDoc && docKey(doc) !== S.savedDoc;
  EC.unsaved = () => EC.asking() || dirty(); // the Designer window asks before it opens another theme over unsaved changes (Editor Server's window.js)
  /** The colours as last saved, by name. */
  const savedColours = () => (S.savedDoc ? JSON.parse(S.savedDoc).c : {});
  const dirtyColours = () => !!S.savedDoc && JSON.stringify({ c: colours(), g: doc.gradient }) !== JSON.stringify({ c: JSON.parse(S.savedDoc).c, g: JSON.parse(S.savedDoc).g });
  const dirtyContrast = () => !!S.savedDoc && JSON.stringify(doc.contrast) !== JSON.stringify(TF.props.read(S.saved.contrast).values);

  /** The files of S.theme, just read (its fonts and overlays from S.theme itself). */
  function load(bte, iface, contrast) {
    S.saved = { bte: bte || "", iface: iface || "", contrast: contrast || "", fonts: (S.theme && S.theme.fonts) || "" };
    let read;
    try { read = TF.bte.read(S.saved.bte); } catch (e) { read = { colours: {}, gradient: null, invalid: [{ line: 0, text: e.message }], json: false }; }
    S.readProblems = read.invalid;
    S.fromJson = read.json;
    doc = { colours: read.colours, gradient: read.gradient, adjust: neutral(), iface: TF.props.read(S.saved.iface).values, contrast: TF.props.read(S.saved.contrast).values, ...assets.open(S.theme) };
    S.savedDoc = docKey(doc);
    ed.history.clear();
    lastSent = { bte: null, iface: {}, bars: false, contrast: null };
  }

  // ---------- the server ----------

  const api = EC.api;
  async function getJson(path) {
    const r = await api.get(path);
    if (!r.ok) throw new Error((r.json && r.json.error) || "HTTP " + r.status);
    return r.json;
  }
  async function postJson(path, body) {
    const r = await api.post(path, body || {});
    if (!r.ok) throw new Error((r.json && r.json.error) || "HTTP " + r.status);
    return r.json;
  }
  const entry = (name) => !!(S.info && S.info.entry_points && S.info.entry_points[name]);
  /** A font set, an icon set or both: a folder without a .bte, so without colours. */
  const isSet = () => S.server && !!S.theme && !S.theme.bte_path;
  const isActive = () => !!(S.theme && S.info && S.theme.name === S.info.active);
  const canLive = () => S.server && S.live && isActive();

  async function refreshInfo() { S.info = await getJson("state"); }
  /** Bitwig's Contrast rows and their values now (Framework: Themes 0.18 and later). */
  async function refreshContrast() {
    if (!S.server || !entry("contrast")) { S.contrastRows = null; return; }
    try { S.contrastRows = (await postJson("contrast")).contrast; } catch (e) { S.contrastRows = null; }
  }
  /** The Contrast rows: the running Bitwig's, else the editor's own list. */
  // Bitwig's rows in the Contrast page's order (K.contrast), whatever order Framework: Themes lists them in
  const contrastRows = () => !S.contrastRows ? K.contrast
    : [...S.contrastRows].sort((a, b) => contrastOrder(a.key) - contrastOrder(b.key));
  const contrastOrder = (key) => { const i = K.contrast.findIndex((x) => x.key === key); return i < 0 ? K.contrast.length : i; };

  async function loadStock() {
    if (S.server) {
      try {
        const c = (await getJson("colours")).colours;
        if (c) { S.stock = c; S.stockFrom = "bitwig"; return; }
      } catch (e) { /* fall back */ }
    }
    const core = EC.defaultTheme && EC.defaultTheme.colors;
    if (core) {
      S.stock = {};
      for (const [n, v] of Object.entries(core)) { const h = TF.norm(v); if (h) S.stock[n] = h; }
      S.stockFrom = "core";
    }
  }

  async function openTheme(name) {
    const t = await getJson("theme?name=" + encodeURIComponent(name));
    await EC.answered();
    S.theme = t;
    load(t.bte, t.interface, t.contrast);
    await refreshContrast();
    if (isSet()) { // on the tab of what it holds
      const holds = { fonts: typeof t.fonts === "string", icons: Object.keys(t.overlay_files || {}).length > 0 };
      if (!holds[ed.side]) ed.setSide(holds.fonts ? "fonts" : "icons");
    }
    if (t.writable === false) say(t.name + "'s files can't be written here. Edit away, then use Save as… to keep your changes as a new theme.");
    ed.select(ed.jsonShown() ? ed.JSON_PATH : []);
  }

  // ---------- live in Bitwig ----------

  let lastSent = { bte: null, iface: {}, bars: false, contrast: null }, sendTimer = null, sending = false, again = false;

  /** What Interface should show now: the keys whose value differs from the saved file. */
  function ifacePreview() {
    const saved = TF.props.read(S.saved.iface).values, want = {};
    const keys = new Set([...Object.keys(saved), ...Object.keys(doc.iface)]);
    for (const k of keys) {
      if (k === "bars") continue;
      if (saved[k] === doc.iface[k]) continue;
      want[k] = has(doc.iface, k) ? doc.iface[k] : bitwigDefault(k);
    }
    return want;
  }
  function bitwigDefault(key) {
    const spec = K.iface.find((x) => x.key === key);
    if (spec && spec.type === "side") return spec.bitwig;
    return { "radius.scale": "1", "pill.max-height": "0", "pill.roundness": "0.8", "outlines.header": "true", "outlines.main": "true", "outlines.footer": "true" }[key] ?? null;
  }

  function schedule() {
    if (!canLive()) return;
    clearTimeout(sendTimer);
    sendTimer = setTimeout(send, 120);
  }
  async function send() {
    if (sending) { again = true; return; }
    sending = true;
    try {
      const body = {};
      const bte = bteText();
      if (entry("preview") && bte !== lastSent.bte && (lastSent.bte !== null || dirtyColours())) body.bte = bte;
      const want = ifacePreview(), changedKeys = {};
      for (const [k, v] of Object.entries(want)) if (lastSent.iface[k] !== v) changedKeys[k] = v;
      for (const k of Object.keys(lastSent.iface)) if (!has(want, k)) changedKeys[k] = null;
      if (Object.keys(changedKeys).length) body.interface = changedKeys;
      const savedBars = TF.props.read(S.saved.iface).values.bars, bars = doc.iface.bars;
      if (bars !== savedBars) { if (lastSent.bars !== (bars || "header, main, footer")) body.bars = bars || "header, main, footer"; }
      else if (lastSent.bars) body.bars = null;
      const ct = contrastText();
      if (entry("contrast") && !S.theme.lone && ct !== lastSent.contrast && (lastSent.contrast !== null || dirtyContrast())) body.contrast = ct;
      if (!Object.keys(body).length) return;
      await postJson("preview", body);
      if (has(body, "contrast")) { lastSent.contrast = body.contrast; refreshContrast().then(showContrastNow); }
      if (has(body, "bte")) lastSent.bte = body.bte;
      if (body.interface) lastSent.iface = want;
      if (has(body, "bars")) lastSent.bars = body.bars || false;
    } catch (e) {
      say("Live preview: " + e.message, "error");
    } finally {
      sending = false;
      if (again) { again = false; send(); }
    }
  }

  async function revert() {
    if (!S.server) return;
    try { await postJson("revert"); } catch (e) { /* the page is going */ }
    lastSent = { bte: null, iface: {}, bars: false, contrast: null };
    await refreshContrast();
  }

  // ---------- actions ----------

  async function save() {
    if (!S.theme && S.server) return;
    if (!S.server) return download();
    if (S.theme.writable === false) return say(S.theme.name + "'s files can't be written here: use Save as… to keep your changes as a new theme.", "refused");
    let parts;
    try {
      if (S.theme.lone && (assets.dirtyFonts() || assets.dirtyIcons())) { // fonts and icons need a folder: the theme moves into one of its name first, and stays the chosen one
        await postJson("convert", { name: S.theme.name });
        await refreshInfo();
        S.theme = await getJson("theme?name=" + encodeURIComponent(S.theme.name));
      }
      parts = await assets.parts();
    } catch (e) { say("Not saved: " + e.message, "error"); return render(); }
    if (S.theme.lone && (dirtyIface() || dirtyContrast())) return say("Turn this theme into a folder first (Make it a folder, with the theme's own entry selected): interface.properties and contrast.properties need one.", "refused");
    const body = { name: S.theme.name, ...parts };
    if (S.theme.bte_path) body.bte = bteText();
    if (!S.theme.lone) { body.interface = ifaceText(); body.contrast = contrastText(); }
    try {
      const r = await postJson("save", body);
      S.saved = { bte: body.bte ?? S.saved.bte, iface: body.interface ?? S.saved.iface, contrast: body.contrast ?? S.saved.contrast, fonts: body.fonts ?? S.saved.fonts };
      assets.done();
      bake(doc);
      S.savedDoc = docKey(doc);
      lastSent = { bte: null, iface: {}, bars: false, contrast: null };
      const restart = [has(parts, "fonts") && "fonts", (parts.files || []).concat((parts.remove || []).map((path) => ({ path }))).some((f) => f.path.startsWith("overlays/")) && "icons"].filter(Boolean).join(" and ");
      const later = restart ? " The " + restart + " show after Bitwig restarts." : "";
      say((isSet() ? "Saved. Bitwig uses it where it is chosen under Fonts or Icons and images in Settings > Appearance." : r.applied ? "Saved; Bitwig shows the saved theme." : isActive()
        ? "Saved. This Framework: Themes can't re-read it by itself: choose the theme again in Settings > Appearance to see it."
        : "Saved. It shows in Bitwig when it is the chosen theme.") + later, "done");
      await refreshInfo();
      await refreshContrast();
    } catch (e) {
      say("Not saved: " + e.message, "error");
    }
    render();
  }
  const dirtyIface = () => S.savedDoc && JSON.stringify(doc.iface) !== JSON.stringify(TF.props.read(S.saved.iface).values);

  /** Asks before unsaved changes are lost: true when there are none, or they may go. then: what happens next ("Open B"). */
  const mayLose = async (then) => !dirty() || !!(await EC.ask([(S.theme ? `"${S.theme.name}"` : "This theme") + ` has unsaved changes. ${then} and lose them?`], [["Discard Changes", "The unsaved changes are lost", true]]));

  async function revertAll() {
    if (!S.theme && S.server) return;
    if (!(await mayLose("Go back to the last save"))) return;
    await revert();
    if (S.server) await openTheme(S.theme.name); else { load(S.saved.bte, S.saved.iface, S.saved.contrast); ed.select([]); }
    say("Back to the saved theme.");
  }

  /**
   * Picking a theme in the list makes it Bitwig's theme and opens it, so what you edit is always live in Bitwig.
   * "" picks Original: there is nothing to edit, so the New theme dialog comes up. Unsaved changes are
   * thrown away (after asking), as before.
   */
  async function switchTheme(name) {
    if (!(await mayLose(name ? `Open "${name}"` : "Switch to Original"))) return;
    await revert();
    try {
      await postJson("choose", { name });
    } catch (e) {
      say(e.message, "error");
    }
    await refreshInfo();
    await refreshContrast();
    if (!name) {
      S.theme = null;
      load("", "", "");
      say("Bitwig shows its own look (Original). Name a new theme to start from it, or choose a theme beside the logo.");
      ed.select([]);
      newTheme(false);
      return;
    }
    await openTheme(name);
  }

  /** A font or icon set opened: it has no colours to choose as Bitwig's theme, so that stays as it is. */
  async function openSet(name) {
    if (!(await mayLose(`Open "${name}"`))) return;
    await revert();
    try { await openTheme(name); } catch (e) { say(e.message, "error"); }
  }

  async function useInBitwig() {
    try {
      await postJson("choose", { name: S.theme.name });
      await refreshInfo();
      await refreshContrast();
      say(S.theme.name + " is now Bitwig's theme.", "done");
      lastSent = { bte: null, iface: {}, bars: false, contrast: null };
      schedule();
    } catch (e) { say(e.message, "error"); }
    render();
  }

  async function makeFolder() {
    try {
      const r = await postJson("convert", { name: S.theme.name });
      await refreshInfo();
      const keep = doc;
      await openTheme(S.theme.name);
      doc = keep; // the unsaved changes stay
      say("Moved into its own folder: " + r.folder, "done");
      render();
      schedule();
    } catch (e) { say(e.message, "error"); }
  }

  /**
   * The New theme dialog (a theme starting from Bitwig's own look) and Save as (the edits so far, as a new theme). The new theme becomes Bitwig's theme and the one being edited. The dialog stays
   * open until the theme is made: a missing or taken name, or an error, is said in it, and the theme being
   * edited stays open, and live, meanwhile.
   */
  function newTheme(saveAs) {
    const d = $("new-dialog"), name = $("new-name"), msg = $("new-msg"), ok = $("new-ok");
    $("new-title").textContent = saveAs ? "Save as" : "New theme";
    ok.textContent = saveAs ? "Save" : "Create";
    name.value = saveAs && S.theme ? S.theme.name + " copy" : "";
    $("new-in").innerHTML = (S.info.folders || []).map((f) => `<option>${esc(f)}</option>`).join("");
    const noFolder = !(S.info.folders || []).length;
    const tell = (t) => { msg.textContent = t; msg.className = t ? "te-warn" : "muted"; };
    const taken = (n) => (S.info.themes || []).some((t) => t.name.toLowerCase() === n.toLowerCase());
    const takenText = (n) => "There is already a theme called " + n + ". Choose another name.";
    tell(noFolder ? "No theme folder: add one in Settings > Appearance > Theme folders." : "");
    ok.disabled = noFolder;
    name.oninput = () => { const n = name.value.trim(); tell(n && taken(n) ? takenText(n) : ""); };
    name.onkeydown = (e) => { if (e.key === "Enter") { e.preventDefault(); ok.click(); } };
    d.onclose = null;
    ok.onclick = async (e) => {
      e.preventDefault();
      const n = name.value.trim();
      if (!n) { tell("Give the theme a name."); name.focus(); return; }
      if (taken(n)) { tell(takenText(n)); name.focus(); return; }
      if (!saveAs && S.theme && !(await mayLose(`Create "${n}"`))) return; // New opens another theme
      ok.disabled = true;
      try {
        const from = saveAs && S.theme && !S.theme.lone ? S.theme.name : null, parts = saveAs && (from || assets.dirtyFonts() || assets.dirtyIcons()) ? await assets.parts(from || S.theme.name) : {};
        const r = await postJson("create", { name: n, in: $("new-in").value, bte: saveAs ? bteText() : "", interface: saveAs ? ifaceText() : "", contrast: saveAs ? contrastText() : "" });
        if ((parts.fonts || "").trim() || parts.files) await postJson("save", { name: n, ...parts });
        d.close();
        await refreshInfo();
        await revert();
        await openTheme(n);
        say((saveAs ? "Saved as " : "Created ") + n + " in " + r.folder + (r.chosen ? "; it is now Bitwig's theme." : "."), "done");
        render();
        schedule();
      } catch (err) {
        tell(err.message);
        name.focus();
      } finally {
        ok.disabled = noFolder;
      }
    };
    d.showModal();
    name.focus();
  }

  // offline: a file from the computer, and Download
  function openFile(name, text) {
    S.theme = { name: name.replace(/\.(bte|json)$/i, ""), lone: true, bte_path: name, active: false };
    load(text, "", "");
    say("Opened " + name + (S.fromJson ? " (a JSON theme: saved as .bte)" : "") + ".");
    ed.select([]);
  }
  function download() {
    const a = document.createElement("a");
    a.href = URL.createObjectURL(new Blob([bteText()], { type: "text/plain" }));
    a.download = (S.theme ? S.theme.name : "theme") + ".bte";
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 1000);
  }

  // ---------- the page: the shared editor core's frame (editor.js there), with this designer's parts ----------

  const KINDS = { colour: "colours", key: "interface", frame: "interface", contrast: "contrast", font: "fonts", icon: "icons" }; // a selection's kind: the tab it is on
  /** What is selected: {kind: "colour" | "key" | "frame" | "contrast" | "font" | "icon", name}, or null (the theme itself). */
  const sel = () => (has(KINDS, ed.sel[0]) ? { kind: ed.sel[0], name: ed.sel[1] } : null);

  /** A message: shown briefly, then in the messages drawer. level: "notice", "done", "refused", "error". */
  const say = (text, level) => ed.toast(text, { level });
  const render = () => ed.renderAll();

  /** A change to the document (fn gets it): one undo step, or one per visit to the field `fieldId`. Shown in Bitwig. */
  function edit(fn, fieldId) {
    if (fieldId) ed.fieldEdit(fieldId, () => { fn(doc); });
    else ed.edit(() => { fn(doc); });
    schedule();
  }
  /** The field left or its slider let go: the next change is a step of its own, and the Inspector shows what was kept. */
  function settled() { ed.endField(); ed.renderInspector(); }

  const readOnly = () => S.server && !!S.theme && S.theme.writable === false;
  const none = () => S.server && !S.theme;

  /** File: the other designers' entries; without Bitwig, files from the computer instead of themes. */
  function fileMenu() {
    return [
      ["New\u2026", () => (S.server ? newTheme(false) : newFile()), "A new theme, starting from Bitwig's own look", { disabled: S.server && !S.info }],
      S.server ? ["Open", () => {}, "Open another theme, which becomes Bitwig's theme", { sub: openMenu }]
        : ["Open\u2026", () => ed.chooseFiles(), "Open a theme file from the computer"],
      [S.server ? "Save" : "Download .bte", save, readOnly() ? "This theme's files can't be written: use Save as\u2026" : S.server ? "Write the theme's files" : "Save the theme as a file", { group: "Theme", hint: "Ctrl+S", disabled: none() || readOnly() }],
      ...(S.server ? [["Save as\u2026", () => newTheme(true), "Save these edits as a new theme, which becomes Bitwig's theme", { group: "Theme", disabled: none() || isSet() }]] : []),
      ["Revert", revertAll, "Back to the saved theme", { group: "Theme", disabled: none() || !dirty() }],
      ["Undo", () => ed.undo(), "", { group: "Edit", hint: "Ctrl+Z", disabled: !ed.history.canUndo }],
      ["Redo", () => ed.redo(), "", { group: "Edit", hint: "Ctrl+Y", disabled: !ed.history.canRedo }],
      ["Help", () => ThemeHelp.open(), "What the Interface keys and Contrast settings do", { group: "Help" }],
    ];
  }
  function openMenu() {
    const themes = (S.info && S.info.themes) || [];
    if (!themes.length) return [["No themes yet", () => {}, "", { disabled: true }]];
    return themeEntries(() => "");
  }
  /** The themes, then the font and icon sets. hint(theme): the text beside a theme. */
  function themeEntries(hint) {
    const all = (S.info && S.info.themes) || [], on = (t) => !!S.theme && t.name === S.theme.name;
    const what = (t) => (t.fonts === "true" && t.overlays ? "fonts and icons" : t.overlays ? "icons" : "fonts");
    return all.filter((t) => t.bte).map((t) => [t.name, () => { if (!on(t)) switchTheme(t.name); }, "Edit this theme, which becomes Bitwig's theme", { group: "Themes", checked: on(t), hint: hint(t) }])
      .concat(all.filter((t) => !t.bte).map((t) => [t.name, () => { if (!on(t)) openSet(t.name); }, "Edit this set of " + what(t) + ". Bitwig's theme stays as it is", { group: "Font and icon sets", checked: on(t), hint: what(t) }]));
  }
  /** The name beside the logo: the theme to edit. Original makes Bitwig show its own look and asks for a new theme. */
  function themeMenu() {
    if (!S.server) return fileMenu().slice(0, 2);
    const active = S.info ? S.info.active : null, its = (name) => (name === active ? "Bitwig's theme" : "");
    return [["Original", () => switchTheme(""), "Bitwig's own look. Choosing it asks for a new theme to edit", { checked: !S.theme, hint: its("") || "Bitwig's own look" }]]
      .concat(themeEntries((t) => its(t.name)));
  }
  /** Without Bitwig: an empty theme, named when it is downloaded. */
  async function newFile() {
    if (!(await mayLose("Start a new theme"))) return;
    S.theme = null;
    load("", "", "");
    say("A new theme, starting from Bitwig's own colours.");
    ed.select([]);
  }

  // The Fonts and Icons tabs
  const assets = window.ThemeAssets({
    S, answered: EC.answered, get doc() { return doc; }, get ed() { return ed; }, edit, settled, say, render, postJson, getJson,
    mark: (...a) => mark(...a), card: (...a) => card(...a), actions: (...a) => actions(...a), slider: (...a) => slider(...a), still: (...a) => still(...a), warn: (...a) => warn(...a),
  });

  // The View chooser over the canvas, as Designer: Grid's: which part of Bitwig the picture shows
  const viewSelect = Object.assign(document.createElement("select"), { id: "te-view" });
  const viewPick = EC.labelled("View", viewSelect, "The part of Bitwig's window the picture shows", "te-view-picker");
  const viewText = el("span", "muted");
  viewText.id = "te-view-text";
  viewSelect.addEventListener("change", () => { if (picture) picture.show(viewSelect.value); });

  const target = {
    id: "theme-editor",
    title: "Designer: Themes",
    docName: () => (S.theme ? S.theme.name : S.server ? "Original" : "New theme"),
    docMenu: themeMenu,
    tools: [
      { id: "m-file", text: "File", title: "New, open, save, revert, undo", menu: fileMenu },
      "|", "zoom", ">", "saved", "messages", "mode",
      { id: "b-save", text: SERVED ? "Save" : "Download .bte", primary: true, on: () => save() },
    ],
    canvasBar: [viewPick, assets.folderPick, viewText],
    show: [],
    zoom: { values: [0.25, 0.33, 0.4, 0.5, 0.6, 0.75, 1, 1.25, 1.5, 2].map((z) => [z, Math.round(z * 100) + "%"]), initial: 0.5, title: "The picture's size: 100% is Bitwig's own. Ctrl+wheel over it zooms too", wheel: true,
      buttons: { fit: () => ed.surface.follow() }, follow: pictureFit },
    sideTabs: [["colours", "Colours", "The theme's colours"], ["interface", "Interface", "Bars, sides and shapes: Framework: Interface's keys"], ["contrast", "Contrast", "Bitwig's Contrast settings"],
      ["fonts", "Fonts", "A font and a size for each of Bitwig's font families (needs restart)"], ["icons", "Icons", "Icons and images in place of Bitwig's (needs restart)"]],
    outlineFilter: {
      hint: "Search",
      choices: (side) => (side === "colours" ? [["all", "All"], ["set", "Set by the theme"], ["unset", "Not set"], ["patchbay", "Patchbay keys"], ["changed", "Not saved"]]
        : side === "interface" ? [["all", "All"], ["set", "Set by the theme"], ["frames", "Frame styles"]]
        : side === "icons" ? [["all", "All"], ["set", "Replaced by the theme"], ["changed", "Not saved"]] : []),
    },
    deselects: true,
    source: { kind: "text", name: "Text", badge: "the theme's files", about: "The theme's files as Save writes them, shown in the canvas area. Edit them there and press Apply edited text. Select anything else, or press Esc, to go back.", build: buildText, render: renderText },
    previewNote: "Preview: the picture without the editor's marks.",
    files: { accept: ".bte,.json,text/plain,application/json", hint: "Drop a theme file to open it, or a font or icon for the one selected", open: openFiles, raw: (list) => S.server && list.length === 1 && !/\.(bte|json)$/i.test(list[0].name) && assets.dropped(sel(), list[0]) },

    doc: () => doc,
    setDoc(d) { doc = d; schedule(); }, // undone or redone: shown in Bitwig too
    dirty,
    saved: () => ({}), // the theme's files hold the work
    restore() {},
    exists: (path) => !path.length || (path.length === 2 && has(KINDS, path[0])),
    selected() { const s = sel(); if (s && ed.side !== KINDS[s.kind]) ed.setSide(KINDS[s.kind]); },
    up() { if (!ed.sel.length || document.querySelector("dialog[open]")) return false; ed.select([]); },
    save: () => { save(); },

    outline, problems, noProblems: () => "No problems.",
    renderTop() {
      for (const b of document.querySelectorAll(".side-tabs [data-side]")) b.hidden = ["fonts", "icons"].includes(b.dataset.side) ? !S.server : isSet(); // a set has no colours; without Bitwig there is one .bte file
      const b = $("b-save");
      b.disabled = none() || readOnly();
      b.title = readOnly() ? "This theme's files can't be written: use File > Save as\u2026" : S.server ? "Write the theme's files (Ctrl+S)" : "Save the theme as a file";
    },
    renderPreview,
    inspect,
  };

  function openFiles(list) {
    if (!list.length) return;
    if (S.server) return say("Put the file in a theme folder to edit it here (Settings > Appearance > Theme folders).", "refused");
    openFile(list[0][0], list[0][1]);
  }

  // ---------- the left pane ----------

  function colourNames() {
    const names = new Set(Object.keys(S.stock));
    for (const x of K.extra) names.add(x.name);
    for (const n of Object.keys(doc.colours)) names.add(n);
    return [...names].sort((a, b) => a.localeCompare(b, undefined, { numeric: true, sensitivity: "base" }));
  }

  /** A row's dot: what the theme sets, and what isn't saved yet. */
  const mark = (set, unsaved) => (unsaved ? ["unsaved", set ? "Set by the theme, not saved yet" : "No longer set, not saved yet"] : set ? ["set", "Set by the theme"] : null);

  /** target.outline: the theme, then what the tab lists, in groups that fold. `q` the search, `which` the choice beside it. */
  function outline(q, which) {
    const open = !!q || (!!which && which !== "all");
    const groups = ed.side === "colours" ? listColours(q, which) : ed.side === "interface" ? listInterface(q, which) : ed.side === "contrast" ? listContrast() : assets.list(ed.side, q, which);
    const rows = groups.filter((g) => g.kids.length).map((g) => ({ path: ["#group", g.id], name: g.name, badge: String(g.kids.length), title: g.title || g.name, heading: true, open, shut: g.shut, mark: g.mark, kids: g.kids }));
    return { rows: [{ path: [], kind: "theme", name: target.docName(), title: isSet() ? "The set: its folder" : "The theme: its folder, and every colour at once" }].concat(rows), note: rows.length ? "" : "Nothing matches." };
  }

  function listColours(q, which) {
    const cs = colours(), savedC = savedColours();
    const names = colourNames().filter((n) => {
      if (q && !n.toLowerCase().includes(q) && !(cs[n] || "").toLowerCase().includes(q)) return false;
      if (which === "set") return has(cs, n);
      if (which === "unset") return !has(cs, n);
      if (which === "patchbay") return extraByName.has(n);
      if (which === "changed") return cs[n] !== savedC[n];
      return true;
    });
    const row = (n) => {
      const set = has(cs, n), value = set ? cs[n] : resolve(n, cs), unsaved = cs[n] !== savedC[n], shown = painted(n, cs);
      return { path: ["colour", n], name: n, badge: set ? cs[n] : "", swatch: shown ? css(shown) : null, dim: !set, mark: mark(set, unsaved),
        title: set ? n + ": " + cs[n] + (unsaved ? " (not saved)" : "") : n + ": Bitwig's" + (value ? " " + value : "") };
    };
    return [["patchbay", "Patchbay keys", (n) => extraByName.has(n), "Colours Framework: Themes adds to Bitwig's"], ["bitwig", "Bitwig's colours", (n) => has(S.stock, n) && !extraByName.has(n)],
      ["others", "Not Bitwig's", (n) => !has(S.stock, n) && !extraByName.has(n), "Names the theme sets that this Bitwig doesn't have"]]
      .map(([id, name, test, title]) => ({ id, name, title, kids: names.filter(test).map(row) }));
  }

  function listInterface(q, which) {
    const v = doc.iface, saved = TF.props.read(S.saved.iface).values;
    const row = (kind, name, label, keys, value) => ({ path: [kind, name], name: label, badge: value === undefined ? "" : value, dim: value === undefined, mark: mark(value !== undefined, keys.some((k) => v[k] !== saved[k])), title: kind === "key" ? label + " (" + name + ")" : label });
    const matches = (name, label) => !q || label.toLowerCase().includes(q) || name.toLowerCase().includes(q);
    const keys = which === "frames" ? [] : K.iface.filter((k) => matches(k.key, k.label) && (which !== "set" || has(v, k.key))).map((k) => row("key", k.key, k.label, [k.key], v[k.key]));
    const frames = K.frameStyles.filter((s) => matches(s, s)).map((s) => {
      const rk = "frame." + s + ".radius", ck = "frame." + s + ".corners", r = v[rk], c = v[ck];
      return row("frame", s, s, [rk, ck], r === undefined && c === undefined ? undefined : [r !== undefined ? r : "", c !== undefined ? "(" + c + ")" : ""].join(" ").trim());
    }).filter((x) => which !== "set" || !x.dim);
    return [{ id: "keys", name: "Bars, sides and shapes", kids: keys }, { id: "frames", name: "Frame styles", title: "The shape of each of Bitwig's frame styles", kids: frames }];
  }

  /** A Contrast value as the editor shows it: "60", "Black"; undefined when not set. */
  const contrastShown = (spec, v) => v === undefined ? undefined : spec.type === "colour" ? (String(v).toLowerCase() === "white" ? "White" : String(v).toLowerCase() === "black" ? "Black" : v) : v;
  const contrastDefault = (spec) => spec.type === "colour" ? (spec.default === "white" ? "White" : "Black") : String(spec.default);
  const contrastNow = (spec) => { const r = S.contrastRows && S.contrastRows.find((x) => x.key === spec.key); return r && r.now !== null && r.now !== undefined ? contrastShown(spec, r.now) : null; };

  function listContrast() {
    const saved = TF.props.read(S.saved.contrast).values;
    return [{ id: "contrast", name: "Contrast", title: "Settings > User Interface > Contrast", kids: contrastRows().map((spec) => {
      const v = doc.contrast[spec.key], unsaved = v !== saved[spec.key];
      return { path: ["contrast", spec.key], name: spec.label, badge: v === undefined ? "" : String(contrastShown(spec, v)), dim: v === undefined, mark: mark(v !== undefined, unsaved), title: spec.label + (v === undefined ? ": not set (stays as it is)" : "") + (unsaved ? " (not saved)" : "") };
    }) }];
  }

  // ---------- the canvas ----------

  let picture = null;
  const ifaceMode = () => (S.info && S.info.interface_options) || null;

  /** The zoom at which the whole picture is in view, never over Bitwig's own size. */
  function pictureFit() {
    const s = $("stage"), cs = getComputedStyle(s), P = ThemePicture;
    const w = s.clientWidth - parseFloat(cs.paddingLeft) - parseFloat(cs.paddingRight), h = s.clientHeight - parseFloat(cs.paddingTop) - parseFloat(cs.paddingBottom) - $("stage-note").offsetHeight - 8;
    return Math.max(0.15, Math.min(1, Math.floor(Math.min(w / P.W, h / P.H) * 200) / 200));
  }

  /** The View chooser shows the picture's scene, and the scenes there are now. */
  function renderView() {
    const list = picture.scenes(), text = JSON.stringify(list);
    if (viewSelect.dataset.list !== text) {
      viewSelect.dataset.list = text;
      viewSelect.innerHTML = "";
      for (const s of list) viewSelect.add(new Option(s.title + (s.list ? " (list)" : ""), s.id));
    }
    viewSelect.value = picture.current;
  }

  /** The five Contrast settings the picture is drawn with: the theme's, else what Bitwig has now, else Bitwig's defaults. */
  function contrastValues() {
    const CT = ThemePictureContrast, out = {};
    for (const spec of K.contrast) {
      const r = S.contrastRows && S.contrastRows.find((x) => x.key === spec.key);
      out[spec.key] = CT.read(spec.key, doc.contrast[spec.key]) ?? CT.read(spec.key, r && r.now) ?? CT.defaults[spec.key];
    }
    return out;
  }
  let contrastDrawn = ""; // the settings the picture has

  /** The Interface key the picture marks: the one selected, "frame.<style>" for a frame style. */
  const keyShown = (s) => (s && s.kind === "key" ? s.name : s && s.kind === "frame" ? "frame." + s.name : null);
  const keyLabels = Object.fromEntries(K.iface.map((k) => [k.key, k.label]));
  /** A click in the picture: the colour or Interface key there, or null. */
  function picked(name) {
    if (ed.preview) return;
    if (ed.side === "contrast") ed.select(["contrast", "timeline_background"]);
    else if (!name) ed.select([]);
    else ed.pick([ed.side === "interface" ? "key" : "colour", name], {});
  }

  function renderPreview() {
    const keys = ed.side === "interface", colour = keys || ed.side === "colours" || ed.side === "contrast", box = $("preview"), stage = $("stage"), s = sel();
    viewPick.hidden = !colour;
    const zoomer = document.querySelector(".zoomer"); // the fonts and icons aren't a picture
    zoomer.hidden = zoomer.previousElementSibling.hidden = !colour;
    assets.folderPick.hidden = ed.side !== "icons";
    viewText.textContent = { fonts: "The theme's fonts beside Bitwig's (needs restart)", icons: "(needs restart)" }[ed.side] || "";
    if (colour) {
      if (!picture || !box.querySelector(".pc-scene")) {
        box.innerHTML = "";
        const host = el("div", "te-picture");
        box.append(host);
        picture = ThemePicture.create(host, picked, () => { if (picture) renderView(); });
      }
      const cs = colours(), rows = ed.side === "contrast", contrast = contrastValues();
      contrastDrawn = JSON.stringify(contrast);
      picture.scale(ed.surface.zoom);
      picture.update((n) => { const h = resolve(n, cs); return h ? css(h) : null; }, !ed.preview && s && s.kind === "colour" ? s.name : null, { gradient: doc.gradient !== false, names: colourNames(),
        contrast, rows, iface: doc.iface, parts: keys, key: ed.preview ? null : keyShown(s), labels: keyLabels, mark: !ed.preview && rows && s && K.contrast.some((x) => x.key === s.name && x.where === "timeline") ? "timeline" : null });
      renderView();
      const custom = ifaceMode() === "custom" && Object.keys(doc.iface).length > 0;
      ed.surface.note((rows ? "Bitwig's window with these Contrast settings, drawn by this editor. " : keys ? "Bitwig's window with this theme's bars, sides and shapes, drawn by this editor. Click a part to select its key. " : "Bitwig's window, drawn by this editor. Click anything to pick its colour. ")
        + (custom ? "Appearance options is Custom: Bitwig shows the user's bars, sides and shapes instead of the theme's." : canLive() ? "Bitwig shows the real thing as you edit." : "Bitwig is the real preview."));
      return;
    }
    picture = null;
    ed.surface.note("");
    const top = stage.scrollTop;
    box.innerHTML = "";
    assets.canvas(ed.side, box, s);
    const on = box.querySelector(".ic-tile.on"), key = JSON.stringify(s);
    if (on && S.stageScrollFor !== key) on.scrollIntoView({ block: "nearest" }); else stage.scrollTop = top;
    S.stageScrollFor = key;
  }
  function card(box, cls, html) {
    const c = el("div", "te-card" + cls);
    c.innerHTML = html;
    const b = c.querySelector(".te-folder");
    if (b) b.addEventListener("click", makeFolder);
    box.append(c);
    return c;
  }

  // ---------- inspector ----------

  const still = (text, cls) => el("span", "te-still" + (cls ? " " + cls : ""), text);
  const warn = (text) => el("div", "help te-warn", text);
  /** The selected item's actions, at the top: [text, fn, title] each, null or false for none. */
  function actions(box, list) {
    const row = el("div", "node-tools");
    for (const a of list) if (a) row.append(EC.button(a[0], a[1], a[2]));
    if (row.children.length) box.append(row);
  }
  /** A slider: `on` gets its value as it moves; filled from `neutral` (without it, from its low end). */
  function slider(min, max, value, on, neutral) {
    const r = ed.fields.slider(min, max, value, neutral);
    r.addEventListener("input", () => on(Number(r.value)));
    r.addEventListener("change", settled);
    return r;
  }
  /** A colour for a swatch, as CSS: the theme's or Bitwig's, else what Bitwig paints where it has no named colour (measured). */
  const painted = (name, cs) => resolve(name, cs) || ThemePicture.fallback[name] || null;
  function paint(s, hex) { if (hex) { s.classList.remove("none"); s.style.setProperty("--c", css(hex)); } }
  function swatch(hex, cls) { const s = el("span", "on-swatch" + (hex ? "" : " none") + (cls ? " " + cls : "")); paint(s, hex); return s; }

  function inspect(box) {
    const s = sel();
    if (!s) return ed.side === "contrast" ? aboutContrast(box) : inspectTheme(box);
    return { colour: inspectColour, key: inspectKey, frame: inspectFrame, contrast: inspectContrast, font: assets.inspectFont, icon: assets.inspectIcon }[s.kind](box, s.name);
  }

  function inspectTheme(box) {
    const U = ed.fields;
    if (!S.theme && S.server) {
      box.append(U.section("", U.help("No theme to edit. Choose one beside the logo, or make a new one (File > New).")));
      return "Theme";
    }
    const about = [];
    if (S.theme) about.push(U.field("Name", still(S.theme.name)));
    else about.push(U.help("Open a .bte file to edit it (File > Open), or start from Bitwig's own colours. Opened by Bitwig (Edit Theme), the editor works on your themes directly."));
    if (S.server) {
      about.push(U.field("Where", still(S.theme.folder || S.theme.bte_path || "", "te-path"), "The theme's folder, or its file"));
      if (isSet()) about.push(U.field("In Bitwig", still("A set"), "Chosen under Fonts or Icons and images in Settings > Appearance, with Appearance options at Custom"));
      else about.push(U.field("In Bitwig", isActive() ? still("Bitwig's theme") : EC.button("Use it in Bitwig", useInBitwig, "Make it the Theme in Settings > Appearance"), "Only Bitwig's chosen theme can be shown live"));
      if (S.theme.lone) about.push(U.field("Kind", [still("A single .bte file"), EC.button("Make it a folder", makeFolder, "Moves the .bte into a folder of the same name, so the theme can hold its Interface and Contrast settings, fonts and icons. It keeps its name")]));
    }
    box.append(U.section("", ...about));

    if (isSet()) return "Set";
    const set = Object.keys(colours()).length;
    box.append(U.section("Colours",
      U.field("Set", still(set + (set === 1 ? " colour" : " colours")), "Bitwig's own for the rest. " + (S.stockFrom === "bitwig" ? "Colour names and Bitwig's values come from this Bitwig" : S.stockFrom === "core" ? "Colour names and values are Bitwig 6.1.4's (" + (S.server ? "this Framework: Themes can't list this Bitwig's" : "opened without Bitwig") + ")" : "Bitwig's colour names aren't available")),
      U.changed(U.select("Gradient", { get: () => (doc.gradient === null ? undefined : doc.gradient), set: (v) => { doc.gradient = v === undefined ? null : v; schedule(); } }, [[undefined, "Not set (true)"], [true, "true"], [false, "false"]], { title: "false turns off the shades Bitwig derives from a colour: the colour itself is used" }), doc.gradient !== null)));

    const A = doc.adjust;
    const row = (key, label, min, max, title) => {
      const out = el("span", "te-val", String(A[key]));
      return U.changed(U.field(label, [slider(min, max, A[key], (v) => { edit((d) => { d.adjust[key] = v; }, "adj-" + key); out.textContent = String(v); }, neutral()[key]), out], title), A[key] !== neutral()[key]);
    };
    const to = document.createElement("input");
    to.type = "color";
    to.value = A.target.slice(0, 7).toLowerCase();
    to.addEventListener("input", () => edit((d) => { d.adjust.target = to.value.toUpperCase(); }, "adj-target"));
    to.addEventListener("change", settled);
    const protect = (key, text) => ({ text, on: !!A[key], set: (on) => { doc.adjust[key] = on; schedule(); } });
    const too = { text: "Bitwig's colours too", on: bitwigsToo(), title: "The sliders and Randomise also work on Bitwig's own colours that the theme doesn't set. Each one they change becomes a colour of the theme", set: (on) => { doc.adjust.bitwigs = on; schedule(); } };
    const tools = el("div", "node-tools te-after");
    tools.append(EC.button("Keep adjustments", () => edit(bake), "Make the adjusted colours the theme's and set the sliders back"),
      EC.button("Reset sliders", () => edit((d) => { d.adjust = slidersBack(d.adjust); }), "Set the sliders back: the colours are as they were"),
      EC.button("Randomise", () => edit(randomise), "A random colour for every colour that isn't protected: the theme's and, with the tick, Bitwig's too. Alpha stays"));
    const adjust = U.section("Adjust all colours", U.field("Blend to", to, "The colour Blend amount goes towards"), row("blend", "Blend amount", 0, 100), row("originalBlend", "Blend to Bitwig's", 0, 100, "Towards Bitwig's own colours"),
      row("hue", "Hue shift", -180, 180), row("contrast", "Contrast", -100, 100), row("brightness", "Brightness", -100, 100), row("saturation", "Saturation", -100, 100),
      row("red", "Remove red", 0, 100), row("green", "Remove green", 0, 100), row("blue", "Remove blue", 0, 100),
      U.field("Protect", U.checks([protect("excludeGrays", "exact greys"), protect("excludeNames", "named colours")], "te-inline"), "Leave these out of the adjustments"), U.field("Include", U.checks([too], "te-inline")),
      ...(!bitwigsToo() && !Object.keys(doc.colours).length ? [U.help("Nothing to adjust: the theme sets no colours.")] : []), tools);
    adjust.querySelector("h3").title = "Works on the colours this theme sets and, with the tick, on Bitwig's own too. Editing one colour keeps the adjustments first";
    box.append(adjust);
    return "Theme";
  }

  function randomise(d) {
    const more = bitwigsToo(d) ? unset(d) : [];
    bake(d);
    for (const [n, hex] of more) if (!has(d.colours, n) && !C.isProtected({ name: n, color: F.parseColor(hex) }, d.adjust)) d.colours[n] = hex;
    if (more.length) d.adjust.bitwigs = true;
    const byte = () => Math.floor(Math.random() * 256);
    for (const [n, hex] of Object.entries(d.colours)) {
      const c = F.parseColor(hex);
      if (C.isProtected({ name: n, color: c }, d.adjust)) continue;
      d.colours[n] = F.toHex({ ...c, r: byte(), g: byte(), b: byte() });
    }
  }

  function inspectColour(box, name) {
    const U = ed.fields, cs = colours(), set = has(cs, name), value = set ? cs[name] : null, bitwig = S.stock[name] || null, savedC = savedColours();
    const x = extraByName.get(name), old = has(K.oldNames, name) && !K.oldAndOwn.has(name);
    const shown = value || TF.norm(painted(name, cs) || "") || "#808080", paints = !bitwig && !old ? ThemePicture.fallback[name] : null;
    const adjusted = (fn) => (d) => { if (!isNeutral(d.adjust)) bake(d); fn(d); }; // editing one colour keeps the adjustments first
    actions(box, [
      set ? ["Leave to Bitwig", () => edit(adjusted((d) => { delete d.colours[name]; })), "Take it out of the theme: Bitwig's own colour is used"]
        : ["Set in theme", () => edit(adjusted((d) => { d.colours[name] = TF.norm(shown); })), "Add it to the theme, starting from the colour shown"],
      cs[name] !== savedC[name] && ["Back to saved", () => edit(adjusted((d) => { if (has(savedC, name)) d.colours[name] = savedC[name]; else delete d.colours[name]; })), "The colour as it was last saved"],
    ]);

    let c0;
    try { c0 = F.parseColor(shown); } catch (e) { c0 = { r: 128, g: 128, b: 128, a: 255 }; }
    const setHex = (hex) => {
      const h = TF.norm(hex);
      if (!h) return false;
      edit(adjusted((d) => { d.colours[name] = h; }), "col-" + name);
      return true;
    };
    const pick = document.createElement("input");
    pick.type = "color";
    pick.value = F.toHex({ ...c0, a: 255 }, false).toLowerCase();
    const hex = document.createElement("input");
    hex.type = "text"; hex.spellcheck = false; hex.value = value || ""; hex.placeholder = "Bitwig's";
    const aOut = el("span", "te-val", String(c0.a)), sw = swatch(shown, "te-big");
    const mixed = () => { aOut.textContent = alpha.value; const a = Number(alpha.value), h = F.toHex({ ...F.parseColor(pick.value), a }, a !== 255); if (setHex(h)) { hex.value = TF.norm(h); paint(sw, h); } };
    const alpha = slider(0, 255, c0.a, mixed, 255);
    pick.addEventListener("input", mixed);
    hex.addEventListener("input", () => { hex.classList.toggle("bad", !!hex.value && !TF.norm(hex.value)); if (hex.value && setHex(hex.value)) { const p = F.parseColor(hex.value); pick.value = F.toHex({ ...p, a: 255 }, false).toLowerCase(); alpha.value = p.a; alpha.redraw(); aOut.textContent = p.a; paint(sw, hex.value); } });
    for (const i of [pick, hex]) i.addEventListener("change", settled);
    box.append(U.section("Colour", U.changed(U.field("Colour", [sw, pick], "The colour, without its alpha"), set), U.field("Hex", hex, "#RGB, #RGBA, #RRGGBB or #RRGGBBAA"), U.field("Alpha", [alpha, aOut], "255 is solid, 0 is clear")));

    const a = ThemePictureAreas.areaOf(name), sc = ThemePictureAreas.scenes.find((y) => y.id === a.scene);
    const from = U.section("Where it's used",
      U.field("Kind", still(x ? "Patchbay key \u00b7 " + x.group : old ? "Bitwig 4/5 name" : bitwig ? "Bitwig's colour" : "Not Bitwig's"), x ? "Framework: Themes adds it to Bitwig's colours" : ""),
      U.field("In the picture", still(a.id === "other" ? "Not placed" : (sc ? sc.title : a.scene) + " \u203a " + a.title + (sc && sc.list ? " (listed)" : "")), a.id === "other" ? "A name the picture doesn't know: it is under Other colours" : ""),
      U.field("Bitwig's own", [swatch(bitwig || paints, "te-big"), still(bitwig || paints || (S.stockFrom === "none" ? "unknown" : "none"), "te-mono")], paints ? "What Bitwig paints here when the theme doesn't set it: it has no named colour for it" : "The colour Bitwig uses when the theme doesn't set it"));
    if (x) from.append(U.help(x.about));
    if (K.alsoDoes[name]) from.append(U.help(K.alsoDoes[name]));
    if (old) from.append(U.help("Framework: Themes reads it as " + K.oldNames[name] + "."));
    if (!bitwig && !x && !has(K.oldNames, name)) from.append(warn("Not one of this Bitwig's colour names: Bitwig ignores it."));
    if (K.fallsBackTo[name] && !set) from.append(U.help("Not set: Bitwig uses " + K.fallsBackTo[name] + " here."));
    box.append(from);

    const also = a.keys.filter((k) => k !== name);
    if (also.length) {
      const chips = el("div", "te-also");
      for (const k of also) {
        const c = el("button", "te-chip");
        c.append(swatch(painted(k, cs)), k);
        c.title = "Pick " + k;
        c.addEventListener("click", () => ed.select(["colour", k]));
        chips.append(c);
      }
      box.append(U.section("Also in this area", chips));
    }
    return name;
  }

  const put = (o, key, value) => { if (value === undefined || value === "") delete o[key]; else o[key] = String(value); };
  /** A field's binding to one of the theme's keys (the core's fields make the edit around it). */
  const bindTo = (part, key) => ({ get: () => doc[part][key], set: (v) => { put(doc[part], key, v); schedule(); } });

  function inspectKey(box, key) {
    const U = ed.fields, spec = K.iface.find((x) => x.key === key), v = doc.iface[key];
    if (!spec) { box.append(U.section("", U.help(key + " isn't a key Interface reads."))); return key; }
    actions(box, [v !== undefined && ["Leave to Bitwig", () => edit((d) => put(d.iface, key)), "Take it out of the theme: Bitwig's own is used"]]);
    const title = spec.what + "\n\n" + spec.values;
    let f, unit = null;
    if (spec.type === "side" || spec.type === "bool" || spec.type === "bars") {
      const opts = spec.type === "side" ? [[undefined, "Not set (Bitwig's: " + spec.bitwig + ")"], ["left", "left"], ["right", "right"]]
        : spec.type === "bool" ? [[undefined, "Not set (Bitwig's: true)"], ["true", "true"], ["false", "false"]]
        : [[undefined, "Not set (header, main, footer)"], ...perms(["header", "main", "footer"]).map((p) => [p.join(", "), p.join(", ")])];
      if (v !== undefined && !opts.some(([a]) => a === v)) opts.push([v, v + " (as written)"]);
      f = U.select("Value", bindTo("iface", key), opts, { title });
    } else {
      const num = U.input("number", v, spec.bitwig), own = Number(spec.bitwig), at = v === undefined || isNaN(Number(v)) ? own : Number(v);
      Object.assign(num, { min: spec.min, max: spec.max, step: spec.step, className: "te-num" });
      const set = (x) => edit((d) => put(d.iface, key, x), "if-" + key);
      const range = slider(spec.min, spec.max, at, (x) => { set(x); num.value = x; }, own);
      range.step = spec.step; range.value = at; range.redraw();
      num.addEventListener("input", () => { set(num.value); range.value = num.value === "" ? own : num.value; range.redraw(); });
      num.addEventListener("change", settled);
      f = U.field("Value", [range, num], title);
      if (spec.unit) unit = U.field("Unit", still(spec.unit));
    }
    box.append(U.section("In the theme", U.changed(f, v !== undefined), ...(unit ? [unit] : []), U.field("Key", still(key, "te-mono"), "Its name in interface.properties"), about(spec.short, key), ...needsFolder("interface.properties")));
    if (key === "outlines.footer") box.append(notDrawn("Bitwig draws this bar's buttons without outlines, so the picture doesn't change. The outline of any frame that has one goes.", ThemeHelp.outlines(doc.iface)));
    const g = U.section("Behaviour", U.field("In Settings", still(spec.option ? spec.option.name : "No option"), spec.option ? "Settings > Appearance: " + spec.option.name + " (" + spec.option.choices + ") replaces it while Appearance options is Custom" : "No option in Settings: the theme's value applies at From theme and Custom alike"),
      U.field("On a change", still(/aren't rebuilt/.test(spec.change) ? "Redraws at once" : "Rebuilds the windows"), spec.change));
    if (ifaceMode() === "custom" && spec.option) g.append(warn("This Bitwig is on Custom now, so it shows the user's " + spec.option.name + ", not this theme's."));
    box.append(g);
    return spec.label;
  }
  /** What a key does, in a line, and a link to its section of Help. */
  function about(text, id) {
    const p = el("div", "help", text + " "), a = el("a", "te-more", "More");
    a.href = "#"; a.title = "Open Help at this key";
    a.addEventListener("click", (e) => { e.preventDefault(); ThemeHelp.open(id); });
    p.append(a);
    return p;
  }
  /** For what only a theme in a folder can hold. */
  const needsFolder = (file) => (S.theme && S.theme.lone && S.server ? [warn("This theme is a single .bte file. It needs a folder for " + file + "."), EC.button("Make it a folder", makeFolder)] : []);
  function notDrawn(text, diagram) {
    const d = el("div");
    d.innerHTML = diagram;
    return ed.fields.section("Not in the picture", ed.fields.help(text), d);
  }
  const perms = (a) => a.length <= 1 ? [a] : a.flatMap((x, i) => perms([...a.slice(0, i), ...a.slice(i + 1)]).map((p) => [x, ...p]));

  function inspectFrame(box, style) {
    const U = ed.fields, rk = "frame." + style + ".radius", ck = "frame." + style + ".corners", r = doc.iface[rk], c = doc.iface[ck];
    actions(box, [(r !== undefined || c !== undefined) && ["Leave to Bitwig", () => edit((d) => { put(d.iface, rk); put(d.iface, ck); }), "Take it out of the theme: the style keeps its own shape"]]);
    const radius = U.number("Radius", bindTo("iface", rk), { placeholder: "Not set", step: 1, min: 0, title: "The corner radius in interface units, 0 to 64 (" + rk + ")" });
    radius.querySelector(".ctl").append(el("span", "unit", "units"));
    const all = K.corners.join(", "), on = new Set(c && c.trim() !== "none" ? c.split(/\s*,\s*/) : []), mode = c === undefined ? undefined : c.trim() === "none" ? "none" : "some";
    const chosen = () => K.corners.filter((x) => on.has(x)).join(", ");
    const corners = U.select("Corners", { get: () => mode, set: (m) => { put(doc.iface, ck, m === "some" ? chosen() || all : m); schedule(); } },
      [[undefined, "Not set (its own)"], ["some", "These corners"], ["none", "None (square)"]], { title: "Which corners are round (" + ck + "). Not set, the style keeps its own; a square style given a radius gets all four" });
    const which = U.field("", U.checks(K.corners.map((k) => ({ text: k, on: on.has(k), disabled: mode !== "some", set: (x) => { if (x) on.add(k); else on.delete(k); put(doc.iface, ck, chosen() || "none"); schedule(); } })), "te-corners"));
    box.append(U.section("Shape", U.changed(radius, r !== undefined), U.changed(corners, c !== undefined), which, about("The corners of every frame Bitwig draws with this style.", "frames"), ...needsFolder("interface.properties")));
    if (!ThemePicture.draws(style)) box.append(notDrawn("The picture has no frame of this style.", ThemeHelp.frame(style, doc.iface)));
    return style;
  }

  function contrastSet(key, value, field) { edit((d) => put(d.contrast, key, value), field ? "ct-" + key : undefined); }

  /** Updates the Inspector's "Now" value in place: drawing the Inspector again would drop a slider being dragged. */
  function showContrastNow() {
    for (const n of document.querySelectorAll("[data-contrast-now]")) {
      const spec = contrastRows().find((x) => x.key === n.dataset.contrastNow), now = spec ? contrastNow(spec) : null;
      n.textContent = now === null ? "" : now;
      n.closest(".field").hidden = now === null;
    }
    if (picture && JSON.stringify(contrastValues()) !== contrastDrawn) renderPreview(); // Bitwig has another value for a row the theme doesn't set
  }
  /** Bitwig's values again, for the picture and "Now": they can change on Bitwig's own Contrast page. */
  function rereadContrast() { if (S.server && entry("contrast") && !EC.asking()) refreshContrast().then(showContrastNow); }

  /** The Contrast tab's Inspector with no row selected. */
  function aboutContrast(box) {
    const U = ed.fields, lines = [about("Bitwig's own settings, in Settings > User Interface > Contrast. Choosing the theme writes the rows it sets to Bitwig.", "contrast")];
    if (S.server && !entry("contrast")) lines.push(warn("This Framework: Themes can't set Contrast settings: it needs 0.18 or later."));
    box.append(U.section("", ...lines, ...needsFolder("contrast.properties")), U.section("In the picture", U.help("A row the theme doesn't set is shown with " + (S.contrastRows ? "the value Bitwig has now." : "Bitwig's default."))));
    return "Contrast";
  }

  function inspectContrast(box, key) {
    const U = ed.fields, spec = contrastRows().find((x) => x.key === key), v = doc.contrast[key];
    if (!spec) { box.append(U.section("", U.help(key + " isn't a Contrast key."))); return key; }
    actions(box, [v !== undefined && ["Leave to Bitwig", () => contrastSet(key), "Take it out of the theme: choosing the theme leaves this row as it is"]]);
    let f;
    if (spec.type === "colour") {
      const cur = v === undefined ? undefined : String(v).toLowerCase(), opts = [[undefined, "Not set (stays as it is)"], ["black", "Black"], ["white", "White"]];
      if (!opts.some(([a]) => a === cur)) opts.push([cur, v + " (as written)"]);
      f = U.select("Value", { get: () => cur, set: (x) => { put(doc.contrast, key, x); schedule(); } }, opts, { title: "Black or white beat grid lines. Not set: choosing the theme leaves this row as it is" });
    } else {
      const num = U.input("number", v, "Not set");
      num.min = spec.min; num.max = spec.max; num.step = 1; num.className = "te-num";
      const range = slider(spec.min, spec.max, v === undefined || isNaN(Number(v)) ? contrastValues()[key] : Number(v), (x) => { contrastSet(key, x, true); num.value = x; }, spec.default);
      num.addEventListener("input", () => { contrastSet(key, num.value, true); if (num.value !== "") { range.value = num.value; range.redraw(); } });
      num.addEventListener("change", settled);
      f = U.field("Value", [range, num], "From " + spec.min + " to " + spec.max + ", as Bitwig's slider. Not set: choosing the theme leaves this row as it is");
    }
    const known = K.contrast.find((x) => x.key === key), now = still("");
    now.dataset.contrastNow = spec.key;
    box.append(U.section("In the theme", U.changed(f, v !== undefined), ...(known ? [about(known.short, "contrast." + key)] : [])), U.section("In Bitwig", U.field("Now", now, "The value Bitwig has now"), U.field("Default", still(contrastDefault(spec)), "Bitwig's own default, which Original writes")));
    showContrastNow();
    return spec.label;
  }

  // ---------- problems and text ----------

  function problems() {
    const out = [], cs = colours();
    const P = (level, message, about) => out.push({ level, message, path: about ? [about.kind, about.name] : null, where: "" });
    if (S.server && S.info) {
      if (!S.info.themes_running) P("error", "Framework: Themes isn't running: there is nothing to save into.");
      const missing = Object.entries(S.info.entry_points || {}).filter(([, v]) => !v).map(([k]) => k);
      if (missing.length) P("warning", "This Framework: Themes lacks the editor's entry points (" + missing.join(", ") + "): no live colours, only the active theme is listed, and after Save you choose the theme again in Settings > Appearance to see it.");
      if (!S.info.interface) P("info", "Framework: Interface isn't running: interface keys are saved but not shown live.");
      else if (S.info.interface_options === "custom") P("warning", "Appearance options is Custom: the theme's bars, sides and shapes don't show until it is From theme (Settings > Appearance).");
      if (S.theme && !isActive() && !isSet()) P("info", S.theme.name + " isn't Bitwig's theme, so it isn't shown live. Use it in Bitwig from the Inspector, with the theme's own entry selected.");
    }
    for (const r of S.readProblems || []) P("warning", "Line " + r.line + " isn't a colour Framework: Themes can read, and is kept as it is: " + r.text);
    if (S.fromJson) P("info", "A JSON theme (Bitwig 4/5 style): it is saved as a .bte.");
    for (const n of Object.keys(cs)) {
      if (has(K.oldNames, n) && !K.oldAndOwn.has(n)) P(has(cs, K.oldNames[n]) ? "warning" : "info", n + " is a Bitwig 4/5 name, read as " + K.oldNames[n] + (has(cs, K.oldNames[n]) ? "; the theme sets both, and " + K.oldNames[n] + "'s value wins." : "."), { kind: "colour", name: n });
      else if (S.stockFrom === "bitwig" && !has(S.stock, n) && !extraByName.has(n)) P("info", n + " isn't one of this Bitwig's colour names: Bitwig ignores it.", { kind: "colour", name: n });
    }
    if (has(cs, "Tuner Background") && S.info && /^6\.0/.test(S.info.bitwig || "")) P("info", "Bitwig 6.0 has no Tuner: the Tuner keys do nothing here.");
    for (const [k, v] of Object.entries(doc.iface)) {
      const spec = K.iface.find((x) => x.key === k);
      if (spec && spec.type === "number" && (isNaN(Number(v)) || Number(v) < spec.min || Number(v) > spec.max)) P("warning", spec.label + " is " + v + ": Interface takes " + spec.min + " to " + spec.max + ".", { kind: "key", name: k });
      const m = /^frame\.(.+)\.(radius|corners)$/.exec(k);
      const menu = k === "menu.radius" || (m && ["Menu", "Selected menu item", "Unselected menu item"].includes(m[1]));
      if (menu) P("info", k + ": menus keep Bitwig's look, so Interface doesn't read it.", { kind: "key", name: k });
      else if (m && !K.frameStyles.includes(m[1])) P("info", "\"" + m[1] + "\" isn't one of Bitwig 6.1.4's frame styles: Interface logs it and leaves it out.");
      else if (!spec && !m) P("info", k + " isn't a key Interface reads.");
    }
    if (S.theme && S.theme.lone && Object.keys(doc.iface).length) P("error", "A single .bte theme can't hold interface.properties: make it a folder first.");
    for (const [k, v] of Object.entries(doc.contrast)) {
      const spec = K.contrast.find((x) => x.key === k);
      if (!spec) P("info", k + " isn't a Contrast key: Framework: Themes leaves it out.");
      else if (spec.type === "colour" && !/^(black|white)$/i.test(String(v).trim())) P("warning", spec.label + " is " + v + ": it takes black or white, so it is left out.", { kind: "contrast", name: k });
      else if (spec.type === "number" && isNaN(Number(v))) P("warning", spec.label + " is " + v + ": it takes a number from " + spec.min + " to " + spec.max + ", so it is left out.", { kind: "contrast", name: k });
      else if (spec.type === "number" && (Number(v) < spec.min || Number(v) > spec.max)) P("warning", spec.label + " is " + v + ": it takes " + spec.min + " to " + spec.max + "; Framework: Themes limits it to that.", { kind: "contrast", name: k });
    }
    if (S.theme && S.theme.lone && Object.keys(doc.contrast).length) P("error", "A single .bte theme can't hold contrast.properties: make it a folder first.");
    if (S.server && S.info && S.info.themes_running && Object.keys(doc.contrast).length && !entry("contrast")) P("warning", "This Framework: Themes can't set Contrast settings (it needs 0.18 or later): contrast.properties is saved but does nothing.");
    assets.problems(P);
    return out;
  }

  /** The Text entry: the theme's four files, side by side where there is room. */
  function buildText(box) {
    box.innerHTML = `<div class="te-texts">${[["bte", ".bte"], ["iface", "interface.properties"], ["contrast", "contrast.properties"], ["fonts", "fonts.properties"]].map(([id, name]) => `<div><h2>${name}</h2><textarea id="text-${id}" spellcheck="false"></textarea></div>`).join("")}</div>
      <div class="json-tools"><button id="b-text-apply">Apply edited text</button><span id="text-msg" class="muted"></span></div>`;
    $("b-text-apply").addEventListener("click", applyText);
  }
  function renderText() {
    $("text-bte").value = bteText();
    $("text-iface").value = ifaceText();
    $("text-contrast").value = contrastText();
    $("text-fonts").value = assets.fontsText();
    for (const id of ["text-iface", "text-contrast", "text-fonts"]) $(id).disabled = !!(S.theme && S.theme.lone);
    if (isSet()) for (const id of ["text-bte", "text-iface", "text-contrast"]) $(id).disabled = true;
    $("text-msg").textContent = "What Save writes. Edit it and apply to change the theme.";
  }

  function applyText() {
    try {
      const b = TF.bte.read($("text-bte").value), i = TF.props.read($("text-iface").value).values, k = TF.props.read($("text-contrast").value).values, f = TF.props.read($("text-fonts").value).values;
      $("b-text-apply").blur(); // the fields show the files as they are now
      edit((d) => { d.colours = b.colours; d.gradient = b.gradient; d.adjust = slidersBack(d.adjust); d.iface = i; d.contrast = k; d.fonts = f; });
      $("text-msg").textContent = "Applied" + (b.invalid.length ? "; " + b.invalid.length + " lines aren't colours and are left out." : ".");
    } catch (e) { $("text-msg").textContent = e.message; }
  }

  // ---------- start ----------

  async function start() {
    let startNew = false;
    ed = EC.editor(target);
    window.addEventListener("beforeunload", (e) => { if (dirty() && !EC.leaving) { e.preventDefault(); e.returnValue = ""; } }); // leaving: the Designer window has asked already
    window.addEventListener("pagehide", () => { if (S.server) fetch("api/revert", { method: "POST", headers: { "Content-Type": "application/json" }, body: "{}", keepalive: true }); });
    addEventListener("focus", rereadContrast);
    if (S.server) setInterval(() => { fetch("api/heartbeat", { method: "POST", headers: { "Content-Type": "application/json" }, body: "{}" }).catch(() => {}); }, 5000);
    await loadStock();
    await assets.start();
    if (S.server) {
      try {
        await refreshInfo();
        const themes = S.info.themes || [];
        // Under Original there is no theme to edit: the editor starts on a new one (Bitwig's own colours).
        const original = S.info.active === "";
        const first = themes.find((t) => t.name === S.info.active && t.bte) || (original ? null : themes.find((t) => t.bte));
        if (first) await openTheme(first.name);
        else if (original) {
          say("Bitwig shows its own look (Original). Name a new theme to start from Bitwig's colours, or choose a theme beside the logo.");
          startNew = true;
        } else say("No theme with colours found.");
      } catch (e) {
        say("Couldn't reach Bitwig: " + e.message + ". Use Edit Theme in Bitwig again.", "error");
      }
    } else {
      say("Opened without Bitwig: open a .bte, edit it and download it.");
      load("", "", "");
    }
    ed.start();
    if (startNew) newTheme(false);
  }
  start();
})();
