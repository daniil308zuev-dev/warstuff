import csv
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

TOOLS = Path(__file__).resolve().parent


def write_tsv(path, header, rows):
    with path.open("w", encoding="utf-8", newline="") as f:
        w = csv.writer(f, delimiter="\t")
        w.writerow(header)
        w.writerows(rows)


def make_run(root, name, seed=1, spawn=(0, 0), chunks=None, attempts=None):
    r = Path(root) / name
    r.mkdir(parents=True, exist_ok=True)
    write_tsv(r / "spawn.tsv", ["seed", "x", "z"], [[seed, spawn[0], spawn[1]]])
    write_tsv(r / "chunks.tsv", ["cx", "cz", "biome"], chunks or [[0, 0, "plains"]])
    write_tsv(r / "attempts.tsv", ["site", "x", "z", "result"], attempts or [])
    return r


class WorldgenReportTests(unittest.TestCase):
    def run_cli(self, *args):
        return subprocess.run(
            [sys.executable, str(TOOLS / "worldgen_report.py"), *map(str, args)],
            capture_output=True, text=True,
        )

    def read_csv(self, path):
        with path.open(encoding="utf-8", newline="") as f:
            return list(csv.DictReader(f))

    def test_full_report_negative_coords_and_outside(self):
        with tempfile.TemporaryDirectory() as td:
            chunks = [[cx, cz, "plains" if (cx + cz) % 2 else "desert"]
                      for cx in (-2, -1) for cz in (-2, -1)]
            attempts = [
                ["supply_post", -16, -16, "ok"],
                ["supply_post", -17, -1, "slope"],
                ["radio_tower", 100, 100, "ok"],  # outside
                ["military_base", -31, -17, "terrain"],
            ]
            run = make_run(td, "w1", seed=42, spawn=(-5, -3), chunks=chunks, attempts=attempts)
            out = Path(td) / "out"
            res = self.run_cli(out, run)
            self.assertEqual(res.returncode, 0, res.stderr)
            freqs = self.read_csv(out / "frequencies.csv")
            all_freq = {(r["biome"], r["site"]): r for r in freqs}
            self.assertEqual(all_freq[("ALL", "supply_post")]["attempts"], "2")
            self.assertEqual(all_freq[("ALL", "supply_post")]["placed"], "1")
            self.assertIn("slope=1", all_freq[("ALL", "supply_post")]["reasons"])
            self.assertEqual(all_freq[("ALL", "radio_tower")]["attempts"], "0")
            self.assertEqual(all_freq[("desert", "supply_post")]["chunks"], "2")
            dists = self.read_csv(out / "distances.csv")
            by = {r["site"]: r for r in dists}
            self.assertEqual(by["supply_post"]["count"], "1")
            self.assertEqual(float(by["ALL"]["nearest_spawn"]), 17.03)
            gaps = self.read_csv(out / "gaps.csv")
            self.assertEqual(gaps[0]["seed"], "42")

    def test_empty_attempts_and_files(self):
        with tempfile.TemporaryDirectory() as td:
            run = make_run(td, "w1", seed=7)
            out = Path(td) / "out"
            res = self.run_cli(out, run)
            self.assertEqual(res.returncode, 0, res.stderr)
            freqs = self.read_csv(out / "frequencies.csv")
            self.assertTrue(all(r["attempts"] == "0" for r in freqs))
            dists = self.read_csv(out / "distances.csv")
            self.assertTrue(all(r["nearest_spawn"] == "" for r in dists))

    def test_duplicate_site_chunk_rejected(self):
        with tempfile.TemporaryDirectory() as td:
            run = make_run(td, "w1", attempts=[
                ["supply_post", 1, 1, "ok"], ["supply_post", 2, 2, "ok"],
            ])
            res = self.run_cli(Path(td) / "out", run)
            self.assertNotEqual(res.returncode, 0)
            self.assertIn("duplicate site", res.stderr)

    def test_unknown_site_rejected(self):
        with tempfile.TemporaryDirectory() as td:
            run = make_run(td, "w1", attempts=[["nope", 1, 1, "ok"]])
            res = self.run_cli(Path(td) / "out", run)
            self.assertNotEqual(res.returncode, 0)
            self.assertIn("unknown site", res.stderr)

    def test_duplicate_seed_rejected(self):
        with tempfile.TemporaryDirectory() as td:
            a = make_run(td, "a", seed=9)
            b = make_run(td, "b", seed=9)
            res = self.run_cli(Path(td) / "out", a, b)
            self.assertNotEqual(res.returncode, 0)
            self.assertIn("duplicate seeds", res.stderr)

    def test_incomplete_square_rejected(self):
        with tempfile.TemporaryDirectory() as td:
            run = make_run(td, "w1", chunks=[[0, 0, "a"], [1, 0, "a"], [0, 1, "a"]])
            res = self.run_cli(Path(td) / "out", run)
            self.assertNotEqual(res.returncode, 0)
            self.assertIn("square", res.stderr)

    def test_duplicate_chunk_rejected(self):
        with tempfile.TemporaryDirectory() as td:
            run = make_run(td, "w1", chunks=[[0, 0, "a"], [0, 0, "a"]])
            res = self.run_cli(Path(td) / "out", run)
            self.assertNotEqual(res.returncode, 0)
            self.assertIn("duplicate chunk", res.stderr)

    def test_gaps_and_geometry(self):
        with tempfile.TemporaryDirectory() as td:
            chunks = [[0, 0, "p"], [1, 0, "p"], [0, 1, "p"], [1, 1, "p"]]
            attempts = [
                ["supply_post", 8, 8, "ok"],
                ["supply_post", 16, 8, "ok"],
                ["supply_post", 8, 16, "ok"],
                ["supply_post", 16, 16, "ok"],
            ]
            run = make_run(td, "w1", seed=1, chunks=chunks, attempts=attempts)
            out = Path(td) / "out"
            res = self.run_cli(out, run)
            self.assertEqual(res.returncode, 0, res.stderr)
            gaps = self.read_csv(out / "gaps.csv")
            self.assertEqual(gaps[0]["pairs_below_64"], "6")
            self.assertEqual(float(gaps[0]["largest_empty_radius"]), 8)
            dists = self.read_csv(out / "distances.csv")
            by = {r["site"]: r for r in dists}
            self.assertEqual(by["supply_post"]["count"], "4")
            self.assertAlmostEqual(float(by["supply_post"]["min_neighbour"]), 8.0, places=2)
            self.assertAlmostEqual(float(by["supply_post"]["median_neighbour"]), 8.0, places=2)

    def test_nearest_not_all_pairs_and_gap_capped_by_edge(self):
        with tempfile.TemporaryDirectory() as td:
            chunks = [[x, z, "p"] for x in range(7) for z in range(7)]
            points = [["checkpoint", x, 8, "ok"] for x in (8, 24, 88)]
            run = make_run(td, "w", chunks=chunks, attempts=points)
            out = Path(td) / "out"
            res = self.run_cli(out, run)
            self.assertEqual(res.returncode, 0, res.stderr)
            row = self.read_csv(out / "distances.csv")[-1]
            self.assertEqual(float(row["median_neighbour"]), 16)
            gap = self.read_csv(out / "gaps.csv")[0]
            self.assertEqual(int(gap["pairs_below_64"]), 1)
            self.assertEqual(float(gap["largest_empty_radius"]), 56)
            self.assertEqual((int(gap["x"]), int(gap["z"])), (56, 56))


if __name__ == "__main__":
    unittest.main()
