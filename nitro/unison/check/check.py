#!/usr/bin/env python3
"""Offline check of Unison. Runs nothing in Bitwig and changes no install.

  python Internal/tools/gated.py --name unison -- python -B Mods/nitro/unison/check/check.py [options]   how we run it, from the workspace

  python check/check.py            the safety checks: Bitwig 6.1.10's module reader reads the generated file, its compiler
                                   compiles the program, and safety.c and levels.c drive it
  python check/check.py --numbers  also the measurements: quality.c, glides.c, note_start.c and cpu.c (printed, no pass or fail)
  python check/check.py --sound <file.wav>   also the comparison sound file (sound.c): true detuned oscillators, then Unison
  python check/check.py --styles   only the detune styles: where each really puts the copies, Planetary against its offsets and knob
  python check/check.py --style-sound <file.wav>   also the same chord and bass note in each style

The program's IR from Bitwig's compiler is compiled with clang and linked with the C drivers here (lib.h describes the
interface; ref.h the true detuned oscillators it is measured against). Blocks of 256 samples at 48 kHz, 4x oversampled,
as in the Grid. The reader harness is Pitches+'s (../../pitches-plus/check).

Needs JDK 25, clang (LLVM) and Bitwig's jars in bitwig/jars (read-only).
"""
from __future__ import annotations

import importlib.util
import subprocess
import sys
import tempfile
from pathlib import Path

sys.dont_write_bytecode = True
HERE = Path(__file__).resolve().parent
MOD = HERE.parent
VERSION = "6.1.10"
PROGRAM = MOD / "src" / "generator" / "nitro" / "unison.nitro"
if "--program" in sys.argv:          # drive another version's program, to compare
    PROGRAM = Path(sys.argv[sys.argv.index("--program") + 1])

spec = importlib.util.spec_from_file_location("pitches_check", MOD.parent / "pitches-plus" / "check" / "check.py")
base = importlib.util.module_from_spec(spec)
spec.loader.exec_module(base)
# The compile target: 4x oversampled (two octaves), blocks of 256 samples, as the numbers here assume.
base.VERSIONS[VERSION]["IrDump.java"] = [(a, b.replace("t.PDZ = 0; t.oUy = 64;", "t.PDZ = 2; t.oUy = 256;").replace("t.FUU = 48000.0;", "t.FUU = 1.0;"))
                                         for a, b in base.VERSIONS[VERSION]["IrDump.java"]]


def run(cmd: list, **kw) -> str:
    p = subprocess.run([str(c) for c in cmd], capture_output=True, text=True, **kw)
    if p.returncode:
        raise SystemExit(f"{cmd[0]} failed:\n{(p.stdout + p.stderr)[-3000:]}")
    return p.stdout


def main() -> int:
    with tempfile.TemporaryDirectory() as t:
        work = Path(t)
        print(run([sys.executable, "-B", MOD / "src" / "generator" / "generate.py", work / "build"]).strip())
        classes = base.port(VERSION, work)
        base.read_check(VERSION, classes, [work / "build" / "Unison.bwmodule"])
        ll, obj = work / "unison.ll", work / "unison.o"
        if "IR_OK" not in base.harness(VERSION, classes, [str(PROGRAM), str(ll)]):
            raise SystemExit("Bitwig's compiler gave no IR")
        run([base.CLANG, "-c", "-O3", "-ffast-math", "-march=x86-64-v3", "-Wno-override-module", ll, "-o", obj])

        def drive(name: str, *args: str, **defs) -> str:
            exe = work / f"{name}.exe"
            run([base.CLANG, "-O2", "-w", "-D_CRT_SECURE_NO_WARNINGS", *[f"-D{k}={v}" for k, v in defs.items()], HERE / f"{name}.c", obj, "-o", exe])
            return run([exe, *args], timeout=1800)

        if "--styles" in sys.argv:
            print(drive("styles"))
            return 0
        levels, safety = drive("levels"), drive("safety")
        print(levels + safety)
        if "SAFETY_OK" not in safety:
            base.FAIL.append("safety")
        if "voices 1: 0 blocks differ" not in levels:
            base.FAIL.append("Voices 1 changes the input")
        if "--numbers" in sys.argv:
            print(drive("quality", "12", SIDE=1) + drive("quality", "50", SIDE=1) + drive("glides") + drive("note_start") + drive("cpu"))
        if "--style-sound" in sys.argv:
            print(drive("style_sound", sys.argv[sys.argv.index("--style-sound") + 1]))
        if "--sound" in sys.argv:
            print(drive("sound", sys.argv[sys.argv.index("--sound") + 1]))
    print("CHECK_OK" if not base.FAIL else "CHECK_FAIL " + "; ".join(base.FAIL))
    return 1 if base.FAIL else 0


if __name__ == "__main__":
    raise SystemExit(main())
