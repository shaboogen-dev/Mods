"""Checks the up / down button program, run as Bitwig's own compiler produced it (setter_drive.c).

  python setter_test.py <setter_drive.exe>

Each press sends ROLL back once, at the press's sample: the 64 pitches one semitone (0.1 / 12) up or down,
the 64 note states (starts, holds, rests) unchanged, as Pitches' own buttons do with its pitches.
"""
import subprocess
import sys

SEMI = 0.1 / 12


def main(exe):
    out = subprocess.run([exe], capture_output=True, text=True, check=True).stdout.splitlines()
    roll = [float(x) for x in out[-1].split()[1:]]
    blocks, cur = [], None
    for line in out[:-1]:
        if line.startswith("block"):
            cur = {"sent": int(line.split()[-1]), "events": []}
            blocks.append(cur)
        else:
            at, values = line.split(":")
            cur["events"].append((int(at.split()[1]), [float(x) for x in values.split()]))
    fail = []
    want = [[(3, +1)], [(10, -1)], [(5, +1), (20, -1)]]
    for b, (blk, w) in enumerate(zip(blocks, want)):
        if blk["sent"] != len(w) or len(blk["events"]) != len(w):
            fail.append(f"block {b + 1}: sent {blk['sent']}, expected {len(w)}")
            continue
        for (at, values), (want_at, sign) in zip(blk["events"], w):
            if at != want_at:
                fail.append(f"block {b + 1}: sent at sample {at}, pressed at {want_at}")
            if any(abs(values[i] - (roll[i] + sign * SEMI)) > 1e-6 for i in range(64)):
                fail.append(f"block {b + 1}: pitches not moved by {sign} semitone")
            if values[64:] != roll[64:]:
                fail.append(f"block {b + 1}: note states changed")
    if len(blocks) != 3:
        fail.append(f"{len(blocks)} blocks")
    if fail:
        print("SETTER_FAIL\n  " + "\n  ".join(fail))
        return 1
    print("SETTER_OK: up and down each send ROLL once, at the press, pitches a semitone up or down, note states unchanged")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1]))
