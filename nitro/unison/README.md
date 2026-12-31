# Grid: Unison

> **Built against**: Bitwig 6.1.7
>
> **Works on**: Bitwig 6.0, 6.0.11, 6.1, 6.1.1, 6.1.2, 6.1.3, 6.1.4, 6.1.7 and 6.1.10
>
> **Package ID**: unison
>
> **Files**: `Unison.bwmodule` (a Grid module)
>
> **Prerequisites**: **Framework: Nitro Devices** 1.5.0-dev.2 or later.

## What does this do?

Adds a **Unison** module to the Grid. It takes one finished signal and turns it into up to 16 detuned copies, spread over left and right. In its normal mode it follows the pitch of the note, which keeps the copies clean: each one sounds like another detuned oscillator. A second mode, Chorus, works without the pitch.

It is a Nitro file, not a mod, loaded by Framework: Nitro Devices from a folder of your own.

Everything after it runs once per note, so it costs far less than stacking voices.

## How do you use it?

**To install it**, put `Unison.bwmodule` in a folder of your own. In Patchbay, tick Framework: Nitro Devices, go to **Settings > Device folders**, add the folder under **Additional folders to check**, and press **Load**. You can also add it with **Devices > Install from File…**, without a folder of your own. Keep the file there for as long as a project uses it.

Insert **Unison** from the Grid's module list (category Delay/FX), after the oscillator and before the filter.

- **Voices:** how many copies play, 1 to 16 (7 by default). At 1 the signal passes through unchanged.
- **Detune:** how far the outermost copies are from the pitch, up to a semitone. The default is 15 ct.
- **Width:** how far the copies are spread. At 0 the output is as wide as the input. The default is 100%.

Three more settings are in the Inspector:

- **Mode:** **Unison** (the default) makes clean copies with the pitch of the note. **Chorus** sweeps each copy slowly up and down in pitch instead, and works on any sound.
- **Cycles** (Unison only): how many cycles of the note the sound takes to repeat, 1 to 8. Leave it at 1, the default, for a plain oscillator. Use 2 with a sub an octave down, or 4 with one two octaves down.
- **Detune style:** where the copies sit between the pitch and the outermost copy, in both modes. **Original** is the default.

| Style | Copies |
|---|---|
| **Original** | Nearly even, with small irregular steps |
| **Planetary** | A seven-saw trance stack, tight until the top of the knob. Uneven and slightly lopsided |
| **Affliction** | Dense and even. Equal steps that beat together in a regular pulse, easiest to hear on long notes |
| **Oracle** | Old analogue voices. Each copy drifts slowly around its own place, a little differently on every note |

**Planetary** bends the Detune knob, so the cents it shows don't apply there: at 50 the outermost copies are about 19 ct out, at 75 about 48, and at 100 about two semitones. It is made for 7 voices and a saw, and works with any.

**Oracle** never quite stands still. Detune sets how far apart the copies sit and how far they drift, and at 0 they don't drift. The drift follows the note and the song position, so a project plays and bounces the same way each time. While the song is stopped, every note is different. A centre copy stays on pitch.

With an odd number of voices, one copy stays in the centre, on pitch and without delay. With an even number, all copies are detuned in pairs around the pitch.

Unison also has an Embed panel, so a device built with Designer: Grid can show its controls in one of its main slots.

## Things to note

The first four points are about Unison mode. If one gets in the way, try Chorus.

- **It needs a signal that repeats with the note.** Several oscillators tuned apart from each other, whole chords, and FM with odd ratios sound rougher.
- **Transposed oscillators:** octaves up are clean. An octave down, or a fifth up (+7 st), needs Cycles at 2. Most other intervals sound rough.
- **Unison doesn't see pitch modulation on the oscillator itself.** A little vibrato there adds a light roughness, and more of it adds more. Pitch bend and glide that belong to the note are followed.
- **In FX Grid there is no note,** so Unison assumes C3. Other pitches sound rough.
- **Oracle in FX Grid** drifts freely, because there is no note to start it. Two bounces can differ there.
- **Affliction** gets louder and quieter in step with its pulse.
- **Chorus on low notes:** the copies blur the start of a note by up to 18 ms, and below about 50 Hz they add up, so the bass gets louder.
- Unison mode needs more CPU while the pitch moves: up to four times as much during glides and vibrato. Chorus costs about twice as much as Unison on a steady note.
- Copies can add up: the output can peak well above the input, up to 12 dB in the worst case.
- **Keep the module file.** A project or preset that uses Unison crashes Bitwig when it is opened without the module file, or without Patchbay and Framework: Nitro Devices.
