"""Procedural 3D block model & textures for 4.3.0 Coop Recon (Portable Squad Beacon).

Run directly to generate assets, or with --test to verify zero overlap and up-to-date outputs.
"""
import argparse
import hashlib
import json
from PIL import Image

from equipment import ASSETS

TEX_BLOCK = ASSETS / "textures/block"
MODELS_BLOCK = ASSETS / "models/block"
MODELS_ITEM = ASSETS / "models/item"
STATES = ASSETS / "blockstates"

COOP_TEXTURES = (
    "squad_beacon_body",
    "squad_beacon_lens_off",
    "squad_beacon_lens_on",
)


def _h(seed, x, y):
    d = hashlib.blake2b(f"{seed}:{x}:{y}".encode(), digest_size=2).digest()
    return (d[0] | (d[1] << 8)) / 65535.0


def _clamp(v):
    return max(0, min(255, int(round(v))))


def _shade(rgb, delta):
    return tuple(_clamp(c + delta) for c in rgb)


def _new(base=(66, 74, 58), size=32):
    img = Image.new("RGBA", (size, size), (*base, 255))
    return img, img.load()


def _rect(px, x0, y0, x1, y1, color, size=32):
    c = (*color, 255) if len(color) == 3 else color
    for y in range(max(0, y0), min(size, y1)):
        for x in range(max(0, x0), min(size, x1)):
            px[x, y] = c


def _noise(px, seed, base, amp=6, x0=0, y0=0, x1=32, y1=32):
    for y in range(y0, y1):
        for x in range(x0, x1):
            n = (_h(seed, x, y) - 0.5) * 2.0 * amp
            px[x, y] = (*_shade(base, n), 255)


def tex_beacon_body():
    img, px = _new()
    _noise(px, "sbb", (64, 74, 56), amp=6)
    _rect(px, 0, 0, 32, 3, (40, 44, 40))
    _rect(px, 0, 29, 32, 32, (40, 44, 40))
    # High-visibility rescue-orange transponder band
    _rect(px, 2, 11, 30, 19, (214, 112, 32))
    _rect(px, 2, 14, 30, 16, (34, 38, 36))
    # Status panel & rivets
    _rect(px, 11, 21, 21, 26, (32, 38, 36))
    _rect(px, 13, 22, 16, 25, (68, 214, 178))
    _rect(px, 17, 22, 19, 25, (238, 178, 52))
    return img


def tex_beacon_lens(active=False):
    img, px = _new()
    _rect(px, 0, 0, 32, 32, (44, 48, 46))
    if active:
        _noise(px, "sbl1", (74, 244, 216), amp=8, x0=3, y0=3, x1=29, y1=29)
        _rect(px, 8, 8, 24, 24, (192, 255, 246))
    else:
        _noise(px, "sbl0", (72, 102, 98), amp=6, x0=3, y0=3, x1=29, y1=29)
        _rect(px, 8, 8, 24, 24, (96, 128, 122))
    # Protective metal strobe cage bars
    for g in (10, 21):
        _rect(px, 3, g, 29, g + 1, (46, 52, 50))
        _rect(px, g, 3, g + 1, 29, (46, 52, 50))
    return img


def box(x0, y0, z0, x1, y1, z1, tex_map):
    faces = {s: {"texture": f"#{t}", "uv": [0, 0, 16, 16]} for s, t in tex_map.items()}
    return {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": faces}


def all6(tex):
    return {s: tex for s in ("north", "south", "east", "west", "up", "down")}


def validate_no_overlap(name, elements):
    eps = 1e-4
    for i in range(len(elements)):
        a0, a1 = elements[i]["from"], elements[i]["to"]
        for k in range(3):
            assert a1[k] > a0[k] + eps, f"{name}: degenerate element {i} axis {k}"
        for j in range(i + 1, len(elements)):
            b0, b1 = elements[j]["from"], elements[j]["to"]
            if all(min(a1[k], b1[k]) - max(a0[k], b0[k]) > eps for k in range(3)):
                raise AssertionError(f"{name}: overlapping elements {i} {a0}..{a1} and {j} {b0}..{b1}")


def model_squad_beacon():
    el = [
        # 4 folding wide stabilizer feet (y 0..1.2)
        box(2.0, 0.0, 2.0, 4.4, 1.2, 4.4, all6("metal")),
        box(11.6, 0.0, 2.0, 14.0, 1.2, 4.4, all6("metal")),
        box(2.0, 0.0, 11.6, 4.4, 1.2, 14.0, all6("metal")),
        box(11.6, 0.0, 11.6, 14.0, 1.2, 14.0, all6("metal")),
        # Cross base spider frame (y 1.2..2.2, non-overlapping)
        box(3.2, 1.2, 6.8, 12.8, 2.2, 9.2, all6("metal")),
        box(6.8, 1.2, 3.2, 9.2, 2.2, 6.8, all6("metal")),
        box(6.8, 1.2, 9.2, 9.2, 2.2, 12.8, all6("metal")),
        # Main olive-and-orange rugged transponder core (y 2.2..8.6)
        box(4.6, 2.2, 4.6, 11.4, 8.6, 11.4, all6("body")),
        # Upper collar ring (y 8.6..9.6)
        box(5.4, 8.6, 5.4, 10.6, 9.6, 10.6, all6("metal")),
        # Illuminated strobe dome lens (y 9.6..13.2)
        box(6.0, 9.6, 6.0, 10.0, 13.2, 10.0, all6("lens")),
        # Top cap plate over strobe dome (y 13.2..14.0)
        box(5.6, 13.2, 5.6, 10.4, 14.0, 10.4, all6("metal")),
        # Twin side radio antennas rising from body corners (y 8.6..16.0)
        box(4.8, 8.6, 4.8, 5.4, 16.0, 5.4, all6("metal")),
        box(10.6, 8.6, 10.6, 11.2, 16.0, 11.2, all6("metal")),
    ]
    validate_no_overlap("squad_beacon", el)
    base_tex = {
        "particle": "warstuff:block/squad_beacon_body",
        "body": "warstuff:block/squad_beacon_body",
        "metal": "warstuff:block/gear_rack_metal",
        "lens": "warstuff:block/squad_beacon_lens_off",
    }
    models = {
        "squad_beacon_off": {"textures": base_tex, "elements": el},
        "squad_beacon_on": {
            "parent": "warstuff:block/squad_beacon_off",
            "textures": {"lens": "warstuff:block/squad_beacon_lens_on"},
        },
    }
    variants = {}
    for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for active in (False, True):
            m = "squad_beacon_on" if active else "squad_beacon_off"
            variants[f"facing={facing},active={str(active).lower()}"] = {"model": f"warstuff:block/{m}", "y": y}
    return models, {"variants": variants}


def _dump(obj):
    return (json.dumps(obj, indent=2) + "\n").encode("utf-8")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--test", action="store_true")
    args = parser.parse_args()

    textures = {
        "squad_beacon_body": tex_beacon_body(),
        "squad_beacon_lens_off": tex_beacon_lens(False),
        "squad_beacon_lens_on": tex_beacon_lens(True),
    }
    assert set(textures) == set(COOP_TEXTURES)
    block_models, blockstate = model_squad_beacon()
    item_model = {"parent": "warstuff:block/squad_beacon_on"}

    if args.test:
        for name, img in textures.items():
            path = TEX_BLOCK / f"{name}.png"
            assert path.exists(), f"Missing {path}"
            assert Image.open(path).tobytes() == img.tobytes(), f"Stale texture {path}"
        for name, m in block_models.items():
            assert (MODELS_BLOCK / f"{name}.json").read_bytes() == _dump(m)
        assert (STATES / "squad_beacon.json").read_bytes() == _dump(blockstate)
        assert (MODELS_ITEM / "squad_beacon.json").read_bytes() == _dump(item_model)
        print("coop_models --test OK")
        return

    for name, img in textures.items():
        img.save(TEX_BLOCK / f"{name}.png")
    for name, m in block_models.items():
        (MODELS_BLOCK / f"{name}.json").write_bytes(_dump(m))
    (STATES / "squad_beacon.json").write_bytes(_dump(blockstate))
    (MODELS_ITEM / "squad_beacon.json").write_bytes(_dump(item_model))
    print("Generated squad_beacon 3D models & textures.")


if __name__ == "__main__":
    main()
