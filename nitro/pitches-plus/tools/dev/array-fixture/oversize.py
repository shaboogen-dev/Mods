"""Test-only (never shipped), and it may stop Bitwig's audio engine: writes "Array Oversize Test.bwmodule", a module with
one data array BIG of 8208 floats (the size reported to stop the engine), read by a Nitro program whose output is
always silent, and the double-click button nitro.item:test-oversize (fixture.OversizeButton) that writes every value
of BIG in one DataArray edit.

  python oversize.py <out folder> [N [broken]]

A separate module from Pitches+ Array Test, so the normal edits there can never reach it. With N, the array holds N
floats and the module is "Array Size Test N" (its own ID), for codecheck.py's checks of Nitro Devices' size refusal.
With "broken", the program is text that isn't Nitro and the module is "Broken Program Test": a program that doesn't
decode, which Nitro Devices refuses too.
"""
import sys
from pathlib import Path

GEN = Path(__file__).resolve().parents[3] / "src" / "generator"
sys.path.insert(0, str(GEN))
from bwmodule import ramona, schema  # noqa: E402
from bwmodule.schema import (at, audio, box, conn, data_array, group, module, nitro, outport, panel, panel_item,  # noqa: E402
                             port_widget, size, value_floats)
import generate  # noqa: E402

N = int(sys.argv[2]) if len(sys.argv) > 2 else 8208
UUID = "c3e8a1f4-5b27-4d96-8e0a-71f2b9d4c605" if len(sys.argv) <= 2 else "c3e8a1f4-5b27-4d96-8e0a-%012x" % N
NAME = "Array Oversize Test" if len(sys.argv) <= 2 else "Array Size Test %d" % N
DESCRIPTION = "Test only, may stop the audio engine: one data array of %d floats" % N
PROGRAM = """component array_oversize_test
{
   value_inport f32[%d] big;
   audio_outport f32 out;

   process
   {
      out = big[%d] * 0.0;
   }
}
""" % (N, N - 1)

big = data_array("BIG", [0.0] * N)
if sys.argv[3:4] == ["broken"]:
    PROGRAM, NAME, UUID = "this is not a Nitro program {\n", "Broken Program Test", "c3e8a1f4-5b27-4d96-8e0a-0000000b0b0b"
atom = nitro(PROGRAM, [conn(big)], [value_floats("big", N)], [audio("out", 1)], False)
out = outport("OUT", "Out", conn(atom, 0))
root = box([panel_item("test-oversize", size(44, 7, True, False)), group([port_widget(out, at(0, 1, 5, 5))], size(5, 7))],
           border=1, brightness=3, title_color=998)
m = module(UUID, NAME, "Data", DESCRIPTION, "Patchbay", [big, atom, out], [panel("Panel", root, 52, 12, resizable=True)])

dest = Path(sys.argv[1])
dest.mkdir(parents=True, exist_ok=True)
meta = schema.metadata(UUID, NAME, "Data", DESCRIPTION, "Patchbay", generate.WRITTEN_FOR)
data = ramona.document(meta, m, generate.DOCUMENT_VERSION)
(dest / f"{NAME}.bwmodule").write_bytes(data)
print(f"GENERATED {NAME}.bwmodule  {len(data)} bytes")
