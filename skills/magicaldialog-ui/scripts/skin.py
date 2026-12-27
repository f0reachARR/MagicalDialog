#!/usr/bin/env python3
"""Draw a Minecraft skin PNG as a turning figure, for an animated hover image.

  skin.py steve.png --size 352x448 --frames 24 --out steve-turn.png
  skin.py steve.png --size 352x448 --frames 1  --out steve.png

The frames are stacked from top to bottom on a transparent background. Frame 1 is the same picture
as --frames 1, so use that one for the state without hover.
"""
import argparse
import math
import sys
from pathlib import Path

from PIL import Image

SAMPLES = 4  # drawn larger, then reduced for smooth edges
# name, corner of the base and the outer layer in the skin, center above the ground
HEAD = ("head", (0, 0), (32, 0), (0, 28, 0))
BODY = ("body", (16, 16), (16, 32), (0, 18, 0))
RIGHT_ARM, LEFT_ARM = ("arm", (40, 16), (40, 32), None), ("arm", (32, 48), (48, 48), None)
RIGHT_LEG, LEFT_LEG = ("leg", (0, 16), (0, 32), (-2, 6, 0)), ("leg", (16, 48), (0, 48), (2, 6, 0))
SIZES = {"head": (8, 8, 8), "body": (8, 12, 4), "leg": (4, 12, 4)}
LIGHT = (-0.35, 0.55, 0.76)


def read_skin(path):
    """Return the skin in the 64x64 layout (or a multiple of it), and whether its arms are slim."""
    skin = Image.open(path)
    if skin.format != "PNG":
        sys.exit(f"error: {path} must be a PNG file")
    skin = skin.convert("RGBA")
    if skin.width % 64 or skin.height not in (skin.width, skin.width // 2):
        sys.exit(f"error: {path} is {skin.width}x{skin.height}px. A skin is 64x64px, or 64x32px in the old layout")
    skin, slim = new_layout(skin)
    make_solid(skin)
    return skin, slim


def new_layout(skin):
    """Return an RGBA skin in the square layout, and whether its arms are slim."""
    if skin.height == skin.width:
        return skin, is_slim(skin)
    # Old layout: the left limbs are mirrored from the right ones, and a right half without holes means no hat
    k = skin.width // 64
    out = Image.new("RGBA", (skin.width, skin.width))
    out.paste(skin, (0, 0))
    if skin.getchannel("A").crop((32 * k, 0, 64 * k, 32 * k)).getextrema()[0] >= 128:
        out.paste((0, 0, 0, 0), (32 * k, 0, 64 * k, 16 * k))
    for (sx, sy), (tx, ty) in (((0, 16), (16, 48)), ((40, 16), (32, 48))):
        # source x, target x, y, width, height of each face; the two sides change places
        for fx, gx, fy, w, h in ((4, 4, 0, 4, 4), (8, 8, 0, 4, 4), (0, 8, 4, 4, 12), (4, 4, 4, 4, 12), (8, 0, 4, 4, 12),
                                 (12, 12, 4, 4, 12)):
            face = skin.crop(((sx + fx) * k, (sy + fy) * k, (sx + fx + w) * k, (sy + fy + h) * k))
            out.paste(face.transpose(Image.Transpose.FLIP_LEFT_RIGHT), ((tx + gx) * k, (ty + fy) * k))
    return out, False


def sample_skin():
    """A plain figure that stands for a player whose skin is not known yet."""
    skin = Image.new("RGBA", (64, 64))
    for color, *boxes in (("#c3c8d1", (0, 0, 32, 16), (40, 16, 56, 32), (32, 48, 48, 64)),
                          ("#8791a3", (16, 16, 40, 32)), ("#5d6678", (0, 16, 16, 32), (16, 48, 32, 64)),
                          ("#a9b0bd", (8, 0, 16, 8), (40, 20, 56, 24), (32, 52, 48, 56)),
                          ("#2f3542", (9, 12, 11, 13), (13, 12, 15, 13))):
        for box in boxes:
            skin.paste(color, box)
    return skin


def make_solid(skin):
    """The game ignores transparency in the base layer."""
    k = skin.width // 64
    alpha = skin.getchannel("A")
    for x0, y0, x1, y1 in ((0, 0, 32, 16), (0, 16, 64, 32), (16, 48, 48, 64)):
        alpha.paste(255, (x0 * k, y0 * k, x1 * k, y1 * k))
    skin.putalpha(alpha)


def is_slim(skin):
    """Slim arms leave the last columns of the arm area empty."""
    k = skin.width // 64
    return skin.getchannel("A").crop((54 * k, 20 * k, 56 * k, 32 * k)).getextrema()[1] == 0


def rotate(v, yaw, pitch):
    x, y, z = v
    x, z = x * math.cos(yaw) + z * math.sin(yaw), z * math.cos(yaw) - x * math.sin(yaw)
    return x, y * math.cos(pitch) - z * math.sin(pitch), y * math.sin(pitch) + z * math.cos(pitch)


def draw_box(canvas, skin, corner, size, center, grow, unit, view, inside):
    """Paint the faces that point to the viewer, or with inside=True the far faces seen through holes."""
    k = skin.width // 64
    u, v = corner
    w, h, d = size
    x, y, z = w / 2 + grow, h / 2 + grow, d / 2 + grow
    faces = [  # top left corner, direction to the right, direction down, position in the skin, size, normal
        ((-x, y, z), (1, 0, 0), (0, -1, 0), (u + d, v + d), (w, h), (0, 0, 1)),
        ((x, y, -z), (-1, 0, 0), (0, -1, 0), (u + 2 * d + w, v + d), (w, h), (0, 0, -1)),
        ((-x, y, -z), (0, 0, 1), (0, -1, 0), (u, v + d), (d, h), (-1, 0, 0)),
        ((x, y, z), (0, 0, -1), (0, -1, 0), (u + d + w, v + d), (d, h), (1, 0, 0)),
        ((-x, y, -z), (1, 0, 0), (0, 0, 1), (u + d, v), (w, d), (0, 1, 0)),
        ((-x, -y, -z), (1, 0, 0), (0, 0, 1), (u + d + w, v), (w, d), (0, -1, 0)),
    ]
    for origin, right, down, (fu, fv), (fw, fh), normal in faces:
        n = rotate(normal, *view)
        if (n[2] < 0) != inside or abs(n[2]) < 1e-3:
            continue
        face = skin.crop((fu * k, fv * k, (fu + fw) * k, (fv + fh) * k))
        if not face.getchannel("A").getextrema()[1]:
            continue
        lengths = [2 * abs(sum(a * b for a, b in zip(direction, (x, y, z)))) for direction in (right, down)]
        # Half a sample more on every side, or thin gaps show between neighbouring faces
        margin = 0.5 / unit
        origin = [p - margin * (q + t) for p, q, t in zip(origin, right, down)]
        lengths = [length + 2 * margin for length in lengths]
        o = rotate([a + b for a, b in zip(origin, center)], *view)
        r = [c * unit * lengths[0] / (fw * k) for c in rotate(right, *view)]
        s = [c * unit * lengths[1] / (fh * k) for c in rotate(down, *view)]
        ox, oy = canvas.width / 2 + o[0] * unit, canvas.height / 2 - o[1] * unit
        # screen = (ox, oy) + i * r + j * s, with y pointing down; solve it for the skin pixel (i, j)
        a, b, c, e = r[0], s[0], -r[1], -s[1]
        det = a * e - b * c
        if abs(det) < 1e-9:
            continue
        light = 0.62 + 0.38 * max(0.0, sum(p * q for p, q in zip(n, LIGHT)))
        bands = face.split()
        face = Image.merge("RGBA", [band.point(lambda c, m=light: round(c * m)) for band in bands[:3]] + [bands[3]])
        canvas.alpha_composite(face.transform(canvas.size, Image.Transform.AFFINE, (
            e / det, -b / det, (b * oy - e * ox) / det, -c / det, a / det, (c * ox - a * oy) / det)))


def render(skin, size, yaw, pitch, slim, tall=None):
    """Draw one frame. tall is how many skin pixels fit into the height; by default the figure fills the frame."""
    canvas = Image.new("RGBA", (size[0] * SAMPLES, size[1] * SAMPLES))
    view = (yaw, pitch)
    # Room for every direction, so that the figure does not change size while it turns
    fitted = 33 * math.cos(pitch) + 13 * abs(math.sin(pitch)) + 0.5
    unit = canvas.height / tall if tall else min(canvas.width / 17.5, canvas.height / fitted)
    arm = 3 if slim else 4
    arms = [(*RIGHT_ARM[:3], (-4 - arm / 2, 18, 0)), (*LEFT_ARM[:3], (4 + arm / 2, 18, 0))]
    depth = lambda part: rotate((part[3][0], 0, 0), *view)[2]
    order = [sorted([RIGHT_LEG, LEFT_LEG], key=depth), sorted([BODY, *arms], key=depth), [HEAD]]
    for part in sum(order if pitch >= 0 else order[::-1], []):
        kind, base, outer, center = part
        box = SIZES.get(kind, (arm, 12, 4))
        center = (center[0], center[1] - 16, center[2])
        grow = 0.5 if kind == "head" else 0.25
        draw_box(canvas, skin, outer, box, center, grow, unit, view, True)
        draw_box(canvas, skin, base, box, center, 0, unit, view, False)
        draw_box(canvas, skin, outer, box, center, grow, unit, view, False)
    return canvas.resize(size, Image.Resampling.BOX)


def size_of(text):
    try:
        w, h = (int(n) for n in text.lower().split("x"))
        if 0 < w <= 4096 and 0 < h <= 4096:
            return w, h
    except ValueError:
        pass
    raise argparse.ArgumentTypeError("use WIDTHxHEIGHT in real pixels, such as 352x448")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("skin", type=Path)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--size", type=size_of, required=True, help="one frame in real pixels: GUI size times scale")
    parser.add_argument("--frames", type=int, default=24, help="frames for one full turn, 1 to 64 (default 24)")
    parser.add_argument("--start", type=float, default=-25, help="direction of the first frame in degrees (default -25)")
    parser.add_argument("--pitch", type=float, default=14, help="how far the view looks down, -60 to 60 (default 14)")
    parser.add_argument("--arms", choices=("auto", "slim", "wide"), default="auto")
    args = parser.parse_args()
    if not 1 <= args.frames <= 64:
        parser.error("--frames must be 1 to 64")
    if not -60 <= args.pitch <= 60:
        parser.error("--pitch must be -60 to 60")
    try:
        skin, slim = read_skin(args.skin)
    except OSError as error:
        sys.exit(f"error: cannot read {args.skin} ({error})")
    if args.arms != "auto":
        slim = args.arms == "slim"
    width, height = args.size
    strip = Image.new("RGBA", (width, height * args.frames))
    for i in range(args.frames):
        yaw = math.radians(args.start + 360 * i / args.frames)
        strip.paste(render(skin, args.size, yaw, math.radians(args.pitch), slim), (0, i * height))
    args.out.parent.mkdir(parents=True, exist_ok=True)
    strip.save(args.out)
    print(f"Wrote {args.out}: {args.frames} frames of {width}x{height}px, {'slim' if slim else 'wide'} arms")


if __name__ == "__main__":
    main()
