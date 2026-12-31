"""Reads a module file back with our own reader and checks the piano roll's panel as declared.

  python structure.py <Pitches+.bwmodule>

Bitwig's own reader (ModuleCheck) proves a file reads; this proves what it holds: the piano-roll item of Framework:
Nitro Devices in the panel, the pop-out editor and the Embed panel (an empty group whose help ID names the item and
settings that name this module's own IDs), the ROLL array, the playhead observer, every expression naming a parameter
of the module, the Nitro programs' ports matching their connections, the Embed panel's layout rules, and the rule that
no decimal parameter feeds a Nitro value input (it crashes Bitwig's engine).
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


def check_piano_roll(path):
    meta, body, objs = read(path)
    deref = lambda v: objs[v[1]] if isinstance(v, tuple) and v[0] == "ref" else v
    expect(meta.f["device_name"] == "Pitches+" and meta.f["type"] == "application/bitwig-module", "metadata")
    children = [deref(c) for c in body.f[173]]
    ports_in = {c.f[7124]: c for c in children if c.cid == 2002}
    ports_out = {c.f[3640]: c for c in children if c.cid == 2000}
    params = {c.f[701]: c for c in children if c.cid in (394, 87)}
    arrays = {c.f[6614]: c for c in children if c.cid == 1870}
    atom = next(c for c in children if c.cid == 1721 and b"component pitches_plus\n" in c.f[10421])
    observers = [c for c in children if c.cid == 1815]

    expect(sorted(ports_in) == ["PHASE_IN"], f"inputs {sorted(ports_in)}")
    expect(sorted(ports_out) == ["GATE", "PITCH"], f"outputs {sorted(ports_out)}")
    expect(sorted(params) == sorted(["STEPS", "DEVICE_PHASE", "MUTE_WHEN_STOPPED", "SCROLL_Y", "ZOOM_Y"]), f"parameters {sorted(params)}")
    expect(sorted(arrays) == ["ROLL"] and len(arrays["ROLL"].f[6609]) == 128, "one array ROLL of 128")
    expect(set(arrays["ROLL"].f[6609][64:]) <= {0.0, 0.5, 1.0}, "ROLL[64..127] holds only 0, 0.5 and 1")

    text = atom.f[10421][1:].decode()
    ins = [deref(p).f[8557] for p in atom.f[15756]]
    outs = [deref(p).f[8557] for p in atom.f[15757]]
    declared_in = re.findall(r"^\s*(?:audio|value)_inport\s+\S+\s+(\w+);", text, re.M)
    declared_out = re.findall(r"^\s*(?:audio|value)_outport\s+\S+\s+(\w+)", text, re.M)
    expect(ins == declared_in, f"program inputs {ins} != text {declared_in}")
    expect(outs == declared_out, f"program outputs {outs} != text {declared_out}")
    src_of = [deref(deref(c).f[248]) for c in atom.f[6194].f[614]]
    expect(len(src_of) == len(ins), "one connection per program input")
    expect(src_of[0].f.get(7124) == "PHASE_IN", "phase input wired")
    expect(src_of[1].cid == 3300 and src_of[1].f[9794] == "PHASE_IN", "device phase")
    for i, n in {2: "DEVICE_PHASE", 3: "STEPS", 5: "MUTE_WHEN_STOPPED"}.items():
        expect(src_of[i].f.get(701) == n, f"input {ins[i]} wired to {n}")
    expect(src_of[4].f.get(6614) == "ROLL", "roll wired to ROLL")
    expect(src_of[6].cid == 1839, "transport")
    for j, p in enumerate(("PITCH", "GATE")):
        c = deref(ports_out[p].f[6194].f[614][0])
        expect(deref(c.f[248]) is atom and c.f[249] == j, f"{p} from program output {j}")
    expect(len(observers) == 1 and deref(deref(observers[0].f[6194].f[614][0]).f[248]) is atom
           and deref(observers[0].f[6194].f[614][0]).f[249] == 2, "the playhead observer reads stepOut")

    panels = [deref(p) for p in body.f[6213]]
    expect([p.f[6211] for p in panels] == ["Panel", "Inspector", "Embed", "Editor"], f"panels {[p.f[6211] for p in panels]}")
    expect(deref(body.f[9820]) is panels[1], "Inspector panel")
    expect(deref(body.f[11465]) is panels[2], "the Embed panel is the module's embed view (root field 11465)")
    observer_ids = {c.f.get(10303) for c in observers}
    for p in (panels[0], panels[3], panels[2]):
        items = list(walk(p.f[6212]))
        markers = [x for x in items if str(x.f.get(10543, "")).startswith("nitro.item:")]
        expect(len(markers) == 1 and markers[0].cid == 1681 and markers[0].f[6221] == [], f"{p.f[6211]}: one empty marker group for the roll")
        if markers:
            parts = markers[0].f[10543].split()
            kv = dict(x.split("=", 1) for x in parts[1:])
            expect(parts[0] == "nitro.item:piano-roll", f"{p.f[6211]}: the marker names the piano-roll item ({parts[0]})")
            expect(kv.get("array") in arrays and kv.get("steps") in params and kv.get("offset") in params and kv.get("range") in params
                   and kv.get("playhead") in observer_ids, f"{p.f[6211]}: the item's settings name this module's IDs: {kv}")
            if p is not panels[2]:
                expect(markers[0].f[6226].cid == 1695 and markers[0].f[6226].f[7552] and markers[0].f[6226].f[7553],
                       f"{p.f[6211]}: the roll's area takes the free space")
        for e in [deref(e) for e in p.f[6277]]:
            expect(id(deref(e.f[6275])) in {id(x) for x in items}, f"{p.f[6211]}: expression on an item outside the panel")
            for word in re.findall(r"[A-Z][A-Z_]+", e.f[6274]):
                expect(word in params or word == "DEVICE_NAME", f"{p.f[6211]}: expression names {word}, not a parameter")
    expect(panels[0].f[10404] and panels[0].f[10405], "panel resizable")
    triggers = {c.f[701]: c for c in children if c.cid == 239}
    expect(sorted(triggers) == ["NUDGE_DOWN", "NUDGE_UP"], f"trigger parameters {sorted(triggers)}")
    setter = next((c for c in children if c.cid == 1721 and b"component pitches_plus_setter" in c.f[10421]), None)
    expect(setter is not None, "the up / down program")
    if setter is not None:
        srcs = [deref(deref(c).f[248]) for c in setter.f[6194].f[614]]
        expect([s_.f.get(6614) or s_.f.get(701) for s_ in srcs] == ["ROLL", "NUDGE_UP", "NUDGE_DOWN"], "setter fed by ROLL and the two triggers")
        fed = [deref(deref(c).f[248]) for c in arrays["ROLL"].f[6194].f[614]]
        expect(len(fed) == 1 and fed[0] is setter, "ROLL takes the setter's array")
    embed = panels[2]
    root = deref(embed.f[6212])
    # A resizable Embed (Grid Device Builder's Fill grows it): a flexible column whose smallest layout is the panel's own
    # size, so a slot without Fill shows it as before; no title strip and the roll from the top, as Pitches' face.
    kids = [deref(x) for x in root.f[6221]]
    expect(root.cid == 1679 and root.f[6228] == 1 and root.f[6522] == 998 and not root.f[6209], "Embed: a flexible column root, framed as Bitwig's")
    expect(root.f[6226].cid == 1695 and root.f[6226].f[6217] == embed.f[6232] and root.f[6226].f[6218] == embed.f[6233]
           and root.f[6226].f[7552] and root.f[6226].f[7553], "Embed: the root's rect is the panel's size and grows both ways")
    expect(embed.f[10404] and embed.f[10405], "Embed: resizable (width and height)")
    expect(embed.f[6233] <= 53, f"Embed at most 53 cells tall ({embed.f[6233]})")
    expect(not root.f[6243] and not embed.f.get(6277), "Embed: no title strip (the root shows no title, nothing binds one)")
    row = [deref(x) for x in deref(kids[1]).f[6221]] if len(kids) == 3 else []
    expect(len(row) > 1 and str(row[1].f.get(10543, "")).startswith("nitro.item:piano-roll"), "Embed: the roll from the top, as Pitches' face")
    expect(all(k.f[6226].cid == 1695 for k in kids) and sum(k.f[6226].f[6218] for k in kids) == embed.f[6233],
           "Embed: at its smallest exactly the panel's height (its rows' heights add up)")
    # The rule (user test of 26 Nov): a decimal parameter wired into a Nitro value input crashes Bitwig's audio engine.
    for atom_ in (c for c in children if c.cid == 1721):
        for port, c in zip([deref(q) for q in atom_.f.get(15756, [])], atom_.f[6194].f[614]):
            src = deref(deref(c).f[248])
            expect(not (port.f[8561] == 3 and src is not None and src.cid in (289, 2037)),
                   f"a decimal parameter wired into the value input {port.f[8557]}: crashes Bitwig's engine")
    buttons = [x for x in walk(panels[3].f[6212]) if x.cid == 1880]
    expect(sorted((deref(x.f[6220]).f[701], x.f[6241]) for x in buttons) == [("NUDGE_DOWN", "↓"), ("NUDGE_UP", "↑")],
           "the editor's up and down buttons")
    expect(not [x for x in walk(panels[0].f[6212]) if x.cid == 1880], "no buttons in the face, as Pitches")
    numbers = [deref(x.f[6220]).f.get(701) for x in walk(panels[0].f[6212]) if x.cid == 1713]
    expect(numbers == ["SCROLL_Y"], f"the face shows only the display offset as a number field, as Pitches: {numbers}")
    labels = [x for x in walk(panels[1].f[6212]) if x.cid == 1683]
    expect(labels and all(x.f[6400] == 0 for x in labels), "Inspector labels left-aligned, as Pitches")
    widgets = [x for x in walk(panels[0].f[6212]) if x.cid == 2001]
    expect(len(widgets) == 3, f"3 port widgets, {len(widgets)}")
    return meta


if __name__ == "__main__":
    for p in sys.argv[1:]:
        check_piano_roll(p)
    if FAIL:
        print("STRUCTURE_FAIL")
        for f in FAIL:
            print("  " + f)
        sys.exit(1)
    print(f"STRUCTURE_OK: {len(sys.argv) - 1} file(s) read back; piano-roll items, array, observer, expressions, wiring, Embed panel and the value-input rule as declared")
