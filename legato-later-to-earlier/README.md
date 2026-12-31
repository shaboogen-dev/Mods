# Piano Roll: Make Legato (Later → Earlier)

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: legato-later-to-earlier
>
> **Prerequisites**: **Framework: Actions and Menus** 0.8.0-dev.1 or later, **Framework: Piano Roll** 0.1.0-dev.11 or later, and **Framework: Notifications** 0.3.0-dev.1 or later.

## What does this do?

Bitwig's own Make Legato joins notes by moving the end of each note to the start of the next one.

**Piano Roll: Make Legato (Later → Earlier)** goes the other way. Each selected note after the first is made to start where the note before it ends, whether there is a gap between them or they overlap. The end of each note stays where it is.

## How do you use it?

1. Select two or more notes in a note editor, in an Arranger clip or a Launcher clip.
2. Right-click one of them, or open the drop-down menu in the note toolbar, and choose **Make Legato (Later → Earlier)**.

**Make Legato (Later → Earlier)** is also an action, so you can run it from the Commander or assign a shortcut to it in **Settings > Shortcuts**, where it is listed under General. It doesn't have a shortcut by default.

## Things to note

* Each use is one Undo step.
* Two notes that already meet are left as they are.
* Pitch expression stays at the same times. It doesn't move with the start of the note.
* Notes that aren't selected are left alone. If a note of the same pitch sits in the gap, it stays there and the moved note overlaps it.
* It works on a single line of notes, not on chords. Nothing is changed, and a notification tells you why, if:
  * fewer than two notes are selected, or more than 1,024
  * something other than notes is selected
  * the notes are in different clips
  * two of the notes start together, one lies inside another, or three overlap at once
  * all of the notes already meet.
* From a shortcut, the Commander or the toolbar's drop-down menu, the notes must be selected in only one note editor. If several open editors have notes selected, right-click the notes instead.
