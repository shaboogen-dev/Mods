# Audio: Audio Analysis Helper

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: audio-analysis-runtime
>
> **Prerequisites**: **Framework: Notifications** 0.3.0-dev.1 or later, and **Framework: Actions and Menus** 0.8.0-dev.1 or later.

## What does this do?

**Audio Analysis Helper** is the shared part of mods that analyse audio clips, such as ones that separate stems, turn audio into MIDI or detect a key. It sets up the Python engine they use and runs their jobs in the background.

On its own it only adds an **Audio Analysis** submenu. Install it when another mod asks for it.

## How do you use it?

Nothing is downloaded until you ask for it.

1. Right-click an audio clip in the Arranger and choose **Audio Analysis > Set Up Audio Analysis…**.
2. A dialog lists what will be downloaded and the folder it goes into. Click **OK** to start.
3. For mods that separate stems, choose **Audio Analysis > Set Up Stem Separation…** once the first part is done.

Both run in the background, so you can keep using Bitwig. Progress shows in Bitwig's notification centre, where you can also cancel. If something fails, the message there has an **Open Log Folder** button.

| Part | Downloads | Download size | Space on disk |
|---|---|---|---|
| Audio analysis | Python 3.12 from GitHub (python-build-standalone) | 25 to 68 MB | about 750 MB in all |
| | Basic Pitch 0.4.0 (with its ONNX runtime), numpy, librosa, scikit-learn and ffmpeg, from the Python Package Index | about 150 to 230 MB | |
| Stem separation | PyTorch 2.11.0 (2.2.2 on Intel Macs) and Demucs 4.1.0, from the Python Package Index; on Linux, PyTorch comes from pytorch.org | about 110 to 230 MB | about 700 MB more in all |
| | The htdemucs model, from Hugging Face | about 84 MB | |

The submenu also has **Cancel Audio Analysis Job** while a job is running, and **Remove Audio Analysis Setup…** once something is set up. All four actions are in the Commander and in **Settings > Shortcuts** under **Audio Analysis**, without default keys.

## Things to note

* It runs on Windows (x64), macOS 12 or later (Apple silicon and Intel) and Linux (x64 and ARM64, with glibc 2.28 or later).
* You don't need Python on your computer, and the setup doesn't change one you already have.
* On Windows, Microsoft's Visual C++ Redistributable (x64) has to be installed. Most computers have it. If yours doesn't, the setup doesn't start and a notification tells you where to get it.
* Only one job runs at a time.
* The submenu appears only on audio clips.
* The Python download is checked against a checksum before it is unpacked. The packages are fixed versions, and nothing is compiled on your computer.
* Results are kept in a cache. **Stems in a project can play from that cache, so use File > Collect and Save before you remove the setup.** Otherwise the project loses that audio.

### Where it keeps things

Everything is in one folder inside Patchbay's settings folder, and nothing is installed anywhere else. With the standard settings folder, that is:

| Platform | Folder |
|---|---|
| Windows | `%LOCALAPPDATA%\Patchbay\mods\audio-analysis-runtime\runtime` |
| macOS | `~/Library/Application Support/Patchbay/mods/audio-analysis-runtime/runtime` |
| Linux | `$XDG_CONFIG_HOME/patchbay/mods/audio-analysis-runtime/runtime`, or `~/.config/patchbay/mods/audio-analysis-runtime/runtime` |

It holds `python/`, `venv/` (the environment made from it), `models/`, `cache/`, `logs/` and `state.properties`. To remove it all, use **Remove Audio Analysis Setup…** or delete the folder while Bitwig is closed.

## For mod authors

Compile against this mod's `helper.jar` by adding `"classpath_mods": ["audio-analysis-runtime@<version>"]` to `build.json`, and list `audio-analysis-runtime` under `requires` in `mod.json`. The API is in the package `patchbay.mods.audio_analysis_runtime`.

| Call | What it does |
|---|---|
| `RuntimeActions.audioClipMenus()` | The menus to put your action in: those of arranger clips and audio events. |
| `AudioSelection.isSingleAudio(context)` | Whether exactly one audio clip is selected. Cheap enough for `visibleWhen`. |
| `AudioSelection.of(context)` | The selected audio clip: `source` (its file), `startBeat`, `endBeat`, `track`, `lengthBeats()` and `name()`. Null, with the reason in the log, if the selection isn't one audio clip playing one file. Call it on Bitwig's UI thread. |
| `AudioAnalysis.requireCore(tool)`, `requireStems(tool)` | True if that part is set up. Otherwise shows a toast saying how to set it up. `tool` is your tool's name. |
| `AudioAnalysis.coreReady()`, `stemsReady()` | The same checks without the toast. |
| `AudioAnalysis.python()`, `engineEnvironment()` | The Python to run, and the environment variables to run it with. Engine runs are offline for Hugging Face. |
| `AudioAnalysis.cache()`, `audioKey(file)` | The cache folder, and a key for a file's results that changes when the file does. |
| `Commands.engine(python, args)` | The command that runs the shipped engine, `python -m audio_dna_engine`. |
| `Commands.script(python, script, args)` | The command that runs a Python script of your own, which can import the engine. |
| `Jobs.start(title, work)` | Runs `work` in the background, with an entry in the notification centre that has a Cancel button. Returns false, with a toast, if a job is already running. |
| `Jobs.busy()`, `cancelCurrent()` | Whether a job is running, and a request to stop it. |
| `Insert.audioTracks(selection, files)` | Adds one audio track per file below the clip's track, starting where the clip starts. |
| `Insert.midiTrack(selection, notes)` | Adds an instrument track next to the clip's track with one clip of `Insert.Note` notes. |
| `Insert.rename(selection, name, undoLabel)` | Renames the clip. |
| `Dialogs.confirm(window, title, lines, onOk)` | Shows a dialog with OK and Cancel over `window`, the widget the action ran from. |
| `Ui.notify(text)` | A toast, for a reply to a click. |
| `Ui.info(title, text)` | A message in the notification centre that goes after 15 seconds. |
| `Ui.result(title, text)`, `Ui.warning(title, text)` | Messages there that stay until closed. |

Each `Insert` call is one Undo step and has to run on Bitwig's UI thread. `Dialogs.confirm` does too.

The work you give `Jobs.start` receives a `Jobs.Control`:

| Call | What it does |
|---|---|
| `phase(text)` | Sets the status line of the job's entry. Keep it short. A trailing "…" is dropped. |
| `progress(fraction)` | Sets the progress bar, from 0 to 1 for the whole job. |
| `run(command, env, workDir, logName, timeout)` | Runs a command and waits for it, with its output in `logs/<logName>.log`. Returns a result with `ok()`, `exitCode()`, `output()` and `timedOut()`. A cancel stops the command. If the command writes a number from 0 to 1 to the file named in `AUDIO_DNA_PROGRESS_FILE`, the progress bar follows it. The engine's stem separation does this. |
| `onUi(action)` | Runs `action` on Bitwig's UI thread and returns its result. Use it to change the project, once, at the end of the job. |
| `check()` | Stops the job here if it has been cancelled. |
| `log(line)` | Writes a line to the mod log. |

A job that throws ends as an error message in the notification centre, with the exception's message as its text.

The engine analyses the whole audio file, not just the part the clip plays. If the clip is trimmed or stretched, your mod has to place the results itself.

## Credits

Author: shaboogen. Based on Bitwig Superpowers.
