"""Oscilloscope+: an oscilloscope whose window is set in time or in beats of the project's tempo, the same at any size,
and whose trigger restarts the sweep at its own sample, every time.

Time mode (the default): Framework: Nitro Devices' scope item draws, in each display. It reads Bitwig's oscilloscope
atoms (oscilloscope_atom, 1654) from Java, as Bitwig's own display for them does, and keeps its own history: eight atoms
per signal take turns, fed by our program (nitro/oscilloscope_plus.nitro) a code word in input A (each sample's position,
the trigger count and what to draw) and the signal in input B. The item stitches the frames by position, restarts the
sweep at each trigger's sample, draws the window that ZOOM_MODE, WINDOW_HZ and WINDOW_BEATS set, the previous sweep
faded with KEEP, and rolls when Trigger In is unplugged. The wheel over the scope sets the window.

Pitch mode: Bitwig's own atom OSC, exactly as Bitwig's Oscilloscope uses it, drawn by Bitwig's traces.

Everything else is Bitwig's Oscilloscope as declared here: ports, parameters, the face and the Inspector, plus KEEP
("Keep Previous Trace") and the window, and an Embed panel for Grid Device Builder slots. MODE is Time or Pitch.

Rules this file keeps (Bitwig crashes or refuses otherwise): no decimal parameter feeds a Nitro value input
(Y_RANGE_LIN and the window only feed panel expressions and the item), and no program reads a parameter it sets (ours
sets none).

IDs of ports and parameters are part of saved projects and presets: never change them.
"""
import math

from bwmodule.ramona import NULL_OBJECT, Obj, boolean, byte, double, i16
from bwmodule.schema import (HZ_UNIT, PITCH_DOMAIN, ANY_COLOR, AUDIO_COLOR, COLOR_ATTR, ENABLED, GATE_COLOR, TITLE, VALUE_TEXT, VISIBLE, Y_MAX, Y_MIN,
                             add_constant, at, audio, axes, bool_parameter, box, chooser, conn, decimal_parameter, device_input,
                             event_void, expression, fill, full_scope_atom, gap, group, helped, image, indexed_parameter, inport,
                             int_parameter, label, last_voice, module, nitro, number, outport, panel, panel_item, port_widget,
                             scope_atom, scope_display, scope_trace, size, toggle, value_bool, value_i32, voice_sum)

UUID = "6116aa52-3961-493b-938a-8e1e2b5739d7"
NAME = "Oscilloscope+"
CATEGORY = "Display"
DESCRIPTION = "Oscilloscope module with a window in time or beats, whose trigger restarts the sweep at once"
PITCH = "(MODE == 1)"
ATOMS = 8   # per signal, taking turns (the program's ATOMS)
ITEM = dict(in1="IN", in2="IN2", stereo="STEREO", keep="KEEP", sync="ZOOM_MODE", sync_beats="0", hz="WINDOW_HZ", beats="WINDOW_BEATS")
# Zoom Amount in Time mode: in Hz, the window being one period, as Bitwig's own scope's Scaling (a pitch in semitones, 69
# being 440 Hz, shown in Hz). 0.128 Hz (a window of 7.8 s) to 1047 Hz (0.96 ms); by default 0.533 Hz, a window of 1.875 s.
HZ_LO, HZ_HI = -72.0, 84.0
HZ_DEFAULT = 69 + 12 * math.log2(1 / (1.875 * 440))

ZWSP = "​"   # Bitwig's own port names start with it


def build(src):
    # Ports, as Bitwig's Oscilloscope.
    sig1 = inport("IN", ZWSP + "Signal In 1", AUDIO_COLOR, channels=6, colorize=True)
    sig2 = inport("IN2", ZWSP + "Signal In 2", AUDIO_COLOR, channels=6, colorize=True)
    trig = inport("GATE_IN", "Trigger In", GATE_COLOR, channels=6)
    add1, add2 = add_constant(sig1), add_constant(sig2)
    thru1 = outport("OUT", "Signal Thru 1", conn(add1), ANY_COLOR, channels=6)
    thru2 = outport("OUT2", "Signal Thru 2", conn(add2), ANY_COLOR, channels=6)

    # Parameters, as Bitwig's Oscilloscope; KEEP is ours.
    voice = indexed_parameter("DISPLAY_MODE", "Show Voices", "Voices", [("Last voice", "Only the newest voice"),
                                                                       ("All voices", "Every voice, added together")], 0)
    stereo = bool_parameter("STEREO", "Stereo Mode", "Stereo", False, automate=False)
    # Mode: Time (the item draws; Trigger In restarts the sweep) or Pitch (Bitwig's own pitch-following scope). It
    # replaces Bitwig's Slow, Fast and Pitch: the window sets the time base instead of Slow and Fast.
    mode = indexed_parameter("MODE", "Mode", "", [("Time", "A window in time or beats; Trigger In restarts the sweep"),
                                                  ("Pitch", "Follows the pitch, as Bitwig's Oscilloscope")], 0)
    bipolar = bool_parameter("Y_BIPOLAR", "Linear Range Bipolar", "Bipolar", True, automate=False)
    y_max = decimal_parameter("Y_RANGE_LIN", "Linear Range", "Lin Range", 1e-6, 100.0, 1.0, automate=True)
    dict(y_max.fields)[702].set(1988, double(0.01))   # pixel step 0.01, as Bitwig's
    axis = indexed_parameter("Y_AXIS_MODE", "Y-Axis Scale", "Y-Axis", [("Linear", "The signal's own values, on a linear axis"),
                                                                       ("Log", "The signal's level in decibels, on a logarithmic axis")], 0, automate=False)
    log_range = int_parameter("RANGE_Y_DB", "Decibel Floor", "dB Floor", -144, -30, -60, automate=False)
    log_max = int_parameter("MAX_Y_DB", "Decibel Ceiling", "dB Ceiling", -120, 30, 0, automate=False)
    keep = bool_parameter("KEEP", "Keep Previous Trace", "Keep", False, automate=False)
    # The window ("zoom"): in beats of the project's tempo (the default, one bar of 4/4) or in Hz, each with its own
    # amount. (0.3.0-dev.1's toggle WINDOW_SYNC is gone: its saved value is ignored, and Zoom Mode starts in Beats.
    # 0.3's WINDOW_MS is gone too: a project saved with it opens Time mode at the default 0.533 Hz.)
    sync = indexed_parameter("ZOOM_MODE", "Zoom Mode", "Zoom", [("Beats", "The window in beats of the project's tempo"),
                                                               ("Time", "The window as one period of a frequency, in Hz")], 0, automate=False)
    time = decimal_parameter("WINDOW_HZ", "Zoom Amount (Hz)", "Zoom", HZ_LO, HZ_HI, HZ_DEFAULT, automate=True, domain=PITCH_DOMAIN,
                             unit=HZ_UNIT, smoothing=True)
    beats = decimal_parameter("WINDOW_BEATS", "Zoom Amount (beats)", "Zoom", 0.0625, 16.0, 4.0, automate=True)

    # The program: the signal choice, Bitwig's trigger and period for Pitch mode, and the code words. The voices reach it
    # as Bitwig's Oscilloscope's programs get them: the last voice and the sum of all voices of each input, the device's
    # pitch and Trigger In through the last voice.
    pitch = device_input("PITCH_IN", NULL_OBJECT)
    inputs = [audio("in1Last"), audio("in1All"), audio("in2Last"), audio("in2All"), audio("pitchInput"), audio("triggerInput"),
              value_i32("voice"), value_bool("stereo"), value_i32("mode"), value_bool("triggerPlugged"),
              value_bool("in1IsConnected"), value_bool("in2IsConnected")]
    outputs = [audio("out1", 1), audio("out2", 1), value_bool("freeRunning"), event_void("restartOut"), value_i32("periodOut")] \
        + [audio(f"code{i}", 1) for i in range(ATOMS)]
    voices = [last_voice(sig1), voice_sum(sig1), last_voice(sig2), voice_sum(sig2), last_voice(pitch), last_voice(trig)]
    program = nitro(src / "nitro" / "oscilloscope_plus.nitro",
                    [conn(v) for v in voices] + [conn(voice), conn(stereo), conn(mode), conn(trig, 1), conn(sig1, 1), conn(sig2, 1)],
                    inputs, outputs, False)
    osc = scope_atom("OSC", [conn(program, i) for i in range(5)])
    # The item's atoms: signal 1's eight, then signal 2's, each with its turn's code word in A and the signal in B.
    full = [full_scope_atom(conn(program, 5 + i), conn(program, sig)) for sig in (0, 1) for i in range(ATOMS)]

    # Every component is a child of the module (Bitwig builds its network from this list), as in Bitwig's file.
    children = [sig1, sig2, thru1, thru2, osc, *full, program, trig, pitch, *voices, voice, stereo, mode, keep, sync, time, beats,
                add1, add2, bipolar, y_max, axis, log_range, log_max]
    face = _face(sig1, sig2, trig, thru1, thru2, stereo, osc)
    inspector = _inspector(mode, voice, axis, log_range, log_max, bipolar, y_max, keep, sync, time, beats)
    embed = _embed(osc)
    m = module(UUID, NAME, CATEGORY, DESCRIPTION, "Patchbay", children, [face, inspector, embed], inspector=inspector, accent_color=0,
               sort_order=3)
    m.set(11465, embed)
    return m


def _traces(atom, log):
    """Bitwig's three traces of an atom: Signal In 1, Signal In 2, and the right side in stereo."""
    if log:
        return [scope_trace(atom, i, c, fill_reference=-200.0, fill_opacity=.25, zero_opacity=0.0) for i, c in ((0, 1000), (1, 1), (1, 6))]
    return [scope_trace(atom, 0, 1000), scope_trace(atom, 1, 1), scope_trace(atom, 1, 6)]


def _visibility(one, two, right):
    """Bitwig's traces of its own atom, shown in Pitch mode only (in Time mode the item draws)."""
    return [expression("IN_color", one, COLOR_ATTR), expression(f"IN_connected && {PITCH}", one, VISIBLE),
            expression(f"IN_connected && STEREO && {PITCH}", right, VISIBLE),
            expression(f"IN2_connected && !STEREO && {PITCH}", two, VISIBLE), expression("IN2_color", two, COLOR_ATTR)]


def _displays(osc, layout_lin, layout_log):
    """Bitwig's two displays: linear and log, one shown by Y_AXIS_MODE. Each holds Bitwig's own atom's traces (Pitch mode)
    and, last, the scope item (Time mode) in the display's own scale. Returns the displays and their expressions."""
    ex = []
    shown = []
    for log in (False, True):
        traces = _traces(osc, log)
        ex += _visibility(*traces)
        shown.append(traces + [panel_item("scope", fill(), scale="log" if log else "linear", **ITEM)])
    lin = scope_display([axes(show_x=True)] + shown[0], layout_lin, -1.0, 1.0, 1, 0, 1)
    log = scope_display([axes(show_x=True)] + shown[1], layout_log, -35.0, 0.0, 0, 1, 2)
    ex += [expression("Y_RANGE_LIN", lin, Y_MAX), expression("Y_RANGE_LIN * (Y_BIPOLAR?-1:0)", lin, Y_MIN),
           expression("Y_AXIS_MODE==0", lin, VISIBLE), expression("Y_AXIS_MODE==1", log, VISIBLE),
           expression("MAX_Y_DB", log, Y_MAX), expression("MAX_Y_DB+RANGE_Y_DB", log, Y_MIN)]
    return lin, log, ex


def _face(sig1, sig2, trig, thru1, thru2, stereo, osc):
    """The module's panel, as Bitwig's Oscilloscope's."""
    ex = []
    trig_port = helped(port_widget(trig, size(5, 5)), "oscilloscope.trigger_in", 1)
    in2_port = helped(port_widget(sig2, size(5, 5)), "display.signal_in2", 1)
    retrigger = image("retrigger.svg", size(5, 5), color_=6)
    left = box([trig_port, helped(port_widget(sig1, size(5, 5)), "display.signal_in1", 1), gap(size(1, 2)),
                helped(toggle(stereo, size(5, 5), "Stereo Mode", "stereo.svg", 5, 1, 1), "oscilloscope.stereo", 1), gap(size(1, 2)),
                in2_port, retrigger], size(5, 5, False, True), horizontal=False, gap=True)
    left.set(10213, boolean(True))
    left.set(10214, boolean(True))
    lin, log, dex = _displays(osc, size(10, 15, True, True), size(10, 15, True, True))
    right = box([gap(size(1, 5)), helped(port_widget(thru1, size(5, 5)), "display.signal_out1", 2), gap(size(1, 11)),
                 helped(port_widget(thru2, size(5, 5)), "display.signal_out2", 2)], size(5, 5, False, True), horizontal=False, gap=True)
    right.set(10213, boolean(True))
    right.set(10214, boolean(True))
    root = box([left, lin, log, right], border=1, brightness=3, title_color=998)
    ex += [expression("DEVICE_NAME.uppercase", root, TITLE), expression("MODE == 0", trig_port, ENABLED)] + dex
    ex += [expression("!STEREO", in2_port, VISIBLE), expression("STEREO", retrigger, VISIBLE)]
    return panel("Panel", root, 35, 34, ex, resizable=True)


def _inspector(mode, voice, axis, log_range, log_max, bipolar, y_max, keep, sync, time, beats):
    """As Bitwig's Oscilloscope's Inspector, with Keep Previous Trace and the window below it."""
    mode_c = helped(chooser(mode, at(1, 6, 37, 5)), "oscilloscope.mode", 2)
    voice_l = label("Show Voices", at(2, 13, 18, 5), h_align=0)
    voice_c = helped(chooser(voice, at(1, 18, 37, 5)), "oscilloscope.display", 1)
    axis_c = helped(chooser(axis, at(1, 30, 37, 5)), "oscilloscope.y-axis", 2)
    n_max = helped(number(log_max, at(27, 0, 9, 5), style=2, color_=999), "device_general.spectrum_range_high", 4)
    n_range = helped(number(log_range, at(17, 0, 9, 5), style=2, color_=999), "device_general.spectrum_range_low", 4)
    log_group = group([n_max, label("Range (dB)", at(0, 0, 17, 5), h_align=0), n_range], at(2, 36, 36, 5))
    t_bipolar = helped(toggle(bipolar, at(17, 0, 5, 5), "Bipolar", "bipolar.svg", 0, 1, 999), "oscilloscope.y_bipolar", 4)
    n_lin = helped(number(y_max, at(23, 0, 13, 5), style=2, color_=999, align=1), "oscilloscope.y_max", 4)
    n_lin.set(6581, boolean(False))
    n_lin.set(10142, boolean(True))
    lin_group = group([label("Range", at(0, 0, 15, 5), h_align=0), t_bipolar, n_lin], at(2, 36, 36, 5))
    zoom_l = label("Zoom Mode", at(2, 43, 18, 5), h_align=0)
    zoom_c = chooser(sync, at(1, 48, 37, 5), tooltip="Beats: the window in beats of the project's tempo. Time: one period of a frequency, in Hz")
    amount_l = label("Zoom Amount", at(2, 55, 18, 5), h_align=0)
    n_time = number(time, at(25, 55, 13, 5), style=2, color_=999, align=1,
                    tooltip="The window as one period of this frequency (the wheel over the scope sets it)")
    n_beats = number(beats, at(25, 55, 13, 5), style=2, color_=999, align=1,
                     tooltip="The window in beats: 4 is one bar of 4/4 (the wheel over the scope sets it)")
    t_keep = toggle(keep, at(1, 62, 37, 5), "Keep Previous Trace", "", 4, 0, 999,
                    tooltip="When a trigger restarts the sweep, keep the previous sweep, faded, behind the new one")
    items = [label("Mode", at(2, 1, 15, 5), h_align=0), mode_c, voice_l, voice_c, label("Y-Axis Scale", at(2, 25, 16, 5), h_align=0),
             axis_c, log_group, lin_group, zoom_l, zoom_c, amount_l, n_time, n_beats, t_keep]
    root = group(items, border=1, brightness=0)
    ex = [expression("CAN_BE_POLYPHONIC", voice_c, ENABLED), expression("MAX_Y_DB + RANGE_Y_DB", n_range, VALUE_TEXT),
          expression("CAN_BE_POLYPHONIC", voice_l, ENABLED), expression("Y_AXIS_MODE==1", log_group, VISIBLE),
          expression("Y_AXIS_MODE==0", lin_group, VISIBLE), expression("MODE == 0 && GATE_IN_connected", t_keep, ENABLED),
          expression("ZOOM_MODE == 0", n_beats, VISIBLE), expression("ZOOM_MODE == 1", n_time, VISIBLE)]
    ex += [expression("MODE == 0", w, ENABLED) for w in (zoom_l, zoom_c, amount_l, n_time, n_beats)]
    return panel("Inspector", root, 39, 69, ex)


EMBED_W, EMBED_H = 80, 45


def _embed(osc):
    """For a main slot of a device built by Grid Device Builder: the top 6 cells left to the slot's header (as Bitwig's own
    Embed panels), then the displays. The module name is the root's title. The displays only: the ports and settings stay
    on the module. Resizable: at its smallest it is EMBED_W x EMBED_H, as before; a slot marked to fill (Grid Device
    Builder's Fill) grows the displays with the slot."""
    lin, log, ex = _displays(osc, size(10, 15, True, True), size(10, 15, True, True))
    inner = box([lin, log], size(EMBED_W - 2, EMBED_H - 7, True, True))
    row = box([gap(size(1, 1)), inner, gap(size(1, 1))], size(EMBED_W, EMBED_H - 7, True, True))
    root = box([gap(size(EMBED_W, 6, True)), row, gap(size(EMBED_W, 1, True))], horizontal=False)
    root.set(6226, size(EMBED_W, EMBED_H, True, True))
    root.set(6228, byte(1))
    root.set(10213, boolean(True))
    root.set(10214, boolean(True))
    root.set(6243, boolean(True))
    root.set(6522, i16(998))
    return panel("Embed", root, EMBED_W, EMBED_H, ex + [expression("DEVICE_NAME", root, TITLE)], resizable=True)
