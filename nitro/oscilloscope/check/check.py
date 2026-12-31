#!/usr/bin/env python3
"""Offline check of the Oscilloscope+ module and the Beat Oscilloscope device. Runs nothing in Bitwig and changes no install.

Two tiers (standard 16: safety while iterating, the full suite once the user has accepted a build):

  python check/check.py               the safety tier, about a minute, on the newest supported Bitwig (NEWEST, 6.1.10) only: Bitwig's
                                      reader reads both files and compiles their Nitro; the device's program as Bitwig compiles
                                      it, driven through stop, play, a loop jump, every window, a window change and full-scale
                                      input: the audio out bit for bit the input, no NaN or Inf, every output in range
                                      (device_test.py --safety); the Panel Items helper prepared by Patchbay loads and builds
                                      its items in the device's panels; Bitwig's network builder takes the module and the device
                                      (no graph feedback, no ownership or port errors, nothing left out of the device).
  python check/check.py --full        everything below, on every version: run once after the user's Bitwig test has accepted a
                                      build, before it is promoted or released (what it finds is fixed first).
  (Either with <module> <device> to check those files instead of generating them.)

The full suite:

  python check/check.py                       generates the module and the device into build/ (src/generator/generate.py)
                                              and checks them
  python check/check.py <module> <device>     checks these files

For each Bitwig version in VERSIONS (its jars in bitwig/jars/<version>, read-only):
  1. Bitwig's own module reader reads the file; reading compiles its Nitro text with Bitwig's compiler. A Nitro error is
     logged by Bitwig and fails the check.
  2. Negative control: a copy with a deliberate Nitro error must be reported.
  3. The program is compiled with Bitwig's compiler to LLVM IR; clang compiles that IR with drive.c, and program_test.py
     checks what it sends against its model, sample by sample: the signals, the eight code words and the events to
     Bitwig's atom OSC, past the position's wrap.
  4. The device the same way: Bitwig's device reader reads it and compiles its Nitro (a deliberate error must be
     reported); its program, compiled to IR, runs in drive_device.c, and device_test.py checks it against its model,
     sample by sample, and holds it to the test contract (the user's spec, in its docstring): the audio passed through
     bit for bit, the clear on play, the resets on the transport's grid (Beats) or timed (Hz), nothing while stopped,
     insertion while playing, loops. Its long runs go through ItemCheck.java as the module's, and its scenarios through
     ScenarioCheck.java: what the scope item draws, poll by poll, inserted while playing, stopped and played again, and
     off screen for a while; and through LaneCheck.java what the big view draws for itself and for other instances: one
     instance as 0.7.0-dev.1 drew it (its Window changed while playing too), every other instance on the viewer's grid and
     window, sample for sample.
  5. ItemCheck.java plays the program's output for long runs (bar sync at 128 and 90 BPM, a clock, free running) through
     models of Bitwig's oscilloscope atoms and the UI's polls into the scope item's history (Framework: Nitro Devices'
     ScopeModel, from its source): every trigger found at its own sample, every sample there and exact.
Then:
  6. The scope item's own test (the framework's tests/ScopeModelTest.java): frames out of order, stalls, other sample
     rates and layouts.
  7. On NEWEST, Bitwig's own Oscilloscope programs, compiled by Bitwig's compiler from the installed module (in this
     check's temporary folder only), run beside ours in bitwig_compare.c: the same signals everywhere, and what ours
     sends Bitwig's atom is what Bitwig's sends it (Pitch mode; Time mode as Bitwig's free-running Slow).
  8. structure.py reads both files back with our own reader: wiring, children, the 16 oscilloscope atoms, the traces, the
     scope markers, expressions and the two rules; for the device also its proxies, the shared parameters being the
     module's own, its Main panel holding the module's Inspector at its own coordinates and its maximized panel.
  9. panel/PanelCheck.java, on Bitwig's objects: Bitwig's factory builds the face, Inspector and Embed panel, the face
     with Bitwig's Oscilloscope's widgets plus the scope markers; ports, parameters and Bitwig's atom OSC as Bitwig's
     (MODE: Time and Pitch); Bitwig's network builder takes the module and logs what it logs for Bitwig's Oscilloscope.
     Then Framework: Nitro Devices (the release mod.json requires, prepared for NEWEST by Patchbay; FRAMEWORK_ZIP names
     another build) builds its scope item in every display through its hook, bound to the 16 atoms and the five
     parameters; the item draws the window from the history, the previous sweep with Keep, nothing in Pitch mode; the
     wheel sets the window through Bitwig's parameter; the paint cost is measured. Then panel/DeviceCheck.java: the device
     in Bitwig's model, its Main and Maximized panels built through the hook with the item in both, one history, the
     maximized panel as Bitwig's model gives it, TRIGGER, the network builder, and the big view's paint cost up to 4K.
     Last, real pixels (panel/PixelCheck.java): Bitwig's Oscilloscope device and ours painted by Bitwig's own painting
     code through its own Cairo renderer (its native library, read-only), under the same theme, the display's colours
     sampled and compared: in the chain, in the big view and without Nitro: Panel Items. The pictures are written to
     build/pixels/.

Needs: JDK 25 (javac, java) per standard 11, the installed Bitwig (its native libraries and Library are read, standard
8), and clang (LLVM). The harness is written against 6.1.7's names and ported to 6.1.4 and 6.1.10 by the substitutions below;
BitwigPrograms.java and panel/*.java are written against NEWEST's (6.1.10, ported by BML/tools/porter).
"""
from __future__ import annotations

import os
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
MOD = HERE.parent
WS = MOD.parents[2]                        # the workspace: bitwig/jars lives here
BUILD = Path(os.environ.get("GATED_RUN", MOD)) / "build"   # what the check generates; under gated.py only its run folder is writable
JDK = Path(r"C:\Program Files\Java\jdk-25.0.4.1\bin")
CLANG = Path(r"C:\Program Files\LLVM\bin\clang.exe")
BITWIG = Path(r"C:\Program Files\Bitwig Studio")
BITWIG_SCOPE = BITWIG / "Library" / "modules" / "Oscilloscope.bwmodule"
TEST_DEVICE = WS / "research" / "grid-pitches-plus" / "Marker Probe.bwdevice"   # any Grid device with a module in slot 1

# 6.1.7 name -> this version's name, applied to the harness sources. Classes and members found by
# signature (javap) and in the Mapper's 6.1.4 -> 6.1.7, 6.1.7 -> 6.1.10 and 6.1.7 -> 6.1 map packs.
# CHECK_VERSION=<version> (environment) runs the per-version checks on that version only.
VERSIONS = {
    "6.1.7": {},
    "6.1": {
        "ModuleCheck.java": [
            ("com.bitwig.flt.document.file.JSA", "com.bitwig.flt.document.file.hBi"), (r"\bJSA\b", "hBi"),
            ("FloatDocumentRelatedFileFormat.PJ3()", "FloatDocumentRelatedFileFormat.XOR()"), ("f.Gef(x)", "f.TUp(x)"),
            ('Class.forName("dga")', 'Class.forName("ddU")'),
            ('"com.bitwig.ramona.protocol.Pv").getMethod("sCA")', '"com.bitwig.ramona.protocol.Tl3").getMethod("YLV")'),
            ('Class.forName("qt").getMethod("beI")', 'Class.forName("py").getMethod("v33")'),
            ('Class.forName("NrG")', 'Class.forName("dQA")'), ('equals("zNO")', 'equals("ZCW")'),
            ('equals("NaA")', 'equals("F3L")'), ('equals("QqB")', 'equals("Ce3")'), ('Class.forName("iiG")', 'Class.forName("Qcn")'),
            ('equals("Axk")) return r.getMethod("sCA")', 'equals("kmO")) return r.getMethod("YLV")'),
            ('Class.forName("XAe").getDeclaredField("Gef")', 'Class.forName("q3G").getDeclaredField("TUp")'),
            ('Class.forName("DeC").getDeclaredField("Gef")', 'Class.forName("ZqB").getDeclaredField("TUp")'),
            ('"com.bitwig.nitro.tIb").getDeclaredField("BBg")', '"com.bitwig.nitro.ya").getDeclaredField("EwU")'),
            ('"com.bitwig.nitro.tIb").getMethod("beI", String.class)', '"com.bitwig.nitro.ya").getMethod("v33", String.class)'),
            ("6.1.7 - f60090b56c1383e412bafe47e51a6fd83e2a7911", "6.1 - 94a90411037fa337883222813b7372a3ace9dbd7"),
            ("hBi.unz().beI(new File(p))", "hBi.qKA().v33(new File(p))"), ("hBi.MgQ().beI(new File(p))", "hBi.jaQ().v33(new File(p))"),
            ("hBi.unz().beI(new File(a[2]))", "hBi.qKA().v33(new File(a[2]))"),
        ],
        "IrDump.java": [
            ("com.bitwig.nitro.vP2", "com.bitwig.nitro.vON"), ("com.bitwig.nitro.nEh.beI", "com.bitwig.nitro.Cwz.v33"),
            ("com.bitwig.nitro.nEh", "com.bitwig.nitro.Cwz"), ("protected byte[] beI()", "protected byte[] v33()"),
            ("public boolean Gef()", "public boolean TUp()"), ("Cwz sCA()", "Cwz YLV()"), ("public String MgQ()", "public String jaQ()"),
            ("com.bitwig.nitro.Tlo", "com.bitwig.nitro.KGE"),
            ("t.beI = 1; t.Gef = 0; t.sCA = 64; t.MgQ = 48000; t.BBg = 48000.0; t.Anf = 0; t.unz = 1;",
             "t.v33 = 1; t.TUp = 0; t.YLV = 64; t.jaQ = 48000; t.EwU = 48000.0; t.FHv = 0; t.qKA = 1;"),
            ("t.byf = new com.bitwig.nitro.blr(", "t.tGW = new com.bitwig.nitro.GgB("), ("com.bitwig.nitro.Hvv target = t.beI();", "com.bitwig.nitro.iOF target = t.v33();"),
            ("com.bitwig.nitro.Vyh compiled = com.bitwig.nitro.tIb.beI(", "com.bitwig.nitro.Krq compiled = com.bitwig.nitro.ya.v33("),
        ],
    },
    "6.1.4": {
        "ModuleCheck.java": [
            ("com.bitwig.flt.document.file.JSA", "com.bitwig.flt.document.file.Uev"), (r"\bJSA\b", "Uev"),
            ("FloatDocumentRelatedFileFormat.PJ3()", "FloatDocumentRelatedFileFormat.iHb()"), ("f.Gef(x)", "f.MRY(x)"),
            ('Class.forName("dga")', 'Class.forName("deO")'),
            ('"com.bitwig.ramona.protocol.Pv").getMethod("sCA")', '"com.bitwig.ramona.protocol.lBQ").getMethod("Hnt")'),
            ('Class.forName("qt").getMethod("beI")', 'Class.forName("qb").getMethod("cfM")'),
            ('Class.forName("NrG")', 'Class.forName("Xa")'), ('equals("zNO")', 'equals("yj")'),
            ('equals("NaA")', 'equals("vDL")'), ('equals("QqB")', 'equals("vcq")'), ('Class.forName("iiG")', 'Class.forName("Hpk")'),
            ('equals("Axk")) return r.getMethod("sCA")', 'equals("iPC")) return r.getMethod("Hnt")'),
            ('Class.forName("XAe").getDeclaredField("Gef")', 'Class.forName("iJW").getDeclaredField("MRY")'),
            ('Class.forName("DeC").getDeclaredField("Gef")', 'Class.forName("jWn").getDeclaredField("MRY")'),
            ('"com.bitwig.nitro.tIb").getDeclaredField("BBg")', '"com.bitwig.nitro.FDA").getDeclaredField("IwV")'),
            ('"com.bitwig.nitro.tIb").getMethod("beI", String.class)', '"com.bitwig.nitro.FDA").getMethod("cfM", String.class)'),
            ("6.1.7 - f60090b56c1383e412bafe47e51a6fd83e2a7911", "6.1.4 - ec15d6fed6aedb20bbe2eb320ff1d95a3484b42e"),
            ("Uev.unz().beI(new File(p))", "Uev.UNj().cfM(new File(p))"), ("Uev.MgQ().beI(new File(p))", "Uev.FzB().cfM(new File(p))"),
            ("Uev.unz().beI(new File(a[2]))", "Uev.UNj().cfM(new File(a[2]))"),
        ],
        "IrDump.java": [
            ("com.bitwig.nitro.vP2", "com.bitwig.nitro.IPO"), ("com.bitwig.nitro.nEh.beI", "com.bitwig.nitro.ztR.cfM"),
            ("com.bitwig.nitro.nEh", "com.bitwig.nitro.ztR"), ("protected byte[] beI()", "protected byte[] cfM()"),
            ("public boolean Gef()", "public boolean MRY()"), ("ztR sCA()", "ztR Hnt()"), ("public String MgQ()", "public String FzB()"),
            ("com.bitwig.nitro.Tlo", "com.bitwig.nitro.OMB"),
            ("t.beI = 1; t.Gef = 0; t.sCA = 64; t.MgQ = 48000; t.BBg = 48000.0; t.Anf = 0; t.unz = 1;",
             "t.cfM = 1; t.MRY = 0; t.Hnt = 64; t.FzB = 48000; t.IwV = 48000.0; t.hUR = 0; t.UNj = 1;"),
            ("t.byf = new com.bitwig.nitro.blr(", "t.TMF = new com.bitwig.nitro.vna("), ("com.bitwig.nitro.Hvv target = t.beI();", "com.bitwig.nitro.CHR target = t.cfM();"),
            ("com.bitwig.nitro.Vyh compiled = com.bitwig.nitro.tIb.beI(", "com.bitwig.nitro.ESe compiled = com.bitwig.nitro.FDA.cfM("),
        ],
    },
    "6.1.10": {
        "ModuleCheck.java": [
            ("com.bitwig.flt.document.file.JSA", "com.bitwig.flt.document.file.jkG"), (r"\bJSA\b", "jkG"),
            ("FloatDocumentRelatedFileFormat.PJ3()", "FloatDocumentRelatedFileFormat.cAX()"), ("f.Gef(x)", "f.PDZ(x)"),
            ('Class.forName("dga")', 'Class.forName("dfV")'),
            ('"com.bitwig.ramona.protocol.Pv").getMethod("sCA")', '"com.bitwig.ramona.protocol.jQN").getMethod("oUy")'),
            ('Class.forName("qt").getMethod("beI")', 'Class.forName("qp").getMethod("sxw")'),
            ('Class.forName("NrG")', 'Class.forName("mM1")'), ('equals("zNO")', 'equals("Cim")'),
            ('equals("NaA")', 'equals("RD3")'), ('equals("QqB")', 'equals("HYH")'), ('Class.forName("iiG")', 'Class.forName("s2o")'),
            ('equals("Axk")) return r.getMethod("sCA")', 'equals("oqb")) return r.getMethod("oUy")'),
            ('Class.forName("XAe").getDeclaredField("Gef")', 'Class.forName("eKH").getDeclaredField("PDZ")'),
            ('Class.forName("DeC").getDeclaredField("Gef")', 'Class.forName("Qns").getDeclaredField("PDZ")'),
            ('"com.bitwig.nitro.tIb").getDeclaredField("BBg")', '"com.bitwig.nitro.Qi").getDeclaredField("FUU")'),
            ('"com.bitwig.nitro.tIb").getMethod("beI", String.class)', '"com.bitwig.nitro.Qi").getMethod("sxw", String.class)'),
            ("6.1.7 - f60090b56c1383e412bafe47e51a6fd83e2a7911", "6.1.10 - cbeae014e98837276fda94e175f5c63e66770d79"),
            ("jkG.unz().beI(new File(p))", "jkG.cyM().sxw(new File(p))"), ("jkG.MgQ().beI(new File(p))", "jkG.upb().sxw(new File(p))"),
            ("jkG.unz().beI(new File(a[2]))", "jkG.cyM().sxw(new File(a[2]))"),
        ],
        "IrDump.java": [
            ("com.bitwig.nitro.vP2", "com.bitwig.nitro.SEN"), ("com.bitwig.nitro.nEh.beI", "com.bitwig.nitro.bWb.sxw"),
            ("com.bitwig.nitro.nEh", "com.bitwig.nitro.bWb"), ("protected byte[] beI()", "protected byte[] sxw()"),
            ("public boolean Gef()", "public boolean PDZ()"), ("bWb sCA()", "bWb oUy()"), ("public String MgQ()", "public String upb()"),
            ("com.bitwig.nitro.Tlo", "com.bitwig.nitro.rJ"),
            ("t.beI = 1; t.Gef = 0; t.sCA = 64; t.MgQ = 48000; t.BBg = 48000.0; t.Anf = 0; t.unz = 1;",
             "t.sxw = 1; t.PDZ = 0; t.oUy = 64; t.upb = 48000; t.FUU = 48000.0; t.t3 = 0; t.cyM = 1;"),
            ("t.byf = new com.bitwig.nitro.blr(", "t.VWV = new com.bitwig.nitro.LSr("), ("com.bitwig.nitro.Hvv target = t.beI();", "com.bitwig.nitro.ZCd target = t.sxw();"),
            ("com.bitwig.nitro.Vyh compiled = com.bitwig.nitro.tIb.beI(", "com.bitwig.nitro.vWa compiled = com.bitwig.nitro.Qi.sxw("),
        ],
    },
}
NEWEST = "6.1.10"   # the installed Bitwig: BitwigPrograms.java and panel/*.java are written against its names (its native
                    # libraries, Library and preparer are the installed ones)
PROGRAM = MOD / "src" / "generator" / "nitro" / "oscilloscope_plus.nitro"
DEVICE_PROGRAM = MOD / "src" / "generator" / "nitro" / "oscilloscope_plus_device.nitro"

FAIL: list[str] = []


def jars(version: str) -> str:
    d = WS / "bitwig" / "jars" / version
    short = version.replace(".", "")
    return f"{d / f'bitwig{short}.jar'};{d / f'libs{short}.jar'}"


def port(version: str, work: Path) -> Path:
    """The harness for one version: sources ported, compiled into work/<version>."""
    out = work / version
    (out / "harness").mkdir(parents=True, exist_ok=True)
    names = ["ModuleCheck.java", "IrDump.java"] + (["BitwigPrograms.java"] if version == NEWEST else [])
    for name in names:
        s = (HERE / "harness" / name).read_text(encoding="utf-8")
        for a, b in VERSIONS[version].get(name, []):
            n = len(re.findall(a, s)) if a.startswith(r"\b") else s.count(a)
            if n == 0:
                raise SystemExit(f"port {version} {name}: '{a}' not found")
            s = re.sub(a, b, s) if a.startswith(r"\b") else s.replace(a, b)
        (out / ("" if name == "ModuleCheck.java" else "harness") / name).write_text(s, encoding="utf-8")
    sources = [str(out / "ModuleCheck.java")] + [str(out / "harness" / n) for n in names[1:]]
    p = subprocess.run([str(JDK / "javac"), "-nowarn", "-cp", jars(version), "-d", str(out), *sources], capture_output=True, text=True)
    if p.returncode:
        raise SystemExit(f"harness {version} does not compile:\n{p.stderr[-2000:]}")
    return out


def harness(version: str, classes: Path, args: list[str]) -> str:
    env = dict(os.environ, PATH=str(BITWIG / "bin") + os.pathsep + os.environ["PATH"])
    p = subprocess.run([str(JDK / "java"), f"-DinstallationRoot={BITWIG}", f"-Djava.library.path={BITWIG / 'bin'}",
                        "-cp", f"{jars(version)};{classes}", "ModuleCheck", str(HERE / "harness" / f"groups-{version}.txt"), *args],
                       capture_output=True, text=True, env=env, timeout=600, cwd=classes)
    out = p.stdout + p.stderr
    if "HARNESS ready" not in out:
        raise SystemExit(f"harness {version} did not start:\n{out[-3000:]}")
    return out


def read_check(version: str, classes: Path, module: Path):
    out = harness(version, classes, [str(module)])
    block = out.split("\n== ", 1)[-1]
    errors = [l for l in block.splitlines() if "Error compiling nitro" in l or "nitro atom" in l.lower() and "error" in l.lower()]
    if "READ_OK" not in block:
        FAIL.append(f"{version}: {module.name} not read: {block[:600]}")
    elif errors:
        FAIL.append(f"{version}: {module.name}: Nitro error: {block[:1500]}")
    else:
        print(f"  {version}: {module.name}: read by Bitwig's {'device' if module.suffix == '.bwdevice' else 'module'} reader, Nitro compiled")


def negative_control_device(version: str, classes: Path, work: Path):
    """The device's: a copy with one Nitro error must be reported by Bitwig's device reader."""
    src = work / "bad-device-src"
    bad = work / "bad-device"
    if not src.exists():
        shutil.copytree(MOD / "src", src, ignore=shutil.ignore_patterns("__pycache__"))
        n = src / "generator" / "nitro" / "oscilloscope_plus_device.nitro"
        text = n.read_text(encoding="utf-8")
        assert "position = position + 1;" in text, "the negative control's line isn't in the program"
        n.write_text(text.replace("position = position + 1;", "position = position + ;", 1), encoding="utf-8")
        p = subprocess.run([sys.executable, str(src / "generator" / "generate.py"), str(bad)], capture_output=True, text=True)
        if p.returncode:
            FAIL.append(f"negative control (device): {p.stdout + p.stderr}")
            return
    out = harness(version, classes, [str(next(bad.glob("*.bwdevice")))])
    if "Error compiling nitro" in out:
        print(f"  {version}: negative control: a deliberate Nitro error in the device is reported")
    else:
        FAIL.append(f"{version}: negative control: a Nitro error in the device was not reported")


def device_program(version: str, classes: Path, work: Path):
    """The device's program as Bitwig compiles it, against its model (device_test.py), then through the item check."""
    ll = work / f"dev-{version}.ll"
    out = harness(version, classes, [str(DEVICE_PROGRAM), str(ll)])
    if "IR_OK" not in out:
        FAIL.append(f"{version}: no device IR: {out[-1500:]}")
        return
    obj, exe = work / f"dev-{version}.o", work / f"drive-device-{version}.exe"
    if not (clang("-c", "-Wno-override-module", str(ll), "-o", str(obj)) and
            clang("-D_CRT_SECURE_NO_WARNINGS", str(HERE / "drive_device.c"), str(obj), "-o", str(exe))):
        return
    runs = work / f"device-runs-{version}"
    p = subprocess.run([sys.executable, str(HERE / "device_test.py"), str(exe), str(runs)], capture_output=True, text=True, timeout=1800)
    print("  " + version + ": " + p.stdout.strip().replace("\n", "\n  " + version + ": "))
    if p.returncode:
        FAIL.append(f"{version}: device program test failed")
        return
    item_check(version, work, runs / "runs.json")


def negative_control(version: str, classes: Path, work: Path):
    """A copy with one Nitro error must be reported, or the read check proves nothing."""
    src = work / "bad-src"
    if not src.exists():
        shutil.copytree(MOD / "src", src, ignore=shutil.ignore_patterns("__pycache__"))
        n = src / "generator" / "nitro" / "oscilloscope_plus.nitro"
        n.write_text(n.read_text(encoding="utf-8").replace("cycle = cycle + 1;", "cycle = cycle + ;", 1), encoding="utf-8")
        sys.path.insert(0, str(src / "generator"))
        from bwmodule import ramona, schema
        from modules import oscilloscope_plus as m
        (work / "Broken.bwmodule").write_bytes(ramona.document(schema.metadata(m.UUID, "Broken", m.CATEGORY, "", "Patchbay", "6.0"),
                                                               m.build(src / "generator"), 196))
    out = harness(version, classes, [str(work / "Broken.bwmodule")])
    if "Error compiling nitro" in out:
        print(f"  {version}: negative control: a deliberate Nitro error is reported")
    else:
        FAIL.append(f"{version}: negative control: a Nitro error was not reported")


def clang(*args) -> bool:
    p = subprocess.run([str(CLANG), "-O1", *args], capture_output=True, text=True)
    if p.returncode:
        FAIL.append(f"clang: {p.stderr[-1500:]}")
    return p.returncode == 0


def program(version: str, classes: Path, work: Path) -> Path | None:
    ll = work / f"osc-{version}.ll"
    out = harness(version, classes, [str(PROGRAM), str(ll)])
    if "IR_OK" not in out:
        FAIL.append(f"{version}: no IR: {out[-1500:]}")
        return None
    obj, exe = work / f"osc-{version}.o", work / f"drive-{version}.exe"
    if not (clang("-c", "-Wno-override-module", str(ll), "-o", str(obj)) and
            clang("-D_CRT_SECURE_NO_WARNINGS", str(HERE / "drive.c"), str(obj), "-o", str(exe))):
        return None
    runs = work / f"runs-{version}"
    p = subprocess.run([sys.executable, str(HERE / "program_test.py"), str(exe), str(runs)], capture_output=True, text=True, timeout=1800)
    print("  " + version + ": " + p.stdout.strip().replace("\n", "\n  " + version + ": "))
    if p.returncode:
        FAIL.append(f"{version}: program test failed")
        return obj
    item_check(version, work, runs / "runs.json")
    return obj


SCOPE_SRC = WS / "Mods" / "nitro-panel-items" / "src" / "patchbay" / "mods" / "nitro_panel_items"
SCOPE_TESTS = WS / "Mods" / "nitro-panel-items" / "tests"
KINDS_SRC = WS / "BML" / "frameworks" / "custom-device-registrar" / "src" / "bml" / "nitro" / "internal" / "items"
KINDS_TESTS = WS / "BML" / "frameworks" / "custom-device-registrar" / "tests"


def java_run(work: Path, name: str, sources: list[Path], main: str, args: list[str]) -> subprocess.CompletedProcess:
    out = work / name
    out.mkdir(exist_ok=True)
    p = subprocess.run([str(JDK / "javac"), "--release", "21", "-d", str(out), *map(str, sources)], capture_output=True, text=True)
    if p.returncode:
        return p
    return subprocess.run([str(JDK / "java"), "-cp", str(out), main, *args], capture_output=True, text=True, timeout=1800)


def item_check(version: str, work: Path, runs: Path):
    """The program's output through models of Bitwig's atoms into the item's history (ScopeModel, from its source)."""
    p = java_run(work, f"item-{version}", [SCOPE_SRC / "ScopeModel.java", HERE / "ItemCheck.java"],
                 "patchbay.mods.nitro_panel_items.ItemCheck", [str(runs)])
    print("  " + version + ": " + (p.stdout + p.stderr).strip().replace("\n", "\n  " + version + ": "))
    if p.returncode:
        FAIL.append(f"{version}: item check failed")
    scenarios = runs.parent / "scenarios.txt"
    if scenarios.is_file():   # the device's: what the scope shows, poll by poll, inserted while playing, stopped, off screen
        p = java_run(work, f"scenario-{version}", [SCOPE_SRC / "ScopeModel.java", HERE / "ItemCheck.java", HERE / "ScenarioCheck.java"],
                     "patchbay.mods.nitro_panel_items.ScenarioCheck", [str(scenarios)])
        print("  " + version + ": " + (p.stdout + p.stderr).strip().replace("\n", "\n  " + version + ": "))
        if p.returncode:
            FAIL.append(f"{version}: scenario check failed")
    lanes = runs.parent / "lanes.txt"
    if lanes.is_file():   # the big view: itself and other instances on its grid, poll by poll (LaneCheck.java)
        p = java_run(work, f"lane-{version}", [SCOPE_SRC / "ScopeModel.java", HERE / "ItemCheck.java", HERE / "ScenarioCheck.java", HERE / "LaneCheck.java"],
                     "patchbay.mods.nitro_panel_items.LaneCheck", [str(lanes)])
        print("  " + version + ": " + (p.stdout + p.stderr).strip().replace("\n", "\n  " + version + ": "))
        if p.returncode:
            FAIL.append(f"{version}: lane check failed")
        # The real-Bitwig conditions from the user's trace (stale frames after a pause, bogus rate readings), against the
        # current model, and against 0.9.0-dev.4's (kept in check/control/dev4) as the negative control: it must fail.
        for control in (False, True):
            model_src = (HERE / "control" / "dev4" / "ScopeModel.java") if control else SCOPE_SRC / "ScopeModel.java"
            p = java_run(work, f"real-{version}-{'control' if control else 'now'}", [model_src, HERE / "ItemCheck.java", HERE / "RealCheck.java"],
                         "patchbay.mods.nitro_panel_items.RealCheck", [str(lanes)] + (["--control"] if control else []))
            print("  " + version + ": " + (p.stdout + p.stderr).strip().replace("\n", "\n  " + version + ": "))
            if p.returncode:
                FAIL.append(f"{version}: real-Bitwig check {'negative control ' if control else ''}failed")


def model_test(work: Path):
    """The scope item's own test, from the framework's source."""
    p = java_run(work, "model-test", [SCOPE_SRC / "ScopeModel.java", SCOPE_TESTS / "ScopeModelTest.java"],
                 "patchbay.mods.nitro_panel_items.ScopeModelTest", [])
    print("The scope item's history (Nitro: Panel Items, tests/ScopeModelTest.java)\n  " + (p.stdout + p.stderr).strip().replace("\n", "\n  "))
    if p.returncode:
        FAIL.append("the scope item's model test failed")
    p = java_run(work, "view-test", [SCOPE_SRC / "Windows.java", SCOPE_SRC / "SourceIds.java", SCOPE_SRC / "Lanes.java", SCOPE_SRC / "Picks.java", SCOPE_TESTS / "ViewTest.java"],
                 "patchbay.mods.nitro_panel_items.ViewTest", [])
    print("The window choices, the saved selection, the lanes and the menu's rules (Nitro: Panel Items, tests/ViewTest.java)\n  " + (p.stdout + p.stderr).strip().replace("\n", "\n  "))
    if p.returncode:
        FAIL.append("the view test failed")
    p = java_run(work, "smooth-check", [SCOPE_SRC / "ScopeModel.java", SCOPE_TESTS / "SmoothCheck.java"],
                 "patchbay.mods.nitro_panel_items.SmoothCheck", [])
    print("How evenly the sweep grows, against Bitwig's scope (Nitro: Panel Items, tests/SmoothCheck.java)\n  " + (p.stdout + p.stderr).strip().replace("\n", "\n  "))
    if p.returncode:
        FAIL.append("the smoothness check failed")
    p = java_run(work, "kinds-test", [KINDS_SRC / "ItemKinds.java", KINDS_TESTS / "ItemKindsTest.java"],
                 "bml.nitro.internal.items.ItemKindsTest", [])
    print("Panel item kinds (Framework: Nitro Devices, tests/ItemKindsTest.java)\n  " + (p.stdout + p.stderr).strip().replace("\n", "\n  "))
    if p.returncode:
        FAIL.append("the panel item kinds test failed")


def bitwig_compare(classes: Path, work: Path, ours: Path):
    """Bitwig's own Oscilloscope programs beside ours (NEWEST, the installed Bitwig's Library)."""
    d = work / "bitwig"
    d.mkdir(exist_ok=True)
    out = harness(NEWEST, classes, ["--bitwig", str(BITWIG_SCOPE), str(d)])
    objs = []
    for name in ("select", "sample_period"):
        ll = d / f"{name}.ll"
        if not ll.is_file():
            FAIL.append(f"Bitwig's program {name} not found in {BITWIG_SCOPE.name}: {out[-800:]}")
            return
        # Their shared helpers carry the same names in each program: keep each program's own.
        text = re.sub(r"@__(NoteEvent|NoteTriggerEvent|WavetableEvent|ModuleTrigger2?|SemiToG)_constructor", rf"@{name}_\1_constructor",
                      ll.read_text(encoding="utf-8"))
        ll.write_text(text, encoding="utf-8")
        o = d / f"{name}.o"
        if not clang("-c", "-Wno-override-module", str(ll), "-o", str(o)):
            return
        objs.append(str(o))
    exe = d / "compare.exe"
    if not clang("-D_CRT_SECURE_NO_WARNINGS", str(HERE / "bitwig_compare.c"), *objs, str(ours), "-o", str(exe)):
        return
    p = subprocess.run([str(exe)], capture_output=True, text=True, timeout=600)
    print(f"  {NEWEST}: against Bitwig's own Oscilloscope programs: " + p.stdout.strip().replace("\n", "\n  "))
    if p.returncode:
        FAIL.append("our program differs from Bitwig's Oscilloscope")


def newest_loader() -> Path:
    """The newest Patchbay core release (Patchbay-<version>-core.zip), by semver."""
    def key(f: Path):
        core, _, pre = f.name[len("Patchbay-"):-len("-core.zip")].partition("-")
        return [int(x) for x in core.split(".")], not pre, [(0, int(x), "") if x.isdigit() else (1, 0, x) for x in pre.split(".")]
    folder = WS / "BML" / "loader" / "releases"
    found = [f for f in folder.glob("Patchbay-*-core.zip") if re.fullmatch(r"Patchbay-\d+\.\d+\.\d+(-[0-9A-Za-z.]+)?-core\.zip", f.name)]
    return max(found, key=key, default=folder / "Patchbay-<version>-core.zip")


LOADER = newest_loader()
FRAMEWORK = "custom-device-registrar"


def item_releases() -> list[Path]:
    """Nitro: Displays at its current version (its mod.json), and Framework: Nitro Devices at the version that requires."""
    import json
    req = lambda manifest, mod: next(r["min_version"] for r in json.loads(Path(manifest).read_text(encoding="utf-8"))["requires"] if r["id"] == mod)
    items = json.loads((WS / "Mods" / "nitro-panel-items" / "mod.json").read_text(encoding="utf-8"))["mod"]["version"]
    items_zip = WS / "Mods" / "nitro-panel-items" / "releases" / f"nitro-panel-items-{items}.zip"
    fw = req(WS / "Mods" / "nitro-panel-items" / "mod.json", FRAMEWORK)
    return [WS / "BML" / "frameworks" / FRAMEWORK / "releases" / f"{FRAMEWORK}-{fw}.zip", items_zip]


def framework_helper(work: Path) -> Path | None:
    """Nitro: Panel Items and Framework: Nitro Devices as Patchbay prepares them for NEWEST (written against 6.1.4's
    names): the releases mod.json requires (ITEMS_ZIP and FRAMEWORK_ZIP name other builds). Returns the prepared helper
    jar; the suite's mod bindings (for the registrations) are beside it."""
    import zipfile
    releases = item_releases()
    if os.environ.get("FRAMEWORK_ZIP"):
        releases[0] = Path(os.environ["FRAMEWORK_ZIP"])
    if os.environ.get("ITEMS_ZIP"):
        releases[1] = Path(os.environ["ITEMS_ZIP"])
    for f in (*releases, LOADER):
        if not f.is_file():
            FAIL.append(f"panel check: {f} is missing")
            return None
    add = work / "add"
    for release in releases:
        zipfile.ZipFile(release).extractall(add)
    suite = work / f"suite-{NEWEST}"
    p = subprocess.run([sys.executable, str(WS / "BML" / "tools" / "patchbay_build.py"), "suite", NEWEST, "--out", str(suite), "--loader", str(LOADER),
                        "--mods", "action-menu-composition-framework,notifications-framework,preferences-composition-framework", "--add-mods", str(add)],
                       cwd=WS, capture_output=True, text=True)
    if p.returncode:
        FAIL.append(f"panel check: suite: {(p.stdout + p.stderr)[-800:]}")
        return None
    p = subprocess.run([str(BITWIG / "jre" / "bin" / "java.exe"), "-cp", str(suite / "loader" / "app" / "patchbay.jar"), "patchbay.loader.JavaPreparer",
                        "--loader-root", str(suite / "loader"), "--bitwig-bin", str(BITWIG / "bin"), "--mods-root", str(suite / "mods")],
                       cwd=suite, capture_output=True, text=True)
    if "PREPARE_OK" not in p.stdout + p.stderr:
        FAIL.append(f"panel check: prepare: {(p.stdout + p.stderr)[-800:]}")
        return None
    print(f"{' and '.join(r.stem for r in releases)}, prepared for {NEWEST} by Patchbay")
    return suite / "loader" / "mod-runtime" / "helper.jar"


def panel_check(module: Path, device: Path, work: Path, safety: bool = False):
    helper = framework_helper(work)
    if helper is None:
        return
    out = work / "panel"
    out.mkdir(exist_ok=True)
    p = subprocess.run([str(JDK / "javac"), "-nowarn", "-cp", jars(NEWEST), "-d", str(out), str(HERE / "panel" / "PanelCheck.java"),
                        str(HERE / "panel" / "DeviceCheck.java"), str(HERE / "panel" / "PixelCheck.java")],
                       capture_output=True, text=True)
    if p.returncode:
        FAIL.append(f"panel harness: {p.stderr[-1500:]}")
        return
    env = dict(os.environ, PATH=str(BITWIG / "bin") + os.pathsep + os.environ["PATH"],
               BML_MOD_CONFIG=str(helper.parent / "mod-bindings.properties"))
    p = subprocess.run([str(JDK / "java"), f"-Dtier={'safety' if safety else 'full'}", f"-DinstallationRoot={BITWIG}", f"-Djava.library.path={BITWIG / 'bin'}", f"-Dmodule.file={module}", f"-Ddevice.file={device}", f"-Dpixels.dir={BUILD / 'pixels'}",
                        "-cp", f"{jars(NEWEST)};{out};{helper};{WS / 'BML' / 'modkit' / 'out' / 'bml-api.jar'}", "PanelCheck",
                        str(HERE / "harness" / f"groups-{NEWEST}.txt"), str(TEST_DEVICE)],
                       stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, errors="replace", env=env, cwd=out, timeout=1200)
    text = p.stdout   # (Bitwig's log and ours, in order)
    keep = [l for l in text.splitlines() if l.startswith(("  ok", "  FAIL", "RESULT", "COST", "PIXELS", "      at")) or " THREW " in l]
    print(f"Bitwig {NEWEST}'s objects\n  " + "\n  ".join(keep))
    if "RESULT PANEL_OK" not in text:
        FAIL.append("panel check failed")
    # What Bitwig's network builder logs for ours must be what it logs for its own Oscilloscope in the same slot.
    found = re.findall(r"NETWORK (.+?)\n(.*?)NETWORK END", text, re.S)
    logs = [l for l in found if l[0] != "device"]
    strip = lambda s: sorted(re.sub(r"^\[[^\]]*\]\s*", "", l) for l in s.splitlines() if "error" in l or "warn" in l)
    if safety:   # (the comparison with Bitwig's own Oscilloscope is the full suite's; here, nothing left out of the device)
        logs = []
    # The same messages (the test device has nothing plugged into the module, so both are left out of the network); how
    # often a message repeats follows the inputs a program reads from a port's "connected" output (ours: three).
    if safety:
        pass
    elif len(logs) == 2 and strip(logs[0][1]) and sorted(set(strip(logs[1][1]))) == sorted(set(strip(logs[0][1]))):
        print(f"  ok   the network builder logs for Oscilloscope+ the messages it logs for Bitwig's Oscilloscope "
              f"({len(strip(logs[1][1]))} lines and {len(strip(logs[0][1]))}: {sorted(set(strip(logs[0][1])))[0][:90]})")
    else:
        FAIL.append(f"the network builder logs differ: {logs}")
    # The device: everything it holds is wired from its own inputs, so Bitwig's network builder leaves nothing out.
    device_log = [l for name, block in found if name == "device" for l in strip(block)]
    if any(name == "device" for name, _ in found) and not device_log:
        print("  ok   the network builder logs nothing for the device: every component is taken into the network")
    else:
        FAIL.append(f"the network builder logs for the device: {device_log[:5]}")


def safety(files: list[str]) -> int:
    """The safety tier (see the top): NEWEST only, about a minute."""
    module, device = files_of(files)
    work = Path(tempfile.mkdtemp(prefix="nitro-oscilloscope-safety-"))
    version = os.environ.get("CHECK_VERSION") or NEWEST
    try:
        print(f"Safety tier, Bitwig {version}")
        classes = port(version, work)
        read_check(version, classes, module)
        read_check(version, classes, device)
        ll = work / "dev.ll"
        out = harness(version, classes, [str(DEVICE_PROGRAM), str(ll)])
        if "IR_OK" not in out:
            FAIL.append(f"no device IR: {out[-1500:]}")
        else:
            obj, exe = work / "dev.o", work / "drive-device.exe"
            if clang("-c", "-Wno-override-module", str(ll), "-o", str(obj)) and clang("-D_CRT_SECURE_NO_WARNINGS", str(HERE / "drive_device.c"), str(obj), "-o", str(exe)):
                p = subprocess.run([sys.executable, str(HERE / "device_test.py"), str(exe), str(work / "safety"), "--safety"], capture_output=True, text=True, timeout=600)
                print("  " + (p.stdout + p.stderr).strip().replace("\n", "\n  "))
                if p.returncode:
                    FAIL.append("the device program's safety run failed")
        panel_check(module, device, work, safety=True)
    finally:
        shutil.rmtree(work, ignore_errors=True)
    if FAIL:
        print("SAFETY_FAIL")
        for f in FAIL:
            print("  " + f)
        return 1
    print("SAFETY_OK (the full suite: check.py --full)")
    return 0


def files_of(files: list[str]):
    """The module and device to check: the given files, or generated into build/."""
    if not files:
        for old in [*BUILD.glob("*.bwmodule"), *BUILD.glob("*.bwdevice")]:   # what an older generator left (a renamed file) isn't checked
            old.unlink()
        p = subprocess.run([sys.executable, str(MOD / "src" / "generator" / "generate.py"), str(BUILD)], capture_output=True, text=True)
        if p.returncode:
            raise SystemExit(p.stdout + p.stderr)
        files = [str(f) for f in sorted(BUILD.glob("*.bwmodule"))] + [str(f) for f in sorted(BUILD.glob("*.bwdevice"))]
    return (Path(next(f for f in files if f.endswith(".bwmodule"))).resolve(), Path(next(f for f in files if f.endswith(".bwdevice"))).resolve())


def main(files: list[str]) -> int:
    if not files:
        for old in [*BUILD.glob("*.bwmodule"), *BUILD.glob("*.bwdevice")]:   # what an older generator left (a renamed file) isn't checked
            old.unlink()
        p = subprocess.run([sys.executable, str(MOD / "src" / "generator" / "generate.py"), str(BUILD)], capture_output=True, text=True)
        if p.returncode:
            raise SystemExit(p.stdout + p.stderr)
        files = [str(f) for f in sorted(BUILD.glob("*.bwmodule"))] + [str(f) for f in sorted(BUILD.glob("*.bwdevice"))]
    module = Path(next(f for f in files if f.endswith(".bwmodule"))).resolve()
    device = Path(next(f for f in files if f.endswith(".bwdevice"))).resolve()
    work = Path(tempfile.mkdtemp(prefix="nitro-oscilloscope-check-"))
    try:
        ours = None
        for version in ([os.environ["CHECK_VERSION"]] if os.environ.get("CHECK_VERSION") else VERSIONS):
            print(f"Bitwig {version}")
            classes = port(version, work)
            read_check(version, classes, module)
            negative_control(version, classes, work)
            obj = program(version, classes, work)
            read_check(version, classes, device)
            negative_control_device(version, classes, work)
            device_program(version, classes, work)
            if version == NEWEST:
                ours = obj
                if obj is not None:
                    bitwig_compare(classes, work, obj)
        model_test(work)
        p = subprocess.run([sys.executable, str(HERE / "structure.py"), str(module), str(device)], capture_output=True, text=True)
        print("Our reader\n  " + p.stdout.strip().replace("\n", "\n  "))
        if p.returncode:
            FAIL.append("structure check failed")
        panel_check(module, device, work)
    finally:
        shutil.rmtree(work, ignore_errors=True)
    if FAIL:
        print("CHECK_FAIL")
        for f in FAIL:
            print("  " + f)
        return 1
    print("CHECK_OK")
    return 0


if __name__ == "__main__":
    args = sys.argv[1:]
    if "--full" in args:
        sys.exit(main([a for a in args if a != "--full"]))
    sys.exit(safety(args))
