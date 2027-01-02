"""Procedural 32x32 textures, 3D block models, blockstates and 3D items for 4.0.0 Secret Complex.

Run directly to generate assets, or with --test to verify zero overlap and up-to-date outputs.
"""
import argparse
import hashlib
import json
import sys
from pathlib import Path
from PIL import Image, ImageDraw

from equipment import ASSETS, png, emit
from patterns import PALETTE

ROOT = Path(__file__).resolve().parents[1]
TEX_BLOCK = ASSETS / "textures/block"
TEX_ITEM = ASSETS / "textures/item"
MODELS_BLOCK = ASSETS / "models/block"
MODELS_ITEM = ASSETS / "models/item"
STATES = ASSETS / "blockstates"

COLORS = list(PALETTE)
ART_TEX = "warstuff:item/detector_metal"

COMPLEX_TEXTURES = (
    "complex_metal",
    "complex_dark_steel",
    "complex_vent",
    "complex_hazard",
    "complex_crt_off",
    "complex_crt_server",
    "complex_crt_command",
    "complex_rack_off",
    "complex_rack_on",
    "complex_safe_front",
    "complex_safe_front_open",
    "complex_lamp_off",
    "complex_lamp_on",
    "complex_lamp_alarm",
)


def _h(seed, x, y):
    d = hashlib.blake2b(f"{seed}:{x}:{y}".encode(), digest_size=2).digest()
    return (d[0] | (d[1] << 8)) / 65535.0


def _clamp(v):
    return max(0, min(255, int(round(v))))


def _shade(rgb, delta):
    return tuple(_clamp(c + delta) for c in rgb)


def _new(base=(70, 74, 72)):
    img = Image.new("RGBA", (32, 32), (*base, 255))
    return img, img.load()


def _fill_noise(px, seed, base, amp=7, x0=0, y0=0, x1=32, y1=32):
    for y in range(y0, y1):
        for x in range(x0, x1):
            n = (_h(seed, x, y) - 0.5) * 2.0 * amp
            px[x, y] = (*_shade(base, n), 255)


def _rect(px, x0, y0, x1, y1, color):
    c = (*color, 255) if len(color) == 3 else color
    for y in range(max(0, y0), min(32, y1)):
        for x in range(max(0, x0), min(32, x1)):
            px[x, y] = c


def _rivets(px, coords, hi=(132, 138, 134), lo=(40, 44, 42)):
    for x, y in coords:
        if 0 <= x < 32 and 0 <= y < 32:
            px[x, y] = (*hi, 255)
        if 0 <= x < 32 and 0 <= y + 1 < 32:
            px[x, y + 1] = (*lo, 255)


def tex_complex_metal():
    img, px = _new()
    _fill_noise(px, "cm", (74, 80, 74), amp=5)
    # Stamped bunker olive-slate armor plate with clean bevel and bolts.
    _rect(px, 0, 0, 32, 2, (96, 103, 95))
    _rect(px, 0, 0, 2, 32, (90, 97, 90))
    _rect(px, 0, 30, 32, 32, (46, 51, 47))
    _rect(px, 30, 0, 32, 32, (48, 53, 49))
    _rect(px, 2, 15, 30, 16, (54, 59, 55))
    _rect(px, 2, 16, 30, 17, (88, 94, 88))
    _rivets(px, [(4, 4), (15, 4), (27, 4), (4, 26), (15, 26), (27, 26)])
    return img


def tex_complex_dark_steel():
    img, px = _new()
    _fill_noise(px, "cds", (48, 52, 56), amp=5)
    _rect(px, 0, 0, 32, 1, (68, 74, 78))
    _rect(px, 0, 31, 32, 32, (30, 33, 36))
    _rect(px, 0, 0, 1, 32, (62, 67, 71))
    _rect(px, 31, 0, 32, 32, (30, 33, 36))
    _rivets(px, [(3, 3), (28, 3), (3, 27), (28, 27)], hi=(86, 92, 98), lo=(24, 27, 30))
    return img


def tex_complex_vent():
    img, px = _new()
    _fill_noise(px, "cv", (56, 61, 58), amp=4)
    _rect(px, 0, 0, 32, 2, (78, 84, 80))
    _rect(px, 0, 30, 32, 32, (36, 40, 38))
    for y in range(4, 28, 4):
        _rect(px, 3, y, 29, y + 2, (22, 25, 24))
        _rect(px, 3, y + 2, 29, y + 3, (82, 88, 84))
    return img


def tex_complex_hazard():
    img, px = _new()
    for y in range(32):
        for x in range(32):
            p = (x + y) % 10
            if p < 5:
                base = (196, 154, 42) if p in (1, 2, 3) else (164, 126, 34)
            else:
                base = (34, 36, 38) if p in (6, 7, 8) else (48, 50, 52)
            n = (_h("ch", x, y) - 0.5) * 12
            px[x, y] = (*_shade(base, n), 255)
    return img


def tex_crt(mode):
    img, px = _new((22, 26, 24))
    if mode == "off":
        _fill_noise(px, "crt0", (26, 31, 28), amp=3)
        _rect(px, 2, 2, 30, 3, (40, 48, 44))
        _rect(px, 2, 2, 3, 30, (36, 44, 40))
        # Subtle glass diagonal reflection.
        for i in range(6, 14):
            px[i, 20 - i] = (44, 52, 48, 255)
            px[i + 1, 20 - i] = (38, 46, 42, 255)
        return img
    bg = (14, 44, 24) if mode == "server" else (24, 42, 18)
    hi = (88, 236, 128) if mode == "server" else (238, 198, 72)
    mid = (42, 168, 84) if mode == "server" else (112, 218, 96)
    for y in range(32):
        scan = -6 if (y % 2 == 1) else 4
        for x in range(32):
            px[x, y] = (*_shade(bg, scan), 255)
    # Header bar
    _rect(px, 2, 2, 30, 5, mid)
    _rect(px, 4, 3, 18, 4, hi)
    if mode == "server":
        # Terminal text rows + waveform bars
        for row, length in ((8, 22), (11, 16), (14, 25), (17, 19)):
            _rect(px, 3, row, 3 + length, row + 1, hi)
            _rect(px, 3, row + 1, 3 + length - 4, row + 2, mid)
        for i, h in enumerate((5, 8, 6, 9, 4, 7, 8, 5)):
            x = 4 + i * 3
            _rect(px, x, 29 - h, x + 2, 29, hi)
    else:
        # Tactical command grid + radar crosshair + status rows
        for x in range(4, 20, 4):
            _rect(px, x, 7, x + 1, 23, (30, 82, 42))
        for y in range(7, 24, 4):
            _rect(px, 4, y, 20, y + 1, (30, 82, 42))
        _rect(px, 10, 13, 14, 17, hi)
        _rect(px, 11, 14, 13, 16, bg)
        _rect(px, 22, 8, 29, 10, hi)
        _rect(px, 22, 12, 28, 13, mid)
        _rect(px, 22, 15, 29, 16, hi)
        _rect(px, 22, 18, 27, 19, mid)
        _rect(px, 4, 26, 28, 28, hi)
    return img


def tex_rack(powered):
    img, px = _new((36, 40, 42))
    _fill_noise(px, "rk", (38, 42, 46), amp=4)
    _rect(px, 0, 0, 32, 2, (62, 68, 72))
    _rect(px, 0, 30, 32, 32, (24, 27, 30))
    _rect(px, 0, 0, 2, 32, (54, 59, 64))
    _rect(px, 30, 0, 32, 32, (26, 29, 32))
    # Four 19-inch server blade bays with vent slats and status LEDs.
    for idx, y in enumerate((3, 10, 17, 24)):
        _rect(px, 3, y, 29, y + 5, (28, 31, 35))
        _rect(px, 4, y + 1, 20, y + 2, (18, 20, 23))
        _rect(px, 4, y + 3, 20, y + 4, (18, 20, 23))
        if powered:
            c1 = (72, 236, 116) if idx % 2 == 0 else (240, 188, 56)
            c2 = (66, 212, 228) if idx == 1 else (72, 236, 116)
            _rect(px, 22, y + 1, 24, y + 3, c1)
            _rect(px, 26, y + 1, 28, y + 3, c2)
        else:
            _rect(px, 22, y + 1, 24, y + 3, (56, 36, 36))
            _rect(px, 26, y + 1, 28, y + 3, (46, 48, 50))
    return img


def tex_safe_front(unlocked):
    img, px = _new((54, 58, 62))
    _fill_noise(px, "sf", (58, 62, 66), amp=4)
    # Recessed safe door border
    _rect(px, 2, 2, 30, 30, (44, 48, 52))
    _rect(px, 3, 3, 29, 29, (64, 69, 73))
    _rect(px, 3, 3, 29, 4, (88, 94, 98))
    _rect(px, 3, 28, 29, 29, (38, 42, 46))
    # Keypad area upper-right
    _rect(px, 19, 6, 27, 15, (28, 31, 34))
    for ky in (9, 11, 13):
        for kx in (20, 22, 24):
            px[kx, ky] = (140, 146, 150, 255)
    # Status LED on keypad
    led = (72, 232, 108) if unlocked else (228, 58, 48)
    _rect(px, 20, 7, 26, 8, led)
    _rivets(px, [(5, 5), (5, 25), (26, 25)], hi=(104, 110, 114), lo=(30, 34, 38))
    return img


def tex_lamp(lit, alarm=False):
    img, px = _new()
    if alarm:
        _fill_noise(px, "la", (150, 26, 22), amp=6)
        _rect(px, 0, 0, 32, 3, (74, 24, 22))
        _rect(px, 0, 29, 32, 32, (74, 24, 22))
        _rect(px, 2, 6, 30, 13, (255, 92, 70))
        _rect(px, 2, 19, 30, 26, (255, 92, 70))
    elif lit:
        _fill_noise(px, "l1", (236, 246, 232), amp=6)
        _rect(px, 0, 0, 32, 3, (176, 196, 180))
        _rect(px, 0, 29, 32, 32, (176, 196, 180))
        _rect(px, 2, 6, 30, 13, (252, 255, 244))
        _rect(px, 2, 19, 30, 26, (252, 255, 244))
    else:
        _fill_noise(px, "l0", (92, 98, 94), amp=5)
        _rect(px, 0, 0, 32, 3, (58, 63, 60))
        _rect(px, 0, 29, 32, 32, (58, 63, 60))
        _rect(px, 2, 6, 30, 13, (116, 122, 118))
        _rect(px, 2, 19, 30, 26, (116, 122, 118))
    return img


def generate_textures():
    return {
        "complex_metal": tex_complex_metal(),
        "complex_dark_steel": tex_complex_dark_steel(),
        "complex_vent": tex_complex_vent(),
        "complex_hazard": tex_complex_hazard(),
        "complex_crt_off": tex_crt("off"),
        "complex_crt_server": tex_crt("server"),
        "complex_crt_command": tex_crt("command"),
        "complex_rack_off": tex_rack(False),
        "complex_rack_on": tex_rack(True),
        "complex_safe_front": tex_safe_front(False),
        "complex_safe_front_open": tex_safe_front(True),
        "complex_lamp_off": tex_lamp(False),
        "complex_lamp_on": tex_lamp(True),
        "complex_lamp_alarm": tex_lamp(False, alarm=True),
    }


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


def model_generator():
    el = []
    # Heavy steel skid base rails (y 0..2)
    bbox(el, 0.5, 0, 1.5, 15, 1.5, 2.5, "dark")
    bbox(el, 0.5, 0, 12, 15, 1.5, 2.5, "dark")
    bbox(el, 1.5, 0.4, 4, 13, 1.1, 8, "dark")
    # Main diesel engine block body (y 1.5..13)
    bbox(el, 1.5, 1.5, 3, 13, 11.5, 10.5, "metal", {"south": "vent", "east": "vent"})
    # Fuel tank saddle on top-left (y 13..15.2)
    bbox(el, 2, 13, 4, 6.5, 2.2, 8.5, "fuel_tank")
    bbox(el, 3.8, 15.2, 6.5, 2.2, 0.8, 2.2, "dark")  # fuel cap
    # Exhaust muffler cylinder + stack on top-right (y 13..16)
    bbox(el, 10, 13, 5, 3.5, 2.0, 6.5, "dark")
    bbox(el, 11, 15, 9.5, 1.6, 1.0, 1.6, "dark")
    # Copper alternator drum protruding slightly on west side (x 0..1.5)
    bbox(el, 0.1, 3.5, 5, 1.4, 7.5, 6.5, "copper")
    # Front control console bezel protruding on north face (z 1.4..3)
    bbox(el, 2.5, 3.5, 1.6, 11, 8.5, 1.4, "dark")
    # Status LED lamp (upper-left of front panel, z 1.0..1.6)
    bbox(el, 3.5, 9.5, 1.0, 2.2, 1.8, 0.6, "led")
    # Two visible fuse sockets side-by-side (upper-right, z 1.0..1.6)
    bbox(el, 7.2, 9.2, 1.0, 1.8, 2.2, 0.6, "fuse1")
    bbox(el, 10.2, 9.2, 1.0, 1.8, 2.2, 0.6, "fuse2")
    # Fuel gauge window + main breaker toggle (lower front panel)
    bbox(el, 3.5, 5.2, 1.0, 4.2, 2.2, 0.6, "gauge")
    bbox(el, 9.2, 5.0, 1.0, 2.8, 2.8, 0.6, "hazard")
    validate_no_overlap("complex_generator", el)

    base_tex = {
        "particle": "warstuff:block/complex_metal",
        "metal": "warstuff:block/complex_metal",
        "dark": "warstuff:block/complex_dark_steel",
        "vent": "warstuff:block/complex_vent",
        "hazard": "warstuff:block/complex_hazard",
        "copper": "minecraft:block/copper_block",
        "fuel_tank": "warstuff:block/wcarbonwallingred",
        "led": "minecraft:block/red_concrete",
        "fuse1": "minecraft:block/black_concrete",
        "fuse2": "minecraft:block/black_concrete",
        "gauge": "minecraft:block/black_concrete",
    }
    models = {
        "complex_generator_0": {"textures": base_tex, "elements": el},
        "complex_generator_1": {
            "parent": "warstuff:block/complex_generator_0",
            "textures": {
                "led": "minecraft:block/orange_concrete",
                "fuse1": "minecraft:block/copper_block",
            },
        },
        "complex_generator_2": {
            "parent": "warstuff:block/complex_generator_0",
            "textures": {
                "led": "minecraft:block/yellow_concrete",
                "fuse1": "minecraft:block/copper_block",
                "fuse2": "minecraft:block/copper_block",
                "gauge": "minecraft:block/lime_concrete",
            },
        },
        "complex_generator_3": {
            "parent": "warstuff:block/complex_generator_0",
            "textures": {
                "led": "minecraft:block/lime_concrete",
                "fuse1": "minecraft:block/gold_block",
                "fuse2": "minecraft:block/gold_block",
                "gauge": "minecraft:block/sea_lantern",
            },
        },
    }
    variants = {}
    for stage in range(4):
        for i, facing in enumerate(("north", "east", "south", "west")):
            variants[f"facing={facing},stage={stage}"] = {
                "model": f"warstuff:block/complex_generator_{stage}",
                "y": 90 * i,
            }
    return models, {"variants": variants}


def model_lamp():
    el = []
    # Ceiling mounting bracket & steel reflector hood (y 13.5..16)
    bbox(el, 2, 14.5, 4, 12, 1.5, 8, "dark")
    bbox(el, 1, 13.2, 3.5, 14, 1.3, 9, "metal")
    # Twin recessed tube diffuser block (y 12.1..13.2)
    bbox(el, 2, 12.1, 4.5, 12, 1.1, 7, "tube")
    # Protective wire cage bars underneath (y 11.5..12.1)
    for bx in (3, 7.5, 12):
        bbox(el, bx, 11.5, 4.2, 1.0, 0.6, 7.6, "dark")
    validate_no_overlap("complex_lamp", el)
    base_tex = {
        "particle": "warstuff:block/complex_dark_steel",
        "dark": "warstuff:block/complex_dark_steel",
        "metal": "warstuff:block/complex_metal",
        "tube": "warstuff:block/complex_lamp_off",
    }
    models = {
        "complex_lamp_off": {"textures": base_tex, "elements": el},
        "complex_lamp_on": {
            "parent": "warstuff:block/complex_lamp_off",
            "textures": {"tube": "warstuff:block/complex_lamp_on"},
        },
        "complex_lamp_alarm": {
            "parent": "warstuff:block/complex_lamp_off",
            "textures": {"tube": "warstuff:block/complex_lamp_alarm"},
        },
    }
    variants = {}
    for lit in (False, True):
        for alarm in (False, True):
            look = "alarm" if alarm else "on" if lit else "off"
            m = f"warstuff:block/complex_lamp_{look}"
            for section in (1, 2, 3, 4):
                for i, facing in enumerate(("north", "east", "south", "west")):
                    variants[f"alarm={str(alarm).lower()},facing={facing},lit={str(lit).lower()},section={section}"] = {
                        "model": m, "y": 90 * i}
    return models, {"variants": variants}


def model_blast_door():
    def build_half(upper, opened):
        el = []
        # Heavy armored outer frame left/right jambs (x 0..2 and 14..16, z 4..12)
        if upper:
            bbox(el, 0, 14, 4, 16, 2, 8, "hazard")  # Top lintel beam
            bbox(el, 0, 0, 4, 2, 14, 8, "dark")
            bbox(el, 14, 0, 4, 2, 14, 8, "dark")
            # Status beacon lamp embedded on top lintel front & back
            bbox(el, 6.5, 14.2, 3.3, 3, 1.6, 0.7, "led")
            bbox(el, 6.5, 14.2, 12.0, 3, 1.6, 0.7, "led")
            y0, y1 = 0, 14
        else:
            bbox(el, 0, 0, 4, 16, 1.5, 8, "hazard")  # Armored bottom threshold
            bbox(el, 0, 1.5, 4, 2, 14.5, 8, "dark")
            bbox(el, 14, 1.5, 4, 2, 14.5, 8, "dark")
            y0, y1 = 1.5, 16

        if opened:
            # Retracted blast leaf edge peeking from right jamb pocket (x 12.2..14, z 6..10)
            bbox(el, 12.2, y0, 6, 1.8, y1 - y0, 4, "metal")
        else:
            # Solid thick armored bulkhead slab (x 2..14, z 6..10)
            bbox(el, 2, y0, 6, 12, y1 - y0, 4, "metal")
            # Horizontal steel ribs protruding on north (z 5.2..6) and south (z 10..10.8)
            for ry in ((2, 9) if upper else (3.5, 11.5)):
                bbox(el, 2.5, ry, 5.2, 11, 1.4, 0.8, "dark")
                bbox(el, 2.5, ry, 10.0, 11, 1.4, 0.8, "dark")
            if not upper:
                # Central manual/hydraulic lock wheel protruding front & back
                bbox(el, 6.2, 12.5, 4.4, 3.6, 2.5, 0.8, "dark")
                bbox(el, 6.2, 12.5, 10.8, 3.6, 2.5, 0.8, "dark")
        validate_no_overlap(f"blast_door_{upper}_{opened}", el)
        return el

    tex_base = {
        "particle": "warstuff:block/complex_metal",
        "metal": "warstuff:block/complex_metal",
        "dark": "warstuff:block/complex_dark_steel",
        "hazard": "warstuff:block/complex_hazard",
        "led": "minecraft:block/red_concrete",
    }
    models = {}
    for upper, hname in ((False, "lower"), (True, "upper")):
        for opened, oname in ((False, "closed"), (True, "open")):
            el = build_half(upper, opened)
            base_name = f"blast_door_{hname}_{oname}"
            models[base_name] = {"textures": dict(tex_base), "elements": el}
            # Powered variant gets amber (closed) or bright green (open) beacon LED!
            led = "minecraft:block/lime_concrete" if opened else "minecraft:block/orange_concrete"
            models[base_name + "_powered"] = {
                "parent": "warstuff:block/" + base_name,
                "textures": {"led": led},
            }

    variants = {}
    for hname in ("lower", "upper"):
        for opened in (False, True):
            oname = "open" if opened else "closed"
            for powered in (False, True):
                suffix = "_powered" if powered else ""
                m = f"warstuff:block/blast_door_{hname}_{oname}{suffix}"
                for section in (3, 4):
                    for i, facing in enumerate(("north", "east", "south", "west")):
                        key = f"facing={facing},half={hname},open={str(opened).lower()},powered={str(powered).lower()},section={section}"
                        variants[key] = {"model": m, "y": 90 * i}
    return models, {"variants": variants}


def model_terminal():
    el = []
    # Industrial steel desk legs & side panels (y 0..8)
    bbox(el, 1, 0, 2, 2, 8, 12, "dark")
    bbox(el, 13, 0, 2, 2, 8, 12, "dark")
    bbox(el, 3, 2, 11.5, 10, 6, 2.5, "metal")
    # Desktop counter (y 8..9.2)
    bbox(el, 0.5, 8, 1.5, 15, 1.2, 13, "metal")
    # Keyboard tray on front of desk (y 9.2..10.0, z 2.2..6.2)
    bbox(el, 2.5, 9.2, 2.2, 11, 0.8, 4.0, "dark")
    # Heavy CRT monitor chassis behind keyboard (y 9.2..15.8, z 6.6..14.0)
    bbox(el, 2, 9.2, 7.2, 12, 6.6, 6.8, "metal")
    # Front CRT bezel frame surrounding recessed screen
    bbox(el, 2, 14.8, 6.6, 12, 1.0, 0.6, "dark")
    bbox(el, 2, 9.2, 6.6, 12, 1.0, 0.6, "dark")
    bbox(el, 2, 10.2, 6.6, 1.2, 4.6, 0.6, "dark")
    bbox(el, 12.8, 10.2, 6.6, 1.2, 4.6, 0.6, "dark")
    # CRT Glass screen inside bezel (z 6.8..7.2)
    bbox(el, 3.2, 10.2, 6.8, 9.6, 4.6, 0.4, "crt")
    # Power indicator LED on lower-right desk front
    bbox(el, 12.5, 8.2, 1.1, 1.4, 0.8, 0.4, "led")
    validate_no_overlap("complex_terminal", el)

    base_tex = {
        "particle": "warstuff:block/complex_metal",
        "metal": "warstuff:block/complex_metal",
        "dark": "warstuff:block/complex_dark_steel",
        "crt": "warstuff:block/complex_crt_off",
        "led": "minecraft:block/red_concrete",
    }
    models = {
        "complex_terminal_off": {"textures": base_tex, "elements": el},
        "complex_terminal_server": {
            "parent": "warstuff:block/complex_terminal_off",
            "textures": {
                "crt": "warstuff:block/complex_crt_server",
                "led": "minecraft:block/lime_concrete",
            },
        },
        "complex_terminal_command": {
            "parent": "warstuff:block/complex_terminal_off",
            "textures": {
                "crt": "warstuff:block/complex_crt_command",
                "led": "minecraft:block/yellow_concrete",
            },
        },
    }
    variants = {}
    for role in ("server", "command"):
        for powered in (False, True):
            m = f"warstuff:block/complex_terminal_{role}" if powered else "warstuff:block/complex_terminal_off"
            for i, facing in enumerate(("north", "east", "south", "west")):
                variants[f"facing={facing},powered={str(powered).lower()},role={role}"] = {
                    "model": m,
                    "y": 90 * i,
                }
    return models, {"variants": variants}


def model_rack():
    el = []
    # Main server rack enclosure (x 1..15, y 0..16, z 1.5..15)
    bbox(el, 1, 0, 1.5, 14, 16, 13.5, "dark", {"north": "rack", "south": "vent", "east": "vent", "west": "vent"})
    # Side vertical mounting rails framing front face (z 0.8..1.5)
    bbox(el, 1, 0, 0.8, 1.2, 16, 0.7, "metal")
    bbox(el, 13.8, 0, 0.8, 1.2, 16, 0.7, "metal")
    # Top/bottom front lip
    bbox(el, 2.2, 15, 0.8, 11.6, 1, 0.7, "metal")
    bbox(el, 2.2, 0, 0.8, 11.6, 1, 0.7, "metal")
    validate_no_overlap("complex_rack", el)
    base_tex = {
        "particle": "warstuff:block/complex_dark_steel",
        "dark": "warstuff:block/complex_dark_steel",
        "metal": "warstuff:block/complex_metal",
        "vent": "warstuff:block/complex_vent",
        "rack": "warstuff:block/complex_rack_off",
    }
    models = {
        "complex_rack_off": {"textures": base_tex, "elements": el},
        "complex_rack_on": {
            "parent": "warstuff:block/complex_rack_off",
            "textures": {"rack": "warstuff:block/complex_rack_on"},
        },
    }
    variants = {}
    for powered in (False, True):
        m = "warstuff:block/complex_rack_on" if powered else "warstuff:block/complex_rack_off"
        for i, facing in enumerate(("north", "east", "south", "west")):
            variants[f"facing={facing},powered={str(powered).lower()}"] = {"model": m, "y": 90 * i}
    return models, {"variants": variants}


def model_safe():
    el = []
    # Heavy rubberized feet (y 0..1)
    for fx in (1.5, 12.5):
        for fz in (1.5, 12.5):
            bbox(el, fx, 0, fz, 2, 1, 2, "dark")
    # Main thick armored steel safe body (x 1..15, y 1..15, z 1.8..15)
    bbox(el, 1, 1, 1.8, 14, 14, 13.2, "dark", {"north": "front", "up": "metal"})
    # Two heavy steel external hinges on left edge (z 1.0..1.8)
    bbox(el, 1.2, 3.0, 1.0, 1.2, 2.6, 0.8, "metal")
    bbox(el, 1.2, 10.4, 1.0, 1.2, 2.6, 0.8, "metal")
    # 3-spoke vault wheel hub & cross arms on front-left of safe door (z 0.4..1.8)
    bbox(el, 5.2, 6.2, 0.8, 2.2, 2.2, 1.0, "steel")
    bbox(el, 5.8, 4.2, 0.4, 1.0, 6.2, 0.4, "steel")
    bbox(el, 3.6, 6.8, 0.4, 2.2, 1.0, 0.4, "steel")
    bbox(el, 6.8, 6.8, 0.4, 2.2, 1.0, 0.4, "steel")
    validate_no_overlap("complex_safe", el)
    base_tex = {
        "particle": "warstuff:block/complex_dark_steel",
        "dark": "warstuff:block/complex_dark_steel",
        "metal": "warstuff:block/complex_metal",
        "steel": "warstuff:block/wreinforcediron",
        "front": "warstuff:block/complex_safe_front",
    }
    models = {
        "complex_safe_locked": {"textures": base_tex, "elements": el},
        "complex_safe_unlocked": {
            "parent": "warstuff:block/complex_safe_locked",
            "textures": {"front": "warstuff:block/complex_safe_front_open"},
        },
    }
    variants = {}
    for unlocked in (False, True):
        m = "warstuff:block/complex_safe_unlocked" if unlocked else "warstuff:block/complex_safe_locked"
        for i, facing in enumerate(("north", "east", "south", "west")):
            variants[f"facing={facing},unlocked={str(unlocked).lower()}"] = {"model": m, "y": 90 * i}
    return models, {"variants": variants}


# ---------- 3D ITEMS (power_fuse & fuel_canister) ----------

def make_item_box(parts, x, y, z, w, h, d, color):
    c = COLORS.index(color)
    u, v = c % 16, c // 16
    face = {"texture": "#metal", "uv": [u + 0.2, v + 0.2, u + 0.8, v + 0.8]}
    parts.append({
        "from": [round(n, 3) for n in (x, y, z)],
        "to": [round(n, 3) for n in (x + w, y + h, z + d)],
        "faces": {s: face for s in ("south", "north", "east", "west", "up", "down")},
    })


def separate_3d(icon_name, parts, display):
    validate_no_overlap(icon_name, parts)
    icon_tex = "warstuff:item/" + icon_name
    tex = {"metal": ART_TEX, "particle": icon_tex}
    return {
        "loader": "neoforge:separate_transforms",
        "gui_light": "front",
        "textures": {"layer0": icon_tex, "particle": icon_tex},
        "base": {"textures": tex, "display": display, "elements": parts, "render_type": "minecraft:solid"},
        "display": display,
        "perspectives": {
            "gui": {"parent": "minecraft:item/generated", "textures": {"layer0": icon_tex}},
        },
    }


def item_power_fuse():
    art = [
        "................",
        ".....000000.....",
        "....0cccccc0....",
        "....0cddddc0....",
        ".....000000.....",
        ".....046640.....",
        ".....04cc40.....",
        ".....046b40.....",
        ".....04c640.....",
        ".....046b40.....",
        ".....04cc40.....",
        ".....000000.....",
        "....0cddddc0....",
        "....0cbbbbc0....",
        ".....000000.....",
        "................",
    ]
    parts = []
    b = lambda x, y, z, w, h, d, c: make_item_box(parts, x, y, z, w, h, d, c)
    # Bottom brass contact cap (y 3.0..5.2)
    b(6.0, 3.0, 6.0, 4.0, 2.2, 4.0, "c")
    b(6.5, 2.4, 6.5, 3.0, 0.6, 3.0, "b")
    # Ceramic/glass cartridge barrel (y 5.2..10.8) with copper filament stripes
    b(6.3, 5.2, 6.3, 3.4, 5.6, 3.4, "7")
    # High-voltage red identification collar band
    b(6.15, 5.6, 6.15, 3.7, 0.9, 3.7, "H")
    # External bronze clamp clips / visible copper trace on front (+Z) and back (-Z)
    b(7.4, 6.6, 9.7, 1.2, 3.6, 0.35, "c")
    b(7.4, 6.6, 5.95, 1.2, 3.6, 0.35, "c")
    # Top brass contact cap (y 10.8..13.0)
    b(6.0, 10.8, 6.0, 4.0, 2.2, 4.0, "c")
    b(6.5, 13.0, 6.5, 3.0, 0.6, 3.0, "d")

    display = {
        "firstperson_righthand": {"rotation": [12, 18, -10], "translation": [0.4, 2.6, 0.4], "scale": [0.58, 0.58, 0.58]},
        "firstperson_lefthand": {"rotation": [12, 18, -10], "translation": [0.4, 2.6, 0.4], "scale": [0.58, 0.58, 0.58]},
        "thirdperson_righthand": {"rotation": [10, 0, 0], "translation": [0.0, 1.2, 1.0], "scale": [0.55, 0.55, 0.55]},
        "thirdperson_lefthand": {"rotation": [10, 0, 0], "translation": [0.0, 1.2, 1.0], "scale": [0.55, 0.55, 0.55]},
        "ground": {"rotation": [90, 0, 20], "translation": [0.0, 1.0, 0.0], "scale": [0.48, 0.48, 0.48]},
        "fixed": {"rotation": [0, 0, -25], "translation": [0.0, 0.0, 0.0], "scale": [0.75, 0.75, 0.75]},
    }
    return png(art), separate_3d("power_fuse", parts, display)


def item_fuel_canister():
    art = [
        "................",
        "....00000000....",
        "...0HH0000HH00..",
        "...0HHHHHHHH0c0.",
        "...0HIIIIIHH00..",
        "...0HIHIIHIH0...",
        "...0HIIHHIHH0...",
        "...0HIIHHIHH0...",
        "...0HIHIIHIH0...",
        "...0HIIIIIHH0...",
        "...0HGGGGGGH0...",
        "...0HGGGGGGH0...",
        "...0HHHHHHHH0...",
        "....00000000....",
        "................",
        "................",
    ]
    parts = []
    b = lambda x, y, z, w, h, d, c: make_item_box(parts, x, y, z, w, h, d, c)
    # Main pressed-steel 20L Jerrycan body (x 3.2..12.8, y 1.8..11.2, z 5.6..10.4)
    b(3.2, 1.8, 5.6, 9.6, 9.4, 4.8, "H")
    # Welded perimeter rim seam top & bottom
    b(3.0, 1.4, 5.4, 10.0, 0.4, 5.2, "G")
    b(3.0, 11.2, 5.4, 10.0, 0.5, 5.2, "I")
    # Iconic stamped cross-rib reinforcement embossed on front (+Z) and back (-Z)
    for rz in (10.4, 5.25):
        b(4.6, 7.6, rz, 6.8, 1.0, 0.35, "I")
        b(4.6, 4.2, rz, 6.8, 1.0, 0.35, "I")
        b(7.3, 5.2, rz, 1.4, 2.4, 0.35, "I")
        # Yellow fuel hazard stripe across center
        b(4.2, 6.0, rz + (0.35 if rz > 8 else -0.2), 7.6, 0.85, 0.2, "c")
    # Triple carry handle bridge on top-left (y 11.7..14.0)
    b(3.8, 11.7, 6.8, 1.1, 1.4, 2.4, "G")
    b(8.2, 11.7, 6.8, 1.1, 1.4, 2.4, "G")
    b(3.8, 13.1, 6.8, 5.5, 0.9, 2.4, "I")
    # Filler neck & brass screw cap on top-right (y 11.7..14.3)
    b(10.0, 11.7, 6.9, 2.2, 1.6, 2.2, "2")
    b(9.8, 13.3, 6.7, 2.6, 0.9, 2.6, "c")

    display = {
        "firstperson_righthand": {"rotation": [6, -18, 4], "translation": [0.4, 1.6, 0.2], "scale": [0.54, 0.54, 0.54]},
        "firstperson_lefthand": {"rotation": [6, 18, -4], "translation": [0.4, 1.6, 0.2], "scale": [0.54, 0.54, 0.54]},
        "thirdperson_righthand": {"rotation": [8, 90, 0], "translation": [0.0, 1.2, 0.8], "scale": [0.60, 0.60, 0.60]},
        "thirdperson_lefthand": {"rotation": [8, 90, 0], "translation": [0.0, 1.2, 0.8], "scale": [0.60, 0.60, 0.60]},
        "ground": {"rotation": [0, 25, 0], "translation": [0.0, 1.5, 0.0], "scale": [0.50, 0.50, 0.50]},
        "fixed": {"rotation": [0, 0, 0], "translation": [0.0, 0.0, 0.0], "scale": [0.72, 0.72, 0.72]},
    }
    return png(art), separate_3d("fuel_canister", parts, display)


def _dump_model(obj):
    return (json.dumps(obj, indent=2) + "\n").encode("utf-8")


def build(test_only=False):
    textures = generate_textures()
    assert tuple(textures.keys()) == COMPLEX_TEXTURES

    all_models = {}
    all_states = {}
    for name, fn in (
        ("complex_generator", model_generator),
        ("complex_lamp", model_lamp),
        ("blast_door", model_blast_door),
        ("complex_terminal", model_terminal),
        ("complex_rack", model_rack),
        ("complex_safe", model_safe),
    ):
        models, state = fn()
        all_models.update(models)
        all_states[name] = state

    fuse_png, fuse_model = item_power_fuse()
    fuel_png, fuel_model = item_fuel_canister()

    if test_only:
        for name, img in textures.items():
            path = TEX_BLOCK / f"{name}.png"
            assert path.exists(), f"Missing texture: {path}"
            with Image.open(path) as existing:
                assert existing.convert("RGBA").tobytes() == img.tobytes(), f"Texture mismatch: {path}"
        for name, model in all_models.items():
            path = MODELS_BLOCK / f"{name}.json"
            assert path.exists(), f"Missing block model: {path}"
            assert path.read_bytes() == _dump_model(model), f"Block model mismatch: {path}"
        for name, state in all_states.items():
            path = STATES / f"{name}.json"
            assert path.exists(), f"Missing blockstate: {path}"
            assert path.read_bytes() == _dump_model(state), f"Blockstate mismatch: {path}"
        for name, raw_png, model in (
            ("power_fuse", fuse_png, fuse_model),
            ("fuel_canister", fuel_png, fuel_model),
        ):
            p_png = TEX_ITEM / f"{name}.png"
            p_mod = MODELS_ITEM / f"{name}.json"
            assert p_png.exists() and p_png.read_bytes() == raw_png, f"Item texture mismatch: {p_png}"
            assert p_mod.exists() and p_mod.read_bytes() == _dump_model(model), f"Item model mismatch: {p_mod}"
        print(f"complex_models --test OK ({len(textures)} textures, {len(all_models)} block models, 2 3D items)")
        return

    TEX_BLOCK.mkdir(parents=True, exist_ok=True)
    TEX_ITEM.mkdir(parents=True, exist_ok=True)
    MODELS_BLOCK.mkdir(parents=True, exist_ok=True)
    MODELS_ITEM.mkdir(parents=True, exist_ok=True)
    STATES.mkdir(parents=True, exist_ok=True)

    for name, img in textures.items():
        img.save(TEX_BLOCK / f"{name}.png", optimize=True)
    for name, model in all_models.items():
        (MODELS_BLOCK / f"{name}.json").write_bytes(_dump_model(model))
    for name, state in all_states.items():
        (STATES / f"{name}.json").write_bytes(_dump_model(state))
    emit(TEX_ITEM / "power_fuse.png", fuse_png)
    emit(MODELS_ITEM / "power_fuse.json", _dump_model(fuse_model))
    emit(TEX_ITEM / "fuel_canister.png", fuel_png)
    emit(MODELS_ITEM / "fuel_canister.json", _dump_model(fuel_model))
    print(f"Generated {len(textures)} block textures, {len(all_models)} block models, {len(all_states)} blockstates, 2 3D items")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--test", action="store_true")
    args = parser.parse_args()
    build(test_only=args.test)


if __name__ == "__main__":
    main()
