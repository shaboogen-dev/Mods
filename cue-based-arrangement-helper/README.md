# Arranger: Cue-Based Arrangement Helper

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: cue-based-arrangement-helper
>
> **Prerequisites**: None

## What does this do?

**Arranger: Cue-Based Arrangement Helper** lets you rearrange a song by moving whole sections of it. Your cue markers define the sections: each one runs from its cue marker to the next, and the last one runs to the end of the arrangement.

Moving a section moves its cue marker and everything on the tracks in that time. The other sections make room at the new position and close up at the old one. The whole move is one Undo step, **Move Song Section**.

## How do you use it?

**In the Project Panel**

1. Find the section's cue marker in the list of cue markers.
2. Drag its row up or down. A line shows where the section will go.
3. Release to move the section there.

**In the overview above the Arranger**

1. Hold **Alt** and drag a section left or right. A line jumps to the nearest place the section can go: a cue marker, or the end of the arrangement.
2. Release to move the section there.

## Things to note

* You need at least two cue markers.
* The last section can move earlier but not later.
* Dropping a section where it already is changes nothing.
* A drag shorter than 8 pixels counts as a click. A click on a row and an Alt-click on a section do what they normally do in Bitwig.
* Cue marker rows can't be dragged out of the Project Panel with Bitwig's own drag and drop while this mod is on.
* The result is an ordinary edit, so the project opens in Bitwig without this mod.
