---
name: magicaldialog-ui
description: Design and build dialogs (menus, shops, warp lists, info screens) for the MagicalDialog plugin on Minecraft Paper servers, including original artwork for any theme. Use when someone wants to create or restyle a MagicalDialog screen, or asks for a Minecraft server menu or GUI and uses this plugin.
license: MIT
---

# Making MagicalDialog screens

You make a dialog from two things:

- **PNG artwork that you draw**: background, frames, icons, titles, hover panels. Any look is possible.
- **A JSON design**: where each image goes, what can be clicked, and text that the server fills in.

`scripts/dialog.py` checks the design, makes preview images, and packages it. It does not draw anything.
`scripts/skin.py` draws a player skin as frames, for the few cases that a `figure` element does not cover.
`args`, animation, figures and lists need version 0.2.0 or later of the plugin; everything else works with any version.
The scripts need Python 3.9 or later and Pillow 10.1 or later. No Minecraft server is needed.
Paths here are relative to the folder of this file.

## Steps

1. **Settle the content.** Find out what each clickable item does. Never invent commands and present them as real: ask, or tell the user which ones are placeholders.
2. **Choose a look for this theme.** Decide the palette, shapes, material and layout from what the screen is for and the server's own style. Do not reuse the look of the example. A spell shop, a race lobby and a bank should not look alike.
3. **Draw the artwork** with whatever fits the look and is available: Pillow, SVG, HTML rendered in a browser, or an image model. Keep the source or script so that you can change it later.
4. **Write the design JSON** next to the artwork. Fields are listed in [reference.md](reference.md).
5. **Preview, look, and fix.** Repeat until it is right:

   ```sh
   python3 scripts/dialog.py preview menu.json --out preview/
   ```

   Add `--font <file>` (`.ttf`, `.otf` or `.ttc`) if live text is in Japanese or another non-Latin script. Give each dialog its own `--out` folder.

   Open `normal.png`, `areas.png` (what can be clicked), `hovers.png` (every hover state), and `frames-<id>.png` if an image is animated. Look at them; do not judge from the code. Fix the warnings, or tell the user why they are fine.
6. **Build** the folder and hand it over:

   ```sh
   python3 scripts/dialog.py build menu.json --out dialogs/
   ```

   Tell the user to copy `dialogs/<id>` into `plugins/MagicalDialog/dialogs/`, together with every dialog it opens, run `/magicaldialog reload`, and open it with `/magicaldialog open <id>`. List the command of every clickable item so that they can check them. Do not install it on a server yourself unless asked.

## Sizes

- All positions are in **GUI pixels** from the top left of the canvas. An image needs `scale` times as many real pixels: at `scale` 4, a 100x50 area needs a 400x200 PNG.
- Pixel art may be smaller by a whole number. A 16x16 PNG placed at 32x32 is enlarged without blur.
- `width` is even. `height` is a multiple of 9 plus 8, such as 152, 197 or 215.
- Up to 460x222 fits at 1080p with the default GUI scale. Going beyond makes the dialog scroll. For Bedrock phones, stay smaller, around 300x197.
- Use `scale` 4 for smooth art. Text in artwork should be at least 8 GUI pixels high.

Artwork is copied into `design.json` so that the web designer can edit it. Players only download the finished layers. A few megabytes for one dialog is normal; avoid many full-canvas hover images.

## How things stack

Always-visible images, then always-visible figures, then all live text, then hover images, then hover figures. Inside each group, later elements are in front.
So an always-visible image can never cover live text or a figure, but a hover image can.

## Artwork text or live text?

| | Text in the PNG | `live` element |
| --- | --- | --- |
| Look | Any font, size and effect | The game's font only, 9px per line |
| Content | Fixed | Player name, counts, placeholders, translations |
| Editing later | Redraw the PNG | Edit in the web designer |

Use live text for prices, dates and anything the server owner will change often.
Its width in the preview is close to the game, but the letter shapes are not.

## Patterns

**Hover description.** Give the item an `id`, then add images with `"hoverOf": "<id>"`: a highlight over the item, and a panel wherever you like. Place the panel's normal state as its own image and cover it with an opaque hover image of the same size. If the panel has ragged edges or a shadow, make the hover image cover all of the normal one, or the normal state shows through.
Hover images cover live text and cannot contain any. If an item has a live price, keep its highlight transparent there.

**Something that moves on hover.** An image with `hoverOf` can play frames; see "Animated image" in [reference.md](reference.md).
The normal image stays visible underneath, so put an opaque hover image of the whole card between it and the animation, or the still picture shows through. Make the last frame lead back into the first. Keep it calm and small: 16 to 24 frames of one item, not of the whole canvas. At `scale` 4 the frames take four times the space of `scale` 2, which is enough for pixel art.

**Character or skin selection.** Use `figure` elements: the game itself draws the skin in 3D and turns it smoothly. For each card, add a still figure that is always shown, an opaque hover image of the whole card, and a second figure with `"spin": true` and the same `hoverOf`:

```json
{ "id": "hero", "type": "image", "src": "card.png", "x": 20, "y": 40, "action": { "type": "command", "value": "skin hero" } },
{ "id": "hero-still", "type": "figure", "src": "hero.png", "x": 29, "y": 44, "w": 70, "h": 112 },
{ "id": "hero-on", "type": "image", "src": "card-on.png", "x": 20, "y": 40, "hoverOf": "hero" },
{ "id": "hero-turn", "type": "figure", "src": "hero.png", "spin": true, "x": 29, "y": 44, "w": 70, "h": 112, "hoverOf": "hero" }
```

Leave out `src` to show the skin of whoever opens the dialog, for example on a profile page. Skin files go to every player, so use ones that the server owner may redistribute.
The preview shows figures standing still, and a gray figure for skins that depend on the player.
`scripts/skin.py` draws a skin as an animated image instead. Use it only for a different angle or size, or to put a picture in front of the skin.

**One image per part.** Export the background, each item, each label or tag, and each button as its own PNG with transparent surroundings. The server owner can then move, replace or remove one part in the web designer. It costs players nothing: images without conditions are merged into one layer when built.
Do not bake items into the background. Put `action` on the item's own image; use a `hotspot` only when the click area should be larger than the picture or cover several images.

**Tabs and pages.** Let the dialog open itself with `"args": { "tab": "weapons" }`, and show each part with `when` comparing `{arg:tab}`. The argument is empty when the dialog is first opened, so let an empty `tab` stand for the first tab: compare with `""`, and pass `"tab": ""` to go back to it. If the tabs share little, make one dialog per tab instead.

**Shop or other list from a plugin.** If the user writes the plugin that has the items, draw one card and repeat it with `lists`; see "Lists filled by a plugin" in [reference.md](reference.md). The plugin fills in names, prices and icons, and handles the clicks. Tell the user the list key, the image set, the `{item:...}` names and the event names that you used. If there is no such plugin, make each item an element of its own instead.

**Different players, different content.** Use `when` with a permission, or compare values. Preview each case with `--permission` and `--set`.

**Confirmation.** Open a second small dialog with `open` before something that cannot be undone.
One confirmation dialog is enough for all items: pass the item with `args`, such as `"args": { "item": "sword", "name": "Iron Sword", "price": "50" }`. The confirmation shows `{arg:name}` and `{arg:price}` as live text, runs `buy {arg:item}`, and picks the picture with `when`. Preview it with `--set arg:item=sword --set arg:name=...`.
The shop then has each price twice, in its live text and in `args`. Tell the user to change both. If the shop's plugin offers the price through PlaceholderAPI, use that instead, so that the shown price is always the real one.

## Quality checks

- Clickable things look clickable and are at least 16x16.
- Every item has a visible hover state. Bedrock players see it while holding a finger down.
- Text is readable against its background at the real size. View `normal.png` scaled to 50%, which is what a player with GUI scale 2 sees.
- Live text is not cut off with a 16-character player name, which is what the preview uses.
- The background is opaque and reaches all four corners. Otherwise the client shows a white outline around the canvas after a click.
- There is a visible way to close the dialog.

## Rights and safety

- The dialog only shows prices and runs commands. It does not charge anyone or check balances. Tell the user if the server's command has to do that.
- Only use fonts and images whose license allows redistribution, because players download them. Tell the user which font you used and its license. For Japanese, look for an SIL Open Font License font such as Noto (`fc-list :lang=ja` lists installed ones). Do not copy Minecraft's own textures, or logos and characters of others.
- `console` actions run with full server rights and are off by default. Use them only when the user asks, and never put `{input:...}` in one.
- `{input:...}` holds whatever a player typed. Do not use it in a command where that could do harm. The same goes for an `{arg:...}` that was filled from an input.

## Changing an existing dialog

`build` stops if the folder already exists, because someone may have edited it in the web designer. Look at the existing `design.json` before you use `--force`. In your own work folder, `--force` is fine.
A dialog that uses only images, live text and hotspots can be given to `dialog.py` directly, even after it was built. A dialog with `box` elements was drawn in the web designer; edit it there, or redraw those parts as images.

## Example

`python3 examples/metro/draw.py out/` draws a metro-map warp menu and writes `out/metro.json`. Read it for the structure of a full design, not for its style.
