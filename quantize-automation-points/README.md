# Automation: Quantize Points

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: quantize-automation-points
>
> **Prerequisites**: None

## What does this do?

In Bitwig you can quantize notes, but not automation points. **Automation: Quantize Points** makes Bitwig's own **Quantize** work on automation points too.

## How do you use it?

Select some automation points, then quantize them the way you quantize notes:

* **Quantize** uses your last settings.
* **Quantize…** opens Bitwig's Quantize dialog.
* Both are also in the right-click menu of a selected point.

This works on automation lanes in the Arranger and on a clip's automation in the Detail Editor, for both launcher and arranger clips. The mod has no actions or settings of its own.

## Things to note

* The grid, amount, swing and humanize work as they do for notes. The **End** settings do nothing, as a point has no length.
* With the editor grid, points in the Arranger use the Arranger's grid, and points in the Detail Editor use the Detail Editor's grid.
* If two points land on the same grid line, both stay and the value jumps there. A point that was already on the line is only removed if removing it doesn't change the curve.
* You can quantize points on several lanes at once. The Arranger and the Detail Editor have separate selections, so one Quantize only works on one of them.
* A point can move past a neighbouring point that isn't selected, as notes can. The selected points stay in order, except that humanize can swap points that are very close together.
* Points in an arranger automation clip snap to the clip's own time. If the clip starts off the grid, its points can land off the Arranger's grid lines.
* Note expressions in the piano roll can't be quantized.
* Each Quantize is one Undo step.
* It only moves points you already have, so the project opens in Bitwig without this mod.
