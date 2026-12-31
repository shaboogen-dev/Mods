# Mods

One folder per mod. The eleven frameworks (Actions and Menus, Settings, Inspector, Themes, Nitro Devices, Interface, Browser, Piano Roll, Notifications, Editor Server, Shell) are in the Patchbay repository (`BML/frameworks/`); the table below covers them too. Build with Patchbay's tools from the workspace (`BML/tools/README.md`). Each has `releases/` (every packaged ZIP), and optionally `test/` (offline tests) and `test-components/` (components installed into test suites only).

## Layout (migrated mods)

| Path | Contents |
|---|---|
| `mod.json` | The shipped manifest, copied verbatim. `mod.version` names the release. For a mod built with the mod kit, the manifest without the `@Hook` hooks; the shipped one is generated (`modkit/README.md`). |
| `build.json` | `release` (javac `--release`), optional `release_overrides` (`{"<path under src>": 17}`), optional `classpath_mods` (mods whose `helper.jar` is needed to compile: `"<mod-id>"` for its accepted version, `"<mod-id>@<version>"` for another release), optional `debug` (`javac -g`), optional `kit` (`true`: build with the mod kit). |
| `src/` | `*.java` is compiled into `helper.jar`; every other file (e.g. `bml-actions/*.properties`) goes into `helper.jar` unchanged. |
| `README.md` | Required. The mod's one README: shipped in the release folder, and shown by GitHub. |
| `images/` | Optional. The README's images (PNG, JPEG or GIF), linked by relative path (`![Alt](images/window.png)`); each one the README references ships at the same path, so GitHub and Patchbay show the same README. |
| `package/` | Optional. Copied into the release folder unchanged (descriptors, `resources/...`); never a `README.md`. |

`python BML/tools/build_mod.py <id>` (from the workspace folder) builds the release.

The frameworks, the mods and the Nitro packages (`nitro/<id>/`: plain device and module files, not mods; see `BML/tools/README.md`). The accepted release of each is in `accepted.json`, read by `BML/tools/patchbay_build.py`, `build_mod.py` and `check_pins.py`: a suite or release installs `releases/<id>-<accepted>.zip`, or a package's `releases/<accepted>/` files. Change it there when a new version is accepted. A suite or release build prints a warning for a version older than the newest ZIP in that mod's `releases/`. A value that doesn't start with a digit (a mod built in its own repository) is for people only: the tools skip it.

| Mod | ID |
|---|---|
| [Framework: Actions and Menus](https://github.com/shaboogen-dev/Patchbay/tree/main/frameworks/action-menu-composition-framework) | `action-menu-composition-framework` |
| [Arranger: Add Automation Points](add-automation-points/) | `add-automation-points` |
| [Framework: Themes](https://github.com/shaboogen-dev/Patchbay/tree/main/frameworks/bte-theme-loader) | `bte-theme-loader` |
| [Designer: Themes](theme-editor/) | `theme-editor` |
| [Commander: Run Order Crash Fix](commander-dispatch-fix/) | `commander-dispatch-fix` |
| [Commander: Enter Selects First Result](commander-first-result/) | `commander-first-result` |
| [Arranger: Compact Expanded Groups](compact-expanded-groups/) | `compact-expanded-groups` |
| [Device: More Remote Control Pages](configurable-remote-control-pages/) | `configurable-remote-control-pages` |
| [Arranger: Cue-Based Arrangement Helper](cue-based-arrangement-helper/) | `cue-based-arrangement-helper` |
| [Framework: Nitro Devices](https://github.com/shaboogen-dev/Patchbay/tree/main/frameworks/custom-device-registrar) | `custom-device-registrar` |
| [Device: Plug-in Window Helper](device-window-helper/) | `device-window-helper` |
| [Device: Insert on All Selected Tracks](insert-on-selected-tracks/) | `insert-on-selected-tracks` |
| [Track: Exclusive Arm](exclusive-arm/) | `exclusive-arm` |
| [Framework: Browser](https://github.com/shaboogen-dev/Patchbay/tree/main/frameworks/browser-framework) | `browser-framework` |
| [Framework: Inspector](https://github.com/shaboogen-dev/Patchbay/tree/main/frameworks/inspector-composition-framework) | `inspector-composition-framework` |
| [Framework: Piano Roll](https://github.com/shaboogen-dev/Patchbay/tree/main/frameworks/piano-roll-framework) | `piano-roll-framework` |
| [Framework: Notifications](https://github.com/shaboogen-dev/Patchbay/tree/main/frameworks/notifications-framework) | `notifications-framework` |
| [Framework: Shell](https://github.com/shaboogen-dev/Patchbay/tree/main/frameworks/plugin-panels-framework) | `plugin-panels-framework` |
| Designer: Grid (built in its own repository; the source is in its release ZIP) | `grid-device-builder` |
| [Designer: Shell](designer-shell/) | `designer-shell` |
| [Framework: Editor Server](https://github.com/shaboogen-dev/Patchbay/tree/main/frameworks/editor-server-framework) | `editor-server-framework` |
| [Nitro: Oscilloscope (Beat Oscilloscope, Oscilloscope+)](nitro/oscilloscope/) | `oscilloscope` |
| [Nitro: Displays](nitro-panel-items/) | `nitro-panel-items` |
| [Grid: Pitches+](nitro/pitches-plus/) | `pitches-plus` |
| [Grid: Unison](nitro/unison/) | `unison` |
| [Framework: Interface](https://github.com/shaboogen-dev/Patchbay/tree/main/frameworks/panel-management-framework) | `panel-management-framework` |
| [Piano Roll: Pencil Pitch Slides](pencil-modifiers/) | `pencil-modifiers` |
| [Piano Roll: Overlaps to Pitch Slides](mpe-overlap-to-pitch-slide/) | `mpe-overlap-to-pitch-slide` |
| [Panel: Streamlined Views](panel-sides/) | `panel-sides` |
| [Panel: Mix Map](mix-map/) | `mix-map` |
| [Panel: Shared Tool Mode](shared-tool-mode/) | `shared-tool-mode` |
| [Clips: Edit New Clips Reliably](edit-clips-reliably/) | `edit-clips-reliably` |
| [Arranger: Paste Time Fix](paste-time/) | `paste-time` |
| [Device: VST / CLAP Plugin Undo Toggle](plugin-undo/) | `plugin-undo` |
| [Framework: Settings](https://github.com/shaboogen-dev/Patchbay/tree/main/frameworks/preferences-composition-framework) | `preferences-composition-framework` |
| [Browser: Enable Project File Filter](projects-in-browser/) | `projects-in-browser` |
| [Browser: Pre-5.0 Style Side Browser](pre-5-style-side-browser/) | `pre-5-style-side-browser` |
| [Device: Always Show Remote Control Page Buttons](remote-control-page-buttons-always-visible/) | `remote-control-page-buttons-always-visible` |
| [Commander: Assign Aliases to Actions](shortcut-aliases/) | `shortcut-aliases` |
| [Shortcuts: Share a Key](shortcut-share-key/) | `shortcut-share-key` |
| [Browser (side): Enter Inserts Selected Result](side-browser-enter-selected-device/) | `side-browser-enter-selected-device` |
| [Parameter: Randomise Hovered Parameter](single-parameter-randomizer/) | `single-parameter-randomizer` |
| [Device: Randomise Remote Controls](visible-remote-controls-randomizer/) | `visible-remote-controls-randomizer` |
| [Browser: Add to Drum Machine](add-to-drum-machine/) | `add-to-drum-machine` |
| [Piano Roll: Pitch Expression Pointer](pitch-expression-pointer/) | `pitch-expression-pointer` |
| [Interface: Smooth Scrolling](look-and-feel/) | `look-and-feel` |
| [Audio: Audio Analysis Helper](audio-analysis-runtime/) | `audio-analysis-runtime` |
| [Track: Hibernate Tracks](hibernate-tracks/) | `hibernate-tracks` |
| [Device: All Lanes View](all-lanes-view/) | `all-lanes-view` |
| [Automation: Quantize Points](quantize-automation-points/) | `quantize-automation-points` |
| [Device: Selected Tracks View](selected-tracks-view/) | `selected-tracks-view` |
| [Arranger: Default Track Height](default-track-height/) | `default-track-height` |
| [Notifications: Adjustments](notification-history/) | `notification-history` |
| [Piano Roll: Make Legato (Later → Earlier)](legato-later-to-earlier/) | `legato-later-to-earlier` |
| [Detail Editor: Open Maximised](open-detail-editor-maximised/) | `open-detail-editor-maximised` |
| [Grid: Preset Actions](grid-add-preset/) | `grid-add-preset` |
| [Browser: Random Result](browser-random-result/) | `browser-random-result` |


