# Device: Plug-in Window Helper

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: device-window-helper
>
> **Prerequisites**: **Framework: Settings** 1.0.0 or later.

## What does this do?

When you insert a plug-in, Bitwig opens its window straight away. If you want to see the windows of several plug-ins, you have to open them one at a time.

**Device: Plug-in Window Helper** changes both:

* Plug-in windows stay closed when you insert an instrument or an effect, until you open them yourself.
* When several devices are selected, opening or closing the window of one does the same for the others.

## How do you use it?

* **Windows on insert:** this works as soon as the mod is installed. To have Bitwig open plug-in windows on insert again, tick **Settings > Patchbay > Plug-in Window Helper > Open VST / CLAP plug-in windows on load**. It is unticked by default, and a change applies straight away.
* **Several windows at once:** select two or more devices on a track, then open or close the window of one of them as you usually would. This also works for Bitwig devices that have a window of their own.

## Things to note

* To open the window of just one device, select only that device.
* The devices must be selected on the same track.
* Each window switches from the state it is in. If one of the selected devices already has its window open when you open the others, that one closes.
* There is no setting for opening and closing windows together. It is always on.
* The mod adds no shortcuts, and nothing is saved in your project.
