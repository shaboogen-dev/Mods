# Arranger: Default Track Height

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: default-track-height
>
> **Prerequisites**: **Framework: Settings** 0.3.0-dev.7 or later, and **Framework: Actions and Menus** 0.6.0-dev.2 or later.

## What does this do?

**Arranger: Default Track Height** sets the height that new tracks and group tracks start at in the Arranger. It also adds an action that sets every track in the project to that height.

## How do you use it?

* Set the height in **Settings > Patchbay > Default Track Height > Height**, from 21 to 600. The default is 43, which is the height Bitwig uses. It applies to the next track you create, and existing tracks keep their height.
* To change the tracks you already have, run **Set All Tracks to Default Height** from the Commander, or give it a shortcut in **Settings > Shortcuts**. It changes every instrument, audio, hybrid, effect and group track in the project, whatever is selected. Tracks inside folded groups are included.

Which height a track starts at depends on how you create it:

| How the track is created | Height |
|---|---|
| A new instrument, audio, hybrid, effect or group track | The setting |
| Grouping the selected tracks | The setting |
| Dragging a device into empty space in the track list | The setting |
| Duplicating, or copying and pasting | The same as the original |
| A track preset, a template or an opened project | The saved height |

## Things to note

* **Set All Tracks to Default Height can't be undone.** Like resizing a track by dragging, it isn't part of Bitwig's Undo history.
* *Set All Tracks to Default Height* does not set a shortcut key by default. You will need to set this yourself.
* The master track always keeps its own height.
* Bitwig keeps separate track heights for each display profile. The setting and the action only change the profile you are using.
* With **Arranger: Compact Expanded Groups**, an expanded group stays at its compact height. The default height shows when you collapse it.
* It is the track's ordinary height, so you can still drag it, and it is saved with the project. The project opens in Bitwig without this mod with the same heights.
