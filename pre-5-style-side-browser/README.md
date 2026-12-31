# Browser: Pre-5.0 Style Side Browser

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: pre-5-style-side-browser
>
> **Prerequisites**: **Framework: Browser** 0.3.0-dev.1 or later, and **Framework: Settings** 1.0.0 or later.

## What does this do?

Before Bitwig 5, the side browser had a pane where you chose what to browse, next to the results.

**Browser: Pre-5.0 Style Side Browser** gives you a side browser in that style: a pane beside the results with tabs for packages, collections, kinds and locations, and a list of types below it to narrow the results further.

## How do you use it?

Go to **Settings > Patchbay > Browser** and set **Browser view** to **Pre-5.0 Style Side Browser**. The browser changes straight away. Choose **Standard** to go back to Bitwig's own side browser.

### The tabs

Choose a row in the pane to narrow the results to it.

* **Packages** lists your installed packages.
* **Collections** lists Everything, Favorites and your own collections.
* **By Kind** lists Bitwig's kinds, such as instruments and samples, and any kinds that other mods add.
* **Locations** is Bitwig's own location tree.

The tabs work together. If you choose a package, a kind and a location, you only see what matches all three.

Each choice shows as a chip under the tabs. Click the **X** on a chip to clear it.

### The types

The list at the bottom of the pane has **Any**, **Instrument**, **Audio FX**, **Note FX**, **Samples** and **Other**, each with the number of results it would show. **Samples** is audio files. **Other** is everything that isn't an audio file, a device or a preset, such as clips, multisamples and templates. Choose **Any** to clear it.

### The All Sources button

The button to the left of the search field opens Bitwig's All Sources view, which is also where you create a collection. If you choose a source there that one of the tabs lists, the tab opens with it chosen. Any other source, such as File Browser, shows as it does in Bitwig.

### Settings

**Settings > Patchbay > Pre-5.0 Style Side Browser** has a tick box for each tab: **Packages tab**, **Collections tab**, **By Kind tab** and **Locations tab**. All of them are ticked by default. Untick the ones you don't want. If you untick all four, you get Locations.

## Things to note

* Installing the mod doesn't change the browser until you choose the view in Settings.
* The pane opens on the first tab from the left.
* While this view is in use, the Quick Sources toolbar, the source header and the filter area are hidden, as the pane takes their place. The shortcuts that choose a source still work.
* Drag the divider between the pane and the results to resize the pane. Its width is remembered, and is the same in every project.
* Drag the outer edge of the browser to resize the results. The pane keeps its width. Bitwig saves the width of the browser in each project. A project that has no width of its own opens at the width you last dragged the browser to, as far as the window has room.
* The pane and the results each have a minimum width. If you drag the browser much narrower than the two together, Bitwig closes it, as it does with any panel.
* If the pane doesn't make it onto the screen, the next launch goes back to **Standard**.
