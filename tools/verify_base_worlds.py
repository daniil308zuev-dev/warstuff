"""Check saved 1.21.1 survival fixtures. See docs/3.8.1.md. Requires nbtlib."""

import argparse
from functools import lru_cache
import gzip
import io
from pathlib import Path
import zlib

import nbtlib


@lru_cache(maxsize=32)
def chunk(world, cx, cz):
    path = world / "region" / f"r.{cx // 32}.{cz // 32}.mca"
    with path.open("rb") as f:
        f.seek(4 * (cx % 32 + 32 * (cz % 32)))
        sector = int.from_bytes(f.read(3), "big")
        if not sector:
            raise ValueError(f"{path}: missing chunk {cx}, {cz}")
        f.seek(sector * 4096)
        size = int.from_bytes(f.read(4), "big")
        compression = f.read(1)[0]
        unpack = {1: gzip.decompress, 2: zlib.decompress, 3: bytes}
        if compression not in unpack:
            raise ValueError(f"{path}: unsupported compression {compression}")
        return nbtlib.File.parse(io.BytesIO(unpack[compression](f.read(size - 1))))


def block(world, x, y, z):
    data = chunk(world, x // 16, z // 16)
    section = next(s for s in data["sections"] if s["Y"] == y // 16)
    states = section["block_states"]
    palette = states["palette"]
    if len(palette) == 1:
        return str(palette[0]["Name"])
    bits = max(4, (len(palette) - 1).bit_length())
    i, offset = divmod((y % 16) * 256 + (z % 16) * 16 + x % 16, 64 // bits)
    value = (int(states["data"][i]) >> (offset * bits)) & ((1 << bits) - 1)
    return str(palette[value]["Name"])


def expect(world, pos, actual, wanted):
    if actual != wanted:
        raise ValueError(f"{world} {pos}: expected {wanted}, found {actual}")


def validate(world, seed):
    level = nbtlib.load(world / "level.dat")["Data"]
    expect(world, "seed", int(level["WorldGenSettings"]["seed"]), seed)
    expect(world, "game mode", int(level["GameType"]), 0)


def base(world):
    validate(world, 350)
    found = {}
    for cx in range(46, 49):
        for cz in range(55, 58):
            for entity in chunk(world, cx, cz)["block_entities"]:
                if entity["id"] != "warstuff:supply_crate":
                    continue
                pos = tuple(int(entity[k]) for k in "xyz")
                expect(world, pos, block(world, *pos), "warstuff:wsupplycrate")
                if block(world, pos[0], pos[1] - 1, pos[2]) in ("minecraft:air", "minecraft:water"):
                    raise ValueError(f"{world}: unsupported crate at {pos}")
                found[pos] = (bool(entity.get("Sealed")), str(entity.get("CardTier", "")),
                              str(entity.get("LootTable", "")))
    expect(world, "cases", found, {
        (764, 64, 903): (True, "green", ""),
        (750, 65, 903): (True, "yellow", ""),
        (757, 65, 905): (False, "", "warstuff:chests/military_base_command"),
    })
    for z, name in [(888, "polished_andesite"), (887, "andesite_stairs"), (889, "stone_bricks")]:
        expect(world, z, block(world, 758, 63, z), "minecraft:" + name)
        for y in (64, 65):
            expect(world, (758, y, z), block(world, 758, y, z), "minecraft:air")
    print(f"{world}: three cases, access tiers, gate and stairs OK")


def paving(world):
    validate(world, 10)
    for z in (-113, -114, -115):
        expect(world, (-318, 75, z), block(world, -318, 75, z), "minecraft:polished_andesite")
    road = [(-319, -116), (-320, -116), (-321, -116), (-320, -114), (-321, -114)]
    ring = [(-855, 427), (-854, 426), (-856, 426), (-855, 425)]
    for y, points in [(75, road), (71, ring)]:
        for x, z in points:
            expect(world, (x, y, z), block(world, x, y, z), "minecraft:tuff_bricks")
    print(f"{world}: all 12 previously overwritten blocks intact")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("seed10", type=Path)
    parser.add_argument("seed350", type=Path, nargs="+")
    args = parser.parse_args()
    paving(args.seed10)
    for path in args.seed350:
        base(path)
