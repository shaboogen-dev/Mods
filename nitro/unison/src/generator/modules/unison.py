"""Unison: several detuned copies of one finished signal, spread in stereo (nitro/unison.nitro). Mode Unison makes them with the
note's pitch, mode Chorus with sweeping delays. Mode, Cycles and the detune style are in the Inspector.

It goes after the oscillators and before the filter, so that the rest of the patch runs once per note.

Rules this file keeps: no decimal parameter feeds a Nitro value input (it crashes Bitwig's engine), and every ID here is part
of saved projects and presets: never change one.
"""
from bwmodule.ramona import NULL_OBJECT, boolean, i16
from bwmodule.schema import (CENTS_UNIT, ENABLED, PERCENT_UNIT, SEMITONES, TITLE, at, audio, audio_f64, chooser, conn, decimal_parameter, device_input,
                             expression, group, indexed_parameter, inport, int_parameter, knob, label, module, nitro, number, outport, panel,
                             popup_chooser, port_widget, size, transport, value_bool, value_i32)

UUID = "7d0c3f52-9a41-4c0e-8b6d-5e2f1a94c7b3"
NAME = "Unison"
CATEGORY = "Delay/FX"
DESCRIPTION = "Detuned Copies of a Signal"
WIDTH, HEIGHT = 35, 17      # one cell high, two wide, as Bitwig's Level Scaler


def build(src):
    signal = inport("IN", "Signal In")
    note = device_input("PITCH_IN", NULL_OBJECT)          # the note's pitch, always on
    voices = int_parameter("VOICES", "Voices", "Voices", 1, 16, 7, polyphonic=True)
    detune = decimal_parameter("DETUNE", "Detune", "Detune", 0, 1, .15, automate=True, domain=SEMITONES, unit=CENTS_UNIT,
                               smoothing=True, polyphonic=True)
    width = decimal_parameter("WIDTH", "Width", "Width", 0, 1, 1, automate=True, unit=PERCENT_UNIT, smoothing=True, polyphonic=True)
    cycles = int_parameter("CYCLES", "Cycles", "Cycles", 1, 8, 1, polyphonic=True)
    mode = indexed_parameter("MODE", "Mode", "Mode", [("Unison", "Clean copies, made with the pitch of the note"),
                                                      ("Chorus", "Copies that sweep up and down. Needs no pitch")], 0)
    style = indexed_parameter("DETUNE_STYLE", "Detune Style", "Style", [
        ("Original", "Nearly even, with small irregular steps"),
        ("Planetary", "Seven-saw trance stack, tight until the top of the knob"),
        ("Affliction", "Dense and even. Equal steps that beat together in a regular pulse"),
        ("Oracle", "Old analogue voices. Each copy drifts slowly around its own place, a little differently on every note")], 0)
    clock = transport(double_beats=True)                  # Oracle starts each note from the song position
    atom = nitro(src / "nitro" / "unison.nitro",
                 [conn(signal), conn(note), conn(voices), conn(detune), conn(width), conn(cycles), conn(mode), conn(style), conn(clock, 1), conn(clock)],
                 [audio("in"), audio("pitch"), value_i32("voices"), audio("detune", 1), audio("width", 1),
                  value_i32("cycles"), value_i32("mode"), value_i32("style"),
                  audio_f64("beats"), value_bool("playing")],
                 [audio("out")], True)
    out = outport("OUT", "Signal Out", conn(atom, 0))
    children = [signal, note, voices, detune, width, cycles, mode, style, clock, atom, out]
    controls = (voices, detune, width)
    main = _panel("Main", controls, (signal, out))
    embed = _panel("Embed", controls, None)               # for a slot of a device's own panel: the same without ports
    inspector = _inspector(mode, cycles, style)
    m = module(UUID, NAME, CATEGORY, DESCRIPTION, "Patchbay", children, [main, inspector, embed], inspector=inspector, accent_color=2)
    m.set(11465, embed)
    return m


def _inspector(mode, cycles, style):
    # Laid out as the Inspector of Bitwig's Oscilloscope: a label, its buttons under it, then a row with the value at the right.
    tip = "How many cycles of the note the sound takes to repeat. Use 2 with a sub an octave down"
    name = label("Cycles", at(2, 13, 20, 5), h_align=0)
    n_cycles = number(cycles, at(29, 13, 9, 5), style=2, color_=999, tooltip=tip)
    items = [label("Mode", at(2, 1, 15, 5), h_align=0), chooser(mode, at(1, 6, 37, 5)), name, n_cycles,
             label("Detune style", at(2, 19, 17, 5), h_align=0),
             popup_chooser(style, at(19, 19, 19, 5), "How the copies are placed between the pitch and Detune")]
    return panel("Inspector", group(items, border=1, brightness=0), 39, 25,
                 [expression("MODE == 0", name, ENABLED), expression("MODE == 0", n_cycles, ENABLED)])


def _panel(name, controls, ports):
    voices, detune, width = controls
    # Bitwig's small knob, with its name under it, where its one-cell modules have their text.
    count = number(voices, at(3, 5, 7, 7), style=1, align=1, tooltip="How many copies play, the input included")
    k_detune = knob(detune, at(12, 5, 9, 7), style=1, tooltip="How far the outermost copies are from the pitch")
    k_width = knob(width, at(22, 5, 9, 7), style=1, tooltip="How far the copies are spread over left and right")
    items = [count, k_detune, k_width, label("Voices", at(1, 11, 11, 6)), label("Detune", at(11, 11, 11, 6)), label("Width", at(22, 11, 9, 6))]
    ex = [expression("VOICES > 1", k_detune, ENABLED), expression("VOICES > 1", k_width, ENABLED)]
    if ports:
        signal, out = ports
        items += [port_widget(signal, at(0, 6, 5, 5)), port_widget(out, at(30, 6, 5, 5))]
    root = group(items, size(WIDTH, HEIGHT), border=1, brightness=0)
    root.set(10213, boolean(True)); root.set(10214, boolean(True)); root.set(6243, boolean(True)); root.set(6522, i16(998))
    ex.append(expression("DEVICE_NAME", root, TITLE))
    return panel(name, root, WIDTH, HEIGHT, ex)
