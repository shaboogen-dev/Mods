# Interface: Smooth Scrolling

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: look-and-feel
>
> **Prerequisites**: None

## What does this do?

In Bitwig, each notch of the scroll wheel makes the view jump.

**Interface: Smooth Scrolling** makes it glide instead, at your display's rate. A notch still covers the same distance as it does in Bitwig.

On macOS and Linux, it also makes small trackpad movements add up instead of being lost.

## How do you use it?

Just enable it and scroll. It works in the views that scroll with the wheel, such as the Arranger, the clip and detail editors, the browser, the Mixer, the device chain and Settings.

There are no settings. To turn it off, untick the mod in Patchbay and restart Bitwig.

## Things to note

* **This may lead to slower performance, and it's up to you to turn it on or off.** Bitwig redraws the view on every frame of a glide instead of once per notch. When you aren't scrolling, it costs nothing.
* Anything else that moves the view stops the glide at once, such as following the playhead, zooming, the keyboard or a drag.
* Very small movements, such as slow scrolling on a trackpad, move the view directly so that it doesn't trail behind your fingers.
* These work as they do in Bitwig:
  * The wheel over a scrollbar
  * Zooming with a modifier key and the wheel
  * Controls that the wheel changes, such as the EQ display, drum pads and the device grid
  * Scrolling that happens as you drag something to an edge
* It can't be used together with another mod that replaces Bitwig's wheel scrolling. Patchbay stops and names both.
