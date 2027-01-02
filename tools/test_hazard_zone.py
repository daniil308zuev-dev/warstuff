"""Tests for 4.1.0 Hazard Zone assets, loot tables, recipes, advancements and translations."""
import json
import subprocess
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/warstuff"
DATA = ROOT / "src/main/resources/data/warstuff"


class HazardZoneTests(unittest.TestCase):
    def test_hazard_models_generator(self):
        result = subprocess.run(
            [sys.executable, str(ROOT / "tools/hazard_models.py"), "--test"],
            capture_output=True, text=True, check=False,
        )
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_lab_loot_tables(self):
        def pool_items(name):
            data = json.loads((DATA / f"loot_table/chests/{name}.json").read_text(encoding="utf-8"))
            return [[e["name"] for e in pool["entries"]] for pool in data["pools"]]

        prep = pool_items("complex_lab_prep")
        self.assertIn(["warstuff:gas_analyzer"], prep)
        self.assertIn(["warstuff:gas_filter"], prep)
        self.assertIn(["warstuff:antidote"], prep)
        self.assertIn(["warstuff:whazardtape"], prep)

        locker = pool_items("complex_lab_locker")
        self.assertIn(["warstuff:hazmat_body"], locker)
        self.assertIn(["warstuff:hazmat_legs"], locker)
        self.assertIn(["warstuff:hazmat_boots"], locker)

        crate = pool_items("complex_lab_crate")
        self.assertTrue(any("minecraft:diamond" in p for p in crate))
        self.assertTrue(any("warstuff:antidote" in p for p in crate))

    def test_recipes_and_tags(self):
        items = ("gas_filter", "gas_analyzer", "antidote", "hazmat_body", "hazmat_legs", "hazmat_boots")
        for item_id in items:
            recipe = json.loads((DATA / f"recipe/{item_id}.json").read_text(encoding="utf-8"))
            self.assertEqual(recipe["result"]["id"], f"warstuff:{item_id}")

        all_tag = json.loads((DATA / "tags/item/warstuff_items.json").read_text(encoding="utf-8"))["values"]
        for item_id in items:
            self.assertIn(f"warstuff:{item_id}", all_tag)

        armor_tag = json.loads((DATA / "tags/item/armor.json").read_text(encoding="utf-8"))["values"]
        for piece in ("hazmat_body", "hazmat_legs", "hazmat_boots"):
            self.assertIn(f"warstuff:{piece}", armor_tag)

    def test_advancements_particle_and_localizations(self):
        particle = json.loads((ASSETS / "particles/toxic_gas.json").read_text(encoding="utf-8"))
        self.assertTrue(particle["textures"])
        self.assertTrue((ASSETS / "textures/mob_effect/toxic_gas.png").exists())
        self.assertTrue((ASSETS / "textures/models/armor/whazmat_layer_1.png").exists())
        self.assertTrue((ASSETS / "textures/models/armor/whazmat_layer_2.png").exists())

        en = json.loads((ASSETS / "lang/en_us.json").read_text(encoding="utf-8"))
        ru = json.loads((ASSETS / "lang/ru_ru.json").read_text(encoding="utf-8"))
        for adv in ("hazard_detect", "hazard_suited", "hazard_antidote"):
            path = DATA / f"advancement/{adv}.json"
            self.assertTrue(path.exists(), f"Missing advancement {adv}")
            obj = json.loads(path.read_text(encoding="utf-8"))
            self.assertIn(adv, obj["criteria"])
            for suffix in ("title", "description"):
                key = f"advancements.warstuff.{adv}.{suffix}"
                self.assertIn(key, en)
                self.assertIn(key, ru)

        for key in (
            "block.warstuff.hazard_barrel",
            "effect.warstuff.toxic_gas",
            "item.warstuff.gas_filter",
            "item.warstuff.gas_analyzer",
            "item.warstuff.antidote",
            "item.warstuff.hazmat_body",
            "item.warstuff.hazmat_legs",
            "item.warstuff.hazmat_boots",
            "tooltip.warstuff.gas_mask_filter",
            "tooltip.warstuff.gas_mask_filter_swap",
            "tooltip.warstuff.gas_filter",
            "tooltip.warstuff.gas_analyzer",
            "tooltip.warstuff.antidote",
            "tooltip.warstuff.hazmat_piece",
            "message.warstuff.barrel.sealed",
            "message.warstuff.antidote.used",
        ):
            self.assertIn(key, en)
            self.assertIn(key, ru)
            # Ensure Minecraft-compatible %s format specifiers (no %02d).
            self.assertNotIn("%02d", en[key])
            self.assertNotIn("%02d", ru[key])


if __name__ == "__main__":
    unittest.main()
