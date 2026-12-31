"""Test-only, never released: checks Framework: Nitro Devices' refusal of oversized data arrays offline (no Bitwig launch).

  python codecheck.py --registrar <Nitro Devices helper.jar, prepared for the version> --api <bml-api.jar>
                     --prepared <the install's loader/mod-runtime/deep-verify-replacements.jar> [--version 6.1.10]
                     [--jars <bitwig.jar> <libs.jar>]

--jars runs the check on another platform's jars of that version (Linux, macOS: the same names as Windows), with the
harness ported for the version and the installed Bitwig's native libraries.

Writes modules with one array of 4096, 4097 and 8208 floats (oversize.py), then runs the framework's own file check
(CodeCheck) on them, on a module whose program doesn't decode, and on Pitches+ and Oscilloscope's released files, read with Bitwig's own readers set up by
Pitches+'s check harness. Expected: 4096 and our released files allowed; 4097 and 8208 refused, naming the array and
its size; the undecodable program refused as made for another version; and with those folders as Device Folders, Bitwig's own reader (prepared by Patchbay, with the framework's
hook in it) fails to read the refused files, with the same message, and reads the others. The prepared classes come first, as in Bitwig: Patchbay opens the fields the check reads. Prints CODE_CHECK_ARRAYS_OK; exits 1 on a failure. Needs the installed Bitwig of that version (its native
libraries are loaded read-only).
"""
import argparse, json, os, shutil, subprocess, sys, tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
NITRO = HERE.parents[3]  # Mods/nitro
sys.path.insert(0, str(NITRO / "pitches-plus" / "check"))
import check  # noqa: E402  Pitches+'s check: the harness port and paths

ap = argparse.ArgumentParser()
ap.add_argument("--registrar", required=True)
ap.add_argument("--api", required=True)
ap.add_argument("--prepared", required=True)
ap.add_argument("--version", default="6.1.10")
ap.add_argument("--jars", nargs=2)
a = ap.parse_args()
work = Path(tempfile.mkdtemp(prefix="nitro-codecheck-arrays-"))
try:
    harness = check.port(a.version, work)
    files = []
    for n in (4096, 4097, 8208):
        subprocess.run([sys.executable, str(HERE / "oversize.py"), str(work / "modules"), str(n)], check=True, capture_output=True)
        files.append(f"{work / 'modules' / f'Array Size Test {n}.bwmodule'}=" + ("pass" if n <= 4096 else f"refuse:BIG:{n}"))
    subprocess.run([sys.executable, str(HERE / "oversize.py"), str(work / "modules"), "256", "broken"], check=True, capture_output=True)
    files.append(f"{work / 'modules' / 'Broken Program Test.bwmodule'}=version")
    def newest(pkg):  # the newest release folder, by version number
        key = lambda d: [int(x) if x.isdigit() else x for x in d.name.replace("-dev.", ".").split(".")]
        return max((d for d in (NITRO / pkg / "releases").iterdir() if d.is_dir()), key=key)
    for rel in (newest("pitches-plus"), newest("oscilloscope")):
        files += [f"{f}=pass" for f in sorted(rel.iterdir()) if f.suffix in (".bwmodule", ".bwdevice", ".bwmodulator")]
    folders = sorted({str(Path(f.rsplit("=", 1)[0]).parent) for f in files})
    (work / "config.json").write_text(json.dumps({"schema_version": 1, "folders": folders}), encoding="utf-8")
    classes = work / "codecheck"
    cp = os.pathsep.join([a.prepared, a.registrar, (os.pathsep.join(a.jars) if a.jars else check.jars(a.version).replace(";", os.pathsep)), a.api, str(harness)])
    p = subprocess.run([str(check.JDK / "javac"), "-nowarn", "-proc:none", "-cp", cp, "-d", str(classes)]
                       + [str(f) for f in (HERE / "codecheck").rglob("*.java")], capture_output=True, text=True)
    if p.returncode:
        print(p.stdout + p.stderr); print("CODE_CHECK_ARRAYS_FAIL build"); sys.exit(1)
    env = dict(os.environ, PATH=str(check.BITWIG / "bin") + os.pathsep + os.environ["PATH"])
    p = subprocess.run([str(check.JDK / "java"), f"-DinstallationRoot={check.BITWIG}", f"-Djava.library.path={check.BITWIG / 'bin'}",
                        "-cp", os.pathsep.join([str(classes), cp]), "bml.nitro.internal.CodeCheckArrays",
                        str(check.HERE / "harness" / f"groups-{a.version}.txt"), str(work / "config.json"), *files],
                       capture_output=True, text=True, env=env, timeout=600, cwd=harness)
    lines = [l for l in (p.stdout + p.stderr).splitlines() if l.startswith(("ok ", "FAIL", "CODE_CHECK")) or "code check" in l]
    print("\n".join(lines) if lines else (p.stdout + p.stderr)[-3000:])
    if p.returncode == 0 and any("code check of" in l and "failed" in l for l in lines):  # a file not checked passes too
        print("CODE_CHECK_ARRAYS_FAIL a file couldn't be checked"); sys.exit(1)
    sys.exit(p.returncode)
finally:
    shutil.rmtree(work, ignore_errors=True)
