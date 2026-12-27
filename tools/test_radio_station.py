"""Check the radio station assets and the minimum contents of the tower case."""
import json
from pathlib import Path
import unittest

RES = Path(__file__).resolve().parents[1] / "src/main/resources"
ASSETS = RES / "assets/warstuff"


def load(path):
    return json.loads(path.read_text(encoding="utf8"))


class RadioStationTest(unittest.TestCase):
    def test_models(self):
        states = load(ASSETS / "blockstates/radio_station.json")["variants"]
        self.assertEqual(len(states), 12)
        for stage, suffix in enumerate(("", "_wired", "_online")):
            model = "radio_station" + suffix
            for i, facing in enumerate(("north", "east", "south", "west")):
                self.assertEqual(states[f"facing={facing},stage={stage}"],
                                 {"model": f"warstuff:block/{model}", "y": 90 * i})
            data = load(ASSETS / f"models/block/{model}.json")
            if stage:
                self.assertEqual(data["parent"], previous)
            previous = f"warstuff:block/{model}"
            for ref in data["textures"].values():
                if ref.startswith("warstuff:"):
                    self.assertTrue((ASSETS / ("textures/" + ref.split(":")[1] + ".png")).is_file(), ref)

    def test_case_supplies(self):
        pools = load(RES / "data/warstuff/loot_table/chests/radio_tower.json")["pools"]
        minimum = {}
        for pool in pools:
            if len(pool["entries"]) != 1 or pool.get("conditions") or pool["rolls"] != 1:
                continue
            entry = pool["entries"][0]
            if entry.get("conditions"):
                continue
            count = 1
            for func in entry.get("functions", []):
                if func["function"] == "minecraft:set_count":
                    count = func["count"]
                    if isinstance(count, dict):
                        count = count["min"]
            minimum[entry["name"]] = count
        self.assertEqual(minimum["warstuff:wfieldradio"], 1)
        self.assertGreaterEqual(minimum["minecraft:copper_ingot"], 2)
        self.assertGreaterEqual(minimum["minecraft:redstone"], 1)

    def test_translations(self):
        languages = [load(ASSETS / f"lang/{lang}.json") for lang in ("ru_ru", "en_us")]
        for name in "copper redstone wired online radio map received incoming silent nearby found".split():
            for lang in languages:
                text = lang["message.warstuff.station." + name]
                self.assertTrue(text.strip())
                self.assertEqual(text.count("%s"), {"found": 3, "nearby": 1}.get(name, 0))
