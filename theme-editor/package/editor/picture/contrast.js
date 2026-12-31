/*
 * Designer: Themes: what Bitwig's Contrast settings (Settings > User Interface > Contrast) do to the picture. Worked out
 * from how Bitwig 6.1 behaves and written for this editor; test/contrast.js checks it against colours Bitwig 6.1.10 drew.
 * A theme's colour goes through these in order:
 *
 *   Timeline Background  the timeline behind the clips: Grey 2 at 0, Grey 3 at 50, Grey 4 at 100, and between them
 *   Midtones             every shape, line and gradient, red, green and blue each: lighter above 50, darker below, most
 *   Black level          in the middle; then black is lifted (above 50) or cut (below). Text and images keep their colours
 *   Beat Grid Color      the timeline's beat lines: black or white
 *   Beat Grid Lines      their strength: at 100 a line every four bars is solid, a bar's is 85 % of that, a beat's 45 %.
 *                        Lines over clips are always black, and reach their full strength at 50
 *
 * A colour here is [red, green, blue, alpha], 0 to 255 and alpha 0 to 1.
 */
(function (root) {
  "use strict";
  const defaults = { midtones: 50, black_level: 50, timeline_background: 0, beat_grid_colour: "black", beat_grid_lines: 50 };
  const clamp = (x, lo, hi) => Math.min(hi, Math.max(lo, x));
  const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
  /** Bitwig keeps a colour it mixed as whole numbers, rounded down. */
  const whole = (c) => [Math.floor(c[0] + 1e-3), Math.floor(c[1] + 1e-3), Math.floor(c[2] + 1e-3), Math.floor(c[3] * 255 + 1e-3) / 255];

  /** A row's value as Framework: Themes reads it: a whole number from 0 to 100, "black" or "white"; undefined when it isn't one. */
  function read(key, value) {
    const v = value === undefined || value === null ? "" : String(value).trim().toLowerCase();
    if (key === "beat_grid_colour") return v === "black" || v === "white" ? v : undefined;
    return v === "" || isNaN(Number(v)) ? undefined : clamp(Math.round(Number(v)), 0, 100);
  }

  /** Midtones and Black level on a colour. */
  function shape(c, set) {
    const m = (50 - set.midtones) / 100, b = (set.black_level - 50) / 1000;
    if (!m && !b) return c;
    const one = (v) => { const x = v / 255; return Math.round(clamp(b + (1 - b) * (x + m * x * (x - 1)), 0, 1) * 255); };
    return [one(c[0]), one(c[1]), one(c[2]), c[3]];
  }

  /** The timeline behind the clips, from the theme's Grey 2, 3 and 4. */
  function timeline(grey2, grey3, grey4, set) {
    const t = set.timeline_background;
    return whole(t > 50 ? mix(grey3, grey4, (t - 50) / 50) : mix(grey2, grey3, t / 50));
  }
  /** The colour names the timeline is made of, the one with the larger part first. */
  function timelineNames(set) {
    const t = set.timeline_background, pair = t > 50 ? ["Grey 3", "Grey 4"] : ["Grey 2", "Grey 3"], f = (t > 50 ? t - 50 : t) / 50;
    return f === 0 ? [pair[0]] : f === 1 ? [pair[1]] : f >= 0.5 ? pair.reverse() : pair;
  }

  /** A beat line on the timeline. weight: 1 every four bars, 0.85 a bar, 0.45 a beat. */
  const line = (weight, set) => whole((set.beat_grid_colour === "white" ? [255, 255, 255] : [0, 0, 0]).concat(set.beat_grid_lines / 100 * weight));
  /** A beat line over a clip in the arranger. */
  const clipLine = (weight, set) => whole([0, 0, 0, Math.min(1, set.beat_grid_lines / 50) * 0.4 * weight]);

  /** What Bitwig lays over the arranger outside the loop: the timeline's colour, much darker (its Oklab lightness 0.3 lower), at 15 %. */
  function outside(lane) {
    const [r, g, b] = lane.map((v) => Math.pow(v / 255, 2.2));
    const l = Math.cbrt(0.4122 * r + 0.5363 * g + 0.0514 * b), m = Math.cbrt(0.2119 * r + 0.6807 * g + 0.1074 * b), s = Math.cbrt(0.0883 * r + 0.2817 * g + 0.63 * b);
    const L = clamp(0.2105 * l + 0.7936 * m - 0.0041 * s - 0.3, 0, 1), A = 1.978 * l - 2.4286 * m + 0.4506 * s, B = 0.0259 * l + 0.7828 * m - 0.8087 * s;
    const l3 = (L + 0.3963 * A + 0.2158 * B) ** 3, m3 = (L - 0.1056 * A - 0.0639 * B) ** 3, s3 = (L - 0.0895 * A - 1.2915 * B) ** 3;
    const back = (x) => Math.pow(clamp(x, 0, 1), 1 / 2.2) * 255;
    return whole([back(4.0767 * l3 - 3.3077 * m3 + 0.231 * s3), back(-1.2684 * l3 + 2.6098 * m3 - 0.3413 * s3), back(-0.0042 * l3 - 0.7034 * m3 + 1.7076 * s3), 0.15]);
  }

  root.ThemePictureContrast = { defaults, read, shape, timeline, timelineNames, line, clipLine, outside };
  if (typeof module !== "undefined") module.exports = root.ThemePictureContrast;
})(typeof window !== "undefined" ? window : globalThis);
