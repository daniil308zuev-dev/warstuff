"""Check scout milestones, their default AND requirements and both locales."""
import json
from pathlib import Path
import unittest


RESOURCES = Path(__file__).resolve().parents[1] / "src/main/resources"
TREE = RESOURCES / "data/warstuff/advancement"


def load(path):
    return json.loads(path.read_text(encoding="utf8"))


class ReconAdvancementsTest(unittest.TestCase):
    def test_milestones(self):
        for name, event in (("read", "read"), ("map", "assembled"),
                            ("first", "visit"), ("intercept", "intercept")):
            with self.subTest(name=name):
                data = load(TREE / f"recon_{name}.json")
                self.assertEqual(list(data["criteria"].values()), [
                    {"trigger": "warstuff:event", "conditions": {"event": f"recon_{event}"}}
                ])

    def test_each_type_required_once(self):
        groups = [
            ("archive", "read", "worder wsignallog wpatrolroute wflightlog wclassified"),
            ("all", "visit", "camp bunker medical supply wreck checkpoint base tower complex"),
        ]
        for name, event, types in groups:
            with self.subTest(name=name):
                data = load(TREE / f"recon_{name}.json")
                self.assertEqual(data["criteria"], {
                    key: {"trigger": "warstuff:event",
                          "conditions": {"event": f"recon_{event}", "detail": key}}
                    for key in types.split()
                })
                # Minecraft requires all criteria by default.
                self.assertNotIn("requirements", data)

    def test_localized_display(self):
        for lang in ("ru_ru", "en_us"):
            strings = load(RESOURCES / f"assets/warstuff/lang/{lang}.json")
            for path in TREE.glob("recon_*.json"):
                display = load(path)["display"]
                for field in ("title", "description"):
                    key = display[field]["translate"]
                    self.assertEqual(key, f"advancements.warstuff.{path.stem}.{field}")
                    self.assertTrue(any(c.isalpha() for c in strings[key]), key)
                self.assertNotEqual(strings[display["title"]["translate"]],
                                    strings[display["description"]["translate"]])
