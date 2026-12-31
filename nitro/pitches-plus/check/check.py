#!/usr/bin/env python3
"""Offline check of the built module files. Runs nothing in Bitwig and changes no install.

  python check/check.py              generates the module into build/ (src/generator/generate.py) and checks it
  python check/check.py <file>...    checks these module files
  --with <release zip>                 (repeatable) the item check uses these Panel Items / Nitro Devices releases

For each Bitwig version in VERSIONS (its jars in bitwig/jars/<version>, read-only):
  1. Bitwig's own module reader reads each file; reading compiles its Nitro text with Bitwig's compiler.
     A Nitro error is logged by Bitwig and fails the check.
  2. Negative control: a copy of the piano roll with a deliberate Nitro error must be reported.
  3. The piano roll's program is compiled with Bitwig's compiler to LLVM IR; clang compiles that IR
     with drive.c, and logic_test.py checks its outputs on phase ramps, frame by frame.
Then structure.py reads every file back with our own reader and checks the panel and wiring as declared,
and panel/ItemCheck.java (ITEM_VERSION, the installed Bitwig) runs Nitro: Panel Items' piano-roll item (its helper jar,
prepared by Patchbay) on Bitwig's objects: the network builder, the roll built for the marker in the face, the editor and the
Embed panel, press and drag searches, every gesture on the module's array with undo and redo, and the cost of the
framework's check on items that aren't markers.

Needs: JDK 25 (javac, java) per standard 11, the installed Bitwig (its native libraries are loaded
read-only, standard 8), and clang (LLVM) for step 3. The harness is written against 6.1.7's names and
ported to each version by the substitutions below; panel/ItemCheck.java is written against ITEM_VERSION's.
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
            ("hBi.unz().beI(new File(p))", "hBi.qKA().v33(new File(p))"),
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
            ("Uev.unz().beI(new File(p))", "Uev.UNj().cfM(new File(p))"),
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
            ("jkG.unz().beI(new File(p))", "jkG.cyM().sxw(new File(p))"),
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

FAIL: list[str] = []


def jars(version: str) -> str:
    d = WS / "bitwig" / "jars" / version
    short = version.replace(".", "")
    return f"{d / f'bitwig{short}.jar'};{d / f'libs{short}.jar'}"


def port(version: str, work: Path) -> Path:
    """The harness for one version: sources ported, compiled into work/<version>."""
    out = work / version
    (out / "harness").mkdir(parents=True, exist_ok=True)
    for name in ("ModuleCheck.java", "IrDump.java"):
        s = (HERE / "harness" / name).read_text(encoding="utf-8")
        for a, b in VERSIONS[version].get(name, []):
            n = len(re.findall(a, s)) if a.startswith(r"\b") else s.count(a)
            if n == 0:
                raise SystemExit(f"port {version} {name}: '{a}' not found")
            s = re.sub(a, b, s) if a.startswith(r"\b") else s.replace(a, b)
        (out / ("harness" if name == "IrDump.java" else "") / name).write_text(s, encoding="utf-8")
    p = subprocess.run([str(JDK / "javac"), "-nowarn", "-cp", jars(version), "-d", str(out),
                        str(out / "ModuleCheck.java"), str(out / "harness" / "IrDump.java")], capture_output=True, text=True)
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


def read_check(version: str, classes: Path, files: list[Path]):
    out = harness(version, classes, [str(f) for f in files])
    blocks = out.split("\n== ")[1:]
    for f, b in zip(files, blocks):
        errors = [l for l in b.splitlines() if "Error compiling nitro" in l or "nitro atom" in l.lower() and "error" in l.lower()]
        if "READ_OK" not in b:
            FAIL.append(f"{version}: {f.name} not read: {b[:600]}")
        elif errors:
            FAIL.append(f"{version}: {f.name}: Nitro error: {b[:1500]}")
        else:
            print(f"  {version}: {f.name}: read by Bitwig's module reader, Nitro compiled")
    if len(blocks) != len(files):
        FAIL.append(f"{version}: {len(blocks)} of {len(files)} files reached the reader")


def negative_control(version: str, classes: Path, work: Path):
    """A copy of the piano roll with one Nitro error must be reported, or the read check proves nothing."""
    src = work / "bad-src"
    if not src.exists():
        shutil.copytree(MOD / "src", src, ignore=shutil.ignore_patterns("__pycache__"))
        n = src / "generator" / "nitro" / "pitches_plus.nitro"
        n.write_text(n.read_text(encoding="utf-8").replace("g = 1;", "g = 1 +;", 1), encoding="utf-8")
        sys.path.insert(0, str(src / "generator"))
        from bwmodule import ramona, schema
        from modules import pitches_plus as m
        (work / "Broken.bwmodule").write_bytes(ramona.document(schema.metadata(m.UUID, "Broken", m.CATEGORY, "", "Patchbay", "6.0"),
                                                               m.build(src / "generator"), 196))
    out = harness(version, classes, [str(work / "Broken.bwmodule")])
    if "Error compiling nitro" in out:
        print(f"  {version}: negative control: a deliberate Nitro error is reported")
    else:
        FAIL.append(f"{version}: negative control: a Nitro error was not reported")


def logic(version: str, classes: Path, work: Path):
    ll = work / f"pitches_plus-{version}.ll"
    out = harness(version, classes, [str(MOD / "src" / "generator" / "nitro" / "pitches_plus.nitro"), str(ll)])
    if "IR_OK" not in out:
        FAIL.append(f"{version}: no IR: {out[-1500:]}")
        return
    obj, exe = work / f"pr-{version}.o", work / f"drive-{version}.exe"
    for cmd in ([str(CLANG), "-O1", "-c", "-Wno-override-module", str(ll), "-o", str(obj)],
                [str(CLANG), "-O1", "-D_CRT_SECURE_NO_WARNINGS", str(HERE / "drive.c"), str(obj), "-o", str(exe)]):
        p = subprocess.run(cmd, capture_output=True, text=True)
        if p.returncode:
            FAIL.append(f"{version}: clang: {p.stderr[-1500:]}")
            return
    p = subprocess.run([sys.executable, str(HERE / "logic_test.py"), str(exe)], capture_output=True, text=True, timeout=1800)
    print("  " + version + ": " + p.stdout.strip().replace("\n", "\n  "))
    if p.returncode:
        FAIL.append(f"{version}: logic test failed")
    # The up / down buttons' program
    ll = work / f"setter-{version}.ll"
    out = harness(version, classes, [str(MOD / "src" / "generator" / "nitro" / "pitches_plus_setter.nitro"), str(ll)])
    if "IR_OK" not in out:
        FAIL.append(f"{version}: no IR for the setter: {out[-1500:]}")
        return
    obj, exe = work / f"setter-{version}.o", work / f"setter-{version}.exe"
    for cmd in ([str(CLANG), "-O1", "-c", "-Wno-override-module", str(ll), "-o", str(obj)],
                [str(CLANG), "-O1", "-D_CRT_SECURE_NO_WARNINGS", str(HERE / "setter_drive.c"), str(obj), "-o", str(exe)]):
        p = subprocess.run(cmd, capture_output=True, text=True)
        if p.returncode:
            FAIL.append(f"{version}: clang (setter): {p.stderr[-1500:]}")
            return
    p = subprocess.run([sys.executable, str(HERE / "setter_test.py"), str(exe)], capture_output=True, text=True, timeout=300)
    print("  " + version + ": " + p.stdout.strip().replace("\n", "\n  "))
    if p.returncode:
        FAIL.append(f"{version}: setter test failed")


def parse_60(work: Path):
    """Bitwig 6.0: our Nitro texts parse with its parser. Syntax only: 6.0's reader isn't ported here."""
    out = work / "6.0"
    (out / "harness").mkdir(parents=True, exist_ok=True)
    p = subprocess.run([str(JDK / "javac"), "-nowarn", "-cp", jars("6.0"), "-d", str(out), str(HERE / "harness" / "Parse60.java")],
                       capture_output=True, text=True)
    if p.returncode:
        FAIL.append(f"6.0 parser harness: {p.stderr[-800:]}")
        return
    texts = sorted((MOD / "src" / "generator" / "nitro").glob("*.nitro")) + [work / "bad-src" / "generator" / "nitro" / "pitches_plus.nitro"]
    p = subprocess.run([str(JDK / "java"), "-cp", f"{jars('6.0')};{out}", "harness.Parse60", *map(str, texts)], capture_output=True, text=True, timeout=300)
    lines = [l for l in p.stdout.splitlines() if l.startswith("PARSE_")]
    good = all(l.startswith("PARSE_OK") for l in lines[:-1]) and len(lines) == len(texts)
    if good and lines[-1].startswith("PARSE_FAIL"):
        print(f"Bitwig 6.0\n  6.0: {len(texts) - 1} Nitro texts parse (syntax only); the deliberate error is reported")
    else:
        FAIL.append("6.0 parse: " + " | ".join(lines))


def newest_loader() -> Path:
    """The newest Patchbay core release (Patchbay-<version>-core.zip), by semver."""
    def key(f: Path):
        core, _, pre = f.name[len("Patchbay-"):-len("-core.zip")].partition("-")
        return [int(x) for x in core.split(".")], not pre, [(0, int(x), "") if x.isdigit() else (1, 0, x) for x in pre.split(".")]
    folder = WS / "BML" / "loader" / "releases"
    found = [f for f in folder.glob("Patchbay-*-core.zip") if re.fullmatch(r"Patchbay-\d+\.\d+\.\d+(-[0-9A-Za-z.]+)?-core\.zip", f.name)]
    return max(found, key=key, default=folder / "Patchbay-<version>-core.zip")


LOADER = newest_loader()
ITEM_VERSION = "6.1.10"   # the installed Bitwig: the preparer and the native libraries are its own. ItemCheck.java is written against it.
WITH: list[Path] = []      # --with <release zip>: the Panel Items and Nitro Devices releases to use instead of the current ones
FRAMEWORK = "custom-device-registrar"


def item_releases() -> list[Path]:
    """Nitro: Displays at its current version (its mod.json), and Framework: Nitro Devices at the version that requires
    (or the releases given with --with)."""
    import json
    if WITH:
        return WITH
    req = lambda manifest, mod: next(r["min_version"] for r in json.loads(Path(manifest).read_text(encoding="utf-8"))["requires"] if r["id"] == mod)
    items = json.loads((WS / "Mods" / "nitro-panel-items" / "mod.json").read_text(encoding="utf-8"))["mod"]["version"]
    items_zip = WS / "Mods" / "nitro-panel-items" / "releases" / f"nitro-panel-items-{items}.zip"
    fw = req(WS / "Mods" / "nitro-panel-items" / "mod.json", FRAMEWORK)
    return [WS / "BML" / "frameworks" / FRAMEWORK / "releases" / f"{FRAMEWORK}-{fw}.zip", items_zip]


def item_check(module: Path, work: Path):
    """The roll is Nitro: Panel Items' piano-roll item, registered with Framework: Nitro Devices. Their code is written
    against 6.1.4's names; an ITEM_VERSION suite prepared with Patchbay (the loader named in LOADER) translates it, as Bitwig would
    get it, and the item is found through the registration (Patchbay's mod bindings). ItemCheck then runs it on that Bitwig's objects: Bitwig's network builder, the roll built through the factory
    in the face, editor and Embed panel, press and drag searches, and every gesture with undo, redo and undo."""
    import zipfile
    releases = item_releases()
    device = WS / "research" / "grid-pitches-plus" / "Marker Probe.bwdevice"
    for f in (*releases, device, LOADER):
        if not f.is_file():
            FAIL.append(f"item check: {f} is missing")
            return
    add = work / "add"
    for release in releases:
        zipfile.ZipFile(release).extractall(add)
    version = " and ".join(r.stem for r in releases)
    suite = work / f"suite-{ITEM_VERSION}"
    p = subprocess.run([sys.executable, str(WS / "BML" / "tools" / "patchbay_build.py"), "suite", ITEM_VERSION, "--out", str(suite), "--loader", str(LOADER),
                        "--mods", "action-menu-composition-framework,notifications-framework,preferences-composition-framework", "--add-mods", str(add)],
                       cwd=WS, capture_output=True, text=True)
    if p.returncode:
        FAIL.append(f"item check: suite: {(p.stdout + p.stderr)[-800:]}")
        return
    p = subprocess.run([str(BITWIG / "jre" / "bin" / "java.exe"), "-cp", str(suite / "loader" / "app" / "patchbay.jar"), "patchbay.loader.JavaPreparer",
                        "--loader-root", str(suite / "loader"), "--bitwig-bin", str(BITWIG / "bin"), "--mods-root", str(suite / "mods")],
                       cwd=suite, capture_output=True, text=True)
    if "PREPARE_OK" not in p.stdout + p.stderr:
        FAIL.append(f"item check: prepare: {(p.stdout + p.stderr)[-800:]}")
        return
    helper = suite / "loader" / "mod-runtime" / "helper.jar"
    out = work / "item"
    out.mkdir(exist_ok=True)
    p = subprocess.run([str(JDK / "javac"), "-nowarn", "-cp", jars(ITEM_VERSION), "-d", str(out), str(HERE / "panel" / "ItemCheck.java")], capture_output=True, text=True)
    if p.returncode:
        FAIL.append(f"item harness: {p.stderr[-1500:]}")
        return
    env = dict(os.environ, PATH=str(BITWIG / "bin") + os.pathsep + os.environ["PATH"],
               BML_MOD_CONFIG=str(suite / "loader" / "mod-runtime" / "mod-bindings.properties"))
    p = subprocess.run([str(JDK / "java"), f"-DinstallationRoot={BITWIG}", f"-Djava.library.path={BITWIG / 'bin'}", f"-Droll.file={module}",
                        "-cp", f"{jars(ITEM_VERSION)};{out};{helper};{WS / 'BML' / 'modkit' / 'out' / 'bml-api.jar'}", "ItemCheck",
                        str(HERE / "harness" / f"groups-{ITEM_VERSION}.txt"), str(device)],
                       capture_output=True, text=True, errors="replace", env=env, cwd=out, timeout=1200)
    text = p.stdout + p.stderr
    keep = [l for l in text.splitlines() if l.startswith(("  ok", "  FAIL", "COST", "RESULT", "   Main press", "   Editor press", "   Embed press"))]
    print(f"The piano roll ({version}, prepared for {ITEM_VERSION} by Patchbay) on Bitwig {ITEM_VERSION}'s objects\n  " + "\n  ".join(keep))
    if "RESULT ITEM_OK" not in text:
        FAIL.append("item check failed")


def main(files: list[str]) -> int:
    if not files:
        for old in [*BUILD.glob("*.bwmodule"), *BUILD.glob("*.bwdevice")]:   # what an older generator left (a renamed file) isn't checked
            old.unlink()
        p = subprocess.run([sys.executable, str(MOD / "src" / "generator" / "generate.py"), str(BUILD)], capture_output=True, text=True)
        if p.returncode:
            raise SystemExit(p.stdout + p.stderr)
        files = [str(f) for f in sorted(BUILD.glob("*.bwmodule"))]
    paths = [Path(f).resolve() for f in files]
    work = Path(tempfile.mkdtemp(prefix="nitro-pitches-plus-check-"))
    try:
        for version in ([os.environ["CHECK_VERSION"]] if os.environ.get("CHECK_VERSION") else VERSIONS):
            print(f"Bitwig {version}")
            classes = port(version, work)
            read_check(version, classes, paths)
            negative_control(version, classes, work)
            if any(p.name == "Pitches+.bwmodule" for p in paths):
                logic(version, classes, work)
        parse_60(work)
        p = subprocess.run([sys.executable, str(HERE / "structure.py"), *map(str, paths)], capture_output=True, text=True)
        print("Our reader\n  " + p.stdout.strip().replace("\n", "\n  "))
        if p.returncode:
            FAIL.append("structure check failed")
        item_check(paths[0], work)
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
    while "--with" in args:
        i = args.index("--with")
        WITH.append(Path(args[i + 1]).resolve())
        del args[i:i + 2]
    sys.exit(main(args))
