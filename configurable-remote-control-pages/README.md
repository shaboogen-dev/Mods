# Device: More Remote Control Pages

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: configurable-remote-control-pages
>
> **Prerequisites**: **Framework: Inspector** 0.3.0-dev.1 or later.

## What does this do?

Bitwig shows one page of a device's Remote Controls at a time.

**Device: More Remote Control Pages** can show two or three pages side by side. You choose how many for each device.

## How do you use it?

1. Select a device.
2. In the Device Inspector, find **Remote Pages Visible** at the end of the **Device** block.
3. Set it to **1**, **2** or **3**. The default is 1, which is Bitwig's own view.

The Remote Controls panel changes straight away. It works with Bitwig's devices and with plug-ins.

## Things to note

* Pages are shown in sets, in the order of Bitwig's Pages menu. With two pages visible, you see pages 1 and 2, then 3 and 4, and so on. Choosing a page in the menu shows the set it is in.
* The **Previous** and **Next** buttons move by a whole set. This is also the case with **Device: Always Show Remote Control Page Buttons**.
* If the last set isn't full, the rest of it is left empty, so that the pages don't change size.
* With **Device: Randomise Remote Controls**, every page you can see is randomised, not just the first.
* The number of pages is saved in your project. The project still opens in Bitwig without the mod, where each device shows one page.
* Changing the number of pages can't be undone with Undo. Set it back in the Inspector instead.

## For other mods

`patchbay.mods.configurable_remote_control_pages.ConfigurableRemoteControlPages.getVisiblePageCount(Object device)` returns how many pages a device shows, from 1 to 3.

The value is stored as a property of the device with ID 16001, which no other mod should use for its own.
