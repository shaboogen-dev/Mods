"""Reads the Oscilloscope+ module and Beat Oscilloscope device files back with our own reader and checks what they hold against the rules.

  python structure.py "<Oscilloscope+.bwmodule>" ["<Beat Oscilloscope.bwdevice>"]

Bitwig's own reader (ModuleCheck) proves a file reads, and panel/PanelCheck.java compares it with Bitwig's Oscilloscope in
Bitwig's model; this checks the file itself: every component is a child of the module (Bitwig builds its network from
that list), the program's declared ports match its text and its connections, Bitwig's scope atom is fed by the program's
five outputs in Bitwig's order, the 16 oscilloscope atoms take their turn's code word in A and the signal in B and
nothing else (as in a working device of Bitwig's users), each display holds Bitwig's traces (shown in Pitch mode) and the
scope marker naming the module's ports and parameters, every expression names a parameter or port of the module, and the
rules that no decimal parameter feeds a Nitro value input (it crashes Bitwig's engine) and no program sets a parameter it
reads (Bitwig refuses the graph).
"""
from __future__ import annotations

import re
import struct
import sys


class O:
    def __init__(self, cid, n):
        self.cid, self.n, self.f = cid, n, {}

    def __repr__(self):
        return f"<{self.cid}#{self.n}>"


class Reader:
    def __init__(self, b: bytes):
        self.b, self.i, self.objs = b, 0, {}

    def u8(self): v = self.b[self.i]; self.i += 1; return v
    def i16(self): v = struct.unpack_from(">h", self.b, self.i)[0]; self.i += 2; return v
    def i32(self): v = struct.unpack_from(">i", self.b, self.i)[0]; self.i += 4; return v
    def i64(self): v = struct.unpack_from(">q", self.b, self.i)[0]; self.i += 8; return v
    def f32(self): v = struct.unpack_from(">f", self.b, self.i)[0]; self.i += 4; return v
    def f64(self): v = struct.unpack_from(">d", self.b, self.i)[0]; self.i += 8; return v

    def text(self):
        n = self.i32()
        if n < 0:
            n &= 0x7FFFFFFF
            s = self.b[self.i:self.i + 2 * n].decode("utf-16-be"); self.i += 2 * n
        else:
            s = self.b[self.i:self.i + n].decode("latin-1"); self.i += n
        return s

    def obj(self, cid=None):
        cid = self.i32() if cid is None else cid
        o = O(cid, len(self.objs) + 1)
        self.objs[o.n] = o
        if cid == 4:
            self.text()
        while True:
            k = self.i32()
            if k == 0:
                return o
            if k == 1:
                k = self.text()
            o.f[k] = self.value(self.u8())

    def value(self, t):
        if t == 1: return self.u8()
        if t == 2: return self.i16()
        if t == 3: return self.i32()
        if t == 4: return self.i64()
        if t == 5: return self.u8() != 0
        if t == 6: return self.f32()
        if t == 7: return self.f64()
        if t == 8: return self.text()
        if t == 9: return self.obj()
        if t == 10: return None
        if t == 11: return ("ref", self.i32())
        if t == 13: n = self.i32(); v = self.b[self.i:self.i + n]; self.i += n; return v
        if t == 18:
            items = []
            while True:
                tag = self.i32()
                if tag == 3: return items
                if tag == 1: items.append(("ref", self.i32()))
                elif tag in (0, 2, 5): raise ValueError(f"list tag {tag} not used by us")
                else: items.append(self.obj(tag))
        if t == 21: return (self.i64(), self.i64())
        if t == 22: return tuple(self.f32() for _ in range(4))
        if t == 23: n = self.i32(); return [self.f32() for _ in range(n)]
        raise ValueError(f"type {t}")


def read(path):
    b = open(path, "rb").read()
    h = b[:42].decode("ascii")
    assert h[:4] == "BtWg" and int(h[4:8], 16) == 3 and int(h[8:12], 16) == 2, h
    off = int(h[16:24], 16)
    meta = Reader(b[42:off - 5001]).obj()
    assert b[off - 5001:off] == b" " * 5000 + b"\n"
    r = Reader(b[off:])
    body = r.obj()
    assert r.i == len(b) - off, "trailing bytes"
    return meta, body, r.objs


def walk(o, seen=None):
    seen = set() if seen is None else seen
    if id(o) in seen:
        return
    seen.add(id(o))
    yield o
    for k, v in o.f.items():
        if k == 6270:  # a pop-out button's panel is a panel of its own
            continue
        for x in (v if isinstance(v, list) else [v]):
            if isinstance(x, O):
                yield from walk(x, seen)


FAIL = []


def expect(cond, msg):
    if not cond:
        FAIL.append(msg)


def check(path):
    meta, body, objs = read(path)
    deref = lambda v: objs[v[1]] if isinstance(v, tuple) and v[0] == "ref" else v
    expect(meta.f["device_name"] == "Oscilloscope+" and meta.f["type"] == "application/bitwig-module", "metadata")
    children = [deref(c) for c in body.f[173]]
    ids = {id(c) for c in children}

    def sources(c):
        s = c.f.get(6194)
        return [deref(deref(x).f[248]) for x in (s.f.get(614, []) if s else [])]

    # Every component that feeds another is a child of the module.
    for c in children:
        for s in sources(c):
            expect(s is None or id(s) in ids, f"component {getattr(s, 'cid', None)} feeding {c.cid} isn't a child of the module")
    ports_in = {c.f[7124]: c for c in children if c.cid == 2002}
    ports_out = {c.f[3640]: c for c in children if c.cid == 2000}
    params = {c.f[701]: c for c in children if c.cid in (394, 87, 180, 289)}
    expect(sorted(ports_in) == ["GATE_IN", "IN", "IN2"] and sorted(ports_out) == ["OUT", "OUT2"], f"ports {sorted(ports_in)} {sorted(ports_out)}")
    expect(sorted(params) == sorted(["DISPLAY_MODE", "STEREO", "MODE", "Y_BIPOLAR", "Y_RANGE_LIN", "Y_AXIS_MODE", "RANGE_Y_DB", "MAX_Y_DB", "KEEP",
                                     "ZOOM_MODE", "WINDOW_HZ", "WINDOW_BEATS"]), f"parameters {sorted(params)}")
    expect(params["KEEP"].f[210] is False, "KEEP defaults to off")
    expect(params["ZOOM_MODE"].cid == params["MODE"].cid, "ZOOM_MODE a choice parameter, as MODE")
    # The parameter IDs a project saved with 0.3 holds: all kept but WINDOW_SYNC (replaced by ZOOM_MODE) and WINDOW_MS (by
    # WINDOW_HZ: Time mode's amount in Hz).
    expect(set(params) >= {"DISPLAY_MODE", "STEREO", "MODE", "Y_BIPOLAR", "Y_RANGE_LIN", "Y_AXIS_MODE", "RANGE_Y_DB", "MAX_Y_DB", "KEEP",
                           "WINDOW_BEATS"} and "WINDOW_MS" not in params, "0.3's parameter IDs kept, WINDOW_MS replaced by WINDOW_HZ")
    # The Inspector, top to bottom: Mode, Voice Shown, Y-Axis Scale, Range, Zoom Mode, Zoom Amount, Keep Previous Trace;
    # Zoom Mode drawn as Mode is (the same item, the same width).
    insp = deref(body.f[9820])
    bound, ys = {}, {}

    xs = {}

    def place(x, y0, x0=0):   # items with their place in the Inspector (a group's items are placed inside it)
        lay = deref(x.f.get(6226))
        y = y0 + (lay.f.get(6216, 0) if isinstance(lay, O) else 0)
        ys[id(x)] = y
        xs[id(x)] = (x0 + (lay.f.get(6215, 0) if isinstance(lay, O) else 0), lay.f.get(6217, 0) if isinstance(lay, O) else 0)
        for v in x.f.values():
            v = deref(v)
            if isinstance(v, O) and v.cid in (394, 87, 180, 289) and v.f.get(701):
                bound.setdefault(v.f[701], []).append(x)
        for k in x.f.get(6221, []):
            place(deref(k), y, xs[id(x)][0])
    place(deref(insp.f[6212]), 0)
    top = lambda pid: min(ys[id(x)] for x in bound[pid])
    order = ["MODE", "DISPLAY_MODE", "Y_AXIS_MODE", "Y_RANGE_LIN", "ZOOM_MODE", "WINDOW_BEATS", "KEEP"]
    expect(all(p in bound for p in order) and [top(p) for p in order] == sorted(top(p) for p in order) and len({top(p) for p in order}) == len(order),
           f"Inspector order {[(p, top(p) if p in bound else None) for p in order]}")
    zm, md = bound.get("ZOOM_MODE", [None])[0], bound.get("MODE", [None])[0]
    expect(zm is not None and md is not None and zm.cid == md.cid and deref(zm.f[6226]).f.get(6217) == deref(md.f[6226]).f.get(6217),
           "Zoom Mode drawn as Mode: the same chooser, the same width")
    expect(top("WINDOW_HZ") == top("WINDOW_BEATS"), "Zoom Amount: beats and Hz in the same place, one shown by ZOOM_MODE")
    field = lambda pid: xs[id(max(bound[pid], key=lambda x: ys[id(x)]))]
    expect(field("WINDOW_HZ") == field("WINDOW_BEATS") == field("Y_RANGE_LIN"),
           f"Zoom Amount's field lines up with Range's: x and width in cells {field('WINDOW_HZ')}, {field('WINDOW_BEATS')}, Range {field('Y_RANGE_LIN')}")
    check_hz(params["WINDOW_HZ"], deref)
    expect(params["WINDOW_BEATS"].cid == 289 and params["WINDOW_BEATS"].f[712] == 4.0, "the window in beats: a decimal parameter, 4 beats (one bar)")
    expect(params["WINDOW_HZ"].f[7489] and params["WINDOW_BEATS"].f[7489], "the window is automatable")

    programs = [c for c in children if c.cid == 1721]
    expect(len(programs) == 1, f"{len(programs)} programs")
    atom = programs[0]
    text = atom.f[10421][1:].decode()
    ins = [deref(p).f[8557] for p in atom.f[15756]]
    outs = [deref(p).f[8557] for p in atom.f[15757]]
    expect(ins == re.findall(r"^\s*(?:audio|value|event)_inport\s+\S+\s+(\w+);", text, re.M), f"program inputs {ins}")
    expect(outs == re.findall(r"^\s*(?:audio|value|event)_outport\s+\S+\s+(\w+)", text, re.M), f"program outputs {outs}")
    src = sources(atom)
    expect(len(src) == len(ins), "one connection per program input")
    expect([s.cid for s in src[:6]] == [2077, 3469, 2077, 3469, 2077, 2077], f"voice reducers {[s.cid for s in src[:6]]}")
    expect([sources(s)[0].f.get(7124) or sources(s)[0].f.get(9794) for s in src[:6]] == ["IN", "IN", "IN2", "IN2", "PITCH_IN", "GATE_IN"],
           "reducers on IN, IN, IN2, IN2, the device's pitch and Trigger In")
    expect([s.f.get(701) for s in src[6:9]] == ["DISPLAY_MODE", "STEREO", "MODE"], "value inputs wired")
    conns = [deref(c) for c in atom.f[6194].f[614]]
    expect([src[k] for k in (9, 10, 11)] == [ports_in["GATE_IN"], ports_in["IN"], ports_in["IN2"]] and all(conns[k].f[249] == 1 for k in (9, 10, 11)),
           "triggerPlugged, in1IsConnected, in2IsConnected from the ports' connected outputs")
    expect(not [c for c in children if c.cid in (4656, 1815)], "no array readout, no observer")
    wired = lambda s: [deref(x).f[249] for x in s.f[6194].f[614]]
    light = [c for c in children if c.cid == 2072]
    expect(len(light) == 1 and all(x is atom for x in sources(light[0])) and wired(light[0]) == [0, 1, 2, 3, 4],
           "Bitwig's atom OSC takes the program's outputs 0-4: signals, free running, trigger, period")
    full = [c for c in children if c.cid == 1654]
    expect(len(full) == 16, f"{len(full)} oscilloscope atoms (16: eight per signal)")
    for k, f in enumerate(full):
        sig, turn = divmod(k, 8)
        fs = sources(f)
        expect(len(fs) == 11 and fs[0] is atom and fs[1] is atom and all(x is None for x in fs[2:]), f"atom {k}: A and B from the program, the rest unconnected")
        expect(outs[wired(f)[0]] == f"code{turn}" and outs[wired(f)[1]] == f"out{sig + 1}", f"atom {k}: A = code{turn}, B = out{sig + 1}")
        expect(set(f.f) == {6194, 607}, f"atom {k}: fields {sorted(f.f)} (as in a working device: settings and 607 only)")
    for p, c in (("OUT", "IN"), ("OUT2", "IN2")):
        a = sources(ports_out[p])[0]
        expect(a.cid == 308 and sources(a)[0] is ports_in[c], f"{p} is {c} through")

    # The rules.
    for prog in programs:
        set_by_prog = {id(c) for c in children if any(s is prog for s in sources(c)) and c.cid in (394, 87, 180, 289, 1870)}
        for port, s in zip([deref(q) for q in prog.f[15756]], sources(prog)):
            expect(not (port.f[8561] == 3 and s is not None and s.cid in (289, 2037)),
                   f"a decimal parameter wired into the value input {port.f[8557]}: crashes Bitwig's engine")
            expect(not (s is not None and id(s) in set_by_prog and s.cid != 1870), f"the program reads {port.f[8557]}, a parameter it sets")

    panels = [deref(p) for p in body.f[6213]]
    expect([p.f[6211] for p in panels] == ["Panel", "Inspector", "Embed"], f"panels {[p.f[6211] for p in panels]}")
    expect(deref(body.f[9820]) is panels[1] and deref(body.f[11465]) is panels[2], "Inspector and Embed panels")
    names = set(params) | set(ports_in) | set(ports_out) | {"DEVICE_NAME", "CAN_BE_POLYPHONIC"}
    for p in panels:
        items = {id(x) for x in walk(p.f[6212])}
        for e in [deref(e) for e in p.f[6277]]:
            expect(id(deref(e.f[6275])) in items, f"{p.f[6211]}: expression on an item outside the panel")
            for word in re.findall(r"[A-Z][A-Z0-9_]+", e.f[6274]):
                word = word.rstrip("_")   # IN_color, IN_connected: a port's attributes
                expect(word in names, f"{p.f[6211]}: expression names {word}")
    expect(panels[0].f[10404] and panels[0].f[10405], "panel resizable, as Bitwig's")
    root = deref(panels[2].f[6212])
    # A resizable Embed (Grid Device Builder's Fill grows it): a flexible column whose smallest layout is the panel's own
    # size, so a slot without Fill shows it as before; the top cells are a gap, left to the slot's header.
    kids = [deref(x) for x in root.f[6221]]
    expect(root.cid == 1679 and root.f[6228] == 1 and root.f[6522] == 998 and not root.f[6209], "Embed: a flexible column root, framed as Bitwig's")
    expect(root.f[6226].cid == 1695 and root.f[6226].f[6217] == panels[2].f[6232] and root.f[6226].f[6218] == panels[2].f[6233]
           and root.f[6226].f[7552] and root.f[6226].f[7553], "Embed: the root's rect is the panel's size and grows both ways")
    expect(panels[2].f[10404] and panels[2].f[10405], "Embed: resizable (width and height)")
    expect(panels[2].f[6233] <= 53, f"Embed at most 53 cells tall ({panels[2].f[6233]})")
    expect(kids and kids[0].cid == 1686 and kids[0].f[6226].f[6218] >= 5, "Embed: the top 5 cells (at least) are a gap, left to the slot's header")
    expect(all(k.f[6226].cid == 1695 for k in kids) and sum(k.f[6226].f[6218] for k in kids) == panels[2].f[6233],
           "Embed: at its smallest exactly the panel's height (its rows' heights add up)")
    markers = 0
    for p in (panels[0], panels[2]):
        displays = [x for x in walk(p.f[6212]) if x.cid == 1804]
        expect(len(displays) == 2, f"{p.f[6211]}: two displays")
        for d in displays:
            kids = [deref(k) for k in d.f[6221]]
            ts = [k for k in kids if k.cid == 2075]
            expect(len(ts) == 3 and all(deref(t.f[7561]) is light[0] for t in ts), f"{p.f[6211]}: Bitwig's three traces of OSC per display")
            last = kids[-1]
            help_id = str(last.f.get(10543, ""))
            expect(last.cid == 1681 and help_id.startswith("nitro.item:scope "), f"{p.f[6211]}: the scope marker, last in the display")
            settings = dict(x.split("=", 1) for x in help_id.split()[1:])
            expect(settings.get("scale") in ("linear", "log") and all(settings.get(k) in names for k in ("in1", "in2", "stereo", "keep", "sync", "hz", "beats"))
                   and "time" not in settings and "color1" not in settings,
                   f"{p.f[6211]}: the marker's settings name the module's ports and parameters: {settings}")
            markers += 1
        exprs = [deref(e) for e in p.f[6277]]
        on = lambda e: deref(e.f[6275])
        vis = [e for e in exprs if on(e).cid == 2075 and e.f[6316] == 6309]
        expect(len(vis) == 6 and all(e.f[6274].endswith("(MODE == 1)") for e in vis), f"{p.f[6211]}: Bitwig's traces show in Pitch mode only")
    expect(markers == 4, f"{markers} scope markers (two displays, face and Embed)")


PARAMS = (394, 87, 180, 289)


def check_hz(p, deref):
    """WINDOW_HZ: as Bitwig's own scope's Scaling, a pitch in semitones (69: 440 Hz) shown in Hz (domain 2, unit 4); its
    default the window of one bar at 128 BPM (1.875 s, 0.533 Hz); from a window of about 8 s to about 1 ms."""
    import math
    vt = deref(p.f[702])
    hz = lambda k: 440 * 2 ** ((k - 69) / 12)
    expect(p.cid == 289 and vt.f[294] == 2 and vt.f[295] == 2 and vt.f[296] == 4, "WINDOW_HZ: a pitch shown in Hz, as Bitwig's scope's Scaling")
    expect(abs(1 / hz(p.f[712]) - 1.875) < 1e-9 and abs(1 / hz(vt.f[891]) - 1.875) < 1e-9, f"WINDOW_HZ: by default {hz(p.f[712]):.4f} Hz, a 1.875 s window")
    expect(7.5 < 1 / hz(vt.f[292]) <= 8 and 1 / hz(vt.f[293]) < 0.001 and vt.f[4433], f"WINDOW_HZ: {hz(vt.f[292]):.3f} Hz to {hz(vt.f[293]):.0f} Hz, smoothed")


def bound_places(root, deref):
    """Each parameter ID -> the (x, y, width) of the items bound to it, in cells from root (a group's items are placed
    inside it)."""
    out = {}

    def place(x, x0, y0):
        lay = deref(x.f.get(6226))
        grid = isinstance(lay, O) and lay.cid == 1694
        px, py = (x0 + lay.f.get(6215, 0), y0 + lay.f.get(6216, 0)) if grid else (x0, y0)
        w = lay.f.get(6217, 0) if isinstance(lay, O) else 0
        for v in x.f.values():
            v = deref(v)
            if isinstance(v, O) and v.cid in PARAMS and v.f.get(701):
                out.setdefault(v.f[701], []).append((px, py, w))
        for k in x.f.get(6221, []):
            place(deref(k), px, py)
    place(root, 0, 0)
    return out


def _plain(o, dr):
    """An object as nested tuples, for comparing two files' objects (settings and item descriptions left out)."""
    if isinstance(o, list):
        return tuple(_plain(dr(x), dr) for x in o)
    if not isinstance(o, O):
        return o
    return (o.cid, tuple(sorted((k, _plain(dr(v) if not isinstance(v, list) else v, dr)) for k, v in o.f.items() if k not in (6194, 9824))))


DEVICE_PARAMS = ["COLOUR", "ON_RESET", "VIEW", "WINDOW"]       # the device's parameters, sorted
INSPECTOR_PARAMS = ["COLOUR", "ON_RESET", "VIEW", "WINDOW"]    # those in its Inspector, sorted
COLOURS = ["Red", "Orange", "Yellow", "Lime", "Green", "Mint", "Turquoise", "Blue", "Purple", "White"]
COLOUR_IDS = "0,1,2,9,3,10,11,4,5,6"   # Bitwig's display colours (float_core.display_color) of those, in its own order


def rects_of(group, deref):
    """A grid's items with their cells: (cid, x, y, w, h, item)."""
    out = []
    for x in [deref(k) for k in group.f[6221]]:
        lay = deref(x.f.get(6226))
        if isinstance(lay, O) and lay.cid == 1694:
            out.append((x.cid, lay.f[6215], lay.f[6216], lay.f[6217], lay.f[6218], x))
    return out


def clashes(rects, w, h):
    """Pairs of items sharing a cell, and items outside w x h."""
    clash = [(a[:5], b[:5]) for i, a in enumerate(rects) for b in rects[i + 1:]
             if a[1] < b[1] + b[3] and b[1] < a[1] + a[3] and a[2] < b[2] + b[4] and b[2] < a[2] + a[4]]
    return clash, [r[:5] for r in rects if r[1] < 0 or r[2] < 0 or r[1] + r[3] > w or r[2] + r[4] > h]


def check_device(path, module_path=None):
    """The device file: Beat Oscilloscope, the base the user set (27 Nov) with 0.8's window choice: an audio effect whose
    scope restarts on the transport's grid, Window, On Reset and View in the Inspector, the display alone on the device and in
    the big view, the big view's choice of other instances saved in SOURCES."""
    meta, body, objs = read(path)
    deref = lambda v: objs[v[1]] if isinstance(v, tuple) and v[0] == "ref" else v
    expect(meta.f["device_name"] == "Beat Oscilloscope" and meta.f["type"] == "application/bitwig-device" and meta.f["device_type"] == "audio_to_audio",
           "metadata: an audio effect named Beat Oscilloscope")
    expect(body.cid == 151 and body.f[391] == 0 and body.f[14608] is True, "device_contents of an audio effect that never sleeps")
    expect(meta.f["device_category"] == "Analysis" and body.f[390] == "Analysis", "category Analysis, as Bitwig's Oscilloscope: its icon")
    children = [deref(c) for c in body.f[173]]
    ins_p, outs_p = [deref(p) for p in body.f[177]], [deref(p) for p in body.f[178]]
    expect([p.cid for p in ins_p] == [154, 154] and [deref(p.f[301]).cid for p in ins_p] == [242, 61],
           "input proxies: audio, then notes (Bitwig's model needs both; the notes go nowhere)")
    expect([p.cid for p in outs_p] == [50] and deref(outs_p[0].f[301]).cid == 242, "one output proxy: audio")
    ids = {id(c) for c in children} | {id(p) for p in ins_p}
    expect(not ({id(p) for p in ins_p + outs_p} & {id(c) for c in children}), "the proxies are the device's, not its children")

    def sources(c):
        st = c.f.get(6194)
        return [deref(deref(x).f[248]) for x in (st.f.get(614, []) if isinstance(st, O) else [])]

    def wired(c):
        return [deref(x).f[249] for x in c.f[6194].f[614]]

    for c in children + outs_p:
        for src in sources(c):
            expect(src is None or id(src) in ids, f"component {getattr(src, 'cid', None)} feeding {c.cid} is neither a child nor an input")
    params = {c.f[701]: c for c in children if c.cid in PARAMS}
    expect(sorted(params) == DEVICE_PARAMS, f"parameters: {DEVICE_PARAMS} only ({sorted(params)})")
    expect(not {"ZOOM_MODE", "WINDOW_BEATS", "WINDOW_HZ"} & set(params), "0.7's Unit, Beats and Rate removed (their IDs never reused)")
    on_reset = params.get("ON_RESET")
    reset_names = [deref(e).f[651] for e in deref(on_reset.f[702]).f[393]] if on_reset else []
    expect(reset_names == ["Clear", "Update"] and on_reset.f[457] == 0 and on_reset.cid == 180,
           f"On Reset: a choice, Clear, Update, Clear by default ({reset_names})")
    window = params.get("WINDOW")
    names = [deref(e).f[651] for e in deref(window.f[702]).f[393]] if window else []
    expect(window is not None and window.cid == 180 and names == ["1/16", "1/8", "1/4", "1/2", "1 Bar", "2 Bars", "4 Bars"]
           and window.f[457] == 4 and deref(window.f[702]).f[6958] == 4,
           f"Window: a choice, 1/16 to 4 Bars, 1 Bar by default ({names})")
    view = params.get("VIEW")
    view_names = [deref(e).f[651] for e in deref(view.f[702]).f[393]] if view else []
    expect(view is not None and view.cid == 180 and view_names == ["Lanes", "Overlay"] and view.f[457] == 0
           and deref(view.f[702]).f[6958] == 0 and view.f[7489] is False and view.f[7490] is False,
           f"View: a choice, Lanes, Overlay, Lanes by default, not automatable ({view_names})")
    descs = {pid: [deref(e).f.get(9824) for e in deref(params[pid].f[702]).f[393]] for pid in ("WINDOW", "COLOUR", "ON_RESET", "VIEW") if pid in params}
    expect(len(descs) == 4 and all(all(d in ("", None) for d in v) for v in descs.values()),
           f"the choices are names only, no descriptions (Window, Colour, On Reset, Multi Device View): {descs}")
    colour = params.get("COLOUR")
    colour_names = [deref(e).f[651] for e in deref(colour.f[702]).f[393]] if colour else []
    expect(colour is not None and colour.cid == 180 and colour_names == COLOURS and colour.f[457] == 1
           and deref(colour.f[702]).f[6958] == 1 and colour.f[7489] is False and colour.f[7490] is False,
           f"Colour: a choice of Bitwig's display colours in its own order, Orange by default (the trace's colour before 0.9), not automatable ({colour_names})")
    arrays = [c for c in children if c.cid == 1870]
    expect(len(arrays) == 1 and arrays[0].f[6614] == "SOURCES" and list(arrays[0].f[6609]) == [0.0] * 48 and arrays[0].f[6613] == 48
           and not sources(arrays[0]),
           "SOURCES: one float array (data_array_component), 48 floats, all empty, nothing wired to it")
    expect(not any(x is arrays[0] for c in children for x in sources(c)) if arrays else True, "nothing reads SOURCES but the item")

    programs = [c for c in children if c.cid == 1721]
    expect(len(programs) == 1, f"{len(programs)} programs")
    atom = programs[0]
    text = atom.f[10421][1:].decode()
    ins = [deref(p).f[8557] for p in atom.f[15756]]
    outs = [deref(p).f[8557] for p in atom.f[15757]]
    declared = lambda kind: re.findall(r"^\s*(?:audio|value|event)_" + kind + r"\s+\S+\s+(\w+)", text, re.M)
    expect(ins == declared("inport") == ["in", "playing", "beats", "barLength", "window"], f"program inputs {ins}")
    expect(outs == declared("outport") == ["thru", "out1", "out2"] + [f"code{i}" for i in range(8)], f"program outputs {outs}")
    doubles = [deref(p).f[8557] for p in atom.f[15756] if deref(p).f[10071]]
    expect(doubles == ["beats", "barLength"], f"the position and the bar length declared double: {doubles}")
    src = sources(atom)
    clock = [c for c in children if c.cid == 1839]
    expect(len(src) == len(ins), "one connection per program input")
    expect(len(clock) == 1 and clock[0].f[10070] is True, "the transport, beat time in double precision")
    expect(src[0] is ins_p[0], "the program takes the device's audio")
    expect(src[1:3] == [clock[0]] * 2 and wired(atom)[1:3] == [0, 1], "playing and beat time from the transport (0, 1)")
    expect(src[3] is clock[0] and wired(atom)[3] == 9, "the bar length from the transport (9)")
    expect(src[4] is window and [deref(q).f[8561] for q in atom.f[15756]][4] == 3, "Window, a choice, into a value input")
    expect(sources(outs_p[0]) == [atom] and wired(outs_p[0]) == [0] and outs[0] == "thru", "the device's output is the program's thru")
    expect(re.search(r"^\s*thru = in;", text, re.M) and len(re.findall(r"\bthru\b", text)) == 2, "thru is the input, set once and nowhere else")
    # out2 (the program's output 2: the transport's 1/16 count) reaches only the eight atoms of signal 2, as their B: nothing
    # audible, no device output (the device's outputs are thru alone), nothing a user could patch.
    readers = []
    for c in children + outs_p:
        st = c.f.get(6194)
        if not isinstance(st, O):
            continue
        for i, (x, w) in enumerate(zip(sources(c), wired(c))):
            if x is atom and w == 2:
                readers.append((c, i))
    expect(len(readers) == 8 and all(c.cid == 1654 and i == 1 for c, i in readers) and len(outs_p) == 1,
           f"out2 (the transport's 1/16 count) feeds only the 8 atoms of signal 2 as their B, and the device has one output, thru: {[(c.cid, i) for c, i in readers]}")
    expect(not [c for c in children if c.cid in (2072, 4656, 1815, 2075)], "no Bitwig scope atom of its own (no Pitch mode), no readout, no observer")
    expect(not re.search(r"\brunning\b|\bfree\b|freeRun|periodOut|pitch[A-Z]|DIAGNOSTIC|\bdiag", re.sub(r"//.*", "", text)), "the program's code has no free running, Pitch mode or readout")
    full = [c for c in children if c.cid == 1654]
    expect(len(full) == 16, f"{len(full)} oscilloscope atoms (16: eight per signal)")
    for k, f in enumerate(full):
        sig, turn = divmod(k, 8)
        fs = sources(f)
        expect(len(fs) == 11 and fs[0] is atom and fs[1] is atom and all(x is None for x in fs[2:]), f"atom {k}: A and B from the program, the rest unconnected")
        expect(outs[wired(f)[0]] == f"code{turn}" and outs[wired(f)[1]] == f"out{sig + 1}", f"atom {k}: A = code{turn}, B = out{sig + 1}")
        expect(set(f.f) == {6194, 607}, f"atom {k}: fields {sorted(f.f)}")
    set_by_prog = {id(c) for c in children if any(x is atom for x in sources(c)) and c.cid in PARAMS}
    for port, x in zip([deref(q) for q in atom.f[15756]], src):
        expect(not (port.f[8561] == 3 and x is not None and x.cid in (289, 2037)), f"a decimal parameter wired into the value input {port.f[8557]}")
        expect(not (x is not None and id(x) in set_by_prog), f"the program reads {port.f[8557]}, a parameter it sets")

    panels = [deref(p) for p in body.f[6213]]
    expect([p.f[6211] for p in panels] == ["Main", "Maximized", "Inspector"], f"panels {[p.f[6211] for p in panels]}")
    main, big, insp_p = panels
    expect(deref(body.f[9820]) is insp_p, "the Inspector panel is the device's inspector_panel, as Bitwig's Oscilloscope sets it")
    expect(deref(body.f[7549]) is big and body.f[10663] is True and big.f[10404] and big.f[10405],
           "the maximized panel: Bitwig shows it in the device's own window, resizable both ways")
    expect(main.f[6233] == 53 and main.f[6232] == 85 and not main.f[10404] and not main.f[10405], "Main: 85 x 53 cells")
    for p, border in ((main, 0), (big, 1)):
        root = deref(p.f[6212])
        if p is big:
            expect(not bound_places(root, deref) and all(x.cid in (1679, 1804, 1805, 1681, 1695, 1803) for x in walk(root)),
                   f"{p.f[6211]}: the display alone, no controls")
        else:
            expect(sorted(bound_places(root, deref)) == ["COLOUR", "WINDOW"], f"Main: Window and Colour its only controls ({sorted(bound_places(root, deref))})")
        displays = [x for x in walk(root) if x.cid == 1804]
        expect(len(displays) == 1, f"{p.f[6211]}: one display")
        for d in displays:
            kids = [deref(k) for k in d.f[6221]]
            axes_ = [k for k in kids if k.cid == 1805]
            expect(d.f[6245] == 3 and d.f[10213] is False and d.f[10214] is False and d.f[6228] == border
                   and all(d.f[k] is True for k in (10289, 10290, 10291, 10292)) and d.f[6508] == -1.0 and d.f[6509] == 1.0
                   and len(axes_) == 1 and axes_[0].f[6888] is False and axes_[0].f[6889] is True,
                   f"{p.f[6211]}: the display as Bitwig's Oscilloscope device's: black (brightness 3, border {border}), all margins, the y axis only, -1 to 1")
            last = kids[-1]
            help_id = str(last.f.get(10543, ""))
            expect(last.cid == 1681 and help_id.startswith("nitro.item:scope "), f"{p.f[6211]}: the scope marker, last in the display")
            settings = dict(x.split("=", 1) for x in help_id.split()[1:])
            expect(settings == {"scale": "linear", "window": "WINDOW", "windows": "0.25,0.5,1,2,1bar,2bar,4bar",
                                "update": "ON_RESET", "color1": "1", "color2": "1", "colour": "COLOUR", "colours": COLOUR_IDS, "wheel": "off", "count": "2",
                                **({} if p is main else {"view": "VIEW", "sources": "SOURCES"})},
                   f"{p.f[6211]}: the marker reads Window (its choices in the program's order), On Reset and Colour (its palette ids in order), the wheel left to Bitwig in both, View and SOURCES in the big view only: {settings}")
        expect(not p.f[6277], f"{p.f[6211]}: no expressions")
    main_root = deref(main.f[6212])
    outer = [deref(k) for k in main_root.f[6221]]
    wide = outer[0] if len(outer) == 1 else None
    inner = [deref(k) for k in wide.f[6221]] if wide is not None else []
    expect(wide is not None and wide.f[6228] == 1 and wide.f[10212] == 1 and wide.f[6245] == 3 and wide.f[6209] is False
           and deref(wide.f[6226]).f[6217] == 85 and deref(wide.f[6226]).f[6218] == 53 and len(inner) == 2 and inner[0].cid == 1804,
           "Main: Bitwig's Wide-view box (85 x 53, a border, corner radius 1, brightness 3: it paints the black) holding the display, then the bar, as Bitwig's rows sit on its black")
    # The bar under the display, inside the black box: a grid 85 x 7 with no border of its own (transparent on the black),
    # two pairs of a label and its drop-down, the pairs equidistant, tidy.
    bar = inner[1] if len(inner) == 2 else None
    bar_lay = deref(bar.f[6226]) if bar is not None else None
    expect(bar is not None and bar.cid == 1681 and bar.f[6228] == 0 and bar_lay.f[6217] == 85 and bar_lay.f[6218] == 7,
           "Main: the bar a grid 85 x 7 in the black box under the display, no border (transparent)")
    br = rects_of(bar, deref) if bar is not None else []
    clash, outside = clashes(br, 85, 7)
    bound = [next((v.f[701] for v in map(deref, r[5].f.values()) if isinstance(v, O) and v.cid in PARAMS and v.f.get(701)), None) for r in br]
    expect(len(br) == 4 and [r[0] for r in br] == [1683, 1714, 1683, 1714] and bound == [None, "WINDOW", None, "COLOUR"] and not clash and not outside,
           f"Main's bar: the Window label and drop-down, then Colour's, inside 85 x 7, none overlapping: {[r[:5] for r in br]} {bound}, clashes {clash}, outside {outside}")
    if len(br) == 4:
        pairs = [(br[0], br[1]), (br[2], br[3])]
        texts = [l[5].f.get(6219) for l, _ in pairs]
        same_row = all(l[2] == d[2] and l[4] == d[4] == 5 and l[1] + l[3] <= d[1] for l, d in pairs)
        label_style = all(l[5].f.get(6400) == 2 and l[5].f.get(6520) == 8 and l[5].f.get(7188) == 0 for l, _ in pairs)
        value_gaps = [d[1] - (l[1] + l[3]) for l, d in pairs]
        spans = [(l[1], d[1] + d[3]) for l, d in pairs]
        halves = [(0, 42), (43, 85)]   # the bar split in two
        margins = [(b - h0, h1 - e) for (b, e), (h0, h1) in zip(spans, halves)]
        widths = {e - b for b, e in spans}
        expect(texts == ["Window", "Colour"] and same_row and label_style and len(set(value_gaps)) == 1 and value_gaps[0] >= 3
               and all(m[0] == m[1] for m in margins) and len(widths) == 1 and br[0][2] == 7 - (br[0][2] + br[0][4]),
               f"Main's bar: two halves (0..42, 43..85), each pair centred in its half (margins {margins}), the same width; each label right-aligned (2), colour 8, font 0, the same gap to its value in both ({value_gaps} cells); centred in the bar's height: {texts}")
        expect(all(d[5].f[6262] == 0 and d[5].f[6266] == 7 and d[5].f[7528] == 999 and d[5].f[11012] == 255 for _, d in pairs),
               "Main's bar: the drop-downs plain (popup_chooser_style 7: no button behind the text), otherwise Bitwig's Oscilloscope device's fields")
    big_outer = [deref(k) for k in deref(big.f[6212]).f[6221]]
    expect(deref(big.f[6212]).f[9821] is True and len(big_outer) == 1 and big_outer[0].f[9821] is True
           and deref(big_outer[0].f[6226]).f[7552] and deref(big_outer[0].f[6226]).f[7553],
           "the big view as Bitwig's Oscilloscope's maximized panel: a box with gaps, the display taking all the space")
    insp = bound_places(deref(insp_p.f[6212]), deref)
    expect(sorted(insp) == INSPECTOR_PARAMS and insp_p.f[6232] == 39 and insp_p.f[6233] == 33,
           f"Inspector (39 x 33): {INSPECTOR_PARAMS} only ({sorted(insp)})")
    # Window is a drop-down (popup_chooser_panel_item, 1714, as Bitwig's Oscilloscope device's), On Reset and View buttons.
    kinds = {}
    for x in walk(deref(insp_p.f[6212])):
        for v in x.f.values():
            v = deref(v)
            if isinstance(v, O) and v.cid in PARAMS and v.f.get(701) and x.cid in (1712, 1714):
                kinds[v.f[701]] = x.cid
    expect(kinds == {"WINDOW": 1714, "COLOUR": 1714, "ON_RESET": 1712, "VIEW": 1712},
           f"Inspector: Window and Colour drop-downs (1714), On Reset and View rows of buttons (1712): {kinds}")
    win = next((x for x in walk(deref(insp_p.f[6212])) if x.cid == 1714), None)
    expect(win is not None and win.f[6262] == 0 and win.f[6266] == 4 and win.f[7528] == 999 and win.f[11012] == 255,
           "Window's drop-down has the fields of Bitwig's Oscilloscope device's own (label style text, style flat, colour default)")
    # Nothing overlaps: every item's cells inside the panel, no two items sharing a cell.
    rects = rects_of(deref(insp_p.f[6212]), deref)
    clash, outside = clashes(rects, 39, 33)
    expect(len(rects) == 8 and not clash and not outside,
           f"Inspector: its 8 items (4 labels, 4 controls) inside 39 x 33, none overlapping: clashes {clash}, outside {outside}")
    # Window and Colour each on one row: the label on the left, the drop-down on its right, the same cells high.
    texts = [r[5].f.get(6219) for r in rects if r[0] == 1683]
    expect(texts == ["Window", "Colour", "On Reset", "Multi Device View"],
           f"Inspector: the labels Window, Colour, On Reset and Multi Device View (View's label; its parameter keeps ID VIEW and its values): {texts}")
    drops = [r for r in rects if r[0] == 1714]
    expect(len(drops) == 2 and all(r[1] + r[3] == 38 for r in drops),
           f"Inspector: Window's and Colour's drop-downs flush with the right edge of the rows (cell 38, where the buttons end): {[r[:5] for r in drops]}")
    for k, name in ((0, "Window"), (2, "Colour")):
        lab, drop = (rects[k], rects[k + 1]) if len(rects) > k + 1 else (None, None)
        expect(lab is not None and lab[0] == 1683 and drop[0] == 1714 and lab[2] == drop[2] and lab[4] == drop[4] and lab[1] + lab[3] <= drop[1],
               f"Inspector: {name}'s label and drop-down on one row, the label on the left: {lab and lab[:5]}, {drop and drop[:5]}")
    expect(not insp_p.f[6277], "Inspector: no expressions")


if __name__ == "__main__":
    for p in sys.argv[1:]:
        if p.endswith(".bwdevice"):
            check_device(p, next((q for q in sys.argv[1:] if q.endswith(".bwmodule")), None))
        else:
            check(p)
    if FAIL:
        print("STRUCTURE_FAIL")
        for f in FAIL:
            print("  " + f)
        sys.exit(1)
    print("STRUCTURE_OK: every component a child of the module; the program's ports and wiring as declared; Bitwig's atom OSC as Bitwig's "
          "Oscilloscope feeds it; 16 oscilloscope atoms, A from the turn's code word and B from the signal, nothing else connected; Bitwig's "
          "traces in Pitch mode only; the scope marker last in each display, naming the module's ports and parameters; the window parameters; "
          "expressions name the module's parameters and ports; no decimal parameter into a value input; no program reads what it sets")
    if any(p.endswith(".bwdevice") for p in sys.argv[1:]):
        print("STRUCTURE_OK (device): an audio effect, the audio in and out (the program's thru); Window (1/16 to 4 Bars, 1 Bar by "
              "default), On Reset, View (Lanes, Overlay) and Colour (Bitwig's display colours, Orange); SOURCES, 48 empty floats; Unit, Beats and Rate gone; the program's inputs (playing, position and bar length from the "
              "transport, Window) and outputs; no Pitch mode, free running or readout; the 16 atoms; the two rules; Main and the big "
              "view the black display, as Bitwig's Oscilloscope device's, the marker reading Window and Colour, the wheel Bitwig's, the big view's also View and SOURCES; "
              "Main's bar of Window and Colour, equidistant, tidy; the Inspector Window, Colour, On Reset and View; category Analysis")
