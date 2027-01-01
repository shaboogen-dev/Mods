/*
 * Designer: Shell (the plug-in shell designer): the page. The page itself, selection, undo, drag and drop, the panes and the
 * inspector's fields are the shared editor core's (Framework: Editor Server, window.EditorCore); this file is its
 * target: the layout document, what the panes show of it, its edits and its checks. The layout is edited as its
 * own JSON object, so keys the designer doesn't change keep their values and their order; new keys go where the
 * schema lists them. Paths ([..."columns", 0, "items", 2]) are relative to the layout being edited.
 */
(function () {
  "use strict";
  const PPB = window.PPB, PV = window.PPBPreview, EC = window.EditorCore, PT = EC.theme;
  const { isObj, isNum, has, kindOf, getAt, setKey } = PPB;
  const { $, fmt, el } = EC;
  const { key, startsWith } = EC.path;
  const DEV = /[?&]dev\b/.test(location.search); // developer path: theme sheets (see loadText)
  // opened by Edit Shell in Bitwig (Framework: Editor Server): the sheet comes from Bitwig and Save posts the
  // shell back. Opened any other way (from disk, a website), the designer works with files: drop, Copy JSON, Download.
  const EDIT_ID = location.protocol === "http:" ? new URLSearchParams(location.search).get("edit") : null;

  const S = {
    file: null, // the layout file as JSON: one layout, or {"layouts": [...]}
    li: 0, // which layout of {"layouts": [...]}
    fileName: "",
    sheet: null,
    sheetName: "",
    theme: null, // an imported theme sheet (Generate Theme Sheet), kept between visits
    page: 0,
    pending: new WeakMap(), // item -> {values} prefilled from the sheet, not yet confirmed
    chain: "",
  };

  // ---------- the target ----------

  const selectEl = (id, title, attrs) => Object.assign(document.createElement("select"), { id, title: title || "" }, attrs);
  const pieces = { // the top bar's and the palette's own controls
    pick: selectEl("layout-pick", "The file holds several layouts", { hidden: true }),
    view: EC.labelled("View", selectEl("view-select"), "Preview the bar's modes: the layout, Bitwig's list, or Bitwig's other pages", "view-picker"),
    mode: EC.labelled("Mode", selectEl("mode-select"), "Preview the shell in each mode of the layout's mode_colors", "mode-picker"),
    try: tryPicker(),
    chain: EC.labelled("Available", Object.assign(document.createElement("input"), { id: "chain", type: "number", min: "0", step: "1" }), "The height Bitwig's log reports per device: 'height available N units'"),
    theme: Object.assign(el("span", "muted"), { id: "theme-status" }),
  };
  pieces.view.hidden = pieces.mode.hidden = true; // until the layout has a bar, or mode colours
  const ADD = { knob: "Knob", dropdown: "Dropdown", options: "Option list", toggle: "Toggle", value: "Value", number: "Number", slider: "Fader", text: "Text" }; // meter and envelope: not offered yet (files with them still open and save)
  const NOT_YET = new Set(["meter", "envelope"]); // not offered as a new item or kind yet; files with them still open and save

  const keeper = EC.arrange.keeper(); // keeps items in the cells they stand in (prepare)
  let CV = null; // the core's canvas (ed.canvas), once the editor is made
  const target = {
    id: "plugin-panels-builder",
    title: "Designer: Shell",
    docName: () => S.fileName || "",
    multi: true, // items on a canvas: several at once
    // the menu bar (Designer look, 17 Dec): the menus, then the canvas's tools; Edit / Preview and Save on the right
    tools: [
      { id: "m-file", text: "File", title: "New, open, paste, copy, download, save", menu: () => [
        ["New", () => newLayout(false), "A new layout, matched to the loaded parameter sheet (keeps the parameters and the theme)"],
        ["Start over", startOver, "Clear the layout, the parameter sheet and the overlay, and go back to the default theme"],
        ["Open…", () => ed.chooseFiles(), "Open a parameter sheet, a layout or a BTE theme (or drop one on the page)"],
        ["Paste…", openPaste, "Paste a parameter sheet or a layout"],
        ["Copy JSON", copy, "Copy the shell's JSON, to keep or share it (to save it in Bitwig, open the designer with Edit Shell and press Save Shell)", { group: "The shell" }],
        ["Download", download, "Save the shell as a file, to put in one of your shell folders", { group: "The shell" }],
        ...(EDIT_ID ? [["Save Shell", saveToBitwig, "Save the shell in your shell folders, through Bitwig (opened with Edit Shell)", { group: "The shell", hint: "Ctrl+S" }]] : []),
        ["Undo", () => ed.undo(), "", { group: "Edit", hint: "Ctrl+Z", disabled: !ed.history.canUndo }],
        ["Redo", () => ed.redo(), "", { group: "Edit", hint: "Ctrl+Y", disabled: !ed.history.canRedo }],
      ] },
      "add", "show", "|", "show:snap", "overlay", "zoom",
      ">", "messages", "mode",
      { id: "b-download", text: "Download", title: "Save the shell as a file, to put in one of your shell folders", primary: true, hidden: !!EDIT_ID, on: download },
      { id: "b-save", text: "Save Shell", title: "Save the shell in your shell folders, through Bitwig (opened with Edit Shell)", primary: true, hidden: !EDIT_ID, on: saveToBitwig },
    ],
    canvasBar: [pieces.pick, pieces.view, pieces.mode, pieces.try, pieces.chain, pieces.theme, { id: "b-theme-clear", text: "×", small: true, title: "Back to Bitwig's default theme", hidden: true, on: () => { S.theme = null; PT.apply(null); renderAll(); toast("Back to the default theme"); } }], // what the canvas previews
    palette: [
      ...Object.entries(ADD).map(([add, text]) => ({ add, text })),
      { text: "Button", title: "A page button, or a button that sets a parameter", menu: () => [
        ["Page button", () => target.add("page"), "Turns the layout's pages: the next page, the previous one, or a page by number"],
        ["Parameter button", () => target.add("button"), "Sets a parameter: each press switches it between 0 and 1 (flip), or 1 while held (momentary)"],
      ] },
      "|",
      { text: "Custom view", title: "A view another mod offers (Framework: Nitro Devices), drawn with the plug-in's data: its levels, and parameters you assign to its roles", menu: customViewMenu },
      "|",
      { add: "box", text: "Box", title: "A rectangle on a canvas: a background, a frame (behind what is on it when it comes first)" },
      { add: "line", text: "Line", title: "A divider line on a canvas, in the separator's colour" },
    ],
    show: [
      ["rulers", "rulers", "Rulers in layout units, with the shell's width", true],
      ["zones", "heights", "The parts of the device's height, labelled beside it", true],
      ["boxes", "boxes", "Outline every column, row and cell; hover one for its size", false],
      ["edges", "guides", "The selected (and hovered) item's edges: faint lines across the shell, their heights in layout units beside the device", false],
      ["fit", "fit like Bitwig", "Zoom a layout that's too tall, as Bitwig does (to at most 60%)", true],
      ["snap", "Snap", "On a canvas, while dragging or resizing: stand on the edges and centres of the others, of the canvas and of its sections, and keep equal gaps. Hold Ctrl (Cmd on macOS) during the drag to place freely.", true, "bar"], // a tool on the menu bar
      ["sections", "cells", "A canvas's columns and rows: their dividers (drag one to pin a size), each cell's centre lines and its centre", true],
    ],
    outlineTools: [
      { id: "b-add-column", text: "Add Column", title: "A column after the selected one, with one row (on a canvas: its columns; in a layout of columns: a column)", on: () => addColumnHere() },
      { id: "b-add-row", text: "Add Row", title: "A row in the selected column, after the selected row (on a canvas)", on: () => addRowHere() },
      { id: "b-add-band", text: "Add Band", title: "A band below the selected one: a strip across the page's full width, with its own columns and rows", on: () => addBandHere() },
    ],
    zoom: {
      values: [1, 1.25, 1.5, 1.75, 2, 2.5, 3].map((z) => [z, z * 100 + "%"]), initial: PT.uiScale,
      label: "UI scale", title: "Bitwig's UI scale: layout units to screen pixels",
      view: { title: "View zoom: the designer only, over the UI scale, which stays as Bitwig's" },
    },
    clearParams: { title: "Unload the parameter sheet", on: unloadSheet },
    files: { accept: ".json,.bte,application/json", hint: "Drop a parameter sheet, a layout or a BTE theme", open: openTexts },
    pasted(text) { const err = loadText(text, ""); if (err) toast(err); },

    doc: () => ({ file: S.file, li: S.li }),
    setDoc(o) { S.file = o.file; S.li = o.li; keeper.reset(); }, // undone or opened: its sections' changes are no edit of the items in them
    sectionsMoved: () => keeper.reset(), // a band, column or row reordered in the Outline: what stands in it went with it
    saved: () => ({ file: S.file, li: S.li, fileName: S.fileName, sheet: S.sheet, sheetName: S.sheetName, theme: S.theme, zoom: ed.surface.zoom, chain: S.chain, guides: ed.surface.show }),
    restore,
    exists,
    nodeOf, pathOf,
    selected(changed) {
      if (changed && S.align) { S.align.picking = false; S.alignShow = null; } // Align's guides are for the item picked
      const path = ed.sel;
      if (path[0] === "pages" && isNum(path[1])) S.page = path[1];
      if (layout() && ed.selection.length === 1 && nodeType(path) === "page") ed.sel = pagePath(pageIndexOf(path) === undefined ? null : pageIndexOf(path)); // a page tab: the page's own entry
    },

    add(kind) {
      if (!S.file) newLayout(true);
      add(kind);
    },
    drop, dropsInto, dropOnPreview,
    save: () => (EDIT_ID ? (saveToBitwig(), true) : false), // Ctrl+S: Save, when opened with Edit Shell
    remove: () => (editable() ? removeNode(ed.sel) : false),
    duplicate: () => (editable() && !["footer", "cell-band", "cell-column", "cell-row"].includes(nodeType(ed.sel)) && !isPageCanvas(ed.sel) ? duplicate(ed.sel) : false),
    moveBy: (d) => (editable() && !["footer", "cell-band", "cell-column", "cell-row"].includes(nodeType(ed.sel)) && !isPageCanvas(ed.sel) ? moveBy(ed.sel, d) : false),
    up() { if (layout()) ed.select(upOf(ed.sel)); },

    outline, params: paramList,
    problems: computeProblems,
    noProblems: () => (S.sheet ? "No problems: the framework reads this layout, and every reference matches the sheet." : "No problems found. Load the parameter sheet to check the references too."),
    json: exportText,
    applyJson,
    renderPreview, renderTop, inspect,
    hovered() { if (ed.surface.show.edges) drawGuides(); },
    nudge(dx, dy, big) {
      const sel = placedSel();
      if (!sel.length || sel.length !== ed.selection.length) return false;
      const n = big ? 5 : 1, rounded = (v) => (isNum(v) ? Math.round(v) : 0), was = sel.map((p) => { const it = getAt(layout(), p); return [rounded(it.x), rounded(it.y)]; });
      // the first one at the edge stops them all, so they keep their distances
      const mx = Math.max(dx * n, -Math.min(...was.map((r) => r[0]))), my = Math.max(dy * n, -Math.min(...was.map((r) => r[1])));
      edit(() => sel.forEach((p, i) => { const it = getAt(layout(), p); it.x = was[i][0] + mx; it.y = was[i][1] + my; }), ed.selection);
    },
    canvas: {
      host: () => canvasHost(),
      unit: 1,
      rect: placedRect,
      containers: () => canvases(),
      children: (path) => (path.length ? (getAt(layout(), path).canvas || []).map((_, i) => path.concat("canvas", i)) : []),
      size: (path) => { if (!path.length) return { w: null, h: null }; const c = getAt(layout(), path); return { w: Math.round(c.width) || 0, h: Math.round(c.height) || 0 }; },
      origin: canvasOrigin,
      nodes: () => canvases().flatMap((c) => (getAt(layout(), c).canvas || []).map((_, i) => { const p = c.concat("canvas", i), o = canvasOrigin(c), r = placedRect(p); return { path: p, x: o.x + r.x, y: o.y + r.y, w: r.w, h: r.h }; })),
      resizable: (path) => nodeType(path) === "placed",
      fit(path, w, h) {
        // w and h are the whole item (placedRect): the rect gives the sized part what isn't drawn around it
        const it = getAt(layout(), path), r = placedRect(path);
        r.w = w;
        if (!(kindOf(it) === "knob" && isNum(it.size))) r.h = h; // a knob cell's height is its size's
      },
      put: putPlaced,
      // a band, column or row moved in the Outline into another canvas (canvas.js C.take, C.place), on this page or
      // another: what stands in it goes with it, into that canvas's list
      take: (paths) => { const L = layout(), ns = paths.map((p) => getAt(L, p)); for (const n of ns) { const p = pathOf(n), list = p && getAt(L, p.slice(0, -1)); if (Array.isArray(list)) list.splice(list.indexOf(n), 1); } return ns; },
      give(path, nodes) { const cv = getAt(layout(), path); if (!Array.isArray(cv.canvas)) cv.canvas = []; cv.canvas.push(...nodes); return nodes.map(pathOf); },
      widens: true, // a page doesn't grow by itself: the column a moved row or column lands in widens to hold it as it stood (fitted to its columns, fitPage then sizes it to what is in it)
      holder: (path) => (path.length && isCanvas(path) ? path : null), // a page's entry is its canvas; a canvas row in a column is itself
      called: (path) => (!path.length ? "the shell" : nodeType(path) === "placed" ? kindOf(getAt(layout(), path)) : isPageCanvas(path) ? pageName(pageIndexOf(path)) : "the canvas"),
      movable: (path) => nodeType(path) === "placed",
      under: (path) => nodeType(path) === "placed" && mayShare(getAt(layout(), path)), // boxes and lines may sit under others
      named: (path) => (nodeType(path) === "placed" ? itemName(path) : null),
      seen: seenAround, // the shown page: the empty space around it in the preview, as in Bitwig
      grows: (path) => fitsColumns(layout()) && isPageCanvas(path), // fit to columns: the page is as wide as its columns
      sections: (path) => (path.length && isObj(getAt(layout(), path)) ? getAt(layout(), path).sections || null : null),
      sectionRoom: (path) => { const c = getAt(layout(), path); return { w: Math.round(c.width) || 0, h: Math.round(c.height) || 0 }; },
      item: (path) => (nodeType(path) === "placed" ? getAt(layout(), path) : null), // the cell it stands in: `section` in the item
      cells: true, // columns and rows: every item in a cell
      forget: (items) => keeper.forget(items),
      setSections(path, spec) { const c = getAt(layout(), path); if (spec) setKey(c, "sections", spec, PPB.orderFor("item")); else delete c.sections; },
    },
    /** The device's height is fixed: a layout that needs more is refused (one that already did can still be changed). */
    refused: () => (S.fit && (S.fit.zoom < 1 || S.fit.cut) ? `the layout would need ${fmt(S.fit.needed)} units of height, and the device has ${fmt(S.fit.avail)}` : null),
    /** A change to the whole layout (the Plug-in, Layout, Toolbar, Modes or Pages entry) is never refused: see fit. */
    wide: () => S.wideEdit || (!S.placing && ed.selection.every((p) => WIDE.has(nodeType(p)))), // placing an item never is, whatever is selected
    wideStart() { S.roomBefore = new Map(canvases().map((c) => [EC.path.text(c), cellsNow(c)])); },
    /**
     * After a layout-wide change: in each cell it made smaller where items now overlap (or one no longer fits), the
     * items move up and close the gaps between them (to CLOSING_GAP at most), in their order. Boxes and lines
     * stay. What still doesn't fit is in Problems, with the item marked. True when something moved.
     */
    fit() {
      const A = EC.arrange, gap = CLOSING_GAP, before = S.roomBefore;
      S.roomBefore = null;
      if (!before) return false;
      let moved = false;
      for (const c of canvases()) {
        const k = EC.path.text(c), cells = cellsNow(c), was = before.get(k), cv = getAt(layout(), c);
        if (!cells || !was || !Array.isArray(cv.canvas)) continue;
        const list = cv.canvas.map((it, i) => ({ node: it, rect: placedRect(c.concat("canvas", i)) })).filter((e) => isObj(e.node) && !mayShare(e.node));
        for (const cell of cells) {
          const id = A.sectionId(cell), old = A.cellById(was, id);
          if (!old || (cell.h >= old.h && cell.w >= old.w)) continue; // not made smaller
          const inCell = list.filter((e) => A.sectionRef(e.node.section) === id).map((e) => ({ r: e.rect, x: e.rect.x, y0: e.rect.y, w: e.rect.w, h: e.rect.h }));
          if (!inCell.some((e) => e.h > cell.h) && !overlapping(inCell).length) continue;
          inCell.sort((a, b) => a.y0 - b.y0 || a.x - b.x);
          const placed = [];
          for (const e of inCell) {
            let top = cell.y + Math.max(0, Math.min(e.y0 - cell.y, gap));
            for (const p of placed) if (p.x < e.x + e.w && e.x < p.x + p.w) top = Math.max(top, p.y + p.h + Math.max(0, Math.min(e.y0 - (p.y0 + p.h), gap)));
            e.y = Math.min(e.y0, top); // only up
            if (e.y !== e.y0) { e.r.y = e.y; moved = true; }
            placed.push(e);
          }
        }
      }
      if (moved) keeper.reset(); // where they are now is where they stand
      return moved;
    },
    /**
     * Items given a section of their canvas stay inside it, and keep their place in it when it changes size (a divider
     * dragged, the canvas resized, sections changed); an assignment whose section is gone goes. What is bigger than its
     * section is listed in Problems (S.oversize).
     */
    prepare() {
      S.oversize = [];
      const A = EC.arrange;
      if (layout()) { tidyOld(); fitPage(); }
      const fit = !(isNum(layout() && layout().width) && layout().width > 0);
      if (!fit && layout().width < EC.MIN_WIDTH) // an older layout: Bitwig still takes it
        S.oversize.push({ level: "warning", path: ENTRY.layout, message: `the layout's fixed width (${fmt(layout().width)}) is under the minimum, ${EC.MIN_WIDTH}: make it at least ${EC.MIN_WIDTH}, or fit to columns` });
      if (S.opening) return; // drawn first (sizes are measured on the drawing): see whole()
      for (const c of canvases()) {
        const cv = getAt(layout(), c), list = (cv.canvas || []).map((it, i) => ({ node: it, path: c.concat("canvas", i) })).filter((e) => isObj(e.node));
        if (!list.length) continue;
        for (const e of list) { e.rect = placedRect(e.path); e.resizable = true; }
        const room = { x: 0, y: 0, w: Math.round(cv.width) || 0, h: Math.round(cv.height) || 0 };
        const sections = () => {
          const m = {};
          for (const e of list) {
            const id = A.sectionRef(e.node.section);
            if (!id) continue;
            const n = m[id] || (m[id] = { w: 0, h: 0 });
            if (e.rect.w > n.w) { n.w = e.rect.w; n.ww = itemName(e.path); } // ww, wh: the widest and the tallest, by name (for messages)
            if (e.rect.h > n.h) { n.h = e.rect.h; n.wh = itemName(e.path); }
          }
          return A.sections(cv.sections, room, { all: true, needs: (i, j, b) => m[A.sectionId({ band: b || 0, col: i, row: j })] });
        };
        let sec = sections();
        const loose = list.filter((e) => !A.sectionRef(e.node.section) || !A.cellById(sec.cells, A.sectionRef(e.node.section)));
        if (loose.length) { // every item stands in a cell: the one it is over
          for (const e of loose) { const cell = A.cellOf(sec.cells, e.rect) || sec.cells[0]; e.node.section = A.sectionId(cell); }
          sec = sections();
        }
        keeper.run(EC.path.text(c), sec.cells, list, { fromLeft: fit && isPageCanvas(c) }); // fitted columns: items keep their place from the column's left
        const why = sec.why && sections().why; // as the keeper left them: an item it made smaller to fit its section no longer needs more
        if (why) S.oversize.push({ level: "warning", path: c, message: !fit && isPageCanvas(c) // a fixed width too narrow for what stands in the columns
          ? `the layout's fixed width (${fmt(layout().width)}) is too narrow: ${why}. Widen the layout, or make what stands in the columns smaller`
          : `${why}: it can't be kept as it is` });
        for (const e of list) {
          const cell = EC.arrange.cellById(sec.cells, e.node.section), big = cell && EC.arrange.oversize(cell, e.rect);
          if (big) S.oversize.push({ level: "warning", path: e.path, message: `it is ${big}: make it smaller to fit` });
        }
        const solid = list.filter((e) => !mayShare(e.node)).map((e) => ({ path: e.path, x: e.rect.x, y: e.rect.y, w: e.rect.w, h: e.rect.h }));
        for (const [p, q] of overlapping(solid))
          S.oversize.push({ level: "warning", path: q.path, also: [p.path], message: `it overlaps ${itemName(p.path)}: there is no room for both where they are (move one, or make room)` });
      }
    },
    colour: (name) => PT.colour(name),
  };

  const ed = EC.editor(target);
  CV = ed.canvas;
  const F = ed.fields, G = ed.surface;
  const { edit, fieldEdit, renderAll, renderInspector, toast } = ed;
  const { h3, help, field, input, combo } = F;

  // ---------- state ----------

  function layout() {
    if (!S.file) return null;
    return Array.isArray(S.file.layouts) ? S.file.layouts[S.li] : S.file;
  }
  /** Path prefix of the edited layout inside the file (for problems). */
  const prefix = () => (S.file && Array.isArray(S.file.layouts) ? ["layouts", S.li] : []);
  const usesPages = () => Array.isArray((layout() || {}).pages);
  const pageBase = () => (usesPages() ? ["pages", Math.min(S.page, layout().pages.length - 1)] : []);
  const params = () => (S.sheet && S.sheet.parameters) || [];

  /** Whether a node that can be removed, copied or moved is selected. */
  function editable() {
    const t = layout() && nodeType(ed.sel);
    return !!t && !["plugin", "layout", "toolbar", "modes", "pages"].includes(t);
  }

  function restore(o) {
    if (!o) return;
    try {
      if (o.theme && !PT.isSheet(o.theme)) PT.apply(o.theme); // a BTE theme (an older theme sheet is dropped)
      Object.assign(S, { file: o.file || null, li: o.li || 0, fileName: o.fileName || "", sheet: o.sheet || null, sheetName: o.sheetName || "", theme: o.theme && !PT.isSheet(o.theme) ? o.theme : null, chain: o.chain || "" });
      S.held = JSON.stringify(S.file); // as opened: fitted columns keep their sizes until it is edited (fitPage)
      G.zoom = o.zoom || PT.uiScale;
      Object.assign(G.show, o.guides || {});
    } catch (e) { /* kept work that can't be read: started afresh */ }
  }

  // ---------- paths and nodes ----------

  // ---------- the Outline's entries ----------
  //
  // Plugin ([]) › Layout › Toolbar, Modes, Pages › Page › its columns and rows › controls. Layout, Toolbar, Modes and
  // Pages are the layout's own keys, shown apart: their paths are ["#layout"], ["#toolbar"], ["#modes"], ["#pages"]. A
  // page is its canvas (one column holding one canvas: the saved form of a page's columns and rows), so a page's path
  // is its canvas's; a page laid out in flowed columns (not converted yet) is ["pages", i], or ["#page"] without pages.
  const ENTRY = { layout: ["#layout"], toolbar: ["#toolbar"], modes: ["#modes"], pages: ["#pages"], page: ["#page"] };
  const WIDE = new Set(["plugin", "layout", "toolbar", "modes", "pages"]); // entries whose changes are layout-wide (target.wide)
  const UNDER = new Set(["box", "line"]); // may sit under other items: fit leaves them where they are
  const mayShare = (it) => UNDER.has(kindOf(it)) || (isObj(it) && it.visible_if !== undefined); // and one shown only at times may share its place with another
  /** An item on a canvas in words: its kind, and its label or parameter when it has one ("the knob Rate"). */
  const itemName = (path) => {
    const it = getAt(layout(), path), k = kindOf(it), v = isObj(it) && (typeof it.label === "string" && it.label ? it.label : typeof it[k] === "string" ? it[k] : "");
    return `the ${k || "item"}` + (v ? ` ${v}` : "");
  };
  /**
   * Runs change() (pages moved or deleted) and keeps every page button pointing at the same page. One whose page
   * went is set to 0, which Problems lists until a page is chosen for it (with a message now).
   */
  function followPages(L, change) {
    const before = usesPages() ? L.pages.slice() : null;
    change();
    if (!before) return;
    let lost = 0;
    for (const b of PPB.pageButtons(L)) {
      const a = PPB.pageAction(b.item.page), pg = isNum(a) ? before[a - 1] : null;
      if (!pg) continue;
      const now = Array.isArray(L.pages) ? L.pages.indexOf(pg) : L.columns === pg.columns ? 0 : -1;
      if (now < 0) { b.item.page = 0; lost++; } else b.item.page = now + 1;
    }
    if (lost) toast(`${lost} page button${lost === 1 ? " went" : "s went"} to the deleted page: choose a page for ${lost === 1 ? "it" : "them"} (listed in the messages)`);
  }

  /**
   * Replaces the document (opened, its JSON edited, a new layout): never refused, nothing in it moved. Its items are
   * measured on its own drawing, so it is drawn once before the cells keep their items (else the sizes are the last
   * document's, and items would be moved to fit them).
   */
  function whole(fn, sel) {
    edit(() => { S.opening = true; return fn(); }, sel, { whole: true, after: () => { S.opening = false; keeper.reset(); return true; } });
    S.opening = false;
    S.held = JSON.stringify(S.file); // as opened: fitted columns keep their sizes until it is edited (fitPage)
  }
  /** An edit of the layout as a whole (adding, moving or deleting a page): never refused, like the layout-wide entries' (target.wide). */
  function wideEdit(fn, sel) {
    S.wideEdit = true;
    try { edit(fn, sel); } finally { S.wideEdit = false; }
  }
  /** A canvas's cells as its size and what stands in it make them now (the canvas takes its height while drawing). */
  function cellsNow(c) {
    const A = EC.arrange, cv = getAt(layout(), c), m = {};
    if (!isObj(cv)) return [];
    (cv.canvas || []).forEach((it, i) => {
      const id = isObj(it) && A.sectionRef(it.section);
      if (!id) return;
      const r = placedRect(c.concat("canvas", i)), n = m[id] || (m[id] = { w: 0, h: 0 });
      n.w = Math.max(n.w, r.w); n.h = Math.max(n.h, r.h);
    });
    return A.sections(cv.sections, { x: 0, y: 0, w: Math.round(cv.width) || 0, h: Math.round(cv.height) || 0 }, { all: true, needs: (i, j, b) => m[A.sectionId({ band: b || 0, col: i, row: j })] }).cells;
  }
  /** The pairs of rects ({x, y, w, h}) that overlap, in their order. */
  const overlapping = (list) => {
    const out = [];
    for (let i = 0; i < list.length; i++) for (let j = i + 1; j < list.length; j++) {
      const a = list[i], b = list[j];
      if (a.x < b.x + b.w && b.x < a.x + a.w && a.y < b.y + b.h && b.y < a.y + a.h) out.push([a, b]);
    }
    return out;
  };
  const entryKind = (path) => (path.length === 1 && typeof path[0] === "string" && path[0][0] === "#" ? path[0].slice(1) : null);
  /** The canvas that is page i's columns and rows (i null: the layout without pages), or null for a flowed page. */
  function pageCanvas(i) {
    const L = layout(), base = usesPages() ? ["pages", i] : [], pg = L && getAt(L, base);
    const cols = isObj(pg) ? pg.columns : null;
    if (!Array.isArray(cols) || cols.length !== 1 || !isObj(cols[0]) || !Array.isArray(cols[0].items) || cols[0].items.length !== 1 || kindOf(cols[0].items[0]) !== "canvas") return null;
    return base.concat("columns", 0, "items", 0);
  }
  /** A page's index from any of its paths (null without pages), or undefined when the path isn't in a page. */
  const pageIndexOf = (path) => (usesPages() ? (path[0] === "pages" && isNum(path[1]) ? path[1] : undefined) : null);
  /** The path that stands for page i in the Outline. */
  const pagePath = (i) => pageCanvas(i) || (usesPages() ? ["pages", i] : ENTRY.page);
  /** Whether a path is a page's own canvas. */
  const isPageCanvas = (path) => { const i = pageIndexOf(path); return i !== undefined && EC.path.same(pageCanvas(i) || [], path) && path.length > 0; };
  const isCanvas = (path) => path.length > 0 && kindOf(getAt(layout(), path)) === "canvas";

  /**
   * "plugin" ([]), "layout", "toolbar", "modes", "pages", "page", "column", "item", "footer", "placed", "cell-band",
   * "cell-column", "cell-row" (a page's or a canvas's) or null.
   */
  function nodeType(path) {
    if (path.length === 0) return "plugin";
    const ek = entryKind(path);
    if (ek) return ENTRY[ek] ? ek : null;
    const en = CV && CV.entryOf(path);
    if (en) return en.kind === "band" ? "cell-band" : en.row === null ? "cell-column" : "cell-row";
    const last = path[path.length - 1];
    if (path.includes("canvas")) return typeof last === "number" && path[path.length - 2] === "canvas" && path.indexOf("canvas") === path.length - 2 ? "placed" : null; // an item on a canvas
    if (isPageCanvas(path)) return "page";
    if (last === "footer") return "footer";
    if (typeof last !== "number") return null;
    const parent = path[path.length - 2];
    if (parent === "pages") return "page";
    if (parent === "columns") return "column";
    if (parent === "items" || parent === "row" || parent === "footer") return "item";
    return null;
  }

  /** The node a path points into (for a problem at "…values.min", the knob). */
  function nodeOf(path) {
    if (entryKind(path)) return path;
    const k = path[0];
    if (typeof k === "string" && !["pages", "columns", "footer"].includes(k)) // a layout key: the entry it belongs to
      return k === "toolbar" || k === "search" ? ENTRY.toolbar : k === "mode_colors" ? ENTRY.modes : k === "page_chooser" ? ENTRY.pages
        : ["match", "name", "min_resolved", "refresh", "typing"].includes(k) ? [] : ENTRY.layout;
    for (let n = path.length; n >= 0; n--) {
      const p = path.slice(0, n);
      const t = nodeType(p);
      if (t === "plugin") return [];
      if (t && (t === "footer" || (t.startsWith("cell-") ? CV.entryExists(p) : getAt(layout(), p) !== undefined))) return t === "page" ? pagePath(pageIndexOf(p)) : p;
    }
    return [];
  }
  // ---------- a page's size: the layout's, not set by hand ----------

  /**
   * The empty space seen around the shown page's canvas, in layout units, measured on the preview: from the body's
   * edge (Bitwig's own 4 px included), the bar or its divider, the toolbar row, the stripe or the title line, to the
   * canvas, so the layout's padding, the bar's gap and the page gap are all in it. And how thick a divider
   * between its cells is drawn: a column's own, or every one with "lines". Null for any other canvas.
   */
  const BITWIG_EDGE = 8 / 3; // Bitwig's own padding on each side of a plug-in's body: 4 px at 150%, in units
  /** The empty space seen left and right of a page in Bitwig, in units: the layout's padding and Bitwig's edge, or the bar's gap. */
  const sideSpace = (L) => { const pad = paddingOf(L), bar = PPB.toolbarParts(L); return { left: pad[0] + BITWIG_EDGE, right: pad[1] + (bar.right ? bar.gap : BITWIG_EDGE) }; };
  function seenAround(path) {
    const c = getAt(layout(), path);
    if (!isObj(c) || !isPageCanvas(path)) return null;
    // left and right as fitPage counts them (sideSpace), so a centre and a fitted column always agree
    const lr = sideSpace(layout()), all = isObj(c.sections) && c.sections.lines === true, dw = PT.framework.divider_width;
    const out = { left: lr.left, right: lr.right, top: 0, bottom: 0, line: (d) => (all || d.shown ? dw : 0) };
    // above and under, measured on the drawing (the toolbar row, stripe or title line and the page gap; the bottom padding)
    const res = S.shown;
    if (!res || (usesPages() && res.page !== pageIndexOf(path))) return out;
    const cv = res.padded.querySelector(".pv-canvas"), r = cv && cv.getBoundingClientRect();
    if (!r || !r.width || !(c.width > 0)) return out;
    const k = r.width / Math.round(c.width), b = res.body.getBoundingClientRect(), un = (px) => Math.max(0, px / k);
    const above = [res.toolbar && res.body.querySelector(".pv-toolbar"), res.padded.querySelector(".pv-stripe"), res.titleLine]
      .filter(Boolean).map((e) => e.getBoundingClientRect().bottom).filter((y) => y <= r.top + 0.5);
    const roof = Math.max(b.top, ...above); // the preview's frame above and under the body is Bitwig's 4 px
    out.top = un(r.top - roof) + (roof === b.top ? BITWIG_EDGE : 0);
    out.bottom = un(b.bottom - r.bottom) + BITWIG_EDGE;
    return out;
  }
  const MIN_COLUMN = 54; // an empty column fitted to what stands in it
  // Fit to columns, how a fitted column is sized (the one switch between the two ways; nothing else depends on it):
  // true: the same space seen on both sides of what stands in it (round 7: "Equal gaps, keep fitting"); false: its
  // rightmost item and COLUMN_MARGIN after it (round 6)
  const EQUAL_GAPS = true, COLUMN_MARGIN = 4;
  /** The layout's padding as [left, right, top, bottom]. */
  const paddingOf = (L) => (Array.isArray(L.padding) && L.padding.length === 4 ? L.padding.map((n) => Math.round(n) || 0)
    : [0, 0, 0, 0].map(() => (isNum(L.padding) ? Math.round(L.padding) : PT.framework.padding)));
  /** Whether the layout's width fits its columns (no width written). */
  const fitsColumns = (L) => !(isNum(L.width) && L.width > 0);
  /**
   * The shown page's canvas, sized by the layout: as wide as the layout's width less its padding or, fitted to its
   * columns, each pinned column its pin and the others as wide as what stands in them needs with the same space seen
   * on both sides of it: the space seen left of its leftmost item (the layout's padding and Bitwig's edge, or less a
   * divider line) again right of its rightmost (with the padding and Bitwig's edge or the bar's gap there), so what
   * stands alone in a fitted column is centred. Written as their sizes; MIN_COLUMN when empty. The canvas is as wide as
   * they are together. Until a file that was opened is edited, a column keeps the size it has. (The height is the room the device leaves
   * it: renderPreview.) A right-hand bar is beside the layout: it adds to the device's width only.
   */
  function fitPage() {
    const L = layout(), A = EC.arrange, cp = pageCanvas(usesPages() ? Math.min(S.page, L.pages.length - 1) : null);
    if (!cp) return;
    const c = getAt(L, cp), pad = paddingOf(L);
    if (!fitsColumns(L)) { c.width = Math.max(1, Math.round(L.width) - pad[0] - pad[1]); return; }
    const room = { x: 0, y: 0, w: Math.round(c.width) || 0, h: Math.round(c.height) || 0 };
    // every band is fitted on its own; the page is as wide as the widest, and in a narrower band the last column takes the rest
    const cells = A.sections(c.sections, room, { all: true }).cells, bands = A.bandsOf(isObj(c.sections) ? c.sections : null), many = bands.length > 1;
    const bandOf = (q) => q.band || 0, nOf = bands.map((_, b) => new Set(cells.filter((q) => bandOf(q) === b).map((q) => q.col)).size);
    const reach = nOf.map((n) => new Array(n).fill(0)), start = nOf.map((n) => new Array(n).fill(Infinity));
    // each item measured from its column's left where it was last kept (the keeper's last run): a pinned column made
    // wider moves the columns after it, and their items follow only once the keeper runs again (after this)
    const was = keeper.last(EC.path.text(cp));
    (c.canvas || []).forEach((it, i) => {
      if (!isObj(it)) return;
      const r = placedRect(cp.concat("canvas", i)), id = A.sectionRef(it.section), cell = (id && A.cellById(cells, id)) || A.cellOf(cells, r) || cells[0]; // not in a cell yet: the one it stands in (prepare puts it there)
      if (!cell) return;
      const b = bandOf(cell), left = ((was && was[A.sectionId(cell)]) || cell).x;
      reach[b][cell.col] = Math.max(reach[b][cell.col], r.x - left + r.w);
      start[b][cell.col] = Math.min(start[b][cell.col], r.x - left);
    });
    const lr = sideSpace(L), lines = isObj(c.sections) && c.sections.lines === true;
    const held = S.opening || (S.held !== undefined && JSON.stringify(S.file) === S.held); // opened and not edited yet: nothing changes
    const fits = bands.map((g, b) => {
      const n = nOf[b], cols = (isObj(g) && Array.isArray(g.columns) && g.columns) || [];
      const left = (i) => (i ? -(lines || (isObj(cols[i]) && cols[i].divider === true) ? PT.framework.divider_width : 0) : lr.left); // as seenAround and the canvas's seen count them
      const right = (i) => (i === n - 1 ? lr.right : 0);
      const fitted = EQUAL_GAPS
        ? (v, i) => Math.max(Math.ceil(v - 1e-6), Math.round(v + Math.max(0, start[b][i]) + left(i) - right(i))) // the same space seen on both sides
        : (v) => Math.round(v) + COLUMN_MARGIN;
      const kept = (i) => (n > 1 || many ? (isObj(cols[i]) && isNum(cols[i].size) ? cols[i].size : n === 1 && !many && isNum(c.width) && c.width > 0 ? c.width : null) : isNum(c.width) && c.width > 0 ? c.width : null);
      return reach[b].map((v, i) => A.pinOf((cols[i] || {}).pin) || (held && kept(i) !== null ? Math.round(kept(i)) : v > 0 ? fitted(v, i) : MIN_COLUMN));
    });
    const W = Math.max(...fits.map((w) => w.reduce((a, v) => a + v, 0)));
    if (held && many && isNum(c.width) && c.width > 0) { c.width = Math.round(c.width); return; } // opened: as it was saved
    bands.forEach((g, b) => {
      const widths = fits[b], n = widths.length;
      if (n < 2) return; // one column: the band's full width
      widths[n - 1] += W - widths.reduce((a, v) => a + v, 0); // a narrower band: its last column takes the rest
      if (!Array.isArray(g.columns)) g.columns = [];
      const cols = g.columns;
      widths.forEach((w, i) => { if (!isObj(cols[i])) cols[i] = { rows: [1] }; if (!A.pinOf(cols[i].pin)) cols[i].size = w; });
    });
    c.width = W;
  }
  /**
   * Older keys, put in the new form when a layout is opened: the layout-wide `dividers` becomes each column's divider
   * (Bitwig draws the same), a canvas's `lines` its columns' dividers; `fill_height` goes once every page is columns and
   * rows (their canvas fills the device's height: it had nothing to fill).
   */
  function tidyOld() {
    const L = layout(), all = usesPages() ? L.pages.map((_, i) => i) : [null];
    const divide = (cp) => { const c = getAt(L, cp), s = c.sections; if (s && Array.isArray(s.columns)) s.columns.forEach((col, i) => { if (i && isObj(col)) col.divider = true; }); };
    if (has(L, "dividers")) {
      if (L.dividers === true) for (const i of all) {
        const cp = pageCanvas(i), pg = getAt(L, usesPages() ? ["pages", i] : []);
        if (cp) divide(cp);
        else if (isObj(pg) && Array.isArray(pg.columns)) pg.columns.forEach((col, j) => { if (j && isObj(col)) setKey(col, "divider", true, PPB.orderFor("column")); });
      }
      delete L.dividers;
    }
    for (const i of all) {
      const cp = pageCanvas(i), s = cp && getAt(L, cp).sections;
      if (!isObj(s) || !has(s, "lines")) continue;
      if (s.lines === true) divide(cp);
      delete s.lines;
    }
    if (has(L, "fill_height") && all.every((i) => pageCanvas(i))) delete L.fill_height;
  }

  /** The entry above a node in the Outline (Escape). */
  function upOf(path) {
    const t = nodeType(path);
    if (t === "layout" || t === "plugin") return [];
    if (t === "toolbar" || t === "modes" || t === "pages") return ENTRY.layout;
    if (t === "page") return ENTRY.pages;
    if (t === "cell-row") { const en = CV.entryOf(path); return CV.entryPath(en.container, en.col, null, en.band); }
    if (t === "cell-column" && hasBands(CV.entryOf(path).container)) { const en = CV.entryOf(path); return CV.bandPath(en.container, en.band); }
    if (t === "cell-column" || t === "cell-band") { const c = CV.entryOf(path).container; return isPageCanvas(c) ? c : nodeOf(c); }
    if (t === "placed") { const at = CV.cellOfNode(path); return at ? CV.entryPath(at.container, at.col, at.row, at.band) : nodeOf(path.slice(0, -2)); }
    if (t === "column" && pageIndexOf(path) !== undefined) return pagePath(pageIndexOf(path));
    return nodeOf(path.slice(0, -2));
  }
  /** Whether a path is still a node (after undo). */
  function exists(path) {
    if (!layout()) return !path.length;
    const ek = entryKind(path);
    if (ek) return ek === "page" ? !usesPages() && !pageCanvas(null) : !!ENTRY[ek];
    if (CV && CV.entryOf(path)) return CV.entryExists(path);
    return getAt(layout(), path) !== undefined;
  }

  /** The path of an object in the layout, found by identity. */
  function pathOf(target) {
    let found = null;
    const visit = (o, p) => {
      if (found) return;
      if (o === target) { found = p; return; }
      if (Array.isArray(o)) o.forEach((e, i) => visit(e, p.concat(i)));
      else if (isObj(o)) for (const k of ["pages", "columns", "items", "row", "footer", "canvas"]) if (Array.isArray(o[k])) visit(o[k], p.concat(k));
    };
    visit(layout(), []);
    return found;
  }

  // ---------- loading ----------

  function loadText(text, name) {
    let json;
    try {
      json = JSON.parse(text);
    } catch (e) {
      // not JSON: a BTE theme (a .bte file, or its text pasted)
      if (/\.bte$/i.test(name || "") || /^\s*[^/:{][^:]*:\s*#[0-9a-f]{3,8}\b/im.test(text)) return loadBte(text, name);
      return "Not valid JSON: " + e.message;
    }
    if (PT.isSheet(json)) {
      // developer path only (index.html?dev): preview a Generate Theme Sheet before it becomes default-theme.js
      if (!DEV) return "This is a theme sheet. The designer takes BTE themes (.bte); theme sheets only regenerate default-theme.js (see the README).";
      PT.applySheet(json);
      S.theme = null;
      renderAll();
      toast("Developer: theme sheet previewed over the default theme (not kept)");
      return null;
    }
    if (PPB.isSheet(json)) {
      S.sheet = json;
      S.sheetName = name || (json.plugin ? `${json.plugin.name} ${json.plugin.format}` : "pasted sheet");
      ed.params.open.clear();
      if (!S.file) newLayout(true);
      renderAll();
      toast(`Parameter sheet loaded: ${json.parameters.length} parameters of ${json.plugin ? json.plugin.name : "the plug-in"}`);
      return null;
    }
    if (isObj(json) && (has(json, "match") || has(json, "layouts") || has(json, "columns") || has(json, "pages"))) {
      S.needles = retireNeedles(json); // once, as it opens: said in Problems until another is opened
      whole(() => {
        S.file = json;
        S.li = 0;
        S.fileName = name || "";
        S.page = 0;
        S.view = null; // a device starts in Layout mode
      }, []); // opened as it is: never refused, its problems listed
      const n = Array.isArray(json.layouts) ? `${json.layouts.length} layouts` : "layout";
      toast(`Opened ${n}${name ? " from " + name : ""}`);
      return null;
    }
    return "This is neither a parameter sheet nor a layout.";
  }

  /** A BTE theme file: its colours over the default theme, by Bitwig's colour names. */
  function loadBte(text, name) {
    const theme = PT.parseBte(text, String(name || "").replace(/\.bte$/i, "") || "BTE theme");
    if (!Object.keys(theme.colors).length) return "No colours found: a BTE theme has lines like \"Window background: #2B2D30\".";
    S.theme = theme;
    PT.apply(theme);
    renderAll();
    const im = PT.imported;
    toast(`${im.name}: ${im.applied} colours applied` + (im.unknown.length ? `, ${im.unknown.length} names outside Bitwig ${im.bitwig}'s colour table (not used by shells)` : "") +
      (im.invalid.length ? `, ${im.invalid.length} invalid` : ""));
    return null;
  }

  /**
   * Needle meters (a style of earlier versions) as Bitwig draws them now: its bar meter, at the bar's own size (the size
   * written was the needle's). Changes `o` in place; how many there were.
   */
  function retireNeedles(o) {
    let n = 0;
    const visit = (v) => {
      if (Array.isArray(v)) v.forEach(visit);
      else if (isObj(v)) {
        if (typeof v.meter === "string" && typeof v.style === "string" && v.style.trim().toLowerCase() === "needle") { delete v.style; delete v.width; delete v.height; n++; }
        Object.values(v).forEach(visit);
      }
    };
    visit(o);
    return n;
  }

  const NEW_PADDING = 0; // Bitwig already pads a plug-in's body 4 px on every side
  function newLayout(quiet) {
    const p = S.sheet && S.sheet.plugin;
    // a new design starts blank: one free area, with no padding of its own (Bitwig pads the body)
    const L = { match: p ? { vendor: p.vendor, name: p.name } : { name: "" }, padding: NEW_PADDING, columns: [{ items: [newCanvas()] }] };
    const apply = () => {
      S.needles = 0;
      S.file = L;
      S.li = 0;
      S.fileName = "";
      S.page = 0;
      // the canvas as tall as the room the device has under the toolbar and the title line (measured on the preview)
      const c = L.columns[0].items[0];
      c.height = 40;
      renderPreview();
      c.height = Math.max(40, c.height + Math.floor(S.freeHeight || 0));
    };
    if (quiet) {
      apply();
      ed.sel = [];
    } else whole(apply, []);
  }

  /** Everything back to the beginning: no layout, no parameter sheet, no overlay, the default theme. */
  async function startOver() {
    if (S.file && !(await EC.ask(["Start over? The layout, the parameter sheet and the overlay are cleared, and the theme goes back to Bitwig's default. To keep the layout, download it first."], [["Start Over", "Clear everything", true]]))) return;
    S.sheet = null;
    S.sheetName = "";
    ed.params.open.clear();
    S.theme = null;
    PT.apply(null);
    G.zoom = PT.uiScale;
    G.sync();
    G.clearOverlay();
    S.chain = "";
    $("chain").value = "";
    ed.params.clearFilter();
    ed.history.clear();
    newLayout(true);
    renderAll();
    toast("Started over");
  }

  function unloadSheet() {
    S.sheet = null;
    S.sheetName = "";
    ed.params.open.clear();
    ed.params.clearFilter();
    renderAll();
    toast("Parameter sheet unloaded");
  }

  /** Files opened or dropped: sheets first, so a layout opened with its sheet is checked against it. */
  function openTexts(pairs) {
    const sheet = ([name]) => (/\.parameters\.json$/i.test(name) ? 1 : 0);
    pairs.sort((a, b) => sheet(b) - sheet(a));
    for (const [name, text] of pairs) {
      const err = loadText(text, name);
      if (err) toast(`${name}: ${err}`);
    }
  }

  // ---------- structure edits ----------

  function ensureList(obj, k) {
    if (!Array.isArray(obj[k])) setKey(obj, k, [], PPB.orderFor(obj === layout() ? "layout" : "page"));
    return obj[k];
  }

  /** Where an added item goes: [list, index]. */
  /**
   * Where an added control goes: [list, index]. Rows are assumed: after the selected item (in its row),
   * at the end of the selected row, or at the end of the last row of the selected (or last) column.
   * A new row starts only with Add > Row.
   */
  function insertionPoint(kind) {
    const L = layout();
    const t = nodeType(ed.sel);
    const node = getAt(L, ed.sel);
    if (kind === "row") { // a new row: after the selected row or item's row, else at the end of the column
      if (t === "item") {
        const p = ed.sel[ed.sel.length - 2] === "row" ? ed.sel.slice(0, -2) : ed.sel;
        return [getAt(L, p.slice(0, -1)), p[p.length - 1] + 1];
      }
      const col = t === "column" ? node : lastColumn(L);
      return [col.items || (col.items = []), (col.items || []).length];
    }
    if (kind === "spacer") return spacerPoint(L, t, node);
    if (t === "item" && kindOf(node) === "row") return [node.row || (node.row = []), (node.row || []).length];
    if (t === "item") return [getAt(L, ed.sel.slice(0, -1)), ed.sel[ed.sel.length - 1] + 1];
    if (t === "column") { const r = rowOf(node); return [r, r.length]; }
    if (t === "footer") {
      const owner = getAt(L, ed.sel.slice(0, -1));
      return [ensureList(owner, "footer"), owner.footer.length];
    }
    const r = rowOf(lastColumn(L));
    return [r, r.length];
  }

  /**
   * Where Add › Spacer goes: [list, index, replaced]. A spacer grows along its parent, so it goes into the column
   * (its spare height): after the selected row, or after the row of the selected item. It goes into a row only
   * when the user targets one that has spare width to give: an item selected in a row with its own width, an
   * item or row inside a row, or the footer. An empty row selected in a column becomes the spacer.
   */
  function spacerPoint(L, t, node) {
    const sel = ed.sel;
    if (t === "column") return [node.items || (node.items = []), node.items.length];
    if (t === "footer") { const owner = getAt(L, sel.slice(0, -1)); return [ensureList(owner, "footer"), owner.footer.length]; }
    if (t !== "item") { const c = lastColumn(L); return [c.items || (c.items = []), c.items.length]; }
    const list = getAt(L, sel.slice(0, -1)), at = sel[sel.length - 1], parentKey = sel[sel.length - 2];
    if (parentKey === "row") {
      const row = getAt(L, sel.slice(0, -2));
      if (kindOf(node) === "row" || (isNum(row.width) && row.width > 0)) return [list, at + 1]; // into the row: its spare width
      let p = sel.slice(0, -2); // else into the column (or footer) after the outermost row
      while (p[p.length - 2] === "row") p = p.slice(0, -2);
      return [getAt(L, p.slice(0, -1)), p[p.length - 1] + 1];
    }
    if (kindOf(node) === "row" && parentKey === "items" && !(node.row || []).length) return [list, at, 1]; // an empty row: replaced
    return [list, at + 1];
  }

  /** A spacer in a column-level row moved into the column (its spare height): before the row when it led it, else after; an emptied row goes. */
  function spacerToColumn(spPath) {
    const L = layout();
    const rowPath = spPath.slice(0, -2), row = getAt(L, rowPath), colItems = getAt(L, rowPath.slice(0, -1));
    const ri = rowPath[rowPath.length - 1], si = spPath[spPath.length - 1];
    const [sp] = row.row.splice(si, 1);
    if (!row.row.length) colItems.splice(ri, 1, sp);
    else colItems.splice(si === 0 ? ri : ri + 1, 0, sp);
    return sp;
  }

  function lastColumn(L) {
    const cols = ensureList(getAt(L, pageBase()), "columns");
    if (!cols.length) cols.push(newColumn());
    return cols[cols.length - 1];
  }

  // The designer's defaults, written out in the JSON so the framework draws what the preview shows: controls
  // go side by side in rows, each a cell of the same width; knobs are cells of one size (VintageVerb's:
  // knob 34 in a 54-wide cell), label, knob and value centred, a longer text never widening its cell.
  const CELL_WIDTH = 54, KNOB_SIZE = 34, ROW_GAP = 4;
  const NUMBER_HEIGHT = 17, FADER = [20, 100]; // a new number field (Bitwig's row height) and a new fader's bar, width x height [approx]
  const ARROW_WIDTH = 21; // a page button's arrow: Bitwig's row height, square
  /** A page button's action in words (the Outline). */
  const pageWords = (b) => { const a = PPB.pageAction(b.page); return a === "previous" ? "previous page" : a === "next" ? "next page" : isNum(a) ? `page ${a}` : "no page"; };

  /** The Custom view menu: the views the sheet lists (custom_views, sent by Edit Shell), each added with its roles unassigned. */
  function customViewMenu() {
    const views = (S.sheet && Array.isArray(S.sheet.custom_views)) ? S.sheet.custom_views : [];
    if (!views.length) return [["No custom views", () => toast(S.sheet ? "No enabled mod offers a custom view (they need Framework: Nitro Devices)" : "Open the designer with Edit Shell: the views come with the plug-in's sheet"), "Views come from mods that offer them through Framework: Nitro Devices"]];
    return views.map((v) => [v.label, () => { pendingView = v; target.add("view"); },
      `${v.label} (${v.mod}): ` + [(v.levels || []).length ? `reads the ${v.levels.join(" and ")} level` : "", (v.roles || []).length ? `roles: ${v.roles.map((r) => r.name).join(", ")}` : ""].filter(Boolean).join("; ")]);
  }
  let pendingView = null; // the view Custom view is adding

  function newItem(kind, param) {
    const ref = param ? refFor(param) : "";
    switch (kind) {
      case "view": { // a custom view: its roles, in its order, unassigned
        const v = pendingView || { kind: "", roles: [] };
        pendingView = null;
        const roles = {};
        for (const r of v.roles || []) roles[r.name] = null;
        const it = { view: v.kind, roles };
        if (isNum(v.width) && v.width > 0) it.width = Math.round(v.width); // its own size, written: the page fits it (placeNew), and it can be resized
        if (isNum(v.height) && v.height > 0) it.height = Math.round(v.height);
        return it;
      }
      case "meter": return { meter: "output", style: "bar" };
      case "envelope": return { envelope: { attack: ref } };
      case "text": return { text: "TEXT", font: "Bold" };
      case "page": return { page: "next", width: ARROW_WIDTH }; // a button: the next page, Bitwig's arrow
      case "spacer": return { spacer: true }; // Layouts.item(): no other keys
      case "row": return newRow();
      case "canvas": return newCanvas();
      case "box": return { box: true, width: 60, height: 40, background: "Grey 2" };
      case "line": return { line: "horizontal", width: 100 };
      case "knob": return { knob: ref, size: KNOB_SIZE, width: CELL_WIDTH };
      case "slider": return { slider: ref, direction: "vertical", width: FADER[0], height: FADER[1] }; // offered as the fader: upright (direction turns it)
      case "number": return { number: ref, width: CELL_WIDTH, height: NUMBER_HEIGHT };
      default: return { [kind]: ref, width: CELL_WIDTH }; // dropdown, option list, toggle, value: one cell wide
    }
  }

  const newRow = () => ({ row: [], gap: ROW_GAP });
  // a canvas needs its size; a new one is as wide as a few knobs and, on a new layout, as tall as the room the device has
  const newCanvas = () => ({ canvas: [], width: 6 * CELL_WIDTH, height: 120 });
  const newColumn = () => ({ items: [newRow()] });

  /** The row new controls go into in a column: its last item when that's a row, else a new row at its end. */
  function rowOf(col) {
    if (!Array.isArray(col.items)) col.items = [];
    const last = col.items[col.items.length - 1];
    if (kindOf(last) === "row") return last.row || (last.row = []);
    const r = newRow();
    col.items.push(r);
    return r.row;
  }

  /** How the designer names a parameter: its name, or its ID when another parameter has the same name. */
  function refFor(p) {
    const same = params().filter((q) => q.name.trim().toLowerCase() === p.name.trim().toLowerCase());
    return same.length > 1 ? "id:" + p.id : p.name;
  }

  function add(kind) {
    const L = layout();
    if (!L) return;
    const cv = canvasTarget();
    if (cv && !["column", "footer", "row", "spacer", "canvas"].includes(kind)) return placeEdit(() => placeNew(cv, newItem(kind))); // "page": a page button (pages are added in the Pages entry)
    if (cv && (kind === "row" || kind === "spacer")) return toast(kind === "row" ? "On a canvas, rows are added with Add Row in the Outline" : "No spacer on a canvas: items stand where you put them");
    if (kind === "box" || kind === "line") return toast("Boxes and lines go on a page of columns and rows: Release all (in the Layout) turns a flowed page into one");
    if (kind === "column") return addColumn();
    if (kind === "footer") {
      const owner = getAt(L, pageBase());
      return edit(() => {
        const it = newItem("dropdown");
        ensureList(owner, "footer").push(it);
        return it;
      });
    }
    edit(() => {
      const [list, at, replaced] = insertionPoint(kind);
      const it = newItem(kind);
      list.splice(at, replaced || 0, it);
      return it;
    });
  }

  /** Adds a control for a sheet parameter, with what the sheet suggests waiting for confirmation. */
  function addForParam(p, kind, extra) {
    if (!layout()) newLayout(true);
    const cv = canvasTarget();
    if (cv) return placeEdit(() => {
      const it = newItem(kind, p);
      if (extra) Object.assign(it, extra);
      const h = PPB.paramHints(p);
      if (kind === "knob" && h.values && !it.values) S.pending.set(it, { values: Object.assign({}, h.values, h.curve === "log" ? { curve: "log" } : {}) });
      return placeNew(cv, it);
    });
    edit(() => {
      const [list, at] = insertionPoint();
      const it = newItem(kind, p);
      if (extra) Object.assign(it, extra);
      list.splice(at, 0, it);
      const h = PPB.paramHints(p);
      if (kind === "knob" && h.values && !it.values) S.pending.set(it, { values: Object.assign({}, h.values, h.curve === "log" ? { curve: "log" } : {}) });
      return it;
    });
  }

  /** The canvas cell the selection points at: {container, col, row} (col or row null: none chosen), or null off a canvas. */
  function cellHere() {
    const t = nodeType(ed.sel);
    if (t === "cell-band" || t === "cell-column" || t === "cell-row") return CV.entryOf(ed.sel);
    if (t === "placed") return CV.cellOfNode(ed.sel) || { container: ed.sel.slice(0, -2), band: null, col: null, row: null };
    const cv = canvasTarget();
    return cv ? { container: cv, band: null, col: null, row: null } : null;
  }
  /** Whether a canvas has two or more bands. */
  const hasBands = (cv) => { const s = getAt(layout(), cv).sections; return isObj(s) && Array.isArray(s.bands) && s.bands.length > 1; };
  /** Add Column (the Outline's heading): on a canvas, one of its columns; else a column of the layout. */
  function addColumnHere() {
    if (!layout()) newLayout(true);
    const at = cellHere();
    if (!at) return addColumn();
    if ((at.band === null || at.band === undefined) && hasBands(at.container)) return toast("Select the band to add a column to (or a column, a row or an item in it)");
    edit(() => { const p = CV.addColumn(at.container, at.col, at.band || 0); if (!p.why) ed.select(p, true); });
  }
  /** Add Band (the Outline's heading): a band below the selected one (or at the end), with one column and one row. */
  function addBandHere() {
    if (!layout()) newLayout(true);
    const at = cellHere();
    if (!at) return toast("Add Band is for a page's columns: select a page, a band, a column or something on it");
    const many = hasBands(at.container);
    wideEdit(() => { const p = CV.addBand(at.container, many && at.band !== null && at.band !== undefined ? at.band : null); if (!p.why) ed.select(p, true); });
  }
  /** Add Row (the Outline's heading): a row in the selected column of a canvas, after the selected row. */
  function addRowHere() {
    if (!layout()) newLayout(true);
    const at = cellHere();
    if (!at) return toast("Add Row is for a canvas's columns: select a canvas, one of its columns or something on it. (A row of controls in a column: Add › Row.)");
    const sec = CV.sectionsOf(at.container), band = at.band || 0, cols = sec ? new Set(sec.cells.filter((c) => (c.band || 0) === band).map((c) => c.col)).size : 1;
    if ((at.band === null || at.band === undefined) && hasBands(at.container)) return toast("Select the column to add a row to (or a row or an item in it)");
    if (at.col === null && cols > 1) return toast("Select the column to add a row to (or a row or an item in it)");
    edit(() => { const p = CV.addRow(at.container, at.col === null ? 0 : at.col, at.row, band); if (!p.why) ed.select(p, true); });
  }

  function addColumn() {
    const L = layout();
    edit(() => {
      const t = nodeType(ed.sel);
      const col = newColumn();
      let colPath = null;
      if (t === "column") colPath = ed.sel;
      else if (t === "item") colPath = ed.sel.slice(0, ed.sel.lastIndexOf("columns") + 2);
      if (colPath && colPath.length >= 2 && colPath[colPath.length - 2] === "columns") {
        getAt(L, colPath.slice(0, -1)).splice(colPath[colPath.length - 1] + 1, 0, col);
      } else ensureList(getAt(L, pageBase()), "columns").push(col);
      return col;
    });
  }

  function addPage() {
    const L = layout();
    wideEdit(() => {
      if (!usesPages()) toPages(L);
      const cv = newCanvas(), cur = pageCanvas(Math.min(S.page, L.pages.length - 1));
      if (cur) { cv.width = getAt(L, cur).width; cv.height = getAt(L, cur).height; } // as big as the page shown (both are sized by the layout)
      const pg = { name: "Page " + (L.pages.length + 1), columns: [{ items: [cv] }] };
      L.pages.push(pg);
      S.page = L.pages.length - 1;
      return pg; // selected as its page (target.selected)
    });
  }

  /** columns and footer become the first page. */
  function toPages(L) {
    const pg = { name: "Main", columns: Array.isArray(L.columns) ? L.columns : [{ items: [] }] };
    if (has(L, "footer")) pg.footer = L.footer;
    delete L.footer;
    const keys = Object.keys(L);
    const entries = keys.map((k) => (k === "columns" ? ["pages", [pg]] : [k, L[k]]));
    if (!keys.includes("columns")) entries.push(["pages", [pg]]);
    for (const k of keys) delete L[k];
    for (const [k, v] of entries) L[k] = v;
  }

  /** A single page becomes columns (and footer) again. */
  function fromPages(L) {
    const pg = L.pages[0];
    const keys = Object.keys(L);
    const entries = [];
    for (const k of keys) {
      if (k === "pages") {
        entries.push(["columns", pg.columns || []]);
        if (pg.footer) entries.push(["footer", pg.footer]);
      } else if (k !== "page_chooser" && k !== "page_wrap") entries.push([k, L[k]]);
    }
    for (const k of keys) delete L[k];
    for (const [k, v] of entries) L[k] = v;
  }

  function removeNode(path) {
    const L = layout();
    const t = nodeType(path);
    if (["plugin", "layout", "toolbar", "modes", "pages"].includes(t)) return;
    if (t === "page") {
      const i = pageIndexOf(path);
      if (!usesPages() || L.pages.length < 2) return toast("A layout keeps at least one page");
      if (L.pages.length === 2) return wideEdit(() => { followPages(L, () => { L.pages.splice(i, 1); S.page = 0; fromPages(L); }); const c = pageCanvas(null); if (c) ed.select(c, true); else ed.select(ENTRY.page, true); }); // one page left: the layout without pages
      return wideEdit(() => { followPages(L, () => L.pages.splice(i, 1)); S.page = Math.max(0, Math.min(i, L.pages.length - 1)); }, pagePath(Math.max(0, Math.min(i, L.pages.length - 2))));
    }
    if (t === "cell-band") return wideEdit(() => { const p = CV.removeEntry(path); if (!p.why) ed.select(p, true); });
    if (t === "cell-column" || t === "cell-row") {
      const en = CV.entryOf(path), sec = CV.sectionsOf(en.container), cells = sec ? sec.cells.filter((c) => (c.band || 0) === en.band) : [];
      const many = t === "cell-column" ? new Set(cells.map((c) => c.col)).size > 1 : cells.filter((c) => c.col === en.col).length > 1;
      if (!many) return toast(t === "cell-column" ? (hasBands(en.container) ? "A band keeps at least one column: delete the band instead" : "A page keeps at least one column") : "A column keeps at least one row");
      return edit(() => { const p = CV.removeEntry(path); if (!p.why) ed.select(p, true); });
    }
    if (t === "footer") {
      edit(() => delete getAt(L, path.slice(0, -1)).footer, path.slice(0, -1));
      return;
    }
    const list = getAt(L, path.slice(0, -1));
    const i = path[path.length - 1];
    edit(() => {
      list.splice(i, 1);
      if (t === "page") S.page = Math.max(0, Math.min(S.page, list.length - 1));
    }, list.length > 1 ? path.slice(0, -1).concat(Math.max(0, Math.min(i, list.length - 2))) : nodeOf(path.slice(0, -2)));
  }

  function moveBy(path, d) {
    const list = getAt(layout(), path.slice(0, -1));
    const i = path[path.length - 1];
    if (!Array.isArray(list) || i + d < 0 || i + d >= list.length) return;
    edit(() => {
      const [n] = list.splice(i, 1);
      list.splice(i + d, 0, n);
      return n;
    });
  }

  function duplicate(path) {
    const list = getAt(layout(), path.slice(0, -1));
    const i = path[path.length - 1], placed = nodeType(path) === "placed", near = placed ? Object.assign({}, placedRect(path)) : null;
    let copy = null;
    placing(() => edit(() => {
      copy = JSON.parse(JSON.stringify(list[i]));
      list.splice(i + 1, 0, copy);
      return copy;
    }, undefined, placed ? { after: () => { // below it first, not over it (inside its cell; beside it only where the cell grows across)
      const opts = { below: true }, moved = clearSpot(copy, near, opts);
      if (!opts.why) return moved;
      list.splice(list.indexOf(copy), 1); // no room for it: none is made, saying why
      setTimeout(() => toast(`Can't duplicate: ${opts.why}`));
      return true;
    } } : undefined));
  }

  function wrapInRow(path) {
    const list = getAt(layout(), path.slice(0, -1));
    const i = path[path.length - 1];
    edit(() => {
      const row = { row: [list[i]] };
      list[i] = row;
      return row;
    });
  }

  const CANT_MERGE = (what) => `${what} stays: it and an item in it each have conditions, and one of them holds with any of several, which can't be put together. Change one to all, or remove it`;
  function unwrapRow(path) {
    const list = getAt(layout(), path.slice(0, -1));
    const i = path[path.length - 1];
    const kids = PPB.handDown(list[i], list[i].row || []); // its Visible if and Enabled if go on to its items
    if (!kids) return toast(CANT_MERGE("The row"));
    edit(() => {
      list.splice(i, 1, ...kids);
      return kids[0] || null;
    }, kids.length ? undefined : path.slice(0, -1).length ? nodeOf(path.slice(0, -1)) : []);
  }

  /**
   * Drag and drop. payload: {path} of a node, or {param} from the sheet. target: a node path;
   * "into" drops into a container (column, row, footer, page), otherwise before the target.
   */
  function drop(payload, target, into) {
    const L = layout();
    const tType = nodeType(target);
    if (payload.path && nodeType(payload.path) === "placed") return dropPlaced(payload.path, target);
    const sType = payload.path ? nodeType(payload.path) : "item";
    // a page is moved as the page, and holds what is dropped on it: its canvas, or its flowed columns
    const pageAt = (p) => { const i = pageIndexOf(p); return i === null || i === undefined ? [] : ["pages", i]; };
    if (tType === "page") {
      const cv = pageCanvas(pageIndexOf(target) === undefined ? null : pageIndexOf(target));
      if (cv && sType === "item") return dropOnCanvas(payload, cv, null);
      target = pageAt(target);
    }
    if (sType === "page") payload = { path: pageAt(payload.path) };
    const src = payload.path ? getAt(L, payload.path) : null;
    let list = null, at = 0;
    if (sType === "item") {
      if (into && tType === "column") { const c = getAt(L, target); list = c.items || (c.items = []); at = list.length; }
      else if (into && tType === "item" && kindOf(getAt(L, target)) === "row") { const r = getAt(L, target); list = r.row; at = list.length; }
      else if (into && tType === "footer") { const o = getAt(L, target.slice(0, -1)); list = ensureList(o, "footer"); at = list.length; }
      else if (tType === "item") { list = getAt(L, target.slice(0, -1)); at = target[target.length - 1]; }
    } else if (sType === "column") {
      if (into && tType === "page") { const p = getAt(L, target); list = p.columns || (p.columns = []); at = list.length; }
      else if (tType === "column") { list = getAt(L, target.slice(0, -1)); at = target[target.length - 1]; }
    } else if (sType === "page" && tType === "page") {
      list = L.pages;
      at = target[target.length - 1];
    }
    if (!list) return toast("It can't go there");
    if (payload.path && startsWith(target, payload.path)) return; // into itself
    if (payload.param) return addAt(payload.param, list, at);
    const from = getAt(L, payload.path.slice(0, -1));
    const fi = payload.path[payload.path.length - 1];
    (list === L.pages ? wideEdit : edit)(() => { // pages moved: layout-wide (never refused)
      const move = () => {
        if (from === list && fi < at) at--;
        from.splice(fi, 1);
        list.splice(at, 0, src);
      };
      if (list === L.pages) followPages(L, move); // page buttons keep their page
      else move();
      return src;
    });
  }

  function addAt(p, list, at) {
    const h = PPB.paramHints(p);
    const kind = h.toggle ? "toggle" : h.stepped && p.steps > 2 ? "dropdown" : "knob";
    edit(() => {
      const it = newItem(kind, p);
      list.splice(at, 0, it);
      if (kind === "knob" && h.values) S.pending.set(it, { values: Object.assign({}, h.values, h.curve === "log" ? { curve: "log" } : {}) });
      return it;
    });
  }

  // ---------- problems ----------

  function computeProblems() {
    const L = layout();
    if (!S.file) return null;
    const pre = prefix();
    const out = PPB.validate(S.file, S.sheet).map((p) => Object.assign({}, p, { path: startsWith(p.path, pre) ? p.path.slice(pre.length) : null }));
    // fonts and colours the designer doesn't know (others in the theme work too; the preview approximates them)
    const fontKeys = ["font", "value_font", "header_font", "title_font", "label_font"];
    const colourKeys = ["color", "value_color", "header_color", "title_color", "label_color", "background", "fill_color", "display_color"];
    // with a theme sheet the names are the theme's own: a name it lacks is one Bitwig doesn't know either
    const themed = !!PT.imported;
    const check = (o, p) => {
      for (const k of fontKeys) if (typeof o[k] === "string" && o[k].trim() && !PT.font(o[k]).known)
        out.push(themed ? { level: "warning", path: p.concat(k), message: `font "${o[k]}" isn't in the theme: Bitwig logs it and uses its default font` }
          : { level: "info", path: p.concat(k), message: `font "${o[k]}" isn't one the designer knows: the preview shows Default (Bitwig logs an unknown name and uses its default font)` });
      for (const k of colourKeys) if (typeof o[k] === "string" && o[k].trim() && !PT.colour(o[k]) && !(k === "display_color" && o[k].trim().toLowerCase() === "none"))
        out.push(themed ? { level: "warning", path: p.concat(k), message: `colour "${o[k]}" isn't in the theme: Bitwig logs it and leaves it out` }
          : { level: "info", path: p.concat(k), message: `colour "${o[k]}" isn't one the designer knows: the preview leaves it out (a theme colour name works in Bitwig if the theme has it)` });
    };
    if (isObj(L)) {
      check(L, []);
      if (isObj(L.stripe)) check({ color: L.stripe.color }, ["stripe"]);
      if (isObj(L.mode_colors) && isObj(L.mode_colors.map))
        for (const [k, v] of Object.entries(L.mode_colors.map)) {
          if (isObj(v)) for (const [t, c] of Object.entries(v)) check({ color: c }, ["mode_colors", "map", k, t]);
          else check({ color: v }, ["mode_colors", "map", k]);
        }
      const cols = (list, p) => Array.isArray(list) && list.forEach((c, i) => isObj(c) && check(c, p.concat(i)));
      if (Array.isArray(L.pages)) L.pages.forEach((pg, i) => isObj(pg) && cols(pg.columns, ["pages", i, "columns"]));
      else cols(L.columns, ["columns"]);
      const styleCheck = (name, list, p, what) => {
        if (typeof name !== "string" || !name.trim() || list.includes(name.trim())) return;
        out.push({ level: themed ? "warning" : "info", path: p, message: `${what} "${name}" isn't one of the theme's: Bitwig logs it and uses its own` });
      };
      if (isObj(L.toolbar)) styleCheck(L.toolbar.style, buttonStyleList(), ["toolbar", "style"], "button style");
      PPB.walkItems(L, [], (it, p) => {
        if (kindOf(it) === "spacer") spacerCheck(L, p);
        if (kindOf(it) === "dropdown") styleCheck(it.style, dropdownStyleList(), p.concat("style"), "dropdown style");
        if (kindOf(it) === "options") styleCheck(it.style, optionStyleList(), p.concat("style"), "button group style");
        if (kindOf(it) === "toggle" || kindOf(it) === "button") styleCheck(it.style, buttonStyleList(), p.concat("style"), "button style");
        check(it, p);
        if (isObj(it.label) && it.label.icon) out.push({ level: "info", path: p.concat("label"), message: `icon "${it.label.icon}" is one of Bitwig's files: the preview shows a placeholder` });
      });
    }
    /** A spacer that can't take anything where it is (Panels: a Filler in a row with no spare width takes 0). */
    function spacerCheck(L, p) {
      const parent = p[p.length - 2];
      if (parent === "footer") return out.push({ level: "warning", path: p, message: "a spacer in the footer takes nothing: the footer row is as wide as its items (put it in a footer row with a width)" });
      if (parent !== "row") return;
      const rowPath = p.slice(0, -2), row = getAt(L, rowPath);
      if (rowPath[rowPath.length - 2] !== "items") return; // a row inside a row: its width depends on its cell
      if (row.row.every((c) => kindOf(c) === "spacer"))
        return out.push({ level: "warning", path: p, message: "a row holding only spacers takes spare width, not the column's spare height: select the spacer and press Move to column" });
      const col = getAt(L, rowPath.slice(0, -2));
      if (!(isNum(row.width) && row.width > 0) && !(isObj(col) && isNum(col.width) && col.width > 0))
        out.push({ level: "warning", path: p, message: "this spacer's row has no spare width (no width on the row or its column): it takes nothing; give the row a width, or Move to column for spare height" });
    }
    for (const o of S.oversize || []) out.push(o); // bigger than the section it is kept in (prepare)
    if (S.needles) out.push({ level: "info", path: null, message: `${S.needles} needle meter${S.needles > 1 ? "s" : ""} in this file: the needle style is no longer offered, so ${S.needles > 1 ? "they are" : "it is"} Bitwig's bar meter now, at the bar's own size. Save keeps the change` });
    return out;
  }

  // ---------- rendering ----------

  // the names the inspector offers: the imported theme's, else the framework README's
  const fontList = () => PT.fontNames || PPB.FONTS;
  const colourList = () => PT.colourNames || PPB.COLOURS;
  /** A band's, column's or row's background field (Editor Server's entryFields): the theme's colours, or #rrggbb[aa]. */
  const sectionFill = () => ({ list: colourList(), title: "A theme colour or #rrggbb[aa] filling this whole section, under its dividers and everything in it: a row's over its column's, a column's over its band's. Where its section touches the layout's edge it runs on to the device's edge (not over a title line or a footer; beside a right-hand bar or under Bitwig's toolbar row, to the shell's edge). Mode colours tint it as the layout's background (Modes: background)" });
  const buttonStyleList = () => PT.buttonStyles || PPB.BUTTON_STYLES;
  const dropdownStyleList = () => PT.dropdownStyles || PPB.DROPDOWN_STYLES;
  const optionStyleList = () => PT.optionStyles || PPB.OPTION_STYLES;
  const knobStyleList = () => PT.knobStyleNames || PPB.KNOB_STYLES;

  /** The Basics window, with the numbers of the theme and the framework in use. */
  function fillBasics() {
    const F = PT.framework, def = PT.fonts["default"] || {};
    const set = (id, v) => { const e = $(id); if (e) e.textContent = v; };
    set("bx-scale", Math.round(PT.uiScale * 100) + "%");
    set("bx-scale-px", fmt(PT.uiScale));
    set("bx-avail", fmt(PT.sizes.available));
    set("bx-toolbar", fmt(PT.sizes.toolbar));
    set("bx-usable", fmt(PT.sizes.available - PT.sizes.toolbar));
    const steps = PV.steps(PT.uiScale, F.min_zoom).slice(1), last = steps.length ? steps[steps.length - 1].zoom : 1;
    set("bx-minzoom", Math.round(F.min_zoom * 100) + "%");
    set("bx-steps", steps.map((s) => Math.round(s.zoom * 100) + "%").join(", ") || "none");
    set("bx-maxlayout", fmt((PT.sizes.available - PT.sizes.toolbar) / last));
    set("bx-row", fmt(PT.sizes.row));
    set("bx-label", fmt(def.height || 13.2));
    set("bx-label2", fmt(def.height || 13.2));
    set("bx-line2", F.line_gap);
    set("bx-pad", F.padding); set("bx-lgap", F.layout_gap); set("bx-cgap", F.column_gap); set("bx-rgap", F.row_gap);
    set("bx-pgap", F.page_gap); set("bx-line", F.line_gap); set("bx-bg", F.background_padding);
    set("bx-knob", ["tiny", "small", "normal", "large", "huge"].map((k) => `${k} ${fmt(PT.sizes.knob[k].w)}×${fmt(PT.sizes.knob[k].h)}`).join(", "));
  }

  function renderTop() {
    const t = $("theme-status");
    const im = PT.imported;
    t.textContent = !im ? "Theme: built-in, partly approximate" : im.bte ? `Theme: ${im.name} (BTE)` : `Theme: Bitwig ${im.bitwig} default`;
    t.title = im && im.bte ? `${im.applied} colours applied over Bitwig ${im.bitwig}'s default theme` +
      (im.unknown.length ? `; outside Bitwig's colour table, not used by shells (EQ and Note FX keys, or unknown): ${im.unknown.slice(0, 12).join(", ")}${im.unknown.length > 12 ? ", ..." : ""}` : "") +
      (im.invalid.length ? `; invalid: ${im.invalid.join(", ")}` : "") + (im.gradient === false ? "; Gradient: false" : "") +
      ". Fonts, knob sizes and spacing are the default theme's."
      : "Another theme: drop its BTE theme file (.bte) here";
    $("b-theme-clear").hidden = !im || im.builtIn;
    const pick = $("layout-pick");
    if (S.file && Array.isArray(S.file.layouts)) {
      pick.hidden = false;
      pick.innerHTML = "";
      S.file.layouts.forEach((l, i) => pick.append(new Option(`Layout ${i + 1}: ${(l && l.match && l.match.name) || "?"}`, i)));
      pick.value = String(S.li);
    } else pick.hidden = true;
    $("b-sheet-clear").hidden = !S.sheet;
  }

  // outline
  function outline() {
    const L = layout();
    if (!L) return { empty: "Open or paste a parameter sheet or a layout, or press New." };
    const resolved = PPB.resolveLayout(L, params());
    const items = (list, p, parent) => {
      const rows = (list || []).map((it, i) => {
        const ip = p.concat(i);
        const k = kindOf(it);
        if (k === "row") return { path: ip, kind: "row", name: `${(it.row || []).length} items`, draggable: true, kids: items(it.row, ip.concat("row"), ip) };
        if (k === "canvas") return { path: ip, kind: k, name: `${Array.isArray(it.canvas) ? it.canvas.length : 0} items, placed freely`, draggable: true, badge: isNum(it.width) && isNum(it.height) ? `${it.width} x ${it.height}` : "",
          kids: CV.outlineRows(ip, placedRow) }; // its columns and rows, each item under its cell
        let name = k === "envelope" ? PPB.envelopeSegments(it).map((s) => s.key[0].toUpperCase()).join("") || "(empty)" : k === "spacer" ? "spare space" : k === "page" ? pageWords(it) : k ? String(it[k]) : "?";
        if (k && it.label !== undefined) name = (typeof it.label === "string" ? it.label : it.label === false ? "(no label)" : isObj(it.label) ? "(icon)" : "(bad label)") + " ← " + name;
        const prm = resolved.get(key(ip));
        return { path: ip, kind: k === "page" ? "button" : k === "slider" ? "fader" : k || "?", name, draggable: true, badge: prm ? "#" + prm.index : k === "text" || k === "meter" || k === "view" || k === "spacer" || k === "page" ? "" : S.sheet ? "?" : "" };
      });
      return rows.concat({ zone: parent });
    };
    const columns = (cols, p) => (cols || []).map((c, i) => {
      const cp = p.concat(i);
      const h = isObj(c) && c.header !== undefined && c.header !== "" ? `"${c.header}"` : `${i + 1}`;
      return { path: cp, kind: "column", name: h, draggable: true, badge: isObj(c) && isNum(c.width) ? c.width + "u" : "", kids: items(isObj(c) ? c.items : [], cp.concat("items"), cp) };
    });
    const footer = (o, p) => ({ path: p, kind: "footer", name: o && Array.isArray(o.footer) ? `${o.footer.length} items` : "(none)", kids: items(o && o.footer, p, p) });
    const placedRow = (cp) => { // an item on a canvas, under its cell (in drawing order); dragged to another row, column or band, or before another item
      const c = getAt(L, cp), ck = kindOf(c);
      const nm = ck === "box" ? "box" : ck === "line" ? `${c.line} line` : ck === "envelope" ? PPB.envelopeSegments(c).map((s) => s.key[0].toUpperCase()).join("") || "(empty)" : ck ? (typeof c.label === "string" ? c.label + " ← " : "") + (ck === "page" ? pageWords(c) : String(c[ck])) : "?";
      const prm = resolved.get(key(cp));
      return { path: cp, kind: ck === "page" ? "button" : ck || "?", name: nm, draggable: true, badge: prm ? "#" + prm.index : `${isNum(c.x) ? Math.round(c.x) : 0}, ${isNum(c.y) ? Math.round(c.y) : 0}` };
    };
    const page = (pg, i) => { // a page: its own columns and rows (its canvas), or its flowed columns until it is converted
      const base = usesPages() ? ["pages", i] : [], cv = pageCanvas(usesPages() ? i : null), foot = isObj(pg) && Array.isArray(pg.footer) ? [footer(pg, base.concat("footer"))] : [];
      return { path: pagePath(usesPages() ? i : null), name: usesPages() && isObj(pg) && pg.name ? String(pg.name) : String(i + 1), draggable: usesPages(), container: cv,
        kids: cv ? null : columns(isObj(pg) ? pg.columns : [], base.concat("columns")).concat({ zone: base.length ? base : ENTRY.page }), after: foot,
        badge: cv ? "" : "flowed" };
    };
    const P = PPB.toolbarParts(L);
    const rows = CV.tree({
      root: { path: [], kind: "plugin", name: (L.match && L.match.name) || "(no name)" },
      layout: { path: ENTRY.layout, name: "", badge: isNum(L.width) && L.width > 0 ? `${Math.round(L.width)} wide` : "flexible" },
      entries: [
        { path: ENTRY.toolbar, kind: "toolbar", name: (L.toolbar === false ? "none" : P.right ? "bar on the right" : isObj(L.toolbar) && Object.keys(L.toolbar).some((k) => k !== "page_pieces") ? "chosen pieces" : "Bitwig's row") + (P.pagePieces && P.pagePieces.length ? " + page buttons" : "") },
        { path: ENTRY.modes, kind: "modes", name: isObj(L.mode_colors) ? String(L.mode_colors.param || "") : "none" },
      ],
      pages: { path: ENTRY.pages, name: "", badge: usesPages() ? `${L.pages.length}` : "1", list: (usesPages() ? L.pages : [L]).map(page) },
      item: placedRow,
    });
    return { rows };
  }
  /** A page's name: its own, or "Page n". */
  const pageName = (i) => { const pg = i === null || i === undefined ? null : layout().pages[i]; return (isObj(pg) && pg.name) || `Page ${(i || 0) + 1}`; };

  /** Dropping on a container row (column, row, footer, page) puts it inside, unless near its top edge. */
  function dropsInto(payload, path, fraction) {
    const t = nodeType(path);
    if (payload.path && nodeType(payload.path) === "placed") return /^cell-/.test(t); // onto a band, column or row: into it; onto an item: before it
    const n = getAt(layout(), path);
    const sType = payload.path ? nodeType(payload.path) : null;
    if (t === "footer" || (t === "page" && sType === "column")) return true;
    const container = (t === "column" || (t === "item" && kindOf(n) === "row")) && (!payload.path || sType === "item");
    return container && fraction > 0.35;
  }

  // preview
  /**
   * The preview inside the device's real limits: the body is the chain's available height (HeightFit:
   * the body's visible height, measured in Bitwig; 213 units in the user's log), Bitwig's toolbar on top,
   * the layout's zones labelled beside it, free room or overflow, the zoom Bitwig applies (HeightFit:
   * the largest of its steps at which the layout fits, not below min_zoom), rulers in layout units and Bitwig's default width.
   * The figures (what the layout needs, its parts, the free height, the zoom) are Bitwig's, counted in whole
   * pixels at the chosen UI scale (PV.heights); the drawing isn't rounded, so it can be a few units taller than
   * they say, and is then drawn a little smaller to end where Bitwig's does.
   */
  /**
   * Bitwig cuts every item on a canvas at its box (its x, y, width and height), as the preview does: an item whose
   * drawing (a knob and its arc, a button, a dropdown) reaches past it is listed in Problems, measured as drawn.
   * Texts are cut at the box by both, so they don't count. Added to the problems the check found before drawing.
   */
  function clippedProblems(body) {
    if (!ed.problems) return;
    const ORDER = { error: 0, warning: 1, info: 2 }, out = [];
    for (const n of body.querySelectorAll(".pv-placed:not(.pv-shape)")) {
      const r = EC.geo.rect(n, body);
      let l = 0, rt = 0, t = 0, b = 0;
      for (const c of n.querySelectorAll("svg, .pv-dropdown, .pv-options, .pv-button, .pv-slider, .pv-number, .pv-fader")) {
        const q = EC.geo.rect(c, body);
        l = Math.max(l, r.x - q.x); rt = Math.max(rt, q.x + q.w - (r.x + r.w));
        t = Math.max(t, r.y - q.y); b = Math.max(b, q.y + q.h - (r.y + r.h));
      }
      const [L1, R1, T1, B1] = [l, rt, t, b].map((v) => Math.round(v));
      const path = JSON.parse(n.dataset.path), it = getAt(layout(), path);
      if (Math.max(L1, R1, T1, B1) < 1) continue;
      const W = Math.round(r.w) + L1 + R1, H = Math.round(r.h) + T1 + B1;
      const sides = [L1 && "left", R1 && "right", T1 && "top", B1 && "bottom"].filter(Boolean);
      const where = sides.length > 1 ? sides.slice(0, -1).join(", ") + " and " + sides[sides.length - 1] : sides[0];
      const fix = [L1 + R1 ? `${W} wide` : null, T1 + B1 ? `${H} high` : null].filter(Boolean).join(" and ");
      out.push({ level: "warning", path, clipped: true,
        message: `${itemName(path)} is drawn past its box on the ${where} (${Math.round(r.w)} × ${Math.round(r.h)}): Bitwig cuts it there. Make the box ${fix}` +
          (kindOf(it) === "knob" ? ", or the knob smaller" : "") + (T1 && !isNum(it.height) ? " (it stands too high: move it down)" : "") });
      n.classList.add("pv-clipped");
      if (!ed.levels.has(key(path))) { ed.levels.set(key(path), "warning"); n.classList.add("pv-warning"); }
    }
    ed.problems = ed.problems.filter((p) => !p.clipped).concat(out).sort((a, b) => ORDER[a.level] - ORDER[b.level]);
  }

  function renderPreview() {
    const L = layout();
    S.fit = null; // measured again below (target.refused reads it)
    S.shown = null; // the drawn page, for seenAround
    G.clear(!L);
    if (!L) return;
    let res;
    try {
      res = PV.render({ layout: L, sheet: shownSheet(), page: S.page, selected: key(ed.sel), selectedKeys: new Set(ed.selection.map(key)), problems: ed.levels, mode: S.modePreview, view: S.view });
    } catch (e) {
      G.note("The preview can't draw this layout yet: " + e.message);
      return;
    }
    S.page = res.page;
    if (res.viewing) return previewOtherView(res);
    S.shown = res;
    const show = G.show;
    const frame = G.frame(res.node, { top: show.rulers ? 22 : 6, left: show.rulers ? 30 : 6, right: (show.zones ? 190 : 8) + (guideColumn() ? 92 : 0), bottom: 30 }); // room for the guides, in units
    if (show.boxes) res.node.classList.add("pv-boxes");
    PV.edgeFills(res); // section backgrounds out to the body's edge, as the body paints them (SectionEdges)

    const body = res.body, padded = res.padded;
    clippedProblems(body);
    if (ed.selection.length === 1 && nodeType(ed.sel) === "placed") { // the corner that resizes it (the core's canvas)
      const t = JSON.stringify(ed.sel), n = [...body.querySelectorAll(".pv-placed")].find((e) => e.dataset.path === t);
      if (n) n.append(Object.assign(document.createElement("div"), { className: "pv-handle", title: "Drag to resize" }));
    }
    const TB = res.toolbar ? PT.sizes.toolbar : 0;
    const avail = parseFloat(S.chain) > 0 ? parseFloat(S.chain) : PT.sizes.available;
    const scaleUI = G.zoom, full = PV.heights(res, scaleUI); // Bitwig's pixels at the chosen UI scale
    const un = (px) => px / scaleUI;
    const barPx = PV.pixels(TB, scaleUI), layoutU = un(full.layout);
    let layoutH = padded.offsetHeight; // as drawn
    // HeightFit: what the body needs is its minimum height. The right-hand bar sits beside the page area, so it
    // counts only when its button stack is taller than the layout (then it sets the minimum)
    const bp = PPB.toolbarParts(L);
    const barEl = res.body.querySelector(".pv-rightbar");
    let barMin = 0;
    if (bp.right && barEl) {
      const kids = [...barEl.children];
      const buttons = kids.filter((k) => k.classList.contains("pv-barbtn")).length;
      barMin = un((2 + Math.max(0, kids.length - 1)) * PV.pixels(bp.gap, scaleUI) + buttons * PV.pixels(bp.size, scaleUI)); // gaps above, under and between
    }
    const needed = Math.max(un(barPx) + layoutU, barMin);
    // fill_height (Panels.columns): when the layout fits, the shown page's row of columns takes the spare
    // height, so the columns (backgrounds, dividers) reach the bottom (or the footer), at its zoom
    // HeightFit: the layout (not the toolbar) zooms down to the largest step at which it fits, to at most min_zoom
    const steps = PV.steps(scaleUI, PT.framework.min_zoom);
    let step, H, fits; // its step, its heights there, whether it fits
    for (step of steps) {
      H = step.zoom === 1 ? full : PV.heights(res, step.at);
      fits = Math.max(un(barPx) + un(H.layout), barMin) - avail <= 0.005 * un(H.layout); // HeightFit.fits: to half a percent, about a pixel
      if (fits) break;
    }
    const fitZoom = step.zoom;
    if (!show.fit) H = full;
    let zoom = show.fit ? fitZoom : 1;
    const neededThere = Math.max(un(barPx) + un(H.layout), barMin); // at the zoom shown
    let spare = 0;
    const colsRow = res.view.classList.contains("pv-columnsrow") ? res.view : res.view.querySelector(".pv-columnsrow");
    if (L.fill_height === true && colsRow && neededThere < avail) {
      spare = avail - neededThere;
      const drawnSpare = (avail - Math.max(TB + layoutH * zoom, barMin)) / zoom; // what the drawing has left
      if (drawnSpare > 0) colsRow.style.minHeight = colsRow.offsetHeight + drawnSpare + "px";
      layoutH = padded.offsetHeight;
    }
    const filled = layoutU + (fitZoom === 1 ? spare : 0); // the layout's own part, with fill_height down to the bottom
    for (const s of res.view.querySelectorAll(".pv-spaceritem")) s.title = s.classList.contains("pv-spacer-h")
      ? `spacer: ${fmt(s.offsetWidth)} units of the row's spare width` : `spacer: ${fmt(s.offsetHeight)} units of the column's spare height`;
    const barRight = bp.right ? bp.barWidth : 0; // the free and overflow zones cover the page area only
    const figBottom = un(barPx) + un(H.layout) + spare;
    const ends = fits && (show.fit || fitZoom === 1); // at that zoom it ends with the device
    if (show.fit && ends && TB + layoutH * zoom > avail) zoom = (avail - TB) / layoutH; // the drawing ends with the device, as Bitwig's does
    body.style.height = avail + "px";
    if (zoom < 1) {
      padded.style.transformOrigin = "0 0";
      padded.style.transform = `scale(${zoom})`;
      padded.style.marginBottom = `${-layoutH * (1 - zoom)}px`;
    }
    const drawnBottom = TB + layoutH * zoom;

    // zones, top to bottom (unscaled measurements, the layout's scaled by the zoom)
    const top0 = body.getBoundingClientRect().top;
    const scale = body.getBoundingClientRect().height / body.offsetHeight || 1; // the stage's own CSS scale (set below: none yet)
    const at = (el) => (el.getBoundingClientRect().top - top0) / scale;
    const ht = (el) => el.getBoundingClientRect().height / scale;
    const padTop = parseFloat(padded.style.paddingTop) || 0, padBottom = parseFloat(padded.style.paddingBottom) || 0;
    const zones = [];
    if (TB) zones.push({ name: "Bitwig's toolbar", y: 0, h: TB, n: un(barPx), cls: "z-bitwig", why: `Bitwig's plug-in toolbar (tabs, search): ${TB} units, measured from Bitwig's log` });
    const stripe = padded.querySelector(".pv-stripe");
    const stripeH = stripe ? stripe.offsetHeight : 0;
    if (stripeH) zones.push({ name: "stripe", y: TB, h: stripeH * zoom, n: un(H.stripe), cls: "z-title", why: "The layout's stripe, above its top padding (height " + stripeH + ")" });
    zones.push({ name: "layout padding top", y: TB + stripeH * zoom, h: (padTop - stripeH) * zoom, n: un(H.padTop), cls: "z-pad", select: ENTRY.layout,
      why: `The layout's padding, top (${fmt(padTop - stripeH)}; default ${PT.framework.padding}): click to edit the layout` });
    if (res.titleLine) {
      const arrowOnly = L.title === false && res.pages < 2;
      zones.push({ name: arrowOnly ? "arrow line" : "title line", y: at(res.titleLine), h: ht(res.titleLine), n: un(H.title), cls: "z-title",
        why: arrowOnly ? "No toolbar row and no title: a line for Bitwig's container button (→) alone" :
          "The plug-in's name (title_font), the page chooser" + (res.toolbar ? "" : " and Bitwig's container button (→)") + " (Bitwig's row height " + PT.sizes.row + ")" });
      zones.push({ name: "page gap", y: at(res.titleLine) + ht(res.titleLine), h: PT.framework.page_gap * zoom, n: un(H.gap), cls: "z-pad",
        why: `The framework's spacing under the title line (${PT.framework.page_gap}, fixed: Panels.build, page.TMF(3))` });
    }
    const cols = res.view.classList.contains("pv-columnsrow") ? res.view : res.view.querySelector(".pv-columnsrow");
    if (cols) zones.push({ name: spare ? `columns (${fmt(spare)} spare inside)` : "columns", y: at(cols), h: ht(cols), n: un(H.columns) + spare, cls: "z-cols",
      why: spare ? `fill_height: the columns reach the bottom; ${fmt(spare)} units of them are free, placed by each column's valign (a column with spacers gives them its spare height instead)` : "The columns: as tall as the tallest column" + (cols.querySelector(".pv-spacer-v") ? "; a column with spacers gives them its spare height" : "") });
    const fgap = res.view.querySelector(".pv-footergap"), frow = res.view.querySelector(".pv-footerrow");
    if (frow) { // the box of columns, footer gap and footer sets no gap: Bitwig's default between them
      const boxGap = (y, where) => zones.push({ name: "box gap", y, h: parseFloat(res.view.style.gap) * zoom, n: un(H.boxGap), cls: "z-pad",
        why: `Bitwig's own spacing ${where} (2, fixed: the box of columns and footer, Panels.pageView, has Bitwig's default gap)` });
      boxGap(at(cols) + ht(cols), fgap ? "between the columns and the footer gap" : "between the columns and the footer");
      if (fgap) boxGap(at(fgap) + ht(fgap), "between the footer gap and the footer");
    }
    if (fgap) zones.push({ name: "footer gap", y: at(fgap), h: ht(fgap), n: un(H.footerGap), cls: "z-pad", select: ENTRY.layout, why: "The layout's footer_gap: click to edit the layout" });
    if (frow) zones.push({ name: "footer", y: at(frow), h: ht(frow), n: un(H.footer), cls: "z-foot", why: "The footer row: as tall as its tallest item" });
    const restY = frow ? at(frow) + ht(frow) : cols ? at(cols) + ht(cols) : TB + padTop * zoom;
    // under the page: nothing of the framework's (the page gap is only under the title line), then the layout's bottom padding
    {
      let y = restY;
      const part = (name, h, n, why, select) => { zones.push({ name, y, h: h * zoom, n: un(n), cls: "z-pad", why, select }); y += h * zoom; };
      part("layout padding bottom", padBottom, H.padBottom, `The layout's padding, bottom (${fmt(padBottom)}; default ${PT.framework.padding}): click to edit the layout`, ENTRY.layout);
    }
    const free = ends ? Math.max(0, avail - figBottom) : avail - figBottom, room = Math.max(0, avail - drawnBottom);
    S.freeHeight = free; // Release all gives the canvas this room too
    // the page's own canvas takes the height the device leaves it (its rows share all of it): drawn again at that height
    const pc = !res.viewing && pageCanvas(usesPages() ? res.page : null);
    if (pc && (S.fitting || 0) < 3) {
      const c = getAt(L, pc), key = [EC.path.text(pc), avail, Math.floor(un(barPx) + layoutU - (Math.round(c.height) || 0) + 1e-6)].join("|"); // the page, the room, the rest of the layout
      let delta = Math.floor(avail - (un(barPx) + layoutU) + 1e-6); // the right-hand bar's buttons aside: they stack beside it
      // drawn sizes round to whole pixels, so one unit more can need more than one unit: the height found too tall is
      // remembered, and the canvas stays under it (else it goes up and down by one on every drawing)
      if (delta < 0 && isNum(c.height)) S.tooTall = { key, h: Math.round(c.height) };
      else if (delta > 0 && S.tooTall && S.tooTall.key === key && isNum(c.height)) delta = Math.min(delta, S.tooTall.h - 1 - Math.round(c.height));
      if (delta && isNum(c.height) && c.height + delta >= 1) {
        c.height = Math.round(c.height) + delta;
        S.fitting = (S.fitting || 0) + 1;
        try { renderPreview(); } finally { S.fitting--; }
        if (!S.fitting && !S.refit) { // the panes once more, at the new height (not again from that drawing)
          S.refit = true;
          setTimeout(() => { try { ed.renderAll({ inspector: false }); } finally { S.refit = false; } }, 0);
        }
        return;
      }
    }
    if (free >= -0.01) zones.push({ name: "free", y: Math.min(avail, drawnBottom), h: room, n: free, cls: "z-free", why: "Room left in the device's height" });
    else zones.push({ name: "cut off", y: avail, h: Math.max(0, drawnBottom - avail), n: -free, cls: "z-over", why: `Taller than the device even at ${Math.round(steps[steps.length - 1].zoom * 100)}%, the last zoom step: Bitwig cuts this off` });

    // free room and overflow inside the body
    if (free > 0.5 && room > 0.5) body.append(el("pv-zone-free", `top:${drawnBottom}px;height:${room}px;right:${barRight}px`, `free: ${fmt(free)} units`));
    if (free < -0.5 && drawnBottom > avail) body.append(el("pv-zone-over", `top:${avail}px;height:${drawnBottom - avail}px;right:${barRight}px`, `cut off: ${fmt(-free)} units`));
    if (!show.fit && fitZoom < 1) body.append(el("pv-zone-line", `top:${avail}px`, ""));
    if (show.fit && fitZoom < 1) body.append(el("pv-zoom-badge", `top:${TB + 2}px`, `Bitwig zooms this layout to ${Math.round(fitZoom * 100)}%`));

    const cs = getComputedStyle(body), inset = (parseFloat(cs.paddingLeft) || 0) + (parseFloat(cs.paddingRight) || 0);
    const width = Math.round(body.offsetWidth - inset); // free: the framework sets the body to exactly the layout's width (Bitwig's own padding around it, outside that width)

    // zone labels beside the device
    if (show.zones) {
      const col = el("pv-zones", `left:${body.offsetWidth + 12}px`, "");
      const head = el("pv-zones-head", "", `Height: fixed at ${fmt(avail)}`);
      head.title = "Every device in Bitwig's chain has this height; it can't be changed. The parts below add up to it.";
      col.append(head);
      // labels at least 9 units apart, each joined to its zone by a short line
      const drawn = zones.filter((z) => !(z.h < 0.05 && z.cls !== "z-over"));
      const at = EC.geo.spread(drawn.map((z) => z.y + z.h / 2), 9);
      drawn.forEach((z, i) => {
        const r = el("pv-zone " + z.cls, `top:${z.y}px;height:${Math.max(0.5, z.h)}px`, "");
        r.title = z.why;
        col.append(r);
        const mid = z.y + z.h / 2, y = at[i];
        const t = el("pv-zone-text " + z.cls + (z.select ? " pickable" : ""), `top:${y}px`, `${z.name} ${fmt(z.n)}`);
        t.title = z.why;
        if (z.select) t.dataset.select = JSON.stringify(z.select);
        col.append(t);
        if (Math.abs(y - mid) > 0.5) col.append(el("pv-zone-lead", `top:${Math.min(mid, y)}px;height:${Math.abs(y - mid)}px`, ""));
      });
      const total = el("pv-zone-total", `top:${avail}px`, `◀ ${fmt(avail)} available`); // the device's bottom edge
      total.title = parseFloat(S.chain) > 0 ? "Set in the Available box" : "The device chain's height in the user's Bitwig 6.1.4 log (height available 213 units): the framework measures it per shell";
      col.append(total);
      body.append(col);
    }

    // rulers in layout units, from the body's top left
    if (show.rulers) G.rulers(body, { width: width + inset, height: Math.max(avail, drawnBottom), extra: [20, 10], left: -(body.offsetLeft + 26), step: 10, major: 50 });

    G.place(frame);
    markAlternatives();
    markConditions(L);
    S.measure = { body, padded, zoom };
    S.measuredColumn = guideColumn();
    drawGuides();
    renderModePicker(L);
    renderTry(L);
    renderViewPicker(L);
    G.renderOverlay();
    const pct = Math.round(fitZoom * 100);
    S.fit = { needed: fitZoom === 1 && fits && (spare > 0 || needed > avail) ? avail : needed, avail, zoom: fitZoom, cut: !fits };
    const all = Math.round(un(barPx) + filled); // whole units, as the framework logs them
    const barW = bp.right ? bp.barWidth : 0;
    G.note(`Page ${res.page + 1} of ${res.pages}: ` + (barW ? `the layout ${fmt(width - barW)} units wide, the bar beside it ${fmt(barW)}: the device ${fmt(width)}` : `${fmt(width)} units wide`) + (inset ? `, inside Bitwig's own padding (4 px each side at 150%)` : "") + `; the layout needs ${all} of ${fmt(avail)}` +
      (TB ? ` (layout ${fmt(filled)} + toolbar ${fmt(un(barPx))})` : bp.right ? " (the bar beside it takes no height)" : "") +
      (fitZoom < 1 || !fits ? `; Bitwig zooms it to ${pct}%${S.fit.cut ? " and cuts off the bottom" : ""}` : "") +
      (barMin > avail && fitZoom < 1 ? `. The bar's buttons stack ${fmt(barMin)} high, more than the device: that sets the zoom (fewer or smaller buttons fix it)` : "") +
      `. Drawn at ${Math.round(G.zoom * 100)}% UI scale.` + (S.sheet ? "" : " Load the parameter sheet to see values and check references."));

    function el(cls, style, text) {
      const e = EC.draw.box(cls, style);
      if (text) e.textContent = text;
      return e;
    }
  }

  // ---------- alignment guides ----------

  /** An item's (or column's) preview node: the innermost element with its path (a background wraps it with the same path). */
  const itemNode = (path) => G.nodeAt(path, ".pv-body");
  /** A control with alternatives is drawn with its own parameter and marked ⇄; its tooltip lists the rules. */
  /** A rule in words: "DelayNote while DelaySync is Note, Dotted, Triplet". */
  function ruleText(r) {
    const w = isObj(r.when) ? r.when : {};
    return `${r.bind || "?"} while ${w.param || "?"} ` + (Array.isArray(w.values) ? "is " + (w.values.join(", ") || "?")
      : Array.isArray(w.range) ? `is ${fmt(w.range[0])} to ${fmt(w.range[1])}` : "?");
  }
  function markAlternatives() {
    const L = layout();
    if (!L) return;
    PPB.walkItems(L, [], (it, path) => {
      if (!Array.isArray(it.alternatives) || !it.alternatives.length) return;
      const n = itemNode(path);
      if (!n) return;
      n.classList.add("pv-alt");
      const k = kindOf(it);
      n.title = `${it[k]} by default; ` + it.alternatives.filter(isObj).map(ruleText).join("; ");
    });
  }

  /**
   * The edges of the item (or column) at `path`, in layout units from the device body's top, as Bitwig lays the
   * shell out before HeightFit zooms it: [{name, y}]. A knob: its top, label top, ring top (the arc's outer edge:
   * KnobGeometry scales small's arc_radius and arc_width to the box; the radius taken as the stroke's centre line),
   * ring centre, value top and bottom. A dropdown: its top, the menu's top and centre, its bottom. Anything else:
   * top, centre, bottom.
   */
  function edgesOf(path) {
    const m = S.measure;
    let n = itemNode(path);
    if (!m || !n || !m.body.isConnected) return [];
    if (n.classList.contains("pv-padbox") && n.firstElementChild) n = n.firstElementChild; // a row's or column's content, inside its padding
    const y = EC.geo.yIn(m.body, m.padded, m.zoom); // the layout itself is zoomed by HeightFit
    const r = n.getBoundingClientRect();
    const out = [];
    const add = (name, v) => out.push({ name, y: Math.round(y(v) * 10) / 10 });
    const kind = nodeType(path) === "item" ? kindOf(getAt(layout(), path)) : "column";
    add("top", r.top);
    if (kind === "knob") {
      const k = n.querySelector(".pv-knob"), sv = k && k.querySelector("svg");
      const parts = [...n.children].filter((c) => !c.classList.contains("pv-spacer"));
      const ki = parts.indexOf(k);
      if (ki > 0) { const lr = parts[0].getBoundingClientRect(); add("label top", lr.top); add("label bottom", lr.bottom); }
      if (sv) {
        const kr = k.getBoundingClientRect(), u = kr.height / k.offsetHeight; // screen px per unit of the knob's box
        const top = parseFloat(sv.dataset.ringTop), c = parseFloat(sv.dataset.centre);
        add("ring top", kr.top + top * u);
        add("ring centre", kr.top + c * u);
        add("ring bottom", kr.top + (2 * c - top) * u); // the ring's full circle; the arc leaves its bottom open
      }
      if (ki >= 0 && ki < parts.length - 1) { const vr = parts[parts.length - 1].getBoundingClientRect(); add("value top", vr.top); add("value bottom", vr.bottom); }
    } else if (kind === "dropdown" && n.querySelector(".pv-dropdown") && n.querySelector(".pv-dropdown") !== n) {
      const f = n.querySelector(".pv-dropdown").getBoundingClientRect();
      add("menu top", f.top);
      add("menu centre", (f.top + f.bottom) / 2);
      add("menu bottom", f.bottom);
    } else if (kind !== "row" && kind !== "column") add("centre", (r.top + r.bottom) / 2);
    add("bottom", r.bottom);
    return out;
  }

  /** Draws the guides again; the whole preview when their label column comes or goes (the margin changes). */
  function syncGuides() {
    if (guideColumn() !== S.measuredColumn) renderPreview();
    else drawGuides();
  }

  /** Whether guide labels need their column beside the device (the guides are on, or Align is picking). */
  const guideColumn = () => !!(G.show.edges || S.alignShow);

  /**
   * The alignment guides: faint lines across the device body at item edges, their labels (the height in layout
   * units) in a column of their own right of the device (and of the height zones), never over the shell. With
   * "guides" on: the selected item's edges and the hovered item's. While Align is picking (S.alignShow): the two
   * edges it would line up, whether or not guides are on.
   */
  function drawGuides() {
    const m = S.measure;
    if (!m || !m.body.isConnected) return;
    const sets = [];
    const usable = (p) => p && ["item", "column"].includes(nodeType(p));
    if (S.alignShow && usable(S.alignShow.path) && usable(S.alignShow.target)) {
      sets.push({ path: S.alignShow.path, cls: "align", only: S.alignShow.own, who: "this" });
      sets.push({ path: S.alignShow.target, cls: "align target", only: S.alignShow.edge, who: "target" });
    } else if (G.show.edges) {
      if (usable(ed.sel)) sets.push({ path: ed.sel, cls: "" });
      if (usable(G.hover) && key(G.hover) !== key(ed.sel)) sets.push({ path: G.hover, cls: "hover" });
    }
    const padTop = EC.geo.rect(m.padded, m.body).y;
    const lines = sets.flatMap((set) => edgesOf(set.path).filter((e) => !set.only || e.name === set.only).map((e) => ({
      y: padTop + (e.y - padTop) * m.zoom, // where the zoomed layout draws it
      text: `${set.who ? set.who + ": " : ""}${e.name} ${fmt(e.y)}`, cls: set.cls, key: /ring|menu/.test(e.name),
    })));
    const width = m.body.offsetWidth;
    G.guides(m.body, lines, { width, labelX: width + (G.show.zones ? 186 : 8) }); // beyond the height zones' labels
  }

  /** The items on the shown page that have a preview node, as [path, name]. */
  function pageItems() {
    const L = layout(), base = pageBase(), out = [];
    PPB.walkItems(L, [], (it, p) => {
      if (!startsWith(p, base) || !itemNode(p)) return;
      const k = kindOf(it);
      if (k === "spacer") return;
      const name = k === "row" ? `row (${(it.row || []).length} items)` : k === "canvas" ? `canvas (${(it.canvas || []).length} items)` : typeof it.label === "string" ? it.label :
        k === "text" ? String(it.text) : k === "envelope" || k === "meter" ? k : String(it[k] || "").split("|")[0];
      out.push([p, `${k}: ${name}`]);
    });
    return out;
  }

  /** The item's padding sides [l, r, t, b] from a number, a list or nothing. */
  const padSides = (v) => (isNum(v) ? [v, v, v, v] : Array.isArray(v) && v.length === 4 ? v.slice() : [0, 0, 0, 0]);

  /**
   * How the item at `path` sits in its column (Panels.columns): "bottom" when a spacer above it pushes it down,
   * or its column has valign bottom with fill_height; "centre" for valign center with fill_height; else "top".
   * Null in the footer.
   */
  function anchorOf(path) {
    const L = layout(), ci = path.lastIndexOf("columns");
    if (ci < 0) return null;
    const col = getAt(L, path.slice(0, ci + 2)), i = path[ci + 3], items = Array.isArray(col.items) ? col.items : [];
    if (items.slice(0, i).some((it) => kindOf(it) === "spacer")) return "bottom";
    if (items.some((it) => kindOf(it) === "spacer")) return "top";
    const v = String(col.valign || "").trim().toLowerCase();
    if (L.fill_height === true && v === "bottom") return "bottom";
    if (L.fill_height === true && (v === "center" || v === "centre")) return "centre";
    return "top";
  }

  /**
   * Moves the item at `path` down by `d` units (up when negative) with padding on the side it is pushed from: top
   * padding for an item that sits from the top, bottom padding for one that sits from the bottom (anchorOf). The
   * padding goes on the item when it is a row, on the row it sits in, on its column when it is the column's first
   * (top) or last (bottom) item, else on a row of its own made around it (its column align kept on that row).
   * Returns {item, used, applied} (applied: the nominal move down, in whole units) or {error}; `dry` changes nothing.
   */
  function shift(path, d, dry) {
    const L = layout(), it = getAt(L, path), parent = path[path.length - 2], i = path[path.length - 1];
    if (parent === "canvas") { // placed on a canvas (any band, column or row): it moves, no padding
      const applied = Math.round(d), y = (isNum(it.y) ? Math.round(it.y) : 0) + applied;
      const cells = cellsNow(path.slice(0, -2)), id = EC.arrange.sectionRef(it.section), cell = id && EC.arrange.cellById(cells, id), h = placedRect(path).h;
      if (cell && (y < cell.y || y + h > cell.y + cell.h)) // it stays in its cell (Outline: band, column, row)
        return { error: `It stays in its cell (${EC.arrange.sectionName(cells, cell).toLowerCase()}, from ${cell.y} to ${cell.y + cell.h} down), and that would put its top at ${y}: move it into the other item's cell first, or align it with something in its own cell` };
      if (y < 0) return { error: `It would have to go ${fmt(-y)} units above the top of its canvas: align the other item to this one instead` };
      if (!dry && applied) it.y = y;
      return { item: path, used: `moving it to y ${y}`, applied };
    }
    const side = anchorOf(path) === "bottom" ? "bottom" : "top";
    let node, where;
    if (kindOf(it) === "row") [node, where] = [it, "this row"];
    else if (parent === "row") [node, where] = [getAt(L, path.slice(0, -2)), "its row"];
    else if (parent !== "items") return { error: "Footer items line up on the footer row: align a row in the footer instead" };
    else if (side === "top" ? i === 0 : i === getAt(L, path.slice(0, -1)).length - 1) [node, where] = [getAt(L, path.slice(0, -2)), "its column"];
    else [node, where] = [null, "a row of its own"];
    const sides = padSides(node ? node.padding : undefined); // a row of its own starts with none
    const k = side === "top" ? 2 : 3;
    const v = Math.round(sides[k] + (side === "top" ? d : -d));
    if (v < 0) return { error: `It would have to move ${fmt(-v)} units ${side === "top" ? "higher" : "lower"} than its ${side} padding allows: align the other item to this one instead` };
    if (v > 200) return { error: "That needs more than 200 units of padding" };
    if (side === "bottom" && v > sides[3]) { // up: as far as the spacers above it give (beyond, the column only grows)
      const ci = path.lastIndexOf("columns"), col = JSON.stringify(path.slice(0, ci + 2)).slice(0, -1);
      const spare = [...document.querySelectorAll(".pv-body .pv-spacer-v")].filter((s) => s.dataset.path.startsWith(col + ",\"items\","))
        .filter((s) => JSON.parse(s.dataset.path)[ci + 3] < path[ci + 3]).reduce((n, s) => n + s.offsetHeight, 0);
      if (v - sides[3] > spare + 0.5) return { error: `Only ${fmt(spare)} units of spare height above it (its spacer): align the other item to this one instead, or take the spacer out` };
    }
    const used = `${side} padding ${v} on ${where}`, applied = side === "top" ? v - sides[2] : sides[3] - v;
    if (dry || !applied) return { item: path, used, applied };
    let item = path;
    if (!node) { // a row of its own, in its place
      node = { row: [it], gap: ROW_GAP };
      if (it.align !== undefined) { node.align = it.align; delete it.align; }
      getAt(L, path.slice(0, -1)).splice(i, 1, node);
      item = path.concat("row", 0);
    }
    sides[k] = v;
    setKey(node, "padding", sides.every((x) => x === 0) ? undefined : sides.every((x) => x === sides[0]) ? sides[0] : sides,
      node.row ? PPB.ITEM_KEYS : PPB.orderFor("column"));
    return { item, used, applied };
  }

  /**
   * Whether lining up `own` (a bottom edge) with an edge lower down is better done by a spacer above the item: it
   * sits from the top as the last item of a fill_height column without spacers, so a spacer takes it to the bottom
   * (and keeps it there whatever else changes); bottom padding then sets it exactly.
   */
  function spacerFits(path, own, d) {
    const L = layout(), ci = path.lastIndexOf("columns");
    if (!/bottom/.test(own) || d <= 0.5 || ci < 0 || L.fill_height !== true || anchorOf(path) !== "top") return false;
    const items = getAt(L, path.slice(0, ci + 2)).items || [];
    return path[ci + 3] === items.length - 1 && path[ci + 3] > 0 && !items.some((x) => kindOf(x) === "spacer");
  }

  /**
   * Lines up the item's `own` edge (top, centre, bottom, ring top, ...) with another item's edge, either way: a
   * spacer above it when that fits (spacerFits), then padding on the side it sits from (shift), measured again and
   * corrected each round (a centred column, or a target in the same column, moves by part of it), at most 6
   * rounds. One undo step; the toast says what it used.
   */
  function alignItem(path, own, targetPath, edge) {
    const at = (p, name) => (edgesOf(p).find((e) => e.name === name) || {}).y;
    let a = at(path, own), b = at(targetPath, edge);
    if (!isNum(a) || !isNum(b)) return toast("Those edges aren't on the page shown");
    ed.history.snapshot();
    ed.endField();
    let p = path, tp = targetPath, stuck = "", gain = 1;
    const used = [];
    // the closest state reached, kept when a later round moves it away (no spare room left, the target moving along)
    let best = { err: Math.abs(b - a), file: JSON.stringify(S.file), p, used: [] };
    const remeasure = () => {
      renderAll(); a = at(p, own); b = at(tp, edge);
      if (!isNum(a) || !isNum(b)) return false;
      if (Math.abs(b - a) < best.err - 0.05) best = { err: Math.abs(b - a), file: JSON.stringify(S.file), p, used: used.slice() };
      return true;
    };
    if (spacerFits(p, own, b - a)) { // a spacer above it in its column; the target, below it there, moves down one
      const ci = p.lastIndexOf("columns"), at0 = p[ci + 3];
      getAt(layout(), p.slice(0, ci + 3)).splice(at0, 0, { spacer: true });
      p = p.slice(); p[ci + 3]++;
      if (startsWith(tp, p.slice(0, ci + 3)) && tp[ci + 3] >= at0) { tp = tp.slice(); tp[ci + 3]++; }
      ed.sel = p;
      used.push("a spacer above it");
      if (!remeasure()) return toast("Lined up as far as the preview can tell");
    }
    for (let round = 0; round < 6 && Math.abs(b - a) > 0.5; round++) {
      const r = shift(p, (b - a) / gain);
      if (r.error) {
        if (!used.length) { ed.history.drop(); return toast(r.error); } // nothing changed: no undo step
        stuck = r.error;
        break;
      }
      if (!r.applied) break; // under half a unit: whole units can't do better
      const before = a - b;
      p = r.item; // a row made around it replaces it in place: every other path stays
      ed.sel = p;
      used[used.length && /padding/.test(used[used.length - 1]) ? used.length - 1 : used.length] = r.used; // the latest padding
      if (!remeasure()) break;
      const moved = (a - b) - before; // towards the target, relative to it
      if (Math.abs(b - a) <= 0.5) break;
      if (moved * r.applied <= 0.05 * Math.abs(r.applied)) {
        stuck = "Padding stops moving it towards the target here (no spare room left on that side, or the target moves with it): align the other item to this one instead";
        break;
      }
      gain = Math.max(0.25, Math.min(2, moved / r.applied));
    }
    if (Math.abs(b - a) > best.err + 0.05 || !isNum(a)) { // back to the closest state reached
      S.file = JSON.parse(best.file);
      p = best.p;
      used.length = 0;
      used.push(...best.used);
      ed.sel = p;
      remeasure();
      if (!used.length && best.p === path) { ed.history.drop(); renderAll(); return toast(stuck || "Couldn't move it closer with padding"); } // nothing changed
    }
    if (S.align) S.align.picking = false; // done picking: the temporary guides go
    S.alignShow = null;
    renderAll();
    const left = isNum(a) && isNum(b) ? b - a : NaN;
    const how = used.length ? ` — ${used.join(", then ")}` : "";
    toast(stuck ? stuck + how : isNum(left) && Math.abs(left) <= 0.5 ? `Aligned: ${own} at ${fmt(a)}${how}` + (Math.abs(left) > 0.05 ? ` (${fmt(Math.abs(left))} off: whole units)` : "") :
      `Not lined up: ${fmt(Math.abs(left))} units ${left > 0 ? "higher" : "lower"} than the target${how}`);
  }

  /** The inspector's Align section: an edge of this item, an item on the page, its edge; the difference and Apply. */
  function alignSection(box, path) {
    const mine = edgesOf(path);
    const others = pageItems().filter(([p]) => !startsWith(p, path) && !startsWith(path, p));
    if (!mine.length || !others.length) return;
    box.append(h3("Align"));
    const st = S.align || (S.align = { own: "top", target: null, edge: "top" });
    const sel = (opts, value, on) => {
      const s = document.createElement("select");
      for (const [v, t] of opts) s.append(new Option(t, v));
      s.value = value;
      s.addEventListener("change", () => { on(s.value); st.picking = true; renderInspector(); });
      return s;
    };
    if (!mine.some((e) => e.name === st.own)) st.own = "top";
    // Align top / centre / bottom with…: this item's edge; any other of its edges in the list below
    const quick = document.createElement("div");
    quick.className = "node-tools";
    for (const [name, text] of [["top", "Align top with…"], ["centre", "Align centre with…"], ["bottom", "Align bottom with…"]]) {
      if (!mine.some((e) => e.name === name)) continue;
      const q = document.createElement("button");
      q.className = "small" + (st.own === name ? " on" : "");
      q.textContent = text;
      q.addEventListener("click", () => { st.own = name; st.picking = true; renderInspector(); });
      quick.append(q);
    }
    box.append(quick);
    box.append(field("this item's", sel(mine.map((e) => [e.name, `${e.name} (${fmt(e.y)})`]), st.own, (v) => { st.own = v; })));
    const tKey = st.target && others.some(([p]) => key(p) === st.target) ? st.target : key(others[0][0]);
    st.target = tKey;
    box.append(field("with", sel(others.map(([p, n]) => [key(p), n]), tKey, (v) => { st.target = v; })));
    const tPath = others.find(([p]) => key(p) === tKey)[0];
    const theirs = edgesOf(tPath);
    if (!theirs.some((e) => e.name === st.edge)) st.edge = theirs.some((e) => e.name === "ring top") ? "ring top" : "top";
    box.append(field("edge", sel(theirs.map((e) => [e.name, `${e.name} (${fmt(e.y)})`]), st.edge, (v) => { st.edge = v; })));
    const a = mine.find((e) => e.name === st.own).y, b = theirs.find((e) => e.name === st.edge).y;
    const d = b - a;
    const r = document.createElement("div");
    r.className = "resolved";
    const plan = spacerFits(path, st.own, d) ? { used: "a spacer above it, then bottom padding" } : shift(path, d, true);
    r.className = "resolved" + (plan.error && Math.abs(d) > 0.5 ? " bad" : "");
    r.textContent = Math.abs(d) <= 0.5 ? `Lined up (${fmt(a)}` + (Math.abs(d) > 0.05 ? `; ${fmt(Math.abs(d))} off, the nearest whole unit of padding` : "") + ")." :
      `${st.own} ${fmt(a)}, target ${fmt(b)}: ${fmt(Math.abs(d))} units ${d > 0 ? "down" : "up"}, ` + (plan.error ? "but " + plan.error.charAt(0).toLowerCase() + plan.error.slice(1) : `by ${plan.used}`) + ".";
    box.append(r);
    const b2 = document.createElement("button");
    b2.className = "small";
    b2.textContent = "Apply";
    b2.disabled = Math.abs(d) <= 0.5 || !!plan.error;
    b2.title = "Write the padding (or spacer) that lines the edges up";
    b2.addEventListener("click", () => alignItem(path, st.own, tPath, st.edge));
    box.append(field("", b2));
    // while picking (an Align button or a choice above): the two edges as guides, whatever the guides toggle says
    S.alignShow = st.picking ? { path, target: tPath, own: st.own, edge: st.edge } : null;
    syncGuides();
  }

  /** Another of the bar's views (List, Programs, sidechain, outputs): drawn plain, without the height guides. */
  function previewOtherView(res) {
    G.clear();
    const frame = G.frame(res.node, { top: 6, right: 6, bottom: 6, left: 6 });
    res.body.style.height = (parseFloat(S.chain) > 0 ? parseFloat(S.chain) : PT.sizes.available) + "px";
    G.place(frame);
    G.renderOverlay();
    renderModePicker(layout());
    renderViewPicker(layout());
    G.note(`Showing the ${res.viewing} view (Bitwig's own page, sketched). Choose Layout to edit and see the heights again.`);
  }

  /** With the right-hand bar: a selector of its views (also: click a button in the bar). */
  function renderViewPicker(L) {
    const box = $("view-picker");
    const parts = PPB.toolbarParts(L);
    box.hidden = !parts.right;
    if (box.hidden) { S.view = null; return; }
    const views = [["layout", parts.modes ? "Layout" : "Parameters"]];
    if (parts.showList) views.push(["list", "List"]);
    if (parts.showPrograms) views.push(["programs", "Programs"]);
    if (parts.showSidechain) views.push(["sidechain", "Sidechain"]);
    if (parts.showOutputs) views.push(["outputs", "Outputs"]);
    if (!views.some(([v]) => v === S.view)) S.view = null;
    const s = $("view-select");
    s.innerHTML = "";
    for (const [v, t] of views) s.append(new Option(t, v));
    s.value = S.view || "layout";
  }

  // ---------- trying a condition's parameters (Visible if, Enabled if) ----------

  /** The preview bar's Try: a parameter the conditions read, and a value for it, in the preview only. Filled by renderTry. */
  function tryPicker() {
    const s = EC.labelled("Try", selectEl("try-param"), "Set a parameter that Visible if or Enabled if reads, in this preview only: nothing is sent to the plug-in or saved", "try-picker");
    const v = document.createElement("span");
    v.id = "try-value";
    s.append(v);
    s.hidden = true;
    return s;
  }
  /** The sheet as the preview draws it: with the values being tried. */
  function shownSheet() {
    const tries = S.tries;
    if (!S.sheet || !tries || !tries.size) return S.sheet;
    const L = layout();
    return Object.assign({}, S.sheet, { parameters: params().map((p) => {
      if (!tries.has(p.id)) return p;
      const n = tries.get(p.id), q = Object.assign({}, p, { value: n }), opts = PPB.optionsOf(L, params(), "id:" + p.id), scale = PPB.conditionScale(L, params(), "id:" + p.id);
      const near = opts.length ? opts.reduce((a, b) => (Math.abs(b.value - n) < Math.abs(a.value - n) ? b : a)) : null;
      q.text = near ? near.name : PPB.conditionKind(L, params(), "id:" + p.id) === "bool" ? (n >= 0.5 ? "On" : "Off") : scale ? `${scale.show(n)}${scale.unit ? " " + scale.unit : ""}` : fmt(n);
      return q;
    }) });
  }
  /** The parameters the layout's conditions read, in the sheet's order. */
  function triable(L) {
    const read = new Set();
    PPB.walkConditions(L, [], (o) => {
      for (const [k] of PPB.COND_KEYS) { const rule = PPB.ruleOf(o[k]); if (rule) for (const c of rule.list) { const p = isObj(c) && textRef(c.param) ? PPB.resolveRef(c.param, params()) : null; if (p) read.add(p); } }
    });
    return params().filter((p) => read.has(p));
  }
  const textRef = (v) => typeof v === "string" && v.trim() !== "";
  function renderTry(L) {
    const list = triable(L), box = $("try-picker"), s = $("try-param"), v = $("try-value");
    if (!S.tries) S.tries = new Map();
    for (const id of [...S.tries.keys()]) if (!list.some((p) => p.id === id)) S.tries.delete(id);
    box.hidden = !list.length;
    if (!list.length) return;
    const p = list.find((x) => x.id === S.tryParam) || list[0], ref = "id:" + p.id;
    S.tryParam = p.id;
    s.innerHTML = "";
    for (const x of list) s.append(new Option(x.name + (S.tries.has(x.id) ? " •" : ""), x.id));
    s.value = p.id;
    v.innerHTML = "";
    const set = (n) => { if (n === null) S.tries.delete(p.id); else S.tries.set(p.id, n); renderPreview(); ed.renderInspector(); };
    const kind = PPB.conditionKind(L, params(), ref), opts = kind === "enum" ? PPB.optionsOf(L, params(), ref) : [{ name: "On", value: 1 }, { name: "Off", value: 0 }];
    if (kind !== "number") {
      const c = document.createElement("select"), at = S.tries.get(p.id);
      const now = kind === "enum" ? (PPB.optionAt(p, opts) || {}).name : p.value >= 0.5 ? "On" : "Off";
      c.append(new Option(`${now || p.text} (the parameter's value)`, ""));
      opts.forEach((o, i) => c.append(new Option(o.name, String(i))));
      c.value = at === undefined ? "" : String(opts.findIndex((o) => o.value === at));
      c.addEventListener("change", () => set(c.value === "" ? null : opts[+c.value].value));
      v.append(c);
      return;
    }
    const scale = PPB.conditionScale(L, params(), ref), n = S.tries.has(p.id) ? S.tries.get(p.id) : p.value;
    const r = document.createElement("input"), t = document.createElement("span");
    r.type = "range"; r.min = "0"; r.max = "1"; r.step = "0.001"; r.value = String(isNum(n) ? n : 0);
    const words = (x) => (scale ? `${scale.show(x)}${scale.unit ? " " + scale.unit : ""}` : fmt(x));
    t.className = "muted";
    t.textContent = S.tries.has(p.id) ? words(n) : p.text || words(n);
    r.addEventListener("input", () => { t.textContent = words(Number(r.value)); });
    r.addEventListener("change", () => set(Number(r.value)));
    v.append(r, t);
    if (S.tries.has(p.id)) v.append(smallButton("×", "Back to the parameter's own value", () => set(null)));
  }
  /** What a condition does to an item, on its preview node's tooltip. */
  function markConditions(L) {
    const words = (v) => { const r = PPB.ruleOf(v); return r ? r.list.map((c) => PPB.conditionWords(L, params(), c)).join(r.any ? " or " : " and ") : ""; };
    PPB.walkConditions(L, [], (o, path) => {
      const n = itemNode(path);
      if (!n) return;
      const state = PPB.conditionState(L, (shownSheet() || {}).parameters || [], o);
      const said = PPB.COND_KEYS.filter(([k]) => o[k] !== undefined).map(([k, label]) => `${label} ${words(o[k])}`);
      n.title = (n.title ? n.title + "\n" : "") + said.join("\n") + (state ? `\n${state === "hidden" ? "Hidden" : "Greyed out"} now` : "");
    });
  }

  /** With mode_colors: a selector to preview each mode (the parameter's own value by default). */
  function renderModePicker(L) {
    const box = $("mode-picker");
    const mode = PPB.currentMode(L, params(), null);
    box.hidden = !mode || !mode.names.length;
    if (box.hidden) return;
    const s = $("mode-select");
    s.innerHTML = "";
    s.append(new Option(`${mode.current} (the parameter's value)`, ""));
    const map = isObj(L.mode_colors.map) ? L.mode_colors.map : {};
    const has = (n) => Object.keys(map).some((k) => k.trim().toLowerCase() === n.trim().toLowerCase());
    for (const x of mode.names) s.append(new Option(x.name + (has(x.name) ? "" : " (no colour)"), x.name));
    s.value = S.modePreview && mode.names.some((x) => x.name === S.modePreview) ? S.modePreview : "";
  }

  /** A drop on the preview: onto an item, or into the column, row or page under it. */
  function dropOnPreview(p, path, n, e) {
    const cv = nodeType(path) === "placed" ? path.slice(0, -2) : isCanvas(path) ? path : null;
    if (cv && (p.param || (p.path && nodeType(p.path) !== "placed"))) return dropOnCanvas(p, cv, e);
    let into = false;
    // a column's item list or an empty area: into the column; a row: into the row
    const last = path[path.length - 1];
    if (last === "items" || last === "row") { path = path.slice(0, -1); into = true; }
    else if (last === "columns") { path = pageBase(); into = true; }
    const t = nodeType(path);
    if (t === "column" || t === "footer") into = true;
    if (t === "item" && kindOf(getAt(layout(), path)) === "row" && n.classList.contains("pv-row")) into = true;
    if (t === "page" || path.length === 0) {
      const cols = getAt(layout(), pageBase()).columns || [];
      if (!cols.length) return toast("Add a column first");
      return drop(p, pageBase().concat("columns", cols.length - 1), true);
    }
    drop(p, path, into);
  }

  function exportText() {
    return S.file ? PPB.stringify(S.file) : "";
  }

  function applyJson(json) {
    if (!isObj(json)) return "A layout file is an object";
    whole(() => { S.file = json; if (Array.isArray(json.layouts)) S.li = Math.min(S.li, Math.max(0, json.layouts.length - 1)); },
      getAt(Array.isArray(json.layouts) ? json.layouts[S.li] : json, ed.sel) !== undefined ? ed.sel : []);
  }

  // parameters
  function paramList(f) {
    if (!S.sheet) return { empty: "No parameter sheet. In Bitwig, right-click the plug-in and choose <b>Edit Shell</b>: the designer opens with its parameters. Edit Shell also saves the sheet as <code>&lt;plug-in&gt; &lt;format&gt;.parameters.json</code> in the <code>sheets</code> folder of the framework&rsquo;s folder in Patchbay&rsquo;s settings folder: drop that file here, or paste it." };
    const used = new Set();
    if (layout()) for (const p of PPB.resolveLayout(layout(), params()).values()) if (p) used.add(p);
    if (layout()) PPB.walkItems(layout(), [], (it) => { // the parameters alternatives bind to are used too
      if (Array.isArray(it.alternatives)) for (const r of it.alternatives) { const q = isObj(r) && r.bind ? PPB.resolveRef(r.bind, params()) : null; if (q) used.add(q); }
    });
    const text = (v) => (v === null ? "—" : v);
    const rows = [];
    for (const p of params()) {
      if (f && !(p.name.toLowerCase().includes(f) || String(p.id).toLowerCase().includes(f) || ("#" + p.index) === f)) continue;
      const h = PPB.paramHints(p);
      const tags = [];
      if (h.unreliable) tags.push(["warn", "text unreliable", "min_text equals max_text"]);
      if (h.noAnswer) tags.push(["warn", "no answer"]);
      if (h.stepped) tags.push(["steps", p.steps + " steps"]);
      if (h.toggle) tags.push(["toggle", "toggle?"]);
      if (h.integers) tags.push(["int", `${h.integers.count} whole numbers`]);
      if (h.values) tags.push(["vals", `${h.values.min}…${h.values.max}${h.values.unit ? " " + h.values.unit : ""}${h.curve ? " · " + h.curve : ""}`]);
      rows.push({ key: p.index, index: p.index, name: p.name, value: p.text, range: (h.currentOnly ? "only the current text is known" : `${text(p.min_text)} → ${text(p.max_text)}`) + (p.steps ? ` · ${p.steps} steps` : ""),
        tags, used: used.has(p), title: "Drag onto the outline or the preview, or open it for options", payload: { param: p }, more: () => paramDetails(p, h) });
    }
    if (S.sheet.texts === "current_only") rows.unshift({ key: "current-only", name: "Ranges unknown", value: "", range: "This plug-in only reports its current value, so ranges can't be read." });
    return { name: "· " + S.sheetName, rows };
  }

  function paramDetails(p, h) {
    const m = document.createElement("div");
    m.className = "pmore";
    m.innerHTML = `<p class="muted">id ${p.id} · value ${PPB.round(p.value, 6)}</p>`;
    for (const n of h.notes) { const q = document.createElement("p"); q.textContent = n; m.append(q); }
    const a = document.createElement("div");
    a.className = "pactions";
    const b = (t, fn) => { const x = document.createElement("button"); x.className = "small"; x.textContent = t; x.addEventListener("click", fn); a.append(x); };
    b("+ Knob", () => addForParam(p, "knob"));
    if (h.integers) {
      b(`+ Dropdown (${h.integers.count})`, () => addForParam(p, "dropdown", { choices: PPB.integerChoices(h.integers.from, h.integers.to) }));
      b("+ Stepped knob", () => addForParam(p, "knob", { values: { min: h.integers.from, max: h.integers.to, steps: h.integers.count } }));
    } else b("+ Dropdown", () => addForParam(p, "dropdown"));
    if (h.integers && h.integers.count <= 8) b(`+ Option list (${h.integers.count})`, () => addForParam(p, "options", { choices: PPB.integerChoices(h.integers.from, h.integers.to) }));
    else if (!h.integers && p.steps >= 2 && p.steps <= 8) b("+ Option list", () => addForParam(p, "options"));
    b("+ Toggle", () => addForParam(p, "toggle"));
    b("+ Button", () => addForParam(p, "button"));
    b("+ Value", () => addForParam(p, "value"));
    b("+ Number", () => addForParam(p, "number"));
    b("+ Fader", () => addForParam(p, "slider"));
    m.append(a);
    return m;
  }

  /** The inspector for the selected node; its title. */
  function inspect(box) {
    const L = layout();
    if (!L) return null;
    if (!exists(ed.sel) && nodeType(ed.sel) !== "footer") ed.sel = [];
    const t = nodeType(ed.sel);
    const node = getAt(L, ed.sel);
    const kind = t === "item" ? kindOf(node) : null;
    // the layout at the device's height: Bitwig zooms it down, so sizes show smaller than written
    if (S.fit && (S.fit.zoom < 1 || S.fit.cut)) {
      const z = el("div", "hint");
      z.textContent = `The layout needs ${fmt(S.fit.needed)} of ${fmt(S.fit.avail)} units: Bitwig zooms it to ${Math.round(S.fit.zoom * 100)}%` +
        (S.fit.cut ? " and cuts off the bottom" : "") + ". Bitwig's zoom goes in steps, so a little height can cost a whole one; make it shorter (rows side by side) to keep 100%.";
      box.append(z);
    }
    const many = CV && CV.entriesFields(ed.selection); // bands, columns or rows together: Same width / Same height on the bar
    if (many) { box.append(many); return "sections"; }
    const tools = nodeTools(t, kind);
    if (tools.childElementCount) box.append(tools);
    switch (t) {
      case "plugin": inspectPlugin(box, L); return "Plug-in";
      case "layout": inspectLayout(box, L); return "Layout";
      case "toolbar": toolbarEditor(box, L); return "Toolbar";
      case "modes": modeEditor(box, L); return "Modes";
      case "pages": inspectPages(box, L); return "Pages";
      case "page": inspectPage(box, ed.sel); return pageName(pageIndexOf(ed.sel) === undefined ? null : pageIndexOf(ed.sel));
      case "column": inspectColumn(box, node); return "column";
      case "footer": inspectFooter(box); return "footer";
      case "cell-band": {
        const f = CV.entryFields(ed.sel, { bandDivider: "Bitwig's separator line across the page at this band's top, in the theme's separator colour", background: sectionFill() });
        if (f) box.append(f);
        return "band";
      }
      case "cell-column": case "cell-row": {
        const fit = fitsColumns(L) && isPageCanvas(CV.entryOf(ed.sel).container);
        const f = CV.entryFields(ed.sel, { divider: "Bitwig's separator line along this column's left edge, in the theme's separator colour (drawn in Bitwig once the framework reads it: the designer shows it now)",
          rowDivider: "Bitwig's separator line along this row's top edge, across its column only, in the theme's separator colour. It takes no room",
          shared: fit ? "fits what is in it" : "shared", sharedTitle: fit ? "it is as wide as what stands in it reaches (the layout's width fits its columns)" : null, background: sectionFill() });
        if (f) box.append(f);
        return t === "cell-column" ? "column" : "row";
      }
      case "placed": { inspectPlaced(box, node, kindOf(node)); const pins = ed.canvas.sectionFields(ed.sel); if (pins) box.append(pins); return kindOf(node) || "item"; }
    }
    if (kind === "row") inspectRow(box, node);
    else if (kind) inspectItem(box, node, kind);
    else box.append(help("This item has no kind key; the framework refuses it. Fix it in the JSON tab."));
    return t === "item" ? kind || "item" : t;
  }

  function nodeTools(t, kind) {
    const d = document.createElement("div");
    d.className = "node-tools";
    const b = (label, fn, title) => { const x = document.createElement("button"); x.className = "small"; x.textContent = label; if (title) x.title = title; x.addEventListener("click", fn); d.append(x); };
    if (["plugin", "layout", "toolbar", "modes", "pages"].includes(t)) return d;
    if (t === "page") {
      if (usesPages()) {
        const i = pageIndexOf(ed.sel);
        b("↑", () => movePage(i, -1), "Move up (Alt+↑)");
        b("↓", () => movePage(i, 1), "Move down (Alt+↓)");
        b("Delete", () => removeNode(ed.sel), "Delete the page");
      }
      return d;
    }
    if (t === "footer") {
      b("Remove footer", () => removeNode(ed.sel));
      return d;
    }
    if (t === "cell-band" || t === "cell-column" || t === "cell-row") {
      b("Delete", () => removeNode(ed.sel), "Delete: what stands in it goes to the one before it");
      return d;
    }
    if (t === "placed") {
      b("Back", () => moveBy(ed.sel, -1), "Behind the one drawn before it (Alt+↑)");
      b("Front", () => moveBy(ed.sel, 1), "In front of the one drawn after it (Alt+↓)");
      b("Duplicate", () => duplicate(ed.sel), "Ctrl+D");
      b("Delete", () => removeNode(ed.sel), "Delete");
      return d;
    }
    b("↑", () => moveBy(ed.sel, -1), "Move up / left (Alt+↑)");
    b("↓", () => moveBy(ed.sel, 1), "Move down / right (Alt+↓)");
    b("Duplicate", () => duplicate(ed.sel), "Ctrl+D");
    if (t === "item" && kind !== "row") b("Wrap in row", () => wrapInRow(ed.sel));
    if (kind === "row") b("Unwrap row", () => unwrapRow(ed.sel));
    b("Delete", () => removeNode(ed.sel), "Delete");
    return d;
  }
  /** A page up or down among the pages. */
  function movePage(i, d) {
    const L = layout();
    if (!usesPages() || i + d < 0 || i + d >= L.pages.length) return;
    wideEdit(() => { followPages(L, () => { const [pg] = L.pages.splice(i, 1); L.pages.splice(i + d, 0, pg); }); S.page = i + d; }, pagePath(i + d));
  }

  // field builders: each edits obj[k]; an empty value removes the key
  function setVal(obj, k, v, level) {
    if (v === undefined || v === "") delete obj[k];
    else setKey(obj, k, v, PPB.orderFor(level));
  }
  const bind = (obj, k, level) => ({ get: () => obj[k], set: (v) => setVal(obj, k, v, level) });
  const fText = (obj, k, label, level, opts) => F.text(label, bind(obj, k, level), opts);
  const fNum = (obj, k, label, level, opts) => F.number(label, bind(obj, k, level), opts);
  const fSelect = (obj, k, label, level, options, opts) => F.select(label, bind(obj, k, level), options, opts);
  const tri = F.tri;
  const smallButton = (text, title, fn) => { const b = document.createElement("button"); b.className = "small"; b.textContent = text; if (title) b.title = title; b.addEventListener("click", fn); return b; };
  // the item inspector, shared with Designer: Grid (inspector.js)
  const { inspectItem, otherKeys, conditionsEditor } = window.PPBInspector({
    S, ed, F, layout, params, usesPages, setVal, fText, fNum, fSelect, tri, smallButton, fontList, colourList, buttonStyleList, dropdownStyleList, optionStyleList, knobStyleList,
    inspectSpacer, inspectCanvas, alignSection, NOT_YET, KNOB_SIZE, ARROW_WIDTH,
    conditions: () => { const sh = shownSheet(); return (sh && sh.parameters) || []; },
  });

  /** The plug-in: the shell file, which plug-in it is for, and its controls' defaults. */
  function inspectPlugin(box, L) {
    if (!isObj(L.match)) L.match = { name: "" };
    box.append(h3("Shell file"));
    box.append(fText(S.file, "name", "shell name", Array.isArray(S.file.layouts) ? "file" : "layout",
      { placeholder: "the plug-in's name", title: "The shell's name: the Shells page in Bitwig's Settings lists the shell by it, and saving names the file after it" }));
    box.append(h3("Match"));
    box.append(fText(L.match, "name", "name", null, { placeholder: "required", title: "The plug-in's name as Bitwig shows it; * matches every plug-in" }));
    box.append(fText(L.match, "vendor", "vendor", null, { placeholder: "any vendor" }));
    box.append(fText(L.match, "id", "plug-in ID", null, { placeholder: "any", title: "The format's own plug-in ID (VST3 class ID, CLAP ID, VST2 unique ID): with it, the layout matches only that plug-in, whatever its name, and wins over layouts that match by name" }));
    box.append(fSelect(L.match, "format", "format", null, [[undefined, "any format"], ["VST2", "VST2"], ["VST3", "VST3"], ["CLAP", "CLAP"]],
      { title: "Vendor and name are the same for VST3 and CLAP, so leaving format out covers both" }));
    if (S.sheet && S.sheet.plugin)
      box.append(field("", smallButton("Match the loaded sheet", "", () => edit(() => { setVal(L.match, "vendor", S.sheet.plugin.vendor); setVal(L.match, "name", S.sheet.plugin.name); if (S.sheet.plugin.id) setVal(L.match, "id", S.sheet.plugin.id); }, []))));
    box.append(h3("Control defaults"));
    box.append(fSelect(L, "refresh", "refresh", "layout", [[undefined, "default (none)"], ["none", "none"], ["settle", "settle"]], { title: "settle: the value text is asked again 150, 500 and 1000 ms after each change" }));
    box.append(fSelect(L, "typing", "typing", "layout", [[undefined, "default (mapping with values, else plugin)"], ["plugin", "plugin"], ["mapping", "mapping"], ["normalised", "normalised"]]));
    box.append(h3("Advanced"));
    box.append(fNum(L, "min_resolved", "min_resolved", "layout", { placeholder: "100", title: "Share (percent) of references that must match; below 100 the missing items are left out" }));
  }

  /** The layout: its width, padding, gap, background, title line, look and text. */
  function inspectLayout(box, L) {
    box.append(field("", smallButton("Basics…", "How big a shell can be, and how its parts are sized, with the numbers of the theme in use", () => { fillBasics(); $("basics").showModal(); })));
    if (canRelease()) {
      box.append(help("A page laid out in flowed columns (an older layout): Release all turns it into columns and rows, everything where it stands now."));
      box.append(field("", smallButton("Release all", "Turn the columns and rows into one free canvas per page, everything where it stands now (one undo step). The columns become the page's columns. Footers stay as they are", releaseAll)));
    }
    widthField(box, L);
    box.append(paddingField(L, "layout", 4, "Around the shell: one number or [left, right, top, bottom]. Bitwig already pads the body 4 px on every side, so a new layout has 0; left out, it is 4"));
    if (canRelease() || hasFooter()) // the only places it shows: a page of columns and rows spaces its items itself
      box.append(fNum(L, "gap", "gap", "layout", { placeholder: "4", title: "Between columns (of flowed pages) and between footer items" }));
    box.append(fText(L, "background", "background", "layout", { list: colourList(), colour: true, placeholder: "theme default" }));
    box.append(fSelect(L, "title", "title line", "layout", tri("true"), { title: "The plug-in's name line" }));
    stripeEditor(box, L);
    box.append(h3("Fonts and colours"));
    for (const w of ["title", "header", "label", "value"]) {
      box.append(fText(L, w + "_font", w + " font", "layout", { list: fontList(), placeholder: "theme default" }));
      box.append(fText(L, w + "_color", w + " colour", "layout", { list: colourList(), colour: true, placeholder: "theme default" }));
    }
    box.append(h3("Fixed line heights"));
    box.append(fNum(L, "header_height", "header height", "layout"));
    box.append(fNum(L, "label_height", "label height", "layout"));
    box.append(fNum(L, "value_height", "value height", "layout"));
    box.append(fNum(L, "footer_gap", "footer gap", "layout"));
    if (has(L, "fill_height")) { // only flowed pages: a page of columns and rows fills the height anyway
      box.append(h3("Advanced"));
      box.append(fSelect(L, "fill_height", "fill height", "layout", tri("false"), { title: "Older layouts with flowed columns: the columns (backgrounds, dividers) run down to the bottom of the device. A page of columns and rows always fills the device's height" }));
    }
    otherKeys(box, L, PPB.LAYOUT_KEYS, "layout");
  }

  /** The width: fitted to the columns, or a number. The right-hand bar is beside the layout and adds to the device's width. */
  function widthField(box, L) {
    const fit = fitsColumns(L);
    const s = selectEl("", "", {});
    s.append(new Option("flexible", "fit"), new Option("fixed", "fixed"));
    s.value = fit ? "fit" : "fixed";
    s.addEventListener("change", () => edit(() => {
      if (s.value === "fit") return setVal(L, "width", undefined, "layout");
      const cp = pageCanvas(usesPages() ? S.page : null), pad = paddingOf(L), now = cp ? Math.round(getAt(L, cp).width) + pad[0] + pad[1] : 300;
      setVal(L, "width", Math.max(EC.MIN_WIDTH, now), "layout");
      for (const i of usesPages() ? L.pages.map((_, j) => j) : [null]) { // the columns' fitted sizes go: they share the fixed width evenly
        const c = pageCanvas(i) && getAt(L, pageCanvas(i));
        if (c && isObj(c.sections)) for (const g of EC.arrange.bandsOf(c.sections)) for (const col of (isObj(g) && g.columns) || []) if (isObj(col)) delete col.size;
      }
    }, ed.sel));
    const parts = [s];
    if (!fit) {
      const id = F.id(), n = input("number", Math.round(L.width), "");
      n.min = String(EC.MIN_WIDTH);
      n.addEventListener("input", () => { const v = Math.round(Number(n.value)); if (v >= EC.MIN_WIDTH) fieldEdit(id, () => setVal(L, "width", v, "layout")); });
      n.addEventListener("blur", () => { // under the minimum: the minimum, as Grid's width does
        if (n.value !== "" && Math.round(Number(n.value)) < EC.MIN_WIDTH) { toast(`A fixed width is at least ${EC.MIN_WIDTH}: about one standard knob`); n.value = EC.MIN_WIDTH; fieldEdit(id, () => setVal(L, "width", EC.MIN_WIDTH, "layout")); }
        ed.endField();
      });
      parts.push(n);
    }
    box.append(field("width", parts, fit ? "Fit to columns: as wide as the columns need (each column as wide as what stands in it, or its pinned width)" : `Fixed: the layout is this wide, padding included; the columns share it. At least ${EC.MIN_WIDTH}: about one standard knob`));
    const bar = PPB.toolbarParts(L).barWidth;
    if (bar) box.append(help(`The bar on the right is beside the layout: it adds ${bar} units to the device's width, not to the layout's.`));
  }

  /** Pages: how they are chosen, and adding one. */
  function inspectPages(box, L) {
    box.append(help(usesPages() ? `${L.pages.length} pages, each with its own columns and rows. Deleting all pages but one goes back to one page.` : "One page. Add Page makes it the first of several, each with its own columns and rows."));
    box.append(field("", smallButton("Add Page", "A new page with one column and one row", addPage)));
    if (!usesPages()) return;
    const buttons = PPB.pageButtons(L).length, pieces = PPB.toolbarParts(L).pagePieces, how = PPB.chooserOf(L);
    box.append(h3("Choosing a page"));
    const ways = [buttons ? `${buttons} page button${buttons === 1 ? "" : "s"} on the shell` : null, pieces.length ? `the toolbar's page buttons (${pieces.join(", ")})` : null].filter(Boolean);
    box.append(help((ways.length ? `In Bitwig a page is chosen with ${ways.join(" and ")}. ` : "Add a page button (Add › Button) or the toolbar's page buttons (◂ previous, ▸ next and others, under Toolbar). ") +
      (how === "none" ? "The title line has no page choice." : ways.length ? `The title line shows them as ${how} too.` : `Until then, Bitwig shows the pages as ${how} on the title line.`)));
    box.append(fSelect(L, "page_wrap", "wrap around", "layout", tri("false"), { title: "Previous and next go round: past the last page to the first, and back (page_wrap). Then the toolbar may have ◂ or ▸ alone" }));
    box.append(h3("Advanced"));
    box.append(fSelect(L, "page_chooser", "title line", "layout", [[undefined, "automatic (tabs without page buttons or pieces)"], ["tabs", "tabs, always"], ["dropdown", "dropdown, always"], ["none", "none"]],
      { title: "The page choice on the title line (page_chooser)" }));
  }

  /**
   * "padding" on the layout, a column or a row: one number, or each side ([left, right, top, bottom], the
   * schema's order) as labelled boxes on their own line. On a column or row it sits inside its width.
   */
  function paddingField(o, level, def, title) {
    const four = Array.isArray(o.padding);
    const id = F.id();
    const mode = selectEl("", "", { className: "mode" });
    mode.append(new Option("one", "one"), new Option("each side", "four"));
    mode.value = four ? "four" : "one";
    mode.addEventListener("change", () => edit(() => {
      const cur = isNum(o.padding) ? o.padding : def;
      setVal(o, "padding", mode.value === "four" ? [cur, cur, cur, cur] : Array.isArray(o.padding) ? o.padding[0] : undefined, level);
    }, ed.sel));
    if (four) {
      const wrap = document.createElement("div");
      wrap.append(field("padding", mode, title), F.numbers([["L", "left"], ["R", "right"], ["T", "top"], ["B", "bottom"]].map(([label, side], i) => ({
        label, title: `Padding ${side} (layout units, 0 to 200)`, min: "0", get: () => o.padding[i], set: (v) => { o.padding[i] = v; },
      }))));
      return wrap;
    }
    const n = input("number", isNum(o.padding) ? o.padding : "", String(def));
    n.min = "0";
    n.addEventListener("input", () => fieldEdit(id, () => setVal(o, "padding", n.value === "" ? undefined : Number(n.value), level)));
    return field("padding", [mode, n], title);
  }

  /**
   * toolbar: Bitwig's whole row, chosen pieces (pages, sidechain, outputs, search), or no row. The container
   * button (the arrow) is Bitwig's FX container and always stays: in the row, or on the title line.
   */
  function toolbarEditor(box, L) {
    const s = document.createElement("select");
    s.append(new Option("Bitwig's whole row", "all"), new Option("chosen pieces (top row)", "some"),
      new Option("bar on the right", "right"), new Option("no row (→ on the title line)", "none"));
    const parts = PPB.toolbarParts(L);
    const onlyPieces = isObj(L.toolbar) && Object.keys(L.toolbar).every((k) => k === "page_pieces"); // Bitwig's whole row, plus the page pieces
    s.value = L.toolbar === false ? "none" : parts.right ? "right" : isObj(L.toolbar) && !onlyPieces ? "some" : "all";
    s.addEventListener("change", () => edit(() => {
      const keep = PPB.toolbarParts(L), pp = isObj(L.toolbar) && Array.isArray(L.toolbar.page_pieces) ? L.toolbar.page_pieces : null;
      const pieces = (right) => (pp ? pp.filter((e) => !(right && String(e).trim().toLowerCase() === "menu")) : null); // no page menu in the bar
      delete L.search; // carried into toolbar.search (and none with the bar)
      if (s.value === "all") setVal(L, "toolbar", pp ? { page_pieces: pp } : undefined, "layout");
      else if (s.value === "none") setVal(L, "toolbar", false, "layout"); // no row: no page pieces (page buttons can go on the shell)
      else {
        const o = s.value === "right" ? { position: "right" } : {};
        for (const k of PPB.TOOLBAR_PIECES) if (keep.row && !keep[k] && !(s.value === "right" && k === "search")) o[k] = false;
        const kept = pieces(s.value === "right");
        if (kept && kept.length) o.page_pieces = kept;
        setVal(L, "toolbar", o, "layout");
      }
    }, ed.sel));
    box.append(field("toolbar", s, "Bitwig's toolbar: a row over the shell, a bar down its right edge, or none; the container button (→) always stays"));
    if (parts.row) pagePiecesField(box, L, parts); // first: the layout's own buttons
    const labels = { pages: "Parameters / Programs tabs", sidechain: "sidechain", outputs: "outputs", search: "search field" };
    const wrap = F.checks(PPB.TOOLBAR_PIECES.filter((k) => !(k === "search" && parts.right)).map((k) => ({ // no search field in the bar
      text: labels[k], on: parts[k], disabled: !isObj(L.toolbar),
      set(on) {
        setKey(L.toolbar, k, on ? undefined : false, PPB.TOOLBAR_PARTS); // true is the default: left out
        if (on) delete L.toolbar[k];
        if (k === "search") delete L.search;
      },
    })).concat({ text: "→ container (always)", on: true, disabled: true, title: "Bitwig's FX container button: always there (in the row, at the bottom of the bar, or at the end of the title line)" }), "one-col");
    box.append(field(parts.row ? "pieces" : "", wrap, isObj(L.toolbar) ? "Untick a piece to leave it out" : "Choose \"chosen pieces\" or \"bar on the right\" to leave pieces out"));
    if (parts.row && !parts.pages && parts.parameters)
      box.append(help("Only the Programs tab goes: the Parameters tab stays while sidechain or outputs is kept (their pages switch back through it). Untick sidechain and outputs too to remove it."));
    if (parts.right) { // the bar's own settings
      const sub = document.createElement("div");
      sub.className = "sub";
      sub.append(fText(L.toolbar, "style", "button style", null, { list: buttonStyleList(), placeholder: "Borderless", title: "A theme button style for the bar's buttons, its ◂ ▸ arrows too (as Bitwig's push button of that name, or that name plus \" button\")" }));
      sub.append(fNum(L.toolbar, "size", "size", null, { placeholder: String(PPB.BAR_SIZE), title: "The buttons' width and height, 12 to 60" }));
      sub.append(fNum(L.toolbar, "gap", "gap", null, { placeholder: String(PPB.BAR_GAP), title: "Between buttons, above the first, under the last and beside the shell, 0 to 20" }));
      sub.append(fText(L.toolbar, "background", "background", null, { list: colourList(), colour: true, placeholder: "Device Header", title: "The bar's own background; without it, Device Header: the colour of Bitwig's device title bar (unselected)" }));
      sub.append(fSelect(L.toolbar, "divider", "divider", null, tri("false"), { title: "Bitwig's separator line between the shell and the bar (adds 1 + gap to the width)" }));
      sub.append(fSelect(L.toolbar, "list", "list switch", null, tri("false"), { title: "A toggle with Bitwig's list icon: Bitwig's full parameter list in place of the layout (starts on the layout each time)" }));
      barOrderEditor(sub, L.toolbar);
      sub.append(help(`The bar adds ${parts.barWidth} units (size ${parts.size} + gap ${parts.gap}${parts.divider ? ` + divider 1 + gap ${parts.gap}` : ""}) to the device's width, and the shell gets the toolbar row's height back.`));
      box.append(sub);
    }
    if (L.search !== undefined) box.append(fSelect(L, "search", "search", "layout", tri("true"), { title: "The same as toolbar: {search: false}" }));
  }

  /**
   * The layout's own page buttons in the toolbar (page_pieces): Previous and Next (Bitwig's arrows), the page tabs and
   * the page menu (top row only), as one group: in the row before the search field, in the bar where its order puts
   * "page pieces" (after the Layout button when it doesn't). A piece added keeps the others' order: Previous first,
   * Next last, the others before Next.
   */
  function pagePiecesField(box, L, parts) {
    const t = () => (isObj(L.toolbar) ? L.toolbar : null), cur = parts.pagePieces;
    const labels = { previous: "◂ previous page", tabs: "page tabs", menu: "page menu (top row only)", next: "▸ next page" };
    const wrap = F.checks(["previous", "tabs", "menu", "next"].map((k) => ({
      text: labels[k], on: cur.includes(k), disabled: k === "menu" && parts.right,
      title: k === "tabs" && parts.right ? "In the bar: a numbered button per page, its name as the tooltip" : "",
      set(on) {
        if (!t()) L.toolbar = {};
        // ◂ and ▸ come as a pair unless the pages wrap around (a lone one would stop at the first or last page)
        const pair = (k === "previous" || k === "next") && L.page_wrap !== true ? ["previous", "next"] : [k];
        const list = (Array.isArray(L.toolbar.page_pieces) ? L.toolbar.page_pieces.map((e) => String(e).trim().toLowerCase()) : []).filter((e) => !pair.includes(e));
        if (on) for (const q of pair) {
          if (q === "previous") list.unshift(q);
          else if (q === "next" || !list.includes("next")) list.push(q);
          else list.splice(list.indexOf("next"), 0, q);
        }
        setKey(L.toolbar, "page_pieces", list.length ? list : undefined, PPB.TOOLBAR_PARTS);
        if (!list.length) delete L.toolbar.page_pieces;
        if (!Object.keys(L.toolbar).length) delete L.toolbar; // Bitwig's whole row again
      },
    })), "one-col");
    box.append(field("page buttons", wrap, "Buttons in the toolbar that turn the layout's pages (page up and down): ◂ previous and ▸ next, Bitwig's arrows (as a pair, unless Pages › wrap around is on); the page tabs; the page menu"));
    if (!usesPages()) box.append(help("Page buttons show once the layout has two pages or more: add a page with Add Page in Pages."));
  }

  /**
   * The bar's order (PanelHooks.bar): its entries from the top, up and down, add and remove. The container
   * button is always shown (locked: appended when the order leaves it out); spacer may come several times;
   * align places the stack only without a spacer.
   */
  function barOrderEditor(box, t) {
    const order = Array.isArray(t.order) ? PPB.expandOrder(t.order.map((e) => String(e).trim().toLowerCase())) : PPB.BAR_ORDER.slice();
    const write = (next) => edit(() => {
      const same = next.length === PPB.BAR_ORDER.length && next.every((e, i) => e === PPB.BAR_ORDER[i]);
      setKey(t, "order", same ? undefined : next, PPB.TOOLBAR_PARTS); // the default order isn't written
      if (same) delete t.order;
      if (next.includes("spacer")) delete t.align; // align needs an order without a spacer
      // page buttons: placed by the order, chosen by page_pieces. Added here with none chosen: previous and next, so
      // they show; taken out here: none
      const pp = Array.isArray(t.page_pieces) ? t.page_pieces : [];
      if (next.includes("page_pieces") && !order.includes("page_pieces") && !pp.length) setKey(t, "page_pieces", ["previous", "next"], PPB.TOOLBAR_PARTS);
      if (!next.includes("page_pieces") && order.includes("page_pieces")) delete t.page_pieces;
    }, ed.sel);
    const names = { layout: t.list === true ? "Layout (mode button)" : "Parameters tab", list: "List (mode button)", programs: "Programs tab", sidechain: "sidechain", outputs: "outputs", page_pieces: "page buttons", container: "→ container (always)", spacer: "spacer (spare height)" };
    const list = document.createElement("div");
    list.className = "bar-order";
    const parts = PPB.toolbarParts(layout());
    if (parts.forcedLayout) { // put first by the framework: the way back to the layout
      const r = document.createElement("div");
      r.className = "bar-order-row implied";
      r.title = "Not in the order, but the list, Programs, sidechain or outputs can show: the framework puts it first";
      r.append(Object.assign(document.createElement("span"), { textContent: names.layout + " (first, always)" }));
      list.append(r);
    }
    const shown = order.includes("container") ? order : order.concat(["container"]);
    shown.forEach((e, i) => {
      const r = document.createElement("div");
      r.className = "bar-order-row" + (i >= order.length ? " implied" : "");
      const n = document.createElement("span");
      n.textContent = names[e] || e;
      if (e === "list" && t.list !== true) n.title = "Shows only with the list switch on";
      if (e === "page_pieces") n.title = "Where the page buttons go; which ones show is ticked under page buttons above";
      r.append(n);
      const b = (label, title, fn, off) => { const x = document.createElement("button"); x.className = "small"; x.textContent = label; x.title = title; x.disabled = !!off; x.addEventListener("click", fn); r.append(x); };
      const real = i < order.length;
      b("↑", "Move up", () => { const o = order.slice(); [o[i - 1], o[i]] = [o[i], o[i - 1]]; write(o); }, !real || i === 0);
      b("↓", "Move down", () => { const o = order.slice(); [o[i + 1], o[i]] = [o[i], o[i + 1]]; write(o); }, !real || i >= order.length - 1);
      b("×", e === "container" ? "The container button is always shown" : "Leave it out (it isn't shown)", () => { const o = order.slice(); o.splice(i, 1); write(o); }, e === "container" || !real);
      list.append(r);
    });
    const addable = PPB.BAR_ENTRIES.filter((e) => e !== "pages" && (e === "spacer" || !order.includes(e)));
    const add = document.createElement("select");
    add.append(new Option("+ add…", ""));
    for (const e of addable) add.append(new Option(names[e] || e, e));
    add.addEventListener("change", () => { if (!add.value) return; const o = order.slice(); const at = o.indexOf("container"); o.splice(at < 0 ? o.length : at, 0, add.value); write(o); });
    const wrap = document.createElement("div");
    wrap.append(list, add);
    box.append(field("order", wrap, "The bar's entries from the top; a spacer takes the spare height"));
    // align: where the stack sits. It needs an order without a spacer, so choosing one takes the spacers out of the order
    // (+ add… puts a spacer back, and the spacer places the buttons again)
    const spaced = order.includes("spacer");
    const al = document.createElement("select");
    al.append(new Option(spaced ? "by the spacer" : "default (top)", ""), new Option("top", "top"), new Option("center", "center"), new Option("bottom", "bottom"));
    al.value = !spaced && ["top", "center", "bottom"].includes(String(t.align || "").trim().toLowerCase()) ? String(t.align).trim().toLowerCase() : "";
    al.addEventListener("change", () => edit(() => {
      if (!al.value) { delete t.align; return; }
      if (spaced) setKey(t, "order", order.filter((e) => e !== "spacer"), PPB.TOOLBAR_PARTS);
      setKey(t, "align", al.value, PPB.TOOLBAR_PARTS);
    }, ed.sel));
    box.append(field("align", al, spaced ? "Where the buttons sit: the spacer places them now. Top, center or bottom takes the spacer out of the order and stacks them there" : "Where the stack sits: top, center or bottom"));
  }

  /** stripe: none, the defaults (Knob Value Color, 2), or a colour and height of its own. */
  function stripeEditor(box, L) {
    box.append(h3("Stripe"));
    const s = document.createElement("select");
    s.append(new Option("none", "none"), new Option("default (Knob Value Color, 2)", "true"), new Option("colour and height", "object"));
    s.value = !PPB.hasStripe(L) ? "none" : isObj(L.stripe) ? "object" : "true";
    s.addEventListener("change", () => edit(() => setVal(L, "stripe", s.value === "none" ? undefined : s.value === "true" ? true : { color: "Knob Value Color", height: PPB.STRIPE_HEIGHT }, "layout"), ed.sel));
    box.append(field("stripe", s, "An accent line across the top of the shell, above the top padding; counts in the height"));
    if (isObj(L.stripe)) {
      const sub = document.createElement("div");
      sub.className = "sub";
      sub.append(fText(L.stripe, "color", "colour", null, { list: colourList(), colour: true, placeholder: "Knob Value Color" }));
      sub.append(fNum(L.stripe, "height", "height", null, { placeholder: "2", title: "1 to 20 layout units" }));
      box.append(sub);
    }
  }

  /**
   * mode_colors: the parameter, a colour per mode (the modes of its dropdown's choices, else its step names)
   * and the parts that take it.
   */
  function modeEditor(box, L) {
    box.append(h3("Mode colours"));
    const m = L.mode_colors;
    if (!isObj(m)) {
      const b = document.createElement("button");
      b.className = "small";
      b.textContent = "Add mode colours";
      b.title = "A colour for each mode of a parameter (a reverb's mode), on the parts you choose";
      const first = [];
      PPB.walkItems(L, [], (it) => { if ((kindOf(it) === "dropdown" || kindOf(it) === "options") && Array.isArray(it.choices) && it.choices.length) first.push(it); });
      b.addEventListener("click", () => edit(() => setVal(L, "mode_colors", { param: first.length ? String(first[0][kindOf(first[0])]) : "", map: {} }, "layout"), ed.sel));
      box.append(help("A colour for each mode of a parameter, shown live on the stripe, the knobs' arcs, the headers, the dividers, the background or the envelopes."), field("", b));
      return;
    }
    const refs = [];
    PPB.walkItems(L, [], (it) => { if (kindOf(it) === "dropdown" || kindOf(it) === "options") refs.push(String(it[kindOf(it)])); });
    box.append(fText(m, "param", "parameter", null, { list: refs.concat(params().map((p) => p.name)), optional: false, placeholder: "required", title: "The parameter whose modes pick the colour; its modes are the choices of its first dropdown with choices, else its step names" }));
    const mode = PPB.currentMode(L, params(), S.modePreview);
    if (!isObj(m.map)) m.map = {};
    const map = m.map;
    const keyOf = (name) => Object.keys(map).find((k) => k.trim().toLowerCase() === String(name).trim().toLowerCase());
    const names = mode ? mode.names.map((x) => x.name) : [];
    const extra = Object.keys(map).filter((k) => !names.some((n) => n.trim().toLowerCase() === k.trim().toLowerCase()));
    box.append(help(names.length ? "A colour for each mode; leave one empty for the parts' own colours." : "No modes found: give the parameter a dropdown with choices (or load the sheet for its step names)."));
    const apply = [...PPB.modeTargets(L)];
    for (const name of names.concat(extra)) {
      const k = keyOf(name);
      if (k !== undefined && isObj(map[k])) { modePartsEditor(box, map, k, name, apply, mode, extra.includes(name)); continue; }
      const id = F.id();
      const t = input("text", k !== undefined ? map[k] : "", "own colours");
      const dl = combo(t, colourList(), { colour: true, placeholder: "the parts' own colours" }, () => { const key = keyOf(name); return key !== undefined ? map[key] : undefined; },
        (v) => { put(v === undefined ? "" : v); ed.endField(); renderInspector(); });
      const c = F.swatch(k !== undefined ? map[k] : "", "#808080", (hex) => { t.value = hex; put(hex); });
      const put = (v) => fieldEdit(id, () => {
        const key = keyOf(name);
        if (v === "") { if (key !== undefined) delete map[key]; }
        else map[key !== undefined ? key : name] = v;
      });
      t.addEventListener("input", () => put(t.value.trim()));
      t.addEventListener("blur", ed.endField);
      const split = document.createElement("button");
      split.className = "small";
      split.textContent = "per part";
      split.title = "A colour per part (stripe, knob arc, header, ...) for this mode";
      split.addEventListener("click", () => edit(() => {
        const key = keyOf(name);
        const one = key !== undefined && typeof map[key] === "string" ? map[key] : "#808080";
        const o = {};
        for (const tg of apply) o[tg] = one;
        map[key !== undefined ? key : name] = o;
      }, ed.sel));
      const f = field(name + (mode && name === mode.current ? " ●" : ""), [t, dl, c, split], extra.includes(name) ? "Not a mode of the parameter: never shown" : `Colour for "${name}" on every part`, extra.includes(name));
      box.append(f);
    }
    mixEditor(box, m, apply);
    // apply: the parts that take the mode colour
    const targets = PPB.modeTargets(L);
    const wrap = F.checks(PPB.MODE_TARGETS.map((t) => ({
      text: t.replace("_", " "), on: targets.has(t),
      set(on) {
        const set = new Set(PPB.modeTargets(L));
        if (on) set.add(t); else set.delete(t);
        setKey(m, "apply", PPB.MODE_TARGETS.filter((x) => set.has(x)), ["param", "map", "apply"]);
      },
    })));
    box.append(field("apply to", wrap, Array.isArray(m.apply) ? "The parts that take the mode colour" : "Default: the stripe (with a stripe) and the knobs' arcs"));
    const rm = document.createElement("button");
    rm.className = "small";
    rm.textContent = "Remove mode colours";
    rm.addEventListener("click", () => edit(() => delete L.mode_colors, ed.sel));
    box.append(field("", rm));
  }

  /** One mode's colours per part: a colour per target in apply; an empty one keeps the part's own colour. */
  function modePartsEditor(box, map, k, name, apply, mode, extra) {
    const o = map[k];
    const head = document.createElement("div");
    head.className = "mode-parts-head";
    head.textContent = name + (mode && name === mode.current ? " ●" : "");
    const one = document.createElement("button");
    one.className = "small";
    one.textContent = "one colour";
    one.title = "Back to one colour for every part";
    one.addEventListener("click", () => edit(() => { const first = Object.values(o).find((v) => typeof v === "string" && v.trim()); if (first) map[k] = first; else delete map[k]; }, ed.sel));
    head.append(one);
    box.append(head);
    const sub = document.createElement("div");
    sub.className = "sub";
    for (const tg of apply) {
      const id = F.id();
      const t = input("text", typeof o[tg] === "string" ? o[tg] : "", "own colour");
      const dl = combo(t, colourList(), { colour: true, placeholder: "the part's own colour" }, () => o[tg],
        (v) => { put(v === undefined ? "" : v); ed.endField(); renderInspector(); });
      const c = F.swatch(o[tg], "#808080", (hex) => { t.value = hex; put(hex); });
      const put = (v) => fieldEdit(id, () => { if (v === "") delete o[tg]; else o[tg] = v; });
      t.addEventListener("input", () => put(t.value.trim()));
      t.addEventListener("blur", ed.endField);
      sub.append(field(tg.replace("_", " "), [t, dl, c], extra ? "Not a mode of the parameter: never shown" : `"${name}" on ${tg.replace("_", " ")}`));
    }
    box.append(sub);
  }

  /** mode_colors.mix: per target in apply, the mode colour's share (0 to 1) mixed into the part's own colour. */
  function mixEditor(box, m, apply) {
    box.append(help("Mix: how much of the mode colour goes into each part (1: the mode colour itself)."));
    for (const tg of apply) {
      const def = PPB.MODE_MIX[tg] !== undefined ? PPB.MODE_MIX[tg] : 1;
      const cur = isObj(m.mix) && isNum(m.mix[tg]) ? m.mix[tg] : def;
      const id = F.id();
      const r = document.createElement("input");
      r.type = "range"; r.min = "0"; r.max = "1"; r.step = "0.01"; r.value = String(cur);
      const out = document.createElement("span");
      out.className = "mix-value" + (isObj(m.mix) && isNum(m.mix[tg]) ? "" : " muted");
      out.textContent = cur.toFixed(2) + (isObj(m.mix) && isNum(m.mix[tg]) ? "" : " (default)");
      r.addEventListener("input", () => {
        const v = Math.round(parseFloat(r.value) * 100) / 100;
        out.textContent = v.toFixed(2) + (v === def ? " (default)" : "");
        fieldEdit(id, () => {
          if (v === def) { if (isObj(m.mix)) { delete m.mix[tg]; if (!Object.keys(m.mix).length) delete m.mix; } }
          else { if (!isObj(m.mix)) setKey(m, "mix", {}, ["param", "map", "mix", "apply"]); m.mix[tg] = v; }
        });
      });
      r.addEventListener("change", ed.endField);
      F.hasDefault(r, def);
      box.append(field("mix " + tg.replace("_", " "), [r, out], `Default ${def}`));
    }
  }

  /** A page: its name (with pages), and its columns and rows, or the note that it is flowed. */
  function inspectPage(box, path) {
    const L = layout(), i = pageIndexOf(path) === undefined ? null : pageIndexOf(path), pg = usesPages() ? L.pages[i] : L, cp = pageCanvas(i);
    if (usesPages()) box.append(fText(pg, "name", "name", "page", { placeholder: "required" }));
    if (!cp) {
      box.append(help("This page is laid out in flowed columns (an older layout). Release all in the Layout turns it into columns and rows."));
      footerButton(box, pg, usesPages() ? ["pages", i] : []);
      if (usesPages()) otherKeys(box, pg, PPB.PAGE_KEYS, "page");
      return;
    }
    const c = getAt(L, cp);
    box.append(help(`${Math.round(c.width)} × ${Math.round(c.height)} units: ` + (fitsColumns(L) ? "as wide as its columns (the layout fits its columns)" : "the layout's width less its padding") +
      ", and the height the device leaves under the toolbar and the title line."));
    box.append(CV.containerFields(cp, { lines: false, help: fitsColumns(L) ? "Columns and rows: Add Column and Add Row in the Outline. Each column is as wide as what stands in it unless pinned; rows share the height evenly unless pinned, and grow to hold what stands in them." : null }));
    if (isNum(c.background) || c.background) box.append(fText(c, "background", "background", "item", { list: colourList(), colour: true, placeholder: "none" }));
    footerButton(box, pg, usesPages() ? ["pages", i] : []);
    if (usesPages()) otherKeys(box, pg, PPB.PAGE_KEYS, "page");
  }

  /** A footer is added from its page (then listed after it in the Outline, where Add fills it). */
  function footerButton(box, pg, base) {
    if (Array.isArray(pg.footer)) return;
    box.append(field("", smallButton("Add Footer", "A row of items under the page's columns, e.g. mode dropdowns: select it in the Outline, then use Add", () => edit(() => { pg.footer = []; }, base.concat("footer")))));
  }

  function inspectColumn(box, c) {
    box.append(fText(c, "header", "header", "column", { title: "When any column of a page has a header, every column gets a header line" }));
    box.append(fText(c, "header_font", "header font", "column", { list: fontList(), placeholder: `layout's: ${layout().header_font || "Default"}` }));
    box.append(fText(c, "header_color", "header colour", "column", { list: colourList(), colour: true, placeholder: `layout's: ${layout().header_color || "theme text"}` }));
    box.append(fNum(c, "width", "width", "column", { placeholder: "its content", title: "Exactly this wide; centres its items" }));
    box.append(paddingField(c, "column", 0, "Space inside the column's edges, inside its width (the header and items get the rest)"));
    box.append(fNum(c, "gap", "gap", "column", { placeholder: "2" }));
    box.append(fSelect(c, "align", "align", "column", [[undefined, isNum(c.width) && c.width > 0 ? "default (center: a fixed width)" : "default (left)"], ["left", "left"], ["center", "center"], ["right", "right"]]));
    const fill = layout().fill_height === true;
    const vf = fSelect(c, "valign", "valign", "column", [[undefined, "default (top)"], ["top", "top"], ["center", "center"], ["bottom", "bottom"]],
      { title: fill ? "Where the content sits in the column's spare height" : "Works with the layout's fill height (off now)", unused: !fill && c.valign !== undefined });
    if (!fill && c.valign === undefined) vf.querySelector("select").disabled = true;
    box.append(vf);
    box.append(fSelect(c, "divider", "divider", "column", tri("false"), { title: "Bitwig's separator line in the gap before this column" }));
    box.append(fText(c, "background", "background", "column", { list: colourList(), colour: true, placeholder: "none: the layout's shows" }));
    conditionsEditor(box, c, "column");
    otherKeys(box, c, PPB.COLUMN_KEYS, "column");
  }

  function inspectFooter(box) {
    box.append(help("Items in one row under the columns, e.g. mode dropdowns. Select the footer, then use Add (or drop parameters on it). The layout's footer gap sets the space above it, with Bitwig's own 2 above and below that gap."));
  }

  function inspectRow(box, r) {
    const kids = Array.isArray(r.row) ? r.row : [];
    if (kids.length && kids.every((c) => kindOf(c) === "spacer") && ed.sel[ed.sel.length - 2] === "items") { // a row of spacers in a column
      const rowSel = ed.sel;
      const b = document.createElement("button");
      b.className = "small";
      b.textContent = "Move spacer to column";
      b.title = "Replace this row with its spacer, in the column, where it takes the column's spare height";
      b.addEventListener("click", () => edit(() => { getAt(layout(), rowSel.slice(0, -1)).splice(rowSel[rowSel.length - 1], 1, ...kids); return kids[0]; }));
      box.append(help("This row holds only spacers: in a row they take spare width, not the column's spare height."));
      box.append(field("vertical", b));
    }
    const tools = document.createElement("div");
    tools.className = "node-tools";
    const tool = (label, title, fn) => { const b = document.createElement("button"); b.className = "small"; b.textContent = label; b.title = title; b.addEventListener("click", fn); tools.append(b); };
    tool("Same knob size", "Every knob in this row gets the first knob's size (a number: a fixed cell)", () => edit(() => {
      const first = kids.find((c) => kindOf(c) === "knob");
      const size = first && first.size !== undefined ? first.size : KNOB_SIZE;
      for (const c of kids) if (kindOf(c) === "knob") setKey(c, "size", size, PPB.ITEM_KEYS);
    }, ed.sel));
    tool("Equal widths", "Every item in this row gets the widest item's width (at least one cell), so the cells are equal", () => edit(() => {
      const w = Math.max(CELL_WIDTH, ...kids.map((c) => (isObj(c) && isNum(c.width) ? c.width : 0)));
      for (const c of kids) if (isObj(c) && kindOf(c) !== "row" && kindOf(c) !== "canvas") setKey(c, "width", w, PPB.ITEM_KEYS);
    }, ed.sel));
    box.append(tools);
    box.append(fNum(r, "gap", "gap", "item", { placeholder: "4" }));
    box.append(fSelect(r, "valign", "valign", "item", [[undefined, "default (top)"], ["top", "top"], ["center", "center"], ["bottom", "bottom"]]));
    box.append(fNum(r, "width", "width", "item", { title: "A fixed width: its items share it equally" }));
    box.append(paddingField(r, "item", 0, "Space inside the row's edges, inside its width (its cells share the rest)"));
    box.append(fSelect(r, "align_knobs", "align knobs", "item", tri("true"), { title: "Knobs line up their labels and centres" }));
    box.append(fText(r, "background", "background", "item", { list: colourList(), colour: true, placeholder: "none" }));
    box.append(fSelect(r, "align", "align", "item", [[undefined, "default (the column's)"], ["left", "left"], ["center", "center"], ["right", "right"]], { title: "In a column: this row only" }));
    alignSection(box, ed.sel);
    conditionsEditor(box, r, "item");
    otherKeys(box, r, ["row", "gap", "valign", "width", "padding", "align_knobs", "background", "align", "visible_if", "enabled_if"], "item"); // a row's height does nothing: listed to remove
  }

  /** A canvas: its size and place, and its sections (guides). (A box or line outside one is refused.) */
  function inspectCanvas(box, it, kind) {
    if (kind !== "canvas") return box.append(help(`A ${kind} is for a canvas; the framework refuses it here. Fix it in the JSON tab.`));
    box.append(help("A free area: what stands on it is placed by x and y. Drag items on the shell; Add puts new ones on it while it (or something on it) is selected."));
    box.append(fNum(it, "width", "width", "item", { optional: false }));
    box.append(fNum(it, "height", "height", "item", { optional: false }));
    box.append(fText(it, "background", "background", "item", { list: colourList(), colour: true, placeholder: "none" }));
    box.append(fSelect(it, "align", "align", "item", [[undefined, "default (the column's)"], ["left", "left"], ["center", "center"], ["right", "right"]], { title: "In a column: this item only" }));
    box.append(fSelect(it, "valign", "valign", "item", [[undefined, "default (the row's)"], ["top", "top"], ["center", "center"], ["bottom", "bottom"]], { title: "In a row: this item only" }));
    alignSection(box, ed.sel);
    box.append(CV.containerFields(ed.sel, { lines: "Bitwig draws a thin line on each divider inside the canvas, in the theme's separator colour; not around it. Off: the columns and rows are guides in the designer only" }));
    conditionsEditor(box, it, "item");
    otherKeys(box, it, ["canvas", "sections"].concat(PPB.COMMON_ITEM_KEYS), "item");
  }

  /** An item on a canvas: where it stands and its size, then what it is (a control as in a column; a box or a line). */
  function inspectPlaced(box, it, kind) {
    const size = (k) => ({ label: k === "width" ? "W" : "H", title: (k === "width" ? "Width" : "Height") + " in layout units; empty: its own size", min: 1, get: () => it[k], set: (v) => { it[k] = Math.max(1, Math.round(v)); } });
    box.append(h3("Placement"), F.numbers([
      { label: "X", title: "From the canvas's left, in layout units", get: () => (isNum(it.x) ? it.x : 0), set: (v) => { it.x = Math.round(v); } },
      { label: "Y", title: "From the canvas's top, in layout units", get: () => (isNum(it.y) ? it.y : 0), set: (v) => { it.y = Math.round(v); } },
      size("width"), size("height"),
    ]));
    if (kind === "box") {
      box.append(h3("Box"));
      box.append(fText(it, "background", "background", "item", { list: colourList(), colour: true, placeholder: "none" }));
      box.append(fText(it, "frame", "frame", "item", { list: colourList(), colour: true, placeholder: "none" }));
      box.append(fNum(it, "frame_width", "frame width", "item"));
      box.append(fNum(it, "radius", "radius", "item"));
      conditionsEditor(box, it, "item");
      return otherKeys(box, it, ["box", "x", "y", "width", "height", "background", "frame", "frame_width", "radius", "visible_if", "enabled_if"], "item");
    }
    if (kind === "line") {
      box.append(h3("Line"));
      box.append(fSelect(it, "line", "direction", "item", [["horizontal", "horizontal"], ["vertical", "vertical"]]));
      box.append(fText(it, "color", "colour", "item", { list: colourList(), colour: true, placeholder: "the separator's" }));
      conditionsEditor(box, it, "item");
      return otherKeys(box, it, ["line", "x", "y", "width", "height", "color", "visible_if", "enabled_if"], "item");
    }
    box.append(h3(kind));
    inspectItem(box, it, kind);
  }

  // ---------- canvases: items placed freely (the core's canvas does the dragging, snapping and lining up) ----------

  /** The canvases of the page shown, as paths. */
  function canvases() {
    const L = layout();
    if (!L) return [];
    const out = [], base = pageBase(), pg = getAt(L, base);
    const visit = (list, p) => (list || []).forEach((it, i) => {
      const q = p.concat(i);
      if (kindOf(it) === "canvas") out.push(q);
      else if (kindOf(it) === "row") visit(it.row, q.concat("row"));
    });
    ((pg && pg.columns) || []).forEach((c, ci) => visit(c.items, base.concat("columns", ci, "items")));
    if (pg && Array.isArray(pg.footer)) visit(pg.footer, base.concat("footer"));
    return out;
  }
  /** What canvas positions are measured on: the padded layout, which Bitwig's height fit zooms (so its scale has the zoom). */
  const canvasHost = () => document.querySelector("#preview .pv-body .pv-padded") || document.querySelector("#preview .pv-body");
  /** A canvas's top left on the host, in layout units (as drawn). */
  function canvasOrigin(path) {
    const body = canvasHost(), t = JSON.stringify(path);
    const n = body && [...body.querySelectorAll(".pv-canvas")].find((e) => e.dataset.path === t || (e.parentElement && e.parentElement.dataset.path === t));
    if (!n) return { x: 0, y: 0 };
    const r = EC.geo.rect(n, body);
    return { x: Math.round(r.x), y: Math.round(r.y) };
  }
  /** An item on a canvas as {x, y, w, h}, changed in place: a size it doesn't write is the one it is drawn at (PPBPreview.itemRect). */
  function placedRect(path) {
    const it = getAt(layout(), path);
    if (!isObj(it)) return undefined;
    return PV.itemRect(it, () => { // as last drawn: the node drawn for this item (its index may have changed since)
      const body = canvasHost();
      let n = body && itemNode(path);
      if (n && n.pvItem && n.pvItem !== it) n = body && [...body.querySelectorAll(".pv-placed")].find((m) => m.pvItem === it);
      return n ? { n, host: body } : null;
    });
  }
  /** Items moved into another canvas (Alt), where they stand; not out of canvases. */
  function putPlaced(paths, into) {
    if (!into.length || kindOf(getAt(layout(), into)) !== "canvas") { toast("Items on a canvas stay on a canvas"); return paths; }
    const L = layout(), to = getAt(L, into), a = canvasOrigin(into);
    const moved = paths.map((p) => { const it = getAt(L, p), o = canvasOrigin(p.slice(0, -2)); return { it, x: o.x + placedRect(p).x, y: o.y + placedRect(p).y, from: getAt(L, p.slice(0, -1)) }; });
    for (const m of moved) { m.from.splice(m.from.indexOf(m.it), 1); m.it.x = m.x - a.x; m.it.y = m.y - a.y; to.canvas.push(m.it); }
    return moved.map((m) => pathOf(m.it));
  }
  const placedSel = () => ed.selection.filter((p) => nodeType(p) === "placed");
  /** The canvas new items go on: the selected one, the one of the selected item, or the page's only canvas when nothing else is on it. */
  function canvasTarget() {
    const L = layout();
    if (!L) return null;
    const t = nodeType(ed.sel);
    if (t === "placed") return ed.sel.slice(0, -2);
    if (t === "cell-band" || t === "cell-column" || t === "cell-row") return CV.entryOf(ed.sel).container;
    if (isCanvas(ed.sel)) return ed.sel;
    if (t === "page") { const c = pageCanvas(pageIndexOf(ed.sel) === undefined ? null : pageIndexOf(ed.sel)); if (c) return c; }
    if (t === "item" || t === "column" || t === "footer") return null;
    const pg = getAt(L, pageBase()), cols = (pg && pg.columns) || [], all = canvases();
    const only = cols.length === 1 && (cols[0].items || []).length === 1 && all.length === 1;
    return only ? all[0] : null;
  }
  const EQ = (a, b) => EC.path.same(a, b);
  /** An edit that puts a new item on a canvas (fn returns it): once drawn, it is moved clear of the others (clearSpot). */
  function placeEdit(fn) {
    let it = null;
    return placing(() => edit(() => (it = fn()), undefined, { after: () => clearSpot(it) || kindOf(it) === "box" })); // a box goes first: drawn again, so nothing is measured where it was
  }
  /** Runs an edit that puts items somewhere (added, dropped, copied): never layout-wide (target.wide), so checked for overlap. */
  function placing(fn) {
    S.placing = true;
    try { return fn(); } finally { S.placing = false; }
  }
  /**
   * A new item that overlaps another (its size is known once drawn) goes to the first free place in its cell (a column
   * fitted to what stands in it widens), top to bottom, left to right: beside or under `near` first (the item it was copied from), then the cell's start, then
   * beside or under each item there. Boxes and lines stay where they are (they may sit under others). With opts.below
   * (Duplicate) below `near` first, the cell growing downwards rather than across (the shared core's belowFirst). True when moved.
   */
  function clearSpot(it, near, opts) {
    const path = it && pathOf(it);
    if (!path || nodeType(path) !== "placed" || !CV.clearSpot(path, near, opts)) return false; // the shared core's
    keeper.reset(); // where it is now is where it stands
    return true;
  }
  /** Puts a new item on a canvas, in the selected cell (else the first): right of the last one there when it fits (always, in a column fitted to what stands in it), else under them; returns it. */
  function placeNew(cv, it) {
    const c = getAt(layout(), cv), list = c.canvas || (c.canvas = []);
    const here = cellHere(), sec = CV.sectionsOf(cv), a = canvasOrigin(cv);
    const cells = sec ? sec.cells.map((q) => Object.assign({}, q, { x: q.x - a.x, y: q.y - a.y })) : [{ x: 0, y: 0, w: c.width || 0, h: c.height || 0, col: 0, row: 0 }];
    const hb = (here && here.band) || 0, inBand = (q) => (q.band || 0) === hb;
    const cell = (here && EQ(here.container, cv) && here.col !== null && cells.find((q) => inBand(q) && q.col === here.col && q.row === (here.row === null ? 0 : here.row)))
      || (here && EQ(here.container, cv) && here.band !== null && here.band !== undefined && cells.find(inBand)) || cells[0];
    const id = EC.arrange.sectionId(cell);
    const rs = list.map((_, i) => ({ r: placedRect(cv.concat("canvas", i)), id: EC.arrange.sectionRef(list[i] && list[i].section) })).filter((e) => e.id === id).map((e) => e.r);
    const GAP = 4;
    let x = cell.x + GAP, y = cell.y + GAP;
    if (UNDER.has(kindOf(it))) { // a box or line: a background at the cell's start, no bigger than the cell (nothing grows for it)
      if (isNum(it.width)) it.width = Math.max(1, Math.min(it.width, cell.w - 2 * GAP));
      if (isNum(it.height)) it.height = Math.max(1, Math.min(it.height, cell.h - 2 * GAP));
    } else if (kindOf(it) === "view") { // a custom view: its own size, at most what its cell has (a fitted column widens for it); its size is a default, not a minimum
      const grows = fitsColumns(layout()) && isPageCanvas(cv);
      if (isNum(it.width) && !grows) it.width = Math.max(8, Math.min(it.width, cell.w - 2 * GAP));
      if (isNum(it.height)) it.height = Math.max(8, Math.min(it.height, cell.h - 2 * GAP));
    }
    if (!UNDER.has(kindOf(it)) && rs.length) {
      const last = rs[rs.length - 1];
      const grows = fitsColumns(layout()) && isPageCanvas(cv); // a column fitted to what stands in it widens for it
      const w = isNum(it.width) ? it.width : 40;
      if (grows || last.x + last.w + GAP + w <= cell.x + cell.w) { x = last.x + last.w + GAP; y = last.y; }
      else y = Math.max(...rs.map((r) => r.y + r.h)) + GAP;
    }
    const below = cell.y + cell.h - GAP - y; // a view put under what is there: no taller than the room left, while that is a usable size
    if (kindOf(it) === "view" && isNum(it.height) && it.height > below && below >= 24) it.height = Math.round(below);
    it.x = x;
    it.y = y;
    it.section = id;
    if (kindOf(it) === "box") list.unshift(it); // a box is a background: behind what is already there
    else list.push(it);
    return it;
  }
  /**
   * An item on a canvas dragged in the Outline: onto a band, column or row, it goes into that cell (a band's or column's
   * first row), at the first free place there (clearSpot), after what already stands in it; onto another item, before
   * it, in that item's cell (in the same cell only its order changes: where it stands stays). Within its own canvas
   * (page). Checked like a move on the shell: never refused for want of room (Problems lists what doesn't fit its cell).
   */
  function dropPlaced(src, target) {
    const plan = CV.dropPlan(src, target); // the shared core's: which cell, before what
    if (plan.same) return;
    if (plan.why) return toast(plan.why === "other" ? "Items move to another page on the shell, not in the Outline" : "It can't go there");
    const L = layout(), A = EC.arrange, list = getAt(L, src.slice(0, -2)).canvas, it = getAt(L, src), before = plan.before && getAt(L, plan.before), id = plan.id;
    return placing(() => edit(() => {
      list.splice(list.indexOf(it), 1);
      if (before) list.splice(list.indexOf(before), 0, it);
      else { // after the last item in that cell (the Outline's order there is the drawing order)
        let last = -1;
        list.forEach((n, i) => { if (isObj(n) && A.sectionRef(n.section) === id) last = i; });
        list.splice(last + 1, 0, it);
      }
      if (plan.moved) CV.settle(pathOf(it), id); // the keeper isn't reset: the other items follow their cells when this one widens a fitted column
      return it;
    }, undefined, plan.moved ? { after: () => clearSpot(it) } : undefined));
  }
  /** A parameter, or an item from a column, dropped on a canvas: placed where the mouse is. */
  function dropOnCanvas(p, cv, e) {
    const body = canvasHost(), a = canvasOrigin(cv);
    let at = { x: 4, y: 4 };
    if (e && body) { const r = body.getBoundingClientRect(), s = EC.geo.scale(body); at = { x: Math.max(0, Math.round((e.clientX - r.left) / s - a.x)), y: Math.max(0, Math.round((e.clientY - r.top) / s - a.y)) }; }
    const c = getAt(layout(), cv), list = c.canvas || (c.canvas = []);
    if (p.param) {
      const h = PPB.paramHints(p.param), kind = h.toggle ? "toggle" : h.stepped && p.param.steps > 2 ? "dropdown" : "knob";
      return placing(() => edit(() => {
        const it = Object.assign(newItem(kind, p.param), at);
        if (kind === "knob" && h.values) S.pending.set(it, { values: Object.assign({}, h.values, h.curve === "log" ? { curve: "log" } : {}) });
        list.push(it);
        return it;
      }));
    }
    const src = getAt(layout(), p.path), from = getAt(layout(), p.path.slice(0, -1));
    if (["row", "spacer", "canvas"].includes(kindOf(src))) return toast("Rows, spacers and canvases don't go on a canvas");
    placing(() => edit(() => { from.splice(from.indexOf(src), 1); list.push(Object.assign(src, at)); return src; }));
  }

  // ---------- Release all: a row/column shell into free items where they stand ----------

  /**
   * Every page's columns become one canvas, everything on it where the preview draws it now, as one undo step:
   * column backgrounds become boxes, headers text, and a column's divider the new column's; items keep their keys and get x and y, and the
   * width they were drawn at when they had none. The old columns become the canvas's sections, at their widths.
   * Footers stay as they are. Spacers, fill_height and the rows' lining up are given up (they place nothing any more).
   */
  function releaseAll() {
    const L = layout();
    if (!L) return;
    const keep = S.page, plans = [];
    let stuck = false;
    for (const pi of usesPages() ? L.pages.map((_, i) => i) : [null]) {
      const base = pi === null ? [] : ["pages", pi], pg = getAt(L, base);
      if (!isObj(pg) || !Array.isArray(pg.columns) || !pg.columns.length || isReleased(pg)) continue;
      if (pi !== null && pi !== S.page) { S.page = pi; renderPreview(); }
      const plan = releasePlan(L, pg, base);
      if (plan && plan.stuck) stuck = true; else if (plan) plans.push({ pg, plan });
    }
    S.page = keep;
    if (stuck) { renderPreview(); return toast(CANT_MERGE("The layout")); }
    if (!plans.length) { renderPreview(); return toast("Nothing to release: every page is already one free canvas"); }
    edit(() => {
      for (const { pg, plan } of plans) pg.columns = [{ items: [plan.canvas] }];
      // a knob a row lined up (RowAligner) is spaced differently on its own: move it so the knob itself stays put
      for (const [i, { plan }] of plans.entries()) {
        if (!plan.knobs.length) continue;
        S.page = usesPages() ? L.pages.indexOf(plans[i].pg) : S.page;
        renderPreview();
        const body = document.querySelector("#preview .pv-body");
        for (const k of plan.knobs) {
          const n = body && itemNode(pathOf(k.it)), kn = n && n.querySelector(".pv-knob"), cv = n && n.closest(".pv-canvas");
          if (!kn || !cv) continue;
          const z = EC.geo.rect(cv, body).w / cv.offsetWidth || 1, dy = Math.round((EC.geo.rect(kn, body).y - EC.geo.rect(cv, body).y) / z) - k.y;
          if (dy) k.it.y = Math.max(0, k.it.y - dy);
        }
      }
      S.page = keep;
    }, []);
    toast(`Released: ${plans.length === 1 ? "the page is" : plans.length + " pages are"} one canvas now, everything where it stood`);
  }
  /** A page that is one column holding one canvas. */
  /** The gap a layout-wide change's re-pack (fit) closes the space between items to, at most: fixed, the layout's gap is for flowed pages and footers. */
  const CLOSING_GAP = 4;
  /** Whether a page has a footer (the layout's gap spaces its items). */
  const hasFooter = () => { const L = layout(); return !!L && (usesPages() ? L.pages : [L]).some((pg) => isObj(pg) && Array.isArray(pg.footer) && pg.footer.length > 0); };
  const canRelease = () => { const L = layout(); return !!L && (usesPages() ? L.pages : [L]).some((pg) => isObj(pg) && Array.isArray(pg.columns) && pg.columns.length && !isReleased(pg)); };
  const isReleased = (pg) => pg.columns.length === 1 && isObj(pg.columns[0]) && (pg.columns[0].items || []).length === 1 && kindOf(pg.columns[0].items[0]) === "canvas";

  /** The canvas a page's columns become, measured on the preview as drawn now (the page must be the one shown). */
  function releasePlan(L, pg, base) {
    const body = document.querySelector("#preview .pv-body"), row = body && body.querySelector(".pv-columnsrow");
    if (!row || !row.offsetWidth) return null;
    const R0 = EC.geo.rect(row, body), z = R0.w / row.offsetWidth || 1; // the preview's zoom (fit like Bitwig)
    const at = (n) => { const r = EC.geo.rect(n, body); return { x: Math.round((r.x - R0.x) / z), y: Math.round((r.y - R0.y) / z), w: Math.round(r.w / z), h: Math.round(r.h / z) }; };
    const drawn = [...row.querySelectorAll("[data-path]")], nodes = (path) => { const t = JSON.stringify(path); return drawn.filter((n) => n.dataset.path === t); };
    const copy = (o) => JSON.parse(JSON.stringify(o));
    const boxes = [], lines = [], texts = [], items = [], cols = [], knobs = [], fills = [];
    const place = (it, kind, ns, fallback) => {
      const n = copy(it);
      const outer = ns.length ? at(ns[0]) : fallback, inner = ns.length ? at(ns[ns.length - 1]) : null;
      n.x = Math.max(0, outer.x);
      n.y = Math.max(0, outer.y);
      if (!isNum(n.width) && inner && inner.w > 0) n.width = inner.w; // it took its column's width
      delete n.fill_height;
      if (kind !== "text") { delete n.align; delete n.valign; } // they placed it in its column; x and y do now
      const kn = kind === "knob" && ns.length && ns[ns.length - 1].querySelector(".pv-knob");
      if (kn) knobs.push({ it: n, y: at(kn).y });
      items.push(n);
    };
    let stuck = false; // a container's conditions that can't go on to what stands in it
    const down = (from, list) => { const out = PPB.handDown(from, Array.isArray(list) ? list : []); if (!out) stuck = true; return out || []; };
    const walk = (list, p, fallback) => (Array.isArray(list) ? list : []).forEach((it, i) => {
      const q = p.concat(i), kind = kindOf(it);
      if (!isObj(it) || !kind || kind === "spacer") return;
      const ns = nodes(q);
      if (kind === "row") {
        if (it.background && ns.length) { const b = at(ns[0]); boxes.push(...down(it, [{ box: true, x: b.x, y: b.y, width: b.w, height: b.h, background: it.background }])); }
        return walk(down(it, it.row), q.concat("row"), ns.length ? at(ns[0]) : fallback);
      }
      if (kind === "canvas") { // what stands on it moves onto the new one, where it stands
        const c = ns.length ? at(ns[ns.length - 1]) : fallback;
        if (it.background && ns.length) { const b = at(ns[0]); boxes.push(...down(it, [{ box: true, x: b.x, y: b.y, width: b.w, height: b.h, background: it.background }])); }
        for (const x of down(it, it.canvas)) {
          if (!isObj(x)) continue;
          const n = Object.assign(copy(x), { x: c.x + (isNum(x.x) ? Math.round(x.x) : 0), y: c.y + (isNum(x.y) ? Math.round(x.y) : 0) });
          (kindOf(x) === "box" ? boxes : kindOf(x) === "line" ? lines : items).push(n);
        }
        return;
      }
      place(it, kind, ns, fallback);
    });
    pg.columns.forEach((c, ci) => {
      if (!isObj(c)) return;
      const cp = base.concat("columns", ci), ns = nodes(cp);
      const r = ns.length ? at(ns[0]) : { x: 0, y: 0, w: 0, h: 0 };
      cols.push(r);
      const own = c.background !== undefined && String(c.background).trim() !== "" ? String(c.background).trim() : null;
      const shows = c.visible_if !== undefined || c.enabled_if !== undefined; // a section has no conditions: its background is a box that has
      if (own && shows) boxes.push(...down(c, [{ box: true, x: r.x, y: r.y, width: Math.max(1, r.w), height: Math.max(1, r.h), background: own }]));
      const fill = shows ? null : own;
      fills.push(fill); // with two columns or more, the new column's own background (its section, to the middle of each gap)
      if (fill && pg.columns.length < 2) boxes.push({ box: true, x: r.x, y: r.y, width: Math.max(1, r.w), height: Math.max(1, r.h), background: fill });
      const hd = row.querySelector(`.pv-colheader[data-col="${ci}"]`);
      if (hd && c.header !== undefined && String(c.header) !== "") {
        const h = at(hd), t = { text: String(c.header), x: h.x, y: h.y, width: Math.max(1, h.w), height: Math.max(1, h.h) };
        if (c.header_font || L.header_font) t.font = c.header_font || L.header_font;
        if (c.header_color || L.header_color) t.color = c.header_color || L.header_color;
        texts.push(...down(c, [t]));
      }
      walk(down(c, c.items), cp.concat("items"), r);
    });
    const divided = new Set([...row.querySelectorAll(".pv-divider[data-col]")].map((d) => +d.dataset.col)); // a column's divider: the new column's own
    // as wide as the columns; as tall as they are plus the room left in the device's height, to move things into
    const W = Math.max(1, Math.round(R0.w / z)), H = Math.max(1, Math.round(R0.h / z) + Math.max(0, Math.floor(S.freeHeight || 0)));
    const canvas = { canvas: boxes.concat(lines, texts, items), width: W, height: H };
    if (cols.length > 1) { // the old columns as sections: each divider in the middle of the gap between two columns
      const cuts = [0];
      for (let i = 1; i < cols.length; i++) cuts.push(Math.round((cols[i - 1].x + cols[i - 1].w + cols[i].x) / 2));
      cuts.push(W);
      const sizes = cuts.slice(1).map((v, i) => v - cuts[i]);
      if (sizes.every((v) => v > 0)) canvas.sections = { columns: sizes.map((v, i) => Object.assign({ size: v }, divided.has(i) ? { divider: true } : {}, fills[i] ? { background: fills[i] } : {})) };
      else fills.forEach((f, i) => { if (f) boxes.unshift({ box: true, x: cols[i].x, y: cols[i].y, width: Math.max(1, cols[i].w), height: Math.max(1, cols[i].h), background: f }); }); // no sections: boxes, as before
    }
    return stuck ? { stuck } : { canvas, knobs };
  }

  /** A spacer ({"spacer": true}, no other keys): what it takes, as the preview draws it (Panels.add: a Filler). */
  function inspectSpacer(box, it) {
    const L = layout();
    const sel = ed.sel;
    const across = sel[sel.length - 2] === "row" || sel[sel.length - 2] === "footer"; // in a row (or the footer row): it grows sideways
    const r = document.createElement("div");
    r.className = "resolved";
    r.textContent = across ? "↔ Grows horizontally: in a row, it takes the row's spare width." : "↕ Grows vertically: in a column, it takes the column's spare height.";
    box.append(r);
    const node = [...document.querySelectorAll(".pv-body .pv-spaceritem")].find((n) => n.dataset.path === JSON.stringify(sel));
    const m = document.createElement("div");
    if (node) {
      const size = across ? node.offsetWidth : node.offsetHeight;
      const none = size < 0.5;
      m.className = "resolved" + (none ? " bad" : "");
      m.textContent = `Takes ${fmt(size)} units ${across ? "of width" : "of height"} now.` + (!none ? "" : across
        ? (sel[sel.length - 2] === "footer" ? " No spare width: the footer row is as wide as its items." : " No spare width: give the row a width.")
        : L && L.fill_height !== true ? " No spare height: turn on fill_height (layout), or make a column beside it taller." : " No spare height: the column's content fills it.");
    } else {
      m.className = "resolved";
      m.textContent = "Not on the page shown.";
    }
    box.append(m);
    // a spacer in a row that sits in a column: it can move into the column, to take spare height instead
    if (sel[sel.length - 2] === "row" && sel[sel.length - 4] === "items") {
      const only = getAt(L, sel.slice(0, -2)).row.every((c) => kindOf(c) === "spacer");
      const b = document.createElement("button");
      b.className = "small";
      b.textContent = "Move to column";
      b.title = "Take it out of the row into the column, where it takes the column's spare height";
      b.addEventListener("click", () => edit(() => spacerToColumn(sel)));
      box.append(field("vertical", b, only ? "This row holds only spacers: as a row it takes spare width, not the column's height" : ""));
      if (only) box.append(help("This row holds nothing but spacers, so it takes spare width, not the column's spare height. Move it to the column to push the items above and below it apart."));
    }
    box.append(help(across
      ? "Several spacers share the spare width equally. A row has spare width only with a width (or in a column with a width). In a row of equal cells, spacers aren't cells: they take what the cells leave."
      : "Several spacers share the spare height equally; the column's valign isn't used. A column has spare height with the layout's fill_height, or when a column beside it is taller."));
    otherKeys(box, it, ["spacer"], "item");
  }

  // ---------- export ----------

  function fileName() {
    if (S.fileName && !/\.parameters\.json$/i.test(S.fileName)) return S.fileName;
    // as the framework names a saved shell (SavePanel.fileName): the shell's name, else the plug-in name it matches
    const L = layout();
    const m = L && L.match && typeof L.match.name === "string" ? L.match.name.trim() : "";
    const n = (typeof S.file.name === "string" && S.file.name.trim()) || (m === "*" ? "All plug-ins" : m);
    const safe = n.replace(/[^A-Za-z0-9 ._()-]/g, "_").trim().replace(/^\.+/, "");
    return (safe || "shell") + ".json";
  }

  const KIND_WORDS = { ...ADD, page: "Page button", button: "Parameter button", meter: "Meter", envelope: "Envelope", view: "Custom view", box: "Box", line: "Line", row: "Row", canvas: "Canvas", spacer: "Spacer" };
  /** What a problem is about, as the user knows it: a control by its kind and label or parameter, else its place in the Outline. */
  function placeWords(path) {
    if (!path) return "Another layout in this file";
    const n = nodeOf(path), t = nodeType(n), i = pageIndexOf(n), pg = isNum(i) ? layout().pages[i] : null;
    const page = isNum(i) ? "page " + (isObj(pg) && pg.name ? `"${pg.name}"` : i + 1) : "", on = page && " on " + page;
    const en = CV.entryOf(n);
    if (en) return (en.kind === "band" ? `Band ${en.band + 1}` : en.row === null ? `Column ${en.col + 1}` : `Row ${en.row + 1} of column ${en.col + 1}`) + on;
    if (t === "item" || t === "placed") {
      const it = getAt(layout(), n), k = kindOf(it), prm = PPB.resolveLayout(layout(), params()).get(key(n));
      const name = !isObj(it) ? "" : typeof it.label === "string" && it.label.trim() ? it.label : prm ? prm.name : k in ADD || k === "button" ? String(it[k] ?? "") : "";
      return (KIND_WORDS[k] || "Control") + (name.trim() ? ` "${name.trim()}"` : "") + on;
    }
    if (t === "page") return page ? page[0].toUpperCase() + page.slice(1) : "Page";
    if (t === "column") return `Column ${n[n.length - 1] + 1}` + on;
    return ({ footer: "Footer", toolbar: "Toolbar", modes: "Modes", pages: "Pages", layout: "Layout" }[t] || "Plug-in") + (t === "footer" ? on : "");
  }
  const PLAIN = [ // the checks' messages about the file's keys, in words (the rest are near enough: plainWords)
    [/^(?:mode_colors: )?unknown parameter '(.*)': .*/, 'the plug-in has no parameter called "$1"'],
    [/^no parameter given$/, "no parameter is chosen"],
    [/^(knob|dropdown|options|toggle|value|number|slider|button) must be text$/, "no parameter is chosen"],
    [/^'(.*)' is continuous: a(n option list| dropdown) on it needs .*/, '"$1" has no steps of its own, so a$2 needs choices'],
    [/^no page chosen for this button.*/, "its page was deleted: choose previous, next or a page"],
    [/^a page button goes to page (\d+), but the layout has (.*)$/, "it goes to page $1, but the layout has only $2"],
    [/^match(\.name)? (is empty|must be .*)/, "no plug-in name is given"],
    [/^only (\d+)% of references match this sheet \(min_resolved (\d+)\).*/, "the plug-in has only $1% of the parameters used, and the layout needs $2%"],
    [/^no (columns|pages)$/, "it has no $1"],
    [/^"typing": "mapping"( \(the layout's\))? needs "values" on this (knob|rule).*/, "its typing is mapping$1, which needs values on the $2"],
    [/^'(.*)' has no named options: .*/, '"$1" has no named choices: add a dropdown with choices for it, or use a range'],
    [/^values needs min and max.*/, "its values need a min and a max, or points"],
    [/^values: min and max are the same$/, "its values have the same min and max"],
    [/^(values|range): a log curve needs (.*)/, "a log curve needs $2"],
    [/^mode_colors\.param must .*/, "no parameter is chosen for the modes"],
    [/^mode_colors: '(.*)' has no dropdown.*/, '"$1" has no named choices to use as modes: add a dropdown with choices for it'],
    [/^mode_colors\.map\.(.*?)(?:\.\w+)? is empty$/, 'the mode "$1" has no colour'],
    [/^mode_colors\.map is empty$/, "no mode has a colour"],
    [/^mode_colors\.apply is empty$/, "nothing is chosen to show the mode colours on"],
    [/^mode_colors\.apply: stripe needs .*/, "the mode colours show on the stripe, but the layout has no stripe"],
    [/^mode_colors\.apply: background_tint needs .*/, "the mode colours tint the background, but nothing has a background"],
    [/^mode_colors\.apply: toolbar needs .*/, "the mode colours show on the toolbar, which needs to be on the right"],
    [/^an item needs one of .*/, "it isn't a kind of control a shell has"],
    [/^an item has both (\w+) and (\w+)$/, "it is two kinds of control at once: $1 and $2"],
    [/^snap to choices needs .*/, "it snaps to choices, but has fewer than 2"],
  ];
  /** A check's message in words: from PLAIN, else itself without the file's punctuation (quoted names stay as they are). */
  function plainWords(text) {
    for (const [re, to] of PLAIN) if (re.test(text)) return text.replace(re, to);
    return text.replace(/^(?:toolbar|mode_colors|stripe|match|label)\.(?=\w)/, "").split(/("[^"]*"|'[^']*')/)
      .map((s, i) => (i % 2 ? s.replace(/^"([a-z_]+)"$/, (m, w) => w.replace(/_/g, " ")) : s.replace(/[[\]{}]/g, "").replace(/(\w)_(?=\w)/g, "$1 "))).join("");
  }
  /** Whether to go on with a layout that has errors (action: "Save" or "Download"): asked with the errors listed. */
  async function saveAnyway(action) {
    // a control with no parameter is listed once, as that (the checks say it twice)
    const list = [...new Set((ed.problems || []).filter((p) => p.level === "error" && !/^unknown parameter ''/.test(p.message)).map((p) => `${placeWords(p.path)}: ${plainWords(p.message)}`))];
    return !list.length || !!(await EC.ask([`The layout has ${list.length === 1 ? "an error" : list.length + " errors"}, so Bitwig's own page will show instead of the shell:`, list, `${action} it anyway?`],
      [[action + " Anyway", `${action} the shell with ${list.length === 1 ? "this error" : "these errors"}`, true]]));
  }

  async function download() {
    if (S.file && (await saveAnyway("Download"))) ed.download(exportText(), fileName());
  }

  function copy() {
    if (S.file) ed.copy(exportText(), "Layout JSON copied");
  }

  // ---------- Bitwig (Edit Shell) ----------

  /**
   * The plug-in's parameter sheet from Bitwig, and its chosen shell when one matches. Once per Edit Shell:
   * reloading the page keeps the work in progress instead of loading the shell again.
   */
  /**
   * The shell as last loaded from or saved to Bitwig, kept for this tab (it outlives a reload, as the work does): the
   * Designer window asks before it opens another item over changes made since (Editor Server's window.js).
   */
  const SAVED_KEY = "designer-shell-saved";
  function markSavedPanel() {
    try { sessionStorage.setItem(SAVED_KEY, exportText()); } catch (e) { /* no session storage: nothing to compare */ }
  }
  EC.unsaved = () => {
    if (EC.asking()) return true; // nothing opens over a question
    let saved = null;
    try { saved = sessionStorage.getItem(SAVED_KEY); } catch (e) { return false; }
    if (saved === null || !S.file) return false;
    try { return saved !== exportText(); } catch (e) { return false; }
  };

  function loadFromBitwig() {
    if (!EDIT_ID) return;
    const KEY = "plugin-panels-builder-edit";
    let done = null;
    try { done = sessionStorage.getItem(KEY); } catch (e) { /* no session storage: load each time */ }
    if (done === EDIT_ID) return;
    EC.api.get("edit?id=" + encodeURIComponent(EDIT_ID))
      .then(async ({ ok, json: j }) => {
        await EC.answered();
        if (!ok) { toast(j.error || "Bitwig didn't send the parameters"); return; }
        const p = j.sheet && j.sheet.plugin;
        const name = p ? `${p.name} ${p.format}` : "Bitwig";
        let err = loadText(JSON.stringify(j.sheet), name);
        if (err) { toast(err); return; }
        if (j.panel) {
          err = loadText(JSON.stringify(j.panel), j.panel_file || "");
          if (err) toast(err);
          else toast(`${p ? p.name : "The plug-in"}: its parameters and its shell ${j.panel_file || ""} are loaded`);
        } else {
          const L = layout();
          const m = L && isObj(L.match) && typeof L.match.name === "string" ? L.match.name.trim().toLowerCase() : "";
          if (p && m !== String(p.name).trim().toLowerCase()) {
            newLayout(false); // undoable: Undo brings back the layout that was open
            renderAll();
            toast(`New layout for ${p.name} (Undo brings back the layout that was open)`);
          } else {
            toast(`${p ? p.name : "The plug-in"}: its parameters are loaded`);
          }
        }
        markSavedPanel();
        try { sessionStorage.setItem(KEY, EDIT_ID); } catch (e) { /* loaded again on reload */ }
      })
      .catch(() => toast("Bitwig isn't answering: is it still running? Copy JSON and Download still work."));
  }

  /** Save: the shell goes to Bitwig, which checks it and saves it in a shell folder. */
  async function saveToBitwig() {
    if (!S.file || !(await saveAnyway("Save"))) return;
    EC.api.post("save", exportText())
      .then(({ ok, json: j }) => { if (ok) markSavedPanel(); toast(ok ? j.message : j.error || "Bitwig didn't save the shell"); })
      .catch(() => toast("Bitwig isn't answering: is it still running? Download the shell instead."));
  }

  // ---------- events ----------

  function openPaste() {
    $("paste-msg").textContent = "";
    $("paste-text").value = "";
    $("paste-dialog").showModal();
  }

  /** Stripe & modes: the layout's settings, scrolled to the stripe and mode colours. */


  $("paste-load").addEventListener("click", (e) => {
    const err = loadText($("paste-text").value, "");
    if (err) { e.preventDefault(); $("paste-msg").textContent = err; }
  });
  $("layout-pick").addEventListener("change", (e) => { S.li = parseInt(e.target.value, 10); ed.sel = []; S.page = 0; renderAll(); });
  F.onCommit($("chain")); // like every number field: taken on Enter or leaving it
  $("chain").addEventListener("input", (e) => { S.chain = e.target.value; renderPreview(); ed.save(); });
  $("chain").placeholder = String(PT.sizes.available);
  $("view-select").addEventListener("change", (e) => { S.view = e.target.value === "layout" ? null : e.target.value; renderPreview(); });
  $("try-param").addEventListener("change", (e) => { S.tryParam = e.target.value; renderTry(layout()); });
  $("mode-select").addEventListener("change", (e) => { S.modePreview = e.target.value || null; renderPreview(); });
  // with boxes on: a box's size in layout units on hover
  $("preview").addEventListener("mouseover", (e) => {
    if (!G.show.boxes) return;
    const t = e.target.closest(".pb, .pv-col, .pv-fix, .pv-knob, .pv-dropdown, .pv-options, .pv-button, .pv-envelope, .pv-meterbars, .pv-meterbar, .pv-text, .pv-slider, .pv-number, .pv-fader");
    if (!t) return;
    const r = t.getBoundingClientRect();
    const kind = t.classList.contains("pv-col") ? "column" : t.classList.contains("pv-row") ? "row" : t.classList.contains("pv-fix") ? "fixed line" :
      t.classList.contains("pb") ? (t.classList.contains("pb-h") ? "row box" : "column box") : "control";
    const k = G.zoom * G.view(); // screen px per unit: the UI scale times the view zoom
    t.title = `${kind}: ${fmt(r.width / k)} × ${fmt(r.height / k)} units`;
  });
  // a height zone's label selects the object its setting belongs to; a button in the bar previews its view
  $("preview").addEventListener("click", (e) => {
    const z = e.target.closest(".pv-zone-text[data-select]"), b = e.target.closest(".pv-barbtn[data-view]");
    if (!z && !b) return;
    e.stopPropagation();
    if (z) return ed.select(JSON.parse(z.dataset.select));
    S.view = b.dataset.view === "layout" ? null : b.dataset.view;
    renderPreview();
  }, true);

  ed.start();
  $("chain").value = S.chain;
  loadFromBitwig();
})();
