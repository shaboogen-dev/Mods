/*
 * Themes: Theme Editor: the picture's areas. Each area of the picture of Bitwig's window, the scene it is in, and
 * every colour name that belongs to it, the ones it draws first. A colour's area is the first that lists it.
 * Every colour name Bitwig 6.1.4 has and every key Framework: Themes adds is in an area (picture.test.js checks);
 * a name only another Bitwig has goes to "Other colours".
 */
(function (root) {
  "use strict";

  // a scene with `list` isn't drawn: its colours are listed. `includes`: the scenes a drawn scene shows as well.
  // `chips`: a drawn scene that lists the colours of its areas it doesn't draw under it.
  const scenes = [
    { id: "arrange", title: "Arrange" },
    { id: "menu", title: "Menu" },
    { id: "dialog", title: "Dialog" },
    { id: "eq", title: "EQ+", chips: true },
    { id: "dynamics", title: "Dynamics", chips: true },
    { id: "tuner", title: "Tuner", chips: true },
    { id: "notefx", title: "Note FX Layer", chips: true },
    { id: "grid", title: "The Grid", chips: true },
    { id: "editors", title: "Editors and Commander", list: true },
  ];

  const range = (prefix, n) => Array.from({ length: n }, (_, i) => prefix + (i + 1));

  const areas = [
    // ---------- Arrange ----------
    { id: "title", scene: "arrange", title: "Title bar", keys: ["Grey 0", "Accent (hitech)", "Color of unselected tabs", "Color of stroke between tabs",
      "Close button mouse over background", "Close button pressed background",
      "Bitwig Red", "Bitwig Mint", "Bitwig Producer", "Bitwig Essentials", "Bitwig 8-Track", "Bitwig 16-Track", "Bitwig CI"] },
    { id: "transport", scene: "arrange", title: "Transport bar", keys: ["Window background", "Button background", "Button stroke", "Pressed button background",
      "Light Text", "Normal Toggle Icon", "Mouse Over Toggle Icon", "Active Toggle Icon (Playing)", "Pressed Toggle Icon",
      "Normal Inverted Toggle Icon", "Mouse Over Inverted Toggle Icon", "Active Inverted Toggle Icon (Playing)", "Pressed Inverted Toggle Icon",
      "Record button color", "Record text color", "Record button glow color", "Automation button glow color", "Implicit On (subtle)",
      "Display Background", "Display Stroke", "Meter Hitech", "Meter Hitech Background", "Field background", "Number field bar background", "User input text",
      "Timeline edit tool chooser background", "Selected borderless button background", "Pressed borderless button background", "Inverted Selected Borderless Button background",
      "Abstract Button Stroke", "Abstract Button Selected Background", "Abstract Button Unselected Background", "Abstract Button Pressed Background"] },
    { id: "inspector", scene: "arrange", title: "Inspector", keys: ["Grey 5", "Panel Stroke (focused)", "Shadow", "Dark Panel Sub-frame Fill", "Dark Panel Sub-frame Stroke",
      "Light Separator Line", "Default text", "Subtle Light Text", "Subtler Light Text", "Medium Light Text", "Lighter Text", "Brighter",
      "Checkbox background", "Slider background", "Accent (default)", "Link Text", "Link Text Rollover", "Error Text", "Color bar button fill color",
      "Transparent", "Black", "White"] },
    { id: "headers", scene: "arrange", title: "Track headers", keys: ["Grey 6", "Grey 3", "Dark Text", "Subtle Dark Text",
      "Panel Red", "Panel Orange", "Panel Yellow", "Panel Lime", "Panel Green", "Panel Mint", "Panel Turquoise", "Panel Blue", "Panel Purple",
      "Meter Normal", "Meter Yellow", "Meter Red", "Meter Clipping", "Meter Muted", "Muted by Audition", "Monitoring buttons color", "Record button color implicit",
      "Send (pre) value color", "Send (post) value color", "Dark offset for automation/channel bar", "Light offset for automation/channel bar",
      "Automation Chooser Background", "Track Automation Button Color", "Clip Automation Button Color",
      "Unselected Filled Automation Type Icon", "Unselected Empty Automation Type Icon"] },
    { id: "deactivated", scene: "arrange", title: "Deactivated track", keys: ["Deactivated Overlay"] },
    { id: "launcher", scene: "arrange", title: "Clip launcher and scenes", keys: ["Grey 4", "Launcher Mapping Indication"] },
    { id: "ruler", scene: "arrange", title: "Timeline header (ruler)", keys: ["Grey 1", "Timeline Header Background Pattern", "Grid Line (Primary)", "Grid Line (Secondary)",
      "Header Loop Region Background", "Loop Region Fill", "Loop Region Stroke", "Loop Region Selected Fill", "Loop Region Selected Stroke", "Loop Region Background",
      "Timeline Header Cue Marker", "Timeline Header Tooltip Background", "Timeline Header Tooltip Text",
      "Header Time Selection Fill", "Header Time Selection Stroke", "Header Time Selection Standby Fill", "Header Time Selection Standby Stroke",
      "Header Time Selection Across All Lanes Fill", "Header Time Selection Across All Lanes Stroke", "Header Time Selection Cursor Stroke", "Header Time Selection Standby Cursor Stroke",
      "Insert preview time"] },
    { id: "lanes", scene: "arrange", title: "Arranger timeline", keys: ["Top Level Timeline Background", "Dark Timeline Background", "Light Timeline Background",
      "Irrelevant Timeline Background", "Timeline Background Pattern", "Timeline Primary Grid", "Timeline Secondary Grid", "Grey 2",
      "Time Selection Fill", "Time Selection Stroke", "Time Selection Cursor Stroke", "Time Selection Implicit Fill",
      "Time Selection Not Selected Fill", "Time Selection Not Selected Stroke", "Time Selection Standby Fill", "Time Selection Standby Stroke",
      "Time Selection Standby Cursor Stroke", "Time Selection Inactive Fill", "Time Selection Inactive Stroke",
      "Time Selection Across All Lanes Fill", "Time Selection Across All Lanes Stroke",
      "Timeline Cue Marker", "Timeline Tooltip Background", "Timeline Tooltip Text", "Drop Indicator"] },
    { id: "clips", scene: "arrange", title: "Clips", keys: ["White Selection", "White Selection (standby)",
      "Audio Event Background", "Audio Event Waveform", "Audio Event Boundary", "Comp fill",
      "Clip Content Automation Stroke Color", "Clip Content Automation Fill Color", "Note Expression Color", "Clip Expression Background Color"] },
    { id: "automation", scene: "arrange", title: "Automation lane", keys: ["Automation Color", "User Automation Override Color", "Arranger Automation Curve Fill Color"] },
    { id: "browser", scene: "arrange", title: "Browser panel", keys: ["Tree Item Background", "Selected Tree Item Background", "Selected Tree Item Background (standby)", "Tree Separator",
      "Button in tree background", "View button background", "Pressed view button background",
      "Dark tree background (selected)", "Dark tree selection frame", "Dark tree background (standby selected)", "Dark tree separator", "Dark tree text", "Dark tree text (selected)",
      "Dark tree hover background change", "Frame color of selection cursor in the tree.", "Frame color of selection cursor in the tree. (standby)",
      "List Item Background", "List Separator", "Hitcount background", "Hitcount text color", "Icon Frame", "Selected Dashboard Tree",
      "Found file icon", "Found file text", "Missing file icon", "Missing file text", "External file icon", "External file text", "Plugin missing",
      "Scrollbar", "Scrollbar background", "Modern Scrollbar Handle (active)", "Modern Scrollbar Handle (inactive)", "Modern Scrollbar Background (active)",
      "Modern Dark Scrollbar Handle (active)", "Modern Dark Scrollbar Handle (inactive)"] },
    { id: "footer", scene: "arrange", title: "Bottom bar", keys: ["Progress bar", "Progress background"] },
    { id: "popups", scene: "menu", title: "Menus, tooltips and notifications", keys: ["Menu background", "Menu stroke", "Menu text", "Menu Icon", "Menu description text", "Menu separator",
      "Popup insert", "Popup overlay background color", "OK Button background",
      "Tooltip Background", "Light Tooltip Background", "Tooltip Stroke",
      "Notification Background", "Notification Normal", "Notification Error", "Notification Button Background", "Popup Notification Background", "Warning"] },

    // ---------- the device panel, in the Arrange scene ----------
    { id: "device", scene: "arrange", title: "Device panel", keys: ["Device Header", "Device Header (selected)", "Device Locked Overlay",
      "Device Tint Future", "Device Tint Retro", "Device Tint Military", "Activation Green", "Activation Yellow", "Activation Red", "Led On", "Led Off"] },
    { id: "knobs", scene: "arrange", title: "Knobs", keys: ["Knob Body", "Knob Body Lighter", "Knob Body Lightest", "Knob Body Darkest", "Knob Line", "Knob Line Dark", "Knob Stroke",
      "Knob Emboss Highlight", "Knob Emboss Shadow", "Knob Value Background", "Knob Value Background (dark)", "Knob Value Color"] },
    { id: "displays", scene: "arrange", title: "Device displays", keys: ["Grey Display Background", "Display Background (error)", "Display Waveform", "Display Start/End Markers", "Display Loop Markers"] },
    { id: "modulation", scene: "arrange", title: "Modulators and mappings", keys: ["Mapping", ...range("Mapping indication ", 8),
      "Modulation Mapping Color", "Modulation Mapping Color (subtractive)", "Modulation Mapping Color (polyphonic)",
      "Modulation Mapping Background (polyphonic)", "Modulation Mapping Background (monophonic)", "Add Modulation Button Color", "Multiply Modulation Button Color"] },

    // ---------- the device scenes ----------
    { id: "eq", scene: "eq", title: "EQ", keys: [...range("EQ Band ", 8), "EQ Curve Line"] },
    { id: "dynamics", scene: "dynamics", title: "Dynamics", keys: ["Dynamics Background", "Dynamics Grid Line", "Dynamics Center Line", "Dynamics Input Line", "Dynamics Meter Line", "Meter Gain Reduction"] },
    { id: "tuner", scene: "tuner", title: "Tuner", keys: ["Tuner Background", "Tuner Tick (Dim)", "Tuner Tick (Bright)", "Tuner In Tune", "Tuner Close", "Tuner Far"] },
    { id: "notefx", scene: "notefx", title: "Note FX container", keys: range("Note FX Chain ", 8) },
    { id: "grid", scene: "grid", title: "The Grid and modular devices", keys: ["The Grid (background)", "The Grid (stroke)", "Background color of the modular environment.",
      "Audio connection in modular environment", "Audio64 connection in modular environment", "Compressed Audio Port in modular environment",
      "Event connection in modular environment", "Polyphonic Desktop Object"] },

    // ---------- Editors and Commander (listed) ----------
    { id: "pianoroll", scene: "editors", title: "Piano roll", keys: ["Piano Roll White Key", "Piano Roll Black Key"] },
    { id: "sampler", scene: "editors", title: "Sampler keyboard", keys: ["Sampler White Key (Active)", "Sampler White Key (Inactive)", "Sampler White Key (Pressed)",
      "Sampler Black Key (Active)", "Sampler Black Key (Inactive)", "Sampler Black Key (Pressed)", "Sampler Octave Text"] },
    { id: "audioeditor", scene: "editors", title: "Audio editor", keys: ["Onset Color Min", "Onset Color Max", "Beat Marker Color", "Analyzed Beat Color"] },
    { id: "commander", scene: "editors", title: "Commander (Invoke Action)", keys: ["Invoke Action Background", "Invoke Action Category", "Invoke Action Text"] },
  ];

  const byKey = new Map();
  for (const a of areas) for (const k of a.keys) if (!byKey.has(k)) byKey.set(k, a);
  const other = { id: "other", scene: "other", title: "Other colours", keys: [] };

  /** The area a colour belongs to (its first), or "Other colours". */
  const areaOf = (name) => byKey.get(name) || other;
  /** Whether scene `id` shows scene `other` (itself or one it includes). */
  const shows = (id, other_) => id === other_ || !!(scenes.find((s) => s.id === id) || {}).includes?.includes(other_);

  root.ThemePictureAreas = { scenes, areas, other, areaOf, shows };
  if (typeof module !== "undefined") module.exports = root.ThemePictureAreas;
})(typeof window !== "undefined" ? window : globalThis);
