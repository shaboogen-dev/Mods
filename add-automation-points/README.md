# Arranger: Add Automation Points

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: add-automation-points
>
> **Prerequisites**: **Framework: Actions and Menus**.

## What does this do?

**Arranger: Add Automation Points** adds automation points at the start and the end of a time selection on an automation lane. You set the two values and the curve between them in a dialog, and the whole edit is one Undo step.

## How do you use it?

1. Make a time selection on an automation lane, either in the Arranger or in a clip's automation in the Detail Editor.
2. Run **Add Automation Points…** from the time selection's right-click menu or from the dropdown in the time-selection toolbar. You can also give **Add Automation Points** a shortcut in **Settings > Shortcuts**, or run it from the Commander.
3. Set the points in the **Add Points** dialog and click **OK**.

The dialog has:

* **Point 1** and **Point 2**: the points at the start and the end of the selection. Click a point's button to switch it on or off. Values are in the parameter's own units (dB, Hz, % and so on) and start at what the automation already plays there.
* **Curve**: the curve from Point 1 to Point 2. Drag it to bend it, Ctrl+click it (Cmd+click on Mac) to type a percentage, or double-click it to go back to 0%. The preview follows the two values, so dragging up always bends the curve up, whether it rises or falls.

What **OK** does depends on which points are on:

* **Both points**: they replace every point already inside the selection, including any on its edges.
* **One point**: it is added and the existing points stay. With only Point 2 on, the curve is applied to the last existing point inside the selection.
* **Neither point**: nothing changes.

## Things to note

* *Add Automation Points* does not set a shortcut key by default. You will need to set this yourself.
* From a shortcut or the Commander, the action runs on the last time selection you made on an automation lane. If there isn't one, nothing happens.
* A time selection inside an automation clip edits the clip's own points. A looped clip changes in every pass, and clips that share content change together.
* In the Arranger, the menu entry isn't shown if the time selection is only partly inside an automation clip, covers more than one clip, or crosses the end of a clip's loop. The points would have no single place to go. The shortcut does nothing there either.
* If a point already exists at the same time, the added point goes after it.
* If the lane has no automation yet, it is created.
* The points are ordinary automation points, so the project opens in Bitwig without this mod.
