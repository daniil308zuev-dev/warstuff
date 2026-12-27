"""Summarize fresh WarStuff survey worlds. Coordinates and distances are in blocks."""

from collections import Counter, defaultdict
import csv
import math
import statistics
import sys
from pathlib import Path

SITES = (
    "abandoned_camp", "field_medical_post", "supply_post", "checkpoint",
    "camp_bunker", "helicopter_wreck", "radio_tower", "military_base",
    "underground_complex",
)
SITE_SET = set(SITES)


def read_tsv(path, header):
    with path.open(newline="", encoding="utf-8") as f:
        rows = list(csv.reader(f, delimiter="\t"))
    if not rows or rows[0] != header:
        raise ValueError(f"{path}: bad header")
    return rows[1:]


def load_run(run_dir):
    run_dir = Path(run_dir)
    seed_rows = read_tsv(run_dir / "spawn.tsv", ["seed", "x", "z"])
    if len(seed_rows) != 1 or len(seed_rows[0]) != 3:
        raise ValueError(f"{run_dir}: expected one spawn row")
    seed, sx, sz = map(int, seed_rows[0])
    chunk_rows = read_tsv(run_dir / "chunks.tsv", ["cx", "cz", "biome"])
    if not chunk_rows:
        raise ValueError(f"{run_dir}: no chunks")
    chunks = {}
    cx_vals, cz_vals = [], []
    for cx_s, cz_s, biome in chunk_rows:
        cx, cz = int(cx_s), int(cz_s)
        if (cx, cz) in chunks:
            raise ValueError(f"{run_dir}: duplicate chunk {cx},{cz}")
        chunks[(cx, cz)] = biome
        cx_vals.append(cx)
        cz_vals.append(cz)
    min_cx, max_cx = min(cx_vals), max(cx_vals)
    min_cz, max_cz = min(cz_vals), max(cz_vals)
    width = max_cx - min_cx + 1
    height = max_cz - min_cz + 1
    if width != height or len(chunks) != width * height:
        raise ValueError(f"{run_dir}: chunks not a filled square")
    attempt_rows = read_tsv(run_dir / "attempts.tsv", ["site", "x", "z", "result"])
    attempts = []
    seen_site_chunk = set()
    for site, x_s, z_s, result in attempt_rows:
        if site not in SITE_SET:
            raise ValueError(f"{run_dir}: unknown site {site}")
        x, z = int(x_s), int(z_s)
        key = (x // 16, z // 16)
        if key not in chunks:
            continue
        if (site, key) in seen_site_chunk:
            raise ValueError(f"{run_dir}: duplicate site {site} in chunk {key}")
        seen_site_chunk.add((site, key))
        if not result:
            raise ValueError(f"{run_dir}: empty result")
        attempts.append((site, x, z, result))
    return {
        "seed": seed, "spawn": (sx, sz), "chunks": chunks,
        "bounds": (min_cx, min_cz, width), "attempts": attempts,
    }


def compute_metrics(runs):
    counts = Counter()
    results = defaultdict(Counter)
    for run in runs:
        counts.update(run["chunks"].values())
        for site, x, z, result in run["attempts"]:
            biome = run["chunks"][x // 16, z // 16]
            results[biome, site][result] += 1
            results["ALL", site][result] += 1
    counts["ALL"] = counts.total()
    return counts, results


def window_pairs(points, limit):
    pts = sorted(points)
    count = 0
    for i, (x1, z1) in enumerate(pts):
        for x2, z2 in pts[i + 1:]:
            if x2 - x1 >= limit:
                break
            if math.hypot(x2 - x1, z2 - z1) < limit:
                count += 1
    return count


def largest_gap(chunks, bounds, placed):
    """Largest empty disk centered at a chunk center, wholly inside the survey."""
    left, top, width = bounds
    right, bottom = left + width, top + width
    def candidate(cx, cz):
        x, z = cx * 16 + 8, cz * 16 + 8
        edge = min(x - left * 16, right * 16 - x, z - top * 16, bottom * 16 - z)
        nearest = min((math.dist((x, z), p) for p in placed), default=math.inf)
        return min(edge, nearest), x, z

    return max(candidate(*chunk) for chunk in chunks)


def write_reports(out_dir, runs):
    out_dir = Path(out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)
    counts, results = compute_metrics(runs)
    with (out_dir / "frequencies.csv").open("w", newline="", encoding="utf-8") as f:
        w = csv.writer(f, lineterminator="\n")
        w.writerow(["biome", "site", "chunks", "attempts", "placed", "attempts_per_1000", "placed_per_1000", "reasons"])
        for biome, chunks in sorted(counts.items()):
            for site in SITES:
                rs = results[biome, site]
                attempts = rs.total()
                placed = rs["ok"]
                w.writerow([
                    biome, site, chunks, attempts, placed,
                    round(attempts * 1000 / chunks, 2),
                    round(placed * 1000 / chunks, 2),
                    "|".join(f"{k}={v}" for k, v in sorted(rs.items()) if k != "ok"),
                ])
    with (out_dir / "distances.csv").open("w", newline="", encoding="utf-8") as f:
        w = csv.writer(f, lineterminator="\n")
        w.writerow(["seed", "site", "count", "nearest_spawn", "median_neighbour", "min_neighbour"])
        for run in runs:
            by_site = {site: [] for site in SITES}
            for site, x, z, result in run["attempts"]:
                if result == "ok":
                    by_site[site].append((x, z))
            for site in SITES + ("ALL",):
                pts = list(by_site[site]) if site != "ALL" else [p for s in SITES for p in by_site[s]]
                if not pts:
                    w.writerow([run["seed"], site, 0, "", "", ""])
                    continue
                sx, sz = run["spawn"]
                nearest = min(math.hypot(x - sx, z - sz) for x, z in pts)
                if len(pts) < 2:
                    med = minn = ""
                else:
                    distances = [min(math.dist(p, q) for j, q in enumerate(pts) if j != i)
                                 for i, p in enumerate(pts)]
                    med = statistics.median(distances)
                    minn = min(distances)
                w.writerow([
                    run["seed"], site, len(pts),
                    round(nearest, 2), round(med, 2) if med != "" else "",
                    round(minn, 2) if minn != "" else "",
                ])
    with (out_dir / "gaps.csv").open("w", newline="", encoding="utf-8") as f:
        w = csv.writer(f, lineterminator="\n")
        w.writerow(["seed", "pairs_below_64", "largest_empty_radius", "x", "z"])
        for run in runs:
            placed = [(x, z) for _, x, z, r in run["attempts"] if r == "ok"]
            radius, x, z = largest_gap(run["chunks"], run["bounds"], placed)
            w.writerow([run["seed"], window_pairs(placed, 64), round(radius, 2), x, z])


def main(argv=None):
    args = sys.argv[1:] if argv is None else argv
    if len(args) < 2:
        print("usage: python tools/worldgen_report.py OUTDIR RUN_DIR [RUN_DIR ...]", file=sys.stderr)
        return 2
    try:
        runs = [load_run(d) for d in args[1:]]
        seeds = [r["seed"] for r in runs]
        if len(seeds) != len(set(seeds)):
            raise ValueError("duplicate seeds")
        write_reports(args[0], sorted(runs, key=lambda r: r["seed"]))
    except (OSError, ValueError) as e:
        print(f"error: {e}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
