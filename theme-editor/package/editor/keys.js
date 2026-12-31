/*
 * Themes: Theme Editor: what Framework: Themes and Framework: Interface read from a theme folder, as their
 * READMEs describe it. Names and meanings only; Bitwig's own colour names and values come from the running
 * Bitwig (or, opened without it, the shared editor core's default theme).
 */
(function (root) {
  "use strict";

  // Keys Framework: Themes adds to Bitwig's colour names (its README, "What a theme can set").
  const extra = [];
  const add = (group, about, ...names) => { for (const name of names) extra.push({ name, group, about }); };
  for (let i = 1; i <= 8; i++) add("EQ", "An EQ band's colour, by pitch (band 1 the lowest). With Gradient: false the curve uses EQ Curve Line instead.", "EQ Band " + i);
  add("EQ", "The EQ curve when Gradient is false.", "EQ Curve Line");
  for (let i = 1; i <= 8; i++) add("Note FX", "The colour of a Note FX container's chain, by position.", "Note FX Chain " + i);
  add("Devices", "The bodies of device knobs (and anything else Bitwig styles \"Same as background\"). A value with no alpha keeps Bitwig's own.", "Knob Body");
  add("Devices", "The tint of deactivated and bypassed devices, deactivated tracks' headers and their clips, as strongly as its alpha says. #26262680 means Bitwig's own tint.", "Deactivated Overlay");
  add("Timeline", "An arranger timeline colour, which Bitwig 6 otherwise takes from Grey 2.", "Top Level Timeline Background", "Irrelevant Timeline Background", "Timeline Background Pattern");
  add("Timeline", "An arranger timeline colour (otherwise Grey 2), and the arranger's background in place of Bitwig's blend from Grey 2 to Grey 4. #262626 keeps Bitwig's blend.", "Dark Timeline Background", "Light Timeline Background");
  add("Timeline", "The timeline's grid lines (otherwise Grid Line (Primary) / (Secondary)), and the arranger's lane and ruler lines. #000000 and #00000050 keep Bitwig's lines.", "Timeline Primary Grid", "Timeline Secondary Grid");
  add("Dynamics", "The Dynamics device's display.", "Dynamics Background", "Dynamics Grid Line", "Dynamics Center Line", "Dynamics Input Line", "Dynamics Meter Line");
  add("Tuner", "The Tuner's display (Bitwig 6.1 and later). A Tuner already showing keeps its colours until it is added again or Bitwig restarts.", "Tuner Background", "Tuner Tick (Dim)", "Tuner Tick (Bright)", "Tuner In Tune", "Tuner Close", "Tuner Far");
  add("Keyboards", "The piano roll keyboard's keys; the black keys' colour also draws the lines between white keys.", "Piano Roll White Key", "Piano Roll Black Key");
  add("Keyboards", "The Sampler keyboard's keys: inside a key zone (Active), outside one (Inactive), and held (Pressed; without it, Active).",
    "Sampler White Key (Active)", "Sampler White Key (Inactive)", "Sampler White Key (Pressed)", "Sampler Black Key (Active)", "Sampler Black Key (Inactive)", "Sampler Black Key (Pressed)");
  add("Keyboards", "The Sampler keyboard's octave labels.", "Sampler Octave Text");

  // Bitwig colours that a key of Themes' also changes (shown as notes on Bitwig's own names).
  const alsoDoes = {
    "Grey 4": "Also scenes without a colour of their own.",
    "Accent (hitech)": "Also the bar above the arranger's track headers.",
    "Display Background": "On a device panel's control, a value with no alpha counts as not set.",
    "Knob Value Background": "On a device panel's control, a value with no alpha counts as not set.",
    "Button background": "On a device panel's control, a value with no alpha counts as not set.",
  };

  // Bitwig 4 and 5 names Themes translates when it reads a theme (Bitwig Theme Editor 2.4.0's table).
  const oldNames = {
    "On": "Accent (default)", "Hitech on": "Accent (hitech)", "Hole (dark)": "Grey 0", "Hole (medium)": "Grey 3",
    "Panel body": "Grey 5", "Selected Panel body": "Grey 6", "Active Panel stroke": "Panel Stroke (focused)",
    "Selection": "White Selection", "Standby selection": "White Selection (standby)",
    "Timeline Header Primary Grid": "Grid Line (Primary)", "Timeline Header Secondary Grid": "Grid Line (Secondary)",
  };
  // Old names that are still keys of their own (the timeline area keys).
  const oldAndOwn = new Set(["Dark Timeline Background", "Light Timeline Background", "Timeline Primary Grid", "Timeline Secondary Grid"]);

  // What a key falls back to when the theme leaves it out (for drawing it).
  const fallsBackTo = {
    "Top Level Timeline Background": "Grey 2", "Dark Timeline Background": "Grey 2", "Light Timeline Background": "Grey 2",
    "Irrelevant Timeline Background": "Grey 2", "Timeline Background Pattern": "Grey 2",
    "Timeline Primary Grid": "Grid Line (Primary)", "Timeline Secondary Grid": "Grid Line (Secondary)",
  };

  // Framework: Interface's interface.properties keys (its README, "The theme's interface.properties"). For each: what it
  // changes, its values and Bitwig's own, the Settings > Appearance option that stands in for it while Appearance
  // options is Custom (none: the theme's value applies either way), and whether a change rebuilds Bitwig's windows. short:
  // what it changes in a line, for the Inspector; the rest is the Help page's (help.js).
  const SIDES_REBUILD = "A change rebuilds Bitwig's windows (a short flicker, as when a display profile is chosen), and open plug-in windows close and open again.";
  const side = (key, label, bitwig, short, what) => ({ key, label, short, type: "side", bitwig, what,
    values: "left or right. Bitwig's: " + bitwig + ".", option: { name: label, choices: "Left, Right" }, change: SIDES_REBUILD });
  const iface = [
    { key: "bars", short: "The order of the window's three rows: transport bar, panels, bottom bar.", label: "Bar order", type: "bars", bitwig: "header, main, footer",
      what: "The top-to-bottom order of each window's three rows: the transport bar, the panels between them, and the bottom bar (the one with ARRANGE / MIX / EDIT).",
      values: "The three words header (the transport bar), main (the panels) and footer (the bottom bar), in the order wanted, separated by commas. Bitwig's: header, main, footer: the transport at the top, the bottom bar at the bottom.",
      option: { name: "Transport, Status bar and Transport / status bar order", choices: "Top or Bottom for each bar; Original or Flipped when both are on the same side" },
      change: "A change rebuilds Bitwig's windows (a short flicker). The touch layout, where the status bar is a side column, keeps Bitwig's order." },
    side("sides.track-headers", "Track headers side", "left",
      "The side of the Arranger the track headers are on.",
      "Which side of the Arranger the track headers are on. On the right they sit at the window's right edge, and the clip launcher and timeline mirror around them."),
    side("sides.track-controls", "Track controls side", "right",
      "Which side of a track's name its meter and Arm, Solo and Mute buttons are on.",
      "Where each track header's controls are. On the left, the meter and the Arm, Solo and Mute buttons (over the volume) come before the track's name."),
    side("sides.track-colour-bar", "Track colour bar side", "left",
      "Which end of each track header has the track's colour.",
      "Which end of each track header the track's colour bar is on. On the right it comes after the header, and a group's nesting strip after its tracks."),
    side("sides.inspector", "Inspector side", "left",
      "The side of the window the Inspector is on.",
      "Which side of the window the Inspector is on, with its buttons at that end of the bottom bar. With the Browser panel on the same side, the Inspector is the outer one. Where the Inspector is a tab of the Browser panel (Single Small Monitor, Tablet, some windows of the multi-monitor profiles), it follows the Browser panel's side instead."),
    side("sides.browser", "Browser panel side", "right",
      "The side of the window the Browser panel is on.",
      "Which side of the window the Browser panel is on (the panel with the Browser, Project, Studio I/O and Mappings tabs), with its buttons at that end of the bottom bar. With the Inspector on the same side, the Browser panel is the inner one."),
    { key: "radius.scale", short: "How round every rounded corner is. Square frames stay square.", label: "Corner roundness", type: "number", min: 0, max: 3, step: 0.25, unit: "× Bitwig's radii", bitwig: "1",
      what: "How round every rounded corner in Bitwig is: panels, track headers, buttons, fields, dialogs. Square frames stay square, and menus and other popups keep Bitwig's own corners.",
      values: "A multiple of Bitwig's own radii, 0 to 3: 0 is square, 1 is Bitwig's, 2 twice as round. A corner is never rounder than half its frame's height or width. Bitwig's: 1.",
      option: { name: "Corner roundness", choices: "Square, 50%, 100%, 150%, 200%, 300% (0, 0.5, 1, 1.5, 2, 3)" },
      change: "Bitwig redraws at once; the windows aren't rebuilt." },
    { key: "pill.max-height", short: "Rounded buttons, fields and frames up to this height get round ends. 0 is off.", label: "Pill buttons up to", type: "number", min: 0, max: 64, step: 1, unit: "units", bitwig: "0",
      what: "Turns short rounded frames into pills, round at both ends: every rounded button, field and frame no taller than this height. Taller frames keep their corners.",
      values: "A height in interface units (pixels at 100% scale); 0 turns pills off. Bitwig's: 0, no pills.",
      option: { name: "Pill buttons", choices: "Off, Up to 16, Up to 20, Up to 24, Up to 32" },
      change: "Bitwig redraws at once; the windows aren't rebuilt." },
    { key: "pill.roundness", short: "How round the pills' ends are. It needs Pill buttons.", label: "Pill roundness", type: "number", min: 0, max: 1, step: 0.05, bitwig: "0.8",
      what: "How round the pills' ends are: a pill's corner radius is half its height times this. It only shows when Pill buttons is on.",
      values: "0 to 1: 1 is fully round ends, 0.5 half as round. Bitwig has no pills; Interface's default is 0.8.",
      option: { name: "Pill roundness", choices: "25%, 50%, 75%, Full (0.25, 0.5, 0.75, 1)" },
      change: "Bitwig redraws at once; the windows aren't rebuilt." },
    { key: "outlines.header", short: "The outlines of the buttons and frames in the transport bar.", label: "Transport bar outlines", type: "bool", bitwig: "true",
      what: "The outlines of the buttons and frames in the transport bar's row of each window, wherever the bar order puts it. false leaves the outlines out; their fill stays.",
      values: "true (outlines drawn) or false. Bitwig's: true.",
      option: { name: "Transport bar outlines", choices: "Off, On" },
      change: "Bitwig redraws at once; the windows aren't rebuilt." },
    { key: "outlines.main", short: "The outlines of the panels, devices and buttons between the two bars.", label: "Main area outlines", type: "bool", bitwig: "true",
      what: "The outlines of the frames in the main row of each window, between the two bars: panels, track headers, devices and their buttons. false leaves the outlines out; their fill stays.",
      values: "true (outlines drawn) or false. Bitwig's: true.",
      option: null,
      change: "Bitwig redraws at once; the windows aren't rebuilt." },
    { key: "outlines.footer", short: "The outlines of the buttons in the bottom bar.", label: "Bottom bar outlines", type: "bool", bitwig: "true",
      what: "The outlines of the buttons in the bottom bar's row of each window (ARRANGE / MIX / EDIT and the panel buttons), wherever the bar order puts it. false leaves the outlines out; their fill stays.",
      values: "true (outlines drawn) or false. Bitwig's: true.",
      option: { name: "Bottom bar outlines", choices: "Off, On" },
      change: "Bitwig redraws at once; the windows aren't rebuilt." },
  ];
  // Bitwig 6.1.4's frame styles (Interface's README), less the menus' (Menu, Selected and Unselected menu item): menus keep Bitwig's look.
  const frameStyles = ["Time Selection Standby Stroke", "Dialog", "Dialog (focused)", "Main panel", "Side panel", "Main panel (focused)",
    "Main panel (without stroke)", "Panel Body", "Rounded (Large)", "Dark Rounded Frame", "Track Header", "Track Group Header", "Panel Sink",
    "Button", "Pressed Button", "Rounder Button", "Pressed Rounder Button", "View Button", "Pressed View Button",
    "Circular outlined and embossed", "Underline Button", "Underline button (pressed)", "Underline button (selected)", "Text entry",
    "Display Frame", "Transparent Border", "Slider", "Scrollbar handle",
    "Scrollbar sink", "Tooltip Stroke", "Rectangular", "Circular", "Rounded", "Rounded (dark stroke)", "Rounded (Inner)", "Pill",
    "Module Palette", "Strokeless Button", "Action button", "Inspector Section", "Popup insert (inner)", "Popup insert (outer)",
    "Activation Status Red", "Activation Status Yellow", "Activation Status Green", "Toolbar button"];
  const corners = ["top-left", "top-right", "bottom-left", "bottom-right"];

  // Bitwig's Contrast rows (Settings > User Interface > Contrast), in its order, as contrast.properties names them; defaults are
  // Bitwig's own (the same on 6.0 to 6.1.10). The running Bitwig's list (api/contrast) replaces this one. does: what it
  // changes, for Help; short: the same in a line, for the Inspector; where: "timeline" when it is only that.
  const contrast = [
    { key: "midtones", short: "Every colour but pure black and white, lighter or darker. Text keeps its colours.", label: "Midtones", type: "number", default: 50, min: 0, max: 100, does: "Makes every colour but pure black and white lighter (above 50) or darker (below), mid greys the most. Text keeps its colours." },
    { key: "black_level", short: "Lifts black to a dark grey, or cuts the darkest greys to black. Text keeps its colours.", label: "Black level", type: "number", default: 50, min: 0, max: 100, does: "Lifts black to a dark grey (above 50), or cuts the darkest greys to black (below). Text keeps its colours." },
    { key: "timeline_background", short: "The timeline behind the clips, from Grey 2 to Grey 4.", label: "Timeline Background", type: "number", default: 0, min: 0, max: 100, where: "timeline", does: "The timeline behind the clips: Grey 2 at 0, Grey 3 at 50 and Grey 4 at 100, with steps between them." },
    { key: "beat_grid_colour", short: "The colour of the beat lines on the timeline.", label: "Beat Grid Color", type: "colour", default: "black", where: "timeline", does: "The beat lines on the timeline. Those over clips are always black." },
    { key: "beat_grid_lines", short: "How strong the beat lines are. 0 hides them.", label: "Beat Grid Lines", type: "number", default: 50, min: 0, max: 100, where: "timeline", does: "How strong the beat lines are; 0 hides them. Those over clips reach their full strength at 50." },
  ];

  // The font families a theme can change, by fonts.properties' names, with Bitwig's own file for each (Framework: Themes'
  // ThemeFonts) and a sample of the text it is used for. css: for a page that can't read Bitwig's own.
  const fonts = [
    { name: "Light", used: "light text", own: "Lato Light", file: "Lato-Light.ttf", css: "Lato, sans-serif", sample: "Phase-4  Polymer  Sampler" },
    { name: "Regular", used: "most text", own: "Lato Regular", file: "Lato-Regular.ttf", css: "Lato, sans-serif", sample: "Cutoff 1.20 kHz  Resonance 35 %  Drums" },
    { name: "Medium", used: "medium-weight labels", own: "Lato Medium", file: "Lato-Medium.ttf", css: "Lato, sans-serif", sample: "Arrange  Mix  Edit  Inspector" },
    { name: "Semibold", used: "bold text", own: "Lato Semibold", file: "Lato-Semibold.ttf", css: "Lato, sans-serif", sample: "EQ+  Dynamics  Instrument Layer" },
    { name: "Italic", used: "italic text", own: "Lato Italic", file: "Lato-Italic.ttf", css: "Lato, sans-serif", sample: "No device selected" },
    { name: "Numbers", used: "the beat grid and other numbers", own: "CP Mono", file: "CPMono_v07_Plain.otf", css: "monospace", sample: "17.3.2.00  120.00  -6.0 dB" },
    { name: "Code", used: "the console and code", own: "Source Code Pro", file: "SourceCodePro-Regular.ttf", css: "monospace", sample: "println(\"tempo: \" + bpm);" },
  ];

  root.ThemeKeys = { extra, alsoDoes, oldNames, oldAndOwn, fallsBackTo, iface, frameStyles, corners, contrast, fonts };
})(window);
