/*
 * Designer: Themes: the Help page: what Framework: Interface's keys (keys.js ThemeKeys.iface), the frame styles and
 * Bitwig's Contrast settings (ThemeKeys.contrast) do, a section each. The Inspector says each key in a line and links to
 * its section; the picture shows the result. A key or style the picture can't show has a small diagram in the Inspector
 * instead: box diagrams drawn here, not pictures of Bitwig.
 *
 *   ThemeHelp.open(id)               opens the page, at the section with that id: a key's name, "frames", "contrast", "contrast.<row>"
 *   ThemeHelp.has(id)
 *   ThemeHelp.frame(style, values)   the theme's shape for a frame style
 *   ThemeHelp.outlines(values)       the bottom bar's buttons with and without outlines
 */
(function (root) {
  "use strict";
  const K = root.ThemeKeys;
  const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" })[c]);

  const part = (name, text) => `<h4>${name}</h4><p>${text}</p>`;
  const option = (o) => (o ? `<b>${esc(o.name)}</b> (${esc(o.choices)}). It is used instead of the theme's value while Appearance options is Custom.` : "No option: the theme's value applies at From theme and Custom alike.");

  /** The page: [{id, group, title, html}]. */
  const sections = [
    { id: "interface", group: "Interface", title: "The theme and the user's options", html: `
      <p>These keys go in the theme folder's <code>interface.properties</code>, beside its <code>.bte</code>. Framework: Interface reads them: they move Bitwig's bars and panels and reshape its frames.</p>
      <p>Every key has a matching option in <b>Settings &gt; Appearance</b>, except Main area outlines and the frame styles. The first option there, <b>Appearance options</b>, decides which wins:</p>
      <ul><li><b>From theme</b> (the default): the theme's values show, greyed out in Settings, and Bitwig's own where the theme sets nothing.</li>
      <li><b>Custom</b>: the user's options show, whatever the theme says. The keys with no option still come from the theme.</li></ul>
      <p>A mod that sets a key wins over the theme. A key left out of the theme is Bitwig's own.</p>` },
    ...K.iface.map((s) => ({ id: s.key, group: "Interface", title: s.label,
      html: `<p>${esc(s.what)}</p>${part("Values", esc(s.values))}${part("In Settings &gt; Appearance", option(s.option))}${part("When it changes", esc(s.change))}${part("Key", `<code>${esc(s.key)}</code>`)}` })),
    { id: "frames", group: "Interface", title: "Frame styles", html: `
      <p>A shape for one of Bitwig's frame styles: every frame Bitwig draws with that style, popups included. Corner roundness and Pill buttons apply on top.</p>
      ${part("Values", "The corner radius in interface units, and which corners are round (top-left, top-right, bottom-left, bottom-right) or none. Without corners the style keeps its own; a square style given a radius gets all four.")}
      ${part("In Settings &gt; Appearance", option(null))}${part("When it changes", "Bitwig redraws at once; the windows aren't rebuilt.")}${part("Keys", "<code>frame.&lt;style&gt;.radius</code>, <code>frame.&lt;style&gt;.corners</code>")}` },
    { id: "contrast", group: "Contrast", title: "Bitwig's Contrast settings", html: `
      <p>Bitwig's own settings, in <b>Settings &gt; User Interface &gt; Contrast</b>. The theme's go in <code>contrast.properties</code>. Choosing the theme writes the rows it sets to Bitwig and leaves the others as they are, whatever Appearance options says. Original writes Bitwig's defaults for all five.</p>
      <p>A change made on Bitwig's Contrast page stays until a theme that sets that row, or Original, is chosen. Bitwig keeps the values without Patchbay too.</p>
      <p>While you edit, each change shows in Bitwig at once. Revert, closing the editor or opening another theme puts Bitwig's values back; Save keeps them.</p>` },
    ...K.contrast.map((s) => ({ id: "contrast." + s.key, group: "Contrast", title: s.label,
      html: `<p>${esc(s.does)}</p>${part("Values", s.type === "colour" ? "Black or White. Bitwig's default: Black." : `${s.min} to ${s.max}, as Bitwig's slider. Bitwig's default: ${s.default}.`)}${part("Key", `<code>${esc(s.key)}</code>`)}` })),
  ];
  const has = (id) => sections.some((s) => s.id === id);

  function open(id) {
    root.EditorCore.openWindow({ title: "Help", cls: "te-help", draw(body) {
      const groups = [...new Set(sections.map((s) => s.group))];
      body.innerHTML = `<nav>${groups.map((g) => `<h3>${g}</h3>` + sections.filter((s) => s.group === g).map((s) => `<button data-to="${esc(s.id)}">${esc(s.title)}</button>`).join("")).join("")}</nav>
        <article tabindex="0" data-focus="home">${sections.map((s) => `<section data-id="${esc(s.id)}"><h3>${esc(s.title)}</h3>${s.html}</section>`).join("")}</article>`;
      const page = body.querySelector("article"), all = [...page.children], links = [...body.querySelectorAll("nav button")];
      const mark = (to) => links.forEach((b) => { const on = b.dataset.to === to; b.classList.toggle("on", on); if (on) b.scrollIntoView({ block: "nearest" }); });
      let sent = null; // where a link went: the last sections can't reach the top, so the one asked for stays marked
      const go = (to) => { const s = all.find((x) => x.dataset.id === to) || all[0]; page.scrollTop = s.offsetTop - page.offsetTop; mark(s.dataset.id); sent = page.scrollTop; };
      links.forEach((b) => b.addEventListener("click", () => go(b.dataset.to)));
      page.addEventListener("scroll", () => {
        if (sent !== null && Math.abs(page.scrollTop - sent) < 2) return;
        sent = null;
        mark((all.filter((s) => s.offsetTop - page.offsetTop <= page.scrollTop + 24).pop() || all[0]).dataset.id);
      });
      requestAnimationFrame(() => go(id));
    } });
  }

  // ---------- diagrams, for what the picture can't show ----------

  const figures = (list) => `<div class="ig-pair">${list.map(([inner, text]) => `<figure><div class="ig-fig">${inner}</div><figcaption>${text}</figcaption></figure>`).join("")}</div>`;

  function outlines(values) {
    const row = (on) => `<div class="ig-orow">${[1, 2, 3].map(() => `<span class="ig-obtn${on ? "" : " ig-off"}"></span>`).join("")}</div>`;
    const off = String((values || {})["outlines.footer"]).trim().toLowerCase() === "false";
    return figures([[row(!off), "This theme"], [row(true), "Bitwig's"]]);
  }

  function frame(style, values) {
    const v = values || {}, r = v["frame." + style + ".radius"], c = v["frame." + style + ".corners"];
    const round = c === undefined ? null : c.split(/\s*,\s*/), rad = r === undefined || isNaN(Number(r)) ? 4 : Math.max(0, Math.min(Number(r), 25));
    const at = (k) => (round === null || round.includes(k) ? rad : 0) + "px";
    return figures([[`<span class="ig-shape" style="border-radius:${["top-left", "top-right", "bottom-right", "bottom-left"].map(at).join(" ")}"></span>`, "This theme"]]);
  }

  root.ThemeHelp = { open, has, frame, outlines };
})(window);
