"""Tests for 4.0.0 Secret Complex assets, loot tables, recipes, advancements and translations."""
import json
import subprocess
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/warstuff"
DATA = ROOT / "src/main/resources/data/warstuff"


class SecretComplexTests(unittest.TestCase):
    def test_complex_models_generator(self):
        result = subprocess.run(
            [sys.executable, str(ROOT / "tools/complex_models.py"), "--test"],
            capture_output=True, text=True, check=False,
        )
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_loot_tables_and_legacy_preserved(self):
        def pool_items(name):
            data = json.loads((DATA / f"loot_table/chests/{name}.json").read_text(encoding="utf-8"))
            pools = []
            for pool in data["pools"]:
                pools.append([e["name"] for e in pool["entries"]])
            return pools

        # Guaranteed fuses & fuel canister in unpowered B2 rooms.
        self.assertIn(["warstuff:power_fuse"], pool_items("complex_barracks"))
        self.assertIn(["warstuff:power_fuse"], pool_items("complex_medbay"))
        self.assertIn(["warstuff:fuel_canister"], pool_items("complex_generator_locker"))
        # Vault safes & armory crate exist and hold rewards.
        self.assertTrue(pool_items("complex_armory_crate"))
        self.assertTrue(any("minecraft:diamond" in p for p in pool_items("complex_armory_safe")))
        self.assertTrue(any("warstuff:wclassified" in p for p in pool_items("complex_command_safe")))
        # Legacy B1 loot tables strictly preserved.
        self.assertEqual(len(pool_items("underground_complex_storage")), 4)
        self.assertEqual(len(pool_items("underground_complex_workshop")), 6)

    def test_recipes_and_item_tag(self):
        for item_id in ("power_fuse", "fuel_canister"):
            recipe = json.loads((DATA / f"recipe/{item_id}.json").read_text(encoding="utf-8"))
            self.assertEqual(recipe["result"]["id"], f"warstuff:{item_id}")
        tag = json.loads((DATA / "tags/item/warstuff_items.json").read_text(encoding="utf-8"))
        self.assertIn("warstuff:power_fuse", tag["values"])
        self.assertIn("warstuff:fuel_canister", tag["values"])

    def test_advancements_and_localizations(self):
        en = json.loads((ASSETS / "lang/en_us.json").read_text(encoding="utf-8"))
        ru = json.loads((ASSETS / "lang/ru_ru.json").read_text(encoding="utf-8"))
        for adv in ("complex_power", "complex_terminal", "complex_safe"):
            path = DATA / f"advancement/{adv}.json"
            self.assertTrue(path.exists(), f"Missing advancement {adv}")
            obj = json.loads(path.read_text(encoding="utf-8"))
            self.assertIn(adv, obj["criteria"])
            for suffix in ("title", "description"):
                key = f"advancements.warstuff.{adv}.{suffix}"
                self.assertIn(key, en)
                self.assertIn(key, ru)
        for key in (
            "block.warstuff.complex_generator",
            "block.warstuff.complex_lamp",
            "block.warstuff.blast_door",
            "block.warstuff.complex_terminal",
            "block.warstuff.complex_rack",
            "block.warstuff.complex_safe",
            "item.warstuff.power_fuse",
            "item.warstuff.fuel_canister",
        ):
            self.assertIn(key, en)
            self.assertIn(key, ru)


if __name__ == "__main__":
    unittest.main()
