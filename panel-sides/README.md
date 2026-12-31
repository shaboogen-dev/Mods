# Panel: Streamlined Views

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: panel-sides
>
> **Prerequisites**: **Framework: Interface** 0.3.0-dev.9 or later, **Framework: Settings** 1.0.0 or later, and **Framework: Actions and Menus** 0.9.0-dev.4 or later.

## What does this do?

Bitwig splits its window into three modes, ARRANGE, MIX and EDIT, each with its own set of panels.

**Panel: Streamlined Views** replaces them with one stack of views, from top to bottom: **Tracks** (the Arranger), **Detail Editor** and **Mixer**. Show one on its own, or any of them together. The Device Panel sits below them, with a button that always shows or hides it in one click.

It also has two options that work with or without the stack: the Device Panel can go across the full width of the window, and the Browser, Project, Studio I/O and Mappings panels can each have a column of their own instead of sharing one as tabs.

## How do you use it?

### The views

The view stack is for the **Single Large Monitor** display profile. Its buttons take the place of ARRANGE, MIX and EDIT in the bottom bar.

* **Click** a view's button to show that view alone.
* **Ctrl-click** (Cmd-click on Mac) to add the view to the split, or remove it. The last view shown can't be removed.
* **Right-click** for **Equalise View Sizes**, which gives every shown view the same height, and for the view's scale.
* **Click the Device Panel button**, beside the views' buttons, to show or hide the Device Panel. Right-click it for its scale.

Other mods can add views to the stack. **Panel: Mix Map** is one: it goes below the Mixer.

### Options

These are in **Settings > Patchbay > Streamlined Views**:

* **Full width device panel** (off by default): puts the Device Panel under the whole window, below the Inspector and the Browser panel as well as the views. It applies at once. With **View mode type** at **Original** it applies when Bitwig restarts, and the option says so.
* **Browser panel type (needs restart)**: **Original** (the default) keeps Bitwig's tabs. **Stacked** gives the Browser, Project, Studio I/O and Mappings panels a full-height column each, with its own width. The Browser is at the window's edge. Click a panel's button to show it alone, and again to hide it. Ctrl-click (Cmd-click on Mac) adds it to the others or removes it.
* **View mode type (needs restart)**: **Streamlined** (the default) is the view stack. **Original** keeps Bitwig's ARRANGE, MIX and EDIT, and the other two options still work.

### Shortcuts

These actions are in the **Panel Management** category of **Settings > Shortcuts** and in the Commander. None has a key by default.

| Action | What it does |
|---|---|
| *Show Tracks*, *Show Detail Editor*, *Show Mixer* | Shows that view alone |
| *Add or Remove Tracks in the Split*, and the same for Detail Editor and Mixer | Adds the view to the split, or removes it |
| *Equalise View Sizes* | Gives every shown view the same height |
| *Show or Hide Device Panel* | The same as clicking the Device Panel button |
| *Show Browser Panel*, *Show Project Panel*, *Show Studio Monitoring Panel*, *Show Mappings Panel* | Only with **Browser panel type** at **Stacked**: shows that panel alone |
| *Add or Remove Browser Panel in the Split*, and the same for the other three | Only with **Stacked**: shows or hides that panel beside the others |

Each view another mod adds has its own *Show* and *Add or Remove* actions.

Some of Bitwig's own actions work differently with the view stack:

| Bitwig's action | What it does |
|---|---|
| *Switch to Mode 1*, *2* and *3* | Shows Tracks, Mixer or Detail Editor alone |
| *Select Next Mode*, *Select Previous Mode* | Goes through Tracks, Mixer and Detail Editor |
| *Toggle maximized editing mode* | Shows the Detail Editor alone. Use it again to go back to the views you had before |

## Things to note

* Display profiles other than Single Large Monitor keep Bitwig's modes. Views from other mods are tabs of the lower panel there.
* Use *Show or Hide Device Panel* instead of Bitwig's *Toggle Device Panel* and *Focus/toggle Device Panel*. Bitwig's versions may only focus the panel on the first press, or act on the Mixer's own device section.
* Bitwig's *Toggle Arranger Timeline Panel*, *Toggle Clip Editor Panel* and *Toggle Mixer Panel* can hide the last view and leave the area empty. The actions above can't.
* Bitwig's modes still exist behind the views, so controller scripts and projects that ask for a mode get the view that matches it. The Device Panel stays as it was.
* Each view's size, and whether it's shown, are saved with the project, as Bitwig's own panels are.
* Stacked browser panels apply to the first window of a display profile. Single Small Monitor and Tablet keep the tabs, as the Inspector shares them there.
* With **View mode type** at **Original**, *Show Tracks*, *Show Detail Editor* and *Show Mixer* are still listed, but there is no stack for them to act on.
* To put the Inspector or the Browser panel on the other side, or to change a panel's scale, use **Framework: Interface**'s options in **Settings > Appearance**.
* This works with **Detail Editor: Open Maximised**, which opens clips with the Detail Editor shown alone.
* A project saved with this mod opens in Bitwig without mods, in Bitwig's own layout.
