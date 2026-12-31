#!/usr/bin/env python3
"""Generates the Grid module and device files from our declarations and Nitro text.

  python generate.py <out folder>     -> <out folder>/<module name>.bwmodule, <out folder>/<device name>.bwdevice

build.py (beside src/) runs it and ships what it writes. The files are always generated, never edited by hand.
Python 3.12 or later, standard library only.
"""
from __future__ import annotations

import importlib
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
MODULES = ["oscilloscope_plus"]   # modules/<name>.py, each with UUID, NAME, CATEGORY, DESCRIPTION, build()
DEVICES = ["oscilloscope_plus_device"]   # devices/<name>.py, the same and KEYWORDS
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
    for name in DEVICES:
        d = importlib.import_module(f"devices.{name}")
        meta = schema.device_metadata(d.UUID, d.NAME, d.CATEGORY, d.DESCRIPTION, "Patchbay", WRITTEN_FOR, d.KEYWORDS)
        files[f"{d.NAME}.bwdevice"] = ramona.document(meta, d.build(HERE), DOCUMENT_VERSION)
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
