# Test fixture: editing Pitches+'s notes through a data array

Test-only, never released. It tests Framework: Nitro Devices' data arrays (`ModuleContext.array`, `DataArray`) on a real module in Bitwig.

- `src/fixture/RollPattern.java` is a widget: a button that writes a whole note pattern into the module's `ROLL` array in one edit, so one undo step. Clicks alternate pattern A (rising, two-step notes) and pattern B (falling, one-step notes).
- `module.py` writes **Pitches+ Array Test**: Pitches+ built by its own generator, with its own ID and name, and the button under the piano roll in the module's panel and the pop-out editor. A widget reaches only its own module's arrays, so the button has to be in the module's panel. Pitches+ itself is unchanged.
- `src/fixture/BrowseColours.java` (since 0.2.0, Nitro Devices 1.9.0-dev.8) sits under that button: swatches of `ctx.themeColor` (red, blue, mint, and an unknown name showing the grey fallback) and a button opening Bitwig's wavetable browser through `ctx.browse`. Each selection writes pattern A or B into ROLL in one open edit (`begin`, `set`, `apply`), confirm commits it as one undo step, cancel puts the roll back.
- `oversize.py` writes **Array Oversize Test**, a separate module with one data array `BIG` of 8208 floats (the size reported to stop Bitwig's audio engine), read by a Nitro program whose output is always silent. Its red button, `src/fixture/OversizeButton.java`, writes all 8208 values in one edit on a double-click; a single click does nothing. Nitro Devices 1.9.0-dev.4 and later refuse it (the engine stops as soon as such a module is added); with an earlier version **it stops the audio engine**.
- `mod/` is the test mod that registers the three kinds, `test-roll-pattern`, `test-browse-colours` and `test-oversize`.

`fixture.py` builds them and runs `RollPatternCheck` offline: the two patterns, and the oversize button (nothing on a single click, all 8208 values on a double-click; offline, no engine is involved).

```
python fixture.py --registrar <Nitro Devices helper.jar> --bitwig <bitwig.jar> --bitwig <libs.jar> --api <bml-api.jar> --out <folder>
```

It prints `ROLL_PATTERN_OK`. For a test install, add `<folder>/mods` with `bml_build.py suite --add-mods`, and list `<folder>/nitro` as a Device Folder, and `<folder>/nitro-oversize` as another only when the oversize test is wanted.

`codecheck.py` checks Nitro Devices' refusal of oversized arrays and undecodable programs offline, with the framework's own file check on files read by Bitwig's readers (set up by Pitches+'s check harness): arrays of 4096 floats and Pitches+ and Oscilloscope's releases are allowed, 4097 and 8208 refused with the array's ID and size, and a module whose program doesn't decode refused as made for another version. Then each file is read by Bitwig's own reader in the classes Patchbay prepared, with the framework's read hook in them: a refused file's read fails with the refusal's message, and the others read. It prints `CODE_CHECK_ARRAYS_OK`. It runs on 6.1.4, 6.1.7 and 6.1.10, whose readers read the test modules; `--jars` runs it on the Linux or macOS jars of the version.

```
python codecheck.py --registrar <Nitro Devices helper.jar, prepared> --api <bml-api.jar> --prepared <install>/loader/mod-runtime/deep-verify-replacements.jar [--version 6.1.10] [--jars <bitwig.jar> <libs.jar>]
```
