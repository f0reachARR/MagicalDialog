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
        self.assertEqual((160, 80), art["a"].size)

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
