"""Tests for 4.2.0 Field Base 3D assets, recipes, block loot tables, advancements and localizations."""
import json
import subprocess
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/warstuff"
DATA = ROOT / "src/main/resources/data/warstuff"


class FieldBaseTests(unittest.TestCase):
    def test_field_base_models_generator(self):
        result = subprocess.run(
            [sys.executable, str(ROOT / "tools/field_base_models.py"), "--test"],
            capture_output=True, text=True, check=False,
        )
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_recipes_loot_tables_and_tags(self):
        items = (
            "field_cot", "field_table", "army_locker", "gear_rack",
            "field_floodlight", "camo_net_small", "camo_net_medium", "camo_net_large",
            "field_transmitter", "wall_recon_map",
        )
        for item_id in items:
            recipe = json.loads((DATA / f"recipe/{item_id}.json").read_text(encoding="utf-8"))
            self.assertEqual(recipe["result"]["id"], f"warstuff:{item_id}")

        for block_id in ("field_cot", "field_table", "army_locker", "gear_rack",
                         "field_floodlight", "field_transmitter", "wall_recon_map"):
            lt = json.loads((DATA / f"loot_table/blocks/{block_id}.json").read_text(encoding="utf-8"))
            self.assertEqual(lt["type"], "minecraft:block")
            self.assertEqual(lt["pools"][0]["entries"][0]["name"], f"warstuff:{block_id}")

        tag = json.loads((DATA / "tags/item/warstuff_items.json").read_text(encoding="utf-8"))["values"]
        for item_id in items:
            self.assertIn(f"warstuff:{item_id}", tag)

    def test_advancements_and_localizations(self):
        en = json.loads((ASSETS / "lang/en_us.json").read_text(encoding="utf-8"))
        ru = json.loads((ASSETS / "lang/ru_ru.json").read_text(encoding="utf-8"))
        for adv in ("field_base_hq", "field_base_rack", "field_base_map"):
            path = DATA / f"advancement/{adv}.json"
            self.assertTrue(path.exists(), f"Missing advancement {adv}")
            obj = json.loads(path.read_text(encoding="utf-8"))
            self.assertIn(adv, obj["criteria"])
            for suffix in ("title", "description"):
                key = f"advancements.warstuff.{adv}.{suffix}"
                self.assertIn(key, en)
                self.assertIn(key, ru)

        for key in (
            "block.warstuff.field_cot",
            "block.warstuff.field_table",
            "block.warstuff.army_locker",
            "block.warstuff.gear_rack",
            "block.warstuff.field_floodlight",
            "block.warstuff.camo_net_canopy",
            "block.warstuff.field_transmitter",
            "block.warstuff.wall_recon_map",
            "item.warstuff.camo_net_small",
            "item.warstuff.camo_net_medium",
            "item.warstuff.camo_net_large",
            "gui.warstuff.wallmap.title",
            "gui.warstuff.wallmap.objective",
            "gui.warstuff.wallmap.no_ach_note",
            "message.warstuff.wallmap.synced",
            "message.warstuff.wallmap.target_set",
            "message.warstuff.transmitter.broadcast",
            "message.warstuff.rack.swapped",
        ):
            self.assertIn(key, en)
            self.assertIn(key, ru)


if __name__ == "__main__":
    unittest.main()
