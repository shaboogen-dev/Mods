# Track: Hibernate Tracks

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: hibernate-tracks
>
> **Prerequisites**: **Framework: Settings** 0.3.0-dev.7 or later, and **Framework: Actions and Menus** 0.6.0-dev.2 or later.

## What does this do?

**Track: Hibernate Tracks** frees the CPU a track uses while keeping the track in your project, ready to come back.

* **Hibernate Track** renders the selected tracks to new audio tracks and deactivates the originals.
* **Wake Track** brings the original back and deletes the audio track. If you moved, duplicated, split or deleted the rendered clips in the meantime, the original's clips follow.
* **Make Permanent** keeps the audio track and deletes the original.

## How do you use it?

Select one or more tracks, right-click a track header and choose **Hibernate Track**, **Wake Track** or **Make Permanent...**. The menu only shows the ones that can apply to your selection.

You can also run them from the Commander or give them shortcuts in **Settings > Shortcuts**, under **Arranger**. Make Permanent is called **Make Hibernated Track Permanent** there.

The new track has the original's name with a `^` in front. It takes the original's place in the track list, and the deactivated original sits directly below it. Each action is one Undo step.

### Settings

The options are in **Settings > Patchbay > Hibernate Tracks**. The tail options apply the next time you hibernate a track.

* **Auto hide deactivated tracks** (on by default): hibernating a track also hides deactivated tracks in that project, so the originals are out of sight. They are shown again once the project has no hibernated tracks left. If you had already hidden deactivated tracks yourself, they stay hidden.
* **Preserve tails** (on by default): each rendered clip keeps its reverb or delay tail, up to the start of the next clip. With this off, it ends exactly where the original clip ends.
* **Tail volume threshold** (-60 dB by default, from -96 to -24 dB): how quiet a tail has to get before it is cut off. This is only used while **Preserve tails** is on.

### What the new track takes over

* The render includes the track's devices but not its fader. It is a 32-bit float file.
* The new track gets the original's volume, pan, mute, sends and output.
* Sidechains and tracks that listened to the original listen to the new track instead, and go back when you wake it.
* Changes you make to those mixer settings while the track is hibernated carry back to the original.

### Editing while hibernated

You get one rendered clip for each original clip. When you wake the track:

* **Moved** clips come back in their new place.
* **Duplicated** clips come back as copies.
* **Split or trimmed** clips come back cut to the part that is left.
* **Deleted** clips don't come back, and a notification tells you. Undo recovers them.
* **Stretched, looped, reversed or slipped** clips can't be matched to their originals. Any original clips left without a match go back where they started, and a notification tells you.
* Clips you **added** to the new track move to the original.
* If two clips would overlap, one goes on a new deactivated track named after the original with "(overlaps)" at the end, and a notification tells you.

### Make Permanent

This asks first, because it deletes the original with its clips and devices. The new track loses its `^` and becomes an ordinary audio track. You can undo it.

## Things to note

* Groups, effect tracks and the master track can't be hibernated.
* A track with automation on its volume, pan, mute or a send can't be hibernated. Neither can a track with no clips in the Arranger.
* If one of the selected tracks can't be hibernated, none of them are, and a notification tells you why.
* You can't hibernate, wake or make a track permanent while recording.
* **Wake Track** also shows up on tracks you deactivated yourself, and **Hibernate Track** on groups. Choosing them there changes nothing, and a notification tells you why.
* Launcher clips aren't rendered.
* The render runs until 32 beats after the last clip, so a longer tail is cut off there.
* If the tempo changes along the render, tails aren't measured. Each rendered clip then runs to the start of the next one.
* A sidechain that listens to a point inside the original's device chain hears nothing until you wake the track. A notification tells you if there are any.
* Notes sent from the original to other tracks stop while it is hibernated.
* The crossfader setting and track delay aren't copied to the new track.
* Changes you make to the original while it renders aren't in the audio.
* Mixer automation doesn't follow clips you move.
* Deleting a hibernated track deletes its original too, and Undo brings both back. If you delete the original instead, the new track becomes an ordinary audio track.
* If you move the new track into another group, the original stays in its own group when you wake it.
* If the original is gone, or is already awake, **Wake Track** tells you so and changes nothing. **Make Permanent** then turns the hibernated track into an ordinary audio track without asking, as there is nothing to delete.
* The project opens in Bitwig without this mod. To go back by hand, activate the original and delete the new track. The new track's comment says which track it came from. Don't remove that comment, as it is how the mod finds the original.

## Credits and licence

Inspired by Bitwig Superpowers by kalifrn. Author: shaboogen. License: MIT.
