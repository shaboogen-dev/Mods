# Panel: Shared Tool Mode

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: shared-tool-mode
>
> **Prerequisites**: **Framework: Settings** 1.0.0 or later.

## What does this do?

In Bitwig, the Arranger and each of the Detail Editor's modes keep their own tool. Choosing the pencil in the piano roll leaves the Arranger on whatever it was using before.

**Panel: Shared Tool Mode** makes them all follow each other. Choose a tool in one editor and the Arranger, piano roll, drum editor, audio editor, automation editor and comping editor all switch to it.

## How do you use it?

* Choose a tool the way you normally would: with the tool buttons, a shortcut or the Commander.
* Holding a tool's key to use it for a moment works too. When you let go, every editor goes back to the previous tool together.
* To turn it off, go to **Settings > Patchbay > Shared Tool Mode > Same tool in every editor**. This is on by default, and a change applies at once. While it's off, each editor keeps its own tool, as it does without the mod.

## Things to note

* It covers the pointer, time selection, pencil, spray, knife, eraser, audition and step input tools.
* Step input only exists in the piano roll and the drum editor. Choosing it leaves the other editors on the tool they had.
* Opening a project doesn't change its tools. Each editor starts with the tool saved in the project, and they come together the next time you choose one.
* The tool is shared between every window, and between the display profiles the project has been used with. A profile the project hasn't been opened with yet starts on Bitwig's default tool.
* The Clip Launcher has no tools of its own, so nothing changes there. Tools inside a device's own editor are left alone as well.
