/*
 * Themes: Theme Editor: the theme's files as text. Each writer keeps the file as its author wrote it (comments,
 * order, line endings, other lines) and changes only the lines whose value changed: a changed value is
 * replaced in its line, a removed key's line goes, and a new key is added at the end.
 *
 *   ThemeFiles.bte.read(text)              {colours: {name: hex}, gradient: true | false | null, invalid: [{line, text}], json}
 *   ThemeFiles.bte.write(text, colours, gradient)
 *   ThemeFiles.props.read(text)            {values: {key: value}}
 *   ThemeFiles.props.write(text, values)
 */
(function (root) {
  "use strict";
  const F = root.ThemeFormat; // Polarity's colour parsing (vendor/polarity/theme-format.js)

  const split = (text) => String(text || "").replace(/^\uFEFF/, "").split(/(\r\n|\n|\r)/); // lines at even indexes, endings at odd
  const eol = (parts) => parts.find((p, i) => i % 2 === 1) || "\n";
  const join = (parts) => parts.join("");

  // ---------- .bte ----------

  // As Framework: Themes reads a line: "name: #hex  // comment" or "Gradient: true|false"; anything else is left alone.
  const BTE_LINE = /^(\s*([^/:][^:]*?)\s*:\s*)(#[0-9A-Fa-f]{3,8}|0x[0-9A-Fa-f]{3,8})(\s*(?:\/\/.*)?)$/;
  const BTE_GRADIENT = /^(\s*Gradient\s*:\s*)(true|false)(\s*(?:\/\/.*)?)$/i;

  /** A hex as the editor keeps it (#RRGGBB or #RRGGBBAA, upper case), or null. */
  function norm(hex) {
    try { return F.toHex(F.parseColor(hex)); } catch (e) { return null; }
  }

  function readBte(text) {
    const src = String(text || "");
    if (/^\s*[\[{]/.test(src)) return readJson(src);
    const parts = split(src), colours = {}, invalid = [];
    let gradient = null;
    for (let i = 0; i < parts.length; i += 2) {
      const line = parts[i];
      let m = BTE_GRADIENT.exec(line);
      if (m) { gradient = m[2].toLowerCase() === "true"; continue; }
      m = BTE_LINE.exec(line);
      if (m) {
        const hex = norm(m[3]);
        if (hex) colours[m[2].trim()] = hex;
        else invalid.push({ line: i / 2 + 1, text: line.trim() });
      } else if (/^\s*[^/\s][^:]*:\s*(#|0x)/i.test(line)) invalid.push({ line: i / 2 + 1, text: line.trim() });
    }
    return { colours, gradient, invalid, json: false };
  }

  /** A Bitwig 4/5 JSON theme (Bitwig Theme Editor's older format): its colours, flattened; saved as .bte. */
  function readJson(src) {
    const doc = F.parseTheme(src, "theme.json"); // throws with a message on bad JSON
    const colours = {};
    for (const e of doc.entries) colours[e.name] = F.toHex(e.color);
    const g = doc.settings.find((s) => s.name === "Gradient");
    return { colours, gradient: g ? g.value : null, invalid: [], json: true };
  }

  function writeBte(text, colours, gradient) {
    const src = /^\s*[\[{]/.test(String(text || "")) ? "" : String(text || ""); // a JSON theme is written anew as .bte
    const parts = split(src), nl = eol(parts), seen = new Set();
    let gradientDone = false;
    const out = [];
    for (let i = 0; i < parts.length; i += 2) {
      const line = parts[i], ending = parts[i + 1];
      let m = BTE_GRADIENT.exec(line);
      if (m) {
        if (gradient === null || gradient === undefined || gradientDone) { continue; }
        gradientDone = true;
        out.push(m[2].toLowerCase() === String(gradient) ? line : m[1] + String(gradient) + m[3], ending);
        continue;
      }
      m = BTE_LINE.exec(line);
      if (m) {
        const name = m[2].trim();
        if (!Object.prototype.hasOwnProperty.call(colours, name)) continue; // unset: the line goes
        seen.add(name);
        const want = colours[name];
        out.push(norm(m[3]) === want ? line : m[1] + want + m[4], ending);
        continue;
      }
      out.push(line, ending);
    }
    // drop the trailing empty line split() leaves after a final line ending, then add what is new
    while (out.length >= 2 && out[out.length - 2] === "" && out[out.length - 1] === undefined) out.splice(-2, 2);
    let body = join(out.filter((p) => p !== undefined));
    const extra = [];
    if (!gradientDone && gradient !== null && gradient !== undefined) extra.push("Gradient: " + gradient);
    for (const name of Object.keys(colours)) if (!seen.has(name)) extra.push(name + ": " + colours[name]);
    if (extra.length) {
      if (body && !/(\r\n|\n|\r)$/.test(body)) body += nl;
      body += extra.join(nl) + nl;
    }
    return body;
  }

  // ---------- .properties (interface.properties) ----------

  // Java properties, one key per line: "key = value", "key: value" or "key value"; spaces in a key written "\ ".
  function unescapeKey(k) { return k.replace(/\\(.)/g, "$1"); }
  function escapeKey(k) { return k.replace(/([ :=\\#!])/g, "\\$1"); }
  function parseLine(line) {
    if (/^\s*([#!]|$)/.test(line)) return null;
    const m = /^(\s*)((?:\\.|[^\s:=\\])+)(\s*[:=]\s*|\s+)(.*)$/.exec(line);
    if (!m || /\\$/.test(line)) return null; // continuation lines are kept as they are
    return { indent: m[1], key: unescapeKey(m[2]), raw: m[2], sep: m[3], value: m[4].trim() };
  }

  function readProps(text) {
    const parts = split(text), values = {};
    for (let i = 0; i < parts.length; i += 2) {
      const p = parseLine(parts[i]);
      if (p) values[p.key] = p.value;
    }
    return { values };
  }

  function writeProps(text, values) {
    const parts = split(text || ""), nl = eol(parts), seen = new Set(), out = [];
    for (let i = 0; i < parts.length; i += 2) {
      const line = parts[i], ending = parts[i + 1], p = parseLine(line);
      if (p) {
        if (!Object.prototype.hasOwnProperty.call(values, p.key) || seen.has(p.key)) continue;
        seen.add(p.key);
        out.push(p.value === values[p.key] ? line : p.indent + p.raw + p.sep + values[p.key], ending);
        continue;
      }
      out.push(line, ending);
    }
    while (out.length >= 2 && out[out.length - 2] === "" && out[out.length - 1] === undefined) out.splice(-2, 2);
    let body = join(out.filter((p) => p !== undefined));
    const extra = Object.keys(values).filter((k) => !seen.has(k)).map((k) => escapeKey(k) + " = " + values[k]);
    if (extra.length) {
      if (body && !/(\r\n|\n|\r)$/.test(body)) body += nl;
      body += extra.join(nl) + nl;
    }
    return body;
  }

  root.ThemeFiles = {
    norm,
    bte: { read: readBte, write: writeBte },
    props: { read: readProps, write: writeProps },
  };
})(window);
