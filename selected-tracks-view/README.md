# Device: Selected Tracks View

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: selected-tracks-view
>
> **Prerequisites**: **Framework: Settings** 0.3.0-dev.8 or later, and **Framework: Actions and Menus** 0.7.0-dev.3 or later.

## What does this do?

Bitwig's device panel shows the devices of one track at a time.

**Device: Selected Tracks View** shows the devices of several tracks at once, in an expanded view like The Grid's. Each track you selected has a row of its own with its name, its colour and its full device chain.

## How do you use it?

1. Select two or more tracks.
2. Right-click one of them and choose **Show Devices of Selected Tracks**.

**Show Devices of Selected Tracks** is also an action in the **Panel Management** category, so you can run it from the Commander or assign a shortcut to it in **Settings > Shortcuts**. It doesn't have a shortcut by default.

To close the view, run the action again. It doesn't matter what is selected when you do.

In the view, you work with devices as you do in the device panel. You can edit parameters, add devices with **+**, open nested chains, and drag devices within a track or from one track to another.

### Docked or in its own window

* The view docks where Bitwig docks The Grid's expanded view: over the arranger in the Arrange view and over the mixer in the Mix view. The Edit view has no place for it, so it opens in its own window there.
* Click the undock button in its header to move it to its own window, and the dock button in that window to move it back. It keeps opening the way you left it until you close Bitwig. The next time Bitwig starts, it opens docked.

### Settings

Tick **Settings > Patchbay > Selected Tracks View > Hide the device panel while the view is open** to make room for the view. The device panel comes back when you close the view, unless it was already hidden when you opened it. This is off by default.

## Things to note

* The view shows the tracks that were selected when you opened it. Selecting other tracks doesn't change it. To show other tracks, close it and open it again.
* With fewer than two tracks selected, the right-click entry isn't shown and the action does nothing.
* The rows follow the order of the tracks in your project, whatever order you selected them in.
* Group tracks, effect tracks and the master can be shown too. Their rows show the track's own devices.
* If you delete a track, its row goes. Undoing the deletion doesn't bring the row back, so open the view again. If you delete every track in the view, it closes.
* The size and position of the window are remembered.
* Nothing is saved in your project.
