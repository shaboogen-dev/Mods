"""Numeric test of Oscilloscope+'s program, run as Bitwig's own compiler produced it.

check.py compiles src/generator/nitro/oscilloscope_plus.nitro with Bitwig's compiler (LLVM IR), clang compiles that IR
and drive.c into drive.exe, and this script feeds it signals, triggers and pitch glides.

  python program_test.py <drive.exe> <work folder>

Checked against a plain Python statement of the program, sample by sample: the signals, the eight code words (each
sample's position modulo 2^18, the trigger count at each rising edge of Trigger In, free running, the signals to draw;
positive in its atom's turn of 640 samples, negative otherwise) and the events to Bitwig's atom OSC (Pitch mode as
Bitwig's Oscilloscope; free running at Slow's period otherwise). Runs pass the position's wrap.

It also writes the program's output for long runs (bar sync at 128 and 90 BPM, a clock, free running) to the work folder
as traces for ItemCheck.java, which plays them through a model of Bitwig's oscilloscope atoms into the scope item's
history.
"""
from __future__ import annotations

import array
import json
import math
import subprocess
import sys
from pathlib import Path

BS = 64
SR = 48000
TURN, ATOMS, POSITIONS, SLOW = 640, 8, 262144, 480
FAIL: list[str] = []


def check(cond, what):
    if not cond:
        FAIL.append(what)
    return cond


def f32(x):
    return array.array("f", [x])[0]


def hertz(pitch):
    return f32(f32(2.0 ** f32(f32(pitch) * 10)) * f32(261.6255653))


class Run:
    """Feeds drive.exe. blocks: [((voice, stereo, mode, tic, in1c, in2c), [(a0, a1, b0, b1, gate, pitch)] * 64)]."""

    def __init__(self, exe, blocks, trace: Path):
        lines = [str(len(blocks))]
        for params, samples in blocks:
            lines.append(" ".join(str(int(x)) for x in params))
            lines += ["%.9g %.9g %.9g %.9g %.9g %.9g" % s for s in samples]
        p = subprocess.run([exe, str(trace)], input="\n".join(lines) + "\n", capture_output=True, text=True)
        if p.returncode:
            raise SystemExit(f"drive.exe failed ({p.returncode}): {p.stderr}")
        rows = p.stdout.splitlines()
        self.init = rows[0]
        self.trig, self.period, self.free = [], {}, {}
        for row in rows[1:]:
            t, e = row.split()
            t = int(t)
            if e == "T":
                self.trig.append(t)
            elif e[0] == "P":
                self.period[t] = int(e[1:])
            elif e[0] == "F":
                self.free[t] = int(e[1:])
        self.data = array.array("f")
        self.data.frombytes(trace.read_bytes())
        self.n = len(self.data) // 10

    def row(self, t):
        return self.data[10 * t:10 * t + 10]


def model(blocks):
    """The specified behaviour, sample by sample: per sample out1, out2, code0-7; OSC's events."""
    st = dict(position=0, count=0, turn=0, in_turn=0, last_gate=False, cycle=0.0, last_period=-1, last_free=True)
    rows, trig, period, free = [], [], {}, {}
    t = 0
    for (voice, stereo, mode, tic, c1, c2), samples in blocks:
        for sample in samples:
            a0, a1, b0, b1, g, p = (f32(float("%.9g" % x)) for x in sample)   # as drive.exe reads them
            if voice == 1:
                a0, a1, b0, b1 = 2 * a0, 2 * a1, 2 * b0, 2 * b1
            s = [f32(f32(f32(a0) + f32(a1)) / 2), f32(f32(f32(b0) + f32(b1)) / 2)]   # single-precision sum, as the program
            if stereo:
                s = [f32(a0), f32(a1)]
            pitch = mode == 1
            per = int(max(1.0, f32(256 / hertz(p)))) if pitch else SLOW
            if per != st["last_period"]:
                st["last_period"] = per
                period[t] = per
            fr = not pitch
            if fr != st["last_free"]:
                st["last_free"] = fr
                free[t] = int(fr)
            gate = f32(g) > .5
            if pitch:
                length = 48000.0 / hertz(p)
                if st["cycle"] > length:
                    st["cycle"] -= length
                    trig.append(t)
                st["cycle"] += 1
            elif tic and gate and not st["last_gate"]:
                st["count"] = (st["count"] + 1) % 4
            st["last_gate"] = gate
            shown = 0
            if not pitch and c1:
                shown = 1
            if not pitch and ((stereo and c1) or (not stereo and c2)):
                shown += 2
            flags = st["count"] + shown * 8 + (0 if tic else 4)
            code = f32(1 + st["position"] * 32 + flags)
            rows.append([s[0], s[1]] + [code if j == st["turn"] else -code for j in range(ATOMS)])
            st["position"] = (st["position"] + 1) % POSITIONS
            st["in_turn"] += 1
            if st["in_turn"] >= TURN:
                st["in_turn"] = 0
                st["turn"] = (st["turn"] + 1) % ATOMS
            t += 1
    return rows, trig, period, free


def same(run, blocks, name):
    rows, trig, period, free = model(blocks)
    check(run.n == len(rows), f"{name}: {run.n} samples, {len(rows)} expected")
    bad = [t for t in range(min(run.n, len(rows))) if list(run.row(t)) != rows[t]]
    check(not bad, f"{name}: outputs differ from the model at samples {bad[:5]}"
          + (f" ({list(run.row(bad[0]))} vs {rows[bad[0]]})" if bad else ""))
    check(trig == run.trig, f"{name}: OSC's triggers differ: {run.trig[:6]} vs {trig[:6]}")
    check(period == run.period and free == run.free, f"{name}: OSC's period or free running differ: {run.period} {run.free} vs {period} {free}")
    return rows


def blocks_of(n, params_at, sample_at):
    return [(params_at(b * BS), [sample_at(b * BS + i) for i in range(BS)]) for b in range(n // BS)]


def drum(t):
    """A drum-like signal: a decaying burst at every 16th at 128 BPM, louder on beats, and a low tone."""
    sixteenth = SR * 60 / 128 / 4
    k = int(t // sixteenth)
    x = t - k * sixteenth
    amp = (1.0 if k % 4 == 0 else 0.4) * math.exp(-x / 900)
    v = amp * math.sin(x * 0.09 + k) + 0.2 * math.sin(t * 0.004)
    return v


def gates(ticks, width=64):
    ticks = sorted(ticks)
    def g(t):
        import bisect
        i = bisect.bisect_right(ticks, t) - 1
        return 1.0 if i >= 0 and t - ticks[i] < width else 0.0
    return g


def main(exe, work: Path):
    work.mkdir(parents=True, exist_ok=True)
    trace = work / "run.bin"
    # 1. Time mode, Trigger In connected: bar sync at 128 BPM over 7 s (past the position's wrap at 5.46 s).
    bar = 4 * 60 / 128 * SR
    ticks = [int(0.3 * SR + k * bar) for k in range(4)]
    g = gates(ticks)
    sig = lambda t: (drum(t), drum(t) * 0.5, -drum(t), 0.25, g(t), 0.0)
    n = 7 * SR // BS * BS
    run = Run(exe, blocks_of(n, lambda t: (0, 0, 0, 1, 1, 1), sig), trace)
    same(run, blocks_of(n, lambda t: (0, 0, 0, 1, 1, 1), sig), "128 BPM bars, 7 s")
    check(run.init == "init F1 P16", f"starting values: {run.init} (Bitwig's: F1 P16)")
    codes = [abs(run.row(t)[2]) for t in (0, POSITIONS - 1, POSITIONS, POSITIONS + 1)]
    pos = [(int(c) - 1) >> 5 for c in codes]
    check(pos == [0, POSITIONS - 1, 0, 1], f"position wraps at 2^18: {pos}")
    counts = [(int(abs(run.row(t)[2])) - 1) & 3 for t in (ticks[0] - 1, ticks[0], ticks[1] - 1, ticks[1])]
    check(counts == [0, 1, 1, 2], f"the trigger count changes at the trigger's sample: {counts}")
    turns = [[j for j in range(ATOMS) if run.row(t)[2 + j] > 0] for t in (0, 639, 640, 5119, 5120)]
    check(turns == [[0], [0], [1], [7], [0]], f"one atom's turn at a time, 640 samples each: {turns}")
    print("  program: Time mode, bar sync at 128 BPM over 7 s: the model's signals and code words, sample for sample; "
          "the position wraps at 2^18; the count changes at the trigger's sample; turns of 640 samples")

    # 2. Signals to draw and free running, per wiring; the voice and stereo choice.
    cases = [((0, 0, 0, 0, 1, 1), "free running (Trigger In unplugged)", 4 + 24),
             ((0, 1, 0, 1, 1, 0), "stereo: left and right of Signal In 1", 24),
             ((0, 0, 0, 1, 0, 1), "Signal In 2 only", 16),
             ((0, 0, 0, 1, 1, 0), "Signal In 1 only", 8),
             ((1, 0, 0, 1, 1, 1), "all voices", 24),
             ((0, 0, 1, 1, 1, 1), "Pitch mode", 0)]
    for params, name, flags in cases:
        glide = lambda t: (drum(t), 0.3 * drum(t), 0.5, -drum(t), g(t), -0.05 + t * 2e-7)
        b = blocks_of(48000 // BS * BS, lambda t: params, glide)
        r = Run(exe, b, trace)
        same(r, b, name)
        got = (int(abs(r.row(100)[2])) - 1) & 31
        check(got == flags, f"{name}: flags {got}, expected {flags}")
    # 3. Mode changes: Time, Pitch, Time; the count carries on.
    b = blocks_of(48000 * 3 // BS * BS, lambda t: (0, 0, 1 if 48000 <= t < 96000 else 0, 1, 1, 1),
                  lambda t: (drum(t), 0.0, 0.0, 0.0, gates([int(0.2 * SR), int(0.6 * SR), int(1.5 * SR), int(2.4 * SR)])(t), 0.1))
    r = Run(exe, b, trace)
    same(r, b, "mode changes")
    print("  program: free running, stereo, either signal alone, all voices, Pitch mode, mode changes: the model's outputs and OSC's events, "
          f"sample for sample ({len(r.trig)} Pitch triggers in the last run)")

    # 4. Long runs for the item check: the program's output and the triggers it was given.
    runs = []
    for name, period, seconds, tic in (("128 BPM bars", bar, 12, 1), ("90 BPM bars", 4 * 60 / 90 * SR, 12, 1),
                                        ("8 Hz clock", SR / 8, 4, 1), ("free running", 0, 4, 0)):
        tk = [int(0.4 * SR + k * period) for k in range(int(seconds * SR / period) + 1)] if period else []
        gg = gates(tk)
        b = blocks_of(seconds * SR // BS * BS, lambda t: (0, 0, 0, tic, 1, 1), lambda t: (drum(t), drum(t), drum(t + 1000), drum(t + 1000), gg(t), 0.0))
        f = work / f"{name.replace(' ', '_')}.bin"
        r = Run(exe, b, f)
        rows, _, _, _ = model(b)
        check(all(list(r.row(t)) == rows[t] for t in range(0, r.n, 997)), f"{name}: outputs differ from the model")
        rising = [t for t in tk if t < r.n]
        runs.append(dict(name=name, file=str(f), samples=r.n, triggers=rising if tic else []))
    (work / "runs.json").write_text(json.dumps(runs), encoding="utf-8")
    print(f"  program: {len(runs)} long runs written for the item check (bar sync at 128 and 90 BPM over 12 s, an 8 Hz clock, free running)")

    if FAIL:
        print("PROGRAM_FAIL")
        for f in FAIL:
            print("  " + f)
        return 1
    print("PROGRAM_OK")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1], Path(sys.argv[2])))
