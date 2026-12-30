# MagicalDialog

[日本語](README.ja.md)

A Paper plugin and web designer for Minecraft dialogs with images, freely placed text and clickable areas.
Draw a dialog in your browser and press Save. The plugin then builds the resource pack and sends it to players.

![A server menu with six tiles. The Lobby tile is highlighted, and its description is shown on the left.](docs/screenshot.png)

## Why use it

- **No hand-written JSON or font files.** Place panels, text, buttons and images by dragging them.
- **Hover effects anywhere on the canvas.** Point at a tile and its description can appear on the other side of the dialog.
- **Player skins in 3D.** Show the skin of the viewer, of another player, or from a file, and let it turn around smoothly while the player points at it.
- **Animated hover images.** Play any picture frame by frame.
- **Live text.** Show player names, levels, or any PlaceholderAPI value.
- **No client mods.** It uses vanilla dialogs and a server resource pack.
- **Bedrock Edition (experimental).** Players joining through Geyser see the same graphics.

The designer and in-game messages are available in English and Japanese.

## Requirements

- Paper 26.2 or later, and Java 25
- A TCP port (8123 by default) that players and editors can reach. You can also run it [without an open port](#without-an-open-http-port)
- Optional: [PlaceholderAPI](https://placeholderapi.com/) for placeholders, and [Geyser](https://geysermc.org/) for Bedrock players

## Getting started

1. Download the jar from [Releases](https://github.com/f0reachARR/MagicalDialog/releases) and put it in the server's `plugins` folder.
2. Start the server and open TCP port 8123. You can change the port in `plugins/MagicalDialog/config.yml`.
3. Run `/magicaldialog editor` in game and open the link.
4. Choose **From sample**, edit it, and press **Save**. **Show in game** opens it on your screen.

| Command | What it does | Permission |
| --- | --- | --- |
| `/magicaldialog open <id>` | Open a dialog for yourself | `magicaldialog.open` |
| `/magicaldialog open <id> <players> [key=value ...]` | Open a dialog for others, with arguments | `magicaldialog.admin` |
| `/magicaldialog editor` | Get a link to the designer | `magicaldialog.admin` |
| `/magicaldialog list` / `reload` | List dialogs / reload them from disk | `magicaldialog.admin` |
| `/magicaldialog export` | Write the Java resource pack to a file | `magicaldialog.admin` |

`/mdialog` is an alias. Both permissions are given to operators by default.

## What you can place

| Element | How it is drawn |
| --- | --- |
| Panel, text, button, image | Turned into images in your browser, so you can use any font, rounded corners and transparency. |
| Live text | Filled in by the server each time the dialog opens, and drawn with the in-game font. Moves vertically in steps of 9px. |
| Click area | An invisible button. Panels and images can also be clickable. |
| Replaceable image | Picked by another plugin each time the dialog opens, for example an item icon. |
| Hover element | A panel, text or image shown only while the player points at another element. |
| Standard inputs and buttons | Vanilla widgets, shown below the canvas. |

You can use these values in live text, tooltips, commands and URLs:

- `{player}` `{uuid}` `{world}` `{online}` `{max}` `{level}` `{health}` `{ping}` `{x}` `{y}` `{z}`
- `{arg:name}`: an argument given when the dialog was opened, by a command, another plugin, or an "Open another dialog" action
- `{input:key}`: the value of a standard input (only in commands of standard buttons)
- `{item:name}`: a value of the item in a list cell, given by another plugin. See [For developers](#for-developers)
- `%...%`: PlaceholderAPI

Live text and tooltips also support MiniMessage formatting. Legacy `§` codes are not supported.
Elements can be shown only to players with a permission, or only when two values are equal. Combined with `{arg:tab}`, this lets you build tabs.
An action that opens a dialog can pass values to it, so one confirmation dialog can serve every item in a shop.

## Making dialogs with AI

This repository includes a skill that teaches an AI agent to make dialogs for this plugin.
The agent draws the artwork itself, so the style can follow any theme, and checks the result with preview images.
It needs Python with [Pillow](https://pypi.org/project/pillow/), but no running server.

Install it with [GitHub CLI](https://cli.github.com/manual/gh_skill_install) (Claude Code, Codex, Cursor, Gemini CLI and others), then describe the dialog you want.

```sh
gh skill install f0reachARR/MagicalDialog magicaldialog-ui
```

It also works as a Claude Code plugin:

```text
/plugin marketplace add f0reachARR/MagicalDialog
/plugin install magicaldialog-ui@magicaldialog
```

The files are in [`skills/magicaldialog-ui`](skills/magicaldialog-ui/SKILL.md).

The result is a folder for `plugins/MagicalDialog/dialogs`. Put it there and run `/magicaldialog reload`. You can edit it further in the web designer.
Before you do, check the commands in the design, because the AI chose them.

## Before you install

**Network.** The plugin runs its own HTTP server for the designer and the resource pack.
Players' clients download the pack from it.
The plugin does not collect statistics, and it does not contact any other server.

**Designer links.** Anyone with a designer link can change your dialogs.
Links expire after 12 hours by default, or when the server restarts.
The connection is plain HTTP. To edit over the internet, put it behind an HTTPS reverse proxy and set `web.public-url`.

**Commands.** Running commands from the console is off by default. If you turn it on, anyone with a designer link can set up arbitrary console commands.
Clients only send the ID of the element that was clicked, so they cannot choose the command.
However, players decide what `{input:...}` contains, so be careful when you use it in a command.

**Resource packs.** Hover effects and 3D skins replace the vanilla text shader.
They conflict with other packs that do the same. If that happens, set `hover-effects` to `false`. 3D skins are then not shown at all.
If no dialog uses hover effects or 3D skins, the shader is not included.

## Without an open HTTP port

If players cannot reach the built-in HTTP server, give them the Java resource pack in another way.
The plugin writes it to `plugins/MagicalDialog/export/MagicalDialog.zip` and logs its SHA-1. Choose one of these in `config.yml`:

| What you do with the file | Settings |
| --- | --- |
| Upload it to a web host. The plugin sends that URL to players. | `pack.url: "https://example.com/{hash}.zip"` |
| Merge it into your server's own resource pack, or set it in `server.properties`. | `pack.send: false` |

- With these settings, the file is updated whenever the pack changes, which also happens after some plugin updates. Upload or merge it again each time. With `pack.url`, dialogs do not open until you do. With `pack.send: false`, they look broken instead.
- `{hash}` is replaced with the SHA-1. It is optional, but a new name for each version avoids outdated caches.
- When you merge, also merge the `overlays` in `pack.mcmeta`. Hover effects and 3D skins are there.
- Set `web.enabled: false` to open no port at all. The designer is then off. To keep it for yourself, leave it on, set `web.bind: 127.0.0.1` and `web.public-url: http://127.0.0.1:8123`, and connect through an SSH tunnel to port 8123.
- Bedrock players get their pack through Geyser, so nothing changes for them. Only the 3D skins of players need the HTTP server.

## Limitations

- Hover effects work on 26.2, 26.3, 26.4 and 26.4.1 clients. Other versions show the element's tooltip instead.
- Images can only be animated in hover elements. They loop and may start at any frame. On Bedrock Edition they look softer when there are many frames.
- 3D skins are for player skins only, not for other models. Java clients of other versions do not show them. On Bedrock Edition, they turn frame by frame. Skins of players are downloaded from the built-in web server when the dialog opens, and players with a default skin are not shown. The dialog opens without a skin that takes more than 3 seconds to prepare, and shows it the next time. If the server does not know the skin of an offline player, the arms are drawn wide.
- Hover elements cannot contain live text. They are also misplaced while a dialog is scrolled.
- With advanced tooltips (F3+H) on, an item ID appears next to the cursor while hovering.
- Images cannot be placed on top of live text.
- Clicking on the canvas cannot submit standard inputs. Use a standard button for that.
- After a click, the client draws a white outline around the canvas. An opaque background that reaches the corners hides it.
- The warning icon at the top of the screen is part of vanilla and cannot be removed.
- Large dialogs scroll on small screens. The designer can preview common screen sizes.

## Bedrock Edition (experimental)

This works when [Geyser](https://geysermc.org/) runs on the same server, with or without Floodgate. It does not work with Geyser on a proxy.

- Descriptions appear while pointing with a mouse, or while holding a finger on an element. Releasing the finger selects it.
- Live text uses the Bedrock font and the closest of 16 colors.
- Changes to a design appear after the player rejoins. Until then, they see a plain list of buttons.
- Dialogs with standard inputs or standard buttons show no graphics, only those widgets.
- Elements that only have a tooltip show nothing. Use a hover element instead.
- Dialogs are not scaled down, so a large canvas may not fit on a small screen.
- Links and text to copy are sent to the chat.

To turn this off, set `bedrock` to `false` in `config.yml`.

## For developers

Other plugins can add dialogs, fill them with live data and handle clicks.
[`examples/shop`](examples/shop) is a small shop that you can copy from.

```java
MagicalDialog dialogs = MagicalDialog.get();

// At startup: the look and the images. They go into the resource pack.
dialogs.register(this, DialogDesign.fromResources(this, "dialogs/shop"));
dialogs.registerImages(this, "icons", Map.of("sword", swordPng, "apple", applePng));

// Prices, names and stock are read each time the dialog is drawn. The pack does not change.
dialogs.bind(this, "shop", DialogBehavior.builder()
    .args(view -> Map.of("balance", String.valueOf(balance(view.player()))))
    .list("item", ItemList.of(
        view -> shop.itemsFor(view.player()),
        item -> Map.of("id", item.id(), "name", item.name(), "price", String.valueOf(item.price()))
    ).on("buy", (click, item) -> shop.buy(click.player(), item)))
    .build());

dialogs.open(player, "shop").thenAccept(result -> { /* SHOWN, PACK_DECLINED, ... */ });
```

- **Design.** Draw one item in the web designer, add a list under the dialog settings, and choose it under "Repeat in each cell". Then copy the folder from `plugins/MagicalDialog/dialogs` into your jar. You can also build a design in code with `DialogDesign.builder`. If a server owner saves a dialog with the same ID, their look is used with your data.
- **Images.** A "Replaceable image" shows one of the images you registered, such as `{item:id}`. Register them at startup. Later changes make players download the pack again, and Bedrock players have to rejoin. To open a dialog that you registered later, wait for the result of `register`.
- **Lists.** Items that do not fit go to the next page. The actions "Next page" and "Previous page" turn it, and `{page:item}`, `{pages:item}` and `{count:item}` show the page, the number of pages and the number of items.
- **Clicks.** Give an element the action "Send an event to plugins", and handle its name with `on`. The dialog is drawn again afterwards with fresh data. For work that finishes later, call `click.defer()` in the handler to hold the redraw, and `click.refresh()` when it is done. Check the balance again in the handler, because the dialog may be out of date.
- **Threads.** Your functions run on the player's thread, so keep them fast. The methods of the API can be called from any thread.
- `DialogActionEvent` is fired for every such click, including those that a plugin handles.

The API is not in a public Maven repository yet. Run `./gradlew :api:publishToMavenLocal` in this repository, and then:

```kotlin
repositories { mavenLocal() }
dependencies { compileOnly("me.f0reach.magicaldialog:magicaldialog-api:0.2.0") } // the version in gradle.properties
```

```yaml
# paper-plugin.yml. With plugin.yml, use "depend: [MagicalDialog]" instead
dependencies:
  server:
    MagicalDialog:
      load: BEFORE
      required: true
      join-classpath: true
```

To build the plugin, you need Java 25, Node.js and pnpm. Run `./gradlew build`; the jar is written to `plugin/build/libs`.
The project structure, tests, and steps for supporting a new client version are described in the [Japanese README](README.ja.md#開発).

The technique is based on [this article by 0kq](https://qiita.com/0kq/items/d38e0901346579145c7d) (in Japanese), which combines bitmap fonts with negative spacing.

## AI disclosure

Most of this project was written by generative AI (Claude), including the code, this README and the icons in the sample dialog.
A human set the requirements, made the design decisions and tested it in game.

## License

[MIT](LICENSE). Some bundled files have other licenses; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

This is not an official Minecraft product. It is not approved by or associated with Mojang or Microsoft.
