# Device: Insert on All Selected Tracks

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: insert-on-selected-tracks
>
> **Prerequisites**: None

## What does this do?

In Bitwig, a device dropped from the browser goes on one track, even when several tracks are selected.

**Device: Insert on All Selected Tracks** puts it on every selected track at once, in the Mixer and in the Arranger. Each track gets what a drop on that track would give it, and the whole batch is one Undo step.

## How do you use it?

* Select the tracks: Ctrl-click or Shift-click Mixer strips or Arranger track headers.
* Drag a device, preset or plug-in from the browser onto one of the selected tracks: a Mixer strip, the strip's device section, an Arranger track header or the Device Panel. It goes on all the selected tracks.
* Double-clicking a browser result, or pressing Enter on it, does the same.
* Dropped on a strip or a track header, each other track gets the device where Bitwig would put it for a drop on that track: an instrument replaces the track's instrument, a note effect goes before the instrument, an audio effect goes at the end of the chain.
* Dropped at a spot in a chain (between two devices in a strip's device section or the Device Panel, say), it goes at the same position on every track: second in the chain on one track means second on all of them. A track with fewer devices gets it at the end.
* Hold the usual keys for a layer and the like; they apply on every track.
* One **Undo** removes the devices from every track, and brings back any instrument they replaced.
* Afterwards the tracks stay selected, so the next device goes on all of them too.

## Things to note

* Dropping on a track that isn't selected, or with only one track selected, works as usual: one track.
* Dropping between tracks makes one new track, as usual.
* The position is counted in devices from the start of each track's chain, so on tracks whose chains differ the device can land next to different devices. An instrument dropped at a spot does on each track what Bitwig does for a drop at that spot, which can differ from a drop on the track header.
* Double-clicking a browser result has no position: each track gets it where Bitwig would put it.
* Group, effect and master tracks in the selection get the device too. A frozen track is skipped.
* An instrument dropped on tracks that already have one replaces each of them. Undo brings them all back.
* Samples, multi-samples, modulators and clips go on one track as usual. So does dragging a device that's already in a track, and the "+" pop-up browser.
* Each track loads its own copy, so ten tracks of a heavy plug-in take ten times as long to load and use ten times the CPU.
* Bitwig opens a plug-in's window for every track it inserts on. To keep them closed, tick **Device: Plug-in Window Helper** as well.
* With **Browser (side): Enter Inserts Selected Result** ticked, Enter in the side browser inserts on one track; double-click inserts on all selected tracks.
* Nothing is saved in your project. Turning the mod off brings back Bitwig's one-track insert.
