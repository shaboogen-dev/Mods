#!/usr/bin/env python3
"""Generates the mod's Grid module files from our declarations and Nitro text.

  python generate.py <out folder>     -> <out folder>/<module>.bwmodule

BML/tools/build_mod.py runs it (build.json "generate") and ships what it writes in the release folder.
Module files are always generated, never edited by hand. Python 3.12 or later, standard library only.
"""
from __future__ import annotations

import importlib
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
MODULES = ["pitches_plus"]   # modules/<name>.py, each with UUID, NAME, CATEGORY, DESCRIPTION, build()
WRITTEN_FOR = "6.0"        # the Bitwig release the files name in their metadata: the oldest supported, since a Bitwig refuses files from a newer one
DOCUMENT_VERSION = 196     # its document version


def generate() -> dict[str, bytes]:
    sys.path.insert(0, str(HERE))
    from bwmodule import ramona, schema
    files = {}
    for name in MODULES:
        m = importlib.import_module(f"modules.{name}")
        meta = schema.metadata(m.UUID, m.NAME, m.CATEGORY, m.DESCRIPTION, "Patchbay", WRITTEN_FOR)
        files[f"{m.NAME}.bwmodule"] = ramona.document(meta, m.build(HERE), DOCUMENT_VERSION)
    return files


def main() -> int:
    if len(sys.argv) != 2:
        print(__doc__)
        return 2
    out = Path(sys.argv[1])
    for rel, data in generate().items():
        target = out / rel
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)
        print(f"GENERATED {rel}  {len(data)} bytes")
    return 0


if __name__ == "__main__":
    sys.exit(main())
