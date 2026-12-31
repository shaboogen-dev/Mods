# Device: All Lanes View

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: all-lanes-view
>
> **Prerequisites**: None

## What does this do?

Devices such as FX Layer, Multiband FX-3 and Drum Machine hold several device chains, but the device panel only shows you one of them at a time.

**Device: All Lanes View** shows them all at once, in an expanded view like The Grid's. Each lane has a row of its own with its name and its full device chain.

## How do you use it?

Open the view in one of two ways:

* Click the expanded view button in the device's header. It is the same button that The Grid has, and it is lit while the view is open.
* Select the device and use Bitwig's own shortcut, **Toggle Expanded Device View of Selected Device**, which you can find in **Settings > Shortcuts**.

Do the same again to close it.

In the view, you work with devices as you do in the device panel. You can edit parameters, add devices with **+**, drag devices and open nested chains. Lanes you add, remove, rename or reorder in the device change in the view straight away.

### Docked or in its own window

* Opened from the device panel, the view docks where Bitwig docks The Grid's expanded view.
* Click the undock button in its header to move it to its own window, and the dock button in that window to move it back. Your choice is remembered, and applies to every device.
* Hold **Shift** as you open the view to get the opposite of the remembered choice.

### Which devices does it work with?

| Device | Rows |
|---|---|
| FX Layer, FX Selector, Instrument Layer, Instrument Selector, Note FX Layer, Note FX Selector | One for each layer |
| Drum Machine | One for each pad that has a device chain |
| Multiband FX-2 | Low, High |
| Multiband FX-3 | Low, Mid, High |
| Mid-Side Split | Mid, Side |
| Stereo Split | Left, Right |
| XY FX | A, B, C, D, Post FX |
| XY Instrument | Pre, A, B, C, D, Post |
| Freq Split | Pre FX, 1, 2, 3, 4, Post FX |
| Loud Split | Pre, Low, Mid, High, Post |
| Transient Split | Pre, Transient, Harmonic, Post |
| Harmonic Split | Pre, Harmonics A, Harmonics B, Nons, Post |
| Polarity Multiband FX-4 | Low, Low Mid, High Mid, High |

Polarity Multiband FX-4 isn't one of Bitwig's devices. You need to have it already, and **Framework: Nitro Devices** to load it.

## Things to note

* Every other device works as it does in Bitwig. This includes devices that only have an FX slot, such as Reverb.
* **Solo** and **Mute** aren't in the rows. Use them in the device itself.
* The FX chain of Instrument Layer and Instrument Selector isn't shown. It stays in the device panel.
* The view stays open when you select another track. It closes if you delete the device.
* If you use the shortcut while you are somewhere other than the device panel, the view opens in its own window.
* The size and position of the window are remembered.
* There are no settings, and nothing is saved in your project.
