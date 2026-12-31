"""Beat Oscilloscope: an oscilloscope for any device chain whose sweep restarts on the transport's grid, every note value
or every few bars, while the transport plays.

The base the user set (27 Nov): no free running, no Pitch mode. The program (nitro/oscilloscope_plus_device.nitro) feeds 16
of Bitwig's oscilloscope atoms the code words and the signal, as the Oscilloscope+ module's does; Nitro: Panel Items'
scope item reads them from Java and draws the window WINDOW names. The audio passes through unchanged.
- The transport governs everything. Play from stop: a clear first. Then a reset on the transport's grid: a note value
  (1/16 to 1/2) counted from each bar line, or every 1, 2 or 4 bars; and wherever the position jumps back (a loop).
  Bars are floor(position / bar length): exact under one time signature, drifting after a mid-song change. Inserted
  while playing: nothing to clear, the next grid line. The window is that interval, so each sweep fills it (in an odd
  meter the bar's last, shorter division fills part of it).
- Stopped: nothing. No reset and no capture, so the scope keeps the last thing it showed.

Panels:
- Main, in the device chain (53 cells high, as every device): Bitwig's Oscilloscope device's Wide view, a box with a
  border at brightness 3 (it paints the black), holding the display and under it, on the same black as Bitwig's rows, a
  bar: "Window" and its drop-down, "Colour" and its drop-down, the two pairs spaced equally across the width.
- Maximized: the big view, in the device's own window: the display alone, as Bitwig's Oscilloscope's maximized panel.
  Resizable. The mouse wheel does nothing to the scope, here or in the chain (the item's wheel=off): it is Bitwig's.
- Other instances, in the big view: the window's title bar has a button (and the scope's right-click the same menu)
  that ticks the project's other Beat Oscilloscopes; View (VIEW) chooses Lanes or Overlay. Each ticked instance draws on
  this device's grid with this device's window and settings, in its own Colour, in a lane of its own or over the whole
  display, labelled with its track's name. The ticked instances are saved in SOURCES, a float array (8 instance IDs of 6 floats), through
  Bitwig's own array edits: undoable, saved with the project, kept untouched by Bitwig without Patchbay.
- Inspector: Window (1/16, 1/8, 1/4, 1/2, 1 Bar, 2 Bars, 4 Bars; 1 Bar by default), Colour, then On Reset: Clear (the default; each reset blanks the scope and the new
  sweep draws from the left) or Update (the new sweep draws over the previous one, which stays right of the cursor until
  it is replaced). On Reset belongs to the item alone (its update setting); the program doesn't read it, and play still
  clears first in both, as the history has a gap wherever the transport stopped. Then View (labelled Multi Device View; the parameter keeps its ID and name): Lanes (the default) or Overlay.
The trace is in COLOUR, a choice over Bitwig's display colours (the theme palette its device panels draw with), in the
palette's own order: Red, Orange (the default: Bitwig's Oscilloscope device's first trace colour), Yellow, Lime, Green,
Mint, Turquoise, Blue, Purple, White. The scope item draws it in the chain, the big view, and any other instance's big
view that shows this one.

Rules this file keeps (Bitwig crashes or refuses otherwise): no decimal parameter feeds a Nitro value input (WINDOW is a
choice), and no program reads a parameter it sets (ours sets none).

IDs of parameters are part of saved projects and presets: never change them, and never reuse a removed one (0.7's
ZOOM_MODE, WINDOW_BEATS and WINDOW_HZ, removed in 0.8, stay unused).
"""
from bwmodule.schema import (at, audio, audio_f64, axes, box, chooser, conn, data_array, device, device_display, device_inport, device_outport, fill,
                             full_scope_atom, group, indexed_parameter, label, nitro, panel, panel_item, popup_chooser, size, transport, value_bool,
                             value_i32)

UUID = "6d41232d-e266-40cf-ab2e-56ee4b330783"
NAME = "Beat Oscilloscope"
CATEGORY = "Analysis"   # Bitwig's Oscilloscope's: its icon in the browser
DESCRIPTION = "Oscilloscope whose sweep restarts on the transport's grid, every note value or every few bars, while it plays"
KEYWORDS = "oscilloscope scope analysis waveform"
ATOMS = 8   # per signal, taking turns (the program's ATOMS)
TRACE = 1   # Bitwig's Oscilloscope device's first trace colour (theme palette): its orange
# The windows, WINDOW's items in order (the program's numbering): a note value in beats, or "<n>bar" bars of the
# transport's time signature. The item reads the same list (its windows setting).
WINDOWS = [("1/16", "0.25"), ("1/8", "0.5"), ("1/4", "1"), ("1/2", "2"), ("1 Bar", "1bar"), ("2 Bars", "2bar"), ("4 Bars", "4bar")]
WINDOW_DEFAULT = 4   # 1 Bar
# COLOUR's choices: Bitwig's display colours (float_core.display_color) in their own order, without the greys and black:
# (name, palette id). The item reads the ids in the same order (its colours setting).
COLOURS = [("Red", 0), ("Orange", 1), ("Yellow", 2), ("Lime", 9), ("Green", 3), ("Mint", 10), ("Turquoise", 11), ("Blue", 4),
           ("Purple", 5), ("White", 6)]
COLOUR_DEFAULT = 1   # Orange: TRACE, as before COLOUR
ITEM = dict(window="WINDOW", windows=",".join(w for _, w in WINDOWS), update="ON_RESET", color1=str(TRACE), color2=str(TRACE),
            colour="COLOUR", colours=",".join(str(c) for _, c in COLOURS), wheel="off",
            count="2")   # the program's signal 2 is the transport's 1/16 count (out2), for lining instances up; never drawn
VIEWER = dict(view="VIEW", sources="SOURCES")   # the big view's item only: the other instances it shows, and how
SOURCES = 48   # floats: 8 instance IDs of 6 floats of 24 bits (the item's SourceIds)
MAIN_W, MAIN_H = 85, 53
INSPECTOR_W, INSPECTOR_H = 39, 33
# The Main panel's bar under the display, split in two halves of HALF_W cells (0..42 and 43..85): in each, a pair centred,
# its label LABEL_W wide (right-aligned) and its drop-down CONTROL_W wide, VALUE_GAP cells apart, the same in both.
BAR_H, LABEL_W, VALUE_GAP, CONTROL_W = 7, 12, 3, 15   # (9 cells cut "Window" short in Bitwig; a 1-cell gap was too tight)
PAIR_W = LABEL_W + VALUE_GAP + CONTROL_W             # 30
HALF_W = MAIN_W // 2                                 # 42: halves at 0 and 43
HALVES = (0, MAIN_W - HALF_W)                        # (0, 43)
PLAIN = 7   # float_core.popup_chooser_style PLAIN: no button behind the text (FLAT, 4, showed grey on the bar)
MAX_W, MAX_H = 100, 50   # the window's smallest size (Bitwig opens it at 60% of the screen, then as the user left it)


def build(src):
    audio_in, notes_in = device_inport(True), device_inport(False)   # (Bitwig's model needs both, as every audio effect has them)
    clock = transport(double_beats=True)

    # The choices are names only, no descriptions (the user, 28 Nov: "they can just be selections").
    window = indexed_parameter("WINDOW", "Window", "Window", [(n, "") for n, _ in WINDOWS], WINDOW_DEFAULT, automate=False)
    on_reset = indexed_parameter("ON_RESET", "On Reset", "On Reset", [("Clear", ""), ("Update", "")], 0, automate=False)
    view = indexed_parameter("VIEW", "View", "View", [("Lanes", ""), ("Overlay", "")], 0, automate=False)
    colour = indexed_parameter("COLOUR", "Colour", "Colour", [(n, "") for n, _ in COLOURS], COLOUR_DEFAULT, automate=False)
    sources = data_array("SOURCES", [0.0] * SOURCES)   # the big view's other instances (none at first)

    # The program: the audio (passed through), the transport's play state, position and bar length, and the window; out
    # come the audio, the signal (twice: the item's atoms come in two sets) and the code words.
    inputs = [audio("in", 2), value_bool("playing"), audio_f64("beats"), audio_f64("barLength"), value_i32("window")]
    outputs = [audio("thru", 2), audio("out1", 1), audio("out2", 1)] + [audio(f"code{i}", 1) for i in range(ATOMS)]
    program = nitro(src / "nitro" / "oscilloscope_plus_device.nitro",
                    [conn(audio_in), conn(clock, 0), conn(clock, 1), conn(clock, 9), conn(window)],
                    inputs, outputs, False)
    # The item's atoms: signal 1's eight, then signal 2's, each with its turn's code word in A and the signal in B.
    full = [full_scope_atom(conn(program, 3 + i), conn(program, sig)) for sig in (1, 2) for i in range(ATOMS)]
    audio_out = device_outport(conn(program, 0))

    # (The proxies belong to the device's proxy lists, not to its children.)
    children = [clock, program, *full, window, on_reset, view, colour, sources]
    main = _main(window, colour)
    maximized = _maximized()
    inspector = _inspector(window, colour, on_reset, view)
    return device(UUID, NAME, CATEGORY, DESCRIPTION, "Patchbay", children, [main, maximized, inspector], [audio_in, notes_in], [audio_out],
                  maximized, keywords=KEYWORDS, inspector=inspector)   # inspector_panel, as Bitwig's Oscilloscope device sets it


def _display(border, viewer=False):
    """The display, as Bitwig's Oscilloscope device's (border 1 when it paints its own black, as in the big view): the y
    axis's lines and, last, the scope item, linear from -1 to 1, the wheel left to Bitwig. viewer: whether it shows other
    instances (the big view)."""
    item = panel_item("scope", fill(), scale="linear", **ITEM, **(VIEWER if viewer else {}))
    return device_display([axes(), item], size(1, 1, True, True), -1.0, 1.0, 1, 0, 1, border)


def _main(window, colour):
    """The device's panel in the chain, as Bitwig's Oscilloscope device's Wide view: one box with a border at brightness
    3, corner radius 1 (it paints the black), holding the display and, under it on that black as Bitwig's rows are, a bar
    of BAR_H cells with no border of its own: each pair a label in Bitwig's row label style (colour 8, font 0),
    right-aligned so both end the same distance (VALUE_GAP) before their values, and its plain drop-down; the bar split in
    two halves, each pair centred in its half."""
    y = (BAR_H - 5) // 2
    items = []
    for k, (text, param, tip) in enumerate((("Window", window, WINDOW_TIP), ("Colour", colour, COLOUR_TIP))):
        x = HALVES[k] + (HALF_W - PAIR_W) // 2        # centred in its half: 6 and 49
        # The label right-aligned (float_core.horizontal_alignment RIGHT, 2) so its text ends VALUE_GAP cells before its
        # value in both pairs, whatever the text's width.
        items += [label(text, at(x, y, LABEL_W, 5), h_align=2), popup_chooser(param, at(x + LABEL_W + VALUE_GAP, y, CONTROL_W, 5), tooltip=tip, style=PLAIN)]
    bar = group(items, size(MAIN_W, BAR_H), border=0, brightness=1)
    root = box([box([_display(0), bar], size(MAIN_W, MAIN_H), horizontal=False, border=1, brightness=3, gap=False, corner=1)])
    return panel("Main", root, MAIN_W, MAIN_H, [])


WINDOW_TIP = "Each sweep spans this: a note value counted from each bar line, or whole bars"
COLOUR_TIP = "The trace's colour, here, in the big view and in other Beat Oscilloscopes' big views that show this one"


def _maximized():
    """The big view, as Bitwig's Oscilloscope's maximized panel: the display alone, filling the device's window."""
    root = box([box([_display(1, viewer=True)], size(1, 1, True, True), horizontal=False, gap=True)], gap=True)
    return panel("Maximized", root, MAX_W, MAX_H, [], resizable=True)


def _inspector(window, colour, on_reset, view):
    """The Inspector, top to bottom with nothing overlapping: Window and Colour, each on one row, its label on the left
    and its drop-down on the right, then On Reset and View (two buttons each), each under its label (a label 4 cells high,
    its control 5 below it)."""
    # The drop-downs flush with the row's right edge (where On Reset's and View's buttons end), as Bitwig's Inspector rows.
    window_c = popup_chooser(window, at(22, 1, 16, 5), tooltip=WINDOW_TIP)
    colour_c = popup_chooser(colour, at(22, 7, 16, 5), tooltip=COLOUR_TIP)
    reset_c = chooser(on_reset, at(1, 17, 37, 5),
                      tooltip="Clear: each reset clears the scope. Update: the new sweep draws over the previous one, which stays until it is replaced")
    view_c = chooser(view, at(1, 27, 37, 5),
                     tooltip="Lanes: each instance the big view shows in a lane of its own. Overlay: all of them over the whole display")
    root = group([label("Window", at(2, 1, 13, 5), h_align=0), window_c, label("Colour", at(2, 7, 13, 5), h_align=0), colour_c,
                  label("On Reset", at(2, 13, 18, 4), h_align=0), reset_c, label("Multi Device View", at(2, 23, 35, 4), h_align=0), view_c],
                 border=1, brightness=0)
    return panel("Inspector", root, INSPECTOR_W, INSPECTOR_H, [])
