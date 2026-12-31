/*
 * picture/shapes.js against Framework: Interface's own code: the corner radius (Shapes.java), read from the framework's source and run here with the Java types taken out.
 *
 *   node test/shapes.js [the framework's src/bml/panels folder]
 */
"use strict";
const fs = require("fs"), path = require("path");
const S = require("../package/editor/picture/shapes.js");
const SRC = process.argv[2] || path.join(__dirname, "../../../BML/frameworks/panel-management-framework/src/bml/panels");
const read = (f) => fs.readFileSync(path.join(SRC, f), "utf8").replace(/\r\n/g, "\n");

/** A method of the Java source as a JavaScript function. */
function method(source, name, params) {
  const at = source.search(new RegExp(`static \\S+ ${name}\\(${params}`));
  if (at < 0) throw new Error("not in the framework's source: " + name);
  const end = source.indexOf("\n    }\n", at);
  return "function " + source.slice(at, end + 6).replace(/^static \S+ /, "")
    .replace(/new double\[\] \{([^}]*)\}/g, "[$1]").replace(/\((?:int|double|long)\) ?/g, "")
    .replace(/(^|[(,]\s*)(?:int|double|boolean|double\[\]) (?=\w+\s*[,)])/gm, "$1")
    .replace(/\b(?:int|double|boolean)(?:\[\])? (?=\w+\s*=)/g, "let ");
}
const constant = (source, name) => { const m = new RegExp(`\\b${name} = ([0-9.]+)`).exec(source); if (!m) throw new Error("no constant " + name); return `const ${name} = ${m[1]};`; };

const shapes = read("Shapes.java");
const pillRule = /if \((k\.pillMaxHeight\(\) > 0[^{]*)\) \{\s*double side = ([^;]*);[^\n]*\n\s*r = ([^;]*);/.exec(shapes);
if (!pillRule) throw new Error("the pill rule has another form now");
const java = new Function(`
  ${["CURVE_FULL", "CURVE_LEAST", "CAP_SHARE"].map((n) => constant(shapes, n)).join("\n")}
  ${method(shapes, "scaled", "double")}
  function radius(radius, width, height, k, scale) {
    const limit = Math.min(height / 2, width / 2);
    let r = scaled(radius, k.radiusScale(), scale, width, height);
    if (${pillRule[1]}) { const side = ${pillRule[2]}; r = ${pillRule[3]}; }
    return Math.min(r, limit);
  }
  return { radius };`)();

let wrong = 0, checked = 0;
const same = (a, b, what) => { checked++; if (!(Math.abs(a - b) < 1e-9) && ++wrong <= 10) console.log("differs", what, "framework", b, "picture", a); };

for (const r of [2.5, 4, 8, 16, 30]) for (const [w, h] of [[16, 16], [24, 17], [41, 37], [61, 24], [150, 20], [1533, 660], [9, 40]])
  for (const scale of [0, 0.25, 0.5, 1, 1.5, 2, 3, 10]) for (const pillMax of [0, 17, 20, 24, 40]) for (const pillRound of [0, 0.5, 0.8, 1]) {
    const k = { radiusScale: () => scale, pillMaxHeight: () => pillMax, pillRoundness: () => pillRound };
    const look = S.read({ "radius.scale": scale, "pill.max-height": pillMax, "pill.roundness": pillRound });
    same(S.radius(r, w, h, look), java.radius(r, w, h, k, 1), `radius ${r} in ${w} x ${h}, scale ${scale}, pill ${pillMax}/${pillRound}`);
  }

console.log(wrong ? `${wrong} of ${checked} differ` : `PASS: ${checked} checks`);
process.exit(wrong ? 1 : 0);
