# Design JSON

Paths in `src` are relative to the JSON file. Unknown fields are errors.

```json
{
  "id": "shop",
  "title": "Shop",
  "width": 300,
  "height": 197,
  "scale": 4,
  "elements": [
    { "id": "bg", "type": "image", "src": "bg.png", "x": 0, "y": 0 },
    { "id": "name", "type": "live", "text": "<gold>{player}</gold>", "x": 12, "y": 13, "w": 120, "h": 9 },
    { "id": "sword", "type": "hotspot", "x": 20, "y": 40, "w": 60, "h": 60,
      "action": { "type": "command", "value": "buy sword", "close": true } },
    { "id": "sword-glow", "type": "image", "src": "glow.png", "x": 20, "y": 40, "hoverOf": "sword" }
  ]
}
```

## Dialog

| Field | Meaning |
| --- | --- |
| `id` | Name used in commands: 1-64 of `a-z 0-9 _ -` |
| `title` | Shown in the narrator and in plain Bedrock forms |
| `width`, `height` | Canvas size. Even; a multiple of 9 plus 8. At most 1024x512 |
| `scale` | Real pixels per GUI pixel, 1 to 4. Default 4 |
| `closeOnEscape` | Default `true` |
| `elements` | Back to front. At most 512 |
| `inputs`, `buttons`, `buttonColumns` | Vanilla widgets below the canvas. See below |

## Elements

Every element has `id`, `type`, `x`, `y`, `w`, `h`. Optional for all: `name` (shown in the web designer), `when`.

**`image`**: `src` is a PNG. `w` and `h` may be left out; they then come from the PNG size and `scale`. Also `opacity` (0 to 1).
An image can have `action`, `tooltip`, or `hoverOf`.

**Animated `image`**: `src` holds the frames stacked from top to bottom, all the same size.

- `frames`: how many there are, up to 64. The image height must be a multiple of it. `w` and `h` are the size of one frame.
- `frameTicks`: how long each frame is shown, in ticks of 1/20 second. From 1 to 20, default 2. Use 1, 2, 4, 5, 10 or 20; Bedrock rounds other speeds.
- Only images with `hoverOf` can move. They loop, and may start at any frame, because the game does not know when the player began to point.

```json
{ "id": "hero-turn", "type": "image", "src": "hero-turn.png", "frames": 24, "frameTicks": 2, "x": 20, "y": 40, "hoverOf": "hero" }
```

**`figure`**: a player skin standing in 3D, drawn by the game.

- `src`: a skin file, 64x64px or 64x32px in the old layout. Or `player`: the name of the player whose skin to use, which may contain values such as `{arg:name}`. With neither, it is the player who opens the dialog.
- `spin`: `true` turns it around, once every 2.4 seconds. Default `false`.
- `w` and `h` are required. The figure is centered and as large as fits; its shape is always 5:8, so use sizes such as 70x112 or 50x80. It is moved inside if it would stick out of the canvas.
- It may have `action`, `tooltip` or `hoverOf`, like an image. At most 32 in a dialog.
- Figures are in front of all images of the same state. On Bedrock, a figure without `src` is not shown if the player uses a default skin. Java clients that do not support hover images show no figures at all, so write the name of the character somewhere.

**`hotspot`**: an invisible area with an `action`, a `tooltip`, or images and figures that point to it with `hoverOf`.
If areas overlap, the later one wins.

**`live`**: text drawn by the game.

- `y` must be 4 plus a multiple of 9: 4, 13, 22, 31, ...
- `h` is 9 per line. Text wraps at `w` and ends with `...` when it runs out of lines.
- `color` (`#rrggbb`), `align` (`left`, `center`, `right`), `shadow` (default `true`).
- Keep it 4px or more away from the left and right edges.
- MiniMessage tags such as `<gold>`, `<#ffc24a>`, `<bold>` and `<br>` work. `§` codes do not.
- It cannot be clicked itself. Put a hotspot over it.

**`hoverOf`** (images and figures only): show this only while the player points at the element with that id.
The target must be an image, figure or hotspot without its own `hoverOf`. Hover images cannot be clicked.

**`tooltip`**: a vanilla tooltip in MiniMessage format. It is replaced by hover images if the element has any, and Bedrock does not show it. Clients that do not support hover images show the tooltip, so give both.

## Lists filled by a plugin

Lists only show something if a plugin on the server fills them through the MagicalDialog API. Without one, all cells stay empty. Needs version 0.2.0 or later.

```json
"lists": [{ "key": "item", "columns": 4, "rows": 2, "dx": 68, "dy": 63 }],
"elements": [
  { "id": "card", "type": "image", "src": "card.png", "x": 10, "y": 25, "list": "item", "action": { "type": "event", "value": "buy" } },
  { "id": "icon", "type": "picture", "set": "icons", "picture": "{item:id}", "x": 34, "y": 28, "w": 16, "h": 16, "list": "item" },
  { "id": "name", "type": "live", "text": "{item:name}", "x": 12, "y": 49, "w": 60, "h": 9, "list": "item" }
]
```

- Draw one cell, the top left one. Every element with `"list": "item"` is repeated in all cells. `dx` and `dy` are the distances between cells. With live text, `dy` must be a multiple of 9.
- Cells without an item are hidden. Items that do not fit go to the next page. Hide the arrows on the first and last page by comparing `{page:item}` with `1` and `{pages:item}`.
- An element with `hoverOf` must be in the same list as its target.
- At most 64 cells. All cells together may have 512 elements and 256 images. Images, `picture` elements and figures together may be 298. Put parts that are always shown together next to each other in the design, and they become one image.

**`picture`**: one of the images that a plugin registered under the name `set`. `picture` names the image. It keeps its proportions, and is drawn in front of all images. It cannot have `hoverOf`.
Preview with `--pictures FOLDER --set item:id=sword`, which shows `sword.png` from that folder in every cell.

## Actions

`{ "type": ..., "value": ..., "close": true }`. `close` closes the dialog after the click. Its default is `false`, so the dialog stays open. It is not needed for `open` and `close`.

| `type` | `value` |
| --- | --- |
| `command` | Command run as the player. The leading `/` is optional |
| `open` | Id of another dialog. It gets the arguments that this dialog was opened with, plus those in `args` |
| `close` | Not used |
| `url` | Link starting with `https://` or `http://` |
| `copy` | Text to copy |
| `event` | Name that another plugin handles |
| `next`, `previous` | Key of a list. Turns its page |
| `console` | Command run by the console. Off by default on servers |

`open` can pass values. The dialog that opens reads them as `{arg:name}`. A name that already exists is replaced.

```json
"action": { "type": "open", "value": "confirm", "args": { "item": "sword", "price": "50", "from": "{arg:page}" } }
```

## Values

These work in live text, tooltips, action values and conditions:

- `{player}` `{uuid}` `{world}` `{online}` `{max}` `{level}` `{health}` `{ping}` `{x}` `{y}` `{z}`
- `{arg:name}`: given by `args` of an `open` action, by `/magicaldialog open shop Steve tab=weapons` (needs admin permission), or by another plugin
- `{item:name}`: value of the item in a list cell, only inside a list. `{page:key}`, `{pages:key}` and `{count:key}` are the page, the number of pages and the number of items of a list, and work everywhere
- `{input:key}`: value of a vanilla input, only in actions of vanilla buttons
- `%name%`: PlaceholderAPI, if installed

## Conditions

```json
"when": { "type": "permission", "left": "group.vip" }
"when": { "type": "equals", "left": "{arg:tab}", "right": "weapons" }
```

`type` is `permission`, `equals` or `notEquals`. A hidden element cannot be clicked. An argument that was not given is an empty string.

Preview other cases with `--permission group.vip` or `--set arg:tab=weapons`.

## Vanilla inputs and buttons

Use these only when the player has to type or choose a value. They appear below the canvas, in the vanilla style.
**A dialog with any of them shows no artwork on Bedrock Edition.** Only vanilla buttons can send input values; clicks on the canvas cannot.

```json
"inputs": [
  { "key": "amount", "type": "number", "label": "Amount", "min": 1, "max": 64, "step": 1, "initial": "1" }
],
"buttons": [
  { "label": "Buy", "action": { "type": "command", "value": "buy sword {input:amount}", "close": true } }
]
```

Input `type`: `text` (`maxLength`, `lines`), `boolean`, `number` (`min`, `max`, `step`), `option` (`options`: a list of strings).
Optional: `width`, `initial`. Buttons also take `width` and `tooltip`.

## Preview options

| Option | Use |
| --- | --- |
| `--set NAME=VALUE` | Sample value, such as `--set player=Alex` |
| `--permission NAME` | Show what players with this permission see |
| `--pictures FOLDER` | Sample PNG files for `picture` elements, by name |
| `--font FILE` | Font for live text. The default has no Japanese and similar scripts; those show as boxes in the preview only |

Animated images show their first frame in `hovers.png`. All frames are in `frames-<id>.png`, and `moving-<id>.gif` plays them.

The green color behind transparent parts stands for the game world.
