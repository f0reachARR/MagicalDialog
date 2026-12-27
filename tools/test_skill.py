#!/usr/bin/env python3
"""AI 用のスクリプト（skills/magicaldialog-ui）のテスト。サーバーとの一致は designer/e2e でも確かめる。"""
import json
import re
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
SKILL = ROOT / "skills/magicaldialog-ui"
sys.dont_write_bytecode = True
sys.path.insert(0, str(SKILL / "scripts"))
import dialog  # noqa: E402


class SkillTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.dir = Path(temp.name)
        Image.new("RGBA", (80, 40), "red").save(self.dir / "a.png")

    def design(self, *elements, **rest):
        path = self.dir / "d.json"
        path.write_text(json.dumps({"id": "d", "width": 100, "height": 98, "elements": elements, **rest}))
        return path

    def run_script(self, *args):
        return subprocess.run([sys.executable, SKILL / "scripts/dialog.py", *args], capture_output=True, text=True)

    def assertProblem(self, text, *elements, **rest):
        with self.assertRaisesRegex(dialog.Problem, text):
            dialog.load(self.design(*elements, **rest))

    def test_文字幅がサーバーの表と一致する(self):
        for line in (ROOT / "core/src/main/resources/font-widths.txt").read_text().splitlines():
            start, end, width, _ = line.split(" ")
            for code in range(max(0x20, int(start, 16)), min(0x7E, int(end, 16)) + 1):
                self.assertEqual(int(width) / 2, dialog.advance(chr(code)), chr(code))
        for char in "あ漢ア。":
            self.assertEqual(9, dialog.advance(char))

    def test_種類の一覧がサーバーと一致する(self):
        source = (ROOT / "core/src/main/java/me/f0reach/magicaldialog/core/design/ActionType.java").read_text()
        actions = re.findall(r'@SerializedName\("(\w+)"\) \w+\((\w+)\)', source)
        self.assertEqual(dialog.ACTIONS, {name: needs == "true" for name, needs in actions})
        types = (ROOT / "designer/src/model/types.ts").read_text()
        design = re.search(r"interface Design \{(.*?)\n\}", types, re.S)[1]
        self.assertEqual(dialog.TOP, set(re.findall(r"^  (\w+)", design, re.M)))
        element = re.search(r"interface DesignElement \{(.*?)\n\}", types, re.S)[1]
        only_box = {"fill", "fill2", "radius", "stroke", "strokeWidth", "bevel", "font", "size", "bold", "valign"}
        self.assertEqual(dialog.ELEMENT | only_box, set(re.findall(r"^  (\w+)\??:", element, re.M)))

    def test_スキンの立体を置ける(self):
        skin = Image.new("RGBA", (64, 32), "blue")
        skin.paste("red", (0, 0, 32, 16))
        skin.save(self.dir / "s.png")
        figure = {"type": "figure", "x": 0, "y": 0, "w": 41, "h": 70}
        path = self.design({**figure, "id": "a", "src": "s.png", "action": {"type": "close"}},
                           {**figure, "id": "b", "src": "s.png", "hoverOf": "a", "spin": True},
                           {**figure, "id": "c", "x": 50}, {**figure, "id": "d", "x": 50, "player": "Steve"})
        d, art, warnings = dialog.load(path)
        self.assertEqual((0, 3, 40, 64), dialog.figure_frame(d, d["elements"][0]))
        built = self.run_script("build", path, "--out", self.dir / "out")
        self.assertEqual(0, built.returncode, built.stderr)
        design = json.loads((self.dir / "out/d/design.json").read_text())
        self.assertEqual(["s0", "s0", None, None], [e.get("skin") for e in design["elements"]])
        # 古い配置の変換はサーバーが行うので、選んだファイルをそのまま渡す
        self.assertEqual((self.dir / "s.png").read_bytes(), (self.dir / "out/d/baked/s0.png").read_bytes())
        self.assertProblem("§", {**figure, "id": "a", "player": "§aSteve"})
        self.assertTrue(any("{playr}" in w for w in dialog.load(self.design({**figure, "id": "a", "player": "{playr}"}))[2]))
        path = self.design({**figure, "id": "a", "src": "s.png"})
        shown = self.run_script("preview", path, "--out", self.dir / "p")
        self.assertEqual(0, shown.returncode, shown.stderr)
        r, g, b = Image.open(self.dir / "p/normal.png").getpixel((20 * 4, 14 * 4))
        self.assertTrue(r > 150 and g < 40 and b < 40, (r, g, b))
        self.assertProblem("64x64", {**figure, "id": "a", "src": "a.png"})
        self.assertProblem("not both", {**figure, "id": "a", "src": "s.png", "player": "x"})

    def test_間違いを理由付きで断る(self):
        image = {"id": "a", "type": "image", "src": "a.png", "x": 0, "y": 0}
        self.assertProblem("nearest: 98", height=100)
        self.assertProblem("Draw it as a PNG", {"id": "a", "type": "box"})
        self.assertProblem("unknown field colour", {**image, "colour": "red"})
        self.assertProblem("needs 120x40px", {**image, "w": 30, "h": 10})
        self.assertProblem("cannot read image", {**image, "src": "none.png"})
        self.assertProblem("used twice", image, image)
        self.assertProblem("hoverOf must name", {**image, "hoverOf": "b"})
        self.assertProblem("nearest: 13", {"id": "t", "type": "live", "text": "x", "x": 4, "y": 14, "w": 9, "h": 9})
        self.assertProblem("needs a value", {**image, "action": {"type": "command"}})

    def test_条件付きの画像は別のレイヤーになり_大きさは描画範囲に合う(self):
        image = {"type": "image", "src": "a.png", "y": 0}
        d, art, _ = dialog.load(self.design(
            {**image, "id": "a", "x": 0}, {**image, "id": "b", "x": 10},
            {**image, "id": "c", "x": 90, "when": {"type": "permission", "left": "vip"}},
            {**image, "id": "e", "x": 5, "hoverOf": "a"}))
        baked = dialog.make_layers(d, art)
        self.assertEqual([
            {"key": "l0", "x": 0, "y": 0, "w": 30, "h": 10},
            {"key": "l1", "x": 90, "y": 0, "w": 10, "h": 10, "element": "c"},
            {"key": "l2", "x": 5, "y": 0, "w": 20, "h": 10, "hover": "a"},
        ], d["layers"])
        self.assertEqual([(120, 40), (40, 40), (80, 40)], [i.size for i in baked.values()])

    def test_見落としやすい点を知らせる(self):
        _, _, warnings = dialog.load(self.design({
            "id": "a", "type": "image", "src": "a.png", "x": 0, "y": 0, "tooltip": "{plyer} {player} {arg:x}",
            "action": {"type": "close"}}))
        text = "\n".join(warnings)
        for part in ("{plyer} is not", "not opaque", "only 20x10"):
            self.assertIn(part, text)
        self.assertEqual(3, len(warnings), text)

    def test_開く先に値を渡せる(self):
        area = {"id": "a", "type": "hotspot", "x": 0, "y": 0, "w": 20, "h": 20}
        action = {"type": "open", "value": "b", "args": {"price": 50, "page": "{arg:page}"}}
        d, _, _ = dialog.load(self.design({**area, "action": action}))
        self.assertEqual({"price": "50", "page": "{arg:page}"}, d["elements"][0]["action"]["args"])
        self.assertProblem("only 'open'", {**area, "action": {"type": "close", "args": {}}})
        self.assertProblem("Names may", {**area, "action": {**action, "args": {"a b": "1"}}})

    def test_小さい絵は整数倍に拡大する(self):
        _, art, _ = dialog.load(self.design({"id": "a", "type": "image", "src": "a.png", "x": 0, "y": 0, "w": 40, "h": 20}))
        self.assertEqual((160, 80), art["a", 0].size)

    def test_一覧の枠と_登録される画像を置ける(self):
        cell = {"list": "item", "x": 4, "y": 4, "w": 20, "h": 10}
        grid = {"key": "item", "columns": 2, "rows": 2, "dx": 40, "dy": 45}
        elements = [
            {"id": "bg", "type": "image", "src": "a.png", "x": 0, "y": 0},
            {**cell, "id": "card", "type": "image", "src": "a.png", "action": {"type": "event", "value": "buy"}},
            {**cell, "id": "glow", "type": "image", "src": "a.png", "hoverOf": "card"},
            {**cell, "id": "icon", "type": "picture", "set": "icons", "picture": "{item:id}"},
            {**cell, "id": "name", "type": "live", "text": "{item:name}"},
            {"id": "next", "type": "hotspot", "x": 80, "y": 80, "w": 16, "h": 16, "action": {"type": "next", "value": "item"}},
        ]
        path = self.design(*elements, lists=[grid])
        built = self.run_script("build", path, "--out", self.dir / "out")
        self.assertEqual(0, built.returncode, built.stderr)
        design = json.loads((self.dir / "out/d/design.json").read_text())
        # 枠の画像は、どの要素の枠かが分かるように分ける
        self.assertEqual([(None, None), ("card", None), ("glow", "card")],
                         [(l.get("element"), l.get("hover")) for l in design["layers"]])
        self.assertEqual([grid], design["lists"])

        Image.new("RGBA", (10, 10), "blue").save(self.dir / "sword.png")
        shown = self.run_script("preview", path, "--out", self.dir / "p", "--pictures", self.dir, "--set", "item:id=sword")
        self.assertEqual(0, shown.returncode, shown.stderr)
        image = Image.open(self.dir / "p/normal.png")
        self.assertEqual([(255, 0, 0), (0, 0, 255)], [image.getpixel(p) for p in ((45 * 4, 50 * 4), (54 * 4, 54 * 4))])
        self.assertIn("pink box", self.run_script("preview", path, "--out", self.dir / "p").stdout)

        wrong = lambda **change: [{**e, **change} if e["id"] == "card" else e for e in elements]
        self.assertProblem("no list named x", *wrong(list="x"), lists=[grid])
        self.assertProblem("no list named x", *wrong(action={"type": "next", "value": "x"}), lists=[grid])
        self.assertProblem("same list", *elements[:2], {**elements[2], "hoverOf": "bg"}, lists=[grid])
        self.assertProblem("outside", *elements, lists=[{**grid, "dx": 90}])
        self.assertProblem("multiple of 9", *elements, lists=[{**grid, "dy": 40}])
        self.assertProblem("distance", *elements, lists=[{**grid, "dx": 0}])
        self.assertProblem("needs set", {k: v for k, v in elements[3].items() if k not in ("set", "list")})

    def test_折り返し(self):
        self.assertEqual((["ab cd", "ef"], False), dialog.wrap("ab cd ef", 30, 3))
        self.assertEqual((["あい", "う"], False), dialog.wrap("あいう", 20, 2))
        self.assertEqual((["ab..."], True), dialog.wrap("abcdef", 20, 1))

    def test_見本を作れて_作ったものからも作り直せる(self):
        subprocess.run([sys.executable, SKILL / "examples/metro/draw.py", self.dir / "art"], check=True)
        first = self.run_script("build", self.dir / "art/metro.json", "--out", self.dir / "one")
        self.assertEqual((0, "", 1), (first.returncode, first.stderr, len(first.stdout.splitlines())))
        built = self.dir / "one/metro/design.json"
        again = self.run_script("build", built, "--out", self.dir / "one")
        self.assertIn("already exists", again.stderr)
        self.assertEqual(0, self.run_script("build", built, "--out", self.dir / "two").returncode)
        self.assertEqual(json.loads(built.read_text()), json.loads((self.dir / "two/metro/design.json").read_text()))
        shown = self.run_script("preview", built, "--out", self.dir / "preview")
        self.assertEqual(0, shown.returncode, shown.stderr)
        self.assertEqual(8, len(list((self.dir / "preview").glob("*.png"))))

    def strip(self, *colors):
        image = Image.new("RGBA", (80, 40 * len(colors)))
        for i, color in enumerate(colors):
            image.paste(color, (i * 4, i * 40, 40 + i * 4, i * 40 + 40))
        image.save(self.dir / "s.png")
        return {"id": "m", "type": "image", "src": "s.png", "x": 5, "y": 0, "frames": len(colors), "hoverOf": "a"}

    def test_動く画像は単独のレイヤーになり_全部のコマが同じ範囲で並ぶ(self):
        still = {"id": "a", "type": "image", "src": "a.png", "x": 0, "y": 0}
        moving = self.strip("red", "lime", "blue")
        path = self.design(still, {**still, "id": "b", "hoverOf": "a"}, moving, {**still, "id": "c", "x": 60, "hoverOf": "a"})
        d, art, _ = dialog.load(path)
        self.assertEqual((20, 10), (d["elements"][2]["w"], d["elements"][2]["h"]))
        baked = dialog.make_layers(d, art)
        self.assertEqual({"key": "l2", "x": 5, "y": 0, "w": 12, "h": 10, "hover": "a", "frames": 3, "frameTicks": 2},
                         d["layers"][2])
        self.assertEqual(4, len(d["layers"]))
        self.assertEqual((48, 120), baked["l2"].size)
        self.assertEqual([(255, 0, 0, 255), (0, 255, 0, 255), (0, 0, 255, 255)],
                         [baked["l2"].getpixel((20, 40 * i + 20)) for i in range(3)])
        self.assertEqual(0, self.run_script("preview", path, "--out", self.dir / "p").returncode)
        with Image.open(self.dir / "p/moving-m.gif") as gif:
            self.assertEqual((3, 100), (gif.n_frames, gif.info["duration"]))
        self.assertTrue((self.dir / "p/frames-m.png").exists())
        self.assertProblem("only images with hoverOf", {**still, "frames": 2})
        self.assertProblem("cannot be divided", still, {**moving, "frames": 7})
        self.assertProblem("frameTicks must be", still, {**moving, "frameTicks": 0})

    def test_上限がサーバーと一致する(self):
        source = (ROOT / "core/src/main/java/me/f0reach/magicaldialog/core/design/DesignValidator.java").read_text()
        for name in ("MAX_FRAMES", "MAX_FRAME_TICKS", "MAX_STRIP_HEIGHT", "MAX_LAYER_PIXELS", "MAX_CELLS", "MAX_PICTURE", "MAX_PICTURES"):
            value = re.search(rf"{name} = ([^;]+);", source)[1].replace("L", "")
            self.assertEqual(eval(value), getattr(dialog, name), name)

    def test_スキンが向きどおりに回る(self):
        skin = Image.new("RGBA", (64, 64))
        # 右腕の外側、胴の前、左腕の外側、胴の後ろの面
        for x, y, w, color in ((40, 20, 4, "red"), (20, 20, 8, "lime"), (40, 52, 4, "blue"), (32, 20, 8, "white")):
            skin.paste(color, (x, y, x + w, y + 12))
        skin.save(self.dir / "skin.png")
        run = subprocess.run([sys.executable, SKILL / "scripts/skin.py", self.dir / "skin.png", "--size", "88x112",
                              "--frames", "4", "--start", "0", "--pitch", "0", "--out", self.dir / "t.png"],
                             capture_output=True, text=True)
        self.assertEqual((0, ""), (run.returncode, run.stderr))
        strip = Image.open(self.dir / "t.png")
        self.assertEqual((88, 448), strip.size)
        seen = [tuple(v > 80 for v in strip.getpixel((44, 112 * i + 50))[:3]) for i in range(4)]
        green, red, white, blue = (False, True, False), (True, False, False), (True,) * 3, (False, False, True)
        self.assertEqual([green, red, white, blue], seen)

    def test_スキンの面の間に隙間ができず_下の層は透けない(self):
        # 全部透明でも、ゲームは下の層を黒く塗る
        Image.new("RGBA", (64, 64)).save(self.dir / "skin.png")
        subprocess.run([sys.executable, SKILL / "scripts/skin.py", self.dir / "skin.png", "--size", "88x112",
                        "--frames", "8", "--out", self.dir / "t.png"], check=True, capture_output=True)
        alpha = Image.open(self.dir / "t.png").getchannel("A")
        for i in range(8):
            frame = alpha.crop((0, 112 * i, 88, 112 * i + 112))
            for y in range(112):
                row = [frame.getpixel((x, y)) for x in range(88)]
                solid = [x for x, a in enumerate(row) if a == 255]
                if solid:
                    self.assertEqual(255, min(row[solid[0]:solid[-1] + 1]), (i, y))

    def test_大きな静止画はアニメーションの上限に掛からない(self):
        still = {"id": "a", "type": "image", "src": "a.png", "x": 0, "y": 0, "w": 2000, "h": 1000}
        _, _, warnings = dialog.load(self.design(still))
        self.assertIn("outside the canvas", "\n".join(warnings))

    def test_条件に応じて確認画像が変わる(self):
        when = {"type": "equals", "left": "{arg:tab}", "right": "x"}
        path = self.design({"id": "a", "type": "image", "src": "a.png", "x": 0, "y": 0, "when": when})
        pixels = []
        for extra in ([], ["--set", "arg:tab=x"]):
            self.assertEqual(0, self.run_script("preview", path, "--out", self.dir / "p", *extra).returncode)
            pixels.append(Image.open(self.dir / "p/normal.png").getpixel((1, 1)))
        self.assertNotEqual((255, 0, 0), pixels[0])
        self.assertEqual((255, 0, 0), pixels[1])


if __name__ == "__main__":
    unittest.main()
