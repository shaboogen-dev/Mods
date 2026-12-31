/*
 * Themes: Theme Editor: the picture of Bitwig 6's window under the colour list, drawn by this mod in HTML and CSS
 * (no screenshots, nothing of Bitwig's). Scenes (picture/scene-*.js) build their markup with the helpers below; each
 * drawn element names the colour it is painted with:
 *
 *   data-k   its background         data-kb  its border          data-kt  its text
 *   data-kf  an SVG shape's fill    data-ks  an SVG shape's stroke
 *   data-kc  the CSS variable --c   data-kc2 the CSS variable --c2 (patterns, grid lines)
 *
 * and sits in an area (data-area, picture/areas.js). A click picks the colour under the pointer. A scene drawn at
 * Bitwig's own pixel layout (measured from screenshots of Bitwig 6.1.10 at 100%; the screenshots aren't part of the
 * mod). Where Bitwig derives a shade from a colour, data-tone mixes it towards white (+) or black (-); colours that
 * belong to the project, not the theme (track and clip colours), are fixed. A scene that isn't drawn lists its
 * areas' colours as chips instead, so every colour is reachable from the picture; a drawn scene with `chips` lists
 * the colours of its areas it doesn't draw under it. Keys Bitwig paints with values of its own (Patchbay keys such
 * as the EQ bands) have no stock value: a scene gives the colour Bitwig shows in `fallback`, used until a theme sets
 * the key. An element with data-goto="<scene>" opens that scene when clicked (a device in the device panel).
 *
 * Bitwig's Contrast settings are applied as Bitwig does (picture/contrast.js): Midtones and Black level to every shape's
 * colour, the project's own included, but not to text. data-ct paints an element with what Contrast makes of it:
 * "lane" (the timeline), "line" and "clipline" (a beat line on it, over a clip; data-w its weight), "outside" (outside the
 * loop). A lane is picked as the grey with the larger part in it.
 *
 * The bars, panels and frames follow Framework: Interface's keys (picture/shapes.js): a scene is drawn for the bar order and
 * the sides it is given, and an element with data-f="<frame style>" gets that style's corners, outline and pill. On the
 * Interface tab a click picks an Interface key instead of a colour: the one its part names (data-part).
 *
 *   ThemePicture.create(box, pick, shown) pick(name) when a colour is clicked (a key on the Interface tab), pick(null) on an empty part;
 *                                         shown(id) when another scene shows
 *     .update(resolve, selected, opts)    resolve(name) -> #RRGGBB(AA) or null; opts: {gradient, names (every colour name),
 *                                         contrast (the five settings; Bitwig's defaults without), rows (the Contrast tab:
 *                                         only the timeline can be clicked, pick("timeline")), mark ("timeline": outlined),
 *                                         iface (the theme's Interface keys), parts (the Interface tab), key (the one selected,
 *                                         "frame.<style>" for a frame style: what it changes is marked), labels (key -> its name)}
 *     .scale(s)                           draws a scene at s times its own size
 *     .scenes(), .show(id), .current      what can be shown: [{id, title, list}], and the scene shown
 *     .marked                             how many elements show the selected Interface key
 *   ThemePicture.draws(style)             whether a scene has a frame of that style
 */
(function (root) {
  "use strict";
  const A = root.ThemePictureAreas, CT = root.ThemePictureContrast, SH = root.ThemePictureShapes;
  const W = 1919, H = 1029;
  const KEY_ATTRS = ["data-kt", "data-k", "data-kf", "data-ks", "data-kc", "data-kc2", "data-kb"]; // picked in this order
  const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" })[c]);
  const px = (v) => (typeof v === "number" ? v + "px" : v);

  // ---------- helpers for the scenes ----------

  /** A rectangle at x, y (in its area), w × h, painted with colour `key`. o: b (border colour), bw, r (radius), html, cls, style, c, c2,
   *  tone (-1..1: the key's colour mixed towards black or white), fill (a fixed colour, for the project's own colours),
   *  goto (a scene a click opens), ct and w (painted by Contrast, with a line's weight).
   *  f (a frame style of Bitwig's: its corners and outline follow the theme), at (the corners that can be round there, such as
   *  "tl bl"), u (the scene's scale: 1.5 in a scene drawn at 150 %). */
  function box(x, y, w, h, key, o = {}) {
    const a = [`class="pc${o.cls ? " " + o.cls : ""}${o.f && o.b ? " pc-ol" : ""}${o.f && SH.styles[o.f][1] === "groove" ? " pc-groove" : ""}"`];
    let st = `left:${x}px;top:${y}px;width:${w}px;height:${h}px;`;
    if (o.r !== undefined) st += `border-radius:${px(o.r)};`;
    if (o.b) st += `border:${o.bw || 1}px solid transparent;box-sizing:border-box;`;
    if (o.fill) st += `background-color:${o.fill};`;
    if (o.style) st += o.style;
    a.push(`style="${st}"`);
    if (key) a.push(`data-k="${esc(key)}"`);
    if (o.tone) a.push(`data-tone="${o.tone}"`);
    if (o.b) a.push(`data-kb="${esc(o.b)}"`);
    if (o.c) a.push(`data-kc="${esc(o.c)}"`);
    if (o.c2) a.push(`data-kc2="${esc(o.c2)}"`);
    if (o.goto) a.push(`data-goto="${esc(o.goto)}"`);
    if (o.f) a.push(`data-f="${esc(o.f)}" data-size="${w} ${h} ${o.u || 1}"${o.at === undefined ? "" : ` data-at="${o.at}"`}`);
    if (o.ct) a.push(`data-ct="${o.ct}"${o.w ? ` data-w="${o.w}"` : ""}`);
    return `<div ${a.join(" ")}>${o.html || ""}</div>`;
  }

  /** A line of text at x, y (its top) in colour `key`. o: size, w, align, bold, italic, cls, tone, fill (a fixed colour), style. */
  function txt(x, y, text, key, o = {}) {
    let st = `left:${x}px;top:${y}px;font-size:${o.size || 12}px;`;
    if (o.w) st += `width:${o.w}px;text-align:${o.align || "left"};`;
    if (o.bold) st += "font-weight:600;-webkit-text-stroke:0;";
    if (o.italic) st += "font-style:italic;";
    if (o.fill) st += `color:${o.fill};`;
    if (o.style) st += o.style;
    return `<span class="pt${o.cls ? " " + o.cls : ""}" style="${st}"${key ? ` data-kt="${esc(key)}"` : ""}${o.tone ? ` data-tone="${o.tone}"` : ""}${o.goto ? ` data-goto="${esc(o.goto)}"` : ""}${o.off ? " data-off" : ""}>${esc(text)}</span>`;
  }

  /** An SVG at x, y, w × h; its shapes name their colours with data-kf / data-ks. */
  const svg = (x, y, w, h, inner) => `<svg class="pc" style="left:${x}px;top:${y}px;width:${w}px;height:${h}px;overflow:visible" viewBox="0 0 ${w} ${h}">${inner}</svg>`;

  /** An area of the picture: a positioned box that clicks pass through to what is drawn in it. */
  const area = (id, x, y, w, h, inner) => `<div class="pa" data-area="${id}" style="left:${x}px;top:${y}px;width:${w}px;height:${h}px">${inner}</div>`;

  /** Markup moved by dx, dy; cls: "pr-header", "pr-main" or "pr-footer" for what is in that row of the window. */
  const group = (cls, dx, dy, inner) => `<div class="pg ${cls}" style="left:${dx}px;top:${dy}px">${inner}</div>`;

  /** A frame whose rounded corners cut off what is in it, as Bitwig's panels do. inner: its contents, in the coordinates x and y are in. */
  const frame = (x, y, w, h, key, o, inner) => { const b = o.b ? o.bw || 1 : 0; return box(x, y, w, h, key, { ...o, cls: "pc-clip " + (o.cls || ""), html: group("", -x - b, -y - b, inner) }); };

  /** The part of the picture an Interface key changes, for the Interface tab: outlined while its key is selected, and a click selects it.
   *  shows: drawn only while selected, not clicked. */
  const part = (key, x, y, w, h, shows) => `<div class="pm${shows ? " pm-shows" : ""}" data-part="${key}" style="left:${x}px;top:${y}px;width:${w}px;height:${h}px"></div>`;

  /** Something drawn on its own (a menu, a device): markup of w × h at its own 0, 0, enlarged to fit the scene and centred. */
  function alone(w, h, inner, margin = 40) {
    const s = Math.min((W - 2 * margin) / w, (H - 2 * margin) / h);
    const x = Math.round((W - w * s) / 2), y = Math.round((H - h * s) / 2);
    return `<div style="position:absolute;left:${x}px;top:${y}px;width:${w}px;height:${h}px;transform:scale(${s.toFixed(4)});transform-origin:0 0">${inner}</div>`;
  }

  /** A colour as [red, green, blue, alpha] from #RRGGBB(AA), #RGB or rgb(...); null when it isn't one. */
  function parse(c) {
    let m = /^#([0-9a-f]{6})([0-9a-f]{2})?$/i.exec(c);
    if (m) return [0, 2, 4].map((i) => parseInt(m[1].slice(i, i + 2), 16)).concat(m[2] ? parseInt(m[2], 16) / 255 : 1);
    if ((m = /^#([0-9a-f]{3})$/i.exec(c))) return [...m[1]].map((d) => parseInt(d + d, 16)).concat(1);
    m = /^rgba?\(([^)]+)\)$/.exec(c);
    if (!m) return null;
    const v = m[1].split(",").map(Number);
    return v.length < 3 || v.some(isNaN) ? null : [v[0], v[1], v[2], v.length > 3 ? v[3] : 1];
  }
  const cssOf = (c) => `rgba(${c[0]},${c[1]},${c[2]},${Math.round(c[3] * 1000) / 1000})`;

  const scenes = {}; // id -> (helpers, look) => markup; look: the theme's Interface keys as picture/shapes.js reads them
  const fallback = {}; // key -> the colour Bitwig shows while a theme doesn't set it (keys with no stock value)
  const H_ = { box, txt, svg, area, alone, group, frame, part, esc };

  let stylesIn = null; // scene -> the frame styles it has
  function sceneOf(style) {
    if (!stylesIn) stylesIn = new Map(Object.keys(scenes).map((id) => [id, new Set([...scenes[id](H_, SH.read({})).matchAll(/data-f="([^"]+)"/g)].map((m) => m[1]))]));
    for (const [id, has] of stylesIn) if (has.has(style)) return id;
    return null;
  }

  // ---------- the picture ----------

  function create(box_, pick, shown) {
    box_.innerHTML = '<div class="pc-stage"><div class="pc-scene"></div></div><div class="pc-under"></div>';
    const stage = box_.querySelector(".pc-stage"), scene = stage.firstChild, under = box_.querySelector(".pc-under");
    let current = null, scale = 1, keyed = [], paints = [], lanes = [], laneKeys = "", last = { resolve: null, selected: null, opts: {} }, lastSelected = null, lastMark;
    let look = SH.read({}), laid = "", framed = [], lastKey = null, marked = 0;

    function fit() {
      if (!current || !scenes[current]) { scene.style.transform = ""; stage.style.width = stage.style.height = ""; return; }
      scene.style.transform = `scale(${scale})`;
      scene.style.setProperty("--z", scale); // the marks keep their width on screen
      stage.style.width = W * scale + "px";
      stage.style.height = H * scale + "px";
    }

    function others(names) {
      return (names || []).filter((n) => A.areaOf(n).id === "other").sort();
    }

    /** The scenes there are, with the colours this picture doesn't know as the last. */
    function list() {
      return A.scenes.concat(others(last.opts.names).length ? [{ id: "other", title: "Other colours", list: true }] : []);
    }

    /** Shows a scene: drawn, or the areas' colours as chips while it isn't drawn yet. */
    function show(id) {
      current = id;
      hovered = null;
      laid = SH.layoutKey(look);
      scene.classList.toggle("pc-drawn", !!scenes[id]);
      if (scenes[id]) {
        scene.innerHTML = scenes[id](H_, look);
      } else {
        const s = A.scenes.find((x) => x.id === id);
        const groups = id === "other" ? [{ id: "other", title: "Colours this picture doesn't know", keys: others(last.opts.names) }] : A.areas.filter((a) => a.scene === id);
        scene.innerHTML = `<div class="pc-list"><p class="muted">${esc(id === "other"
          ? "Colour names this Bitwig has that the picture doesn't place: Bitwig newer than the picture, or names a theme sets that Bitwig doesn't have."
          : s.title + " aren't drawn in the picture. Their colours:")}</p>${groups.map((a) => `<div class="pa-list" data-area="${a.id}"><h3>${esc(a.title)}</h3>${
          a.keys.map((k) => `<button class="pc-chip" data-pick="${esc(k)}"><span class="pc-sw" data-k="${esc(k)}"></span>${esc(k)}</button>`).join("")}</div>`).join("")}</div>`;
      }
      keyed = [...scene.querySelectorAll(KEY_ATTRS.map((a) => "[" + a + "]").join(","))];
      // a drawn scene's colours it has nothing to show for: chips under it
      const def = A.scenes.find((x) => x.id === id) || {};
      under.innerHTML = "";
      if (scenes[id] && def.chips) {
        const drawn = new Set(keyed.flatMap((n) => KEY_ATTRS.map((a) => n.getAttribute(a)).filter((k) => k !== null)));
        const rest = A.areas.filter((a) => a.scene === id).flatMap((a) => a.keys).filter((k) => !drawn.has(k));
        if (rest.length) under.innerHTML = `<span class="muted">Not shown in this picture:</span> ` + rest.map((k) => `<button class="pc-chip" data-pick="${esc(k)}"><span class="pc-sw" data-k="${esc(k)}"></span>${esc(k)}</button>`).join("");
        keyed = keyed.concat([...under.querySelectorAll("[data-k]")]);
      }
      collect();
      for (const n of keyed) if (!n.closest(".pc-chip") && n.namespaceURI === "http://www.w3.org/1999/xhtml") n.title = keyOf(n);
      for (const n of scene.querySelectorAll(".pm")) n.title = (last.opts.labels || {})[n.dataset.part] || n.dataset.part;
      paint();
      fit();
      if (shown) shown(id);
    }

    /** What paint() writes: one entry per colour of an element, with the value it had last. */
    function collect() {
      paints = [];
      for (const n of keyed) {
        const tone = parseFloat(n.getAttribute("data-tone")) || 0, plain = !!n.closest(".pc-chip"); // a chip shows the theme's own colour
        for (const a of KEY_ATTRS) if (n.hasAttribute(a)) paints.push({ n, a, k: n.getAttribute(a), tone: a === "data-k" || a === "data-kt" || a === "data-kf" ? tone : 0, plain: plain || a === "data-kt" });
      }
      // the project's own colours: fixed, but Contrast changes them too
      for (const n of scene.querySelectorAll(".pa .pc, .pa svg *")) {
        const s = n.namespaceURI === "http://www.w3.org/1999/xhtml";
        for (const a of s ? ["bg"] : ["fill", "stroke"]) {
          const fixed = parse(s ? n.style.backgroundColor : n.getAttribute(a) || "");
          if (fixed) paints.push({ n, a, fixed, tone: 0 });
        }
      }
      lanes = [...scene.querySelectorAll('[data-ct="lane"]')];
      laneKeys = "";
      for (const n of scene.querySelectorAll("[data-ct]")) paints.push({ n, a: "bg", ct: n.dataset.ct, w: Number(n.dataset.w), tone: 0 });
      framed = [...scene.querySelectorAll("[data-f]")].map((n) => {
        const [w, h, u] = n.dataset.size.split(" ").map(Number), row = n.closest(".pr-header, .pr-main, .pr-footer");
        return { n, style: n.dataset.f, w: w / u, h: h / u, u, at: n.dataset.at, outlined: n.classList.contains("pc-ol"), row: row ? /pr-(\w+)/.exec(row.className)[1] : null };
      });
    }

    /** The frames' corners and outlines, and what the selected Interface key changes. */
    function shape() {
      const key = last.opts.parts && last.opts.key || null, style = key && key.startsWith("frame.") ? key.slice(6) : null;
      for (const r of ["header", "main", "footer"]) scene.classList.toggle("pc-plain-" + r, look.plain.includes(r));
      scene.classList.toggle("pc-parts", !!last.opts.parts);
      marked = 0;
      const mark = (n, on) => { n.classList.toggle("pc-mark", !!on); if (on) marked++; };
      for (const f of framed) {
        const c = SH.corners(f.style, f.w, f.h, look, f.at), css = c.map((v) => Math.round(v * f.u * 100) / 100 + "px").join(" ");
        if (css !== f.last) f.n.style.borderRadius = f.last = css;
        mark(f.n, style ? f.style === style : key === "radius.scale" ? c.some((v) => v > 0) : key === "pill.max-height" || key === "pill.roundness" ? SH.pill(f.style, f.w, f.h, look) && c.some((v) => v > 0)
          : key && key === "outlines." + f.row ? f.outlined : false);
      }
      for (const n of scene.querySelectorAll(".pm")) { const on = n.dataset.part === key; n.classList.toggle("pc-sel", on); if (on) marked++; }
    }

    const keyOf = (n) => { for (const a of KEY_ATTRS) if (n.hasAttribute(a)) return n.getAttribute(a); return null; };

    let hovered = null;
    scene.addEventListener("pointerover", (e) => {
      if (hovered) hovered.classList.remove("pc-hover");
      if (last.opts.parts) { if ((hovered = e.target.closest(".pm"))) hovered.classList.add("pc-hover"); return; }
      hovered = e.target.closest(".pc-scene.pc-drawn [data-k], .pc-scene.pc-drawn [data-kt], .pc-scene.pc-drawn [data-kf], .pc-scene.pc-drawn [data-ks], .pc-scene.pc-drawn [data-kb], .pc-scene.pc-drawn [data-kc]");
      if (hovered) hovered.classList.add("pc-hover");
    });
    scene.addEventListener("pointerleave", () => { if (hovered) hovered.classList.remove("pc-hover"); hovered = null; });
    under.addEventListener("click", (e) => { const chip = e.target.closest("[data-pick]"); if (chip) pick(chip.dataset.pick); });
    scene.addEventListener("click", (e) => {
      const go = e.target.closest("[data-goto]");
      if (last.opts.parts) { const p = e.target.closest(".pm"); return pick(p ? p.dataset.part : null); }
      if (last.opts.rows) return e.target.closest('[data-ct="lane"]') ? pick("timeline") : undefined;
      if (go) return show(go.dataset.goto);
      const chip = e.target.closest("[data-pick]");
      if (chip) return pick(chip.dataset.pick);
      const n = e.target.closest(KEY_ATTRS.map((a) => "[" + a + "]").join(","));
      if (n) return pick(keyOf(n));
      // nothing picked here: deselect
      pick(null);
    });

    const write = {
      bg: (n, c) => { n.style.backgroundColor = c; }, fill: (n, c) => n.setAttribute("fill", c), stroke: (n, c) => n.setAttribute("stroke", c),
      "data-k": (n, c) => { n.style.backgroundColor = c; }, "data-kb": (n, c) => { n.style.borderColor = c; }, "data-kt": (n, c) => { n.style.color = c; },
      "data-kf": (n, c) => n.setAttribute("fill", c), "data-ks": (n, c) => n.setAttribute("stroke", c),
      "data-kc": (n, c) => n.style.setProperty("--c", c), "data-kc2": (n, c) => n.style.setProperty("--c2", c),
    };

    function paint() {
      const { resolve, selected, opts } = last;
      if (!resolve) return;
      const set = opts.contrast || CT.defaults;
      scene.classList.toggle("pc-flat", opts.gradient === false);
      scene.classList.toggle("pc-rows", !!opts.rows);
      scene.classList.toggle("pc-mark-timeline", opts.mark === "timeline");
      const cache = new Map(), made = new Map();
      const col = (k) => { if (!cache.has(k)) cache.set(k, parse(resolve(k) || "") || parse(fallback[k] || "")); return cache.get(k); };
      const once = (key, f) => { if (!made.has(key)) made.set(key, f()); return made.get(key); };
      const none = [0, 0, 0, 0], shaped = (c) => CT.shape(c, set);
      const lane = once("lane", () => CT.timeline(col("Grey 2") || none, col("Grey 3") || none, col("Grey 4") || none, set));
      const contrast = { lane: () => lane, outside: () => CT.outside(lane), line: (w) => CT.line(w, set), clipline: (w) => CT.clipLine(w, set) };
      for (const p of paints) {
        const c = p.ct ? once(p.ct + p.w, () => shaped(contrast[p.ct](p.w)))
          : p.fixed ? shaped(p.fixed)
          : once(p.k + "|" + p.tone + "|" + p.plain, () => {
            let v = col(p.k);
            if (!v) return null;
            // Bitwig's derived shades: the colour mixed towards white (tone > 0) or black (tone < 0)
            if (p.tone) v = v.map((x, i) => (i === 3 ? x : Math.round(x + ((p.tone > 0 ? 255 : 0) - x) * Math.abs(p.tone))));
            return p.plain ? v : shaped(v);
          });
        if (c === p.c && p.last) continue;
        const text = c ? c.css || (c.css = cssOf(c)) : "transparent";
        p.c = c;
        if (text !== p.last) write[p.a](p.n, p.last = text);
      }
      shape();
      // the timeline is picked as the grey with the larger part in it, and marked for each grey in it
      const names = CT.timelineNames(set);
      if (lanes.length && laneKeys !== names.join()) {
        laneKeys = names.join();
        for (const n of lanes) n.title = (n.dataset.k = names[0]) + (names[1] ? " and " + names[1] : "") + " (Timeline Background)";
      }
      let shows = false;
      for (const n of keyed) {
        const on = selected !== null && KEY_ATTRS.some((a) => n.getAttribute(a) === selected);
        if (n.classList.contains("pc-sw")) n.parentNode.classList.toggle("pc-on", on);
        else n.classList.toggle("pc-sel", on);
        shows = shows || on;
      }
      for (const n of lanes) { const on = names.includes(selected); n.classList.toggle("pc-sel", on); shows = shows || on; }
      // a colour drawn nowhere here: its area is marked instead
      for (const ar of scene.querySelectorAll("[data-area]")) ar.classList.toggle("pc-sel-area", !shows && !!selected && A.areaOf(selected).id === ar.dataset.area);
    }

    function update(resolve, selected, opts = {}) {
      last = { resolve, selected, opts };
      look = SH.read(opts.iface);
      const key = opts.parts && opts.key || null, asksKey = !!key && key !== lastKey;
      lastKey = key;
      // selecting a colour in the list shows the scene it is in, unless this scene draws it too
      const want = selected ? A.areaOf(selected).scene : null;
      const here = () => keyed.concat(lanes).some((n) => KEY_ATTRS.some((a) => n.getAttribute(a) === selected));
      const asked = !!opts.mark && opts.mark !== lastMark; // a Contrast row that only the timeline shows
      lastMark = opts.mark;
      // an Interface key shows the scene it can be seen in: the window, or the first with a frame of that style
      const style = key && key.startsWith("frame.") ? key.slice(6) : null, other = key && (style ? sceneOf(style) : "arrange");
      const seen = () => (style ? framed.some((f) => f.style === style) : /^(radius|pill|text)/.test(key) && framed.length);
      if (!current) show(other || want || "arrange");
      else if (asksKey && other && other !== current && !seen()) show(other);
      else if (asked && current !== "arrange") show("arrange");
      else if (selected !== lastSelected && want && !A.shows(current, want) && !here()) show(want);
      else if (scenes[current] && laid !== SH.layoutKey(look)) show(current); // the bars or panels stand elsewhere now
      else paint();
      lastSelected = selected;
    }

    return { update, show, scenes: list, scale(s) { if (s !== scale) { scale = s; fit(); } }, get current() { return current; }, get marked() { return marked; } };
  }

  root.ThemePicture = { create, draws: (style) => sceneOf(style) !== null, scenes, fallback, helpers: H_, W, H };
})(window);
