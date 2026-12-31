# Grid: Preset Actions

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: grid-add-preset
>
> **Prerequisites**: **Framework: Actions and Menus** 0.10.0-dev.1 or later.

## What does this do?

**Grid: Preset Actions** adds the patch from a saved Poly Grid, FX Grid or Note Grid preset to the Grid you have open. You get the same modules, values, cables and layout, as if you had copied them from that preset and pasted them in.

## How do you use it?

1. Open the Grid editor of a Poly Grid, FX Grid or Note Grid.
2. In the browser, find a Poly Grid, FX Grid or Note Grid preset.
3. Right-click it and choose **Add to Open Grid**.

The patch appears below the modules that are already there, lined up with their left edge. In an empty Grid, it goes where it was saved. Undo removes it in one step.

## Things to note

* Only the patch comes across. The preset's modulators and its device settings (voices, Pre FX and Post FX) stay behind, as they do when you copy modules from one Grid to another.
* Audio In, Audio Out and other I/O modules come across as they are. A second Audio Out adds to the device's output alongside the first.
* **Add to Open Grid** isn't shown when no Grid editor is open, or when the open one belongs to Polymer, Filter+ or Sweep, whose Grids don't take pasted modules.
* If several Grid editors are open, the patch goes to the one in the same window as the browser. If none is in that window, it goes to the one opened last.
* There is no shortcut or Commander entry, as it acts on the preset you right-click.
* The result is ordinary Grid modules, so a project saved with it opens in Bitwig without mods.
