"""The test contract of Beat Oscilloscope's program, run as Bitwig's own compiler produced it.

check.py compiles src/generator/nitro/oscilloscope_plus_device.nitro with Bitwig's compiler (LLVM IR), clang compiles that
IR and drive_device.c into drive_device.exe, and this script feeds it audio and the transport.

  python device_test.py <drive_device.exe> <work folder>

The spec (the user, 27 Nov: the base in 0.6.0-dev.1; the transport's grid in 0.6.0-dev.2; in 0.8.0-dev.1 the window a
choice of note values and bars, Hz removed) and the points this checks, with the user's numbers (128 BPM in 4/4, 48 kHz):
  1. No free running and no Pitch mode: no code word ever has the free-running flag; signal 1 is drawn, always.
  2. The transport governs everything. Stopped: no reset and no capture (every code word negative), so the scope keeps
     the last thing it showed; also before the transport has ever played.
  3. Play from stop: the first step is a clear (a reset, DELAY samples after the captures resume).
  4. The window follows the transport's grid. A note value (1/16, 1/8, 1/4, 1/2: 0.25, 0.5, 1, 2 beats) counts from
     each bar line: a reset at each bar line and every value after it within the bar, so in an odd meter the bar's last
     division is shorter (1/2 in 3/4: beats 0, 2, 3, 5, 6; 1/4 in 7/8: 0, 1, 2, 3, 3.5, 4.5). 1, 2 and 4 bars: a reset
     wherever floor(position / (bars * bar length)) changes. Wherever play started (from mid-bar, the next grid line,
     not one window on); and wherever the position jumps back (a loop), even within one step of the grid.
     The bar is floor(position / bar length) with the bar length the transport sends now: exact under one time
     signature from the start. After a mid-song change it drifts (locked here as the documented limit: 4/4 for 8 bars,
     then 3/4, gives bar lines at beats 33 and 36, not 32 and 35).
  5. (0.6-0.7's Unit Hz, a timed refresh, was removed in 0.8.0-dev.1.)
  6. Inserted while the transport plays: nothing to clear; the next grid line starts the first sweep.
  7. Stop mid-sweep: nothing more, for seconds (and, in ItemCheck.java and ScenarioCheck.java, the scope item still
     draws the same sweep). Play again: the clear first, then the grid.
  8. The audio passes through bit for bit; the signal is the mid of left and right.
  9. (0.9.0-dev.2) The transport's 1/16 tag: each code word carries 2^23 where floor(position * 4) is odd, so it flips on
     the first sample past every 1/16 line of the song, from the transport's position alone, whatever the window, and
     changes nothing else: the positions, resets, captures and signal are as without it (the user: "built around the
     transport and not the content. the content still needs to be able to be off the grid").
 10. (0.9.0-dev.3) out2, the second set of atoms' signal, is the transport's position in 256ths of a beat,
     floor(position * 256) modulo 2^24, at every sample; out1 stays the mid of the input, and thru (the device's only
     output) the input bit for bit (point 8).
Everything is also checked against a plain Python statement of the program, sample by sample. These cases are the
regression lock: a later change must not alter them without the user agreeing.

It also writes the program's output for long runs to the work folder for ItemCheck.java, which plays them through a model
of Bitwig's oscilloscope atoms into the scope item's history.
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
TURN, ATOMS, POSITIONS, DELAY = 640, 8, 262144, 16
BPM = 128
BEAT = 60 / BPM * SR          # 22500 samples
PER = BPM / 60 / SR           # beats per sample
FAIL: list[str] = []


def check(cond, what):
    if not cond:
        FAIL.append(what)
    return cond


def f32(x):
    return array.array("f", [x])[0]


# WINDOW's choices, in order (the device's WINDOWS): a note value in beats, or bars.
WINDOWS = {"1/16": (0, 0.25, 0), "1/8": (1, 0.5, 0), "1/4": (2, 1.0, 0), "1/2": (3, 2.0, 0), "1 bar": (4, 0, 1), "2 bars": (5, 0, 2),
           "4 bars": (6, 0, 4)}


def window_beats(name, bar=4.0):
    """A window's length in beats (bars in a bar of `bar` beats)."""
    _, value, bars = WINDOWS[name]
    return bars * bar if bars else value


def grid(name, start, end, bar=4.0):
    """The grid lines of a window from beat `start` (exclusive) to `end` (inclusive), in a constant time signature."""
    _, value, bars = WINDOWS[name]
    out, b = [], math.floor(start / bar)
    while b * bar <= end:
        if bars:
            lines = [b * bar] if b % bars == 0 else []
        else:
            lines, x = [], b * bar
            while x < (b + 1) * bar - 1e-9:
                lines.append(x)
                x += value
        out += [x for x in lines if start < x <= end]
        b += 1
    return out


def drum(t):
    """A drum-like signal: a decaying burst at every 16th at 128 BPM, louder on beats, and a low tone."""
    sixteenth = SR * 60 / 128 / 4
    k = int(t // sixteenth)
    x = t - k * sixteenth
    amp = (1.0 if k % 4 == 0 else 0.4) * math.exp(-x / 900)
    return amp * math.sin(x * 0.09 + k) + 0.2 * math.sin(t * 0.004)


def transport(events):
    """(playing, position in beats) at sample t from events [(sample, "play", beat) | (sample, "stop") | (sample, "jump",
    beat)], in order, at block starts (Bitwig sends the play state per block). Stopped, the position stays where it is."""
    def at(t):
        playing, pos, since = False, 0.0, 0
        for e in events:
            if e[0] > t:
                break
            if playing:
                pos += (e[0] - since) * PER
            since = e[0]
            if e[1] == "play":
                playing, pos = True, e[2]
            elif e[1] == "stop":
                playing = False
            elif e[1] == "jump":
                pos = e[2]
        return playing, pos + ((t - since) * PER if playing else 0.0)
    return at


def blocks_of(seconds, clock, window="1 bar", bar=4.0):
    """Blocks of the transport and the audio; bar: the bar length in beats, or a function of the position (a signature
    change)."""
    n = int(seconds * SR) // BS * BS
    out = []
    index = WINDOWS[window][0]
    for b in range(n // BS):
        t0 = b * BS
        playing = clock(t0)[0]
        rows = []
        for i in range(BS):
            pos = clock(t0 + i)[1]
            rows.append((drum(t0 + i), 0.5 * drum(t0 + i + 300), pos, bar(pos) if callable(bar) else bar))
        out.append(((playing, index), rows))
    return out


class Run:
    def __init__(self, exe, blocks, trace: Path):
        lines = [str(len(blocks))]
        for (playing, window), samples in blocks:
            lines.append(f"{int(playing)} {window}")
            lines += ["%.9g %.9g %.17g %.17g" % s for s in samples]
        p = subprocess.run([exe, str(trace)], input="\n".join(lines) + "\n", capture_output=True, text=True)
        if p.returncode:
            raise SystemExit(f"drive_device.exe failed ({p.returncode}): {p.stderr}")
        self.thru = int(p.stdout.split()[-1])
        self.data = array.array("f")
        self.data.frombytes(trace.read_bytes())
        self.n = len(self.data) // 10

    def row(self, t):
        return self.data[10 * t:10 * t + 10]


def model(blocks):
    """The program, sample by sample: rows (out1, out2, code0-7) and the samples of the resets."""
    st = dict(started=False, was=False, last=0.0, clear=0, bar=0.0, step=0.0, count=0, position=0, turn=0, in_turn=0)
    rows, resets, t = [], [], 0
    for (playing, window), samples in blocks:
        for l, r, pos, length in samples:
            l, r = f32(float("%.9g" % l)), f32(float("%.9g" % r))
            pos, length = float("%.17g" % pos), float("%.17g" % length)
            s = f32(f32(l + r) / 2)
            count = f32(float(math.floor(pos * 256) % 16777216))
            reset = False
            if playing:
                begins = not st["started"] or not st["was"]
                length = max(length, 0.25)
                bar = 0.0
                if window >= 4:
                    step = math.floor(pos / ({4: 1, 5: 2}.get(window, 4) * length))
                else:
                    bar = math.floor(pos / length)
                    step = math.floor((pos - bar * length) / [0.25, 0.5, 1.0, 2.0][window])
                if begins:
                    st["clear"] = DELAY + 1 if st["started"] else 0
                if st["clear"] > 0:
                    st["clear"] -= 1
                    if st["clear"] == 0:
                        reset = True
                else:
                    reset = not begins and (bar != st["bar"] or step != st["step"] or pos < st["last"])
                st["bar"], st["step"] = bar, step
            st["started"], st["was"], st["last"] = True, bool(playing), pos
            if reset:
                st["count"] = (st["count"] + 1) % 4
                resets.append(t)
            tag = 8388608 if math.floor(pos * 4) % 2 == 1 else 0
            code = f32(1 + st["position"] * 32 + st["count"] + 8 + tag)
            rows.append([s, count] + [code if playing and j == st["turn"] else -code for j in range(ATOMS)])
            st["position"] = (st["position"] + 1) % POSITIONS
            st["in_turn"] += 1
            if st["in_turn"] >= TURN:
                st["in_turn"], st["turn"] = 0, (st["turn"] + 1) % ATOMS
            t += 1
    return rows, resets


def flags(run, t):
    return (int(abs(run.row(t)[2])) - 1) & 31


def tag(run, t):
    """The transport's 1/16 tag of sample t's code word."""
    return ((int(abs(run.row(t)[2])) - 1) >> 23) & 1


def captures(run, t):
    return any(x > 0 for x in list(run.row(t))[2:])


def run_case(exe, trace, name, blocks):
    """Runs a case and checks it against the model; returns the run and the samples of its resets."""
    r = Run(exe, blocks, trace)
    rows, resets = model(blocks)
    check(r.n == len(rows), f"{name}: {r.n} samples, {len(rows)} expected")
    bad = [t for t in range(min(r.n, len(rows))) if list(r.row(t)) != rows[t]]
    check(not bad, f"{name}: outputs differ from the model at samples {bad[:5]}" + (f" ({list(r.row(bad[0]))} vs {rows[bad[0]]})" if bad else ""))
    check(r.thru == 0, f"{name}: the audio didn't pass through unchanged ({r.thru} samples differ)")                      # 8
    found = [t for t in range(1, r.n) if (flags(r, t) & 3) != (flags(r, t - 1) & 3)]
    check(found == [t for t in resets if t > 0], f"{name}: the resets in the code words {found[:6]} vs the model's {resets[:6]}")
    check(all(flags(r, t) & 4 == 0 and flags(r, t) >> 3 == 1 for t in range(0, r.n, 97)), f"{name}: no free running, signal 1 drawn")  # 1
    # 9. The tag flips exactly where the transport crosses a 1/16 line (the position from the blocks), nowhere else.
    pos = [p for _, samples in blocks for _, _, p, _ in samples]
    flips = [t for t in range(1, r.n) if tag(r, t) != tag(r, t - 1)]
    lines = [t for t in range(1, r.n) if math.floor(pos[t] * 4) % 2 != math.floor(pos[t - 1] * 4) % 2]
    check(flips == lines, f"{name}: the 1/16 tag flips at {flips[:6]}, the transport's 1/16 lines at {lines[:6]}")
    # 10. out2 is the transport's count of 256ths of a beat, at every sample (the model's rows compare it exactly; here,
    # against the position).
    off = [t for t in range(0, r.n, 13) if r.row(t)[1] != f32(float(math.floor(pos[t] * 256) % 16777216))]
    check(not off, f"{name}: out2 not the transport's count of 256ths of a beat at samples {off[:5]}")
    return r, resets


def spaced(resets, first, every, count=None):
    """The resets start at `first` and come every `every` samples (one sample's rounding either way)."""
    want = [first + k * every for k in range(len(resets) if count is None else count)]
    return len(resets) == len(want) and all(abs(a - b) <= 1 for a, b in zip(resets, want)), want


def main(exe, work: Path):
    work.mkdir(parents=True, exist_ok=True)
    trace = work / "run.bin"
    play = 6400   # the transport starts at 0.13 s (a block start)
    lines = []

    def at_beat(start, from_beat, beat):
        """The first sample at or past a beat position, playing from from_beat at sample start (near allows one sample's
        rounding either way)."""
        return start + math.ceil((beat - from_beat) / PER - 1e-6)

    def near(got, want):
        return len(got) == len(want) and all(abs(a - b) <= 1 for a, b in zip(got, want))

    def upto(resets, until):
        return [t for t in resets if t < until]

    # 2, 3, 4. From stop at beat 0, every window in 4/4: no capture before the play, the clear first, then the grid.
    for name in WINDOWS:
        w = window_beats(name)
        end = at_beat(play, 0.0, 2.5 * w)
        r, resets = run_case(exe, trace, f"{name}, from stop", blocks_of(end / SR, transport([(play, "play", 0.0)]), window=name))
        want = [play + DELAY] + [at_beat(play, 0.0, x) for x in grid(name, 0.0, 2.5 * w)]
        check(near(resets, want) and resets[0] == play + DELAY,
              f"{name}, from stop: the clear at {play + DELAY} ({DELAY} samples after the play), then every {w:g} beats ({resets}, expected {want})")
        check(not any(captures(r, t) for t in range(0, play, 61)), f"{name}: stopped before the play, no capture")
        lines.append(f"{name} from stop: clear at {resets[0]}, then {resets[1:4]}")

    # 4. Played from mid-bar (beat 6.5): the clear, then the next grid line, not one window on.
    for name, lines_at in (("1/4", (7, 8, 9)), ("1/2", (8, 10, 12)), ("1 bar", (8, 12, 16)), ("4 bars", (16, 32))):
        end = at_beat(play, 6.5, lines_at[-1] + 0.5 * window_beats(name))
        r, resets = run_case(exe, trace, f"{name}, from beat 6.5", blocks_of(end / SR, transport([(play, "play", 6.5)]), window=name))
        want = [play + DELAY] + [at_beat(play, 6.5, x) for x in lines_at]
        check(near(resets, want), f"{name}, played from beat 6.5: the clear, then the grid lines at beats {lines_at} ({resets}, expected {want})")
        lines.append(f"{name} from beat 6.5: clear at {resets[0]}, grid lines at {resets[1:]}")

    # 4. Odd meters: note values count from each bar line, the bar's last division shorter; bars follow the bar length.
    for bar, sig in ((3.0, "3/4"), (3.5, "7/8")):
        for name in ("1/4", "1/2", "1 bar", "2 bars"):
            stop_at = 4 * bar + 0.25
            lines_at = grid(name, 0.0, stop_at, bar)
            r, resets = run_case(exe, trace, f"{name} in {sig}", blocks_of(at_beat(play, 0.0, stop_at) / SR, transport([(play, "play", 0.0)]), window=name, bar=bar))
            want = [play + DELAY] + [at_beat(play, 0.0, x) for x in lines_at]
            check(near(resets, want), f"{name} in {sig}: the clear, then beats {lines_at} ({resets}, expected {want})")
        lines.append(f"{sig}: 1/2 at beats {grid('1/2', 0.0, 2 * bar, bar)}, 1/4 at {grid('1/4', 0.0, 2 * bar, bar)}")
    # From mid-bar in 7/8 (beat 4.2, the second bar's second beat): 1/2 next at 5.5 (bar start 3.5 + 2), then 7.
    r, resets = run_case(exe, trace, "1/2 in 7/8, from beat 4.2", blocks_of(at_beat(play, 4.2, 9.2) / SR, transport([(play, "play", 4.2)]), window="1/2", bar=3.5))
    want = [play + DELAY] + [at_beat(play, 4.2, x) for x in (5.5, 7.0, 9.0)]
    check(near(resets, want), f"1/2 in 7/8 from beat 4.2: the clear, then beats 5.5, 7, 9 ({resets}, expected {want})")

    # 4. The documented limit: a signature change mid-song (4/4 for 8 bars, then 3/4 from beat 32). The bars are
    # floor(position / bar length) with the length now, so the lines come at beats 33 and 36 (floor(33 / 3) = 11), not
    # at 32 and 35. Locked so that a change to self-tracked bar starts shows here.
    change = lambda pos: 4.0 if pos < 32.0 else 3.0
    r, resets = run_case(exe, trace, "1 bar across 4/4 -> 3/4 at beat 32",
                         blocks_of(at_beat(play, 30.5, 37.0) / SR, transport([(play, "play", 30.5)]), window="1 bar", bar=change))
    want = [play + DELAY] + [at_beat(play, 30.5, x) for x in (32.0, 33.0, 36.0)]
    check(near(resets, want), f"1 bar across 4/4 -> 3/4 at beat 32: the clear, then beats 32 (floor(32 / 3) = 10 after floor(31.9 / 4) = 7), "
          f"33 and 36 ({resets}, expected {want})")
    lines.append(f"4/4 -> 3/4 at beat 32 (the documented limit): bar lines at beats 32, 33, 36")

    # 6. Inserted while playing (the position at 1.603, as in the user's test; and exactly on a bar line): nothing to
    # clear, the next grid line.
    for name, start_beat, want in (("1 bar", 1.603, [at_beat(0, 1.603, 4), at_beat(0, 1.603, 8)]),
                                   ("1/4", 1.603, [at_beat(0, 1.603, 2), at_beat(0, 1.603, 3)]),
                                   ("1/16", 1.603, [at_beat(0, 1.603, 1.75), at_beat(0, 1.603, 2)]),
                                   ("4 bars", 1.603, [at_beat(0, 1.603, 16)]),
                                   ("1 bar on a bar line", 4.0, [at_beat(0, 4.0, 8), at_beat(0, 4.0, 12)])):
        w = name.replace(" on a bar line", "")
        r, resets = run_case(exe, trace, f"{name}, inserted while playing", blocks_of((want[-1] + SR // 4) / SR, transport([(0, "play", start_beat)]), window=w))
        check(near(resets[:len(want)], want) and (captures(r, 0) or captures(r, 1)),
              f"{name}, inserted while playing at beat {start_beat:g}: captures from the start, no reset there, then {want} ({resets})")
        lines.append(f"{name}, inserted at beat {start_beat:g}: first reset at {resets[:1]}")

    # 7. Stop mid-sweep (beat 6.38), 4 s stopped, then play again from beat 8 and from mid-bar (beat 9.5): nothing while
    # stopped, the clear first, then the bar lines at beats 12 and 16.
    stop, again = 6400 + 4 * 64 * 576, 6400 + 4 * 64 * 576 + 4 * SR   # 153856, 345856 (block starts)
    for again_beat in (8.0, 9.5):
        end = at_beat(again, again_beat, 16.5)
        r, resets = run_case(exe, trace, f"1 bar, stop mid-sweep and play again from beat {again_beat:g}",
                             blocks_of(end / SR, transport([(play, "play", 0.0), (stop, "stop"), (again, "play", again_beat)])))
        before = upto(resets, stop)
        held = [t for t in resets if stop <= t < again]
        after = [t for t in resets if t >= again]
        check(near(before, [play + DELAY, at_beat(play, 0.0, 4)]), f"before the stop: the clear and the bar line at beat 4 ({before})")
        check(not held and not any(captures(r, t) for t in range(stop, again, 31)), f"stopped for 4 s: no reset, no capture ({held})")
        check(near(after, [again + DELAY, at_beat(again, again_beat, 12), at_beat(again, again_beat, 16)]),
              f"played again from beat {again_beat:g}: the clear first, {DELAY} samples on, then the bar lines at beats 12 and 16 ({after})")
    lines.append(f"stop at {stop}: nothing for 4 s; play again at {again}: clear at {after[0]}, then bar lines {after[1:]}")

    # 7. Stopped and played again at 1/4: the clear first, then the beats from where it plays.
    r, resets = run_case(exe, trace, "1/4, stop and play again",
                         blocks_of(at_beat(again, 9.5, 12.5) / SR, transport([(play, "play", 0.0), (stop, "stop"), (again, "play", 9.5)]), window="1/4"))
    after = [t for t in resets if t >= again]
    check(not [t for t in resets if stop <= t < again] and near(after, [again + DELAY] + [at_beat(again, 9.5, x) for x in (10, 11, 12)]),
          f"1/4: nothing while stopped, the clear first when played again, then beats 10, 11, 12 ({after})")
    lines.append(f"1/4 stopped and played again: {after}")

    # 4. A loop's jump back to beat 0 at 150016 (beat 6.38, the second bar): a reset at the jump, then the bar lines from
    # there.
    jump = 2344 * 64
    r, resets = run_case(exe, trace, "1 bar, a loop jump", blocks_of(at_beat(jump, 0.0, 8.5) / SR, transport([(play, "play", 0.0), (jump, "jump", 0.0)])))
    want = [play + DELAY, at_beat(play, 0.0, 4), jump, at_beat(jump, 0.0, 4), at_beat(jump, 0.0, 8)]
    check(near(resets, want), f"a loop's jump back at {jump}: the clear, beat 4, the jump, then beats 4 and 8 again ({resets}, expected {want})")
    lines.append(f"a loop jump at {jump}: resets {resets}")

    # 4. A one-bar loop (beats 0 to 4): the position jumps back just before beat 4, within one step of the grid; each pass
    # resets at the jump.
    j1 = 1506 * 64           # 96384: beat 3.9993
    j2 = j1 + 1406 * 64      # 186368: beat 3.9993 again
    r, resets = run_case(exe, trace, "1 bar, a one-bar loop", blocks_of((j2 + SR) / SR, transport([(play, "play", 0.0), (j1, "jump", 0.0), (j2, "jump", 0.0)])))
    check(resets == [play + DELAY, j1, j2], f"a one-bar loop: the clear, then a reset at each jump back ({resets}, expected {[play + DELAY, j1, j2]})")
    lines.append(f"a one-bar loop: resets {resets}")

    # 4. A 2-bar window over a one-bar loop: the jump back resets, even inside the window's step.
    r, resets = run_case(exe, trace, "2 bars, a one-bar loop", blocks_of((j2 + SR) / SR, transport([(play, "play", 0.0), (j1, "jump", 0.0), (j2, "jump", 0.0)]), window="2 bars"))
    check(resets == [play + DELAY, j1, j2], f"2 bars over a one-bar loop: the clear, then a reset at each jump ({resets})")

    # 8. The signal is the mid.
    check(list(r.row(1000))[0] == f32(f32(f32(drum(1000)) + f32(0.5 * drum(1300))) / 2), "the signal (out1): the mid of left and right")
    # (out2 is the transport's count since 0.9.0-dev.3: point 10, checked in run_case.)

    print("  device (the test contract, 128 BPM in 4/4, 3/4 and 7/8): " + "; ".join(lines) + "; the model's outputs sample for sample, the audio bit for bit")

    # Long runs for the item check: the program's output, the resets, the window (and the hold).
    runs = []
    for name, seconds, kw, window in (("128 BPM, 1 bar", 12, dict(clock=transport([(play, "play", 0.0)])), 4 * BEAT / SR),
                                      ("128 BPM, 4 bars", 20, dict(clock=transport([(play, "play", 0.0)]), window="4 bars"), 16 * BEAT / SR),
                                      ("128 BPM, 1/4", 4, dict(clock=transport([(play, "play", 0.0)]), window="1/4"), BEAT / SR),
                                      ("128 BPM, 1 bar, inserted at beat 1.603", 6, dict(clock=transport([(0, "play", 1.603)])), 4 * BEAT / SR),
                                      ("128 BPM, 1/16", 3, dict(clock=transport([(play, "play", 0.0)]), window="1/16"), BEAT / 4 / SR),
                                      ("128 BPM, 1/2 in 7/8", 8, dict(clock=transport([(play, "play", 0.0)]), window="1/2", bar=3.5), 2 * BEAT / SR)):
        blocks = blocks_of(seconds, **kw)
        f = work / f"{name.replace(' ', '_').replace(',', '').replace('/', '-')}.bin"
        rr = Run(exe, blocks, f)
        _, res = model(blocks)
        runs.append(dict(name=name, file=str(f), samples=rr.n, triggers=res, window=window))
    # (The item's positions wrap at 2^18 samples; a stop it starts its history again after must end before that here.)
    stop2, again2 = 1800 * 64, 1800 * 64 + 2 * SR   # 115200 (mid-sweep), 211200
    blocks = blocks_of((again2 + 2.5 * 4 * BEAT) / SR, transport([(play, "play", 0.0), (stop2, "stop"), (again2, "play", 8.0)]))
    f = work / "held.bin"
    rr = Run(exe, blocks, f)
    _, res = model(blocks)
    runs.append(dict(name="128 BPM, 1 bar, stopped 2 s", file=str(f), samples=rr.n, triggers=res, hold=[stop2, again2], window=4 * BEAT / SR))
    (work / "runs.json").write_text(json.dumps(runs), encoding="utf-8")
    print(f"  device: {len(runs)} long runs written for the item check (1 bar, 4 bars, 1/4, inserted at beat 1.603, 1/16, 1/2 in 7/8, and a 2 s stop mid-sweep)")

    # Scenarios for ScenarioCheck.java (what the scope shows, poll by poll): inserted while playing at beat 1.603 (the
    # user's), 3.95 (just before a bar line) and 0; 1/4, 1 bar and 4 bars; stopped at 9.3 s for 0.1, 1 or 3 s and played
    # again from where it stopped; each also with the scope off screen for 2 s mid-play, and off screen across the stop
    # and the play. Then 1/16 and 1/2 in 7/8 inserted and stopped, and two plays from stop with the scope off screen
    # across the first.
    scen = []
    blk = lambda sec: int(sec * SR) // BS * BS
    k = 0
    def scenario(name, events, seconds, hides, **kw):
        nonlocal k
        k += 1
        f = work / f"scenario{k}.bin"
        Run(exe, blocks_of(seconds, transport(events), **kw), f)
        window = window_beats(kw.get("window", "1 bar"), kw.get("bar", 4.0)) * 60 / BPM
        for h in hides:
            scen.append(f"{f} {window!r} " + (f"hide:{h[0]}:{h[1]} " if h else "") + name.replace(" ", "_"))
    for p0 in (1.603, 3.95, 0.0):
        for w in ("1/4", "1 bar", "4 bars"):
            for stop_s in (0.1, 1.0, 3.0):
                stop = blk(9.3)
                again = stop + blk(stop_s)
                scenario(f"inserted at beat {p0:g}, {w}, stopped {stop_s:g} s", [(0, "play", p0), (stop, "stop"), (again, "play", p0 + stop * PER)],
                         (again + 9 * SR) / SR, (None, (blk(4), blk(6)), (stop - blk(0.5), again + blk(0.5))), window=w)
    for w, bar in (("1/16", 4.0), ("1/2", 3.5)):
        scenario(f"inserted at beat 1.603, {w} in a bar of {bar:g}, stopped 2 s", [(0, "play", 1.603), (blk(5), "stop"), (blk(7), "play", 3.0)], 14,
                 (None, (blk(2), blk(4))), window=w, bar=bar)
    for w in ("1 bar", "4 bars"):
        p1, s1, p2 = blk(0.5), blk(5.1), blk(7.0)
        scenario(f"from stop twice, {w}", [(p1, "play", 0.0), (s1, "stop"), (p2, "play", 2.0)], (p2 + 9 * SR) / SR,
                 (None, (p1 - blk(0.2), p1 + blk(0.3)), (s1 + blk(0.2), p2 + blk(1.0))), window=w)
    (work / "scenarios.txt").write_text("\n".join(scen) + "\n", encoding="utf-8")
    print(f"  device: {len(scen)} scenarios written for the scenario check ({k} runs)")

    # Runs for the lane check (LaneCheck.java): the same transport (play from stop at beat 0) at each source window, and
    # the window changed mid-play (at beat 9.3) for a single instance.
    lanes = []
    for name in ("1/16", "1/2", "1 bar", "4 bars"):
        f = work / f"lane-{WINDOWS[name][0]}.bin"
        rr = Run(exe, blocks_of(12, transport([(play, "play", 0.0)]), window=name), f)
        lanes.append(f"{f} {window_beats(name) * 60 / BPM!r} {name.replace(' ', '_')}")
    for a, b in (("1 bar", "1/2"), ("1/2", "1 bar"), ("1 bar", "4 bars"), ("1/16", "1 bar")):
        blocks = blocks_of(12, transport([(play, "play", 0.0)]), window=a)
        at = int(play + 9.3 * BEAT) // BS
        blocks = [((p, WINDOWS[b][0] if i >= at else w), rows) for i, ((p, w), rows) in enumerate(blocks)]
        f = work / f"change-{WINDOWS[a][0]}-{WINDOWS[b][0]}.bin"
        Run(exe, blocks, f)
        lanes.append(f"{f} {window_beats(a) * 60 / BPM!r}:{window_beats(b) * 60 / BPM!r}:{at * BS} change_{a.replace(' ', '_')}_to_{b.replace(' ', '_')}")
    # The same windows under a 2-bar loop (jumping back to beat 0 every 8 beats), for the lane check's loop cases.
    loop = transport([(play, "play", 0.0)] + [(play + int(8 * BEAT) * k, "jump", 0.0) for k in (1, 2, 3)])
    for name in ("1/16", "1/2", "1 bar", "4 bars"):
        f = work / f"lane-loop-{WINDOWS[name][0]}.bin"
        Run(exe, blocks_of(12, loop, window=name), f)
        lanes.append(f"{f} {window_beats(name) * 60 / BPM!r} loop_{name.replace(' ', '_')}")
    # Two windows through a 3 s pause (stop at 3 s, play again at 6 s from beat 12), for RealCheck.java: Bitwig hands over
    # atoms' old buffers after a pause.
    pause = transport([(play, "play", 0.0), (3 * SR // BS * BS, "stop"), (6 * SR // BS * BS, "play", 12.0)])
    for name in ("1 bar", "1/2"):
        f = work / f"lane-pause-{WINDOWS[name][0]}.bin"
        Run(exe, blocks_of(12, pause, window=name), f)
        lanes.append(f"{f} {window_beats(name) * 60 / BPM!r} pause_{name.replace(' ', '_')}")
    (work / "lanes.txt").write_text("\n".join(lanes) + "\n", encoding="utf-8")
    print(f"  device: {len(lanes)} runs written for the lane check (4 windows, 4 window changes, 4 windows under a loop)")

    if FAIL:
        print("DEVICE_PROGRAM_FAIL")
        for f in FAIL:
            print("  " + f)
        return 1
    print("DEVICE_PROGRAM_OK")
    return 0


def safety(exe, work: Path):
    """The safety tier (check.py's default): nothing that could hurt a computer or a speaker. Bitwig's compiled program,
    driven through the moments that change its state (stopped, play, a loop jump back, every window, a window change, a
    stop, play again, loud and full-scale input): the audio out bit for bit the input; every output finite; out1 within the
    input's range; out2 (the transport's count) within 0 to 2^24; every code word's size within 1 to 2^24."""
    work.mkdir(parents=True, exist_ok=True)
    trace = work / "safety.bin"
    play, BIG = 6400, 1.0
    clock = transport([(play, "play", 0.0), (play + int(4 * BEAT), "jump", 0.0), (play + int(6 * BEAT), "stop"), (play + int(7 * BEAT), "play", 2.0)])
    worst = 0.0
    for i, (name, _) in enumerate(WINDOWS.items()):
        blocks = blocks_of(3.5, clock, window=name)
        if i == 3:   # a window change mid-play
            blocks = [((pl, WINDOWS["1 bar"][0] if k > len(blocks) // 2 else w), rows) for k, ((pl, w), rows) in enumerate(blocks)]
        if i == 4:   # full-scale and beyond, both channels
            blocks = [((pl, w), [(BIG if k % 2 else -BIG, -1.5 if k % 3 else 1.5, pos, bar) for k, (_, _, pos, bar) in enumerate(rows)]) for (pl, w), rows in blocks]
        r = Run(exe, blocks, trace)
        check(r.thru == 0, f"safety, {name}: the audio out isn't the input bit for bit ({r.thru} samples differ)")
        peak = max(max(abs(a), abs(b)) for (_, rows) in blocks for a, b, _, _ in rows)
        for t in range(r.n):
            row = r.row(t)
            if not all(math.isfinite(x) for x in row):
                check(False, f"safety, {name}: a NaN or Inf at sample {t}: {list(row)}")
                break
            if abs(row[0]) > peak + 1e-6 or not (0 <= row[1] < 16777216) or not all(1 <= abs(x) <= 16777216 for x in row[2:]):
                check(False, f"safety, {name}: out of range at sample {t}: {list(row)} (input peak {peak})")
                break
        worst = max(worst, max(abs(r.row(t)[0]) for t in range(r.n)))
    if FAIL:
        print("SAFETY_FAIL")
        for f in FAIL:
            print("  " + f)
        return 1
    print(f"  ok   the program as Bitwig compiles it, through stop, play, a loop jump, a stop and play again, every window, a window change and "
          f"full-scale input: the audio out the input bit for bit, every output finite, out1 at most the input's peak ({worst:g}), out2 and the code words in range")
    print("SAFETY_OK")
    return 0


if __name__ == "__main__":
    if len(sys.argv) > 3 and sys.argv[3] == "--safety":
        sys.exit(safety(sys.argv[1], Path(sys.argv[2])))
    sys.exit(main(sys.argv[1], Path(sys.argv[2])))
