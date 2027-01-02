"""Procedural textures, 3D block models and 3D items for 4.2.0 Field Base.

Run directly to generate assets, or with --test to verify zero overlap and up-to-date outputs.
"""
import argparse
import hashlib
import io
import json
import math
from pathlib import Path
from PIL import Image, ImageDraw

from equipment import ASSETS, png
from patterns import PALETTE

TEX_BLOCK = ASSETS / "textures/block"
TEX_ITEM = ASSETS / "textures/item"
MODELS_BLOCK = ASSETS / "models/block"
MODELS_ITEM = ASSETS / "models/item"
STATES = ASSETS / "blockstates"

COLORS = list(PALETTE)
ART_TEX = "warstuff:item/detector_metal"

FIELD_BASE_TEXTURES = (
    "field_cot_canvas",
    "field_cot_pillow",
    "field_cot_metal",
    "field_table_top",
    "field_table_side",
    "army_locker_front",
    "army_locker_front_open",
    "army_locker_side",
    "army_locker_top",
    "gear_rack_metal",
    "gear_rack_wood",
    "field_floodlight_body",
    "field_floodlight_lens_off",
    "field_floodlight_lens_on",
    "camo_net_forest",
    "camo_net_desert",
    "camo_net_snow",
    "field_transmitter_front_off",
    "field_transmitter_front_on",
    "field_transmitter_side",
    "field_transmitter_top",
    "wall_recon_map_frame",
    "wall_recon_map_board",
)


def _h(seed, x, y):
    d = hashlib.blake2b(f"{seed}:{x}:{y}".encode(), digest_size=2).digest()
    return (d[0] | (d[1] << 8)) / 65535.0


def _clamp(v):
    return max(0, min(255, int(round(v))))


def _shade(rgb, delta):
    return tuple(_clamp(c + delta) for c in rgb)


def _new(base=(70, 70, 70), size=32, alpha=255):
    img = Image.new("RGBA", (size, size), (*base, alpha))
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


# ==================== TEXTURES (32x32) ====================

def tex_cot_canvas():
    img, px = _new()
    _noise(px, "cotc", (92, 102, 66), amp=7)
    # Heavy canvas weave & reinforced stitching hems
    for y in range(0, 32, 4):
        for x in range(32):
            if (x + y) % 2 == 0:
                px[x, y] = (*_shade(px[x, y][:3], -8), 255)
    _rect(px, 0, 0, 32, 2, (62, 70, 44))
    _rect(px, 0, 30, 32, 32, (62, 70, 44))
    _rect(px, 0, 0, 2, 32, (58, 66, 42))
    _rect(px, 30, 0, 32, 32, (58, 66, 42))
    # Brass grommets along rails
    for gy in (4, 12, 20, 27):
        _rect(px, 2, gy, 4, gy + 2, (164, 140, 74))
        _rect(px, 28, gy, 30, gy + 2, (164, 140, 74))
    return img


def tex_cot_pillow():
    img, px = _new()
    _noise(px, "cotp", (156, 146, 112), amp=6)
    # Quilted blanket folds & olive straps
    for y in (6, 16, 25):
        _rect(px, 0, y, 32, y + 1, (124, 114, 86))
    _rect(px, 6, 0, 9, 32, (66, 74, 48))
    _rect(px, 23, 0, 26, 32, (66, 74, 48))
    return img


def tex_cot_metal():
    img, px = _new()
    _noise(px, "cotm", (118, 124, 122), amp=6)
    _rect(px, 0, 0, 32, 2, (74, 80, 78))
    _rect(px, 0, 30, 32, 32, (74, 80, 78))
    for rx in (5, 15, 25):
        _rect(px, rx, 14, rx + 2, 16, (52, 56, 56))
    return img


def tex_table_top():
    img, px = _new()
    _noise(px, "tblt", (112, 92, 62), amp=7)
    # Plywood grain + dark steel corner trim + subtle tactical grid lines
    for y in range(0, 32, 3):
        for x in range(32):
            px[x, y] = (*_shade(px[x, y][:3], -6), 255)
    _rect(px, 0, 0, 32, 2, (56, 62, 54))
    _rect(px, 0, 30, 32, 32, (56, 62, 54))
    _rect(px, 0, 0, 2, 32, (56, 62, 54))
    _rect(px, 30, 0, 32, 32, (56, 62, 54))
    # Subtle green map-mat overlay in center
    _noise(px, "tblm", (58, 76, 58), amp=4, x0=5, y0=5, x1=27, y1=27)
    for g in (10, 16, 22):
        _rect(px, g, 5, g + 1, 27, (72, 94, 72))
        _rect(px, 5, g, 27, g + 1, (72, 94, 72))
    return img


def tex_table_side():
    img, px = _new()
    _noise(px, "tbls", (66, 74, 58), amp=5)
    _rect(px, 0, 0, 32, 3, (46, 52, 42))
    _rect(px, 0, 29, 32, 32, (46, 52, 42))
    for rx in (4, 26):
        _rect(px, rx, 12, rx + 2, 16, (112, 118, 112))
    return img


def tex_locker_front(opened=False):
    img, px = _new()
    _noise(px, "lckf", (76, 86, 66), amp=6)
    # Recessed steel door border
    _rect(px, 0, 0, 32, 2, (44, 50, 40))
    _rect(px, 0, 30, 32, 32, (44, 50, 40))
    _rect(px, 0, 0, 2, 32, (44, 50, 40))
    _rect(px, 30, 0, 32, 32, (44, 50, 40))
    if opened:
        # Dark interior compartment with steel shelf & ammo crate silhouette
        _noise(px, "lcko", (30, 34, 30), amp=4, x0=3, y0=3, x1=29, y1=29)
        _rect(px, 3, 15, 29, 17, (74, 80, 68))
        _rect(px, 6, 8, 18, 15, (86, 98, 62))
        _rect(px, 19, 19, 27, 28, (94, 78, 52))
    else:
        # Louvered military ventilation slots
        for vy in (5, 8, 11):
            _rect(px, 7, vy, 25, vy + 2, (36, 42, 34))
            _rect(px, 7, vy + 2, 25, vy + 3, (96, 108, 84))
        # Nameplate card slot
        _rect(px, 10, 15, 22, 19, (42, 46, 42))
        _rect(px, 11, 16, 21, 18, (206, 200, 174))
        # Vertical padlock handle on right
        _rect(px, 24, 18, 28, 26, (44, 48, 48))
        _rect(px, 25, 19, 27, 25, (148, 154, 150))
        # Bottom louvers
        for vy in (24, 27):
            _rect(px, 7, vy, 21, vy + 1, (38, 44, 36))
    return img


def tex_locker_side():
    img, px = _new()
    _noise(px, "lcks", (68, 78, 58), amp=5)
    _rect(px, 0, 0, 32, 2, (42, 48, 38))
    _rect(px, 0, 30, 32, 32, (42, 48, 38))
    _rect(px, 0, 0, 2, 32, (48, 54, 44))
    _rect(px, 30, 0, 32, 32, (48, 54, 44))
    for rx in (4, 26):
        for ry in (5, 15, 25):
            _rect(px, rx, ry, rx + 2, ry + 2, (98, 108, 88))
    return img


def tex_locker_top():
    img, px = _new()
    _noise(px, "lckt", (62, 70, 54), amp=5)
    _rect(px, 0, 0, 32, 2, (40, 46, 36))
    _rect(px, 0, 30, 32, 32, (40, 46, 36))
    _rect(px, 0, 0, 2, 32, (40, 46, 36))
    _rect(px, 30, 0, 32, 32, (40, 46, 36))
    return img


def tex_gear_rack_metal():
    img, px = _new()
    _noise(px, "grm", (64, 68, 66), amp=5)
    _rect(px, 0, 0, 32, 2, (42, 46, 46))
    _rect(px, 0, 30, 32, 32, (42, 46, 46))
    for hy in (6, 14, 22):
        _rect(px, 14, hy, 18, hy + 2, (34, 36, 36))
    return img


def tex_gear_rack_wood():
    img, px = _new()
    _noise(px, "grw", (102, 82, 54), amp=7)
    for y in range(0, 32, 4):
        _rect(px, 0, y, 32, y + 1, (82, 64, 42))
    _rect(px, 0, 0, 32, 2, (52, 56, 52))
    _rect(px, 0, 30, 32, 32, (52, 56, 52))
    return img


def tex_floodlight_body():
    img, px = _new()
    _noise(px, "flb", (58, 66, 52), amp=5)
    for ry in (4, 10, 16, 22, 28):
        _rect(px, 2, ry, 30, ry + 2, (40, 46, 38))
    # Yellow high-voltage caution strip on housing side
    _rect(px, 4, 12, 28, 16, (194, 158, 38))
    for sx in range(4, 28, 6):
        _rect(px, sx, 12, sx + 3, 16, (34, 36, 34))
    return img


def tex_floodlight_lens(lit=False):
    img, px = _new()
    _rect(px, 0, 0, 32, 32, (42, 46, 44))
    if lit:
        _noise(px, "fll1", (252, 248, 212), amp=6, x0=3, y0=3, x1=29, y1=29)
        _rect(px, 7, 7, 25, 25, (255, 255, 238))
    else:
        _noise(px, "fll0", (128, 138, 144), amp=8, x0=3, y0=3, x1=29, y1=29)
        _rect(px, 8, 8, 24, 24, (152, 162, 168))
    # Protective wire cage grille across lens
    for g in (9, 16, 23):
        _rect(px, 3, g, 29, g + 1, (54, 58, 56))
        _rect(px, g, 3, g + 1, 29, (54, 58, 56))
    return img


def tex_camo_net(variant):
    # Semi-transparent woven military concealment net with realistic alpha cutouts!
    palettes = {
        "forest": ((68, 84, 48), (52, 68, 38), (92, 102, 58), (74, 62, 42)),
        "desert": ((176, 154, 108), (154, 132, 88), (196, 176, 130), (132, 110, 76)),
        "snow": ((218, 224, 228), (192, 200, 206), (236, 240, 244), (154, 164, 172)),
    }
    p = palettes[variant]
    img, px = _new((0, 0, 0), alpha=0)
    # Border structural cord
    _rect(px, 0, 0, 32, 2, p[1])
    _rect(px, 0, 30, 32, 32, p[1])
    _rect(px, 0, 0, 2, 32, p[1])
    _rect(px, 30, 0, 32, 32, p[1])
    # Woven diagonal cord mesh + leaf/scrim cloth patches
    for y in range(2, 30):
        for x in range(2, 30):
            cord = (x + y) % 6 == 0 or (x - y) % 6 == 0
            patch = _h(f"cn_{variant}", x // 2, y // 2)
            if patch > 0.30 or cord:
                idx = int(_h(f"cnc_{variant}", x // 3, y // 3) * 4) % 4
                c = p[idx]
                if cord and patch <= 0.30:
                    c = _shade(p[1], -14)
                px[x, y] = (*_shade(c, (_h("cnj", x, y) - 0.5) * 12), 255)
    return img


def tex_transmitter_front(active=False):
    img, px = _new()
    _noise(px, "txf", (66, 76, 56), amp=5)
    _rect(px, 0, 0, 32, 2, (42, 48, 38))
    _rect(px, 0, 30, 32, 32, (42, 48, 38))
    _rect(px, 0, 0, 2, 32, (42, 48, 38))
    _rect(px, 30, 0, 32, 32, (42, 48, 38))
    # Backlit frequency dial window
    _rect(px, 4, 4, 21, 13, (22, 28, 24))
    if active:
        _rect(px, 5, 5, 20, 12, (44, 142, 76))
        _rect(px, 7, 7, 18, 9, (148, 248, 156))
        _rect(px, 11, 5, 12, 12, (236, 86, 52))
    else:
        _rect(px, 5, 5, 20, 12, (34, 46, 38))
        _rect(px, 11, 5, 12, 12, (112, 54, 42))
    # Status LEDs on upper right
    _rect(px, 23, 5, 28, 8, (88, 240, 88) if active else (46, 58, 46))
    _rect(px, 23, 10, 28, 13, (242, 178, 48) if active else (58, 46, 42))
    # Speaker grille on lower left
    for sy in (17, 20, 23, 26):
        _rect(px, 4, sy, 16, sy + 2, (34, 38, 32))
    # Tuning rotary knobs on lower right
    _rect(px, 19, 17, 24, 22, (36, 40, 40))
    _rect(px, 20, 18, 23, 21, (118, 124, 120))
    _rect(px, 25, 17, 29, 21, (36, 40, 40))
    _rect(px, 20, 24, 28, 28, (42, 46, 44))
    return img


def tex_transmitter_side():
    img, px = _new()
    _noise(px, "txs", (60, 70, 52), amp=5)
    for vy in (6, 10, 14, 18, 22):
        _rect(px, 6, vy, 26, vy + 2, (38, 44, 34))
    return img


def tex_transmitter_top():
    img, px = _new()
    _noise(px, "txt", (64, 74, 54), amp=5)
    _rect(px, 0, 0, 32, 2, (42, 48, 38))
    _rect(px, 0, 30, 32, 32, (42, 48, 38))
    # Carrying handle brackets
    _rect(px, 6, 12, 26, 16, (44, 48, 46))
    return img


def tex_wall_map_frame():
    img, px = _new()
    _noise(px, "wmf", (96, 68, 42), amp=6)
    _rect(px, 0, 0, 32, 2, (62, 42, 26))
    _rect(px, 0, 30, 32, 32, (62, 42, 26))
    for rx in (4, 16, 27):
        _rect(px, rx, 14, rx + 2, 16, (182, 152, 74))
    return img


def tex_wall_map_board():
    img, px = _new()
    # Warm tactical corkboard & faded parchment backing
    _noise(px, "wmb", (214, 194, 148), amp=8)
    _rect(px, 0, 0, 32, 2, (88, 62, 38))
    _rect(px, 0, 30, 32, 32, (88, 62, 38))
    _rect(px, 0, 0, 2, 32, (88, 62, 38))
    _rect(px, 30, 0, 32, 32, (88, 62, 38))
    for g in (8, 16, 24):
        _rect(px, g, 2, g + 1, 30, (176, 158, 118))
        _rect(px, 2, g, 30, g + 1, (176, 158, 118))
    return img


# ==================== GEOMETRY HELPERS & OVERLAP CHECKER ====================

def box(x0, y0, z0, x1, y1, z1, tex_map, uv_full=True, rot=None):
    faces = {}
    for side, tex in tex_map.items():
        if isinstance(tex, tuple):
            t, uv = tex
            faces[side] = {"texture": f"#{t}", "uv": list(uv)}
        else:
            f = {"texture": f"#{tex}"}
            if uv_full:
                f["uv"] = [0, 0, 16, 16]
            faces[side] = f
    el = {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": faces}
    if rot:
        el["rotation"] = rot
    return el


def all6(tex, uv_full=True):
    return {s: tex for s in ("north", "south", "east", "west", "up", "down")}


def validate_no_overlap(name, elements):
    eps = 1e-4
    axis_aligned = [e for e in elements if "rotation" not in e]
    for i in range(len(axis_aligned)):
        a0, a1 = axis_aligned[i]["from"], axis_aligned[i]["to"]
        for k in range(3):
            assert a1[k] > a0[k] + eps, f"{name}: degenerate element {i} axis {k}"
        for j in range(i + 1, len(axis_aligned)):
            b0, b1 = axis_aligned[j]["from"], axis_aligned[j]["to"]
            if all(min(a1[k], b1[k]) - max(a0[k], b0[k]) > eps for k in range(3)):
                raise AssertionError(f"{name}: overlapping elements {i} {a0}..{a1} and {j} {b0}..{b1}")


def make_item_box(parts, x, y, z, w, h, d, color_char):
    idx = COLORS.index(color_char)
    u = idx % 16
    v = idx // 16
    uv = [u + 0.2, v + 0.2, u + 0.8, v + 0.8]
    faces = {s: {"texture": "#metal", "uv": uv} for s in ("south", "north", "east", "west", "up", "down")}
    parts.append({"from": [round(x, 3), round(y, 3), round(z, 3)],
                  "to": [round(x + w, 3), round(y + h, 3), round(z + d, 3)],
                  "faces": faces})


def separate_3d(name, parts, display):
    validate_no_overlap(name, parts)
    return {
        "loader": "neoforge:separate_transforms",
        "gui_light": "front",
        "textures": {"layer0": f"warstuff:item/{name}", "particle": f"warstuff:item/{name}"},
        "base": {
            "textures": {"metal": ART_TEX, "particle": f"warstuff:item/{name}"},
            "display": display,
            "elements": parts,
        },
        "perspectives": {
            "gui": {"parent": "minecraft:item/generated", "textures": {"layer0": f"warstuff:item/{name}"}},
        },
    }


# ==================== 3D BLOCK MODELS ====================

def model_field_cot():
    # Foot half (z 0..16, extends south to meet head at z=0, end bar at z=15)
    # Aluminum folding legs + taut olive canvas sling
    def cot_half(is_head):
        el = []
        # 4 slim folding legs (y 0..6.5)
        for lx in (1.5, 13.3):
            for lz in (2.0, 12.8):
                el.append(box(lx, 0, lz, lx + 1.2, 6.5, lz + 1.2, all6("metal")))
        # Cross tie bars under cot (y 2.5..3.5, cleanly between legs x 2.7..13.3)
        el.append(box(2.7, 2.5, 2.2, 13.3, 3.5, 3.0, all6("metal")))
        el.append(box(2.7, 2.5, 13.0, 13.3, 3.5, 13.8, all6("metal")))
        # Side aluminum rails (y 6.5..8.0)
        el.append(box(1.2, 6.5, 0.0, 2.4, 8.0, 16.0, all6("metal")))
        el.append(box(13.6, 6.5, 0.0, 14.8, 8.0, 16.0, all6("metal")))
        # Outer end steel crossbar (at z=0..1.2 for head, z=14.8..16 for foot)
        if is_head:
            el.append(box(2.4, 6.5, 0.0, 13.6, 8.0, 1.2, all6("metal")))
            el.append(box(2.4, 6.8, 1.2, 13.6, 8.0, 16.0, all6("canvas")))
            # Rolled military khaki pillow/sleeping roll at head (z 1.8..6.8, y 8.0..10.6)
            el.append(box(2.8, 8.0, 1.8, 13.2, 10.6, 6.8, all6("pillow")))
        else:
            el.append(box(2.4, 6.5, 14.8, 13.6, 8.0, 16.0, all6("metal")))
            el.append(box(2.4, 6.8, 0.0, 13.6, 8.0, 14.8, all6("canvas")))
        validate_no_overlap(f"field_cot_{'head' if is_head else 'foot'}", el)
        return {
            "textures": {
                "particle": "warstuff:block/field_cot_canvas",
                "canvas": "warstuff:block/field_cot_canvas",
                "pillow": "warstuff:block/field_cot_pillow",
                "metal": "warstuff:block/field_cot_metal",
            },
            "elements": el,
        }

    models = {"field_cot_foot": cot_half(False), "field_cot_head": cot_half(True)}
    variants = {}
    for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for part in ("foot", "head"):
            variants[f"facing={facing},part={part}"] = {"model": f"warstuff:block/field_cot_{part}", "y": y}
    return models, {"variants": variants}


def model_field_table():
    # Tactical connecting HQ table (left/right booleans merge adjacent tabletops cleanly!)
    models = {}
    for left in (False, True):
        for right in (False, True):
            suffix = ("_l" if left else "") + ("_r" if right else "")
            name = "field_table" + (suffix or "_single")
            el = []
            # Top slab (y 14..16), extends to edge when connected!
            x0 = 0.0 if left else 0.5
            x1 = 16.0 if right else 15.5
            el.append(box(x0, 14.0, 0.5, x1, 16.0, 15.5, {
                "up": "top", "down": "side", "north": "side", "south": "side", "east": "side", "west": "side"
            }))
            # Apron rail under tabletop (y 12.2..14.0)
            el.append(box(x0 + 0.5 if not left else 0.0, 12.2, 1.5, x1 - 0.5 if not right else 16.0, 14.0, 2.5, all6("side")))
            el.append(box(x0 + 0.5 if not left else 0.0, 12.2, 13.5, x1 - 0.5 if not right else 16.0, 14.0, 14.5, all6("side")))
            # Folding tubular steel legs on unconnected ends!
            if not left:
                el.append(box(1.2, 0.0, 1.5, 2.6, 12.2, 2.9, all6("metal")))
                el.append(box(1.2, 0.0, 13.1, 2.6, 12.2, 14.5, all6("metal")))
                el.append(box(1.4, 3.0, 2.9, 2.4, 4.0, 13.1, all6("metal")))
            if not right:
                el.append(box(13.4, 0.0, 1.5, 14.8, 12.2, 2.9, all6("metal")))
                el.append(box(13.4, 0.0, 13.1, 14.8, 12.2, 14.5, all6("metal")))
                el.append(box(13.6, 3.0, 2.9, 14.6, 4.0, 13.1, all6("metal")))
            # Bottom rear stretcher bar connecting legs/spans
            sx0 = 0.0 if left else 2.6
            sx1 = 16.0 if right else 13.4
            el.append(box(sx0, 3.0, 13.4, sx1, 4.0, 14.2, all6("metal")))
            validate_no_overlap(name, el)
            models[name] = {
                "textures": {
                    "particle": "warstuff:block/field_table_top",
                    "top": "warstuff:block/field_table_top",
                    "side": "warstuff:block/field_table_side",
                    "metal": "warstuff:block/field_cot_metal",
                },
                "elements": el,
            }
    variants = {}
    for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for left in (False, True):
            for right in (False, True):
                suffix = ("_l" if left else "") + ("_r" if right else "")
                m = "field_table" + (suffix or "_single")
                variants[f"facing={facing},left={str(left).lower()},right={str(right).lower()}"] = {
                    "model": f"warstuff:block/{m}", "y": y
                }
    return models, {"variants": variants}


def model_army_locker():
    # Tall 2-block steel military locker (facing=NORTH means door faces NORTH -Z!)
    def locker_half(upper, opened):
        el = []
        if not upper:
            # Raised heavy steel plinth base (y 0..1.5)
            el.append(box(1.2, 0.0, 1.5, 14.8, 1.5, 15.0, all6("top")))
            y0, y1 = 1.5, 16.0
        else:
            y0, y1 = 0.0, 15.5
        # Main cabinet body (z 2.2..15.0)
        el.append(box(1.0, y0, 2.2, 15.0, y1, 15.0, {
            "north": "front_open" if opened else "front",
            "south": "side", "east": "side", "west": "side", "up": "top", "down": "top",
        }))
        if not opened:
            # Slightly proud recessed steel door panel + latch handle (z 1.4..2.2)
            el.append(box(1.6, y0 + 0.4, 1.4, 14.4, y1 - 0.4, 2.2, {
                "north": "front", "south": "side", "east": "side", "west": "side", "up": "top", "down": "top"
            }))
            if not upper:
                el.append(box(11.6, 11.0, 0.8, 12.6, 15.0, 1.4, all6("metal")))
        else:
            # Swung-open door leaf on left hinge (x 1.0..2.2, z 0.0..2.2)
            el.append(box(1.0, y0 + 0.4, 0.0, 2.2, y1 - 0.4, 2.2, all6("side")))
        if upper:
            # Top overhanging protective cap lip (y 15.5..16.0)
            el.append(box(0.8, 15.5, 1.6, 15.2, 16.0, 15.2, all6("top")))
        name = f"army_locker_{'upper' if upper else 'lower'}{'_open' if opened else ''}"
        validate_no_overlap(name, el)
        return name, {
            "textures": {
                "particle": "warstuff:block/army_locker_front",
                "front": "warstuff:block/army_locker_front",
                "front_open": "warstuff:block/army_locker_front_open",
                "side": "warstuff:block/army_locker_side",
                "top": "warstuff:block/army_locker_top",
                "metal": "warstuff:block/field_cot_metal",
            },
            "elements": el,
        }

    models = {}
    for upper in (False, True):
        for opened in (False, True):
            k, m = locker_half(upper, opened)
            models[k] = m
    variants = {}
    for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for half in ("lower", "upper"):
            for opened in (False, True):
                m = f"army_locker_{half}{'_open' if opened else ''}"
                variants[f"facing={facing},half={half},open={str(opened).lower()}"] = {
                    "model": f"warstuff:block/{m}", "y": y
                }
    return models, {"variants": variants}


def model_gear_rack():
    # Open 2-block-tall tactical armor & weapon rack (facing=NORTH faces player at -Z)
    lower = [
        # Heavy wood-and-steel base plinth (y 0..2.0)
        box(1.0, 0.0, 2.0, 15.0, 2.0, 14.0, all6("wood")),
        # Rear vertical twin steel posts (y 2..16, z 11.5..13.0)
        box(2.0, 2.0, 11.5, 3.5, 16.0, 13.0, all6("metal")),
        box(12.5, 2.0, 11.5, 14.0, 16.0, 13.0, all6("metal")),
        # Central armor mannequin spine post (x 7.2..8.8, y 2..16, z 8.0..9.6)
        box(7.2, 2.0, 8.0, 8.8, 16.0, 9.6, all6("metal")),
        # Cross tie beam at mid-height (x 3.5..12.5, y 8..9.2, z 11.8..12.8)
        box(3.5, 8.0, 11.8, 12.5, 9.2, 12.8, all6("metal")),
        # Side weapon barrel rest clip on right post
        box(11.6, 10.0, 7.5, 14.2, 11.2, 11.5, all6("metal")),
    ]
    validate_no_overlap("gear_rack_lower", lower)

    upper = [
        # Rear twin posts continuing up (y 0..14.5)
        box(2.0, 0.0, 11.5, 3.5, 14.5, 13.0, all6("metal")),
        box(12.5, 0.0, 11.5, 14.0, 14.5, 13.0, all6("metal")),
        # Top frame crossbar (y 14.5..16.0)
        box(1.5, 14.5, 11.2, 14.5, 16.0, 13.3, all6("metal")),
        # Central armor spine & shoulder hanger crossbar (y 0..10.5)
        box(7.2, 0.0, 8.0, 8.8, 10.5, 9.6, all6("metal")),
        # Shoulder vest crossbar (x 3.5..12.5, y 5.5..7.0, z 8.2..9.4 -> split around spine!)
        box(3.5, 5.5, 8.2, 7.2, 7.0, 9.4, all6("wood")),
        box(8.8, 5.5, 8.2, 12.5, 7.0, 9.4, all6("wood")),
        # Helmet display pad on top of central post (y 10.5..12.0)
        box(6.0, 10.5, 6.8, 10.0, 12.0, 10.8, all6("wood")),
        # Top tie bar linking spine to rear frame
        box(7.4, 14.5, 8.2, 8.6, 15.8, 11.2, all6("metal")),
    ]
    validate_no_overlap("gear_rack_upper", upper)

    tex = {
        "particle": "warstuff:block/gear_rack_metal",
        "metal": "warstuff:block/gear_rack_metal",
        "wood": "warstuff:block/gear_rack_wood",
    }
    models = {
        "gear_rack_lower": {"textures": tex, "elements": lower},
        "gear_rack_upper": {"textures": tex, "elements": upper},
    }
    variants = {}
    for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for half in ("lower", "upper"):
            variants[f"facing={facing},half={half}"] = {"model": f"warstuff:block/gear_rack_{half}", "y": y}
    return models, {"variants": variants}


def model_field_floodlight():
    # Portable tripod halogen floodlight (facing=NORTH shines lens toward NORTH -Z!)
    el = [
        # Heavy tripod foot pads on floor (y 0..1.2)
        box(2.0, 0.0, 2.0, 4.2, 1.2, 4.2, all6("metal")),
        box(11.8, 0.0, 2.0, 14.0, 1.2, 4.2, all6("metal")),
        box(6.9, 0.0, 12.2, 9.1, 1.2, 14.4, all6("metal")),
        # Vertical lower tripod struts + angled visual collar (non-overlapping)
        box(2.6, 1.2, 2.6, 3.6, 4.5, 3.6, all6("metal")),
        box(12.4, 1.2, 2.6, 13.4, 4.5, 3.6, all6("metal")),
        box(7.5, 1.2, 12.8, 8.5, 4.5, 13.8, all6("metal")),
        # Tripod central hub & horizontal spider arms (y 4.5..5.6)
        box(3.6, 4.5, 2.6, 7.2, 5.5, 3.6, all6("metal")),
        box(8.8, 4.5, 2.6, 12.4, 5.5, 3.6, all6("metal")),
        box(7.2, 4.5, 2.6, 8.8, 5.8, 12.8, all6("metal")),
        # Telescoping vertical steel mast (y 5.8..10.2)
        box(7.3, 5.8, 7.3, 8.7, 10.2, 8.7, all6("metal")),
        # U-shaped swivel yoke bracket (y 10.2..11.2 + side arms)
        box(3.2, 10.2, 7.4, 12.8, 11.2, 8.6, all6("metal")),
        box(3.2, 11.2, 7.4, 4.0, 14.2, 8.6, all6("metal")),
        box(12.0, 11.2, 7.4, 12.8, 14.2, 8.6, all6("metal")),
        # Rectangular halogen floodlight housing (x 4..12, y 11.2..15.8, z 5.6..10.6)
        box(4.0, 11.2, 5.6, 12.0, 15.8, 10.6, {
            "north": "lens", "south": "body", "east": "body", "west": "body", "up": "body", "down": "body"
        }),
        # Top carry handle & glare hood visor (z 4.4..5.6, y 15.2..15.8)
        box(4.2, 15.2, 4.4, 11.8, 15.8, 5.6, all6("body")),
    ]
    validate_no_overlap("field_floodlight", el)
    base_tex = {
        "particle": "warstuff:block/field_floodlight_body",
        "body": "warstuff:block/field_floodlight_body",
        "metal": "warstuff:block/gear_rack_metal",
        "lens": "warstuff:block/field_floodlight_lens_off",
    }
    models = {
        "field_floodlight_off": {"textures": base_tex, "elements": el},
        "field_floodlight_on": {
            "parent": "warstuff:block/field_floodlight_off",
            "textures": {"lens": "warstuff:block/field_floodlight_lens_on"},
        },
    }
    variants = {}
    for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for lit in (False, True):
            m = "field_floodlight_on" if lit else "field_floodlight_off"
            variants[f"facing={facing},lit={str(lit).lower()}"] = {"model": f"warstuff:block/{m}", "y": y}
    return models, {"variants": variants}


def model_camo_net_canopy():
    # Thin horizontal stretched camouflage canopy panel near top of block (y 13.5..15.5) with cutout mesh!
    el = [
        box(0.0, 14.0, 0.0, 16.0, 15.5, 16.0, all6("net")),
        # Subtle sagging inner weave layer at center for 3D depth
        box(2.0, 13.2, 2.0, 14.0, 14.0, 14.0, all6("net")),
    ]
    validate_no_overlap("camo_net_canopy", el)
    models = {}
    variants = {}
    for idx, biome in enumerate(("forest", "desert", "snow")):
        name = f"camo_net_canopy_{biome}"
        models[name] = {
            "render_type": "minecraft:cutout",
            "textures": {
                "particle": f"warstuff:block/camo_net_{biome}",
                "net": f"warstuff:block/camo_net_{biome}",
            },
            "elements": el,
        }
        variants[f"camo={idx}"] = {"model": f"warstuff:block/{name}"}
    return models, {"variants": variants}


def model_field_transmitter():
    # Tactical HQ radio transceiver with angled dial face, side handset & whip antenna!
    el = [
        # Rubber feet (y 0..0.8)
        box(2.2, 0.0, 3.5, 4.0, 0.8, 5.2, all6("metal")),
        box(12.0, 0.0, 3.5, 13.8, 0.8, 5.2, all6("metal")),
        box(2.2, 0.0, 11.2, 4.0, 0.8, 13.0, all6("metal")),
        box(12.0, 0.0, 11.2, 13.8, 0.8, 13.0, all6("metal")),
        # Main olive steel transceiver chassis (y 0.8..8.8, z 3.2..13.4)
        box(1.8, 0.8, 3.2, 14.2, 8.8, 13.4, {
            "north": "front", "south": "side", "east": "side", "west": "side", "up": "top", "down": "top"
        }),
        # Side mounted radio handset cradle (west side x 0.6..1.8)
        box(0.6, 2.2, 5.0, 1.8, 7.2, 8.2, all6("metal")),
        # Top carry handle rails (y 8.8..10.2)
        box(3.5, 8.8, 6.6, 4.5, 10.2, 7.6, all6("metal")),
        box(11.5, 8.8, 6.6, 12.5, 10.2, 7.6, all6("metal")),
        box(3.5, 10.2, 6.6, 12.5, 11.0, 7.6, all6("metal")),
        # Rear right antenna mount + tall whip antenna (y 8.8..16.0)
        box(11.8, 8.8, 10.4, 13.4, 10.6, 12.0, all6("metal")),
        box(12.3, 10.6, 10.9, 12.9, 16.0, 11.5, all6("metal")),
    ]
    validate_no_overlap("field_transmitter", el)
    base_tex = {
        "particle": "warstuff:block/field_transmitter_front_off",
        "front": "warstuff:block/field_transmitter_front_off",
        "side": "warstuff:block/field_transmitter_side",
        "top": "warstuff:block/field_transmitter_top",
        "metal": "warstuff:block/gear_rack_metal",
    }
    models = {
        "field_transmitter_off": {"textures": base_tex, "elements": el},
        "field_transmitter_on": {
            "parent": "warstuff:block/field_transmitter_off",
            "textures": {"front": "warstuff:block/field_transmitter_front_on"},
        },
    }
    variants = {}
    for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for active in (False, True):
            m = "field_transmitter_on" if active else "field_transmitter_off"
            variants[f"facing={facing},active={str(active).lower()}"] = {"model": f"warstuff:block/{m}", "y": y}
    return models, {"variants": variants}


def model_wall_recon_map():
    # Wall-mounted HQ tactical map backing board & wooden rollers (facing=NORTH faces player at -Z, mounted on wall at +Z!)
    # WallReconMapRenderer draws the full live 2.4 x 1.6 block map slightly in front of this board!
    el = [
        # Main backing board mounted flush against south wall (z 14.5..16.0)
        box(0.0, 1.0, 14.5, 16.0, 15.0, 16.0, {
            "north": "board", "south": "frame", "east": "frame", "west": "frame", "up": "frame", "down": "frame"
        }),
        # Top & bottom wooden map roller bars (proud z 13.6..16.0)
        box(0.0, 15.0, 13.8, 16.0, 16.0, 16.0, all6("frame")),
        box(0.0, 0.0, 13.8, 16.0, 1.0, 16.0, all6("frame")),
    ]
    validate_no_overlap("wall_recon_map", el)
    models = {
        "wall_recon_map": {
            "textures": {
                "particle": "warstuff:block/wall_recon_map_board",
                "frame": "warstuff:block/wall_recon_map_frame",
                "board": "warstuff:block/wall_recon_map_board",
            },
            "elements": el,
        }
    }
    variants = {}
    for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        variants[f"facing={facing}"] = {"model": "warstuff:block/wall_recon_map", "y": y}
    return models, {"variants": variants}


# ==================== 3D ITEMS (CAMO NET KITS + BLOCK ITEMS) ====================

def net_icon(size_tier, badge):
    """One roll, two rolls or a stack of three on poles: the count shows the size."""
    grid = [["."] * 32 for _ in range(32)]
    place = (((3, 11, 26),), ((3, 5, 26), (3, 17, 26)), ((8, 1, 16), (1, 13, 15), (16, 13, 15)))[size_tier]
    for left, top, width in place:
        for y in range(12):
            cut = (4, 2, 1, 1, 0, 0, 0, 0, 1, 1, 2, 4)[y]
            for x in range(cut, width - cut):
                edge = y in (0, 11) or x in (cut, width - cut - 1)
                # Netting with a light upper side, dark holes and a shaded belly.
                tone = "#" if edge else "0" if (x + y) % 4 == 0 and (x - y) % 4 == 0 else \
                    "hgggffffee"[y - 1] if (x * 3 + y * 5) % 7 else "feeefeeeff"[y - 1]
                grid[top + y][left + x] = tone
        for strap in ((width // 2 - 1,) if width < 20 else (5, width - 8)):
            for y in range(12):
                for x in range(strap, strap + 3):
                    grid[top + y][left + x] = "#" if y in (0, 11) else badge
    if size_tier == 2:
        for y, tone in ((26, "y"), (27, "w"), (29, "y"), (30, "w")):
            for x in range(2, 30):
                grid[y][x] = tone if 2 < x < 29 else "#"
    return png(["".join(row) for row in grid])


def manual_icon():
    """An olive field manual with a white star, a red spine and worn page edges."""
    img = Image.new("RGBA", (32, 32))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((4, 2, 28, 30), 2, fill="#20261b")
    d.rectangle((7, 26, 27, 28), fill="#d9cba0")
    d.line((8, 27, 27, 27), fill="#a8966b")
    d.rectangle((8, 3, 27, 25), fill="#59663c")
    d.line((8, 3, 27, 3), fill="#84935a")
    d.line((27, 4, 27, 25), fill="#3e4a2b")
    d.rectangle((5, 3, 8, 28), fill="#9c3b2b")
    d.line((5, 3, 5, 28), fill="#c65a41")
    for y in (7, 23):
        d.line((5, y, 8, y), fill="#e0b45a")
    star = []
    for i in range(10):
        radius = 6.4 if i % 2 == 0 else 2.7
        star.append((17.5 + radius * math.sin(math.pi * i / 5), 11.5 - radius * math.cos(math.pi * i / 5)))
    d.polygon(star, fill="#f0e8cf")
    d.rectangle((12, 20, 23, 21), fill="#e0b45a")
    d.point(((26, 5), (11, 24), (25, 18), (10, 5)), fill="#7d8a55")
    out = io.BytesIO()
    img.save(out, "PNG")
    return out.getvalue()


def item_camo_net_kit(name, size_tier):
    # 3D rolled camo net bundles (small 2x2, medium 3x3, large 5x5): one, two or three rolls
    c1, c2 = ("g", "f")
    badge = ("6", "c", "q")[size_tier]
    parts = []
    b = lambda x, y, z, w, h, d, c: make_item_box(parts, x, y, z, w, h, d, c)
    bw, bd = 8.4, 3.2
    x0 = 8.0 - bw / 2.0
    for y0, z0 in (((5.5, 6.4),), ((5.5, 4.6), (5.5, 8.2)), ((5.5, 4.6), (5.5, 8.2), (9.4, 6.4)))[size_tier]:
        s1 = x0 + bw * 0.24
        s2 = x0 + bw * 0.76 - 0.7
        b(x0, y0, z0, s1 - x0, bd, bd, c1)
        b(s1 + 0.7, y0, z0, s2 - (s1 + 0.7), bd, bd, c2)
        b(s2 + 0.7, y0, z0, (x0 + bw) - (s2 + 0.7), bd, bd, c1)
        # Straps in the color of the size
        b(s1, y0 - 0.2, z0 - 0.15, 0.7, bd + 0.4, bd + 0.3, badge)
        b(s2, y0 - 0.2, z0 - 0.15, 0.7, bd + 0.4, bd + 0.3, badge)
    # Folded wooden support stakes bundled cleanly below straps
    if size_tier >= 1:
        b(x0 - 0.8, 4.3, 7.3, bw + 1.6, 0.9, 1.4, "8")
    display = {
        "firstperson_righthand": {"rotation": [12, 22, -8], "translation": [0.4, 2.0, 0.2], "scale": [0.58, 0.58, 0.58]},
        "firstperson_lefthand": {"rotation": [12, -22, 8], "translation": [0.4, 2.0, 0.2], "scale": [0.58, 0.58, 0.58]},
        "thirdperson_righthand": {"rotation": [18, 0, 0], "translation": [0.0, 1.4, 0.8], "scale": [0.56, 0.56, 0.56]},
        "thirdperson_lefthand": {"rotation": [18, 0, 0], "translation": [0.0, 1.4, 0.8], "scale": [0.56, 0.56, 0.56]},
        "ground": {"rotation": [0, 0, 0], "translation": [0.0, 1.5, 0.0], "scale": [0.52, 0.52, 0.52]},
        "fixed": {"rotation": [0, 0, 0], "translation": [0.0, 0.0, 0.0], "scale": [0.76, 0.76, 0.76]},
    }
    return net_icon(size_tier, badge), separate_3d(name, parts, display)


def block_item_model(block_model):
    return {"parent": f"warstuff:block/{block_model}"}


def _dump(obj):
    return (json.dumps(obj, indent=2) + "\n").encode("utf-8")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--test", action="store_true")
    args = parser.parse_args()

    textures = {
        "field_cot_canvas": tex_cot_canvas(),
        "field_cot_pillow": tex_cot_pillow(),
        "field_cot_metal": tex_cot_metal(),
        "field_table_top": tex_table_top(),
        "field_table_side": tex_table_side(),
        "army_locker_front": tex_locker_front(False),
        "army_locker_front_open": tex_locker_front(True),
        "army_locker_side": tex_locker_side(),
        "army_locker_top": tex_locker_top(),
        "gear_rack_metal": tex_gear_rack_metal(),
        "gear_rack_wood": tex_gear_rack_wood(),
        "field_floodlight_body": tex_floodlight_body(),
        "field_floodlight_lens_off": tex_floodlight_lens(False),
        "field_floodlight_lens_on": tex_floodlight_lens(True),
        "camo_net_forest": tex_camo_net("forest"),
        "camo_net_desert": tex_camo_net("desert"),
        "camo_net_snow": tex_camo_net("snow"),
        "field_transmitter_front_off": tex_transmitter_front(False),
        "field_transmitter_front_on": tex_transmitter_front(True),
        "field_transmitter_side": tex_transmitter_side(),
        "field_transmitter_top": tex_transmitter_top(),
        "wall_recon_map_frame": tex_wall_map_frame(),
        "wall_recon_map_board": tex_wall_map_board(),
    }
    assert set(textures) == set(FIELD_BASE_TEXTURES)

    block_models = {}
    blockstates = {}
    for bs_name, fn in (
        ("field_cot", model_field_cot),
        ("field_table", model_field_table),
        ("army_locker", model_army_locker),
        ("gear_rack", model_gear_rack),
        ("field_floodlight", model_field_floodlight),
        ("camo_net_canopy", model_camo_net_canopy),
        ("field_transmitter", model_field_transmitter),
        ("wall_recon_map", model_wall_recon_map),
    ):
        ms, bs = fn()
        block_models.update(ms)
        blockstates[bs_name] = bs

    item_pngs = {}
    item_models = {
        "field_cot": block_item_model("field_cot_head"),
        "field_table": block_item_model("field_table_single"),
        "army_locker": block_item_model("army_locker_lower"),
        "gear_rack": block_item_model("gear_rack_upper"),
        "field_floodlight": block_item_model("field_floodlight_off"),
        "field_transmitter": block_item_model("field_transmitter_off"),
        "wall_recon_map": block_item_model("wall_recon_map"),
    }
    for tier, name in enumerate(("camo_net_small", "camo_net_medium", "camo_net_large")):
        p, m = item_camo_net_kit(name, tier)
        item_pngs[name] = p
        item_models[name] = m
    item_pngs["field_manual"] = manual_icon()
    item_models["field_manual"] = {"parent": "minecraft:item/generated",
                                  "textures": {"layer0": "warstuff:item/field_manual"}}

    if args.test:
        for name, img in textures.items():
            path = TEX_BLOCK / f"{name}.png"
            assert path.exists(), f"Missing {path}"
            assert Image.open(path).tobytes() == img.tobytes(), f"Stale texture {path}"
        for name, m in block_models.items():
            assert (MODELS_BLOCK / f"{name}.json").read_bytes() == _dump(m), f"Stale block model {name}"
        for name, bs in blockstates.items():
            assert (STATES / f"{name}.json").read_bytes() == _dump(bs), f"Stale blockstate {name}"
        for name, p in item_pngs.items():
            assert (TEX_ITEM / f"{name}.png").read_bytes() == p, f"Stale item png {name}"
        for name, m in item_models.items():
            assert (MODELS_ITEM / f"{name}.json").read_bytes() == _dump(m), f"Stale item model {name}"
        print("field_base_models --test OK")
        return

    for name, img in textures.items():
        img.save(TEX_BLOCK / f"{name}.png")
    for name, m in block_models.items():
        (MODELS_BLOCK / f"{name}.json").write_bytes(_dump(m))
    for name, bs in blockstates.items():
        (STATES / f"{name}.json").write_bytes(_dump(bs))
    for name, p in item_pngs.items():
        (TEX_ITEM / f"{name}.png").write_bytes(p)
    for name, m in item_models.items():
        (MODELS_ITEM / f"{name}.json").write_bytes(_dump(m))
    print(f"Generated {len(textures)} textures, {len(block_models)} block models, {len(blockstates)} blockstates, {len(item_models)} item models.")


if __name__ == "__main__":
    main()
