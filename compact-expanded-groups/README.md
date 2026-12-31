# Arranger: Compact Expanded Groups

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: compact-expanded-groups
>
> **Prerequisites**: **Framework: Settings** 0.3.0-dev.7 or later.

## What does this do?

When you expand a group track in the Arranger, the group's own lane takes up as much space as it did when it was collapsed, and it still draws a summary of the clips you can already see below it.

**Arranger: Compact Expanded Groups** makes the group's own lane compact while the group is expanded, and fades the summary of its clips. Collapse the group and its lane height and summary go back to normal.

## How do you use it?

Expand a group track. There is nothing to switch on.

The options are in **Settings > Patchbay > Compact Expanded Groups**, and changes apply at once:

* **Compact height**: the lane height of an expanded group, from 14 to 64. The default is 21.
* **Summary opacity**: how strongly the clip summary of an expanded group is drawn, from 0 to 100 percent. The default is 15. At 0 the summary isn't drawn at all, and at 100 it looks as it does in Bitwig.

## Things to note

* Each group follows its own expanded state, including groups inside other groups.
* You can't resize the lane of an expanded group. Collapse the group to resize it as usual.
* The group's own height isn't changed, so the project opens in Bitwig without this mod with every group at its usual height.
