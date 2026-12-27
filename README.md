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
- A TCP port (8123 by default) that players and editors can reach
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

`/mdialog` is an alias. Both permissions are given to operators by default.

## What you can place

| Element | How it is drawn |
| --- | --- |
| Panel, text, button, image | Turned into images in your browser, so you can use any font, rounded corners and transparency. |
| Live text | Filled in by the server each time the dialog opens, and drawn with the in-game font. Moves vertically in steps of 9px. |
| Click area | An invisible button. Panels and images can also be clickable. |
| Hover element | A panel, text or image shown only while the player points at another element. |
| Standard inputs and buttons | Vanilla widgets, shown below the canvas. |

You can use these values in live text, tooltips, commands and URLs:

- `{player}` `{uuid}` `{world}` `{online}` `{max}` `{level}` `{health}` `{ping}` `{x}` `{y}` `{z}`
- `{arg:name}`: an argument given when the dialog was opened, by a command, another plugin, or an "Open another dialog" action
- `{input:key}`: the value of a standard input (only in commands of standard buttons)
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

```java
MagicalDialogPlugin dialogs = JavaPlugin.getPlugin(MagicalDialogPlugin.class);
dialogs.openDialog(player, "shop", Map.of("tab", "weapons"));

@EventHandler
void onAction(DialogActionEvent event) { // the "Send an event to plugins" action
    if (event.getAction().equals("buy_sword")) { /* ... */ }
}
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
