# Nitro: Oscilloscope

> **Built against**: Bitwig 6.1.7
>
> **Works on**: Bitwig 6.0, 6.0.11, 6.1, 6.1.1, 6.1.2, 6.1.3, 6.1.4, 6.1.7 and 6.1.10
>
> **Package ID**: oscilloscope
>
> **Files**: `Beat Oscilloscope.bwdevice` (an audio effect) and `Oscilloscope+.bwmodule` (a Grid module)
>
> **Prerequisites**: **Framework: Nitro Devices** 1.5.0-dev.6 or later, and **Nitro: Displays** 0.2.0-dev.9 or later.

## What does this do?

**Nitro: Oscilloscope** is two Nitro files, a device and a Grid module. They aren't mods: Framework: Nitro Devices loads them from a folder of your own.

**Beat Oscilloscope** is an oscilloscope for any device chain whose sweep restarts on the song's grid, every note value or every few bars, while the transport plays. When the transport stops, it keeps the last thing it showed. It opens in a window of its own, as big as you like.

**Oscilloscope+** is a Grid module: Bitwig's Oscilloscope module, plus a window set in beats of the project's tempo or as a frequency in Hz, the same at any size, a trigger that restarts the sweep at once, at its own sample, and Keep Previous Trace. It has Bitwig's Oscilloscope module's ports, voice and stereo choices, Y scales and Pitch mode, and a Trigger In.

## How do you use it?

**To install them**, put the two files in a folder of your own. In Patchbay, tick Framework: Nitro Devices and Nitro: Displays, go to **Settings > Device folders**, add the folder under **Additional folders to check**, and press **Load**. You can also add them with **Devices > Install from File…**, without a folder of your own. Keep the files there for as long as a project uses them.

### Beat Oscilloscope

Insert it from the device browser (Analysis, beside Bitwig's Oscilloscope) anywhere in a chain. The audio passes through unchanged; the scope shows its mid (left and right together), in orange on black, as Bitwig's Oscilloscope, until you choose another Colour.

Under the scope, the device has a bar with **Window** and **Colour**. Both are in the **Inspector** too, with the rest:
- **Window:** how long each sweep is: a note value (**1/16**, **1/8**, **1/4** or **1/2**) or whole bars (**1 Bar**, the default, **2 Bars** or **4 Bars**), in the project's tempo and time signature.
- **Colour:** the trace's colour, one of Bitwig's own display colours (**Orange** by default). It is saved with the device and used everywhere this instance is drawn: on the device, in its big view, and in other Beat Oscilloscopes' big views that show it.
- **On Reset:** **Clear** (the default) blanks the scope at each reset, and the new sweep draws from the left. **Update** leaves the previous sweep on screen: the new one draws over it from the left, and what is right of the cursor stays until the new sweep reaches it.
- **Multi Device View:** how the big view shows other Beat Oscilloscopes: **Lanes** (the default), each in a lane of its own, or **Overlay**, all over the whole display.

**The transport drives it.** When the transport starts, the scope clears first. Then each sweep draws from the left and fills the width, starting again on the song's grid, wherever you started playing:
- **A note value** counts from each bar line: at 1/4 in 4/4, on every beat. In a bar that doesn't divide evenly, the bar's last sweep is shorter: at 1/2 in 3/4, the sweeps start on beats 1 and 3 of each bar, and the one from beat 3 lasts a quarter note.
- **Bars** start again on every bar line (1 Bar), or every second or fourth bar, counted from the start of the song.
- A loop jumping back starts the sweep again too.

Inserted while the transport plays, the scope stays clear until the next grid line, and starts there.

**When the transport stops,** nothing changes: the scope keeps the last thing it showed until the transport plays again, which clears it. Starting the transport clears the scope with On Reset at Update too.

The mouse wheel does nothing to the scope: in the device chain it scrolls the chain, as over any device.

Click the **window button** in the device's header to open the big view: the scope alone, as big as you like. Bitwig keeps its size and place with the project.

**Other instances in the big view.** The big view's title bar has a button beside the device's name; it opens a menu (the scope's right-click has the same one) listing the project's other Beat Oscilloscopes by track name (**Multi Device View**, in the Inspector, chooses Lanes or Overlay). Tick up to eight: each is drawn on this device's grid, over this device's Window and clearing on its grid lines with its On Reset, whatever its own settings, in its own Colour, labelled with its track's name (the name in its Colour, with a square in its track's colour). One ticked while the transport plays lines up within about a sixteenth note, from timing marks the transport gives every instance, however each track is timed; the audio itself is drawn where it was played, on the grid or off it. The choice is saved with the project and can be undone.

### Oscilloscope+

Insert it from the Grid's module list (category Display).

**The window.** **Zoom Mode** (in the Inspector) chooses how the window is measured, and **Zoom Amount** sets it:
- **Beats** (the default): the window is in beats of the project's tempo. **4** is one bar of 4/4, so a bar fills the scope at any tempo.
- **Time**: the window is one period of a frequency in Hz, as on Bitwig's Oscilloscope. At 0.533 Hz (the default) the window is 1.875 s, a bar at 128 BPM; at 50 Hz it is 20 ms.

Each mode keeps its own amount, and the mouse wheel over the scope changes it.

**What restarts the sweep:** a signal on **Trigger In**, at its own sample. For a bar-synced scope, feed it once a bar: for example from the **Transport** modules, or a phase wrap (**Phase In** into a comparison). Without a trigger connected, the scope runs freely.

**Keep Previous Trace** (in the Inspector): **Off** (the default), the previous sweep disappears when the new one starts; **On**, it stays, faded, behind the new sweep until the next trigger. It needs **Mode: Time** and something connected to Trigger In.

**Stereo Mode** is the button on the module's panel. It's off by default.

**The rest of the Inspector:**
- **Mode:** **Time** (the default) or **Pitch**, below.
- **Show Voices:** **Last voice** (the default) shows only the newest voice. **All voices** shows every voice.
- **Y-Axis Scale:** **Linear** or **Log**. Linear has a **Range** and a **Bipolar** button (on by default). Log has a **Range (dB)**, from -60 to 0 dB by default.

**Following the pitch.** **Mode: Pitch** is Bitwig's: the scope follows the pitch of the notes played and ignores the trigger and the window.

**Colours.** Like Bitwig's Oscilloscope module, it takes its signals' cable colours.

The module also has an Embed panel, so a device built with Designer: Grid can show the scope in one of its main slots.

## Things to note

- **Without Nitro: Displays** the scope stays empty: Beat Oscilloscope shows its black display with no trace, and Oscilloscope+ an empty display (its Mode: Pitch still works, as Bitwig's own). Without Framework: Nitro Devices, Bitwig doesn't list the files.
- **Keep the files.** A project or preset that uses Beat Oscilloscope or Oscilloscope+ crashes Bitwig when it is opened without its file, or without Patchbay and Framework: Nitro Devices.
- **Time signature changes.** Beat Oscilloscope finds the bars from the song position and the time signature playing now, so the grid is exact while a song keeps one time signature. After a change partway through the song, its bar lines drift from the song's.
- **Inserted while the transport plays,** Beat Oscilloscope shows its first sweep from the next grid line; until then the scope is empty. The same goes for a scope that comes into view while the transport plays with nothing shown yet: at 4 Bars that can take a few seconds.
- **The sweep grows steadily.** It is drawn a few hundredths of a second behind the signal, so that it moves the same distance at every repaint of the screen.
- **Detail stops at one sample per pixel.** The scope shows every sample. Zoomed in further than one sample per pixel, each sample covers several pixels, and you see the samples themselves rather than more detail.
- **Triggers come to the sample.** If Bitwig's interface stalls for long enough (about a tenth of a second at 48 kHz), the scope can miss part of the signal. It then shows a gap, and a restart that fell in the gap starts the sweep just after it.
- **The window can be up to 8 seconds.** A longer one (4 Bars of 4/4 below 120 BPM) shows its first 8 seconds.
- **The scope draws while it is visible.** It starts reading the signal when it appears on screen, so after you open a panel or scroll the scope into view, it begins empty. A device's view in the chain and its big view share one history.
- **Other instances are drawn on this device's grid.** Their samples are lined up with this device's by the grid lines both share, so each lane shows what that device saw between this device's grid lines. A scope placed after a plug-in with latency sees its audio later, so its trace sits further right.
- **The big view's window closes** when the device is deleted or the project closes, and opening a project doesn't reopen it.
- **Beat Oscilloscope never sleeps,** so the scope keeps time while the audio is silent.
- **The scope reads Bitwig's oscilloscope** the way bo's Master mod ([bo3k/bo-bitwig](https://github.com/bo3k/bo-bitwig)) does, which is where we learned it.
