# Piano Roll: Pitch Expression Pointer

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: pitch-expression-pointer
>
> **Prerequisites**: None

## What does this do?

Editing the pitch expression of a note in the piano roll usually means switching to the pitch expression mode first.

**Piano Roll: Pitch Expression Pointer** lets you do it with the pointer tool, without switching. Hold **Alt** and you can add, move, bend and delete pitch points right on the notes, with Bitwig's own gestures.

## How do you use it?

With the pointer tool in the piano roll, hold **Alt** (**Option** on Mac). What the mouse does depends on where it is:

| With Alt held | Click | Double-click | Drag |
|---|---|---|---|
| On a point (within 6 pixels) | Selects it | Deletes it | Moves it |
| Around a point (6 to 12 pixels) | Selects it | Resets the curve on both sides of it | Bends the curve on both sides of it, in an S |
| Close to a line (within 6 pixels) | Adds a point | Resets the line | Adds a point and moves it |
| Further from a line (up to about 24 pixels) | Adds a point | Resets the line | Bends the line |
| On a note with no points | Adds a point | Nothing | Adds a point and moves it |

Anywhere else, Bitwig does what it usually does.

* New points snap to the grid in time. Hold **Shift** as well to place them off the grid.
* While dragging a point, hold **Ctrl** as well (**Cmd** on Mac) to turn pitch snapping off.

## Things to note

* A new point takes the pitch the curve has at that time, not the height of the mouse. Drag it to change it.
* You can reach a line along its whole length, even where it is far from its note.
* Near a point, the point comes first. The distances follow Bitwig's interface scale.
* Double-clicking resets the part of a line between two points. Before the first point and after the last one there is no curve to reset.
* A click, a double-click and a drag are each one Undo step.
* If the expression mode is switched on, Bitwig's own **Alt** behaviour applies instead. With any tool other than the pointer, the mod does nothing.
* The handles of the points may not show until you next move the mouse.
* There are no settings and no shortcuts. Nothing is saved in your project except the points you edit.
