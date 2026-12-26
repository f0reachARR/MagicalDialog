#!/usr/bin/env python3
"""バニラフォントの文字送り幅の表を生成する。

usage: gen_widths.py <client.jar> <unifont.json> <unifont.zip> <unifont_jp.zip> <output>

出力は 1 行 1 範囲で「開始 終了 送り幅の2倍 b|u」。
b はビットマップフォント（太字で +1px）、u は Unifont（太字で +0.5px）。
"""
import io
import json
import sys
import zipfile

from PIL import Image


def bitmap_widths(jar, out):
    font = json.loads(jar.read("assets/minecraft/font/include/default.json"))
    for provider in font["providers"]:
        if provider["type"] != "bitmap":
            raise SystemExit(f"unexpected provider {provider['type']}")
        name = provider["file"].removeprefix("minecraft:")
        image = Image.open(io.BytesIO(jar.read(f"assets/minecraft/textures/{name}"))).convert("RGBA")
        alpha = image.getchannel("A").load()
        rows = provider["chars"]
        gw, gh = image.width // len(rows[0]), image.height // len(rows)
        scale = provider.get("height", 8) / gh
        for ry, row in enumerate(rows):
            for rx, char in enumerate(row):
                if char == "\0":
                    continue
                used = 0
                for x in range(gw - 1, -1, -1):
                    if any(alpha[rx * gw + x, ry * gh + y] for y in range(gh)):
                        used = x + 1
                        break
                # プロバイダーは先に書かれたものが優先される
                out.setdefault(ord(char), (2 * (int(0.5 + used * scale) + 1), "b"))


def unihex_widths(definition, archives, out):
    for provider in definition["providers"]:
        archive = archives[provider["hex_file"].rsplit("/", 1)[1]]
        overrides = [(ord(o["from"]), ord(o["to"]), o["left"], o["right"]) for o in provider["size_overrides"]]
        for name in archive.namelist():
            if not name.endswith(".hex"):
                continue
            for line in archive.read(name).decode().splitlines():
                cp, _, bits = line.partition(":")
                cp = int(cp, 16)
                span = next(((l, r) for a, b, l, r in overrides if a <= cp <= b), None)
                if span is None:
                    digits = len(bits) // 16
                    mask = 0
                    for i in range(16):
                        mask |= int(bits[i * digits:(i + 1) * digits], 16)
                    width = digits * 4
                    if mask:
                        span = (width - mask.bit_length(), width - 1 - ((mask & -mask).bit_length() - 1))
                    else:
                        span = (0, width)  # バニラは空グリフの右端を幅そのものにしている
                out.setdefault(cp, (span[1] - span[0] + 1 + 2, "u"))


def main():
    jar_path, unifont_json, unifont, unifont_jp, output = sys.argv[1:]
    # 空白は include/space の定義
    out = {0x20: (8, "b"), 0x200C: (0, "b")}
    bitmap_widths(zipfile.ZipFile(jar_path), out)
    archives = {"unifont.zip": zipfile.ZipFile(unifont), "unifont_jp.zip": zipfile.ZipFile(unifont_jp)}
    with open(unifont_json) as f:
        unihex_widths(json.load(f), archives, out)
    lines, start, prev = [], None, None
    for cp in sorted(out):
        if start is not None and cp == prev + 1 and out[cp] == out[prev]:
            prev = cp
            continue
        if start is not None:
            lines.append((start, prev, *out[prev]))
        start = prev = cp
    lines.append((start, prev, *out[prev]))
    with open(output, "w") as f:
        f.writelines(f"{a:x} {b:x} {w} {k}\n" for a, b, w, k in lines)
    print(len(out), "glyphs,", len(lines), "ranges")


if __name__ == "__main__":
    main()
