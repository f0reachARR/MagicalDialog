#!/usr/bin/env python3
"""Draw the artwork and write metro.json: a warp menu that looks like a metro map.

usage: draw.py <output folder>
"""
import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

OUT = Path(sys.argv[1])
OUT.mkdir(parents=True, exist_ok=True)
SCALE = 4
SMOOTH = 4  # draw larger, then shrink, for smooth curves
W, H = 340, 197
PAPER, INK, GREY = "#f4f2ec", "#1d2433", "#697080"
RED, BLUE, GREEN = "#d8323c", "#1f6fd1", "#1e9a5b"


class Art:
    """A canvas measured in GUI pixels."""

    def __init__(self, w, h, fill="#00000000"):
        self.k = SCALE * SMOOTH
        self.image = Image.new("RGBA", (w * self.k, h * self.k), fill)
        self.draw = ImageDraw.Draw(self.image)

    def rect(self, x, y, w, h, fill, radius=0):
        k = self.k
        self.draw.rounded_rectangle((x * k, y * k, (x + w) * k - 1, (y + h) * k - 1), radius * k, fill)

    def dot(self, x, y, r, fill):
        self.draw.ellipse([v * self.k for v in (x - r, y - r, x + r, y + r)], fill)

    def track(self, points, fill, width=6):
        self.draw.line([(x * self.k, y * self.k) for x, y in points], fill, width * self.k)
        for x, y in points:
            self.dot(x, y, width / 2, fill)

    def text(self, x, y, text, size, fill, anchor="ls"):
        self.draw.text((x * self.k, y * self.k), text, fill, ImageFont.load_default(size * self.k), anchor,
                       spacing=size * self.k * 0.35)

    def save(self, name):
        size = (self.image.width // SMOOTH, self.image.height // SMOOTH)
        self.image.resize(size, Image.Resampling.LANCZOS).save(OUT / name)


STATIONS = [
    # id, name, x, y, line name, color, command, description
    ("lobby", "Lobby", 36, 78, "Red line", RED, "spawn", "The main plaza.\nNews and daily\nrewards are here."),
    ("market", "Market", 114, 78, "All lines", INK, "warp market", "Buy and sell with\nother players.\nChange here for\nevery line."),
    ("arena", "Arena", 192, 78, "Red line", RED, "warp arena", "Fight other players.\nYou keep your items\nwhen you lose."),
    ("mines", "Mines", 36, 148, "Blue line", BLUE, "warp mines", "Ores and stone.\nThe world resets\nevery Monday."),
    ("harbor", "Harbor", 192, 148, "Green line", GREEN, "warp harbor", "Fishing spots and\nboats to the\nouter islands."),
]

board = Art(W, H, PAPER)
board.rect(0, 0, W, 28, INK)
board.track([(12, 19), (17, 19), (26, 10), (31, 10)], RED, 4)
board.dot(12, 19, 4, "#ffffff")
board.dot(31, 10, 4, "#ffffff")
board.text(42, 19, "Server Metro", 14, "#ffffff")
board.track([(24, 78), (204, 78)], RED)
board.track([(24, 148), (72, 148), (111, 109), (111, 78)], BLUE)
board.track([(204, 148), (156, 148), (117, 109), (117, 78)], GREEN)
board.rect(228, 28, 112, 169, "#e6e3da")
board.save("board.png")

# Everything that someone may want to move or replace is an image of its own
guide = Art(112, 140)
guide.text(10, 30, "Where to?", 13, INK)
guide.rect(10, 36, 24, 2, INK)
guide.text(10, 52, "Point at a station\nto see what is there.", 8, GREY)
guide.save("guide.png")
close = Art(92, 17)
close.rect(0, 0, 92, 17, INK, 3)
close.text(46, 11.5, "Stay here", 8, "#ffffff", "ms")
close.save("close.png")

elements = [
    {"id": "board", "type": "image", "src": "board.png", "x": 0, "y": 0},
    {"id": "online", "type": "live", "text": "{online} riding now", "x": 228, "y": 13, "w": 104, "h": 9,
     "align": "right", "color": "#ffffff", "shadow": False},
    {"id": "player", "type": "live", "text": "Ticket: {player}", "x": 12, "y": 175, "w": 200, "h": 9,
     "color": GREY, "shadow": False},
    {"id": "guide", "type": "image", "src": "guide.png", "x": 228, "y": 28},
    {"id": "close", "type": "image", "src": "close.png", "x": 238, "y": 172, "action": {"type": "close"}},
]
for key, name, x, y, line, color, command, text in STATIONS:
    wide = 5 if key == "market" else 0
    station = Art(56, 36)
    station.rect(22 - wide, 18, 12 + 2 * wide, 12, INK, 6)
    station.rect(24.5 - wide, 20.5, 7 + 2 * wide, 7, "#ffffff", 3.5)
    station.text(28, 12, name, 9, INK, "ms")
    station.save(f"station-{key}.png")
    elements.append({"id": key, "type": "image", "name": name, "src": f"station-{key}.png", "x": x - 28, "y": y - 24,
                     "action": {"type": "command", "value": command, "close": True}})
    ring = Art(32, 22)
    ring.rect(16 - 10 - wide, 1, 20 + 2 * wide, 20, "#ffb81c", 10)
    ring.rect(16 - 6 - wide, 5, 12 + 2 * wide, 12, "#ffffff", 6)
    ring.rect(16 - 3.5 - wide, 7.5, 7 + 2 * wide, 7, color, 3.5)
    ring.save(f"ring-{key}.png")
    info = Art(112, 140, "#ffffff")
    info.rect(0, 0, 112, 40, color)
    info.text(10, 16, line, 7, "#ffffff")
    info.text(10, 32, name, 15, "#ffffff")
    info.text(10, 56, text, 8.5, INK)
    info.save(f"info-{key}.png")
    elements += [
        {"id": f"ring-{key}", "type": "image", "src": f"ring-{key}.png", "x": x - 16, "y": y - 11, "hoverOf": key},
        {"id": f"info-{key}", "type": "image", "src": f"info-{key}.png", "x": 228, "y": 28, "hoverOf": key},
    ]

design = {"id": "metro", "title": "Server Metro", "width": W, "height": H, "scale": SCALE, "elements": elements}
(OUT / "metro.json").write_text(json.dumps(design, indent=2), encoding="utf-8")
