# Piano Roll: Overlaps to Pitch Slides

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: mpe-overlap-to-pitch-slide
>
> **Prerequisites**: **Framework: Actions and Menus** 0.8.0-dev.1 or later, **Framework: Piano Roll** 0.1.0-dev.11 or later, and **Framework: Notifications** 0.3.0-dev.1 or later.

## What does this do?

**Piano Roll: Overlaps to Pitch Slides** turns overlapping notes into pitch slides, for example notes that were played legato. You can keep both notes or merge them into one.

## How do you use it?

1. Select the overlapping notes in a note editor, in an Arranger clip or a Launcher clip.
2. Right-click one of them, or open the drop-down menu in the note toolbar, and open **Overlapping Notes**.
3. Choose one of the two edits:
   * **Convert Overlap to Pitch Slide** keeps both notes. The earlier note slides to the later note's pitch across the overlap, and the later note is trimmed to start where the earlier one ends.
   * **Merge Overlapping Notes with Pitch Slide** leaves one note. The first note is lengthened to the end of the last one, with a slide across each overlap to the next note's pitch, which it holds until the next slide. The other notes are removed.

Both are also actions, so you can run them from the Commander or assign shortcuts to them in **Settings > Shortcuts**, where they are listed under General. Neither has a shortcut by default.

## Things to note

* Each use is one Undo step.
* You can select more than one overlap at a time, including a chain of notes where each one overlaps the next. Selected notes that don't overlap another are left as they are.
* Pitch expression that is already there:
  * **Convert** keeps the earlier note's points up to the overlap, and the later note's points after it, at the same times. The slide replaces the rest.
  * **Merge** keeps the first note's points up to the first overlap. The expressions of the removed notes are lost.
* Nothing is changed, and a notification tells you why, if:
  * fewer than two notes are selected, or more than 1,024
  * something other than notes is selected
  * the notes are in different clips
  * none of the notes overlap
  * two of the notes start together, one lies inside another, or three overlap at once
  * overlapping notes have the same pitch, or the slide would cover more than 96 semitones
  * the pitch expression has curves in a note that gets a slide or is trimmed. Only straight lines between points are supported. With **Merge**, this only matters for the first note.
* From a shortcut, the Commander or the toolbar's drop-down menu, the notes must be selected in only one note editor. If several open editors have notes selected, right-click the notes instead.
* **Piano Roll: Pencil Pitch Slides** offers the same two edits as you draw a note with the pencil.

## For other mods

A mod that requires this one can use both edits from `patchbay.mods.mpe_overlap_to_pitch_slide`:

* `PitchSlide.LABEL` and `Merge.LABEL` are their names.
* `PitchSlide.plan(notes, edit)` and `Merge.plan(notes, edit)` add the edit of `notes` to a `bml.pianoroll.Edit` of yours and return a line for your log. `notes` must be sorted by start. You apply the `Edit` yourself.
* Both throw `Refused` when the notes can't be edited, with nothing changed.
