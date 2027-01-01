# Designer: Shell

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: designer-shell
>
> **Prerequisites**: **Framework: Shell** 1.0.1, **Framework: Editor Server** 0.1.0-dev.64 and **Framework: Actions and Menus** 0.6.0-dev.1, or later. Patchbay 0.37.0-dev.47 or later.

## What does this do?

Designer: Shell makes shells for your plug-ins. A shell is a page of Bitwig's own controls, laid out by you, that replaces a plug-in's generic parameter page in the device chain.

You design it in your web browser, with the plug-in's own parameters and a live preview. Framework: Shell draws it in Bitwig.

## How do you use it?

### Make a shell

1. Right-click a plug-in device and choose **Edit Shell**. The designer opens in your default browser with the plug-in's parameters, a moment later (up to 3 seconds). When the plug-in already uses a shell, that shell is loaded to edit. Otherwise a new layout starts for it.
2. Click a parameter in the **Parameters** list to add a control for it, or drag it onto the page where it should stand.
3. Arrange the controls: drag to move, drag the corner to resize.
4. Open **Messages** on the menu bar. Its Problems list what Bitwig would refuse or leave out, and a click goes to the place.
5. Press **Save Shell** (Ctrl+S). Bitwig checks the shell and saves it, and a device that uses it shows it at once.

To change it later, choose **Edit Shell** again. There is no file to save, copy or drop.

**Edit Shell** is in a plug-in device's right-click menu only, with no shortcut.

A Designer: Shell window that is already open is used again, and Bitwig says **The Designer window has been updated**. When that window has unsaved changes, it asks first: **Open it**, which loses them, or **Stay here**. Undo also brings back the layout that was open.

### Where a shell is saved

**Save Shell** writes `<name>.json`. The name is the **shell name** (in the **Plug-in** entry of the Outline), which Bitwig's Settings > **Shells** page lists it by, or else the plug-in's. A file of that name in any of your shell folders is replaced. A new one goes into your own `panels/` folder, in Framework: Shell's folder in Patchbay's settings folder. If that folder isn't one of your shell folders, the message tells you to add it under Settings > Shells > **Shell folders**.

### Find your way around

Designer: Shell, Designer: Grid and Designer: Themes share one editor, so the same things are in the same places.

- **Menu bar.** **File** has New, Start over, Open…, Paste…, Copy JSON, Download, Save Shell, Undo (Ctrl+Z) and Redo (Ctrl+Y). Then come **+ Add**, **Show**, **Snap**, **Overlay…** and the UI scale. On the right are **Messages**, **Edit / Preview** (P: the shell without the editor's marks) and **Save Shell**.
- **Outline** (left): the shell's structure, side by side as the shell file has it. Each entry shows its own settings in the Inspector.
- **Parameters** (left): the plug-in's parameters.
- **Canvas** (centre): the shell as Bitwig will draw it.
- **Inspector** (right): the options of what is selected. Double-click a slider that has a default, such as a mode colour's **Mix**, to go back to it.

**Show** has rulers, heights (the parts of the device's height, beside it), boxes, guides, fit like Bitwig (zooms a layout that is too tall, as Bitwig does, to at most 60%) and cells.

### What the Outline holds

- **Plug-in**: the shell file's name, which plug-in it matches, the controls' defaults (refresh, typing), and under **Advanced** `min_resolved`.
- **Layout**: its width, padding, gap, background, title line, stripe, fonts and colours.
- **Pages**: **Add Page**, and how a page is chosen: with page buttons (**+ Add** › **Button**) or the toolbar's page buttons. Until a layout has either, Bitwig shows the pages as tabs on the title line; **Wrap around** makes previous and next go round, past the last page to the first. **Advanced** sets that choice (automatic, tabs, dropdown or none). Each **Page** holds its own **columns**, each column its **rows**, and each row the controls that stand in it. Deleting every page but one goes back to a layout of one page.
- **Toolbar**: Bitwig's row on top, chosen pieces, a bar on the right, or none, with the bar's own settings, and the layout's **page buttons**: previous and next arrows, page tabs and a page menu (top row only), as one group before the search field (in the bar, where its order puts them; there the tabs are numbered). Putting page buttons in the bar's order ticks the previous and next arrows if none is ticked. The arrows come as a pair: ticking or unticking one does both, unless Pages › **wrap around** is on (past the last page to the first, and back), where ◂ or ▸ alone is useful.
- **Modes**: a colour for each mode of a parameter (below).
- **Footer** (after its page): a row of items under the page, e.g. mode dropdowns. **Add Footer** on the page adds it; select it and use **+ Add** to fill it.
- **JSON**: the file as it will be saved. It can be edited in place: press **Apply edited JSON**.

**Basics…** in the Layout's Inspector says how big a shell can be and how its parts are sized.

### What you can add

**+ Add** has:

| Item | What it is |
|---|---|
| **Knob**, **Fader**, **Number**, **Value** | a parameter's value, to turn, slide or drag |
| **Dropdown**, **Option list** | a parameter's choices, as a menu or side by side |
| **Toggle** | a parameter switched on and off |
| **Button** | a **Page button** or a **Parameter button** (below) |
| **Text** | a fixed text |
| **Custom view** | a view another mod offers through Framework: Nitro Devices, drawn with the plug-in's data: its levels, and parameters you assign to its roles. The list comes with **Edit Shell** |
| **Box** | a background or a frame, behind what is already there |
| **Line** | a divider |

Meters and envelopes aren't in the list. A shell file that has them opens and saves with them.

**+ Add** › **Button** asks which button. A **page button** turns the pages: its action is Previous page, Next page (Bitwig's arrows; nothing on the first or last page) or Go to page N (lit while that page shows, with the page's name unless it has a label). Page buttons keep their page when pages are moved; one whose page is deleted is listed in Problems until it gets another. A **parameter button** is Bitwig's push button for a parameter (**+ Button** in the parameter list adds one too), showing the parameter's name unless it has a label. Its **press** is **flip** (each press switches the parameter between 0 and 1, for a plug-in's Clear or Freeze) or **momentary** (1 while held, 0 when let go).

### Use the Parameters list

Click a parameter to add a control for it, or drag it onto the page. Try each one in Bitwig as you go: whether its text follows the value at once, and whether typed values work, is for you to check.

The list shows hints read from the plug-in's texts at both ends of each parameter. Nothing is applied unless you click it:

- **text unreliable**: the texts at 0 and 1 are the same, so the plug-in's text can't be trusted (ValhallaVintageVerb). `"refresh": "settle"` and a `values` mapping usually help.
- **whole numbers**: a continuous parameter whose texts are whole numbers (Rift's Positive Type, 0 to 29): a dropdown with one choice per number, or a stepped knob.
- **toggle?**: the ends are exactly 0 and 1, or Off and On (TAL-Chorus-LX's Chorus 1).
- **min…max unit**: the ends read as numbers in one unit. A knob added from the list gets them as a prefilled `values` mapping to confirm. When the current value's text fits a log curve better than a linear one, the hint says so.

### Columns, rows and cells

**Add Column** and **Add Row** in the Outline's heading add them after the selected one. Every control stands in one cell (a column and a row) and is placed freely inside it, by x and y in layout units. Click a parameter to add a control for it, or drag it onto the page where it should stand; **+ Add** puts one in the selected cell. Drag an item to move it (into another cell too) and its corner to resize it, with Shift to select several. A click within the selected item keeps it selected and drags it, even where another item stands in front; a click elsewhere selects what is there. A click on a box's empty area selects the box, and a click on an item standing on a box selects the item; **Alt-click** selects the next one under the pointer (the box under an item, then the item again). The Outline selects any of them, and its rows can be dragged: onto a band, column or row, an item goes into that cell (at the first free place, after what stands there); onto another item, before it (in the same cell only the order changes). A drop that doesn't fit is refused with the reason, as on the shell.

Items snap to the edges and centres of the others and of their cell, and keep equal gaps. **Snap**, on the menu bar, turns this off.

Every cell centres on the space seen around it in Bitwig, so an item on its centre is as far from what is on each side: its centre lines, and centring and spreading across and down it, count the layout's padding, Bitwig's own edge (4 px at 150%, on every side), the bar's gap, a divider line, the title line or toolbar and, under the last row, the page gap. A **flexible** width makes each column as wide as what stands in it needs, with the same space seen on both sides of it, so a knob alone in a column is centred as it is; a file keeps its column sizes until you edit it. Centre and Spread settle in one press: pressing again changes nothing. Nothing already placed moves until you use them. Hold Ctrl (Cmd on macOS) to place freely.

Arrow keys nudge the selection by one unit (Shift: five); the first item at the left or top edge stops them all, so they keep their distances. With several selected, the bar over the preview aligns them, spreads them across or down their cell and makes them the same size. Keys: Delete, Ctrl+D (duplicate), Alt+↑/↓ (behind or in front), Ctrl+Z / Ctrl+Y.

A column's or row's settings pin its size; drag a divider to pin it there. To give several columns (of one band), rows (of one column) or bands the same size, select them together (Ctrl-click or Shift-click in the Outline, or on an empty spot of a section; Ctrl+A selects all of a selected one's siblings) and press **Same width** or **Same height** on the bar: pinned ones take the first pinned one's size, the others share equally (with a flexible width, they stay as wide as what stands in them). A column's **show divider** draws a line along its left edge, and a row's a line along its top, across its own column only (not on the first row); neither takes room.

Deleting a column or row moves what stood in it to the one before it; the last one stays. Drag a band, column or row in the Outline onto another of its kind to reorder them: dropped on its upper half it goes before it, on its lower half after it. What stands in it goes with it and keeps its place inside, with the size and pin; a shown divider stays where it is, between the same two places. A row moves within its own column, a column among its band's columns, a band among the page's bands; never into another page or group. Undo puts it back.

### Bands

A page is a stack of bands, top to bottom, each running the page's full width with its own columns and rows: a control can span columns that the band above splits (a mode selector under three columns of knobs). A page starts with one band, which the Outline doesn't show; **Add Band** in the Outline's heading adds one below the selected band (or at the end), with one column and one row, and the Outline then lists Page › Band › Column › Row.

Bands share the height evenly, or by a pinned height, as Bitwig cuts them; a band never grows, so something taller than its band is listed in Problems. Dragging a column's divider snaps to the column dividers of the bands directly above and below, with a guide line through both while it holds, so columns line up across bands; each band keeps its own widths. With a flexible width every band is fitted on its own and the page is as wide as the widest; in a narrower band the last column takes the rest, so every band ends at the same edge. A band's **show divider** draws a line across the page at its top. Deleting a band moves what stood in it to the band above (the one below for the first).

### Sizes

The height is fixed: every device in Bitwig's chain is as tall as the device body (213 units), and a page's rows share all of what is left under the toolbar row and the title line; a row grows to hold what stands in it, an edit that would make the page taller than the device is refused with the reason, and an item too big for its cell is listed in Problems and marked.

A change to the whole layout (in the Plug-in, Layout, Toolbar, Modes or Pages entry, or adding or deleting a page) is never refused: where it takes room from a cell whose items no longer fit, they move up and close the gaps between them, in their order, and what still doesn't fit is listed in Problems with the item marked (a **fixed** width too narrow for what stands in the columns too).

**Nothing overlaps**, except boxes and lines, which may sit under other items: a move, resize, nudge, drop or typed place that would put an item over another is refused, naming the item in the way. A dragged item passes over the others, and let go on one it goes back where it was; resizing stops at its neighbours. Escape during a drag puts everything back. A new or copied item goes to the first free place in its cell. An opened layout whose items already overlap opens as it is, with the overlaps in Problems; other edits still work. Numbers are taken when you press Enter or leave the field, not while you type.

The **width** is the Layout's: **flexible** (each column as wide as what stands in it reaches, or its pinned width) or **fixed** (the columns share it, evenly unless pinned; at least 60 units, about one standard knob, the same minimum as a Grid device's (15 cells); an older layout under it is listed in Problems). A bar on the right stands beside the layout: it adds to the device's width, not the layout's. Bitwig pads every plug-in device 4 px on each side (at 150%), outside that width, and right of the bar too; the preview draws it, so the gaps at the shell's outer edges look as they will in Bitwig. A new layout starts with padding 0 for that reason; a layout that leaves padding out gets 4.

**A knob's box.** Bitwig cuts every item at its box, and so does the preview. Making a knob bigger widens its box with it, keeping the room around the knob, and never narrows it. An item drawn past its box (a knob wider than its width, say) is listed in Problems with the size that fits.

**An item's height.** A dropdown's or value's `height` sizes the dropdown or value line, and its label is drawn above that; a knob's sizes the knob, between its label and value line. Centring, guides, snapping, Spread and Align count the whole item, label included, and resizing changes the `height` by what you drag.

### Value text

A knob's or value's **value format** changes only what it shows; the plug-in keeps its own values. **The plug-in's text + prefix/suffix** adds text before and after the plug-in's own, exactly as written: a suffix of " Hz" turns Kotelnikov's "29" into "29 Hz" (when the sheet reads a unit at the parameter's ends, one click uses it). **Range** maps the value from 0..1 to a low and a high along a **curve**, the same choices as Values: linear, log or exp, pow, or points (pairs of display value and normalised value, interpolated). **Use the detected range** takes the ends the plug-in reports and the curve that fits its current text in one click, for example "25…500 Hz · log". **Percent** and **map** (names for values) are there too.

### Mode colours

Colours that follow a parameter: one colour for each of its modes. Select **Modes** in the Outline and press **Add mode colours**. Choose the parameter, give each mode a colour, and choose the parts that take it. **Mix** sets how strongly a part takes its colour. A **stripe** across the shell can take it too: it is in **Layout**.

### Controls that switch parameter

A knob, dropdown, toggle, value, fader or parameter button can switch to another parameter while a condition holds: Supermassive's Delay knob is Delay_Ms while DelaySync is Msec, and DelayNote while it is Note, Dotted or Triplet. In the control's **Alternatives**, **+ Add rule**, choose the parameter whose value decides, tick the options it must be one of (or choose **is between** and give a normalised range), and choose the parameter to bind instead.

The options are the condition parameter's names, found as for Modes: the choices of the first dropdown on it in the layout, else its step names. An option is current when the parameter's text in Bitwig is its name (Supermassive's DelaySync reads Msec, Note, Dotted or Triplet), else the one whose value is nearest. A plug-in that only reports its current text has no step names, so put a dropdown on it with its options' names and values first (Supermassive's DelaySync isn't evenly spaced: Msec 0.25, Note 0.625, Dotted 0.875, Triplet 1).

Rules are checked in order and the first that matches wins (↑ moves a rule earlier); when none matches, the control keeps its own parameter. The control's format, values, typing and choices apply to its own parameter only. Each rule has its own for the parameter it binds, used while it is active: typing, values (typed entry) and names to type on a knob's rule (a typed name is tried first, in any case, and 1/8T, 1/8. and 1/8 all match 1/8), choices on a dropdown's. A rule takes none of the control's: without its own, the control shows the plug-in's text, uses its typing, and a dropdown lists the parameter's steps (Problems warns when a dropdown's rule binds a continuous parameter without choices). Without a label it shows the name of whichever parameter is bound.

The preview draws the control with its own parameter and marks it ⇄; hover the mark for its rules. Problems lists a rule whose condition parameter has no named options; a rule whose parameters aren't in the sheet is left out (the control keeps its own), and doesn't count towards `min_resolved`.

### Show or grey out by a parameter

Under **Conditions** in the Inspector, an item can have:

* **Visible if**: the item shows only while the conditions hold. Hidden, it leaves its place empty and nothing else moves.
* **Enabled if**: the item can be used only while the conditions hold. Otherwise it is greyed out in Bitwig's own disabled look: its value still shows, and it can't be changed from the shell. Automation, Remote Controls and the plug-in's own window aren't affected.

**+ Condition** adds one: a parameter of the plug-in, how it compares, and the value.

* A switch **is On** or **is Off**.
* A parameter with named options **is** or **is not** one of them. The names are found as for Modes.
* A number **is**, **is not**, **is above**, **is below**, **is at least**, **is at most** or **is between**. You type it as the plug-in shows it (500 for 500 Hz) where the designer knows the parameter's range, from a value mapping in the shell or the range it reports. Otherwise the field says **(0 to 1)**: the parameter's position in its range.

With more than one condition, **When** sets whether **all of these hold** or **any of these holds**.

Everything under **+ Add** takes conditions, and so does a row of items. The layout's own columns and bands take none: give the conditions to what is in them. What is in a row follows the row: greyed out, it greys out everything in it. To swap one control for another, put both in the same place and give them opposite conditions.

The preview shows the result. **Try**, over the canvas, puts a parameter at another value in the preview only, so you can see both states: pick the parameter, then the value. A dot marks the ones you changed. To put one back, choose the option marked **(the parameter's value)**, or press **×** beside a number. A hidden item keeps a faint dashed outline in Edit, so you can still select it; choose it in the Outline if something else is in its place.

If the plug-in doesn't have a condition's parameter or option, that rule is left out, the item shows and works, and Problems says so.

### Work with files

**File** > **Open…** reads a shell file, a plug-in's parameter sheet or a BTE theme; dropping one on the page does the same, and **Paste…** takes a sheet or a shell as text. A file with `{"layouts": [...]}` opens too. Keys the designer doesn't change keep their values and their order, so opening a shell and saving it gives the same shell back.

**Download** saves the shell as a file, to put in a shell folder yourself. **Copy JSON** copies it. With errors in the layout, Save Shell and Download first list them and ask: Bitwig's own page shows instead of such a shell. Choose **Save Anyway** or **Download Anyway**, or go back.

The designer also works without Bitwig: open `index.html` from the mod's `builder` folder in Chrome, Edge, Firefox or Safari, with the folders of Framework: Shell and Framework: Editor Server beside this mod's. It then has no Save Shell, only Download. Drop a parameter sheet on it to start: Edit Shell saves one for each plug-in, as `<plug-in> <format>.parameters.json`, in the `sheets` folder of Framework: Shell's folder. A shell you put in a folder yourself is used the next time Bitwig builds the plug-in's page: reload the plug-in.

Your work is kept in the browser between visits. Reloading the page keeps it; choosing Edit Shell again loads the plug-in afresh.

### Older layouts

A layout of flowed columns and rows (`row` items, spacers) opens as it is, as a flowed page; **Add Column** still adds a flowed column, and its rows and spacers can be edited. **Release all** (in the Layout) turns every flowed page into columns and rows, with everything where it stands, as one undo step: column headers become texts, column backgrounds boxes, and the old columns become the page's columns, with their dividers. Footers stay as they are. Spacers, `fill_height` and the rows' lining up of knobs are given up (a lined-up knob is placed so the knob itself stays put). The layout-wide `dividers` becomes each column's divider.

### Line things up

With **guides** on (in Show, off by default), the selected item's edges are drawn as faint lines across the shell (a hovered item's dashed), and their heights in layout units from the device's top are listed beside the device, right of the height zones, never over the shell: for a knob its top, label top, ring top (the arc's outer edge, from the framework's knob geometry), ring centre and value top; for other controls their top, centre and bottom.

**Align top / centre / bottom with…** in the Inspector lines an edge of the selected item (any of its edges) up with an edge of another item, e.g. a toggle's top with Volume's ring top, or its bottom with Stereo's value bottom. It moves the item from the side it sits from: top padding for an item stacked from the top, bottom padding for one pushed down by a spacer (or `valign` bottom); the padding goes on its row, on its column when it's the column's first or last item, or on a row of its own. To take an item's bottom further down in a `fill_height` column, it puts a spacer above it first, so it stays at the bottom. Padding is whole units; the Inspector says what it will use and how far off that leaves it, and refuses a move the room doesn't allow (e.g. more than its spacer's spare height): then align the other item to it.

While you pick, the two edges show as guides even with guides off, until you apply or select something else. A label line's height comes from its font, not from the knob's size.

### Match your theme

The designer draws with Bitwig 6.1.4's default theme at UI scale 150%, so names, fonts, colours, knob sizes and spacing are Bitwig's own. **Start over** clears the layout, the parameter sheet and the overlay and returns to it. **New** starts a new layout and keeps the parameters and the theme.

For a theme made with Berikai's Bitwig Theme Editor (as Patchbay's Framework: Themes uses them), drop its `.bte` file on the page, open it, or paste its text. It is read as Framework: Themes reads it (`Name: #rgb | #rgba | #rrggbb | #rrggbbaa`, `Gradient: true | false`) and recolours the default theme by Bitwig's colour names: the colour table, the knob styles (Knob Body, Knob Stroke, Knob Value Background, Knob Value Color, Knob Line and their variants), the envelope display (Display Background, Display Waveform), the device header, and a label's default text. Names outside Bitwig's colour table (the EQ and Note FX keys, misspellings) are listed in the theme's tooltip and not used; `Gradient: false` draws knob bodies flat. Fonts, knob sizes and spacing aren't in a `.bte` and stay the default theme's. The theme stays with your work, also after a reload, until **Start over** or its ×.

## Things to note

* With an error in it, a shell isn't used: Bitwig's own page for the plug-in shows instead.

* The preview approximates Bitwig's look with CSS and uses none of Bitwig's files. Bitwig's icons show as placeholders, and colours the designer doesn't know are hatched.

* A BTE theme changes colours only, and the designer doesn't recreate the shades Bitwig derives from a colour (its lighter and darker variants); a knob body or track a BTE theme sets is drawn as given. Dropdown heights and the toolbar row are the designer's own.

* A flowed page has its own tools, **Align … with…**, for flowed columns. A released page has no way back to flowed columns, since moved items have no order to return to.

* One layout is edited at a time; a file with several layouts is edited one by one (the picker over the canvas).

* The designer is served by Framework: Editor Server, to this computer only. Nothing is loaded from elsewhere.

## For developers

The shell format is in Framework: Shell's README. Its Shell-control kit (the format, its checks, the preview and the controls' Inspector) is what this designer and Designer: Grid edit Shell controls with. The page, panes and controls are the shared editor core in Framework: Editor Server. The designer is plain HTML, CSS and JavaScript, with no build step.

**Saved as.** A page's columns and rows are saved as one `canvas` holding the page's items, with its `sections` (each column's size, rows, pins, divider and row dividers) and each item's `"section": "c2r1"` (column and row from 1); Bitwig reads where items stand.

**Available height** takes the figure from Bitwig's log (`height available N units`) and draws it on the preview.

### The preview

The preview builds the same boxes the framework builds, by the same rules and constants (`preview.js` names the framework method each part follows): padding, gaps, dividers in the middle of their gap, header lines on every column of a page, fixed widths, knob cells and their equal shares of a row, the row aligner for knobs of theme size, backgrounds with their 2-unit padding, the footer with Bitwig's spacing of 2 around its gap, and only the shown page taking space.

Envelopes are drawn as the framework draws them: segment widths from the normalised values or the times (linear or log), the held level a fifth of the width, the sustain level, the dots and the display colours (120 × 50 by default).

It is drawn at Bitwig's UI scale (**UI scale**, 100 to 300%, 150% by default) and reports the height the framework logs. The figures beside and under the preview (what the layout needs, its parts, the free height, the zoom) count Bitwig's whole pixels at that scale (and at the zoom step a layout too tall gets there), where every size is rounded down before it is added; the drawing itself isn't rounded. So at 150% they can be a few units less than the sizes as drawn. When that decides whether a layout fits, the figures do, and the drawing is made a little smaller to end where Bitwig's does. Text heights are the theme's fonts', dropdowns' are approximate.

Without the default theme, the designer falls back to the core's own values (its `theme.js`), each marked with its source: measured in Bitwig, read from Bitwig's theme file, or approximate. Dropdown heights aren't in the theme: they stay approximate unless an item gives its `height`. The preview's text is set in Lato, the typeface Bitwig ships; with Lato installed, text widths match Bitwig's.

**Overlay…** puts a Bitwig screenshot over the preview to compare them; take it at the same UI scale.

### Tools

These are in the mod's source, not in the release.

- **Try a change:** `python tools/serve.py` serves the designer from source at `http://127.0.0.1:8766/mods/designer-shell/builder/index.html`, with Framework: Shell's kit and the shared editor core beside it. It has no Bitwig, so no Edit Shell and no Save Shell.
- **Check the round trip:** `node test/roundtrip.js <files>`, in the `builder/` folder of Framework: Shell's source, reads each layout, checks it (against a parameter sheet given in the same call, when it matches), writes it again and reports whether the written JSON reads the same and keeps its key order. For a parameter sheet, it prints the hints per parameter.
- **Open and save unchanged:** `tools/open_unchanged.py` opens your saved shells and layouts in the designers' real pages in headless Edge, saves them and compares the result with the file.
- **After a Bitwig update:** in Bitwig with its default theme (no BTE theme active), right-click a plug-in and choose **Generate Theme Sheet**. It shows in Patchbay's Debug Mode only, and is described in Framework: Shell's README. Then run `node tools/make-default-theme.js <theme.sheet.json>` to regenerate the editor core's `default-theme.js`. To check a sheet first, open `index.html?dev` and drop it: it is drawn over the default theme for that visit only.
