"""Verify all pack variants and their survival recipes in the shipped data."""
import json
from pathlib import Path
import unittest

MAIN = Path(__file__).resolve().parents[1] / "src/main"
ASSETS = MAIN / "resources/assets/warstuff"
DATA = MAIN / "generated/data/warstuff"
VARIANTS = {"forest_backpack": "wfcamocloth", "desert_backpack": "wdcamocloth", "snow_backpack": "wscamocloth"}


def load(path):
    return json.loads(path.read_text(encoding="utf8"))


class BackpackTest(unittest.TestCase):
    def test_recipe_and_tag(self):
        items = load(MAIN / "resources/data/warstuff/tags/item/warstuff_items.json")["values"]
        for name, fabric in VARIANTS.items():
            with self.subTest(pack=name):
                recipe = load(DATA / f"recipe/{name}.json")
                self.assertEqual(recipe["result"], {"id": "warstuff:" + name, "count": 1})
                self.assertEqual(items.count("warstuff:" + name), 1)
                self.assertEqual(recipe["pattern"], ["SLS", "C C", "CCC"])
                self.assertEqual(recipe["key"]["C"]["item"], "warstuff:" + fabric)
                self.assertEqual(recipe["key"]["L"]["item"], "minecraft:leather")
                self.assertEqual(recipe["key"]["S"]["item"], "minecraft:string")
                unlock = load(DATA / f"advancement/recipes/tools/{name}.json")
                self.assertEqual(unlock["rewards"]["recipes"], ["warstuff:" + name])

    def test_models(self):
        for name in VARIANTS:
            with self.subTest(pack=name):
                ref = "warstuff:block/" + name
                states = load(ASSETS / f"blockstates/{name}.json")["variants"]
                self.assertEqual(states, {"facing=" + d: {"model": ref, "y": i * 90}
                                          for i, d in enumerate(("north", "east", "south", "west"))})
                self.assertEqual(load(ASSETS / f"models/item/{name}.json")["parent"], ref)
                model = load(ASSETS / f"models/block/{name}.json")
                self.assertEqual(model["textures"]["fabric"], ref)
                self.assertTrue((ASSETS / f"textures/block/{name}.png").is_file())
                if name != "forest_backpack":
                    self.assertEqual(model["parent"], "warstuff:block/forest_backpack")

    def test_tooltips(self):
        for lang in ("ru_ru", "en_us"):
            messages = load(ASSETS / f"lang/{lang}.json")
            for name in VARIANTS:
                self.assertTrue(messages["block.warstuff." + name])
            self.assertTrue(messages["key.warstuff.backpack"])
            for key, n in (("count", 2), ("wear", 1), ("place", 0)):
                self.assertEqual(messages["tooltip.warstuff.pack." + key].count("%s"), n)
