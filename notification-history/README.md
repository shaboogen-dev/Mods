# Notifications: Adjustments

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: notification-history
>
> **Prerequisites**: **Framework: Notifications** 0.3.0-dev.1 or later, and **Framework: Settings** 1.0.0 or later.

## What does this do?

Bitwig's notifications are gone once they close, so it's easy to miss what one said.

**Notifications: Adjustments** keeps them for the rest of the session, in a panel you open from the notification dot at the top right of the window. It also moves Bitwig's pop-up messages into the notification centre, so they end up in the history too, and gives running tasks a clearer layout.

## How do you use it?

* **Click the dot** to open the panel. Notifications that are still live are at the top, where running tasks keep their progress bar and Cancel button. The history is below them, newest first.
* Click the dot again, or anywhere outside the panel, to close it.
* **Clear** empties the history. The close button on a row removes only that row.
* **Right-click the dot** for **Show notifications**. Untick it to keep Bitwig's notification overlay hidden. New notifications still reach the panel, and the choice is kept when Bitwig restarts.

There are three options in **Settings > Patchbay > Notifications**. All are on by default, and changes apply at once.

* **Keep notification history**: the history, the panel and the dot's right-click menu. Turning it off empties the history and gives the dot back its own click.
* **Show pop-ups in the centre**: messages that pop up in the middle of the window appear in the notification centre instead, where they close by themselves after 8 seconds.
* **More organised notifications**: lays out each task as its title, its status and a progress bar, with Cancel at the right. A long status wraps instead of being cut off.

## Things to note

* The history holds up to 100 entries and is for the current session only. It's empty after a restart.
* Messages keep their title, text and severity, with the time they were first shown. Tasks say whether they finished or were cancelled, and when. Action buttons aren't kept.
* When the same notification comes again straight after itself, the history keeps one row with a count, such as "(3 times)".
* Background tasks that Bitwig keeps behind the spinner next to the dot, such as re-indexing the library, aren't recorded. Neither are tasks that end before Bitwig shows them.
* Pop-ups from a controller script, such as a knob's value as you turn it, stay where Bitwig puts them.
* **More organised notifications** only changes tasks. Messages keep Bitwig's layout. If you turn it off, tasks already on screen keep the layout they have.
