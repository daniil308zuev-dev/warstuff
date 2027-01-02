"""Exercise the actual Java layout without starting Minecraft."""
import json
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1] / "src/main"
PLACED = ROOT / "resources/data/warstuff/worldgen/placed_feature"
LAYOUT = ROOT / "java/warstuff/worldgen/SiteLayout.java"

HARNESS = """
package warstuff.worldgen;
import java.util.*;

class LayoutCheck {
    record Site(int x, int z, String kind) {}

    public static void main(String[] args) {
        for (int x = -32; x < 32; x++) for (int z = -32; z < 32; z++) {
            Set<Integer> positions = new HashSet<>();
            for (int n = 0; n < SiteLayout.TRIALS; n++) {
                int px = SiteLayout.retryCoord(x, n), pz = SiteLayout.retryCoord(z, n >> 1);
                assert px >> 4 == x >> 4 && pz >> 4 == z >> 4;
                assert n != 0 || (px == x && pz == z);
                assert positions.add((px & 15) * 16 + (pz & 15));
            }
            assert positions.size() == 64;
        }
        // Every chunk within reach of a primary chunk, and no other, belongs to its cell.
        for (long seed : new long[]{-7, 10, 11, 341, 350}) for (int step : new int[]{20, 34, 61}) {
            Set<SiteLayout.Slot> near = new HashSet<>();
            for (int x = -130; x < 130; x++) for (int z = -130; z < 130; z++) {
                SiteLayout.Slot slot = SiteLayout.near(seed, step, SiteLayout.REACH, x, z);
                if (slot == null) continue;
                near.add(slot);
                assert Math.abs(x - slot.x()) <= SiteLayout.REACH && Math.abs(z - slot.z()) <= SiteLayout.REACH;
                assert slot.equals(SiteLayout.near(seed, step, 0, slot.x(), slot.z()));
            }
            for (SiteLayout.Slot slot : near) for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
                boolean inside = Math.max(Math.abs(dx), Math.abs(dz)) <= SiteLayout.REACH;
                assert inside == slot.equals(SiteLayout.near(seed, step, SiteLayout.REACH, slot.x() + dx, slot.z() + dz));
            }
            for (SiteLayout.Slot a : near) for (SiteLayout.Slot b : near) {
                if (a == b) continue;
                int gap = Math.max(Math.abs(a.x() - b.x()), Math.abs(a.z() - b.z()));
                int min = a.type().equals(b.type()) ? 2 * step : step;
                assert (gap - 2 * SiteLayout.REACH) * 16 - 15 >= (min - 2 * SiteLayout.REACH) * 16 - 15;
            }
        }
        Map<String,Integer> counts = new TreeMap<>();
        for (long seed = -128; seed < 128; seed++) {
            List<Site> sites = new ArrayList<>();
            for (int x = -204; x < 204; x++) for (int z = -204; z < 204; z++) {
                String kind = SiteLayout.selectType(seed, x, z);
                if (kind == null) continue;
                for (Site other : sites) {
                    // Worst case: each position is at the closest edge of its chunk.
                    int dx = Math.max(0, Math.abs(x - other.x) * 16 - 15);
                    int dz = Math.max(0, Math.abs(z - other.z) * 16 - 15);
                    boolean same = kind.equals(other.kind);
                    int min = same ? 1073 : 529;
                    assert dx*dx + dz*dz >= min*min : seed + " " + other;
                    // The farthest crate offset is eight blocks along either axis.
                    int ax = Math.max(0, dx - 16), az = Math.max(0, dz - 16);
                    int lootGap = same ? 1000 : 500;
                    assert ax*ax + az*az >= lootGap*lootGap;
                }
                sites.add(new Site(x,z,kind));
                counts.merge(kind, 1, Integer::sum);
            }
            assert sites.size() == 144;
            Collections.reverse(sites);
            for (Site site : sites) assert site.kind.equals(SiteLayout.selectType(seed, site.x, site.z));
        }
        counts.forEach((name, n) -> System.out.println(name + " " + n));
    }
}
"""


class SiteLayoutTest(unittest.TestCase):
    def test_grid_and_retries(self):
        with tempfile.TemporaryDirectory() as d:
            java_file = Path(d) / "LayoutCheck.java"
            java_file.write_text(HARNESS, encoding="utf-8")
            subprocess.run(["javac", "-encoding", "UTF-8", "-d", d, str(LAYOUT), str(java_file)], check=True)
            result = subprocess.run(["java", "-ea", "-cp", d, "warstuff.worldgen.LayoutCheck"],
                                    text=True, stdout=subprocess.PIPE, check=True)
        counts = dict(row.split() for row in result.stdout.splitlines())
        self.assertEqual(set(counts), {p.stem for p in PLACED.glob("*.json")})
        # Each 12-by-12 window of eligible chunks covers six pairs of rows.
        per_seed = {"abandoned_camp": 24, "camp_bunker": 12, "field_medical_post": 18,
                    "supply_post": 18, "checkpoint": 18, "helicopter_wreck": 18, "military_base": 18}
        for kind, number in per_seed.items():
            self.assertEqual(int(counts[kind]), number * 256, kind)
        for kind in ("radio_tower", "underground_complex"):
            self.assertIn(int(counts[kind]), range(6 * 256, 12 * 256 + 1), kind)
        self.assertEqual(int(counts["radio_tower"]) + int(counts["underground_complex"]), 18 * 256)


class PlacedFeatureJsonTest(unittest.TestCase):
    def test_no_rarity_filter_preserve_heightmaps(self):
        expected_heightmaps = {
            "abandoned_camp": "WORLD_SURFACE_WG",
            "camp_bunker": "WORLD_SURFACE_WG",
            "checkpoint": "OCEAN_FLOOR",
            "field_medical_post": "OCEAN_FLOOR_WG",
            "helicopter_wreck": "OCEAN_FLOOR_WG",
            "military_base": "OCEAN_FLOOR",
            "radio_tower": "OCEAN_FLOOR",
            "supply_post": "OCEAN_FLOOR_WG",
            "underground_complex": "OCEAN_FLOOR",
        }
        for name, hm in expected_heightmaps.items():
            path = PLACED / f"{name}.json"
            self.assertTrue(path.is_file(), f"missing {path}")
            data = json.loads(path.read_text(encoding="utf-8-sig"))
            self.assertEqual(data["feature"], f"warstuff:{name}")
            types = [p["type"] for p in data["placement"]]
            self.assertNotIn("minecraft:rarity_filter", types, name)
            self.assertIn("minecraft:in_square", types, name)
            self.assertIn("minecraft:heightmap", types, name)
            self.assertIn("minecraft:biome", types, name)
            hms = [p["heightmap"] for p in data["placement"] if p["type"] == "minecraft:heightmap"]
            self.assertEqual(hms, [hm], name)


if __name__ == "__main__":
    unittest.main()
