# Browser: Random Result

> **Built against**: Bitwig 6.1.4 (Windows x64)
>
> **Will map to**: All Bitwig versions Patchbay supports on Windows, Mac and Linux
>
> **Mod ID**: browser-random-result
>
> **Prerequisites**: **Framework: Browser** 0.6.0-dev.6 or later, and **Framework: Actions and Menus** 0.10.0-dev.2 or later.

## What does this do?

Picking something to try from a long list of results usually means scrolling and guessing.

**Browser: Random Result** adds a dice button at the right of the browser's search field. Clicking it selects a random result from the results you're looking at, so Bitwig previews it as usual. Nothing is inserted until you choose to.

## How do you use it?

* Click the dice button at the right end of the search field, in the side browser or in the pop-up browser. One of the current results is selected, the list scrolls to it, and the keyboard focus moves to the results list.
* The pick comes from the results as they are now: your search text, the source you're in and any filters you've set.
* Bitwig previews the selected result as it does when you select one yourself. Press **Enter** or double-click it to insert it, as usual, or use the arrow keys to move on from it.
* Click again for another one. You never get the same result twice in a row, as long as there are at least two results.
* **Select Random Result** is also an action in Bitwig's **Browser** category, so you can give it a shortcut in **Settings > Shortcuts** or run it from the Commander. It works on the browser you're in (the side browser or the pop-up browser), or, from anywhere else in the window, on the side browser.

## Things to note

* With no results, the button does nothing and the focus stays where it is.
* Because the focus leaves the search field, a shortcut without a modifier (a single key) works for the next pick too, instead of typing into the field.
* The action does nothing while the side browser is hidden. It doesn't open it for you.
* The button is part of the search field, so it is hidden along with it, as in the File Browser.
* Nothing is saved in your project. Turning the mod off removes the button and the action.
