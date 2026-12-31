# Browser: Enable Project File Filter

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: projects-in-browser
>
> **Prerequisites**: **Framework: Browser** 0.1.0-dev.43 or later.

## What does this do?

Bitwig's browser leaves your project files out when you browse Everything.

**Browser: Enable Project File Filter** shows them there and adds a **Project** filter. You can open a project right in the side browser, see its tracks and drag them into the project you are working on.

## How do you use it?

* **Find a project:** search in Everything as usual. Project files are among the results. **Projects** is also a kind of its own in Bitwig's source picker.
* **Open a project from the results:** click the arrow on its row (*Show project contents*). The results are replaced by the project's tracks.
* **Open a project from the filter:** open the **Project** filter, which comes after Bitwig's own filters, and choose a project from the list.
* **See what is in a group:** click the arrow on a group track to expand or collapse it.
* **Use a track:** drag it into your project, as you would from Bitwig's File Browser.
* **Go back:** click the **X** on the Project chip, or choose **All Projects** in the filter. Your results and the text you searched for come back.

You can go straight from one project to another by choosing it in the filter.

## Things to note

* The **Project** filter lists the projects in Bitwig's Projects location, including those in your own subfolders. Once a folder has a project file in it, the folders inside it (samples, bounces and so on) aren't searched. Hidden folders are skipped.
* The filter opens one project at a time. It doesn't narrow a search, and it shows no number of results beside a project.
* The list of projects is made in the background, so you may see *Projects (scanning)* for a moment the first time. A project you have only just saved may not be listed until the next time you open the filter.
* With **Browser: Pre-5.0 Style Side Browser**, **Projects** is listed in the **By Kind** tab.
* There are no settings and no shortcuts, and none of Bitwig's files are changed.
