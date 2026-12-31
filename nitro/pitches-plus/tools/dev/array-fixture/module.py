"""Test-only (never shipped): writes "Pitches+ Array Test.bwmodule", Pitches+ with its own ID and name and, under each
piano roll in the module's panel and the pop-out editor (the Embed panel is Pitches+'s), the test button nitro.item:test-roll-pattern (fixture.RollPattern)
and below it nitro.item:test-browse-colours (fixture.BrowseColours).

  python module.py <out folder>

Pitches+'s own generator builds it, so its ROLL array, program and panels are Pitches+'s exactly.
"""
import sys
from pathlib import Path

GEN = Path(__file__).resolve().parents[3] / "src" / "generator"
sys.path.insert(0, str(GEN))
from bwmodule import ramona, schema  # noqa: E402
from bwmodule.schema import box, panel_item, size  # noqa: E402
import generate  # noqa: E402
from modules import pitches_plus as pp  # noqa: E402

pp.UUID = "6a0f3c52-1d7e-4b8a-9c41-2e5d7f9b0a13"
pp.NAME = "Pitches+ Array Test"
pp.DESCRIPTION = "Test only: Pitches+ with a button that writes a pattern through DataArray"
roll, main_panel = pp.roll_view, pp._main_panel
with_button = lambda layout: box([roll(size(31, 19, True, True)), panel_item("test-roll-pattern", size(31, 5, True, False)),
                                  panel_item("test-browse-colours", size(31, 5, True, False))],
                                 layout, horizontal=False, gap=True)


def _main_panel(*args):
    """The module's panel and the pop-out editor get the button; the Embed panel stays Pitches+'s."""
    pp.roll_view = with_button
    try:
        return main_panel(*args)
    finally:
        pp.roll_view = roll


pp._main_panel = _main_panel

out = Path(sys.argv[1])
out.mkdir(parents=True, exist_ok=True)
meta = schema.metadata(pp.UUID, pp.NAME, pp.CATEGORY, pp.DESCRIPTION, "Patchbay", generate.WRITTEN_FOR)
data = ramona.document(meta, pp.build(GEN), generate.DOCUMENT_VERSION)
(out / f"{pp.NAME}.bwmodule").write_bytes(data)
print(f"GENERATED {pp.NAME}.bwmodule  {len(data)} bytes")
