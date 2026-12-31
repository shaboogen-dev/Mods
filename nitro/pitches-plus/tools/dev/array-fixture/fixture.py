"""Test-only, never released: builds the data array test for a test install and checks it offline (no Bitwig launch).

  python fixture.py --registrar <Nitro Devices helper.jar> --bitwig <bitwig.jar> --bitwig <libs.jar> --api <bml-api.jar> --out <folder>

Writes:
  <out>/mods/test-array-fixture/   the test mod (mod.json, panel-items.json, helper.jar): the buttons fixture.RollPattern and fixture.OversizeButton,
                                   for bml_build.py suite --add-mods <out>/mods
  <out>/nitro/Pitches+ Array Test.bwmodule   Pitches+ with its own ID and the button under its piano roll (module.py),
                                   for a Device Folder of the install
  <out>/nitro-oversize/Array Oversize Test.bwmodule   one 8208-float array and the double-click oversize button
                                   (oversize.py): MAY STOP THE AUDIO ENGINE, its own Device Folder, tested last
and runs RollPatternCheck, printing its last line (ROLL_PATTERN_OK). Exits 1 on a failure. Bitwig's jars are read only.
"""
import argparse, os, shutil, subprocess, sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ap = argparse.ArgumentParser()
ap.add_argument("--registrar", required=True)
ap.add_argument("--bitwig", action="append", required=True)
ap.add_argument("--api", required=True)
ap.add_argument("--out", required=True)
a = ap.parse_args()
out = Path(a.out)
classes = out / "classes"
shutil.rmtree(classes, ignore_errors=True)
classes.mkdir(parents=True)
cp = os.pathsep.join([a.registrar] + a.bitwig + [a.api])
src = [str(p) for p in sorted((HERE / "src").rglob("*.java"))]
p = subprocess.run(["javac", "-nowarn", "-proc:none", "--release", "21", "-cp", cp, "-d", str(classes)] + src, capture_output=True, text=True)
if p.returncode:
    print(p.stdout + p.stderr); print("FIXTURE_BUILD_FAIL"); sys.exit(1)
mod = out / "mods" / "test-array-fixture"
shutil.rmtree(mod, ignore_errors=True)
mod.mkdir(parents=True)
for f in ("mod.json", "panel-items.json"):
    shutil.copy2(HERE / "mod" / f, mod / f)
subprocess.run(["jar", "cf", str(mod / "helper.jar"), "-C", str(classes), "fixture"], check=True)
g = subprocess.run([sys.executable, str(HERE / "module.py"), str(out / "nitro")], capture_output=True, text=True)
if g.returncode:
    print(g.stdout + g.stderr); print("FIXTURE_MODULE_FAIL"); sys.exit(1)
g2 = subprocess.run([sys.executable, str(HERE / "oversize.py"), str(out / "nitro-oversize")], capture_output=True, text=True)
if g2.returncode:
    print(g2.stdout + g2.stderr); print("FIXTURE_MODULE_FAIL"); sys.exit(1)
p = subprocess.run(["java", "-cp", os.pathsep.join([str(classes), cp]), "fixture.RollPatternCheck"], capture_output=True, text=True)
print("\n".join(x for x in (g.stdout.strip(), g2.stdout.strip(), p.stderr.strip(), p.stdout.strip()) if x))  # the result line last
sys.exit(p.returncode)
