"""Validate the survival route independently from the in-game case audit."""
import json
from pathlib import Path
import subprocess
import sys
import unittest

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "src/main/resources/data/warstuff"
ASSETS = ROOT / "src/main/resources/assets/warstuff"


class KeycardTest(unittest.TestCase):
    def test_guaranteed_sources(self):
        sources = {}
        for path in (DATA / "loot_table/chests").glob("*.json"):
            for pool in json.loads(path.read_text("utf8"))["pools"]:
                for entry in pool["entries"]:
                    name = entry.get("name", "")
                    if name.startswith("warstuff:wkeycard_"):
                        sources.setdefault(path.stem, []).append(name.split("_")[-1])
                        self.assertEqual(pool, {"rolls": 1, "entries": [{"type": "minecraft:item", "name": name}]})
        self.assertEqual(sources, {"checkpoint": ["green"], "supply_post": ["green"],
                                   "military_base_barracks": ["yellow"], "military_base_armory": ["red"]})
        recipes = list((ROOT / "src/main").glob("*/data/warstuff/recipe/**/*.json"))
        self.assertTrue(recipes)
        for path in recipes:
            self.assertNotIn("wkeycard_", path.read_text("utf8"), path)

    def test_assets_and_names(self):
        subprocess.run([sys.executable, str(ROOT / "tools/keycards.py"), "--test"], check=True)
        tag = json.loads((DATA / "tags/item/warstuff_items.json").read_text("utf8"))
        for lang in ("en_us", "ru_ru"):
            strings = json.loads((ASSETS / f"lang/{lang}.json").read_text("utf8"))
            self.assertEqual(strings["message.warstuff.keycard.required"].count("%s"), 1)
            for color in ("green", "yellow", "red"):
                self.assertEqual(tag["values"].count("warstuff:wkeycard_" + color), 1)
                self.assertTrue(strings["item.warstuff.wkeycard_" + color])
                self.assertTrue(strings["tooltip.warstuff.keycard." + color])


if __name__ == "__main__":
    unittest.main()
