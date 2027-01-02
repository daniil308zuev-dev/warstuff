"""Procedural textures, 3D block models, CBRN armor layers and 3D items for 4.1.0 Hazard Zone.

Run directly to generate assets, or with --test to verify zero overlap and up-to-date outputs.
"""
import argparse
import hashlib
import json
from pathlib import Path
from PIL import Image

from equipment import ASSETS, png, emit
from patterns import PALETTE
from uniforms import ARMOR, layer

TEX_BLOCK = ASSETS / "textures/block"
TEX_ITEM = ASSETS / "textures/item"
TEX_ARMOR = ASSETS / "textures/models/armor"
TEX_EFFECT = ASSETS / "textures/mob_effect"
MODELS_BLOCK = ASSETS / "models/block"
MODELS_ITEM = ASSETS / "models/item"
STATES = ASSETS / "blockstates"

COLORS = list(PALETTE)
ART_TEX = "warstuff:item/detector_metal"

HAZARD_TEXTURES = (
    "hazard_barrel_side",
    "hazard_barrel_leaking",
    "hazard_barrel_top",
    "hazard_barrel_tape",
)

# High-visibility CBRN yellow-olive hazmat palette (maps cloth ramp efghi -> CBRN yellow-gold).
HAZMAT_DYE = str.maketrans("efghi", "abcdd")


def _h(seed, x, y):
    d = hashlib.blake2b(f"{seed}:{x}:{y}".encode(), digest_size=2).digest()
    return (d[0] | (d[1] << 8)) / 65535.0


def _clamp(v):
    return max(0, min(255, int(round(v))))


def _shade(rgb, delta):
    return tuple(_clamp(c + delta) for c in rgb)


def _new(base=(70, 70, 70), size=32):
    img = Image.new("RGBA", (size, size), (*base, 255))
    return img, img.load()


def _rect(px, x0, y0, x1, y1, color, size=32):
    c = (*color, 255) if len(color) == 3 else color
    for y in range(max(0, y0), min(size, y1)):
        for x in range(max(0, x0), min(size, x1)):
            px[x, y] = c


def _noise_fill(px, seed, base, amp=6, x0=0, y0=0, x1=32, y1=32):
    for y in range(y0, y1):
        for x in range(x0, x1):
            n = (_h(seed, x, y) - 0.5) * 2.0 * amp
            px[x, y] = (*_shade(base, n), 255)


def tex_barrel_side(leaking=False, taped=False):
    img, px = _new()
    # Weathered chemical-warning mustard-yellow steel drum with dark iron rolling hoops.
    _noise_fill(px, "hb", (166, 134, 34), amp=8)
    # Top & bottom steel chime rims
    _rect(px, 0, 0, 32, 3, (52, 56, 54))
    _rect(px, 0, 29, 32, 32, (42, 46, 44))
    # Two raised steel rolling hoops
    for hy in (9, 21):
        _rect(px, 0, hy, 32, hy + 2, (48, 52, 50))
        _rect(px, 0, hy + 2, 32, hy + 3, (194, 162, 54))
    # Biohazard black-yellow diamond placard in middle band (y 12..20)
    _rect(px, 11, 12, 21, 20, (28, 30, 30))
    _rect(px, 12, 13, 20, 19, (206, 174, 48))
    _rect(px, 15, 14, 17, 16, (28, 30, 30))
    _rect(px, 13, 17, 15, 18, (28, 30, 30))
    _rect(px, 17, 17, 19, 18, (28, 30, 30))
    # Rust / corrosion spots
    for rx, ry in ((4, 5), (25, 6), (6, 24), (24, 25)):
        _rect(px, rx, ry, rx + 3, ry + 2, (108, 62, 32))
    if leaking:
        # Corroded dark puncture crack + glowing toxic yellow-green chemical ooze dripping down!
        _rect(px, 14, 13, 19, 18, (22, 26, 20))
        _rect(px, 15, 14, 18, 17, (118, 224, 48))
        _rect(px, 15, 17, 18, 29, (92, 188, 36))
        _rect(px, 16, 18, 17, 29, (152, 244, 68))
        _rect(px, 13, 24, 15, 29, (74, 156, 30))
        _rect(px, 18, 22, 20, 29, (74, 156, 30))
    elif taped:
        # Diagonal black-yellow hazard tape patch sealing the breach!
        for y in range(11, 21):
            for x in range(8, 25):
                p = (x + y) % 6
                px[x, y] = (214, 174, 42, 255) if p < 3 else (28, 30, 32, 255)
    return img


def tex_barrel_top():
    img, px = _new()
    _noise_fill(px, "hbt", (134, 110, 34), amp=6)
    _rect(px, 0, 0, 32, 3, (52, 56, 54))
    _rect(px, 0, 29, 32, 32, (40, 44, 42))
    _rect(px, 0, 0, 3, 32, (52, 56, 54))
    _rect(px, 29, 0, 32, 32, (40, 44, 42))
    # Bung cap and vent plug
    _rect(px, 7, 7, 13, 13, (46, 50, 52))
    _rect(px, 8, 8, 12, 12, (86, 92, 94))
    _rect(px, 21, 21, 25, 25, (46, 50, 52))
    _rect(px, 22, 22, 24, 24, (108, 116, 118))
    return img


def tex_toxic_effect():
    # Crisp 18x18 toxic biohazard cloud icon for HUD mob effect!
    art = [
        "..................",
        "......000000......",
        "....00llllll00....",
        "...0llmmmmmmll0...",
        "..0lmm000000mml0..",
        "..0lm0llmmll0ml0..",
        ".0llm0lm00ml0mll0.",
        ".0lmm0m0ll0m0mml0.",
        ".0lmm00lmml00mml0.",
        ".0lmmm000000mmml0.",
        ".0llmm0lmml0mmll0.",
        "..0lm0l0000l0ml0..",
        "..0lmm00ll00mml0..",
        "...0llmmmmmmll0...",
        "....00llllll00....",
        "......000000......",
        "..................",
        "..................",
    ]
    pal = {
        ".": (0, 0, 0, 0),
        "0": (22, 38, 16, 255),
        "l": (118, 212, 46, 255),
        "m": (176, 248, 84, 255),
    }
    img = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
    px = img.load()
    for y, row in enumerate(art):
        for x, ch in enumerate(row):
            px[x, y] = pal[ch]
    return img


def validate_no_overlap(name, elements):
    aligned = [p for p in elements if "rotation" not in p]
    for i in range(len(aligned)):
        a = aligned[i]
        for j in range(i + 1, len(aligned)):
            b = aligned[j]
            for axis in range(3):
                for end in ("from", "to"):
                    if abs(a[end][axis] - b[end][axis]) < 1e-4:
                        overlaps = all(
                            max(a["from"][k], b["from"][k]) < min(a["to"][k], b["to"][k]) - 1e-4
                            for k in range(3) if k != axis
                        )
                        assert not overlaps, f"{name}: coplanar {end}[{axis}] overlap between {i} and {j}: {a} vs {b}"


def bbox(elements, x, y, z, w, h, d, tex, face_map=None):
    faces = {}
    for side in ("north", "south", "east", "west", "up", "down"):
        t = face_map.get(side, tex) if face_map else tex
        faces[side] = {"texture": "#" + t}
    elements.append({
        "from": [round(n, 3) for n in (x, y, z)],
        "to": [round(n, 3) for n in (x + w, y + h, z + d)],
        "faces": faces,
    })


def model_hazard_barrel():
    el = []
    # Main octagonal-profile steel drum (x 2..14, y 0..15, z 2..14) + side bevel cheeks (non-overlapping!)
    bbox(el, 2.5, 0, 2.5, 11, 15.2, 11, "side", {"up": "top", "down": "top"})
    # Four external vertical curved cheeks to round out the barrel silhouette
    bbox(el, 1.8, 0.4, 4.2, 0.7, 14.4, 7.6, "side")
    bbox(el, 13.5, 0.4, 4.2, 0.7, 14.4, 7.6, "side")
    bbox(el, 4.2, 0.4, 1.8, 7.6, 14.4, 0.7, "front")
    bbox(el, 4.2, 0.4, 13.5, 7.6, 14.4, 0.7, "side")
    # Raised top chime rim collar (4 non-overlapping bars around top y 15.2..16.0)
    bbox(el, 2.2, 15.2, 2.2, 11.6, 0.8, 1.0, "rim")
    bbox(el, 2.2, 15.2, 12.8, 11.6, 0.8, 1.0, "rim")
    bbox(el, 2.2, 15.2, 3.2, 1.0, 0.8, 9.6, "rim")
    bbox(el, 12.8, 15.2, 3.2, 1.0, 0.8, 9.6, "rim")
    # Bung cap protruding on top
    bbox(el, 4.8, 15.2, 5.2, 2.2, 0.6, 2.2, "rim")
    validate_no_overlap("hazard_barrel", el)

    base_tex = {
        "particle": "warstuff:block/hazard_barrel_side",
        "side": "warstuff:block/hazard_barrel_side",
        "front": "warstuff:block/hazard_barrel_leaking",
        "top": "warstuff:block/hazard_barrel_top",
        "rim": "warstuff:block/complex_dark_steel",
    }
    models = {
        "hazard_barrel_leaking": {"textures": base_tex, "elements": el},
        "hazard_barrel_sealed": {
            "parent": "warstuff:block/hazard_barrel_leaking",
            "textures": {"front": "warstuff:block/hazard_barrel_tape"},
        },
    }
    variants = {}
    for leaking in (False, True):
        m = "warstuff:block/hazard_barrel_leaking" if leaking else "warstuff:block/hazard_barrel_sealed"
        for i, facing in enumerate(("north", "east", "south", "west")):
            variants[f"facing={facing},leaking={str(leaking).lower()}"] = {"model": m, "y": 90 * i}
    return models, {"variants": variants}


# ---------- 3D ITEMS ----------

def make_item_box(parts, x, y, z, w, h, d, color):
    c = COLORS.index(color)
    u, v = c % 16, c // 16
    face = {"texture": "#metal", "uv": [u + 0.2, v + 0.2, u + 0.8, v + 0.8]}
    parts.append({
        "from": [round(n, 3) for n in (x, y, z)],
        "to": [round(n, 3) for n in (x + w, y + h, z + d)],
        "faces": {s: face for s in ("south", "north", "east", "west", "up", "down")},
    })


def separate_3d(icon_name, parts, display, overrides=None):
    validate_no_overlap(icon_name, parts)
    icon_tex = "warstuff:item/" + icon_name
    tex = {"metal": ART_TEX, "particle": icon_tex}
    out = {
        "loader": "neoforge:separate_transforms",
        "gui_light": "front",
        "textures": {"layer0": icon_tex, "particle": icon_tex},
        "base": {"textures": tex, "display": display, "elements": parts, "render_type": "minecraft:solid"},
        "display": display,
        "perspectives": {
            "gui": {"parent": "minecraft:item/generated", "textures": {"layer0": icon_tex}},
        },
    }
    if overrides:
        out["overrides"] = overrides
    return out


def item_gas_filter():
    art = [
        "................",
        ".....000000.....",
        "....03444430....",
        "....02333320....",
        "..000000000000..",
        ".0efggggggggfe0.",
        ".0eghhhhhhhhge0.",
        ".00000000000000.",
        ".0bccccccccccb0.",
        ".00000000000000.",
        ".0efggggggggfe0.",
        ".0e1e1e1e1e1ee0.",
        ".0efggggggggfe0.",
        "..000000000000..",
        "................",
        "................",
    ]
    parts = []
    b = lambda x, y, z, w, h, d, c: make_item_box(parts, x, y, z, w, h, d, c)
    # Olive-drab charcoal filter canister drum split cleanly by yellow 360-deg CBRN band (y 4.2..9.6)
    b(4.8, 4.2, 4.8, 6.4, 2.3, 6.4, "f")
    b(4.65, 6.5, 4.65, 6.7, 1.0, 6.7, "c")
    b(4.8, 7.5, 4.8, 6.4, 2.1, 6.4, "f")
    # Rounded side ribs on lower & upper olive bands (strictly non-overlapping!)
    for ry, rh in ((4.5, 1.8), (7.7, 1.7)):
        b(4.3, ry, 5.8, 0.5, rh, 4.4, "e")
        b(11.2, ry, 5.8, 0.5, rh, 4.4, "e")
        b(5.8, ry, 4.3, 4.4, rh, 0.5, "e")
        b(5.8, ry, 11.2, 4.4, rh, 0.5, "e")
    # Threaded NATO 40mm top screw collar (y 9.6..11.4)
    b(6.2, 9.6, 6.2, 3.6, 1.2, 3.6, "3")
    b(6.5, 10.8, 6.5, 3.0, 0.6, 3.0, "5")
    # Bottom perforated air intake boss (y 3.7..4.2)
    b(5.8, 3.7, 5.8, 4.4, 0.5, 4.4, "1")

    display = {
        "firstperson_righthand": {"rotation": [12, 18, -8], "translation": [0.4, 2.2, 0.2], "scale": [0.58, 0.58, 0.58]},
        "firstperson_lefthand": {"rotation": [12, 18, -8], "translation": [0.4, 2.2, 0.2], "scale": [0.58, 0.58, 0.58]},
        "thirdperson_righthand": {"rotation": [10, 0, 0], "translation": [0.0, 1.2, 0.8], "scale": [0.55, 0.55, 0.55]},
        "thirdperson_lefthand": {"rotation": [10, 0, 0], "translation": [0.0, 1.2, 0.8], "scale": [0.55, 0.55, 0.55]},
        "ground": {"rotation": [0, 20, 0], "translation": [0.0, 1.2, 0.0], "scale": [0.48, 0.48, 0.48]},
        "fixed": {"rotation": [0, 0, 0], "translation": [0.0, 0.0, 0.0], "scale": [0.76, 0.76, 0.76]},
    }
    return png(art), separate_3d("gas_filter", parts, display)


def item_antidote():
    art = [
        "................",
        "...........000..",
        "..........04540.",
        ".........04000..",
        "........0660....",
        ".......07ii60...",
        "......07iii60...",
        ".....07ii600....",
        "....0HHIH0......",
        "...067760.......",
        "..067760........",
        ".012210.........",
        ".02320..........",
        "..000...........",
        "................",
        "................",
    ]
    parts = []
    b = lambda x, y, z, w, h, d, c: make_item_box(parts, x, y, z, w, h, d, c)
    # Protective safety cap & needle tip at bottom (y 2.0..4.2)
    b(7.2, 2.0, 7.2, 1.6, 1.2, 1.6, "5")
    b(6.7, 3.2, 6.7, 2.6, 1.0, 2.6, "2")
    # Medical white/gray auto-injector barrel (y 4.2..7.0)
    b(6.4, 4.2, 6.4, 3.2, 2.8, 3.2, "7")
    # Crimson antidote identification ring (y 7.0..8.0)
    b(6.25, 7.0, 6.25, 3.5, 1.0, 3.5, "H")
    # Clear ampoule window revealing glowing lime-green serum (y 8.0..11.2)
    b(6.55, 8.0, 6.55, 2.9, 3.2, 2.9, "i")
    # Steel collar + plunger button on top (y 11.2..13.8)
    b(6.35, 11.2, 6.35, 3.3, 0.8, 3.3, "3")
    b(7.2, 12.0, 7.2, 1.6, 1.2, 1.6, "5")
    b(6.6, 13.2, 6.6, 2.8, 0.7, 2.8, "H")

    display = {
        "firstperson_righthand": {"rotation": [10, 16, -12], "translation": [0.4, 2.4, 0.2], "scale": [0.58, 0.58, 0.58]},
        "firstperson_lefthand": {"rotation": [10, -16, 12], "translation": [0.4, 2.4, 0.2], "scale": [0.58, 0.58, 0.58]},
        "thirdperson_righthand": {"rotation": [10, 0, 0], "translation": [0.0, 1.4, 0.8], "scale": [0.56, 0.56, 0.56]},
        "thirdperson_lefthand": {"rotation": [10, 0, 0], "translation": [0.0, 1.4, 0.8], "scale": [0.56, 0.56, 0.56]},
        "ground": {"rotation": [90, 0, 35], "translation": [0.0, 1.0, 0.0], "scale": [0.50, 0.50, 0.50]},
        "fixed": {"rotation": [0, 0, -40], "translation": [0.0, 0.0, 0.0], "scale": [0.76, 0.76, 0.76]},
    }
    return png(art), separate_3d("antidote", parts, display)


def item_gas_analyzer_variant(level_idx):
    # Level 0 = safe green, 1 = trace yellow, 2 = danger orange, 3 = critical red!
    led_char = ("i", "d", "b", "I")[level_idx]
    bar_chars = [
        ("i", "1", "1"),
        ("i", "d", "1"),
        ("d", "b", "1"),
        ("H", "I", "I"),
    ][level_idx]
    art = [
        "......000.......",
        ".....04540......",
        ".....03430......",
        "....00000000....",
        "...0cccccccc0...",
        "...0c000000c0...",
        f"...0c0{bar_chars[0]}{bar_chars[1]}{bar_chars[2]}10c0...",
        f"...0c0111{led_char}0c0...",
        "...0c000000c0...",
        "...0cbccccbc0...",
        "...0c010010c0...",
        "...0c010010c0...",
        "...0cccccccc0...",
        "...0011111100...",
        "....00000000....",
        "................",
    ]
    parts = []
    b = lambda x, y, z, w, h, d, c: make_item_box(parts, x, y, z, w, h, d, c)
    # Rugged CBRN yellow handheld meter body (front faces +Z toward player!)
    b(5.0, 2.2, 6.4, 6.0, 9.6, 3.0, "c")
    # Dark protective rubber bumper grip along bottom & sides (non-overlapping)
    b(4.6, 1.8, 6.1, 6.8, 0.4, 3.6, "0")
    b(4.5, 2.2, 6.3, 0.5, 5.2, 3.2, "1")
    b(11.0, 2.2, 6.3, 0.5, 5.2, 3.2, "1")
    # Top intake sniffer nozzle + perforated sensor probe (y 11.8..14.8)
    b(6.6, 11.8, 6.9, 2.8, 1.1, 2.0, "2")
    b(7.2, 12.9, 7.2, 1.6, 1.9, 1.4, "4")
    # Front (+Z) dark LCD bezel & glowing ppm bar graph + status LED (z 9.4..9.9)
    b(5.6, 7.2, 9.4, 4.8, 3.6, 0.45, "0")
    # 3 live ppm bar indicators protruding slightly from screen (z 9.85..10.15)
    b(6.1, 7.8, 9.85, 0.9, 1.2, 0.25, bar_chars[0])
    b(7.4, 7.8, 9.85, 0.9, 1.8, 0.25, bar_chars[1])
    b(8.7, 7.8, 9.85, 0.9, 2.4, 0.25, bar_chars[2])
    # Top-right alarm beacon LED protruding on front (+Z) and top!
    b(9.4, 11.8, 7.2, 1.2, 1.0, 1.4, led_char)
    # Tactile rubber keypad buttons below screen (+Z)
    b(5.8, 4.2, 9.4, 1.6, 1.4, 0.35, "2")
    b(8.6, 4.2, 9.4, 1.6, 1.4, 0.35, "2")

    display = {
        "firstperson_righthand": {"rotation": [8, -14, 4], "translation": [0.4, 1.8, 0.2], "scale": [0.58, 0.58, 0.58]},
        "firstperson_lefthand": {"rotation": [8, 14, -4], "translation": [0.4, 1.8, 0.2], "scale": [0.58, 0.58, 0.58]},
        "thirdperson_righthand": {"rotation": [12, 0, 0], "translation": [0.0, 1.4, 0.8], "scale": [0.58, 0.58, 0.58]},
        "thirdperson_lefthand": {"rotation": [12, 0, 0], "translation": [0.0, 1.4, 0.8], "scale": [0.58, 0.58, 0.58]},
        "ground": {"rotation": [90, 0, 20], "translation": [0.0, 1.0, 0.0], "scale": [0.50, 0.50, 0.50]},
        "fixed": {"rotation": [0, 0, 0], "translation": [0.0, 0.0, 0.0], "scale": [0.76, 0.76, 0.76]},
    }
    return png(art), parts, display


def hazmat_armor_assets():
    # Generate CBRN yellow-black armor layer textures & matching inventory sprites!
    layer1 = [r.translate(HAZMAT_DYE) for r in layer("f", 1)]
    layer2 = [r.translate(HAZMAT_DYE) for r in layer("f", 2)]
    sprites = {}
    for slot in ("body", "legs", "boots"):
        rows = [r.translate(HAZMAT_DYE) for r in ARMOR[slot].strip().split()]
        sprites[f"hazmat_{slot}"] = png(rows)
    return png(layer1), png(layer2), sprites


def _dump(obj):
    return (json.dumps(obj, indent=2) + "\n").encode("utf-8")


def build(test_only=False):
    textures = {
        "hazard_barrel_side": tex_barrel_side(False, False),
        "hazard_barrel_leaking": tex_barrel_side(True, False),
        "hazard_barrel_top": tex_barrel_top(),
        "hazard_barrel_tape": tex_barrel_side(False, True),
    }
    assert tuple(textures.keys()) == HAZARD_TEXTURES

    barrel_models, barrel_state = model_hazard_barrel()
    effect_img = tex_toxic_effect()

    fuse_items = {}
    filter_png, filter_model = item_gas_filter()
    anti_png, anti_model = item_antidote()
    fuse_items["gas_filter"] = (filter_png, filter_model)
    fuse_items["antidote"] = (anti_png, anti_model)

    overrides = []
    for idx in range(4):
        name = f"gas_analyzer_{idx}"
        img_raw, parts, display = item_gas_analyzer_variant(idx)
        fuse_items[name] = (img_raw, separate_3d(name, parts, display))
        if idx > 0:
            overrides.append({"predicate": {"warstuff:hazard_level": idx / 3.0}, "model": f"warstuff:item/{name}"})
    base_png, base_parts, base_display = item_gas_analyzer_variant(0)
    fuse_items["gas_analyzer"] = (base_png, separate_3d("gas_analyzer", base_parts, base_display, overrides=overrides))

    l1_png, l2_png, hazmat_sprites = hazmat_armor_assets()
    armor_models = {
        name: {"parent": "minecraft:item/generated", "textures": {"layer0": f"warstuff:item/{name}"}}
        for name in hazmat_sprites
    }

    if test_only:
        for name, img in textures.items():
            p = TEX_BLOCK / f"{name}.png"
            assert p.exists() and Image.open(p).convert("RGBA").tobytes() == img.tobytes(), f"Mismatch: {p}"
        for name, model in barrel_models.items():
            p = MODELS_BLOCK / f"{name}.json"
            assert p.exists() and p.read_bytes() == _dump(model), f"Mismatch: {p}"
        assert (STATES / "hazard_barrel.json").read_bytes() == _dump(barrel_state)
        p_eff = TEX_EFFECT / "toxic_gas.png"
        assert p_eff.exists() and Image.open(p_eff).convert("RGBA").tobytes() == effect_img.tobytes()
        for name, (raw_png, model) in fuse_items.items():
            assert (TEX_ITEM / f"{name}.png").read_bytes() == raw_png, name
            assert (MODELS_ITEM / f"{name}.json").read_bytes() == _dump(model), name
        assert (TEX_ARMOR / "whazmat_layer_1.png").read_bytes() == l1_png
        assert (TEX_ARMOR / "whazmat_layer_2.png").read_bytes() == l2_png
        for name, raw_png in hazmat_sprites.items():
            assert (TEX_ITEM / f"{name}.png").read_bytes() == raw_png, name
            assert (MODELS_ITEM / f"{name}.json").read_bytes() == _dump(armor_models[name]), name
        print(f"hazard_models --test OK ({len(textures)} block tex, {len(fuse_items)} 3D items, 3 hazmat armor)")
        return

    for d in (TEX_BLOCK, TEX_ITEM, TEX_ARMOR, TEX_EFFECT, MODELS_BLOCK, MODELS_ITEM, STATES):
        d.mkdir(parents=True, exist_ok=True)
    for name, img in textures.items():
        img.save(TEX_BLOCK / f"{name}.png", optimize=True)
    for name, model in barrel_models.items():
        (MODELS_BLOCK / f"{name}.json").write_bytes(_dump(model))
    (STATES / "hazard_barrel.json").write_bytes(_dump(barrel_state))
    effect_img.save(TEX_EFFECT / "toxic_gas.png", optimize=True)
    for name, (raw_png, model) in fuse_items.items():
        emit(TEX_ITEM / f"{name}.png", raw_png)
        emit(MODELS_ITEM / f"{name}.json", _dump(model))
    emit(TEX_ARMOR / "whazmat_layer_1.png", l1_png)
    emit(TEX_ARMOR / "whazmat_layer_2.png", l2_png)
    for name, raw_png in hazmat_sprites.items():
        emit(TEX_ITEM / f"{name}.png", raw_png)
        emit(MODELS_ITEM / f"{name}.json", _dump(armor_models[name]))
    print(f"Generated {len(textures)} block textures, 2 barrel models, {len(fuse_items)} 3D items, hazmat armor + effect icon")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--test", action="store_true")
    args = parser.parse_args()
    build(test_only=args.test)


if __name__ == "__main__":
    main()
