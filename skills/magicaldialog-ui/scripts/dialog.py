#!/usr/bin/env python3
"""Check, preview and package a MagicalDialog design made of PNG artwork.

  dialog.py preview menu.json --out preview/
  dialog.py build   menu.json --out dialogs/

This script never draws artwork. It only places the PNG files named in the design.
"""
import argparse
import base64
import io
import functools
import json
import math
import re
import shutil
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFont

import skin as figures

PADDING, ROW = 4, 9
VISIBLE_ALPHA = 26  # the game does not draw pixels below this
MAX_FRAMES, MAX_FRAME_TICKS, MAX_STRIP_HEIGHT, MAX_LAYER_PIXELS = 64, 20, 32767, 2 * 4096 * 2048
MAX_FIGURES = 32
MAX_CELLS, MAX_LAYERS, MAX_PICTURE, MAX_PICTURES = 64, 256, 256, 298
GLYPH_WIDTHS = {}  # ASCII advance in GUI pixels; everything else is 6 unless full width
for chars, width in [("!',.:;i|", 2), ("`l", 3), ('"()*I[]t{} ', 4), ("<>fk", 5), ("@~", 7)]:
    GLYPH_WIDTHS.update(dict.fromkeys(chars, width))

TOP = {"format", "id", "title", "width", "height", "scale", "closeOnEscape", "elements", "inputs", "buttons",
       "buttonColumns", "layers", "lists", "images", "fonts"}
ELEMENT = {"id", "type", "name", "x", "y", "w", "h", "locked", "opacity", "text", "color", "align", "shadow", "src",
           "fit", "pixelated", "frames", "frameTicks", "action", "tooltip", "when", "hoverOf", "player", "spin",
           "skin", "list", "set", "picture"}
LIST = {"key", "columns", "rows", "dx", "dy"}
ACTIONS = {"none": False, "command": True, "console": True, "open": True, "close": False, "url": True, "copy": True,
           "event": True, "next": True, "previous": True}
INPUT = {"type": "text", "label": "", "width": 200, "initial": "", "maxLength": 32, "lines": 1, "min": 0, "max": 10,
         "step": 1, "options": []}
SAMPLES = {"player": "Player_Name_1234", "uuid": "00000000-0000-0000-0000-000000000000", "world": "world",
           "online": "24", "max": "100", "level": "30", "health": "20", "ping": "48", "x": "-128", "y": "64", "z": "512"}
LIST_SAMPLES = {"page": "1", "pages": "3", "count": "30"}  # a list on the first of three pages
TOKEN = re.compile(r"\{([a-zA-Z_]+(?::[^{}]+)?)\}")


class Problem(Exception):
    pass


def require(ok, message):
    if not ok:
        raise Problem(message)


def known(value, allowed, where):
    require(isinstance(value, dict), f"{where}: must be an object")
    extra = sorted(set(value) - set(allowed))
    require(not extra, f"{where}: unknown field {', '.join(extra)}")


def integer(value, where):
    require(type(value) is int, f"{where}: must be a whole number of GUI pixels")
    return value


def check_action(action, where):
    known(action, {"type", "value", "close", "args"}, f"{where} action")
    kind, value = action.get("type"), action.get("value", "")
    require(kind in ACTIONS, f"{where}: action type must be one of {', '.join(ACTIONS)}")
    require(not ACTIONS[kind] or str(value).strip(), f"{where}: action '{kind}' needs a value")
    require(kind != "open" or re.fullmatch(r"[a-z0-9_-]{1,64}", value), f"{where}: 'open' needs a dialog id")
    require(kind != "url" or re.match(r"https?://", value), f"{where}: 'url' must start with https:// or http://")
    checked = {"type": kind, "value": value, "close": bool(action.get("close", False))}
    if "args" in action:
        args = action["args"]
        require(kind == "open", f"{where}: only 'open' can pass args")
        require(isinstance(args, dict) and all(re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9_-]{0,63}", k) for k in args),
                f"{where}: args must be an object. Names may contain a-z, A-Z, 0-9, _ and -")
        require(all(isinstance(v, str) or type(v) is int for v in args.values()), f"{where}: args must be text")
        checked["args"] = {k: str(v) for k, v in args.items()}
    return checked


def check_lists(d):
    lists = {}
    for index, source in enumerate(d["lists"]):
        known(source, LIST, f"list {index}")
        where = f"list {source.get('key', index)}"
        require(re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9_-]{0,63}", str(source.get("key", ""))), f"{where}: bad key")
        require(source["key"] not in lists, f"{where}: the key is used twice")
        columns, rows, dx, dy = (integer(source.get(k), f"{where} {k}") for k in ("columns", "rows", "dx", "dy"))
        require(columns >= 1 and rows >= 1 and columns * rows <= MAX_CELLS, f"{where}: use 1 to {MAX_CELLS} cells")
        require(0 <= dx <= 1024 and 0 <= dy <= 1024 and (columns == 1 or dx) and (rows == 1 or dy),
                f"{where}: dx and dy must be the distance between two cells")
        lists[source["key"]] = source
    return lists


def cells(d, e):
    """Offsets of every place where an element is drawn. The same for all elements of a list."""
    for source in d["lists"]:
        if source["key"] == e.get("list"):
            return [(column * source["dx"], row * source["dy"])
                    for row in range(source["rows"]) for column in range(source["columns"])]
    return [(0, 0)]


def expand(d):
    """The design with every cell of its lists written out, as the player sees it when all cells are filled."""
    return {**d, "elements": [{**e, "art": e["id"], "id": f"{e['id']}~{i}" if e.get("list") else e["id"],
                               "x": e["x"] + dx, "y": e["y"] + dy,
                               **({"hoverOf": f"{e['hoverOf']}~{i}"} if e.get("list") and "hoverOf" in e else {})}
                              for e in d["elements"] for i, (dx, dy) in enumerate(cells(d, e))]}


def load_image(e, design, folder, where):
    src = e.get("src")
    require(src, f"{where}: an image needs src")
    embedded = design.get("images", {}).get(src)
    try:
        data = base64.b64decode(embedded.split(",", 1)[1]) if embedded else (folder / src).read_bytes()
        image = Image.open(io.BytesIO(data))
        image.load()
    except (OSError, ValueError, IndexError) as error:
        raise Problem(f"{where}: cannot read image {src} ({error})") from None
    require(image.format == "PNG", f"{where}: {src} must be a PNG file")
    return data, image.convert("RGBA")


def figure_frame(d, e):
    """Where the game draws a figure: 8:5, as large as fits, centered in the element and inside the canvas."""
    steps = max(1, min(min(e["h"], d["height"]) // 8, min(e["w"], d["width"]) // 5))
    w, h = steps * 5, steps * 8
    return (min(max(e["x"] + (e["w"] - w) // 2, 0), d["width"] - w),
            min(max(e["y"] + (e["h"] - h) // 2, 0), d["height"] - h), w, h)


def load_figure(e, d, folder, where):
    """Return the embedded skin file, or None if the skin depends on the player."""
    require("src" not in e or "player" not in e, f"{where}: give src or player, not both")
    require(isinstance(e.get("player", ""), str), f"{where}: player must be a name")
    require(type(e.get("spin", False)) is bool, f"{where}: spin must be true or false")
    if "src" not in e:
        return None
    data, image = load_image(e, d, folder, where)
    require(image.width == 64 and image.height in (32, 64),
            f"{where}: {e['src']} is {image.width}x{image.height}px, but a skin is 64x64px, or 64x32px in the old layout")
    return data


@functools.lru_cache(maxsize=None)
def draw_figure(data, size):
    """Drawing takes a while, and still and turning figures often share the same picture."""
    skin, slim = figures.sample_skin(), False
    if data:
        skin, slim = figures.new_layout(Image.open(io.BytesIO(data)).convert("RGBA"))
        skin = skin.copy()
        figures.make_solid(skin)
    return figures.render(skin, size, math.radians(-25), math.radians(14), slim, 36)


def check_animation(e, where):
    """Return the number of frames, after checking everything about them that does not need the image."""
    frames, ticks = e.get("frames", 1), e.get("frameTicks", 2)
    require(type(frames) is int and 1 <= frames <= MAX_FRAMES, f"{where}: frames must be 1 to {MAX_FRAMES}")
    require(type(ticks) is int and 1 <= ticks <= MAX_FRAME_TICKS,
            f"{where}: frameTicks must be 1 to {MAX_FRAME_TICKS}")
    require(frames == 1 or "hoverOf" in e, f"{where}: only images with hoverOf can be animated")
    return frames


def load(path):
    """Read a design and return (design, artwork by element id and frame, warnings)."""
    try:
        d = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, ValueError) as error:
        raise Problem(f"{path}: {error}") from None
    known(d, TOP, "design")
    d = {"format": 1, "title": d.get("id"), "scale": 4, "closeOnEscape": True, "elements": [], "inputs": [],
         "buttons": [], "buttonColumns": 2, "lists": [], **d}
    require(d["format"] == 1, "format must be 1")
    require(re.fullmatch(r"[a-z0-9_-]{1,64}", str(d.get("id", ""))), "id: use 1-64 of a-z, 0-9, _ and -")
    width, height, scale = (integer(d.get(k), k) for k in ("width", "height", "scale"))
    require(40 <= width <= 1024 and width % 2 == 0, "width must be an even number from 40 to 1024")
    fixed = min(56, max(2, round((height - 8) / ROW))) * ROW + 8
    require(height == fixed, f"height must be a multiple of 9 plus 8, from 26 to 512 (nearest: {fixed})")
    require(1 <= scale <= 4, "scale must be 1 to 4")
    require(len(d["elements"]) <= 512, "at most 512 elements are allowed")

    lists = check_lists(d)
    warnings, art, images, elements, ids = [], {}, {}, [], set()
    for index, source in enumerate(d["elements"]):
        where = f"element {source.get('id', index) if isinstance(source, dict) else index}"
        kind = source.get("type") if isinstance(source, dict) else None
        require(kind != "box", f"{where}: 'box' is drawn by the web designer. Draw it as a PNG and use type 'image'")
        known(source, ELEMENT, where)
        require(kind in ("image", "live", "figure", "picture", "hotspot"),
                f"{where}: type must be image, live, figure, picture or hotspot")
        e = {"name": source.get("id"), **source}
        require(re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9_-]{0,63}", str(e.get("id", ""))), f"{where}: bad id")
        require(e["id"] not in ids, f"{where}: the id is used twice")
        ids.add(e["id"])
        if kind == "image":
            data, image = load_image(e, d, path.parent, where)
            frames = check_animation(e, where)
            require(image.height % frames == 0,
                    f"{where}: {e['src']} is {image.height}px high, which cannot be divided into {frames} frames")
            strip, image = image, image.crop((0, 0, image.width, image.height // frames))
            for key, pixels in (("w", image.width), ("h", image.height)):
                if key not in e:
                    require(pixels % scale == 0, f"{where}: the image is {image.width}x{image.height}px, "
                            f"but its size must be a multiple of scale ({scale})")
                    e[key] = pixels // scale
        for key in "xywh":
            integer(e.get(key), f"{where} {key}")
        require(0 < e["w"] <= 2048 and 0 < e["h"] <= 2048, f"{where}: w and h must be 1 to 2048")
        if kind == "image":
            target = (e["w"] * scale, e["h"] * scale)
            factor = target[0] // image.width
            require(factor > 0 and (image.width * factor, image.height * factor) == target,
                    f"{where}: {e['src']} is {image.width}x{image.height}px, but {e['w']}x{e['h']} at scale {scale} "
                    f"needs {target[0]}x{target[1]}px, or that size divided by a whole number")
            require(frames == 1 or target[1] * frames <= MAX_STRIP_HEIGHT
                    and target[0] * target[1] * frames <= MAX_LAYER_PIXELS,
                    f"{where}: the animation is too large. Use fewer frames, a smaller image or a lower scale")
            for i in range(frames):
                frame = strip.crop((0, i * image.height, image.width, (i + 1) * image.height))
                frame = frame.resize(target, Image.Resampling.NEAREST)
                if e.get("opacity", 1) != 1:
                    frame.putalpha(frame.getchannel("A").point(lambda a, o=e["opacity"]: round(a * o)))
                art[e["id"], i] = frame
            images[e["src"]] = "data:image/png;base64," + base64.b64encode(data).decode()
            e.update(fit="stretch", pixelated=True)
        if kind == "figure":
            data = art[e["id"], "skin"] = load_figure(e, d, path.parent, where)
            if data:
                images[e["src"]] = "data:image/png;base64," + base64.b64encode(data).decode()
        if kind == "picture":
            require(re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9_-]{0,63}", str(e.get("set", ""))),
                    f"{where}: a picture needs set, the name of the images that a plugin registers")
            require(str(e.get("picture", "")).strip(), f"{where}: a picture needs picture, such as {{item:id}}")
            require(e["w"] <= MAX_PICTURE and e["h"] <= MAX_PICTURE, f"{where}: at most {MAX_PICTURE}x{MAX_PICTURE}")
            require("hoverOf" not in e, f"{where}: only images and figures can be shown on hover")
        require("list" not in e or e["list"] in lists, f"{where}: there is no list named {e.get('list')}")
        if kind == "live":
            require(str(e.get("text", "")).strip(), f"{where}: a live text needs text")
            row = round((e["y"] - PADDING) / ROW) * ROW + PADDING
            require(e["y"] == row, f"{where}: y of a live text must be 4 plus a multiple of 9 (nearest: {row})")
            require(re.fullmatch(r"#[0-9a-fA-F]{6}", e.setdefault("color", "#ffffff")), f"{where}: color must be #rrggbb")
            require(e.setdefault("align", "left") in ("left", "center", "right"), f"{where}: bad align")
            e.setdefault("shadow", True)
            require("hoverOf" not in e, f"{where}: only images and figures can be shown on hover")
            require("action" not in e and "tooltip" not in e, f"{where}: put a hotspot over the text instead")
        for key in ("text", "tooltip", "player"):
            require("§" not in str(e.get(key, "")), f"{where}: § codes do not work. Use MiniMessage tags")
        if "action" in e:
            e["action"] = check_action(e["action"], where)
            require(e["action"]["type"] not in ("next", "previous") or e["action"]["value"] in lists,
                    f"{where}: there is no list named {e['action']['value']}")
        if "when" in e:
            known(e["when"], {"type", "left", "right"}, f"{where} when")
            require(e["when"].get("type") in ("permission", "equals", "notEquals"), f"{where}: bad condition type")
            e["when"] = {"left": "", "right": "", **e["when"]}
        dx, dy = cells(d, e)[-1]
        outside = e["x"] < 0 or e["y"] < 0 or e["x"] + e["w"] + dx > width or e["y"] + e["h"] + dy > height
        require(not outside or kind != "picture" and not (e.get("list") and kind == "image"),
                f"{where}: part of it is outside the canvas")
        grid = lists.get(e.get("list"), {})
        require(kind != "live" or grid.get("rows", 1) == 1 or grid["dy"] % ROW == 0, f"{where}: dy of a list with live text must be a multiple of {ROW}")
        if outside:
            warnings.append(f"{where}: part of it is outside the canvas and will be "
                            + ("moved inside" if kind == "figure" else "cut off"))
        elements.append(e)

    by_id = {e["id"]: e for e in elements}
    for e in elements:
        if "hoverOf" in e:
            target = by_id.get(e["hoverOf"])
            require(target and target["type"] != "live" and "hoverOf" not in target,
                    f"element {e['id']}: hoverOf must name an image, figure or hotspot that is always shown")
            require("action" not in e and "tooltip" not in e, f"element {e['id']}: a hover image cannot be clicked")
            require(target.get("list") == e.get("list"), f"element {e['id']}: hoverOf must name an element of the same list")

    require(sum(len(cells(d, e)) for e in elements) <= 512, "at most 512 elements are allowed, counting every cell of a list")
    require(sum(len(cells(d, e)) for e in elements if e["type"] == "figure") <= MAX_FIGURES, f"at most {MAX_FIGURES} figures are allowed")
    require(len(d["inputs"]) <= 64 and len(d["buttons"]) <= 64, "at most 64 inputs and 64 buttons are allowed")
    inputs, keys = [], set()
    for index, source in enumerate(d["inputs"]):
        known(source, {"key", *INPUT}, f"input {index}")
        i = {**INPUT, **source}
        where = f"input {i.get('key', index)}"
        require(re.fullmatch(r"[A-Za-z][A-Za-z0-9_]{0,63}", str(i.get("key", ""))), f"{where}: bad key")
        require(i["key"] not in keys, f"{where}: the key is used twice")
        keys.add(i["key"])
        require(i["type"] in ("text", "boolean", "number", "option"), f"{where}: bad type")
        require(i["type"] != "option" or i["options"] and len(set(i["options"])) == len(i["options"]),
                f"{where}: options must be a list without duplicates")
        require(i["type"] != "number" or i["min"] < i["max"], f"{where}: min must be less than max")
        require(i["type"] != "text" or len(i["initial"]) <= i["maxLength"], f"{where}: initial is longer than maxLength")
        inputs.append(i)
    buttons = []
    for index, source in enumerate(d["buttons"]):
        known(source, {"label", "tooltip", "width", "action"}, f"button {index}")
        b = {"label": "", "tooltip": "", "width": 150, "action": {"type": "none"}, **source}
        b["action"] = check_action(b["action"], f"button {index}")
        buttons.append(b)

    d.update(elements=elements, inputs=inputs, buttons=buttons, images=images, fonts={}, layers=[])
    if width > 460 or height > 222:
        warnings.append("the canvas is larger than 460x222, so it is cut off or scrolls at 1080p with GUI scale Auto")
    if inputs or buttons:
        warnings.append("inputs and buttons hide all artwork on Bedrock Edition")
    texts = [(f"element {e['id']}", v) for e in elements
             for v in (e.get("text"), e.get("tooltip"), e.get("player"), e.get("picture"), e.get("action", {}).get("value"), *e.get("when", {}).values())]
    texts += [(f"button {i}", v) for i, b in enumerate(buttons) for v in (b["label"], b["tooltip"], b["action"]["value"])]
    actions = [x["action"] for x in elements + buttons if "action" in x]
    texts += [("args of an action", v) for a in actions for v in a.get("args", {}).values()]
    for where, text in texts:
        for name in TOKEN.findall(text or ""):
            if name not in SAMPLES and not name.startswith(("arg:", "input:", "item:", "page:", "pages:", "count:")):
                warnings.append(f"{where}: {{{name}}} is not a known value and will be shown as it is")
    always = paste(d, art, [e for e in elements if e["type"] == "image" and "when" not in e and "hoverOf" not in e
                            and "list" not in e])
    right, bottom = always.width - 1, always.height - 1
    if min(always.getpixel(p)[3] for p in ((0, 0), (right, 0), (0, bottom), (right, bottom))) < 255:
        warnings.append("the background is not opaque in all corners, so a white outline appears after a click")
    clickable = [e for e in elements if e.get("action", {}).get("type", "none") != "none"]
    if not clickable and not buttons:
        warnings.append("nothing can be clicked")
    for e in clickable:
        if min(e["w"], e["h"]) < 16:
            warnings.append(f"element {e['id']}: the click area is only {e['w']}x{e['h']}, which is hard to hit")
    return d, art, warnings


def triggers(d):
    return list(dict.fromkeys(e["hoverOf"] for e in d["elements"] if "hoverOf" in e))


def paste(d, art, elements, frame=0):
    """Stack artwork on a transparent canvas. Elements with fewer frames repeat."""
    scale = d["scale"]
    canvas = Image.new("RGBA", (d["width"] * scale, d["height"] * scale))
    for e in elements:
        layer = Image.new("RGBA", canvas.size)
        layer.paste(art[e.get("art", e["id"]), frame % e.get("frames", 1)], (e["x"] * scale, e["y"] * scale))
        canvas = Image.alpha_composite(canvas, layer)
    return canvas


def draw_pictures(canvas, d, elements, viewer, folder):
    """Draw sample files in place of the images that a plugin registers."""
    scale, warnings = d["scale"], []
    for e in elements:
        box = (e["x"] * scale, e["y"] * scale, (e["x"] + e["w"]) * scale - 1, (e["y"] + e["h"]) * scale - 1)
        file = folder and folder / f"{viewer.fill(e['picture'])}.png"
        if not file or not file.is_file():
            ImageDraw.Draw(canvas).rectangle(box, "#ff2bd680", "#ff2bd6")
            warnings.append(f"element {e['art']}: no sample image, so a pink box is drawn. Use --pictures and --set")
            continue
        image = Image.open(file).convert("RGBA")
        ratio = min(e["w"] * scale / image.width, e["h"] * scale / image.height)
        size = (max(1, round(image.width * ratio)), max(1, round(image.height * ratio)))
        image = image.resize(size, Image.Resampling.NEAREST if ratio >= 1 else Image.Resampling.BOX)
        canvas.alpha_composite(image, (box[0] + (e["w"] * scale - size[0]) // 2, box[1] + (e["h"] * scale - size[1]) // 2))
    return list(dict.fromkeys(warnings))


def with_figures(canvas, d, art, elements):
    """Figures are drawn by the game in front of all images of the same state."""
    for e in elements:
        if e["type"] == "figure":
            x, y, w, h = figure_frame(d, e)
            layer = Image.new("RGBA", canvas.size)
            layer.paste(draw_figure(art[e.get("art", e["id"]), "skin"], (w * d["scale"], h * d["scale"])), (x * d["scale"], y * d["scale"]))
            canvas = Image.alpha_composite(canvas, layer)
    return canvas


def add_skins(d, art, baked):
    """Give every skin file a key, once, however many figures use it."""
    keys = {}
    for e in d["elements"]:
        e.pop("skin", None)
        if art.get((e["id"], "skin")):
            if e["src"] not in keys:
                keys[e["src"]] = f"s{len(keys)}"
                baked[keys[e["src"]]] = art[e["id"], "skin"]
            e["skin"] = keys[e["src"]]


def make_layers(d, art):
    """Group images the same way the web designer does: one layer per run without conditions or animation."""
    baked, scale = {}, d["scale"]
    for hover in [None, *triggers(d)]:
        groups = []
        for e in d["elements"]:
            if e["type"] != "image" or e.get("hoverOf") != hover:
                continue
            alone = lambda image: "when" in image or image.get("frames", 1) > 1
            if alone(e) or not groups or alone(groups[-1][0]) or groups[-1][0].get("list") != e.get("list"):
                groups.append([e])
            else:
                groups[-1].append(e)
        for members in groups:
            frames = members[0].get("frames", 1)
            canvas = paste(d, art, members)
            seen = canvas.getchannel("A")
            for i in range(1, frames):
                seen = ImageChops.lighter(seen, paste(d, art, members, i).getchannel("A"))
            box = seen.point(lambda a: 255 if a >= VISIBLE_ALPHA else 0).getbbox()
            if not box:
                continue
            x, y = box[0] // scale, box[1] // scale
            w, h = -(-box[2] // scale) - x, -(-box[3] // scale) - y
            key = f"l{len(baked)}"
            baked[key] = Image.new("RGBA", (w * scale, h * scale * frames))
            for i in range(frames):
                part = (paste(d, art, members, i) if i else canvas).crop((x * scale, y * scale, (x + w) * scale, (y + h) * scale))
                baked[key].paste(part, (0, i * h * scale))
            layer = {"key": key, "x": x, "y": y, "w": w, "h": h}
            # A layer in a list belongs to its cell, so it has to name an element of the list
            if "when" in members[0] or "list" in members[0]:
                layer["element"] = members[0]["id"]
            if hover:
                layer["hover"] = hover
            if frames > 1:
                layer.update(frames=frames, frameTicks=members[0].get("frameTicks", 2))
            d["layers"].append(layer)
    by_id = {e["id"]: e for e in d["elements"]}
    count = sum(len(cells(d, by_id.get(layer.get("element"), {}))) for layer in d["layers"])
    require(count <= MAX_LAYERS, f"too many layers: conditions, lists and hover images may use at most {MAX_LAYERS}")
    count += sum(len(cells(d, e)) for e in d["elements"] if e["type"] in ("figure", "picture"))
    require(count <= MAX_PICTURES, f"too many layers: together with figures and pictures, at most {MAX_PICTURES}")
    return baked


def advance(char):
    code = ord(char)
    if code < 0x7F:
        return GLYPH_WIDTHS.get(char, 6)
    return 9 if code >= 0x2E80 else 6


def text_width(text):
    return sum(map(advance, text))


def wrap(text, width, limit):
    """Return (lines, whether some text did not fit), wrapping like the server."""
    lines = []
    for paragraph in text.split("\n"):
        while True:
            if len(lines) == limit:
                return lines, True
            end = len(paragraph)
            while text_width(paragraph[:end]) > width:
                end -= 1
            if end == len(paragraph):
                lines.append(paragraph)
                break
            if len(lines) == limit - 1 or end == 0:
                while end and text_width(paragraph[:end] + "...") > width:
                    end -= 1
                return lines + [paragraph[:end] + "..."], True
            space = paragraph.rfind(" ", 0, end + 1)
            lines.append(paragraph[:space if space >= 0 else end])
            paragraph = paragraph[space + 1 if space >= 0 else end:]
    return lines, False


class Viewer:
    """Sample player that the preview is made for."""

    def __init__(self, values, permissions):
        self.values = {**SAMPLES, **values}
        self.permissions = permissions

    def fill(self, text):
        # An argument or input that was not given is empty in the game too
        return TOKEN.sub(lambda m: self.values.get(
            m[1], LIST_SAMPLES.get(m[1].split(":")[0], "") if ":" in m[1] else m[0]), text)

    def sees(self, e):
        when = e.get("when")
        if not when:
            return True
        if when["type"] == "permission":
            return when["left"] in self.permissions
        return (self.fill(when["left"]) == self.fill(when["right"])) == (when["type"] == "equals")


def draw_live(canvas, d, viewer, font_path):
    scale, warnings = d["scale"], []
    size = 8 * scale
    font = ImageFont.truetype(font_path, size) if font_path else ImageFont.load_default(size)
    draw = ImageDraw.Draw(canvas)
    for e in d["elements"]:
        if e["type"] != "live" or not viewer.sees(e):
            continue
        left, right = max(PADDING, e["x"]), min(d["width"] - PADDING, e["x"] + e["w"])
        text = re.sub(r"<br>|<newline>", "\n", viewer.fill(e["text"]))
        text = re.sub(r"</?[a-zA-Z_#!][^<>]*>", "", text)
        lines, cut = wrap(text, max(0, right - left), max(1, e["h"] // ROW))
        if cut:
            warnings.append(f"element {e['id']}: the sample text does not fit in {e['w']}x{e['h']}")
        for row, line in enumerate(lines):
            free = right - left - text_width(line)
            x = left + {"left": 0, "center": free // 2, "right": free}[e["align"]]
            y = (e["y"] + row * ROW + 7) * scale
            for char in line:
                at = (x + (advance(char) - 1) / 2) * scale
                if e["shadow"]:
                    draw.text((at + scale, y + scale), char, "#00000099", font, "ms")
                draw.text((at, y), char, e["color"], font, "ms")
                x += advance(char)
    return warnings


def preview(d, art, out, viewer, font_path, pictures=None):
    d = expand(d)
    out.mkdir(parents=True, exist_ok=True)
    scale = d["scale"]
    visible = [e for e in d["elements"] if viewer.sees(e)]
    shown = lambda hover, kind="image": [e for e in visible if e["type"] == kind and e.get("hoverOf") == hover]
    base = Image.new("RGBA", (d["width"] * scale, d["height"] * scale), "#5a6b52")  # stands for the world behind
    base = Image.alpha_composite(base, paste(d, art, shown(None)))
    missing = draw_pictures(base, d, shown(None, "picture"), viewer, pictures)
    base = with_figures(base, d, art, shown(None, "figure"))
    warnings = missing + draw_live(base, d, viewer, font_path)
    if not font_path and any(ord(c) >= 0x2E80 for e in visible if e["type"] == "live" for c in e["text"]):
        warnings.append("live text is drawn as boxes here because the default font lacks its characters. Use --font")
    files = {"normal": base}

    areas = Image.new("RGBA", base.size)
    draw = ImageDraw.Draw(areas)
    label = ImageFont.load_default(6 * scale)
    # The cells of a list look alike, so one of them is enough
    hovers = [t for t in triggers(d) if any(e["id"] == t for e in visible) and t.split("~")[1:] in ([], ["0"])]
    for e in visible:
        action = e.get("action", {}).get("type", "none")
        if "hoverOf" in e or (action == "none" and not e.get("tooltip") and e["id"] not in hovers):
            continue
        x, y = e["x"] * scale, e["y"] * scale
        color = "#ff2bd6" if action != "none" else "#00b7ff"
        draw.rectangle((x, y, x + e["w"] * scale - 1, y + e["h"] * scale - 1), color + "40", color, scale)
        draw.text((x + 2 * scale, y + scale), f"{e['id']}: {action}", "white", label, stroke_width=2, stroke_fill="black")
    files["areas"] = Image.alpha_composite(base, areas)
    for hover in hovers:
        covered = Image.alpha_composite(base, paste(d, art, shown(hover)))
        files[f"hover-{hover}"] = with_figures(covered, d, art, shown(hover, "figure"))
    if hovers:
        columns = min(3, len(hovers))
        cell = (d["width"] * 2 + 8, d["height"] * 2 + 8)
        sheet = Image.new("RGB", (cell[0] * columns, cell[1] * -(-len(hovers) // columns)), "black")
        for i, hover in enumerate(hovers):
            small = files[f"hover-{hover}"].resize((d["width"] * 2, d["height"] * 2), Image.Resampling.LANCZOS)
            sheet.paste(small.convert("RGB"), (i % columns * cell[0] + 4, i // columns * cell[1] + 4))
        files["hovers"] = sheet
    for pattern in ("hover*.png", "frames-*.png", "moving-*.gif"):
        for old in out.glob(pattern):
            old.unlink()
    for hover in hovers:
        for e in shown(hover):
            if e.get("frames", 1) == 1:
                continue
            box = tuple(v * scale for v in (e["x"], e["y"], e["x"] + e["w"], e["y"] + e["h"]))
            views = [with_figures(Image.alpha_composite(base, paste(d, art, shown(hover), i)), d, art,
                                  shown(hover, "figure")).crop(box).convert("RGB") for i in range(e["frames"])]
            columns = min(8, len(views))
            sheet = Image.new("RGB", (box[2] - box[0], box[3] - box[1]), "black")
            sheet = sheet.resize((sheet.width * columns, sheet.height * -(-len(views) // columns)))
            for i, view in enumerate(views):
                sheet.paste(view, (i % columns * view.width, i // columns * view.height))
            sheet.thumbnail((2000, 2000))
            files[f"frames-{e['id']}"] = sheet
            views[0].save(out / f"moving-{e['id']}.gif", save_all=True, append_images=views[1:], loop=0,
                          duration=e.get("frameTicks", 2) * 50)
    for name, image in files.items():
        image.convert("RGB").save(out / f"{name}.png")
    print(f"Wrote {len(files)} images to {out}: {', '.join(files)}")
    return warnings


def build(d, art, out, force):
    target = out / d["id"]
    require(force or not target.exists(), f"{target} already exists. Someone may have edited it in the web designer. "
            "Use --force to replace it")
    baked = make_layers(d, art)
    add_skins(d, art, baked)
    if (target / "baked").exists():
        shutil.rmtree(target / "baked")
    (target / "baked").mkdir(parents=True)
    for key, image in baked.items():
        file = target / "baked" / f"{key}.png"
        # Skins are passed on unchanged; the server converts the old layout
        file.write_bytes(image) if isinstance(image, bytes) else image.save(file)
    (target / "design.json").write_text(json.dumps(d, ensure_ascii=False), encoding="utf-8")
    print(f"Built {target}")
    actions = [x["action"] for x in d["elements"] + d["buttons"] if "action" in x]
    links = sorted({a["value"] for a in actions if a["type"] == "open"} - {d["id"]})
    if links:
        print(f"It opens these dialogs, so install them too: {', '.join(links)}")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest="command", required=True)
    p = commands.add_parser("preview", help="write PNG previews: normal, areas, and one for each hover")
    p.add_argument("--set", action="append", default=[], metavar="NAME=VALUE",
                   help="sample value, for example player=Alex or arg:tab=shop")
    p.add_argument("--permission", action="append", default=[], help="permission the sample player has")
    p.add_argument("--font", help="font file for live text; needed to preview scripts such as Japanese")
    p.add_argument("--pictures", type=Path, help="folder with sample PNG files for the picture elements")
    b = commands.add_parser("build", help="write the folder that goes into plugins/MagicalDialog/dialogs")
    b.add_argument("--force", action="store_true", help="replace an existing folder")
    for command in (p, b):
        command.add_argument("design", type=Path)
        command.add_argument("--out", type=Path, required=True)
    args = parser.parse_args()
    try:
        d, art, warnings = load(args.design)
        if args.command == "preview":
            require(all("=" in s for s in args.set), "--set needs NAME=VALUE")
            viewer = Viewer(dict(s.split("=", 1) for s in args.set), args.permission)
            warnings += preview(d, art, args.out, viewer, args.font, args.pictures)
        else:
            build(d, art, args.out, args.force)
    except Problem as problem:
        sys.exit(f"error: {problem}")
    for warning in warnings:
        print(f"warning: {warning}")


if __name__ == "__main__":
    main()
