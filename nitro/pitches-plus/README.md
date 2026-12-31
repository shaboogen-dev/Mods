# Grid: Pitches+

> **Built against**: Bitwig 6.1.7
>
> **Works on**: Bitwig 6.0, 6.0.11, 6.1, 6.1.1, 6.1.2, 6.1.3, 6.1.4, 6.1.7 and 6.1.10
>
> **Package ID**: pitches-plus
>
> **Files**: `Pitches+.bwmodule` (a Grid module)
>
> **Prerequisites**: **Framework: Nitro Devices** 1.5.0-dev.2 or later, and **Nitro: Displays** 0.1.0-dev.1 or later.

## What does this do?

Adds a **Pitches+** module to the Grid: Bitwig's Pitches with a piano roll instead of a pitch row. A step can hold a note, continue the note before it, or be a rest, so a note can last any number of steps.

It is a Nitro file, not a mod, loaded by Framework: Nitro Devices from a folder of your own. Its piano roll is a display from Nitro: Displays, which the file places in its panels.

## How do you use it?

**To install it**, put `Pitches+.bwmodule` in a folder of your own. In Patchbay, tick Framework: Nitro Devices and Nitro: Displays, go to **Settings > Device folders**, add the folder under **Additional folders to check**, and press **Load**. You can also add it with **Devices > Install from File…**, without a folder of your own. Keep the file there for as long as a project uses it.

Insert **Pitches+** from the Grid's module list (category Data). Its panel looks like Pitches: Phase In and Device Phase on the left, the roll in the middle, the display offset and Pitch and Gate on the right.

In the roll:
- **Click an empty cell** to add a note there.
- **Drag a note's right end** to stretch or shorten it over any number of steps. Notes it grows over are removed, or shortened to start after it.
- **Drag a note** to move it in time and pitch.
- **Click a note** to delete it.

Each gesture is one undo step. Right-click the roll for Bitwig's **Copy Steps**, **Paste Steps** and **Clear Steps**. Steps pasted from Pitches become one note per step.

**Step count** (2 to 64, 16 by default) and **Octaves** (±1 to ±4, ±1 by default) are in the Inspector, and the display offset is at the top right, as in Pitches. The pop-out editor shows the roll larger, laid out as Pitches' own: the octaves at the left, all three fields below it and Pitches' **↑** and **↓** buttons on the right, which move every step a semitone up or down. Notes keep their lengths and rests stay rests.

The module plays a note's pitch for its whole length and holds its gate open. Two notes next to each other are two notes: the gate drops for one sample between them. A rest closes the gate and keeps the pitch, so a release tail doesn't slide. When the pattern wraps, the first note plays again. Played backwards, a note starts at its last step.

Like Pitches, the roll shows the step of every voice. To play the pattern at several rates at once, stack voices and give each its own phase, for example with a Voice Stack and phase modules.

**Mute when stopped** (in the Inspector) closes the gate while the transport is stopped. It's off by default.

Pitches+ also has an Embed panel, so a device built with Designer: Grid can show the roll in one of its main slots.

## Things to note

- **The roll needs Nitro: Displays.** Without it the roll's area is empty; the module still plays. Without Framework: Nitro Devices, Bitwig doesn't list the module.
- **Keep the module file.** A project or preset that uses Pitches+ crashes Bitwig when it is opened without the module file, or without Patchbay and Framework: Nitro Devices.
- One note per step: chords come from several voices.
- The roll uses the default theme's colours.
