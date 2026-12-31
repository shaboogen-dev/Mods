# Piano Roll: Pencil Pitch Slides

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: pencil-modifiers
>
> **Prerequisites**: **Piano Roll: Overlaps to Pitch Slides** 0.3.0-dev.4 or later, and **Framework: Piano Roll** 0.1.0-dev.11 or later.

## What does this do?

**Piano Roll: Pencil Pitch Slides** lets you make a pitch slide while you draw. Draw a note with the pencil so that it overlaps another note, hold **Alt** as you let go, and a menu offers to turn the overlap into a slide.

## How do you use it?

1. With the pencil, draw a note that overlaps a note of a different pitch in the same clip.
2. Hold **Alt** (**Option** on Mac) as you release the mouse. A menu opens at the mouse.
3. Choose one of the edits:
   * **Convert Overlap to Pitch Slide** keeps both notes, with a slide from the earlier one to the later one.
   * **Merge Overlapping Notes with Pitch Slide** turns them into one note with a slide in it.

These are the edits of **Piano Roll: Overlaps to Pitch Slides**, and its README describes them in full.

To keep the note as you drew it, close the menu with **Escape** or by clicking somewhere else.

While you are drawing, the note shows stripes (the look Bitwig gives a note under the eraser) whenever letting go would open the menu.

## Things to note

* The note and the edit are one Undo step, so one Undo takes you back to before you drew the note.
* Only the moment you release the mouse counts. You can press **Alt** at any time before that, and if you let go of it before releasing, no menu opens.
* The note can start inside an earlier note, end inside a later one, or both. Notes that only touch don't overlap.
* Notes of the same pitch as the one you draw don't count, as Bitwig cuts those itself.
* What is selected makes no difference.
* The menu only lists edits that can be made with those notes. If neither can, no menu opens and the note goes in as drawn. This happens when:
  * the two notes start together, or one lies inside the other
  * three notes sound at once
  * the pitches are more than 96 semitones apart
  * the pitch expression has curves in a note the slide needs to change.
* On Linux, some window managers use Alt-drag to move windows. Start drawing first, then press **Alt**.
* There are no settings and no shortcuts.
