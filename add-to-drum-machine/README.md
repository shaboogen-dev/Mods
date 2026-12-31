# Browser: Add to Drum Machine

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: add-to-drum-machine
>
> **Prerequisites**: **Framework: Actions and Menus** 0.7.0-dev.3 or later.

## What does this do?

**Browser: Add to Drum Machine** takes the samples, instruments and presets you have selected in the side browser and puts each one on its own empty pad of the selected track's Drum Machine, all in one go. If the track doesn't have a Drum Machine, it makes one.

## How do you use it?

1. Select an instrument track or a hybrid track.
2. Select one or more results in the side browser.
3. Right-click one of them and choose **Add to Drum Machine**.

**Add to Drum Machine** is also an action in the **Browser** category, so you can run it from the Commander or assign a shortcut to it in **Settings > Shortcuts**. It doesn't have a shortcut by default. It adds whatever is selected in the side browser, and does nothing if the side browser is closed.

## Things to note

* These can be added:
  * samples (each in its own Sampler) and multisamples
  * Bitwig's instruments and their presets
  * plug-in instruments and their presets.
* Anything else in the selection, such as an effect, is left out. So are the Drum Machine and its presets, so that Drum Machines don't end up inside each other. A plug-in preset is also left out if Bitwig's browser doesn't know that it belongs to an instrument.
* Pads are filled in order, starting at **C1**. If you select more than 92 results, they start at **C-2** instead. Pads that already hold something are skipped.
* If there aren't enough empty pads for the whole selection, nothing is added.
* If the track has several Drum Machines, the first one is used. Drum Machines inside layers or other pads don't count.
* If the track has no Drum Machine but does have another instrument, the new Drum Machine replaces that instrument, just as inserting one from the browser does.
* The menu entry doesn't show on other kinds of tracks or on a frozen track, and it isn't in the pop-up browser.
* However many results you add, it is one Undo step.
* If a result can't be loaded, the others are still added. The reason is in the log.
* There are no settings, and no message is shown.
