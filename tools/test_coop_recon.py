"""Tests for 4.3.0 Cooperative Recon 3D beacon, recipe, loot table, advancements and localizations."""
import json
import subprocess
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/warstuff"
DATA = ROOT / "src/main/resources/data/warstuff"


class CoopReconTests(unittest.TestCase):
    def test_coop_models_generator(self):
        result = subprocess.run(
            [sys.executable, str(ROOT / "tools/coop_models.py"), "--test"],
            capture_output=True, text=True, check=False,
        )
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_recipe_loot_table_and_tag(self):
        recipe = json.loads((DATA / "recipe/squad_beacon.json").read_text(encoding="utf-8"))
        self.assertEqual(recipe["result"]["id"], "warstuff:squad_beacon")

        lt = json.loads((DATA / "loot_table/blocks/squad_beacon.json").read_text(encoding="utf-8"))
        self.assertEqual(lt["type"], "minecraft:block")
        self.assertEqual(lt["pools"][0]["entries"][0]["name"], "warstuff:squad_beacon")

        tag = json.loads((DATA / "tags/item/warstuff_items.json").read_text(encoding="utf-8"))["values"]
        self.assertIn("warstuff:squad_beacon", tag)

    def test_advancements_and_localizations(self):
        en = json.loads((ASSETS / "lang/en_us.json").read_text(encoding="utf-8"))
        ru = json.loads((ASSETS / "lang/ru_ru.json").read_text(encoding="utf-8"))
        self.assertEqual(set(en.keys()), set(ru.keys()))

        for adv in ("coop_signal", "coop_beacon", "coop_medic"):
            path = DATA / f"advancement/{adv}.json"
            self.assertTrue(path.exists(), f"Missing advancement {adv}")
            obj = json.loads(path.read_text(encoding="utf-8"))
            self.assertIn(adv, obj["criteria"])
            for suffix in ("title", "description"):
                key = f"advancements.warstuff.{adv}.{suffix}"
                self.assertIn(key, en)
                self.assertIn(key, ru)

        for key in (
            "block.warstuff.squad_beacon",
            "tooltip.warstuff.squad_beacon",
            "tooltip.warstuff.radio_squad",
            "tooltip.warstuff.medkit_ally",
            "key.warstuff.squad_ping",
            "gui.warstuff.squad.title",
            "gui.warstuff.squad.hud_title",
            "gui.warstuff.squad.sos",
            "gui.warstuff.squad.receive_on",
            "gui.warstuff.squad.receive_off",
            "gui.warstuff.squad.members",
            "gui.warstuff.squad.incoming",
            "gui.warstuff.map.share_help",
            "message.warstuff.squad.joined",
            "message.warstuff.squad.left",
            "message.warstuff.squad.ping_sent",
            "message.warstuff.squad.sos_sent",
            "message.warstuff.squad.mark_shared",
            "message.warstuff.squad.mark_accepted",
            "message.warstuff.medkit.treated_ally",
            "message.warstuff.medkit.treated_by",
        ):
            self.assertIn(key, en)
            self.assertIn(key, ru)


if __name__ == "__main__":
    unittest.main()
