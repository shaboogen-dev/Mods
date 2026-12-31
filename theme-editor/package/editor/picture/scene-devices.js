/*
 * Themes: Theme Editor: the picture's device scenes, each device drawn on its own and enlarged: EQ+, Dynamics, Tuner,
 * a Note FX Layer (collapsed) and The Grid's window. Drawn by this mod from screenshots of Bitwig 6.1.10 at 150%
 * scale (The Grid's window at its own size); the screenshots aren't part of the mod. Coordinates are those
 * screenshots' pixels: each scene is scaled to fit the picture.
 *
 * Not drawn: icons. Chain and Grid module colours belong to the project or the module, not the theme, so they're
 * fixed. The EQ bands, the Note FX chains, the Dynamics display and the Tuner are Patchbay keys with no stock value in
 * Bitwig's palette: their `fallback` colours are what Bitwig shows (measured), used until a theme sets them.
 */
(function (root) {
  "use strict";
  const P = root.ThemePicture;

  Object.assign(P.fallback, {
    "EQ Band 1": "#861414", "EQ Band 2": "#cc2a1e", "EQ Band 3": "#fab525", "EQ Band 4": "#90ff26",
    "EQ Band 5": "#28ff4a", "EQ Band 6": "#30fad0", "EQ Band 7": "#5fdefd", "EQ Band 8": "#c8cdea", "EQ Curve Line": "#c6c6c6",
    "Note FX Chain 1": "#3f6a7f", "Note FX Chain 2": "#3ebb62", "Note FX Chain 3": "#bc76f0",
    "Dynamics Background": "#1c1e22", "Dynamics Grid Line": "#26282c", "Dynamics Center Line": "#25baff", "Dynamics Input Line": "#4e5560",
    "Tuner Background": "#1c1c1c", "Tuner Tick (Dim)": "#404247", "Tuner Tick (Bright)": "#187942", "Tuner In Tune": "#6adf9d",
    "Tuner Close": "#21bc63",
  });

  /** A scene's drawing in one area, `w` × `h`, shown alone. */
  function canvas(H, id, w, h, build) {
    const items = [];
    const R = {
      box: (x, y, bw, bh, k, o) => (items.push(H.box(x, y, bw, bh, k, o)), R),
      txt: (x, y, t, k, o) => (items.push(H.txt(x, y, t, k, o)), R),
      svg: (x, y, sw, sh, inner) => (items.push(H.svg(x, y, sw, sh, inner)), R),
    };
    build(R);
    return H.group("pr-main", 0, 0, H.alone(w, h, H.area(id, 0, 0, w, h, items.join("")), 24));
  }

  /** A knob at 150%: value ring, body and pointer, in the Knob keys (o.arcFill: a fixed arc colour, The Grid's modules).
   *  Bitwig derives the body's grey from Knob Body Lighter and the ring's from Knob Value Background. */
  function knob(R, cx, cy, rad, v, o = {}) {
    const a0 = -225 * Math.PI / 180, a1 = 45 * Math.PI / 180, av = a0 + (a1 - a0) * v, s = rad + 6;
    const pt = (a, rr) => `${(s + Math.cos(a) * rr).toFixed(1)},${(s + Math.sin(a) * rr).toFixed(1)}`;
    const arc = (from, to, rr) => `M${pt(from, rr)} A${rr},${rr} 0 ${to - from > Math.PI ? 1 : 0} 1 ${pt(to, rr)}`;
    const value = o.arcFill ? `stroke="${o.arcFill}"` : 'data-ks="Knob Value Color"';
    R.svg(cx - s, cy - s, s * 2, s * 2,
      `<path d="${arc(a0, a1, rad + 4)}" fill="none" stroke-width="3.5" data-ks="Knob Value Background" style="stroke:color-mix(in srgb, var(--c), #fff 14%)" data-kc="Knob Value Background"/>` +
      (o.arc ? `<path d="${arc(o.bi ? (a0 + a1) / 2 : a0, av, rad + 4)}" fill="none" stroke-width="3.5" ${value}/>` : "") +
      `<circle cx="${s}" cy="${s}" r="${rad - 0.5}" data-kf="${o.light ? "Knob Body Lightest" : "Knob Body Lighter"}" data-tone="${o.light ? 0 : -0.27}" stroke-width="2" data-ks="Knob Stroke"/>` +
      `<path d="M${pt(av, rad * 0.35)} L${pt(av, rad - 2.5)}" stroke-width="${rad > 12 ? 4 : 3}" stroke-linecap="butt" data-ks="${o.light ? "Knob Line Dark" : "Knob Line"}"/>`);
  }

  /** A device's frame at 150%: the panel, its header with the power button and the name written upwards. */
  function device(R, x, y, w, h, name, o = {}) {
    R.box(0, 0, o.cw, o.ch, "Grey 0");
    R.box(x, y, w, h, "Grey 5", { f: "Rounded (Large)", u: 1.5 });
    R.box(x, y, 40, h, o.selected ? "Device Header (selected)" : "Device Header", { f: "Rounded (Large)", at: "tl bl", u: 1.5 });
    R.box(x + 11, y + 7, 18, 18, "Accent (default)", { r: 9 });
    R.txt(x + 20 - 120, y + (o.nameY || h / 2) - 9, name, "Light Text", { size: 17, bold: true, w: 240, align: "center", style: "transform:rotate(-90deg)" });
  }

  // ---------- EQ+ ----------
  P.scenes.eq = (H) => canvas(H, "eq", 688, 340, (R) => {
    device(R, 7, 7, 679, 328, "EQ+", { cw: 688, ch: 340, nameY: 165 });
    // the values above the graph
    R.box(51, 11, 631, 36, "Display Background");
    [["Shift", 63, "Medium Light Text"], ["0.00 st", 121, "Accent (default)"], ["Gain", 236, "Medium Light Text"], ["0.0 dB", 298, "Accent (default)"],
      ["Range", 404, "Medium Light Text"], ["±10", 465, "Accent (default)"], ["±20", 507, "Light Text"], ["±30", 550, "Light Text"]]
      .forEach(([t, x, k]) => R.txt(x, 21, t, k, { size: 17 }));
    R.box(463, 42, 36, 2, "Accent (default)");
    // the graph: lines by frequency and level
    R.box(51, 47, 631, 247, "Display Background");
    const decades = [61, 203, 407, 611];
    for (const [i, x0] of decades.entries()) {
      R.box(x0, 47, 2, 247, "Display Background", { tone: i ? 0.08 : 0.03 });
      if (i < 3) for (let m = 2; m <= 9; m++) R.box(Math.round(x0 + Math.log10(m) * (decades[i + 1] - x0)), 47, 2, 247, "Display Background", { tone: 0.03 });
    }
    R.box(51, 55, 631, 2, "Display Background", { tone: 0.05 }); R.box(51, 284, 631, 2, "Display Background", { tone: 0.05 });
    R.box(51, 169, 631, 2, "Display Background", { tone: 0.1 });
    [["20", 66], ["100", 210], ["1k", 414], ["10k", 617]].forEach(([t, x]) => R.txt(x, 58, t, "Subtle Light Text", { size: 15 }));
    R.txt(649, 52, "+10", "Subtle Light Text", { size: 15 }); R.txt(652, 280, "-10", "Subtle Light Text", { size: 15 });
    // the curve: each stretch between two bands runs from one band's colour to the next
    const pts = [[51, 292], [75, 250], [97, 225], [130, 208], [160, 210], [185, 214], [215, 188], [240, 165], [267, 143], [300, 142], [330, 142],
      [352, 148], [380, 167], [400, 186], [414, 199], [440, 206], [460, 207], [476, 207], [500, 185], [519, 171], [550, 160], [580, 153], [603, 145],
      [630, 131], [660, 123], [682, 121]];
    const bands = [97, 185, 267, 352, 414, 476, 519, 603];
    const yAt = (x) => { let i = 0; while (i < pts.length - 2 && pts[i + 1][0] < x) i++;
      const [p0, p1, p2, p3] = [pts[Math.max(0, i - 1)], pts[i], pts[i + 1], pts[Math.min(pts.length - 1, i + 2)]];
      const t = (x - p1[0]) / (p2[0] - p1[0]), m1 = (p2[1] - p0[1]) / (p2[0] - p0[0]) * (p2[0] - p1[0]), m2 = (p3[1] - p1[1]) / (p3[0] - p1[0]) * (p2[0] - p1[0]);
      return (2 * t ** 3 - 3 * t * t + 1) * p1[1] + (t ** 3 - 2 * t * t + t) * m1 + (-2 * t ** 3 + 3 * t * t) * p2[1] + (t ** 3 - t * t) * m2; };
    let segs = "", flat = `M51 ${yAt(51).toFixed(1)}`;
    for (let x = 51; x < 682; x += 4) {
      const x2 = Math.min(682, x + 4), xm = (x + x2) / 2;
      let b = 0; while (b < 7 && bands[b + 1] <= xm) b++;
      const t = xm <= bands[0] ? 0 : xm >= bands[7] ? 1 : (xm - bands[b]) / (bands[b + 1] - bands[b]);
      const k1 = "EQ Band " + (b + 1), k2 = xm >= bands[7] || xm <= bands[0] ? k1 : "EQ Band " + (b + 2), near = t < 0.5 ? k1 : k2;
      const tt = xm >= bands[7] || xm <= bands[0] ? 0 : Math.round(t * 100);
      segs += `<path class="eq-g" d="M${x} ${yAt(x).toFixed(1)} L${x2} ${yAt(x2).toFixed(1)}" fill="none" stroke-width="4.5" stroke-linecap="round" data-ks="${near}" data-kc="${k1}" data-kc2="${k2}" style="stroke:color-mix(in srgb, var(--c), var(--c2) ${tt}%)"/>`;
      flat += ` L${x2} ${yAt(x2).toFixed(1)}`;
    }
    R.svg(0, 0, 688, 340, segs + `<path class="eq-f" d="${flat}" fill="none" stroke-width="4.5" data-ks="EQ Curve Line"/>`);
    // the band handles
    [[97, 170], [185, 214], [267, 141], [352, 138], [414, 199], [476, 208], [519, 146], [603, 120]].forEach(([x, y], i) => {
      R.box(x - 9, y - 9, 18, 18, "Light Text", { r: 9 });
      R.txt(x - 9, y - 6, String(i + 1), "Dark Text", { w: 18, align: "center", size: 13, bold: true });
    });
    // the analyser's options
    R.box(51, 294, 631, 36, "Display Background");
    R.txt(137, 303, "Analyzer", "Medium Light Text", { size: 17 });
    [["Pre", 214, 52], ["Post", 272, 56]].forEach(([t, x, w]) => { R.box(x, 300, w, 23, "Accent (default)", { f: "Pressed Button", u: 1.5 }); R.txt(x, 304, t, "Dark Text", { w, align: "center", size: 17, tone: 0.16 }); });
    [["Resolution", 340, 426, 86], ["Speed", 524, 580, 95]].forEach(([t, x, bx, bw]) => {
      R.txt(x, 303, t, "Medium Light Text", { size: 17 });
      R.box(bx, 300, bw, 23, "Grey 4", { f: "Button", u: 1.5, tone: 0.06 });
      R.txt(bx + 7, 304, "Medium", "Light Text", { size: 17, bold: true });
      R.svg(bx + bw - 15, 309, 9, 6, `<path d="M0 0 H9 L4.5 6 Z" data-kf="Medium Light Text"/>`);
    });
  });

  // ---------- Dynamics ----------
  P.scenes.dynamics = (H) => canvas(H, "dynamics", 666, 346, (R) => {
    device(R, 7, 7, 655, 332, "DYNAMICS", { cw: 666, ch: 346, selected: true, nameY: 140 });
    // the transfer curve, over the two thresholds
    R.box(51, 11, 223, 149, "Display Background");
    R.box(54, 14, 217, 143, "Dynamics Background");
    for (let x = 80; x < 271; x += 26) R.box(x, 14, 1, 143, "Dynamics Grid Line");
    for (let y = 40; y < 157; y += 26) R.box(54, y, 217, 1, "Dynamics Grid Line");
    R.box(133, 14, 16, 143, "Meter Gain Reduction", { tone: -0.75 }); R.box(219, 14, 16, 143, "Meter Gain Reduction", { tone: -0.75 });
    R.svg(54, 14, 217, 143, `<path d="M2 141 L178 28 L217 4" fill="none" stroke-width="2.5" data-ks="Accent (default)"/><circle cx="178" cy="28" r="2.5" data-kf="Light Text"/>`);
    // the level over time
    R.box(274, 11, 5, 149, "Grey 5");
    R.box(279, 14, 201, 143, "Grey 2");
    let wave = "";
    for (const [x0, x1] of [[293, 325], [344, 378], [395, 426], [447, 480]])
      for (let x = x0; x < x1; x += 2.2) { const a = (0.55 + 0.45 * Math.abs(Math.sin(x * 1.7))) * 32 * Math.sin(Math.PI * (x - x0) / (x1 - x0)) ** 0.6; wave += `M${(x - 279).toFixed(1)} ${(74 - a).toFixed(1)} V${(74 + a).toFixed(1)} `; }
    R.svg(279, 14, 201, 143, `<path d="${wave}" stroke-width="1.4" data-ks="Dynamics Input Line"/>`);
    R.box(279, 87, 201, 2, "Dynamics Center Line");
    R.box(484, 11, 5, 149, "Grey 5");
    // the controls
    [[51, 109], [165, 109], [279, 133], [417, 67]].forEach(([x, w]) => R.box(x, 165, w, 127, "Grey 4"));
    for (const [x0, lbl] of [[51, "Lo Threshold"], [165, "Hi Threshold"]]) {
      knob(R, x0 + 24, x0 === 51 ? 189 : 189, 12, 0.3); knob(R, x0 + 80, 189, 12, 0.85);
      R.txt(x0 + 8, 212, "Ratio", "Medium Light Text", { size: 17 }); R.txt(x0 + 62, 212, "Knee", "Medium Light Text", { size: 17 });
      knob(R, x0 + 54, 250, 14, x0 === 51 ? 0.25 : 0.75, { arc: x0 === 51 });
      R.txt(x0, 273, lbl, "Medium Light Text", { size: 17, w: 109, align: "center" });
    }
    R.box(288, 173, 57, 25, "Accent (default)", { f: "Pressed Button", at: "tl bl", u: 1.5 }); R.txt(288, 178, "Peak", "Dark Text", { w: 57, align: "center", size: 17, tone: 0.16 });
    R.box(345, 173, 57, 25, "Grey 6", { f: "Button", at: "tr br", u: 1.5, cls: "pc-grad" }); R.txt(345, 178, "RMS", "Light Text", { w: 57, align: "center", size: 17, bold: true });
    knob(R, 313, 243, 18, 0.35, { arc: true }); knob(R, 372, 243, 18, 0.5, { arc: true });
    R.txt(279, 273, "Attack", "Medium Light Text", { size: 17, w: 68, align: "center" }); R.txt(342, 273, "Release", "Medium Light Text", { size: 17, w: 62, align: "center" });
    knob(R, 450, 243, 18, 0.5); R.txt(417, 273, "Output", "Medium Light Text", { size: 17, w: 67, align: "center" });
    // the side chain
    R.box(51, 297, 361, 36, "Grey 4");
    R.box(85, 303, 183, 24, "Grey 2", { f: "Button", u: 1.5 }); R.txt(93, 306, "× Device Input", "Light Text", { size: 17 });
    R.svg(253, 313, 8, 5, `<path d="M0 0 H8 L4 5 Z" data-kf="Medium Light Text"/>`);
    R.box(280, 303, 126, 24, "Display Background", { f: "Display Frame", u: 1.5 }); R.txt(280, 306, "0.0 dB", "Accent (default)", { size: 17, w: 120, align: "right" });
    R.box(417, 297, 67, 36, "Grey 4");
    R.box(419, 300, 63, 31, "Grey 3", { f: "Rounded", u: 1.5 }); R.box(422, 300, 57, 3, "Accent (hitech)", { tone: -0.45 });
    R.txt(419, 309, "Sc FX", "Light Text", { w: 63, align: "center", size: 17, bold: true });
    // the meters: input and output, with gain reduction between
    R.box(489, 11, 169, 324, "Grey 4");
    for (const x of [532, 547, 586, 601]) {
      R.box(x, 24, 14, 303, "Grey 3");
      R.box(x, 92, 14, 3, "Meter Red", { tone: 0.3 });
      R.box(x, 96, 14, 74, "Meter Red");
      R.box(x, 170, 14, 26, "", { cls: "pc-vgrad", c: "Meter Red", c2: "Meter Yellow" });
      R.box(x, 196, 14, 22, "", { cls: "pc-vgrad", c: "Meter Yellow", c2: "Meter Normal" });
      R.box(x, 218, 14, 109, "Meter Normal");
    }
    R.box(568, 62, 11, 272, "Grey 3"); R.box(568, 62, 11, 18, "Meter Gain Reduction");
    for (const [t, y] of [["–", 30], ["10", 95], ["20", 165], ["30", 235], ["40", 305]]) {
      R.txt(493, y, t, "Medium Light Text", { size: 17, w: 30, align: "center" }); R.txt(624, y, t, "Medium Light Text", { size: 17, w: 30, align: "center" });
    }
    R.box(493, 102, 20, 2, null, { fill: "#eb1f40" }); R.box(493, 243, 20, 2, null, { fill: "#eb1f40" });
  });

  // ---------- Tuner ----------
  P.scenes.tuner = (H) => canvas(H, "tuner", 531, 336, (R) => {
    device(R, 3, 4, 523, 328, "TUNER", { cw: 531, ch: 336, selected: true, nameY: 165 });
    R.box(47, 8, 475, 214, "Tuner Background");
    // the ticks: the one at the note's pitch lit
    const top = [55, 52, 45, 37, 30, 27], bot = [99, 103, 110, 118, 125, 128];
    [102, 136, 169, 203, 237, 271, 305, 339, 372, 406, 440].forEach((x, i) => {
      const d = Math.abs(i - 5);
      // the lit tick in In Tune; the one past it, where the pitch is heading, a darker shade of it
      R.box(x, top[d], 27, bot[d] - top[d] + 1, i === 5 || i === 6 ? "Tuner In Tune" : "Tuner Tick (Dim)", { tone: i === 6 ? -0.45 : 0 });
    });
    R.box(255, 40, 60, 4, "Tuner Tick (Bright)"); R.box(255, 111, 60, 4, "Tuner Tick (Bright)");
    R.svg(64, 60, 30, 32, `<path d="M2 2 L28 16 L2 30 Z" stroke-width="2" stroke="#17000d" data-kf="Tuner Close"/>`);
    R.svg(478, 60, 30, 32, `<path d="M28 2 L2 16 L28 30 Z" stroke-width="2" stroke="#17000d" data-kf="Tuner Close"/>`);
    R.txt(200, 120, "+4 cents", "Accent (default)", { size: 17, w: 170, align: "center" });
    R.txt(200, 151, "G1", "Accent (default)", { size: 38, w: 170, align: "center" });
    R.txt(200, 198, "98.22 Hz", "Accent (default)", { size: 17, w: 170, align: "center" });
    knob(R, 128, 165, 16, 0.12, { arc: true }); R.txt(78, 186, "-96.0 dB", "Medium Light Text", { size: 17, w: 100, align: "center" });
    knob(R, 437, 165, 16, 0.5, { arc: true, bi: true }); R.txt(387, 186, "440.0 Hz", "Medium Light Text", { size: 17, w: 100, align: "center" });
    // the pitch over time
    R.box(47, 224, 475, 103, "Tuner Background", { tone: -0.64 });
    R.box(47, 274, 475, 2, "Tuner Tick (Dim)");
    const trace = "M23 46 L233 46 M258 44 L273 48 L278 50 L345 51 M338 47 L475 45";
    R.svg(47, 224, 475, 103, `<path d="${trace}" fill="none" stroke-width="12" stroke-linecap="round" opacity="0.45" style="filter:blur(4px)" data-ks="Tuner In Tune"/><path d="${trace}" fill="none" stroke-width="3.5" stroke-linecap="round" data-ks="Tuner In Tune"/>`);
  });

  // ---------- Note FX Layer (collapsed: its chains as a list) ----------
  P.scenes.notefx = (H) => canvas(H, "notefx", 267, 348, (R) => {
    device(R, 8, 8, 250, 328, "NOTE FX LAYER", { cw: 267, ch: 348, selected: true, nameY: 175 });
    R.box(55, 12, 198, 320, "Grey 0");
    ["THRU", "Arpeggiator", "Note Echo"].forEach((t, i) => {
      const y = 13 + i * 41;
      R.box(56, y, 15, 40, "Note FX Chain " + (i + 1));
      R.box(72, y, 181, 40, "Grey 4");
      R.txt(79, y + 12, t, "Medium Light Text", { size: 17 });
      R.box(232, y + 10, 17, 19, "Grey 3", { b: "Grey 2", f: "Button", u: 1.5 });
    });
    R.txt(55, 142, "+", "Subtle Light Text", { size: 26, w: 198, align: "center" });
  });

  // ---------- The Grid ----------
  // module colours are the modules' own (by category), fixed
  const M = { env: "#53b994", phase: "#a075cc", osc: "#c53a4b", lfo: "#5bb9c5", val: "#c4845c" };
  P.scenes.grid = (H) => canvas(H, "grid", 2000, 780, (R) => {
    R.box(0, 0, 2000, 780, "The Grid (background)");
    R.txt(0, 9, "Poly Grid", "Medium Light Text", { size: 13, w: 2000, align: "center" });
    // the module palette: categories and modules
    const cats = [["I/O", "Display", "Phase", "Data"], ["Oscillator", "Random", "LFO", "Envelope"], ["Filter", "Shaper", "Delay/FX", "Mix"], ["Level", "Pitch", "Math", "Logic"]];
    cats.forEach((row, ry) => row.forEach((t, rx) => R.txt(5 + rx * 65, 33 + ry * 21.5, t, ry + rx === 0 ? "Accent (hitech)" : "Medium Light Text", { size: 12, w: 62, align: "center" })));
    R.box(5, 46, 62, 2, "Accent (hitech)");
    R.box(266, 30, 1, 82, "Grey 2");
    const tiles = [["Gate In", 308], ["Phase In", 359], ["Pitch In", 410], ["Velocity In", 465], ["Audio In", 545], ["Audio Out", 602], ["Gain In", 679], ["Pan In", 727],
      ["Pressure In", 784], ["Timbre In", 845], ["CC In", 920], ["CC Out", 968], ["Note In", 1039], ["Note Out", 1091], ["CV In", 1167], ["CV Out", 1216],
      ["CV Pitch In", 1272], ["CV Pitch Out", 1342], ["Audio Sidechain", 1447, 83], ["HW In", 1539, 83], ["HW Out", 1631, 83], ["Key On", 1723], ["Keys Held", 1777],
      ["Root Key", 1835], ["Transport Playing", 1911]];
    for (const [t, x, w = 40] of tiles) { R.box(x - w / 2, 45, w, 42, "Grey 3", { r: 3, cls: "pc-grad", tone: -0.04 }); R.txt(x - 60, 97, t, "Medium Light Text", { size: 11, w: 120, align: "center" }); }
    R.box(0, 114, 2000, 2, "The Grid (stroke)");
    // the canvas and its grid
    for (let x = 37; x < 2000; x += 66.3) R.box(Math.round(x), 116, 2, 664, "The Grid (stroke)");
    for (let y = 134; y < 780; y += 66.3) R.box(0, Math.round(y), 2000, 2, "The Grid (stroke)");
    // modules
    const mod = (x, y, w, h, title, c) => { R.box(x, y, w, h, "Grey 3", { r: 4 }); R.box(x, y, w, 15, "Grey 3", { r: "4px 4px 0 0", tone: -0.04 }); if (title) R.txt(x, y + 2, title, null, { fill: c, size: 11, w, align: "center" }); };
    const val = (x, y, t) => R.txt(x, y, t, null, { fill: M.val, size: 11 });
    for (const x0 of [438, 1299]) {
      mod(x0, 335, 195, 128, "ADSR", M.env);
      R.box(x0 + 17, 350, 166, 60, "Grey 3", { tone: -0.12, r: 2 });
      R.svg(x0 + 17, 350, 166, 60, `<path d="M8 50 L41 20 L58 4 L83 38 L108 50 L150 50" fill="none" stroke-width="1.5" stroke="${M.env}"/>`);
      ["A", "D", "S", "R"].forEach((t, i) => { knob(R, x0 + 42 + i * 37, 432, 13, [0.2, 0.35, 0.5, 0.3][i], { light: true, arc: true, arcFill: M.env }); R.txt(x0 + 32 + i * 37, 448, t, "Medium Light Text", { size: 11, w: 20, align: "center" }); });
    }
    mod(438, 467, 195, 64, "Phasor", M.phase); knob(R, 468, 514, 9, 0.5); val(497, 512, "1:1"); val(532, 512, "4.00  st"); val(578, 512, "± 0.00 Hz");
    mod(637, 467, 62, 64, "Sine", M.osc);
    R.svg(645, 485, 46, 30, `<path d="M2 15 C10 -5, 18 -5, 23 15 S 36 35, 44 15" fill="none" stroke-width="2" stroke="${M.osc}"/>`);
    mod(703, 467, 194, 130, "Phase-1", M.osc);
    knob(R, 733, 531, 9, 0.5); knob(R, 733, 564, 9, 0.6, { arc: true }); knob(R, 777, 531, 17, 0.4, { light: true }); knob(R, 866, 531, 17, 0.6, { light: true });
    R.txt(757, 552, "Shape", "Medium Light Text", { size: 11, w: 40, align: "center" });
    val(763, 578, "1:3"); val(793, 578, "-8.00  st"); val(842, 578, "± 0.00 Hz");
    mod(968, 335, 193, 128, "Triangle", M.osc);
    knob(R, 998, 399, 9, 0.5); knob(R, 998, 432, 9, 0.6, { arc: true }); knob(R, 1043, 398, 17, 0.5, { light: true }); knob(R, 1131, 398, 17, 0.55, { light: true });
    R.svg(1070, 384, 34, 28, `<path d="M1 27 L17 2 L33 27 Z" fill="none" stroke-width="1.5" stroke="${M.osc}"/>`);
    R.txt(1023, 418, "Skew", "Medium Light Text", { size: 11, w: 40, align: "center" }); R.txt(1111, 418, "Fold", "Medium Light Text", { size: 11, w: 40, align: "center" });
    val(1028, 446, "1:1"); val(1062, 446, "0.00  st"); val(1107, 446, "± 0.00 Hz");
    mod(1167, 335, 61, 62, "High-pass", M.osc); knob(R, 1197, 366, 10, 0.4, { light: true, arc: true, arcFill: M.osc }); val(1187, 381, "33.7 Hz");
    mod(1233, 335, 61, 62, "Attenuate", M.osc); knob(R, 1264, 366, 10, 0, { light: true }); val(1257, 381, "0.00 %");
    mod(1498, 335, 62, 62, null);
    mod(703, 601, 194, 128, "LFO", M.lfo);
    knob(R, 733, 664, 9, 0.5); knob(R, 733, 697, 9, 0.5); knob(R, 866, 663, 17, 0.36, { light: true });
    R.svg(770, 640, 64, 50, `<path d="M2 20 L12 4 L22 20 M48 4 V18 H58 V4 M2 46 L12 30 L22 46 M44 46 L50 30 L56 46 L62 32" fill="none" stroke-width="1.5" stroke="${M.lfo}"/>`);
    val(851, 682, "36.0 %"); val(739, 710, "13.00"); val(810, 710, "0 °");
    mod(902, 601, 61, 62, "Average", M.lfo); knob(R, 931, 631, 10, 0.5, { light: true, arc: true, arcFill: M.lfo }); val(920, 646, "10.3 ms");
    mod(968, 601, 61, 62, null);
    // cables, in the theme's connection colours
    const cable = (d, k) => R.svg(0, 0, 2000, 780, `<path d="${d}" fill="none" stroke-width="2" data-ks="${k}"/>`);
    cable("M624 432 L977 432", "Event connection in modular environment");
    cable("M624 432 C680 432, 650 564, 711 564", "Event connection in modular environment");
    cable("M624 498 L645 498", "Audio64 connection in modular environment");
    cable("M690 498 C705 498, 690 531, 711 531", "Audio connection in modular environment");
    cable("M889 498 C940 498, 930 399, 977 399", "Audio connection in modular environment");
    cable("M1155 366 L1175 366 M1220 366 L1241 366 M1286 366 L1307 366", "Audio connection in modular environment");
    cable("M889 631 L907 631 M955 631 L977 631", "Event connection in modular environment");
  });
})(window);
