# Panel: Mix Map

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: mix-map
>
> **Prerequisites**: **Framework: Interface** 0.2.0-dev.1 or later, and **Framework: Settings** 1.0.0 or later.

## What does this do?

**Panel: Mix Map** adds a panel that shows every track as a dot on a stage. Left to right is pan, and top to bottom is volume, with the loudest at the top. Drag the dots to mix.

A list beside the stage names the tracks in Bitwig's order. Groups fold in it, and a track's Drum Machine pads and layer chains can have dots of their own.

It's at its best with **Panel: Streamlined Views**, where it becomes a view you can show alone or split with the others. It also works without it, in Bitwig's own modes.

## How do you use it?

### Opening it

**With Panel: Streamlined Views**, Mix Map has a button beside Tracks, Detail Editor and Mixer:

* Click it to show Mix Map alone. **Ctrl-click** (Cmd-click on Mac) adds it to the split or removes it.
* Right-click it for its scale and **Equalise View Sizes**.

**In Bitwig's own modes:**

* **In MIX**, it takes turns with the mixer. The bottom bar has a Mixer button and a Mix Map button, and a click on either shows it full size. The mixer is shown by default, and Bitwig's own *Toggle Mixer Panel* brings it back.
* **In ARRANGE and EDIT**, it's one more tab of the lower panel, beside Bitwig's Detail Editor, Devices and Mixer. Click its button to show it, and again to close the panel.
* Each mode remembers what it showed, saved with the project.

These actions are in the **Panel Management** category of **Settings > Shortcuts** and in the Commander. None has a key by default.

| Action | What it does |
|---|---|
| *Show Mix Map* | With Streamlined Views, shows Mix Map alone. Otherwise, the same as clicking its button |
| *Add or Remove Mix Map in the Split* | Only with Streamlined Views: the same as Ctrl-clicking its button |

### Reading the stage

* Each track is a dot in its own colour. A ring around it shows the track's level while audio plays.
* The top edge is +6 dB and the bottom edge is -inf, with lines at 0, -6, -12, -24 and -48 dB. The lines are the same distance apart, so there's more room near the top, as on a fader.
* The left and right edges are L100 and R100, with a line every 25%.
* Selected dots are ringed, with the track's name beside them. The name of the current track (the one the Device Panel shows) is brighter.

### Mixing

* **Drag a dot** to set pan and volume together, as one Undo step.
* **Hold Shift while dragging** to move along one axis only. The direction you move in first decides which.
* **Drag a selected dot** to move every selected dot by the same distance. They all stop when the first one reaches an edge.
* **Double-click a dot** to reset its pan and volume. **Ctrl-click** (Cmd-click on Mac) resets only the volume, and **Alt-click** only the pan. On a selected dot, these reset every selected dot.

### Selecting

Mix Map's selection is Bitwig's track selection, so a track selected in one is selected in the other.

* **Click** a dot, or a name in the list, to select that track alone. Clicking a dot that's already selected makes it the current track and keeps the others selected.
* **Shift-click** a dot or a name to add its track to the selection, or take it out.
* **Drag a rectangle** on empty space to select the dots in it. Hold **Shift** to add them to the selection. **Escape** while dragging puts the previous selection back.
* **Click empty space** to clear the selection.

### The list

* **Click a track's colour square** to hide its dot, and again to show it. A hidden track has an outlined square and a dimmed name.
* **Click a group's arrow** to fold or unfold it. Its tracks are indented under it, and leave the stage while it's folded.
* **Click the arrow of a track with a Drum Machine, Instrument Layer or FX Layer** to show its pads or layers, indented under it. Each has a smaller, ring-shaped dot that you drag, reset and hide as you do a track's.
* **Drag** up or down in the list to scroll it.

### Scale

**Settings > Patchbay > Panel Scale > Mix Map** sets the panel's size: 75%, 100% (the default), 125%, 150%, 175% or 200%. Right-clicking Mix Map's button offers the same choices.

## Things to note

* Effect tracks, the master and deactivated tracks aren't shown. Neither are inactive chains and empty pads.
* The arrows are Bitwig's own folds. Folding a group here folds it in the Arranger and the Mixer too, and showing a track's pads or layers here shows them in the Mixer.
* Clicking a pad's or layer's dot selects its track, and selects the chain in its device. Selecting several of them, with Shift-click or the rectangle, works in Mix Map only. Selecting a track elsewhere in Bitwig clears that.
* Dots aren't spread out when they overlap. A click takes the one on top: the current track, then selected tracks, then the track furthest down the list. Use the list to reach one that's covered.
* As a group of dots moves through the scale, the difference between them in dB can change. What stays the same is their spacing on screen.
* Hiding a dot changes nothing in the track. Hidden dots are saved with the project's view settings, one set for each display profile. They can't be clicked, and aren't moved or reset with a selection.
* In Bitwig's own modes, Mix Map can't be split or resized beside another view.
* Display profiles without a lower panel only have Mix Map where the mixer is the main content: MIX in Tablet, and the second window of Dual Monitor Arranger/Mixer and Triple Monitor. This is the same with Streamlined Views, which only changes the Single Large Monitor profile.
