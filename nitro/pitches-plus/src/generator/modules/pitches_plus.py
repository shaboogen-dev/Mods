"""Pitches+: Bitwig's Pitches with a piano roll instead of a pitch row: notes of any length, and rests.

Data (saved with the module), one array so that a gesture, undo and Copy/Paste Steps cover all of it:
  ROLL[0..63]    pitch per step (octaves / 10, as Bitwig's Pitches); a note plays the pitch of its first step
  ROLL[64..127]  per step: 1 a note starts, 0.5 held from the step before, 0 rest

The roll in the panel, the pop-out editor and the Embed panel is Framework: Nitro Devices' panel item piano-roll: an
empty group whose help ID names the item and the module's own IDs it binds to (ROLL_ITEM). The framework builds the
roll in its place; this file holds no code. Without the framework those areas are empty, and the module still plays.

Rules this file keeps (Bitwig crashes or refuses otherwise): no decimal parameter feeds a Nitro value input, and no
program reads a parameter it sets (the up / down program reads and writes the ROLL data array, which isn't a parameter;
Bitwig's network builder takes it, checked offline).

IDs of ports, parameters and arrays are part of saved projects and presets: never change them.
"""
from bwmodule.ramona import Obj, boolean, byte, i16
from bwmodule.schema import (event_floats, event_void, settings, trigger, trigger_parameter, GATE_COLOR, PHASE_COLOR, PITCH_COLOR, VALUE_TEXT, VISIBLE, at, audio, bool_parameter, box,
                             conn, data_array, device_input, expression, gap, group, image, inport, int_parameter, label, panel_item, TEXT,
                             module, nitro, number, observer, outport, panel, popup, port_widget, size, toggle, transport,
                             value_bool, value_floats, value_i32)

UUID = "2f5b8477-c575-4cde-96d8-852a8a08e21a"
NAME = "Pitches+"
CATEGORY = "Data"
DESCRIPTION = "Mono Piano Roll Sequencer"
# Framework: Nitro Devices' piano roll, bound to this module's IDs.
ROLL_ITEM = dict(array="ROLL", steps="STEPS", offset="SCROLL_Y", range="ZOOM_Y", playhead="PLAYHEAD")


def roll_view(layout):
    return panel_item("piano-roll", layout, **ROLL_ITEM)


SEMITONE = 0.1 / 12
# The pattern a new module starts with: 16 steps, repeated to fill 64.
_NOTES = [1, .5, 0, 1, 1, .5, .5, 0, 1, 1, 0, 1, .5, .5, .5, 0]
_PITCH = [0, 0, 0, 3, 7, 7, 7, 0, 5, 3, 0, 10, 10, 10, 10, 0]


def build(src):
    phase = inport("PHASE_IN", "Phase In", PHASE_COLOR)
    steps = int_parameter("STEPS", "Step Count", "Steps", 2, 64, 16)
    device_phase = bool_parameter("DEVICE_PHASE", "Use Device Phase", "Device Ø", True)
    mute = bool_parameter("MUTE_WHEN_STOPPED", "Mute when stopped", "0 on Stop", False)
    scroll = int_parameter("SCROLL_Y", "Display Offset (in octaves)", "Display±", -9, 9, 0, automate=False, origin=2)
    zoom = int_parameter("ZOOM_Y", "Octaves Shown", "Octaves", 1, 4, 1, automate=False, prefix="±")
    roll = data_array("ROLL", [SEMITONE * x for x in _PITCH] * 4 + [float(x) for x in _NOTES] * 4)
    # The pop-out editor's up and down buttons, as Pitches' own: trigger parameters, and a program that sends ROLL
    # back a semitone up or down (pitches only).
    nudge_up = trigger_parameter("NUDGE_UP", "Nudge Up", "↑")
    nudge_down = trigger_parameter("NUDGE_DOWN", "Nudge Down", "↓")
    setter = nitro(src / "nitro" / "pitches_plus_setter.nitro", [conn(roll), conn(nudge_up), conn(nudge_down)],
                   [value_floats("roll", 128), event_void("nudge_up"), event_void("nudge_down")], [event_floats("out", 128)], False)
    roll.set(6194, settings([conn(setter, 0)], False))
    device = device_input("PHASE_IN", device_phase)
    clock = transport()

    inputs = [audio("phase"), audio("devicePhase"), value_bool("useDevicePhase"), value_i32("steps"),
              value_floats("roll", 128), value_bool("muteWhenStopped"), value_bool("transportPlaying")]
    outputs = [audio("pitchOut"), audio("gateOut"), audio("stepOut", 1)]
    atom = nitro(src / "nitro" / "pitches_plus.nitro",
                 [conn(phase), conn(device), conn(device_phase), conn(steps), conn(roll), conn(mute), conn(clock)],
                 inputs, outputs, True)
    playhead = observer(atom, 2, "PLAYHEAD")
    pitch_out = outport("PITCH", "Pitch Out", conn(atom, 0), PITCH_COLOR)
    gate_out = outport("GATE", "Gate Out", conn(atom, 1), GATE_COLOR)

    children = [phase, steps, device_phase, mute, scroll, zoom, roll, nudge_up, nudge_down, setter, device, clock, atom, playhead,
                pitch_out, gate_out]
    main, editor = _main_panel(phase, pitch_out, gate_out, steps, device_phase, scroll, zoom, nudge_up, nudge_down)
    inspector = _inspector(steps, zoom, mute)
    embed = _embed_panel(scroll)
    # As Bitwig lists them: the module's panel, the Inspector, the Embed panel, then the pop-out editor (written inside
    # the panel).
    m = module(UUID, NAME, CATEGORY, DESCRIPTION, "Patchbay", children, [main, inspector, embed, editor], inspector=inspector)
    m.set(11465, embed)
    return m


def _main_panel(phase, pitch_out, gate_out, steps, device_phase, scroll, zoom, nudge_up, nudge_down):
    ex = []
    editor = _editor(steps, scroll, zoom, nudge_up, nudge_down)
    plus = image("add.svg", at(0, 3, 5, 5), scale=.5, opacity=.632)
    ex.append(expression("DEVICE_PHASE", plus, VISIBLE))
    left = box([group([toggle(device_phase, at(0, 0, 5, 5), "Device Phase", "phase.svg", 5, 1, 5,
                              tooltip="Use device phase to drive module's phase"), plus, port_widget(phase, at(0, 6, 5, 5))], size(5, 10)),
                gap(size(1, 2, False, True)),
                group([popup(editor, at(0, 0, 4, 4), "Pop-out Editor")], size(5, 5))],
               size(1, 1, False, True), horizontal=False, gap=True)
    middle = box([roll_view(size(31, 25, True, True))], size(1, 1, True, True), horizontal=False, gap=True)
    # As Pitches: the display offset at the top right, above the outputs. Step count and octaves are in the Inspector.
    right = group([number(scroll, at(0, 0, 5, 5), style=1, align=1), port_widget(pitch_out, at(0, 6, 5, 5)),
                   port_widget(gate_out, at(0, 12, 5, 5))], size(5, 17))
    root = box([left, middle, right], border=1, brightness=3, title_color=998)
    return panel("Panel", root, 53, 35, ex, resizable=True), editor


def _editor(steps, scroll, zoom, nudge_up, nudge_down):
    """The pop-out editor, laid out as Pitches' own: the octave labels at the left of the roll (Bitwig's labels, their
    text from the offset and the range as Pitches computes it), the roll, Pitches' up and down buttons on the right,
    a gap, then the three fields with Pitches' gaps at the ends of the row (Pitches' left and right buttons are left
    out, so the fields are spread evenly between those ends). That gives Pitches' even margin on every side."""
    ex = []
    # Pitches' octave labels: the C at the top, middle and bottom of the range, in its font (2) and colour (13).
    high = label("High", size(5, 5), h_align=1, v_align=2, color_=13, font=2)
    mid = label("Mid", size(5, 5), h_align=1, v_align=1, color_=13, font=2)
    low = label("Low", size(5, 5), h_align=1, v_align=0, color_=13, font=2)
    ex += [expression("((SCROLL_Y+ZOOM_Y)*12+60).midiKey", high, TEXT),
           expression("(SCROLL_Y*12+60).midiKey", mid, TEXT),
           expression("((SCROLL_Y-ZOOM_Y)*12+60).midiKey", low, TEXT)]
    labels = box([high, gap(size(1, 1, False, True)), mid, gap(size(1, 1, False, True)), low], size(1, 1, True, True), horizontal=False, gap=True)
    roll_column = box([roll_view(size(31, 10, True, True))], size(1, 1, True, True), horizontal=False, gap=False)
    buttons = group([trigger(nudge_up, at(0, 1, 5, 7), "↑", tooltip="Every step a semitone up"),
                     trigger(nudge_down, at(0, 9, 5, 7), "↓", tooltip="Every step a semitone down")], size(5, 17))
    right = box([gap(size(1, 1, False, True)), buttons, gap(size(1, 1, False, True))], size(1, 1, True, True), horizontal=False, gap=True)
    top = box([labels, roll_column, gap(size(1, 1, False, True)), right], size(1, 1, True, True), gap=True)
    n_steps = number(steps, size(10, 5))
    n_zoom = number(zoom, size(14, 5), style=1)
    n_scroll = number(scroll, size(10, 5), style=1)
    ex += [expression('STEPS + " steps"', n_steps, VALUE_TEXT),
           expression('"±" + ZOOM_Y + " octave range"', n_zoom, VALUE_TEXT),
           expression('SCROLL_Y + " octave offset"', n_scroll, VALUE_TEXT)]
    spread = lambda: gap(size(1, 1, True))
    row = box([gap(size(6, 1)), n_steps, spread(), n_zoom, spread(), n_scroll, gap(size(8, 1))], size(1, 1, True, False), gap=True)
    root = box([top, gap(size(1, 1)), row], border=1, brightness=3, horizontal=False, title_color=998)
    return panel("Editor", root, 110, 70, ex, resizable=True)


EMBED_W, EMBED_H = 80, 45


def _embed_panel(scroll):
    """For a main slot of a device built by Grid Device Builder, laid out as Pitches' own face: no title strip (Pitches
    has none; Bitwig's own Embed panels do), the roll from the top, the display offset at its top right. Resizable: at
    its smallest it is EMBED_W x EMBED_H, as before; a slot marked to fill (Grid Device Builder's Fill) grows the roll
    with the slot."""
    side = box([number(scroll, size(5, 5), style=1, align=1), gap(size(5, 1, False, True))], size(5, EMBED_H - 2, False, True),
               horizontal=False)
    row = box([gap(size(1, 1)), roll_view(size(EMBED_W - 8, EMBED_H - 2, True, True)), gap(size(1, 1)), side, gap(size(1, 1))],
              size(EMBED_W, EMBED_H - 2, True, True))
    root = box([gap(size(EMBED_W, 1, True)), row, gap(size(EMBED_W, 1, True))], horizontal=False)
    root.set(6226, size(EMBED_W, EMBED_H, True, True))
    root.set(6228, byte(1))
    root.set(10213, boolean(True))
    root.set(10214, boolean(True))
    root.set(6522, i16(998))
    return panel("Embed", root, EMBED_W, EMBED_H, resizable=True)


def _inspector(steps, zoom, mute):
    # As Pitches' Inspector: labels left-aligned, values at the right.
    items = [label("Step count", at(2, 1, 17, 5), h_align=0), number(steps, at(29, 1, 9, 5), style=2, color_=999),
             label("Octaves", at(2, 7, 17, 5), h_align=0), number(zoom, at(29, 7, 9, 5), style=2, color_=999),
             toggle(mute, at(1, 13, 32, 5), "Mute when stopped", "", 4, 0, 999)]
    return panel("Inspector", group(items, border=1, brightness=0), 39, 19)
