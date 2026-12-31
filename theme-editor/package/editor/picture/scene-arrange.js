/*
 * Themes: Theme Editor: the picture's Arrange scene: Bitwig 6's window with the Inspector, track headers, clip launcher,
 * arranger, Browser panel and the device panel, drawn by this mod at Bitwig's own pixel layout (1919 × 1029, 100%
 * scale, measured from screenshots of Bitwig 6.1.10; the screenshots aren't part of the mod). The "Menu" scene is a
 * clip's right-click menu on its own, enlarged. The collapsed EQ+ and Dynamics after the drum chain open their own
 * scenes (scene-devices.js).
 *
 * Drawn: panels, rows, buttons, fields, clips, meters, knobs, displays and text. Not drawn: icons (Bitwig's icons
 * aren't edited here), the playhead moving and meters playing. Track, clip and scene colours belong to the project,
 * not the theme, so they're fixed. The timeline behind the clips and the beat lines follow Bitwig's Contrast settings
 * (picture/contrast.js), so they are drawn with `ct`, not a colour name. Coordinates below are Bitwig's window pixels, top left = 0, 0,
 * where Bitwig has each part; `look` (the theme's Interface keys, picture/shapes.js) moves the bars, the panels and the
 * Arranger's blocks from there, and a frame names its style (`f`), whose corners and outline the picture then draws.
 */
(function (root) {
  "use strict";

  // the project's own colours (not theme keys)
  const C = { drums: "#ff5705", bass: "#c69f6f", vox: "#0099d8", pad: "#8e737c", arp: "#ff833d", granu: "#e4b74d", fx: "#7f7f7d",
    scene1: "#009d45", scene2: "#ff833c", chain: "#bc76f0" };
  const dim = (hex, f) => "#" + [1, 3, 5].map((i) => Math.round(parseInt(hex.slice(i, i + 2), 16) * f).toString(16).padStart(2, "0")).join("");

  function draw(H, look, only) {
    const { box, txt, svg, area, group, frame, part } = H, SH = root.ThemePictureShapes;
    let out = [];
    /** What build draws, as markup of its own. */
    const drawn = (build) => { const before = out; out = []; build(); const made = out.join(""); out = before; return made; };

    /** An area whose contents use window coordinates. */
    function region(id, x0, y0, x1, y1) {
      const items = [];
      const r = {
        box: (x, y, w, h, k, o) => (items.push(box(x - x0, y - y0, w, h, k, o)), r),
        txt: (x, y, t, k, o) => (items.push(txt(x - x0, y - y0, t, k, o)), r),
        svg: (x, y, w, h, inner) => (items.push(svg(x - x0, y - y0, w, h, inner)), r),
        frame: (x, y, w, h, k, o, build) => { const f = region(null, x0, y0, x1, y1); build(f); items.push(frame(x - x0, y - y0, w, h, k, o, f.inner())); return r; },
        part: (key, x, y, w, h, shows) => (items.push(part(key, x - x0, y - y0, w, h, shows)), r),
        inner: () => items.join(""),
        raw: (s) => (items.push(s), r),
        done: () => out.push(area(id, x0, y0, x1 - x0, y1 - y0, items.join(""))),
      };
      return r;
    }

    // a raised button: Bitwig derives its face from Button background
    const button = (R, x, y, w, h, label, o = {}) => {
      R.box(x, y, w, h, o.key || "Button background", { b: "Button stroke", f: o.f || "Button", at: o.at, tone: o.tone === undefined ? 0.17 : o.tone, cls: o.flat ? "" : "pc-grad", fill: o.fill });
      if (label) R.txt(x, y + Math.round((h - 11) / 2), label, o.text || "Light Text", { w, align: "center", size: o.size || 11, bold: o.bold !== false, tone: o.textTone });
    };
    // buttons in a row, sharing the line between them: only the row's ends are round. xs: their left edges and the row's right edge
    const strip = (R, xs, y, h, own = {}) => xs.slice(0, -1).forEach((x, i) =>
      button(R, x, y, xs[i + 1] - x + (i < xs.length - 2 ? 1 : 0), h, "", { f: "Rounder Button", ...own[i], at: i === 0 ? "tl bl" : i === xs.length - 2 ? "tr br" : "" }));
    // a knob: body, value arc and pointer, in the Knob keys
    const knob = (R, cx, cy, rad, v, o = {}) => {
      const a0 = -225 * Math.PI / 180, a1 = 45 * Math.PI / 180, av = a0 + (a1 - a0) * v;
      const pt = (a, rr) => `${(rad + 4 + Math.cos(a) * rr).toFixed(1)},${(rad + 4 + Math.sin(a) * rr).toFixed(1)}`;
      const arc = (from, to, rr) => `M${pt(from, rr)} A${rr},${rr} 0 ${to - from > Math.PI ? 1 : 0} 1 ${pt(to, rr)}`;
      const s = rad + 4;
      R.svg(cx - s, cy - s, s * 2, s * 2,
        `<path d="${arc(a0, a1, rad + 2)}" fill="none" stroke-width="2.5" data-ks="Knob Value Background"/>` +
        (o.arc ? `<path d="${arc(o.bi ? (a0 + a1) / 2 : a0, av, rad + 2)}" fill="none" stroke-width="2.5" data-ks="Knob Value Color"/>` : "") +
        `<circle cx="${s}" cy="${s}" r="${rad - 1}" data-kf="${o.light ? "Knob Body Lightest" : "Knob Body"}" stroke-width="1.5" data-ks="Knob Stroke"/>` +
        `<circle cx="${s}" cy="${s}" r="${rad - 1.5}" fill="none" stroke-width="1" data-ks="${o.light ? "Knob Emboss Highlight" : "Knob Body Lighter"}" opacity="0.45"/>` +
        `<path d="M${pt(av, rad * 0.3)} L${pt(av, rad - 2)}" stroke-width="2.5" stroke-linecap="round" data-ks="${o.light ? "Knob Line Dark" : "Knob Line"}"/>`);
    };
    // the dot-and-arrow a modulation source shows (a plain shape, not Bitwig's icon)
    const modSource = (R, x, y, key) => R.svg(x, y, 16, 9, `<circle cx="4" cy="4.5" r="3.5" data-kf="${key}"/><path d="M7 4.5 H14 M11 1.5 L14 4.5 L11 7.5" fill="none" stroke-width="1.4" data-ks="${key}"/>`);

    // the Menu scene: the menu alone, enlarged and centred (its markup keeps the window coordinates it was measured at)
    if (only === "dialog") return drawDialog(H, button);
    if (only === "menu") {
      drawMenu();
      return H.alone(291, 706, `<div style="position:absolute;left:-1019px;top:-166px">${out.join("")}</div>`);
    }

    // ---------- the window: title bar and transport ----------
    const T = region("title", 0, 3, 1919, 31);
    T.box(0, 3, 1919, 28, "Grey 5");
    T.txt(27, 11, "New 2 *", "Light Text", { size: 12, bold: true });
    T.box(10, 24, 91, 2, "Grey 6", { tone: 0.1 });
    T.done();

    const header = drawn(() => {
    const P = region("transport", 0, 31, 1919, 77);
    P.part("bars", 0, 31, 1919, 46);
    P.box(0, 31, 1919, 46, "Grey 5");
    button(P, 9, 33, 41, 37, "FILE", { f: "Rounder Button" });
    strip(P, [58, 98, 138, 178, 218, 259], 33, 37);
    P.txt(58, 47, "PLAY", "Light Text", { w: 41, align: "center", size: 11, bold: true });
    button(P, 267, 33, 41, 37, "", { f: "Rounder Button" });
    button(P, 316, 33, 41, 37, "", { f: "Rounder Button" });
    // the display
    P.box(730, 31, 457, 41, "Display Background", { f: "Rounded (Large)" });
    for (const x of [777, 863, 966, 1001, 1061, 1140]) P.box(x, 33, 2, 37, "Window background");
    P.box(752, 37, 22, 7, "Meter Hitech Background"); P.box(752, 37, 6, 7, "Meter Hitech");
    P.box(752, 58, 22, 7, "Meter Hitech Background");
    P.txt(789, 36, "110.00", "Accent (hitech)", { size: 16 });
    P.txt(817, 55, "4/4", "Accent (hitech)", { size: 16 });
    P.txt(883, 36, "1.1.1.00", "Accent (hitech)", { size: 16, style: "letter-spacing:1px" });
    P.txt(883, 55, "0:00.000", "Accent (hitech)", { size: 16, style: "letter-spacing:1px" });
    P.txt(1074, 37, "C", "Accent (hitech)", { size: 15 });
    P.txt(1087, 41, "Major", "Accent (hitech)", { size: 11 });
    for (let i = 0; i < 7; i++) P.box(1078 + i * 7.5, 61, 4, 4, "Accent (hitech)", { r: 2 });
    P.box(1149, 36, 7, 30, "Grey 3"); P.box(1157, 36, 7, 30, "Grey 3");
    button(P, 1199, 33, 41, 37, "ADD", { f: "Rounder Button" });
    strip(P, [1248, 1288, 1328, 1368, 1408, 1449], 33, 37, { 2: { key: "Pressed button background", tone: 0.12 } });
    P.txt(1248, 47, "EDIT", "Light Text", { w: 41, align: "center", size: 11, bold: true });
    button(P, 1457, 33, 45, 37, "DEVICE", { f: "Rounder Button" });
    for (const [x, w] of [[9, 41], [58, 201], [267, 41], [316, 41], [1199, 41], [1248, 201], [1457, 45]]) P.part("outlines.header", x, 33, w, 37);
    P.part("radius.scale", 730, 31, 457, 41);
    P.done();
    });

    // ---------- Inspector (the selected device) ----------
    const inspector = drawn(() => {
    const In = region("inspector", 0, 79, 161, 997);
    In.box(0, 79, 161, 918, "Grey 2");
    In.frame(0, 79, 161, 727, "Grey 3", { b: "Grey 5", bw: 2, f: "Main panel" }, (I) => {
    I.box(0, 79, 161, 22, "Grey 5");
    I.txt(0, 85, "DEVICE", "Medium Light Text", { w: 161, align: "center", size: 11, bold: true });
    for (const y of [219, 294, 433, 512]) I.box(2, y, 157, 2, "Grey 5");
    I.txt(47, 111, "Sampler", "Medium Light Text", { size: 12 });
    I.txt(47, 126, "(Synth)", "Medium Light Text", { size: 12 });
    button(I, 5, 148, 151, 19, "Show Help", { size: 12, tone: 0.14 });
    I.box(5, 171, 151, 21, "Display Background", { f: "Text entry" });
    I.txt(8, 176, "User-defined name", "Subtle Light Text", { size: 12, italic: true });
    I.box(18, 199, 14, 14, "Accent (default)", { r: 7 });
    I.txt(41, 200, "Enable", "Light Text", { size: 12 });
    I.box(88, 199, 14, 14, "Accent (default)", { r: 7 });
    I.txt(111, 200, "Active", "Light Text", { size: 12 });
    const field = (y, text) => { I.box(113, y, 44, 18, "Display Background", { f: "Display Frame" }); I.txt(113, y + 3, text, "Accent (default)", { w: 44, align: "center", size: 12 }); };
    I.txt(8, 229, "Voices", "Medium Light Text", { size: 12 }); field(226, "12");
    I.txt(8, 253, "Voice Stacking", "Medium Light Text", { size: 12 }); field(250, "Off");
    I.txt(8, 276, "Playing voices", "Medium Light Text", { size: 12 }); I.txt(117, 276, "0 / 12", "Medium Light Text", { size: 12 });
    const seg = (y, labels, on) => labels.forEach((t, i) => {
      I.box(6 + i * 50, y, 50, 18, on === i ? "Accent (default)" : "Button background", { b: "Button stroke", tone: on === i ? -0.72 : 0.02, f: on === i ? "Pressed Button" : "Button", at: i === 0 ? "tl bl" : i === 2 ? "tr br" : "" });
      I.txt(6 + i * 50, y + 3, t, "Subtle Light Text", { w: 50, align: "center", size: 12, tone: -0.1 });
    });
    I.txt(8, 302, "Retrigger", "Subtle Light Text", { size: 12, tone: -0.15 }); seg(320, ["Never", "Note on", "Always"], 1);
    I.txt(8, 345, "Note Priority", "Subtle Light Text", { size: 12, tone: -0.15 }); seg(363, ["Last", "High", "Low"], 1);
    I.box(7, 388, 16, 16, "Checkbox background", { r: 8, tone: 0.1 });
    I.txt(28, 390, "Steal same key", "Light Text", { size: 12 });
    I.txt(8, 414, "Steal fade time", "Medium Light Text", { size: 12 }); field(410, "10");
    I.txt(10, 444, "Note Glide", "Light Text", { size: 12 });
    I.box(84, 440, 73, 19, "Display Background", { f: "Display Frame" }); I.txt(84, 443, "0.00 ms", "Accent (default)", { w: 68, align: "right", size: 12 });
    I.box(7, 466, 16, 16, "Accent (default)", { r: 8 });
    I.txt(29, 468, "Keep Samples in RAM", "Light Text", { size: 12 });
    I.box(7, 490, 16, 16, "Checkbox background", { r: 8 });
    I.txt(29, 492, "Live \"Select\" Updating", "Subtle Light Text", { size: 12, tone: -0.1 });
    I.box(10, 520, 9, 9, "Accent (default)", { r: 5 });
    I.box(115, 520, 9, 9, "Light Text", { r: 5, tone: -0.2 });
    I.txt(8, 540, "Voice Stack Spread ±", "Subtle Light Text", { size: 11, tone: -0.15 });
    [["Amplitude EG", 565], ["Pressure", 590], ["Release Velocity", 615], ["Timbre", 640], ["Velocity", 665], ["Vibrato", 690, true]].forEach(([t, y, mono]) => {
      I.txt(8, y, t, "Medium Light Text", { size: 11, bold: true });
      modSource(I, 135, y + 1, mono ? "Modulation Mapping Color" : "Modulation Mapping Color (polyphonic)");
    });
    I.txt(26, 710, "Pitch", "Subtle Light Text", { size: 11, bold: true, tone: -0.1 });
    I.txt(100, 709, "0.500", "Accent (default)", { w: 51, align: "right", size: 12 });
    [732, 757, 782].forEach((y, i) => { I.txt(8, y, "Zone/Slice Source " + (i + 1), "Medium Light Text", { size: 11, bold: true }); modSource(I, 135, y + 1, "Modulation Mapping Color (polyphonic)"); });
    });
    In.part("sides.inspector", 0, 79, 161, 918);
    In.done();
    });

    // ---------- arranger panel: the rows ----------
    const rows = [
      { name: "Drums", c: C.drums, y: 114, sel: true, arm: true, clips: [1, 2, 3], lane: "drums" },
      { name: "Bass", c: C.bass, y: 158, clips: [1, 2], lane: "bass", auto: true },
      { autoName: "Saw Level", autoSub: "Init » Union", c: C.bass, y: 202, h: 38 },
      { autoName: "Volume", autoSub: "Mixer", c: C.bass, y: 241, h: 38, vol: true },
      { name: "Vox", c: C.vox, y: 280, lane: "vox" },
      { name: "Pad", c: C.pad, y: 324, off: true, clips: [2], lane: "pad" },
      { name: "Lead", c: C.arp, y: 368 },
      { name: "Texture", c: C.granu, y: 412 },
      { name: "FX 1", c: C.fx, y: 628, fx: true },
      { name: "Master", c: C.fx, y: 672, fx: true },
    ];
    for (const r of rows) r.h = r.h || 43;

    // the Arranger's blocks stand where Bitwig has them, or with the track headers on the right
    const { sides } = look, at = {};
    let blockX = 165;
    for (const [b, from, w] of sides["track-headers"] === "right"
      ? [["timeline", 848, 821], ["column", 822, 26], ["launcher", 366, 456], ["tools", 1669, 25], ["headers", 165, 201]]
      : [["headers", 165, 201], ["launcher", 366, 456], ["column", 822, 26], ["timeline", 848, 821], ["tools", 1669, 25]]) { at[b] = blockX - from; blockX += w; }

    const headers = drawn(() => {
    const F = region("headers", 165, 81, 366, 746);
    // the colour bar before or after the header, and the meter and buttons after or before the name
    const barRight = sides["track-colour-bar"] === "right", barX = barRight ? 351 : 166, hx = barRight ? -16 : 0, mirror = sides["track-controls"] === "left";
    const on = (x, w) => hx + (mirror ? 548 - x - w : x);
    F.box(165, 81, 201, 665, "Grey 1");
    F.part("sides.track-headers", 165, 81, 201, 665);
    F.box(166, 81, 15, 32, "Accent (hitech)");
    F.box(182, 81, 184, 32, "Grey 5");
    for (const r of rows) {
      F.box(barX, r.y, 15, r.h, null, { fill: r.c });
      if (r.autoName) {
        F.box(barX + (barRight ? 0 : 8), r.y - (r.y === 202 ? 1 : 0), 7, r.h + 1, null, { fill: dim(r.c, 0.8) });
        F.part("sides.track-colour-bar", barX, r.y, 15, r.h);
        F.box(182 + hx, r.y, 184, r.h, "Grey 4");
        F.txt(188 + hx, r.y + 6, r.autoName, "Medium Light Text", { size: 12 });
        F.txt(188 + hx, r.y + 21, r.autoSub, "Subtle Light Text", { size: 12 });
        if (r.vol) { F.box(347 + hx, r.y + 3, 14, 32, "Grey 2", { f: "Rounded (dark stroke)" }); F.box(348 + hx, r.y + 15, 12, 19, "Accent (default)", { tone: -0.55 }); F.box(348 + hx, r.y + 15, 12, 1, "Accent (default)"); F.box(351 + hx, r.y + 6, 6, 6, "Accent (hitech)", { r: 3 }); }
        continue;
      }
      if (r.auto) F.box(barX, r.y + r.h, 15, 1, null, { fill: r.c });
      F.box(182 + hx, r.y, 184, r.h, r.sel ? "Grey 6" : "Grey 5", { b: r.sel ? "Light Separator Line" : null, tone: 0 });
      if (r.off) F.box(182 + hx, r.y, 184, r.h, "Grey 5", { tone: 0.03 });
      F.txt(on(205, 60), r.y + 6, r.name, r.off ? "Subtle Light Text" : "Light Text", { size: 12, w: 60, align: mirror ? "right" : "left", style: "-webkit-text-stroke:0.35px currentColor" });
      if (r.name2) F.txt(on(205, 60), r.y + 19, r.name2, "Light Text", { size: 12, w: 60, align: mirror ? "right" : "left", style: "-webkit-text-stroke:0.35px currentColor" });
      const by = r.y + 3, cx = on(267, 74), mx = on(346, 16);
      F.part("sides.track-controls", cx, r.y + 1, 74, r.h - 2); F.part("sides.track-controls", mx, r.y + 1, 16, r.h - 2);
      F.part("sides.track-colour-bar", barX, r.y, 15, r.h);
      const btn = (x, w, key, o) => F.box(cx + x, by, w, 18, key, { b: "Button stroke", f: "Button", ...o });
      if (r.arm) btn(0, 24, "Record button color", { f: "Pressed Button", at: "tl bl" });
      else btn(0, 24, "Button background", { at: "tl bl", tone: r.off ? 0.05 : 0.17, cls: "pc-grad" });
      F.box(cx + 6, by + 5, 9, 9, r.arm ? "Black" : "White", { r: 5, tone: r.off ? -0.75 : 0 });
      btn(23, 26, "Button background", { at: "", tone: r.off ? 0.05 : 0.17, cls: "pc-grad" });
      btn(48, 25, "Button background", { at: "tr br", tone: r.off ? 0.05 : 0.17, cls: "pc-grad" });
      F.txt(cx + 23, by + 3, "S", r.off ? "Subtle Light Text" : "Light Text", { w: 25, align: "center", size: 13 });
      F.txt(cx + 48, by + 3, "M", r.off ? "Subtle Light Text" : "Light Text", { w: 25, align: "center", size: 13 });
      F.frame(cx, r.y + 24, 74, 15, "Grey 2", { f: "Rounded (dark stroke)" }, (V) => {
        V.box(cx, r.y + 24, r.fx ? 58 : 56, 15, "Accent (default)", { tone: r.off ? -0.8 : -0.57 });
        V.box(cx + (r.fx ? 57 : 55), r.y + 24, 2, 15, "Accent (default)", { tone: r.off ? -0.6 : 0 });
      });
      F.frame(mx, r.y + 1, 16, r.h - 2, "Grey 2", { f: "Rounded (dark stroke)" }, (V) => {
        V.box(mx + 2, r.y + 3, 5, r.h - 6, "Grey 3"); V.box(mx + 9, r.y + 3, 5, r.h - 6, "Grey 3");
        const lvl = { Drums: [1, 0.92], Bass: [0.62, 0.58], Vox: [0.48, 0.52], Master: [0.8, 0.76], Lead: [0.3, 0.34] }[r.name];
        if (lvl) lvl.forEach((v, i) => {
          const x = mx + 2 + i * 7, h = r.h - 6, top = r.y + 3 + Math.round(h * (1 - v));
          V.box(x, top, 5, r.y + 3 + h - top, "Meter Normal");
          if (v > 0.7) V.box(x, top, 5, Math.min(Math.round(h * (v - 0.7)), Math.round(h * 0.2)), "Meter Yellow");
          if (v > 0.9) V.box(x, top, 5, Math.round(h * (v - 0.9)) + 1, "Meter Red");
          if (v >= 1) V.box(x, r.y + 3, 5, 3, "Meter Clipping");
        });
      });
    }
    F.txt(259, 459, "+", "Subtle Light Text", { size: 16 });
    F.box(165, 716, 201, 30, "Grey 3");
    F.done();
    });

    // ---------- clip launcher and scenes ----------
    const launcher = drawn(() => {
    const L = region("launcher", 366, 81, 822, 746);
    L.box(366, 81, 456, 665, "Grey 2");
    L.box(366, 81, 25, 32, "Grey 5");
    L.box(374, 93, 9, 9, "Normal Toggle Icon", {});
    const scenes = [[392, 85, "Scene 1", C.scene1], [478, 85, "Scene 2", C.scene2], [564, 85, "Scene 3"], [650, 85, "Scene 4"], [736, 70, "Scene 5"]];
    for (const [x, w, t, c] of scenes) {
      L.box(x, 81, w, 32, c ? null : "Grey 5", { fill: c });
      L.svg(x + 6, 91, 10, 12, `<path d="M0 0 L10 6 L0 12 Z" ${c === C.scene1 ? 'data-kf="Light Text" opacity="0.45"' : c ? 'data-kf="Dark Text" opacity="0.5"' : 'data-kf="Normal Toggle Icon"'}/>`);
      L.txt(x + 21, 92, t, c === C.scene2 ? "Dark Text" : "Light Text", { size: 12, style: c === C.scene2 ? "opacity:.55" : "" });
    }
    L.box(366, 453, 456, 172, "Grey 1");
    for (const r of rows) {
      L.box(366, r.y, 25, r.h, r.autoName ? "Grey 4" : "Grey 3");
      if (!r.autoName) L.box(374, r.y + 17, 9, 9, "Normal Toggle Icon", { tone: r.off ? -0.4 : 0 });
      scenes.forEach(([x, w], i) => {
        const has = r.clips && r.clips.includes(i + 1);
        if (r.off) L.box(x, r.y, w + (i < 4 ? 1 : 0), r.h, "Subtle Dark Text");
        if (has) {
          const c = r.off ? "#746e70" : r.c === C.drums ? "#ff5704" : "#c69f6e";
          L.box(x, r.y, w, r.h, null, { fill: c, b: r.off ? "White Selection (standby)" : null });
          L.svg(x + 6, r.y + 6, 9, 11, `<path d="M0 0 L9 5.5 L0 11 Z" data-kf="Dark Text" opacity="0.45"/>`);
          L.txt(x + 20, r.y + 7, "S" + (i + 1), "Dark Text", { size: 12, style: "opacity:.6" });
          L.box(x, r.y + 23, w, 1, "Black", { style: "opacity:.25" });
          for (let b = 1; b < 4; b++) L.box(x + b * 21, r.y + 24, 1, r.h - 24, "Black", { style: "opacity:.15" });
          if (r.c === C.drums) L.box(x, r.y + 31, w, 2, "Black", { style: "opacity:.7" });
          else if (r.off) for (const dy of [25, 30, 38]) L.box(x + 2, r.y + dy, w - 4, 2, "Black", { style: "opacity:.4" });
          else for (let n = 0; n < 9; n++) L.box(x + 3 + n * 9, r.y + 36 - (n % 3) * 4, 6, 2, "Black", { style: "opacity:.55" });
        } else if (!r.autoName && r.arm) L.box(x + 5, r.y + 15, 12, 12, "Normal Toggle Icon", { r: 6 });
        else if (!r.autoName || r.y === 202 || r.vol) L.box(x + 5, r.y + 17, 9, 9, r.off ? "Grey 6" : "Subtle Dark Text", { r: r.off ? 5 : 0 });
      });
    }
    for (const y of [628, 672]) scenes.forEach(([x]) => L.box(x + 5, y + 17, 9, 9, "Subtle Dark Text"));
    L.box(806, 81, 16, 635, null, { style: "background-image:linear-gradient(90deg,rgba(0,0,0,0),rgba(0,0,0,.3))" });
    L.box(366, 716, 456, 30, "Grey 2");
    L.box(398, 724, 228, 13, "Scrollbar", { tone: -0.32, f: "Scrollbar handle" });
    L.done();
    });

    // the column between the launcher and the timeline
    const column = drawn(() => {
    const L = region("launcher", 822, 81, 848, 746);
    L.box(822, 81, 26, 665, "Grey 2");
    L.box(822, 81, 25, 32, "Grey 5");
    for (const r of rows) L.box(822, r.y, 25, r.h, r.autoName && !r.vol ? "Grey 4" : "Grey 5", { tone: r.off ? 0.03 : 0 });
    L.done();
    });

    // ---------- arranger: ruler, lanes, clips ----------
    const BAR = 192, X1 = 863, loop0 = X1 + BAR, loop1 = X1 + 4 * BAR, END = 1653;
    const timeline = drawn(() => {
    const R = region("ruler", 848, 81, 1669, 113);
    R.box(848, 81, 821, 32, "Grey 3");
    R.box(848, 81, 15, 32, "Grey 3", { tone: -0.14 });
    for (let b = 0; b < 5; b++) {
      const x = X1 + b * BAR;
      R.box(x, 88, 1, 25, "Grey 6", { tone: 0.2 });
      R.txt(x + 3, 87, String(b + 1), "Medium Light Text", { size: 13 });
      for (let q = 1; q < 4 && x + q * 48 < END; q++) R.box(x + q * 48, 101, 1, 12, "Grey 6", { tone: 0.02 });
    }
    R.box(1440, 81, 145, 21, "Header Time Selection Fill", { b: "Header Time Selection Stroke" });
    R.box(loop0, 103, loop1 - loop0 + 1, 10, "Accent (hitech)", { tone: -0.62 });
    R.box(loop0, 103, loop1 - loop0 + 1, 10, null, { b: "Accent (hitech)" });
    R.svg(863, 86, 8, 11, `<path d="M0 0 L8 5.5 L0 11 Z" data-kf="Accent (hitech)" opacity="0.85"/>`);
    R.box(END, 81, 16, 32, "Grey 3", { tone: -0.12 });
    R.done();

    const N = region("lanes", 848, 113, 1669, 746);
    N.box(848, 113, 821, 633, "Grey 1");
    for (const r of rows) {
      N.box(848, r.y, END - 848, r.h, null, { ct: "lane" });
      if (r.autoName) N.box(X1 + 1, r.y, END - X1 - 1, r.h, null, { fill: r.c, style: "opacity:.08" });
      // beat lines: a stronger one each bar, the strongest every four; over an automation lane's clips also the clips' own
      for (let x = X1, i = 0; x < END; x += 48, i++) {
        N.box(x, r.y, 1, r.h, null, { ct: "line", w: i % 16 ? (i % 4 ? 0.45 : 0.85) : 1 });
        if (r.autoName && i % 4) N.box(x, r.y, 1, r.h, null, { ct: "clipline", w: 0.45 });
      }
    }
    // clips: one per bar
    const bars = [[X1 + 1, BAR - 1], [X1 + BAR + 1, BAR - 1], [X1 + 2 * BAR + 1, BAR - 1], [X1 + 3 * BAR + 1, BAR - 1], [X1 + 4 * BAR + 1, END - X1 - 4 * BAR - 1]];
    const clip = (x, w, y, h, c, label, plain) => {
      N.box(x, y, w, h, null, { fill: c });
      N.box(x, y + 22, w, 1, "Black", { style: "opacity:.18" });
      if (!plain) for (let q = 48; q < w; q += 48) N.box(x + q - 1, y + 23, 1, h - 23, null, { ct: "clipline", w: 0.45 });
      N.txt(x + 4, y + 6, label, "Dark Text", { size: 12, w: w - 4, style: "opacity:.55;overflow:hidden" });
    };
    bars.forEach(([x, w], i) => {
      clip(x, w, 114, 43, "#ff5704", (i + 1) + " Drums");
      N.box(x, 145, w, 2, "Black", { style: "opacity:.7" });
      clip(x, w, 158, 43, "#c69f6e", (i + 1) + " Bass");
      const notesAt = [[2, 2], [14, 2], [26, 2], [48, 2], [70, 6], [80, 8], [98, 2], [122, 2], [134, 2], [158, 12], [168, 10], [180, 2]];
      for (const [nx, up] of notesAt) if (nx + 10 < w) {
        N.box(x + nx, 194 - up, 10, 3, "Black", { style: "opacity:.5" });
        N.box(x + nx, 233 - up, 10, 1, "Light Text", { style: "opacity:.16" });
        N.box(x + nx, 272 - up, 10, 1, "Light Text", { style: "opacity:.16" });
      }
      clip(x, w, 324, 43, "#8e737c", (i + 1) + " Pad", true); // deactivated: no beat lines
      for (const dy of [25, 30, 38]) N.box(x, 324 + dy, w, 2, "Black", { style: "opacity:.45" });
    });
    // the Bass clip's automation lane: the clip region and the curve
    N.box(1056, 241, 191, 38, null, { fill: "#c69f6f" });
    const pts = []; for (let i = 0; i <= 8; i++) pts.push(`${863 + i * 96 - 848},${(i % 2 ? 268 : 256) - 241}`);
    // Bitwig draws the curve in the track's colour (black over the selected clip)
    N.svg(848, 241, 820, 38, `<polygon points="0,38 ${pts.join(" ")} 820,38" fill="#c69f6f" opacity="0.12"/>` +
      `<polyline points="${pts.join(" ")}" fill="none" stroke-width="1.5" stroke="#eec490"/>` +
      `<polyline points="${pts.slice(2, 5).join(" ")}" fill="none" stroke-width="1.5" data-ks="Black"/>` +
      pts.map((p) => `<circle cx="${p.split(",")[0]}" cy="${p.split(",")[1]}" r="2.5" stroke-width="1" stroke="#eec490" data-kf="Grey 2"/>`).join(""));
    // the audio clips
    // a vocal's waveform: noisy, in phrases
    const amp = (x) => { const n = Math.abs(Math.sin(x * 12.9898) * 43758.5453) % 1; const env = 0.45 + 0.55 * Math.abs(Math.sin(x / 37)); return (1.5 + n * 6.5) * env; };
    const wave = (w, h) => { let d = `M0 ${h / 2}`; for (let x = 0; x <= w; x++) d += ` L${x} ${(h / 2 - amp(x)).toFixed(1)}`; for (let x = w; x >= 0; x--) d += ` L${x} ${(h / 2 + amp(x + 0.5)).toFixed(1)}`; return d + " Z"; };
    for (const [x, w, t] of [[865, 87, "Vocal"], [1008, 599, "Vocal"], [1632, 21, "Voc"]]) {
      N.box(x, 280, w, 43, null, { fill: "#0099d7" });
      N.txt(x + 4, 286, t, "Light Text", { size: 12 });
      N.svg(x, 300, w, 19, `<path d="${wave(w, 19)}" data-kf="Black" opacity="0.62"/>`);
      for (let q = X1 + 48, i = 1; q < x + w; q += 48, i++) if (q > x) N.box(q, 303, 1, 20, null, { ct: "clipline", w: i % 4 ? 0.45 : 0.85 });
    }
    // outside the loop the tracks are darker
    for (const r of rows) for (const [x, w] of [[848, loop0 - 848], [loop1, END - loop1]]) N.box(x, r.y, w, r.h, null, { ct: "outside" });
    // where the Contrast tab marks the timeline
    N.box(848, 113, END - 848, 342, null, { cls: "pc-timeline" }); N.box(848, 628, END - 848, 87, null, { cls: "pc-timeline" });
    // a time selection on Lead and Texture, bar 4
    N.box(1440, 368, 145, 87, "Time Selection Fill", { b: "Time Selection Stroke" });
    N.box(1440, 368, 1, 87, "Time Selection Cursor Stroke");
    // the overview strip under the arranger
    N.box(848, 716, 821, 30, "Grey 2");
    N.box(849, 717, 432, 29, "Grey 4", { tone: -0.03 });
    [[719, "#ff5704"], [722, "#c69f6e"], [727, "#0099d7"], [731, "#e1668f"]].forEach(([y, c]) => N.box(865, y, 750, 2, null, { fill: c }));
    N.txt(1626, 723, "[1/4]", "Subtle Light Text", { size: 12 });
    N.box(1653, 113, 16, 603, null, { style: "background-image:linear-gradient(90deg,rgba(0,0,0,0),rgba(0,0,0,.3))" });
    N.done();
    });

    // the tool column beside the arranger
    const tools = drawn(() => {
    const Tl = region("lanes", 1669, 81, 1694, 746);
    Tl.box(1669, 81, 25, 665, "Grey 3");
    Tl.done();
    });

    // ---------- Browser panel ----------
    const browser = drawn(() => {
    const Br = region("browser", 1698, 79, 1919, 997);
    Br.frame(1698, 79, 221, 918, "Grey 0", { b: "Grey 5", bw: 2, f: "Main panel" }, (B) => {
    B.box(1700, 81, 218, 172, "Grey 3");
    B.box(1700, 111, 218, 1, "Grey 3", { tone: -0.04 });
    B.txt(1700, 131, "Everything", "Medium Light Text", { w: 218, align: "center", size: 12 });
    B.box(1706, 153, 207, 20, "Grey 0", { f: "Text entry" });
    [["Location", 1732, 182], ["File Kind", 1835, 182], ["Creator", 1732, 207], ["Device", 1835, 207], ["Tags", 1732, 232]].forEach(([t, x, y]) => B.txt(x, y, t, "Medium Light Text", { size: 12 }));
    ["Amp", "Arpeggiator", "Audio Receiver", "Bend", "Bit-8", "Blur", "Chain", "Channel Filter", "Channel Map", "Chorus+", "Chorus", "Comb",
      "Compressor+", "Compressor", "Convolution", "DC Offset", "De-Esser", "Delay+", "Delay-1", "Delay-2", "Delay-4", "Distortion", "Dribble",
      "Drum Machine", "Dual Pan", "Dynamics", "Echo", "EQ+", "EQ-2", "EQ-5", "EQ-DJ", "Filter+"].forEach((t, i) => B.txt(1739, 262 + i * 23, t, "Light Text", { size: 12 }));
    B.box(1913, 257, 4, 10, "Modern Scrollbar Handle (inactive)", { f: "Scrollbar handle" });
    });
    Br.part("sides.browser", 1698, 79, 221, 918);
    Br.done();
    });

    // ---------- device panel ----------
    const device = drawn(() => {
    const Dp = region("device", 163, 750, 1696, 997);
    Dp.frame(163, 750, 1533, 247, "Grey 0", { b: "Panel Stroke (focused)", bw: 2, f: "Main panel (focused)" }, (D) => {
    D.part("outlines.main", 163, 750, 1533, 247);
    // the chain's tabs: project and track
    for (const [x, t, c] of [[165, "PROJECT", C.fx], [194, "DRUMS", C.drums]]) {
      D.box(x, 752, 27, 243, "Grey 4");
      D.box(x, 760, 27, 4, null, { fill: c }); D.box(x, 983, 27, 4, null, { fill: c });
      D.box(x, 764, 27, 219, "Device Header");
      D.txt(x - 40, 870, t, "Light Text", { size: 12, bold: true, w: 108, align: "center", style: "transform:rotate(-90deg)" });
    }
    D.box(221, 752, 2, 243, "Black");
    // the end of a nested device, scrolled away
    D.box(240, 756, 46, 5, null, { fill: C.chain });
    D.box(223, 764, 48, 219, "Display Background", { b: "Grey 5", bw: 2, r: "0 6px 6px 0" });
    D.txt(229, 773, "steps", "Accent (default)", { size: 13 });
    for (const y of [800, 833, 866]) D.box(225, y, 42, 1, "Grey 4");
    D.box(226, 900, 16, 36, "Accent (hitech)", { tone: -0.7 }); D.box(246, 900, 16, 36, "Accent (hitech)", { tone: -0.7 });
    D.box(226, 940, 16, 36, "Accent (default)", { tone: -0.72 }); D.box(246, 940, 16, 36, "Accent (default)", { tone: -0.72 });
    // Drum Machine
    D.frame(314, 764, 430, 219, "Grey 5", { f: "Rounded (Large)" }, (D) => {
    D.part("radius.scale", 314, 764, 430, 219);
    D.box(317, 767, 26, 213, "Grey 3", { f: "Rounded", at: "tl bl" });
    D.box(323, 777, 12, 12, "Accent (default)", { r: 6 });
    D.txt(276, 860, "DRUM MACHINE", "Light Text", { size: 12, bold: true, w: 108, align: "center", style: "transform:rotate(-90deg)" });
    D.box(344, 767, 27, 213, "Display Background");
    for (let gy = 0; gy < 14; gy++) for (let gx = 0; gx < 3; gx++) if (!(gy >= 9 && gy <= 10)) D.box(348 + gx * 7, 793 + gy * 13, 5, 10, "Grey 3");
    D.box(348, 901, 18, 18, null, { b: "Light Text", bw: 1 });
    const pads = [["C2", "C#2", "D2", "D#2"], ["G#1", "A1", "A#1", "B1"], ["E1", "F1", "F#1", "G1"], ["Kick", "C#1", "D1", "D#1"]];
    pads.forEach((row, ry) => row.forEach((t, rx) => {
      const x = 374 + rx * 67.5, y = 767 + ry * 54.5, sel = ry === 3 && rx === 0;
      D.box(x, y, 65, 52, sel ? "Display Background" : "Grey 4", { f: "Rounded", b: sel ? "Light Text" : null, tone: sel ? -0.2 : 0 });
      D.txt(x + 5, y + 5, t, sel ? "Light Text" : "Subtle Light Text", { size: 12 });
      if (sel) { D.box(x + 4, y + 18, 57, 1, "Accent (hitech)"); D.txt(x + 34, y + 37, "S", "Subtle Light Text", { size: 10 }); D.txt(x + 48, y + 37, "M", "Subtle Light Text", { size: 10 }); D.svg(x + 6, y + 38, 8, 9, `<path d="M0 0 L8 4.5 L0 9 Z" data-kf="Light Text"/>`); }
      else D.txt(x + 48, y + 30, "+", "Subtle Light Text", { size: 14 });
    }));
    D.box(644, 767, 42, 213, "Grey 3");
    knob(D, 665, 784, 12, 0.5, {});
    D.box(649, 806, 33, 116, "Black", { f: "Panel Sink" });
    D.box(663, 810, 6, 108, "Grey 4"); D.box(672, 810, 6, 108, "Grey 4"); D.box(672, 832, 6, 86, "Accent (default)", { tone: -0.6 });
    for (let t = 0; t < 10; t++) D.box(654, 815 + t * 11, 4, 1, "Light Text", { style: "opacity:.4" });
    button(D, 650, 932, 31, 20, "S", { size: 13, bold: false, tone: 0.1 });
    button(D, 650, 957, 31, 20, "M", { size: 13, bold: false, tone: 0.1 });
    D.box(688, 767, 53, 213, "Grey 3");
    D.box(690, 770, 49, 28, "Grey 4", { f: "Rounded" }); D.box(696, 770, 37, 2, "Accent (hitech)", { tone: -0.3 });
    D.txt(690, 779, "FX", "Light Text", { w: 49, align: "center", size: 11, bold: true });
    knob(D, 714, 943, 15, 0.62, { arc: true });
    D.txt(688, 962, "Output", "Medium Light Text", { w: 53, align: "center", size: 12 });
    D.part("pill.max-height", 650, 932, 31, 20); D.part("pill.max-height", 650, 957, 31, 20);
    });
    // Sampler (selected: the bar above it)
    D.box(751, 756, 885, 5, "Accent (hitech)", { tone: -0.5 });
    D.frame(765, 764, 857, 219, "Grey 5", { f: "Rounded (Large)" }, (D) => {
    D.part("radius.scale", 765, 764, 857, 219);
    D.box(768, 767, 24, 213, "Device Header (selected)", { tone: -0.08, f: "Rounded", at: "tl bl" });
    D.box(774, 777, 12, 12, "Accent (default)", { r: 6 });
    D.txt(725, 835, "Kick", "Light Text", { size: 11, bold: true, w: 108, align: "center", style: "transform:rotate(-90deg)" });
    D.box(795, 767, 68, 68, "Display Background", { f: "Panel Sink" });
    D.svg(800, 772, 58, 50, `<path d="M0 25 C10 -5, 20 -5, 29 25 S 48 55, 58 25" fill="none" stroke-width="2" data-ks="Accent (default)"/><line x1="0" y1="25" x2="58" y2="25" stroke-width="1" data-ks="Light Text"/>`);
    D.txt(840, 772, "MW", "Medium Light Text", { size: 10, bold: true });
    modSource(D, 822, 823, "Modulation Mapping Color");
    D.box(795, 838, 68, 68, "Grey 3", { f: "Panel Sink" });
    D.txt(801, 843, "Expressions", "Medium Light Text", { size: 11 });
    [["VEL", 804, 860], ["TIMB", 834, 860], ["REL", 804, 883], ["PRES", 834, 883]].forEach(([t, x, y]) => { D.txt(x, y, t, "Modulation Mapping Color (polyphonic)", { size: 10, bold: true }); modSource(D, x + 1, y + 11, "Modulation Mapping Color (polyphonic)"); });
    D.box(795, 910, 68, 68, "Grey 3", { f: "Panel Sink" });
    D.txt(823, 937, "+", "Subtle Light Text", { size: 16 });
    D.box(866, 767, 65, 68, "Grey 3", { f: "Panel Sink" });
    D.txt(866, 786, "Single", "Accent (hitech)", { w: 65, align: "center", size: 12 });
    D.txt(866, 817, "Sliced", "Medium Light Text", { w: 65, align: "center", size: 12 });
    D.box(866, 838, 65, 140, "Grey 3", { f: "Panel Sink" });
    [["Repitch", 851, "Accent (hitech)"], ["Spectral", 878], ["Cycles", 905], ["Textures", 932], ["Fragments", 960]].forEach(([t, y, k]) => D.txt(866, y, t, k || "Medium Light Text", { w: 65, align: "center", size: 12 }));
    // the sample display
    D.box(934, 767, 595, 127, "Display Background", { f: "Panel Sink" });
    D.txt(962, 773, "Kick.wav", "Accent (hitech)", { size: 11 });
    D.txt(1143, 773, "0 %", "Accent (hitech)", { size: 12 });
    D.txt(1209, 774, "ROOT", "Medium Light Text", { size: 11, tone: -0.2 });
    D.txt(1249, 773, "C3", "Accent (hitech)", { size: 12 }); D.txt(1273, 773, "0 ct", "Accent (hitech)", { size: 12 });
    D.txt(1409, 774, "GAIN", "Medium Light Text", { size: 11, tone: -0.2 }); D.txt(1445, 773, "0.0 dB", "Accent (hitech)", { size: 12 });
    const kick = (h) => { let d = `M0 ${h / 2}`; const pts2 = []; for (let x = 0; x <= 340; x += 1) { const a = Math.min(1, Math.exp(-x / 60) * 1.15) * (h / 2 - 1) * Math.abs(Math.sin(x / 3.1 + (x * x) / 7000)); pts2.push([x, a]); }
      for (const [x, a] of pts2) d += ` L${x} ${h / 2 - a}`; for (const [x, a] of pts2.reverse()) d += ` L${x} ${h / 2 + a}`; return d + " Z"; };
    for (const y of [791, 831]) { D.box(944, y + 18, 576, 1, "Display Waveform", { style: "opacity:.55" }); D.svg(944, y, 340, 36, `<path d="${kick(36)}" data-kf="Display Waveform"/>`); }
    D.box(942, 790, 2, 93, "Display Start/End Markers"); D.box(942, 790, 7, 9, "Display Start/End Markers");
    D.txt(941, 878, "PLAY", "Medium Light Text", { size: 11, tone: -0.2 });
    D.box(997, 877, 2, 10, "Display Start/End Markers"); D.txt(1016, 877, "0.00 ms", "Display Start/End Markers", { size: 12 });
    D.box(1068, 877, 2, 10, "Display Start/End Markers"); D.txt(1088, 877, "1.00 s", "Display Start/End Markers", { size: 12 });
    D.txt(1256, 878, "LOOP", "Medium Light Text", { size: 11, tone: -0.2 });
    D.box(1314, 877, 2, 10, "Display Loop Markers", { tone: -0.5 }); D.txt(1334, 877, "0.00 ms", "Display Loop Markers", { size: 12, tone: -0.5 });
    D.box(1384, 877, 2, 10, "Display Loop Markers", { tone: -0.5 }); D.txt(1405, 877, "1.00 s", "Display Loop Markers", { size: 12, tone: -0.5 });
    D.txt(1480, 877, "0.00 %", "Display Loop Markers", { size: 12, tone: -0.5 });
    // the lower sections
    D.box(934, 898, 149, 80, "Display Background", { f: "Panel Sink" });
    D.txt(934, 905, "Clean", "Light Text", { w: 106, align: "center", size: 12 });
    knob(D, 963, 943, 15, 0.15); knob(D, 1011, 943, 15, 0.5);
    D.box(1086, 898, 157, 80, "Display Background", { f: "Panel Sink" });
    knob(D, 1109, 945, 12, 0.5); knob(D, 1152, 942, 16, 0.6, { light: true, arc: true });
    D.txt(1093, 962, "Pitch", "Medium Light Text", { size: 12 }); D.txt(1134, 962, "Speed", "Medium Light Text", { size: 12 });
    D.txt(1194, 905, "Offsets", "Medium Light Text", { size: 10, bold: true });
    [["PLAY", 921, "Display Start/End Markers"], ["LOOP", 941, "Display Loop Markers"]].forEach(([t, y, k]) => { D.box(1186, y, 1, 15, k); D.txt(1198, y + 2, t, k, { size: 11, bold: true, tone: k === "Display Loop Markers" ? -0.35 : 0 }); });
    D.box(1186, 960, 52, 17, "Display Loop Markers", { tone: -0.68 }); D.txt(1186, 963, "LEN", "Display Loop Markers", { w: 52, align: "center", size: 11, bold: true, tone: -0.35 });
    D.box(1246, 898, 111, 80, "Grey 3", { f: "Panel Sink" });
    D.txt(1310, 903, "0.00 %", "Accent (default)", { size: 12, tone: -0.45 });
    knob(D, 1275, 943, 15, 0.45, { arc: true }); knob(D, 1325, 943, 15, 0.5, { arc: true, bi: true });
    D.txt(1255, 962, "2.64 kHz", "Subtle Light Text", { size: 11 });
    D.box(1360, 898, 169, 80, "Grey 3", { f: "Panel Sink" });
    D.txt(1366, 903, "Gated", "Medium Light Text", { size: 12 });
    modSource(D, 1500, 905, "Modulation Mapping Color (polyphonic)");
    ["A", "H", "D", "S", "R"].forEach((t, i) => { knob(D, 1381 + i * 32, 948, 10, [0.1, 0.1, 0.35, 0.8, 0.3][i], { arc: i === 3 }); D.txt(1371 + i * 32, 962, t, "Medium Light Text", { w: 20, align: "center", size: 12 }); });
    D.box(1532, 767, 87, 211, "Grey 3", { f: "Panel Sink" });
    button(D, 1535, 768, 40, 30, "Note", { size: 11, tone: 0.02 }); D.box(1538, 769, 34, 2, "Meter Normal");
    button(D, 1578, 768, 40, 30, "Release", { size: 11, tone: 0.02 }); D.box(1581, 769, 34, 2, "Panel Red");
    button(D, 1535, 805, 83, 30, "FX", { size: 11, tone: 0.02 }); D.box(1538, 806, 77, 2, "Meter Normal");
    knob(D, 1575, 861, 11, 0.5); D.txt(1550, 862, "L", "Medium Light Text", { size: 11 }); D.txt(1593, 862, "R", "Medium Light Text", { size: 11 });
    knob(D, 1560, 895, 12, 0.5, { arc: true }); knob(D, 1592, 895, 12, 0.5, { arc: true });
    knob(D, 1576, 943, 16, 0.72, { arc: true }); D.txt(1532, 962, "Out", "Medium Light Text", { w: 87, align: "center", size: 12 });
    for (const [x, y, w] of [[1535, 768, 40], [1578, 768, 40], [1535, 805, 83]]) D.part("pill.max-height", x, y, w, 30);
    });
    // two collapsed devices after the drum chain, EQ+ and Dynamics: a click opens the device's own scene
    for (const [x, t, sc] of [[1648, "EQ+", "eq"], [1671, "DYNAMICS", "dynamics"]]) {
      D.box(x, 764, 21, 219, "Grey 5", { f: "Rounded (Large)", goto: sc });
      D.box(x + 2, 766, 17, 215, "Device Header", { f: "Rounded", goto: sc });
      D.box(x + 6, 773, 9, 9, "Accent (default)", { r: 5, goto: sc });
      D.txt(x + 10 - 60, 860, t, "Light Text", { size: 11, bold: true, w: 120, align: "center", style: "transform:rotate(-90deg)", goto: sc });
    }
    });
    Dp.done();
    });

    // ---------- bottom bar ----------
    // a panel's buttons are at its end of the bar; the shapes stand for Bitwig's icons, they aren't copies of them
    const footer = drawn(() => {
    const Fo = region("footer", 0, 999, 1919, 1032);
    Fo.box(0, 999, 1919, 33, "Grey 3");
    Fo.part("bars", 0, 999, 1919, 33);
    const line = (x) => Fo.box(x, 1006, 2, 20, "Grey 6");
    const inspectorButton = (x) => Fo.txt(x, 1009, "i", "Accent (default)", { size: 13, bold: true });
    const browserButtons = (x) => {
      Fo.svg(x, 1009, 13, 13, `<circle cx="5.5" cy="5.5" r="4.5" fill="none" stroke-width="1.4" data-ks="Accent (default)"/><path d="M9 9 L12.5 12.5" stroke-width="1.8" data-ks="Accent (default)"/>`);
      Fo.svg(x + 27, 1009, 12, 13, `<path d="M1 0 H8 L11 3 V13 H1 Z" data-kf="Normal Toggle Icon"/>`);
      Fo.svg(x + 54, 1008, 12, 15, `<path d="M1 0 H11 V15 H1 Z M6 5.5 A3.5 3.5 0 1 0 6.01 5.5 Z" fill-rule="evenodd" data-kf="Normal Toggle Icon"/>`);
      Fo.svg(x + 81, 1009, 13, 13, `<circle cx="3" cy="10" r="3" data-kf="Normal Toggle Icon"/><circle cx="10" cy="3" r="3" data-kf="Normal Toggle Icon"/><path d="M3 10 L10 3" stroke-width="1.4" data-ks="Normal Toggle Icon"/>`);
    };
    let x = 18;
    if (sides.inspector === "left") { inspectorButton(x); line(x + 20); x += 35; }
    if (sides.browser === "left") { browserButtons(x); line(x + 108); x += 123; }
    Fo.txt(x, 1009, "ARRANGE", "Accent (default)", { size: 12, bold: true });
    Fo.txt(x + 63, 1009, "MIX", "Medium Light Text", { size: 12, bold: true });
    Fo.txt(x + 96, 1009, "EDIT", "Medium Light Text", { size: 12, bold: true });
    Fo.box(x + 175, 1009, 11, 12, "Accent (default)", { r: 2 });
    x = 1878;
    line(x);
    for (const k of [0, 5, 10]) Fo.box(x + 15 + k, 1009, 4, 13, "Normal Toggle Icon");
    if (sides.inspector === "right") { inspectorButton(x - 18); x -= 33; if (sides.browser === "right") line(x); }
    if (sides.browser === "right") browserButtons(x - (sides.inspector === "right" ? 112 : 103));
    Fo.done();
    });

    // ---------- the rows and panels, in the theme's order ----------
    const rowsAt = SH.rows(look), panelsAt = SH.panels(look);
    const arranger = area("lanes", 163, 79, 1533, 669, frame(0, 0, 1533, 669, "Grey 5", { b: "Grey 5", bw: 2, f: "Main panel" },
      group("", -163, -79, Object.entries({ headers, launcher, column, timeline, tools }).map(([b, made]) => group("", at[b], 0, made)).join(""))));
    const main = { inspector, main: arranger + device, browser };
    out.push(box(0, 31, 1919, 1001, "Grey 2"));
    out.push(group("pr-header", 0, rowsAt.header.dy, header));
    out.push(group("pr-main", 0, rowsAt.main.dy, panelsAt.list.map((id) => group("", panelsAt[id].dx, 0, main[id])).join("")));
    out.push(group("pr-footer", 0, rowsAt.footer.dy, footer));
    out.push(area("window", 0, rowsAt.main.y, 1919, 918, part("bars", 0, 0, 1919, 918, true)));

    // ---------- the right-click menu on a clip ----------
    function drawMenu() {
      const M = region("popups", 1019, 166, 1310, 872);
      M.box(1019, 166, 291, 706, "Menu background", { b: "Menu stroke", r: 2 });
      M.box(1046, 169, 237, 53, "Display Background", { r: 3 });
      const sw = [["#4f4f4f", "#7f7f7f", "#c9c9c9", "#8789a8", "#a37b44", "#c69f6e", "#5761c6", "#8589e0", "#9145c8"],
        ["#d93870", "#d92e23", "#ff5705", "#d99d0f", "#739813", "#009d46", "#00a693", "#0099d8", "#bc76f0"],
        ["#e46a95", "#e85a50", "#ff833d", "#e4b74d", "#a0c248", "#3fb75d", "#43d3b9", "#44c8ff", "#d1b9df"]];
      sw.forEach((row, ry) => row.forEach((c, rx) => M.box(1048 + rx * 24, 171 + ry * 17, 23, 16, null, { fill: c })));
      M.svg(1274, 203, 6, 10, `<path d="M0.5 0.5 L5 5 L0.5 9.5" fill="none" stroke-width="1.3" data-ks="Menu Icon"/>`);
      M.txt(1105, 238, "1", "Menu description text", { size: 13, tone: 0.15 });
      const items = [["Pattern:", 238, 0, ">"], ["Make Unique", 263, 0, null, true], [null, 285], ["Muted", 297], [null, 319], ["Looping", 331], [null, 353],
        ["Open in Editor", 365, "Shift+Enter"], [null, 387], ["Paste as Alias", 438, "Ctrl+Alt+V"], ["Duplicate as Alias", 463, "Ctrl+Alt+D"], [null, 485],
        ["Consolidate", 497, "Ctrl+J"], ["Double Content", 522], ["Make Legato", 547, "Ctrl+Shift+Alt+L"], [null, 569], ["Reverse", 581], [null, 603],
        ["Content Scaling", 615, 0, ">"], ["Quantize", 640, 0, ">"], ["Transpose", 665, 0, ">"], ["Slice / Fold", 690, 0, ">"], [null, 712],
        ["Wrap Related Automation as Clips", 724, "Ctrl+G"], [null, 746], ["Bounce In Place (Pre-FX)", 758, "Ctrl+B"], ["Bounce...", 783], [null, 805],
        ["Loop Selected Region", 817, "Ctrl+L"], [null, 839], ["Save Arranger clip to Library", 851]];
      for (const [t, y, key, sub, off] of items) {
        if (t === null) { M.box(1029, y, 271, 1, "Menu separator"); continue; }
        M.txt(1053, y, t, off ? "Menu description text" : "Menu text", { size: 13, tone: off ? -0.15 : 0, style: "-webkit-text-stroke:0" });
        if (key) M.txt(1150, y + 1, key, "Medium Light Text", { w: 148, align: "right", size: 13, style: "-webkit-text-stroke:0" });
        if (sub) M.svg(1294, y + 2, 6, 10, `<path d="M0.5 0.5 L5 5 L0.5 9.5" fill="none" stroke-width="1.3" data-ks="Menu Icon"/>`);
      }
      [["CUT", 1064], ["COPY", 1104], ["PASTE", 1144, true], ["DUPL.", 1184], ["DELETE", 1225]].forEach(([t, x, off]) => M.txt(x - 25, 416, t, off ? "Menu description text" : "Menu text", { w: 50, align: "center", size: 10, tone: off ? -0.15 : 0 }));
      M.done();
    }

    // Bitwig's window starts 3px into the reference shots; the scene keeps the window's own coordinates
    return `<div style="position:absolute;left:0;top:-3px;width:1919px;height:1032px">${out.join("")}</div>`;
  }

  /** A dialog of Bitwig's on its own, enlarged: its frame is the roundest there is. Dialogs are in no row of the window, so no outlines key changes it. */
  function drawDialog(H, button) {
    const items = [], R = {};
    for (const k of ["box", "txt", "svg", "part"]) R[k] = (...a) => items.push(H[k](...a));
    R.box(0, 0, 286, 179, "Grey 4", { b: "Panel Stroke (focused)", bw: 2, f: "Dialog (focused)" });
    R.part("radius.scale", 0, 0, 286, 179);
    R.txt(14, 14, "Scale Values", "Medium Light Text", { size: 24, style: "font-weight:300;-webkit-text-stroke:0" });
    R.box(14, 46, 258, 1, "Grey 6"); R.box(14, 123, 258, 1, "Grey 6"); R.box(177, 60, 1, 51, "Grey 6", { tone: 0.2 });
    [["Lowest", 60, "-8.1 dB"], ["Highest", 91, "-14.7 dB"]].forEach(([t, y, v]) => {
      R.box(14, y, 85, 20, "Accent (default)", { b: "Button stroke", f: "Pressed Button" }); R.txt(14, y + 4, t, "Dark Text", { w: 85, align: "center", size: 12 });
      R.box(111, y, 51, 20, "White", { b: "Button stroke", f: "Text entry", tone: -0.18 }); R.txt(111, y + 4, v, "Black", { w: 48, align: "right", size: 12 });
    });
    R.txt(191, 64, "Curve", "Medium Light Text", { size: 12 });
    R.box(229, 60, 43, 21, "Display Background", { f: "Display Frame" });
    R.svg(232, 63, 37, 15, `<path d="M0 0 L37 15 H0 Z" data-kf="Accent (default)" opacity="0.5"/><path d="M0 0 L37 15" fill="none" stroke-width="1" data-ks="Accent (default)"/>`);
    button(R, 103, 136, 81, 28, "OK", { size: 12 }); button(R, 191, 136, 81, 28, "Cancel", { size: 12 });
    R.part("pill.max-height", 103, 136, 81, 28); R.part("pill.max-height", 191, 136, 81, 28);
    return H.alone(286, 179, H.area("dialog", 0, 0, 286, 179, items.join("")), 210);
  }

  root.ThemePicture.scenes.arrange = (H, look) => draw(H, look);
  root.ThemePicture.scenes.menu = (H, look) => draw(H, look, "menu");
  root.ThemePicture.scenes.dialog = (H, look) => draw(H, look, "dialog");
})(window);
