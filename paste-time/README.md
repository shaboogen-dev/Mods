# Arranger: Paste Time Fix

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: paste-time
>
> **Prerequisites**: **Framework: Actions and Menus** 0.9.0-dev.4 or later.

## What does this do?

Bitwig's **Paste Time** pastes over whatever is already at the paste position. **Arranger: Paste Time Fix** makes it insert empty time first, as long as the time you copied, and then paste into it. Everything after that point moves later and nothing is pasted over.

It also adds Bitwig's **Paste Time** and **Cut Time** to the Arranger's time-selection menus.

## How do you use it?

1. Copy or cut time in the Arranger as you usually would.
2. Choose where it should go.
3. Run **Paste Time**.

**Paste Time** and **Cut Time** are in the right-click menu of a time selection and in the dropdown of the time-selection toolbar, on both clip lanes and automation lanes. They are Bitwig's own actions, so any shortcuts you have for them work too.

## Things to note

* On clip lanes, the time goes back onto the tracks it was copied from, whichever track is selected. Only those tracks make room. If you copied the whole project, the whole project makes room. To put the clips on another track, move them afterwards.
* On automation lanes, only the selected lane makes room. Bitwig's own Paste Time does nothing there.
* If you paste onto a time selection, the paste starts where the selection starts. The length of the selection makes no difference.
* If a track you copied from is no longer in the project, or you copied from another project, Paste Time does nothing.
* If the clipboard holds something other than time copied in the Arranger, Bitwig's own Paste Time runs on clip lanes.
* Inserting and pasting are one Undo step, **Paste Time**.
* **Cut Time** works exactly as it does in Bitwig.
* The result is ordinary time and clips, so the project opens in Bitwig without this mod.
