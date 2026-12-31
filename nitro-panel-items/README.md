# Nitro: Displays

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: nitro-panel-items
>
> **Prerequisites**: **Framework: Nitro Devices** 1.9.0-dev.25 or later.

## What does this do?

Adds three displays that Nitro devices, modulators and Grid modules can place in their panels without any code:

- **`piano-roll`**: a piano roll over a data array of the file, edited with the mouse. Pitches+ uses it.
- **`scope`**: an oscilloscope over a window set in beats or Hz (or milliseconds), whose trigger restarts the sweep at its own sample. Beat Oscilloscope and Oscilloscope+ use it.
- **`waveform`**: an oscillator's waveform worked out from its settings, so it shows with nothing playing, as Polysynth's does. Designer: Grid adds it to the modules you make.

And one custom view for shells:

- **`eq-3-band`** (**EQ: 3 bands**): the response of a 3-band EQ or multiband splitter, drawn from the plug-in's own parameters, with its two crossovers draggable.

It registers the kinds with Framework: Nitro Devices, which builds them where a file or a panel places them.

## How do you use it?

**To use devices and modules that have these displays**, such as Pitches+, Beat Oscilloscope and Oscilloscope+: tick Nitro: Displays in Patchbay. It has no settings. The devices and modules are files: put them in a folder of your own, and in Patchbay go to **Settings > Device folders**, add the folder under **Additional folders to check**, and press **Load**. The **Device Folders…** button on the Devices page opens the same settings.

**To show an EQ on a shell**: open the plug-in with **Edit Shell**, choose **+ Add** › **Custom view** › **EQ: 3 bands** in Designer: Shell, and assign its roles ([EQ: 3 bands](#eq-3-bands-eq-3-band)).

**To show a waveform on a module you fuse in Designer: Grid**: choose **+ Add** › **Grid** › **Displays** › **Waveform**.

**To place a display in a Nitro file you write**: place an empty group in a panel and set its help ID to `nitro.item:<kind>` followed by the item's settings, as described in Framework: Nitro Devices' README under "Placing an item". The settings of each item follow.

### Piano roll: `piano-roll`

A piano roll over a float array of the file: steps across, semitones up, notes as bars over the steps they last.

- **Click an empty cell** to add a one-step note.
- **Drag its right end** to stretch or shorten it. Notes it grows over are removed, or shortened to start after it.
- **Drag a note** to move it in time and pitch.
- **Click a note** to delete it.

Each gesture is one undo step. Edits go through Bitwig's own array calls, so saving, undo and the audio engine follow as for Bitwig's step rows. Right-click for Bitwig's **Copy Steps**, **Paste Steps** and **Clear Steps**; steps pasted from Pitches become one note per step. A line shows the step of every voice, as Pitches does.

| Setting | Default | What it is |
|---|---|---|
| `array` | `ROLL` | The data array (`data_array_component`, class 1870) holding the notes, 2 × N floats for N steps. Index `s` is the pitch of step `s`, in octaves / 10 (Pitches' unit: one semitone is 0.1 / 12). Index `N + s` is its state: `1` a note starts, `0.5` held from the step before, `0` a rest. A held step after a rest, or on the first step, starts a note. A note plays the pitch of its first step. Required: without it, the item isn't built. |
| `steps` | `STEPS` | An integer parameter with the number of steps shown (up to N). Without it, all N steps. |
| `offset` | `SCROLL_Y` | An integer parameter: the display offset in octaves. Without it, 0. |
| `range` | `ZOOM_Y` | An integer parameter: the octaves shown either side. Without it, 1. |
| `playhead` | `PLAYHEAD` | A polyphonic observer (class 1815, its ID in field 10303) of the step each voice plays. Without it, the owner's first polyphonic observer; with none, no playhead. |

Example, as Pitches+ uses it:

```
nitro.item:piano-roll array=ROLL steps=STEPS offset=SCROLL_Y range=ZOOM_Y playhead=PLAYHEAD
```

The roll draws in the default theme's colours.

### Oscilloscope: `scope`

An oscilloscope over a time window that the file's parameters set: in beats of the project's tempo, or as one period of a frequency in Hz (or in milliseconds). The item's size doesn't change the window: a wider item shows more detail. A trigger restarts the sweep at its own sample, every time. The mouse wheel over the item sets the window, unless the file sets `wheel=off`.

Place the marker **inside one of Bitwig's displays** (`display_panel_item`, class 1804), as its last item, with the layout that fills the display (class 1803). The trace then follows the display's y range (and the expressions that set it) and its margins, under Bitwig's own axes.

**Where the samples come from.** The item reads Bitwig's oscilloscope atoms (`oscilloscope_atom`, class 1654) in the panel's owner, the way Bitwig's own display for them reads them. While the item is shown, it starts each atom's stream and takes every frame Bitwig hands over: 675 points of input A and of input B. The first half of the owner's atoms carry signal 1 and the second half signal 2, in the owner's order. Leave every input but A and B unconnected: the atom then captures one sample per point, starting when A rises through 0.

**What the program sends.** Input A of every atom carries a code word for each sample, and input B carries the signal:

- The code word is `1 + position × 32 + flags`, an integer below 2^23, so a float holds it exactly.
- `position` is the sample's number, modulo 2^18.
- `flags` adds together:
  - the number of triggers so far, modulo 4 (bits 0–1);
  - `4` while free running (no trigger connected);
  - `8 × shown`, where `shown` is 1 to draw signal 1, 2 for signal 2, 3 for both and 0 for nothing. With 0 the item is transparent and whatever else the display holds shows, such as Bitwig's own scope traces.
- Optionally, plus 2^23 while the transport is in an odd 1/16 of the song (`floor(position in beats × 4)` is odd). It's a timing tag from the transport, flipping on the same sample in every instance, and the item uses it only to line up other instances' histories with this one's within a 1/16. With `count=2`, the transport's finer count does the lining up instead, so it doesn't depend on when each track's frames reach the interface. It never moves a sample, so audio off the grid is drawn where it was played. The code is still below 2^24, so a float holds it exactly.

Let the atoms take turns. Give each atom a turn of, say, 640 samples, with its code word positive during its turn and negative otherwise. A then rises through 0 once a cycle, at the start of the atom's turn, which starts its capture. The atom then waits until the item has taken the frame. With eight atoms per signal, each has seven turns for that: about 93 ms at 48 kHz and 47 ms at 96 kHz.

**What the item does with it.**

- It puts each sample at its position, so frames may overlap or arrive in any order. A capture that an atom missed leaves a gap in the trace.
- A trigger is where the trigger count changes from one sample to the next. If that falls in a gap, the sweep restarts at the first sample after the gap.
- With a trigger connected, the sweep starts at the last trigger and is one window long. Free running, the item shows the newest window, rolling.
- It measures the sample rate from the positions against the clock and snaps it to 44.1, 48, 88.2, 96, 176.4 or 192 kHz.
- It keeps a little more than two of the longest windows (8 s): 4 MB per signal at 48 kHz. The owner's items share one history: one copy for the linear and log displays and the Embed panel.
- **The sweep grows steadily.** Frames arrive in bursts, a turn at a time. So the item doesn't draw up to the newest sample: it draws up to a point that moves on with the clock at the sample rate, a little behind the earliest frames of the last second (by how late frames come, at least 128 samples and at most a tenth of a second). It repaints at the screen's rate while there is more to show, and a trigger appears when the sweep reaches it.

| Setting | Default | What it is |
|---|---|---|
| `scale` | `linear` | `linear`: the display's range in signal units, a fill from zero to the signal at half opacity, the signal at full, the zero line at a quarter. `log`: the display's range in dB, a fill from the bottom at a quarter and the signal's level, as Bitwig's log scope. |
| `in1` | `IN` | The port whose colour signal 1 takes (its colour as shown, taken from its source when it colourises). |
| `color1` | `0` | Signal 1's colour from the theme's palette, for a file whose signals have no ports (a device). Bitwig's Oscilloscope device uses `1`. |
| `color2` | `6` | Signal 2's colour from the theme's palette, when it has no port or shows the right-hand channel in stereo. Bitwig's Oscilloscope device uses `4` for its trace B. |
| `colour` | none | With `colours`, instead of the colours above: a choice parameter whose choice colours both signals, wherever the scope draws this owner (its own displays, and other instances' big views that show it). |
| `colours` | none | `colour`'s choices in order, as palette colours of the theme (Bitwig's display colours: `0` red, `1` orange, `2` yellow, `9` lime, `3` green, `10` mint, `11` turquoise, `4` blue, `5` purple, `6` white). |
| `count` | none | `2`: the program's signal 2 is the transport's position in 256ths of a beat, `floor(position in beats × 256)` modulo 2^24, instead of audio. It's never drawn. Every instance has the same count on the same sample, so its steps line up other instances of the same device exactly, whatever each track's timing. Beat Oscilloscope sends it. |
| `in2` | `IN2` | The port whose colour signal 2 takes. |
| `stereo` | `STEREO` | A parameter: when on, signal 2 is the right-hand channel and takes Bitwig's colour for it. |
| `keep` | `KEEP` | A parameter: when on, the previous sweep is drawn too, faded, behind the new one. |
| `update` | `UPDATE` | A parameter (a toggle, or a choice whose second value means it): when on, a trigger doesn't clear the scope. The new sweep draws over the previous one, which stays to the right of the cursor until the new sweep reaches it, as on a hardware scope. Where the history has a gap between the two triggers (nothing captured, as while a transport is stopped), the previous sweep isn't kept. |
| `wheel` | `on` | `off`: the mouse wheel over the scope passes to Bitwig instead of setting the window. For a scope in a device chain, where the wheel scrolls the chain. |
| `sync` | `WINDOW_SYNC` | A toggle or a choice parameter: when it is at `sync_beats`, the window is `beats` long at the project's tempo; otherwise `time`. |
| `sync_beats` | `1` | The value of `sync` that means beats: `1` is on, for a toggle; for a choice, its index. |
| `hz` | `WINDOW_HZ` | A decimal parameter: the window as one period of a frequency. It holds a pitch in semitones (69 is 440 Hz), shown in Hz, as Bitwig's own Oscilloscope's Scaling: declare it with domain 2 and unit 4. Used instead of `time` when the file has it. |
| `time` | `WINDOW_MS` | A decimal parameter: the window in milliseconds. |
| `beats` | `WINDOW_BEATS` | A decimal parameter: the window in beats. 4 is one bar of 4/4. |
| `window` | none | A choice parameter, instead of all the window settings above: each choice a window from `windows`. |
| `windows` | none | `window`'s choices in order, comma-separated: a length in beats, or `<n>bar` for bars of the project's time signature (`0.25,0.5,1,2,1bar,2bar,4bar`). The wheel steps one choice per notch. |
| `sources` | none | With `view`, for a scope in a device's own window: a float array of the file (48 floats) that saves which other instances of the same device the scope also draws. The window's title bar gets a button, and the scope's right-click the same menu: one row per other instance (by track name); `view` chooses Lanes or Overlay. Each instance's history is drawn on this scope's grid: this scope's window, every sweep starting at this scope's own trigger (its samples lined up with this scope's from the resets the two share, exactly), with this scope's settings, labelled with its track's name. Saved through Bitwig's own array edits, so a choice is one undo step. |
| `view` | none | With `sources`: a choice parameter, Lanes (each instance in a band of its own) or Overlay (all over the whole plot). |

The parameters are read and set as Bitwig's controllers do it, so automation, modulation and undo work as for any knob. Turning the wheel up shortens the window, and turning it down lengthens it. In beats it steps through 1/16, 1/8, 1/4, 1/2, 1, 2, 4, 8 and 16 beats; in Hz or milliseconds, a quarter of an octave a step, within the parameter's range. Without a window parameter the window is 1.875 s, and the wheel does nothing.

Example, as a Grid module uses it, once in its linear display and once in its log display:

```
nitro.item:scope scale=linear in1=IN in2=IN2 stereo=STEREO keep=KEEP sync=ZOOM_MODE sync_beats=0 hz=WINDOW_HZ beats=WINDOW_BEATS
```

and in an audio effect, which has no ports, with traces A and B in Bitwig's Oscilloscope device's colours:

```
nitro.item:scope scale=linear keep=KEEP sync=ZOOM_MODE sync_beats=0 hz=WINDOW_HZ beats=WINDOW_BEATS color1=1 color2=4
```

### Waveform: `waveform`

One line across a dark strip: what an oscilloscope would show while C3 (middle C, 261.63 Hz) is played, worked out from the file's parameters, not from its audio. The note played never changes it; every pitch setting does, at its real value. The settings are a recipe: the oscillators, and the modules that combine them.

| Setting | What it is |
|---|---|
| `node.<name>=<type>,<key>:<value>,...` | One module. A value is a number, the ID of one of the file's parameters, or `@<name>`, another node's output. |
| `out=<name>` | The node to draw. |
| `cycles` | How much time is drawn, in cycles of C3, up to 64. Without it, 2: an oscillator without a pitch offset shows two cycles, one an octave up four, one an octave down one. |
| `follow=<name>` | Counts `cycles` in the cycles of this oscillator of the recipe instead. A pitch that moves every oscillator alike then leaves the picture as it is, and the others keep their relation to this one: with a sub an octave below it, the sub shows half as many cycles. One that stands still (a ratio of 0) has no cycles: C3's count then. |
| `color` | The line's colour: `module` (the module's own), a name from Bitwig's palette (`red`, `orange`, `yellow`, `green`, `blue`, `purple`, `white`, `black`, `light_grey`, `lime`, `mint`, `turquoise`) or `#rrggbb`. Without it, the theme's curve colour. |
| `back` | The background: `none` (only the line is painted, and the module shows through), or a colour as for `color`. Without it, the theme's dark display. |
| `lines` | What is behind the line: `centre` (a line at zero), `grid` or `off`. Without it, `centre`, or `off` with `back=none`. The grid is that of Bitwig's Sawtooth and Pulse, over the whole display: a line at every quarter of a cycle and eight rows, stronger at whole cycles and at zero, and a frame on the display's edge. The waveform is the same size with each of them; full scale is a little inside the frame. Where the lines would stand closer than in Bitwig's own displays, some are left out. |

Designer: Grid writes the recipe itself, from the cables: add a **Waveform** to a fused module there (**+ Add** > **Grid** > **Displays**). The rest of this section is for writing one by hand.

In a module fused by Designer: Grid, a module's parameters start with its number (`M3_TIMBRE`). `from:M3` names the module a node stands for: the keys left out are read from that module's own parameters.

| Type | Keys (the module's parameter each is read from) |
|---|---|
| `value` | `value` (`VALUE`) |
| `saw` | `shape` (`TIMBRE`), `pitch` (`PITCH`, semitones), `num` and `den` (`NUMERATOR`, `DENOMINATOR`), `sync` (`WRAP`, semitones), `bipolar` (`BIPOLAR`), `note` and `amount` (the pitch input, see below), `hz` (`DETUNE`, an offset in Hz) |
| `pulse` | `width` (`TIMBRE`), and the rest as the saw's |
| `sine`, `triangle` | `skew` (`TIMBRE`), `fold` (`WRAP`, semitones), and `pitch`, `num`, `den`, `bipolar`, `note`, `amount`, `hz` as the saw's |
| `sub` | `wave` (`WAVEFORM`), `octave` (`OCTAVE`), `invert` (`INVERT`), `bipolar` (`BIPOLAR`), `note`, `amount` |
| `wavetable` | `table` (the name of the module's wavetable component, see below), `index` (`TABLE_INDEX`, 0 to 1), `select` (the signal on Index) and `mod` (`TABLE_MOD`, how much of it counts), and `pitch`, `num`, `den`, `note`, `amount`, `hz` as the saw's |
| `merge` | `select`, `in1` to `in8`, `count` (`COUNT`), `interp` (`INTERPOLATION`: 0 nearest, 1 linear), `wrap` (`WRAP`), `normalize` (`NORMALIZE`) |
| `blend` | `in1`, `in2`, `mix` (`DEPTH`), `mode` (`MODE`: 0 equal gain, 1 equal power) |
| `mixer` | `in1` to `in6`, `level1` to `level6` (`LEVEL_1`...), `on1` to `on6` (`ENABLE_1`...), `solo1` to `solo6` (`SOLO_1`...). Pan isn't drawn |
| `add`, `subtract`, `multiply` | `in1`, `in2` |
| `sum` | `in1` to `in8` |
| `ring` | `in1`, `in2`, `depth` (`DEPTH`): Bitwig's AM/RM |
| `select` | `in1`, `in2`, `select` (Select In: `in2` from 0.5 up) |
| `gain_db` | `in1`, `gain` (`GAIN`, dB) |
| `gain` | `in1`, `gain` (`DRIVE`, a factor) |
| `scale` | `in1`, `amount` (`VALUE`): Amplify and Attenuate |
| `bias` | `in1`, `amount` (`VALUE`, added) |
| `invert` | `in1`, `on` (`INVERT`), `side` (`STEREONESS`; the left side is drawn) |
| `rectifier` | `in1`, `positive`, `negative` (`POSITIVE`, `NEGATIVE`) |
| `clip`, `folder` | `in1`, `drive` (`DRIVE`, dB): Hard Clip and Wavefolder |
| `level` | `value` (`LEVEL`): a Level module, a constant |
| `through` | `in1`, as it comes in: for a module whose change isn't drawn |
| `note` | None: the played note, as a pitch signal |
| `pitch` | `value` (`VALUE`, semitones from C3): the module Pitch |
| `octaver` | `in1`, `octave` (`OCTAVE`), `side` (`STEREONESS`) |
| `transpose` | `in1`, `semitones` (`VALUE`), `side` (`STEREONESS`) |
| `ratio` | `in1`, `num`, `den` (`NUMERATOR`, `DENOMINATOR`), `side` (`STEREONESS`) |
| `semitone` | `in1`, rounded to the nearest semitone |

An oscillator's `note` is what comes into its Pitch In, as a pitch signal (0 is C3, a tenth is an octave), and `amount` how much of it counts, as the oscillator's pitch input knob does (`amount:M5_PITCH_MOD`). C3 is the note played, so key tracking on or off makes no difference to it: `node.p=octaver,from:M11,in1:@n` and `node.a=saw,from:M5,note:@p,amount:M5_PITCH_MOD`, with `node.n=note`, is a saw an octave up.

A `wavetable` reads the table the module plays, so the line changes when another one is loaded: `node.w=wavetable,from:M2,table:M2_WAVETABLE` in a fused module, `table:WAVETABLE` in Bitwig's own. The frame at Index is blended from the two nearest it, and the component's Remove DC Offset, Remove Fundamental and Disable interpolation switches count. It reads `.wt` files, and `.wav` files of one channel laid out as a wavetable, up to 32 MB; the file is read when the table changes, not at each drawing. The voices Unison adds aren't drawn. Without a table, or with one that can't be read (the log says why), the node is silent.

Two oscillators into a Blend:

```
nitro.item:waveform node.a=saw,from:M1 node.b=pulse,from:M2 node.mix=blend,from:M3,in1:@a,in2:@b out=mix
```

The display can be any size: the line fills it. A shape louder than full scale is drawn smaller, so that its peaks stay in the display. It follows the knobs, and modulation as far as a knob's ring shows it: what the Grid modulates per voice doesn't show. Every oscillator starts its cycle at the left edge, as in a new voice. Stereo Detune isn't drawn: the line is the left side. Neither is the rounding of sharp steps at high pitches. A recipe that can't be read, or that names a parameter the file hasn't, draws no line and writes one line to the log.

### EQ: 3 bands: `eq-3-band`

A custom view for Framework: Shell, 220 x 110 units by default. It draws what a 3-band EQ or a multiband splitter does to the sound: three flat levels, one per band, joined at the two crossovers, over 20 Hz to 20 kHz on a log axis and the bands' dB range, with a line at 0 dB. It has five roles:

| Role | What it is | Its real units (the view's default) |
|---|---|---|
| Low gain, Mid gain, High gain | each band's level | dB, -24 to +24, linear |
| Split 1, Split 2 | the two crossover frequencies | Hz, 20 to 20 000, log |

A shell whose plug-in covers another range sets the role's own min, max and scale in Designer: Shell's Inspector; the view reads the parameters through them. The dB axis follows the widest gain range (between +-6 and +-48 dB).

Each crossover is a smooth step: at its split the curve is halfway, in dB, between the two bands, and the step goes from 10 % to 90 % of the way within an octave either side. That is the view's picture of a crossover, not the plug-in's own filter shape.

Each assigned split has a line. Hover over one and it lights; drag it, anywhere along its height, to move that split along the frequency axis (Shift for fine moves): one undo step and one automation touch per drag, as a knob. Double-click a line to set its split to the plug-in's default, as a double-click on a knob does. The status bar shows the split's name and the plug-in's own value for it ("Split 1: 300 Hz"). The gains are set with the plug-in's own knobs; the view only shows them.

The view takes its colours from Bitwig's theme by name (Display Background, Accent, Automation Color, among others), so it follows a theme change. A background set on the view's item in Designer: Shell replaces the display's colour.

## Things to note

- **Without this mod** (or without Framework: Nitro Devices) the items' places in a panel stay empty areas. The file still loads and plays.
- **A split with no parameter** has no line and can't be dragged; the curve then steps at 200 Hz or 2 kHz. A gain with no parameter reads 0 dB.
- **Another mod that registers `piano-roll`, `scope`, `waveform` or `eq-3-band`** clashes with this one: Framework: Nitro Devices then builds neither and shows a notification, until only one of them is enabled.
- **The scope item reads Bitwig's oscilloscope** the way bo's Master mod ([bo3k/bo-bitwig](https://github.com/bo3k/bo-bitwig)) does, which is where the method comes from.
