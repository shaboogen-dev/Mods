"""Numeric test of the piano roll's Nitro, run as Bitwig's own compiler produced it.

check.py compiles src/generator/nitro/pitches_plus.nitro with Bitwig's compiler (LLVM IR), clang compiles that
IR and drive.c into drive.exe, and this script feeds it phase ramps and checks every output frame.

  python logic_test.py <drive.exe>

Each scenario is checked twice: by hand-written expectations (where the gate dips, which pitch plays)
and frame by frame against model(), a plain Python statement of the behaviour.
"""
from __future__ import annotations

import math
import subprocess
import sys

BS = 64
FAIL = []
SEMI = .1 / 12


def roll_of(states, pitches):
    """The ROLL array: 64 pitches, then 64 states."""
    p = list(pitches) + [0.0] * (64 - len(pitches))
    s = list(states) + [0.0] * (64 - len(states))
    return p[:64] + s[:64]


def run(exe, steps, roll, samples, use_dev=0, mute=0):
    """samples: list of (playing, [(phase, dev) for 4 frames]). Returns per sample: ([(pitch, gate)] per frame, step)."""
    while len(samples) % BS:
        samples.append(samples[-1])
    lines = [f"{steps} {use_dev} {mute}", " ".join(map(str, roll)), str(len(samples) // BS)]
    for playing, frames in samples:
        for fr in frames:
            lines.append(f"{playing} " + " ".join("%.9g" % x for x in fr))
    p = subprocess.run([exe], input="\n".join(lines) + "\n", capture_output=True, text=True, check=True)
    out = []
    for line in p.stdout.splitlines():
        if "LR!" in line:
            FAIL.append("left and right lanes differ")
        a, b = line.split("|")
        v = [float(x) for x in a.split() if x != "LR!"]
        out.append(([(v[2 * f], v[2 * f + 1]) for f in range(4)], float(b)))
    return out


def model(steps, roll, samples, use_dev=0, mute=0):
    """The specified behaviour, frame by frame."""
    count = min(max(steps, 2), 64)
    state = lambda s: roll[64 + s]

    def note_at(s):
        if state(s) < .25:
            return -1
        while s > 0 and state(s) < .75 and state(s - 1) >= .25:
            s -= 1
        return s

    st = dict(last=-1, lp=0.0, note=-1, pitch=0.0, gate=0.0, low=0)
    out = []
    for playing, frames in samples:
        muted = mute and not playing
        if muted:
            st.update(last=-1, note=-1, gate=0.0, low=0)
        res = []
        for i, (ph, dev) in enumerate(frames):
            if not muted:
                ph = ph + (dev if use_dev else 0.0)
                p = ph - math.floor(ph)
                s = min(max(int(p * count), 0), count - 1)
                wrapped = st["last"] >= 0 and abs(p - st["lp"]) > .5
                if s != st["last"] or wrapped:
                    n = note_at(s)
                    if n >= 0 and (n != st["note"] or wrapped):
                        if st["gate"] > .5:
                            st["low"] = 4 - i
                        st["pitch"] = roll[n]
                    st.update(note=n, last=s)
                st["lp"] = p
                g = 1.0 if st["note"] >= 0 and st["low"] == 0 else 0.0
                if st["low"] > 0:
                    st["low"] -= 1
                st["gate"] = g
            res.append((st["pitch"], st["gate"]))
        out.append((res, float(st["last"])))
    return out


def ramp(n_samples, rate, offset=0.0, dev_rate=0.0, playing=lambda s: 1):
    """A phase ramp in cycles per sample, sampled at the Grid's four frames per sample."""
    return [(playing(s), [(offset + rate * (s + f / 4), dev_rate * (s + f / 4)) for f in range(4)]) for s in range(n_samples)]


def compare(name, got, want, tol=2e-5):
    for s, ((gf, gs), (wf, ws)) in enumerate(zip(got, want)):
        for f in range(4):
            if any(abs(a - b) > tol for a, b in zip(gf[f], wf[f])):
                FAIL.append(f"{name}: sample {s} frame {f}: got {gf[f]}, model {wf[f]}")
                return
        if abs(gs - ws) > tol:
            FAIL.append(f"{name}: sample {s} step output {gs}, model {ws}")
            return


def frames_of(out):
    """Flat list of (step, pitch, gate) per frame."""
    return [(step,) + frames[f] for frames, step in out for f in range(4)]


def expect(name, cond, msg):
    if not cond:
        FAIL.append(f"{name}: {msg}")


def gate_runs(fl):
    """(start frame, length) of each run of gate high."""
    runs, start = [], None
    for i, x in enumerate(fl):
        if x[2] > .5 and start is None:
            start = i
        if x[2] <= .5 and start is not None:
            runs.append((start, i - start)); start = None
    if start is not None:
        runs.append((start, len(fl) - start))
    return runs


def main(exe):
    # 8 steps: a note of 3 steps, a rest, two separate notes on neighbouring steps (4, then 5-6), a rest.
    states = [1, .5, .5, 0, 1, 1, .5, 0]
    pitches = [SEMI * x for x in (0, 1, 2, 3, 4, 5, 6, 7)]
    roll = roll_of(states, pitches)
    spc = 64
    cyc = 8 * spc
    fs = spc * 4

    smp = ramp(2 * cyc, 1 / cyc)
    got = run(exe, 8, roll, list(smp)); compare("forward", got, model(8, roll, smp))
    fl = frames_of(got)
    want = []
    for c in range(2):
        b = c * 8 * fs
        want += [(b + 0, 3 * fs), (b + 4 * fs, fs), (b + 5 * fs + 4, 2 * fs - 4)]
    expect("forward", gate_runs(fl) == want, f"gate runs {gate_runs(fl)[:8]}, expected {want}")
    expect("forward", all(abs(x[1] - pitches[0]) < 1e-7 for x in fl[0:3 * fs]), "a held note plays its first step's pitch")
    expect("forward", all(abs(x[1] - pitches[0]) < 1e-7 and x[2] == 0 for x in fl[3 * fs:4 * fs]), "a rest holds the pitch, gate low")
    expect("forward", all(abs(x[1] - pitches[5]) < 1e-7 for x in fl[5 * fs + 4:7 * fs]), "the note at step 6 plays step 6's pitch")
    expect("forward", [x[0] for x in fl[::fs]][:8] == [0, 1, 2, 3, 4, 5, 6, 7], "the step output follows the playhead")

    smp = ramp(2 * cyc, -1 / cyc, offset=1 - 1e-6)
    got = run(exe, 8, roll, list(smp)); compare("reverse", got, model(8, roll, smp))
    fl = frames_of(got)
    want = [(1 * fs, 2 * fs), (3 * fs + 4, fs - 4), (5 * fs, 3 * fs)]
    expect("reverse", gate_runs(fl)[:3] == want, f"gate runs {gate_runs(fl)[:4]}, expected {want}")
    expect("reverse", all(abs(x[1] - pitches[5]) < 1e-7 for x in fl[fs:3 * fs]), "a note entered at its last step plays its first step's pitch")

    for steps_ in (4, 2):
        r1 = roll_of([1] + [.5] * (steps_ - 1), pitches)
        smp = ramp(3 * steps_ * spc, 1 / (steps_ * spc))
        got = run(exe, steps_, r1, list(smp)); compare(f"one note, {steps_} steps", got, model(steps_, r1, smp))
        cf = steps_ * fs
        want = [(0, cf), (cf + 4, cf - 4), (2 * cf + 4, cf - 4)]
        expect(f"one note, {steps_} steps", gate_runs(frames_of(got)) == want, f"gate runs {gate_runs(frames_of(got))}, expected {want}")

    r2 = roll_of([.5, .5, 0, .5, .5, .5, 0, 1], pitches)
    smp = ramp(cyc, 1 / cyc)
    got = run(exe, 8, r2, list(smp)); compare("held after rest", got, model(8, r2, smp))
    fl = frames_of(got)
    expect("held after rest", gate_runs(fl) == [(0, 2 * fs), (3 * fs, 3 * fs), (7 * fs, fs)], f"gate runs {gate_runs(fl)}")
    expect("held after rest", all(abs(x[1] - pitches[3]) < 1e-7 for x in fl[3 * fs:6 * fs]), "pitch of the held step that starts the note")

    play = lambda s: 0 if 2 * BS <= s < 6 * BS else 1
    smp = ramp(cyc, 1 / cyc, playing=play)
    got = run(exe, 8, roll, list(smp), mute=1); compare("mute when stopped", got, model(8, roll, smp, mute=1))
    fl = frames_of(got)
    expect("mute when stopped", all(x[2] == 0 and x[0] == -1 for x in fl[2 * BS * 4:6 * BS * 4]), "silent, no step shown, while stopped")
    expect("mute when stopped", fl[6 * BS * 4][2] == 1, "plays again at once after restarting, inside a held note")
    got = run(exe, 8, roll, list(smp), mute=0)
    expect("not muted", any(x[2] == 1 for x in frames_of(got)[2 * BS * 4:3 * BS * 4]), "plays while stopped when the option is off")

    smp = ramp(cyc, 0, offset=.5, dev_rate=1 / cyc)
    got = run(exe, 8, roll, list(smp), use_dev=1); compare("device phase", got, model(8, roll, smp, use_dev=1))
    expect("device phase", frames_of(got)[0][0] == 4, "the phase input is added to the device's phase")

    s64 = [1 if i % 3 == 0 else .5 for i in range(64)]
    r64 = roll_of(s64, [SEMI * (i % 12) for i in range(64)])
    smp = ramp(64 * 16, 1 / (64 * 16))
    got = run(exe, 64, r64, list(smp)); compare("64 steps", got, model(64, r64, smp))
    expect("64 steps", len(gate_runs(frames_of(got))) == 22, f"22 notes, got {len(gate_runs(frames_of(got)))}")
    got = run(exe, 99, r64, list(smp))
    expect("steps above 64", max(x[0] for x in frames_of(got)) == 63, "held at 64 steps")

    if FAIL:
        print("LOGIC_FAIL")
        for f in FAIL[:30]:
            print("  " + f)
        return 1
    print("LOGIC_OK: 9 scenarios, every frame equal to the model and the hand-written expectations")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1]))
