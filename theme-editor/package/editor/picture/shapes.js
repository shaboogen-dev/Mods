/*
 * Designer: Themes: what Framework: Interface's keys (interface.properties) do to the picture: where the bars and panels
 * go, how round each frame is, and which outlines are drawn. The same rules as Framework: Interface's,
 * at Bitwig's 100% scale (one interface unit is one pixel); test/shapes.js checks them against that framework's own code.
 *
 *   read(values)                  the keys as Interface reads them: {order, sides, scale, pillMax, pillRound, plain, frames}
 *   layoutKey(look)               changes when the parts have to be laid out again
 *   rows(look), panels(look)      where each bar and panel stands, beside where Bitwig has it
 *   corners(style, w, h, look, at)   the four radii of a frame, [top left, top right, bottom right, bottom left]
 *   pill(style, w, h, look)       whether Pill buttons rounds it
 */
(function (root) {
  "use strict";

  // Bitwig's frame styles the picture draws: the corner radius, and what the outline is (line: over the fill; groove: around
  // it, with the fill inside; none). The styles a theme can name that aren't here aren't in the picture.
  const styles = {
    "Dialog (focused)": [16, "line"], "Main panel": [4, "line"], "Main panel (focused)": [4, "line"],
    "Rounded (Large)": [8, "none"], "Panel Sink": [2.5, "none"], "Display Frame": [2.5, "none"], "Text entry": [2.5, "groove"],
    "Button": [2.5, "groove"], "Pressed Button": [2.5, "groove"], "Rounder Button": [2.5, "groove"], "Pressed Rounder Button": [2.5, "groove"],
    "Rounded": [2.5, "none"], "Rounded (dark stroke)": [2.5, "line"], "Scrollbar handle": [2.5, "none"], "Inspector Section": [0, "none"],
  };
  const ROWS = ["header", "main", "footer"];
  const CORNERS = ["top-left", "top-right", "bottom-left", "bottom-right"];
  const SIDES = { "sides.track-headers": "left", "sides.track-controls": "right", "sides.track-colour-bar": "left", "sides.inspector": "left", "sides.browser": "right" };

  const has = (v) => v !== undefined && String(v).trim() !== "";
  /** A number in its range; anything else is left out, as Interface does. */
  function number(v, fallback, min, max) {
    const n = has(v) ? Number(v) : NaN;
    return n >= min && n <= max ? n : fallback;
  }

  function read(values) {
    const v = values || {}, order = [], sides = {}, plain = [], frames = {};
    for (const w of has(v.bars) ? String(v.bars).split(",") : []) { const r = w.trim().toLowerCase(); if (ROWS.includes(r) && !order.includes(r)) order.push(r); }
    for (const r of ROWS) if (!order.includes(r)) order.push(r);
    for (const k of Object.keys(SIDES)) { const s = has(v[k]) ? String(v[k]).trim().toLowerCase() : ""; sides[k.slice(6)] = s === "left" || s === "right" ? s : SIDES[k]; }
    for (const r of ROWS) if (has(v["outlines." + r]) && String(v["outlines." + r]).trim().toLowerCase() === "false") plain.push(r);
    for (const [k, x] of Object.entries(v)) {
      const m = /^frame\.(.+)\.(radius|corners)$/.exec(k);
      if (!m || /^(Menu|Selected menu item|Unselected menu item)$/.test(m[1])) continue; // menus keep Bitwig's shape
      const f = frames[m[1]] = frames[m[1]] || {};
      if (m[2] === "radius") { const r = number(x, NaN, 0, 1000); if (!isNaN(r)) f.radius = r; }
      else if (has(x)) f.corners = String(x).split(",").map((c) => c.trim().toLowerCase()).filter((c) => CORNERS.includes(c));
    }
    return { order, sides, scale: number(v["radius.scale"], 1, 0, 100), pillMax: number(v["pill.max-height"], 0, 0, 1000), pillRound: number(v["pill.roundness"], 0.8, 0, 1),
      plain, frames };
  }
  const layoutKey = (look) => JSON.stringify([look.order, look.sides]);

  // ---------- where things stand, in the window's pixels ----------

  const TOP = 31, BOTTOM = 1032, GAP = 2, HEIGHT = { header: 46, main: 918, footer: 33 }, FROM = { header: 31, main: 79, footer: 999 };
  const WIDTH = { inspector: 161, main: 1533, browser: 221 }, FROM_X = { inspector: 0, main: 163, browser: 1698 };

  /** The rows under the title bar, top to bottom: {row: {y, dy}} and the gaps; a gap only where the panels meet a bar. */
  function rows(look) {
    const out = { gaps: [] };
    let y = TOP, before = null;
    for (const r of look.order) {
      if (before && (before === "main" || r === "main")) { out.gaps.push(y); y += GAP; }
      out[r] = { y, dy: y - FROM[r] };
      y += HEIGHT[r];
      before = r;
    }
    out.end = y; // two bars next to each other leave the panels one gap more, which the picture leaves empty
    out.bottom = BOTTOM;
    return out;
  }

  /** The Inspector, the main area and the Browser panel, left to right. On the same side, the Inspector is the outer one. */
  function panels(look) {
    const { inspector: i, browser: b } = look.sides;
    const list = i === "left" ? (b === "left" ? ["inspector", "browser", "main"] : ["inspector", "main", "browser"])
      : b === "left" ? ["browser", "main", "inspector"] : ["main", "browser", "inspector"];
    const out = { list };
    let x = 0;
    for (const p of list) { out[p] = { x, dx: x - FROM_X[p] }; x += WIDTH[p] + GAP; }
    return out;
  }

  // ---------- shapes ----------

  /** Corner roundness on one radius: above 1, small corners take half the increase and large ones all of it, up to 30 % of the frame. */
  function scaled(r, roundness, w, h) {
    if (roundness <= 1) return r * roundness;
    const share = Math.min(1, Math.max(0.5, r / 8));
    return Math.max(r, Math.min(r * (1 + (roundness - 1) * share), Math.min(w, h) * 0.3));
  }
  const isPill = (h, look) => look.pillMax > 0 && h <= look.pillMax + 0.5;
  /** Bitwig's radius for a frame of w × h, with Corner roundness and Pill buttons. A square frame stays square. */
  function radius(r, w, h, look) {
    if (r <= 0) return r;
    let v = scaled(r, look.scale, w, h);
    if (isPill(h, look)) v = Math.max(v, Math.min(w, h) / 2 * look.pillRound);
    return Math.min(v, Math.min(w, h) / 2);
  }

  /** The radius a style has and which of its corners are round, with the theme's frame.<style> keys. */
  function styleOf(style, look) {
    const own = styles[style], f = look.frames[style] || {};
    const r = f.radius !== undefined ? f.radius : own[0];
    const round = f.corners || (own[0] > 0 || f.radius > 0 ? CORNERS : []); // a square style given a radius gets all four
    return { r, round };
  }
  /** at: the corners that can be round where the frame stands ("tl bl" for a row of buttons' first); without it, all four. */
  function corners(style, w, h, look, at) {
    const { r, round } = styleOf(style, look), v = radius(r, w, h, look), here = at === undefined || at === null ? "tl tr bl br" : at;
    return [["top-left", "tl"], ["top-right", "tr"], ["bottom-right", "br"], ["bottom-left", "bl"]].map(([name, short]) => (round.includes(name) && here.includes(short) ? v : 0));
  }
  const pill = (style, w, h, look) => isPill(h, look) && styleOf(style, look).r > 0 && styleOf(style, look).round.length > 0;

  root.ThemePictureShapes = { styles, read, layoutKey, rows, panels, corners, pill, radius };
  if (typeof module !== "undefined") module.exports = root.ThemePictureShapes;
})(typeof window !== "undefined" ? window : globalThis);
