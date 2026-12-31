"""Generate M35A2-inspired 32x32 military truck textures, 3D relief models and blockstates.

Run with --test to verify committed assets match the generator output.
"""
import json
import math
import random
import struct
import sys
import zlib

from equipment import ASSETS, emit

TRUCK_TEXTURES = (
    'truck_body',
    'truck_body_stripe',
    'truck_bed',
    'truck_shelter',
    'truck_wheel_side',
    'truck_wheel_tread',
    'truck_grille',
    'truck_hood',
    'truck_door',
    'truck_dash',
    'truck_windshield',
    'truck_roof',
    'truck_slats',
    'truck_canvas',
    'truck_canvas_stripe',
    'truck_chassis',
    'truck_seat',
)

# Authentic M35A2 warm olive-drab palette with multi-stop weathering, mud, rust and khaki canvas.
COLORS = {
    'olive_deep': (45, 50, 29, 255),
    'olive_dark': (62, 68, 39, 255),
    'olive_mid': (82, 90, 52, 255),
    'olive_base': (96, 105, 61, 255),
    'olive_light': (114, 123, 73, 255),
    'olive_hi': (132, 141, 88, 255),
    'shelter_deep': (38, 52, 46, 255),
    'shelter_dark': (54, 72, 64, 255),
    'shelter_base': (72, 94, 84, 255),
    'shelter_light': (94, 118, 106, 255),
    'shelter_hi': (116, 140, 128, 255),
    'steel_deep': (28, 31, 33, 255),
    'steel_dark': (50, 55, 58, 255),
    'steel_mid': (76, 82, 86, 255),
    'steel_light': (110, 118, 122, 255),
    'steel_hi': (146, 154, 158, 255),
    'rubber_deep': (20, 22, 24, 255),
    'rubber_dark': (34, 38, 40, 255),
    'rubber_mid': (48, 53, 56, 255),
    'rubber_dust': (72, 66, 52, 255),
    'mud_dark': (66, 54, 38, 255),
    'mud_mid': (90, 74, 52, 255),
    'mud_light': (114, 96, 68, 255),
    'rust_dark': (98, 52, 28, 255),
    'rust_mid': (136, 74, 38, 255),
    'rust_light': (168, 98, 50, 255),
    'wood_dark': (64, 55, 38, 255),
    'wood_mid': (84, 74, 49, 255),
    'wood_light': (102, 92, 60, 255),
    'canvas_deep': (76, 78, 52, 255),
    'canvas_dark': (94, 97, 65, 255),
    'canvas_base': (114, 118, 80, 255),
    'canvas_light': (134, 138, 96, 255),
    'canvas_hi': (154, 156, 114, 255),
    'stencil': (218, 212, 188, 255),
    'stripe_mid': (228, 224, 206, 255),
    'stripe_hi': (244, 240, 226, 255),
    'stripe_wear': (184, 182, 156, 255),
    'amber_dark': (168, 96, 24, 255),
    'amber': (222, 146, 42, 255),
    'amber_hi': (246, 198, 96, 255),
    'red_dark': (132, 28, 24, 255),
    'red': (194, 44, 36, 255),
    'lamp_edge': (136, 146, 132, 255),
    'lamp_core': (204, 214, 198, 255),
    'lamp_hi': (236, 242, 232, 255),
    'dial_bg': (158, 174, 146, 255),
    'dial_ring': (38, 42, 40, 255),
    'needle': (206, 72, 46, 255),
    'glass_tint': (106, 128, 122, 108),
    'glass_dust': (132, 146, 130, 132),
    'glass_glare': (194, 208, 198, 156),
    'glass_crack': (48, 58, 54, 165),
    'black': (16, 18, 19, 255),
    'yellow_mark': (198, 168, 66, 255),
}


class Canvas:
    def __init__(self, size, fill):
        self.w = size
        self.h = size
        c = COLORS[fill] if isinstance(fill, str) else fill
        self.px = [[c for _ in range(size)] for _ in range(size)]

    def put(self, x, y, color):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y][x] = COLORS[color] if isinstance(color, str) else color

    def blend(self, x, y, delta):
        if 0 <= x < self.w and 0 <= y < self.h:
            r, g, b, a = self.px[y][x]
            self.px[y][x] = (
                max(0, min(255, r + delta)),
                max(0, min(255, g + delta)),
                max(0, min(255, b + delta)),
                a,
            )

    def rect(self, x0, y0, x1, y1, color):
        for y in range(y0, y1):
            for x in range(x0, x1):
                self.put(x, y, color)

    def hline(self, x0, x1, y, color):
        self.rect(x0, y, x1, y + 1, color)

    def vline(self, x, y0, y1, color):
        self.rect(x, y0, x + 1, y1, color)

    def bolt(self, x, y, light='olive_hi', dark='olive_deep'):
        self.put(x, y, light)
        self.put(x + 1, y, dark)
        self.put(x, y + 1, dark)

    def grain(self, seed, strength=6, y0=0, y1=None):
        rng = random.Random(seed)
        limit = self.h if y1 is None else y1
        for y in range(y0, limit):
            for x in range(self.w):
                self.blend(x, y, rng.randint(-strength, strength))

    def mud_splash(self, seed, y_start=24):
        rng = random.Random(seed)
        for x in range(self.w):
            rise = rng.randint(0, 4)
            for y in range(max(y_start, self.h - 2 - rise), self.h):
                roll = rng.random()
                if roll < 0.45:
                    self.put(x, y, 'mud_dark')
                elif roll < 0.80:
                    self.put(x, y, 'mud_mid')
                else:
                    self.put(x, y, 'mud_light')
            if rng.random() < 0.35:
                self.put(x, y_start - rng.randint(0, 2), 'mud_mid')

    def rust_patch(self, cx, cy, seed, radius=2):
        rng = random.Random(seed)
        for dy in range(-radius, radius + 1):
            for dx in range(-radius, radius + 1):
                if dx * dx + dy * dy <= radius * radius + rng.randint(0, 1):
                    self.put(cx + dx, cy + dy, rng.choice(('rust_dark', 'rust_mid', 'rust_light')))

    def to_png(self):
        def chunk(tag, data):
            return struct.pack('>I', len(data)) + tag + data + struct.pack('>I', zlib.crc32(tag + data))

        raw = b''.join(b'\0' + b''.join(bytes(c) for c in row) for row in self.px)
        return (
            b'\x89PNG\r\n\x1a\n'
            + chunk(b'IHDR', struct.pack('>IIBBBBB', self.w, self.h, 8, 6, 0, 0, 0))
            + chunk(b'IDAT', zlib.compress(raw, 9))
            + chunk(b'IEND', b'')
        )


def make_body_canvas():
    c = Canvas(32, 'olive_base')
    # Clean matte stamped olive-drab military sheet metal (no repeating bottom mud stripe or loud rust dots!).
    c.grain(3901, 4)
    c.hline(0, 32, 0, 'olive_deep')
    c.hline(1, 31, 1, 'olive_hi')
    c.hline(1, 31, 2, 'olive_light')
    c.vline(0, 0, 32, 'olive_deep')
    c.vline(1, 1, 31, 'olive_light')
    c.vline(31, 0, 32, 'olive_deep')
    c.vline(30, 1, 31, 'olive_dark')
    c.hline(1, 31, 15, 'olive_dark')
    c.hline(1, 31, 16, 'olive_light')
    c.hline(0, 32, 31, 'olive_deep')
    for x in (3, 11, 20, 28):
        c.bolt(x, 3)
        c.bolt(x, 27)
    # Subtle worn olive-steel paint scuff & dusty lower bevel without harsh brown bands.
    c.rect(22, 6, 25, 7, 'olive_dark')
    c.put(23, 6, 'steel_mid')
    c.hline(1, 31, 30, 'olive_dark')
    return c


def tex_body():
    return make_body_canvas().to_png()


def tex_body_stripe():
    c = make_body_canvas()
    # Weathered painted white tactical recognition band identifying the convoy lead truck.
    rng = random.Random(3908)
    for y in range(8, 22):
        for x in range(1, 31):
            if y in (8, 21) and rng.random() < 0.35:
                continue
            tone = 'stripe_hi' if y < 12 else ('stripe_mid' if y < 18 else 'stripe_wear')
            if rng.random() < 0.08:
                tone = 'olive_mid'
            c.put(x, y, tone)
    c.hline(1, 31, 15, 'olive_dark')
    c.grain(3909, 4, 8, 22)
    return c.to_png()


def tex_bed():
    c = Canvas(32, 'wood_mid')
    for row in range(0, 32, 8):
        c.rect(0, row, 32, row + 8, 'wood_mid' if (row // 8) % 2 == 0 else 'wood_dark')
        c.hline(0, 32, row, 'olive_deep')
        c.hline(0, 32, row + 1, 'wood_light')
        c.hline(0, 32, row + 7, 'steel_deep')
    c.grain(3910, 7)
    for x in (6, 23):
        c.rect(x, 0, x + 3, 32, 'steel_dark')
        c.vline(x + 1, 0, 32, 'steel_mid')
        for y in (3, 11, 19, 27):
            c.put(x + 1, y, 'steel_hi')
    c.rust_patch(14, 14, 3911, 2)
    c.mud_splash(3912, 28)
    return c.to_png()


def tex_shelter():
    # Armored olive-slate military radio communications shelter (M109 / KUNG van box).
    c = Canvas(32, 'shelter_base')
    c.grain(3915, 5)
    c.hline(0, 32, 0, 'shelter_deep')
    c.hline(1, 31, 1, 'shelter_hi')
    c.hline(0, 32, 31, 'shelter_deep')
    c.vline(0, 0, 32, 'shelter_deep')
    c.vline(31, 0, 32, 'shelter_deep')
    # Horizontal stiffening corrugations & equipment panel seam.
    for y in (7, 15, 23):
        c.hline(1, 31, y, 'shelter_deep')
        c.hline(1, 31, y + 1, 'shelter_light')
    # Corner rivets + louvered radio cooling vents + yellow signal stencil stripe.
    for x in (3, 11, 20, 28):
        c.bolt(x, 3, 'shelter_hi', 'shelter_deep')
        c.bolt(x, 26, 'shelter_hi', 'shelter_deep')
    for vx in range(5, 17, 3):
        c.rect(vx, 10, vx + 2, 14, 'shelter_deep')
        c.vline(vx + 2, 10, 14, 'shelter_light')
    c.rect(20, 18, 28, 21, 'yellow_mark')
    c.hline(21, 27, 19, 'steel_deep')
    c.hline(1, 31, 30, 'shelter_dark')
    return c.to_png()


def tex_wheel_side():
    c = Canvas(32, 'rubber_deep')
    cx = cy = 15.5
    rng = random.Random(3920)
    for y in range(32):
        for x in range(32):
            dx, dy = x - cx, y - cy
            r = math.hypot(dx, dy)
            ang = math.atan2(dy, dx)
            if r > 15.2:
                c.put(x, y, 'rubber_deep')
            elif r > 12.6:
                lug = int((ang + math.pi) / (math.pi / 8)) % 2 == 0
                c.put(x, y, 'rubber_mid' if lug else 'rubber_dark')
                if r > 13.8 and rng.random() < 0.25:
                    c.put(x, y, 'rubber_dust')
            elif r > 9.4:
                c.put(x, y, 'rubber_dark' if r > 10.6 else 'rubber_deep')
                if 10.6 < r < 12.2 and rng.random() < 0.22:
                    c.put(x, y, 'rubber_dust')
            elif r > 8.1:
                c.put(x, y, 'olive_light' if dy < 0 else 'olive_dark')
            elif r > 4.2:
                c.put(x, y, 'olive_base' if dy < 2 else 'olive_mid')
            elif r > 3.0:
                c.put(x, y, 'olive_deep')
            else:
                c.put(x, y, 'olive_light' if dy < 0 else 'olive_mid')
    for i in range(6):
        a = i * math.pi / 3.0 + math.pi / 6.0
        lx, ly = round(cx + math.cos(a) * 5.8), round(cy + math.sin(a) * 5.8)
        c.put(lx, ly, 'steel_hi')
        c.put(lx + 1, ly + 1, 'olive_deep')
        vx, vy = round(cx + math.cos(a + math.pi / 6.0) * 7.2), round(cy + math.sin(a + math.pi / 6.0) * 7.2)
        c.put(vx, vy, 'steel_deep')
    c.grain(3921, 4)
    return c.to_png()


def tex_wheel_tread():
    c = Canvas(32, 'rubber_deep')
    for y in range(0, 32, 4):
        shift = (y // 4) % 2
        c.rect(0, y, 32, y + 3, 'rubber_dark')
        for x in range(32):
            left_half = x < 15
            right_half = x >= 17
            if (left_half and shift == 0) or (right_half and shift == 1):
                c.put(x, y, 'rubber_mid')
                c.put(x, y + 1, 'rubber_mid')
                c.put(x, y + 2, 'rubber_dark')
            elif 15 <= x <= 16:
                c.put(x, y + 1, 'rubber_mid')
            else:
                c.put(x, y + 1, 'rubber_deep')
                c.put(x, y + 2, 'mud_dark' if (x + y) % 5 == 0 else 'rubber_deep')
    c.grain(3925, 5)
    return c.to_png()


def tex_grille():
    c = Canvas(32, 'olive_base')
    c.rect(0, 0, 32, 18, 'black')
    for y in range(0, 18, 2):
        for x in range(0, 32, 2):
            c.put(x, y, 'steel_mid')
            c.put(x + 1, y, 'steel_dark')
            c.put(x, y + 1, 'steel_dark')
    for y in (3, 7, 11, 15):
        c.hline(0, 32, y, 'olive_mid')
        c.hline(0, 32, y + 1, 'olive_deep')
    c.rect(0, 18, 32, 32, 'olive_dark')
    for y in range(18, 32):
        for x in range(1, 15):
            r = math.hypot(x - 7.5, y - 24.5)
            if r < 6.4:
                c.put(x, y, 'lamp_hi' if r < 2.8 else ('lamp_core' if r < 4.8 else 'lamp_edge'))
            elif r < 7.2:
                c.put(x, y, 'steel_dark')
    for y in range(19, 31):
        for x in range(18, 30):
            r = math.hypot(x - 23.5, y - 24.5)
            if r < 5.2:
                c.put(x, y, 'amber_hi' if r < 2.0 else ('amber' if r < 3.9 else 'amber_dark'))
            elif r < 6.0:
                c.put(x, y, 'steel_deep')
    c.rect(15, 19, 18, 25, 'red')
    c.put(16, 21, 'amber_hi')
    c.rect(15, 26, 18, 31, 'red_dark')
    return c.to_png()


def tex_hood():
    c = Canvas(32, 'olive_base')
    c.grain(3930, 5)
    c.rect(0, 0, 32, 12, 'olive_light')
    c.grain(3931, 4, 0, 12)
    c.hline(0, 32, 0, 'olive_deep')
    c.hline(0, 32, 1, 'olive_hi')
    c.hline(0, 32, 31, 'olive_deep')
    for x in range(4, 28, 4):
        c.rect(x, 16, x + 2, 26, 'olive_deep')
        c.vline(x + 2, 16, 26, 'olive_light')
    c.rect(7, 8, 10, 9, 'olive_dark')
    return c.to_png()


def tex_door():
    c = Canvas(32, 'olive_base')
    c.grain(3940, 4)
    c.rect(0, 0, 32, 2, 'olive_deep')
    c.hline(2, 30, 2, 'olive_hi')
    c.vline(0, 0, 32, 'olive_deep')
    c.vline(1, 2, 30, 'olive_light')
    c.vline(31, 0, 32, 'olive_deep')
    c.vline(30, 2, 30, 'olive_dark')
    c.hline(2, 30, 8, 'olive_dark')
    c.hline(2, 30, 9, 'olive_hi')
    c.rect(5, 12, 22, 14, 'stencil')
    for x, w in ((6, 3), (11, 4), (17, 4)):
        c.rect(x, 16, x + w, 19, 'stencil')
        c.rect(x + 1, 17, x + w - 1, 18, 'olive_base')
    c.hline(2, 30, 29, 'olive_dark')
    c.hline(2, 30, 30, 'olive_deep')
    return c.to_png()


def tex_dash():
    c = Canvas(32, 'olive_dark')
    c.grain(3950, 4)
    c.rect(2, 2, 30, 17, 'steel_deep')
    c.rect(3, 3, 29, 16, 'steel_dark')
    for gx, needle_dx, needle_dy in ((8, 2, -2), (16, -2, -2), (24, -2, 1)):
        for dy in range(-4, 5):
            for dx in range(-4, 5):
                r = math.hypot(dx, dy)
                if r < 3.4:
                    c.put(gx + dx, 9 + dy, 'dial_bg')
                elif r < 4.3:
                    c.put(gx + dx, 9 + dy, 'dial_ring')
        c.put(gx, 9, 'black')
        c.put(gx + needle_dx // 2, 9 + needle_dy // 2, 'needle')
        c.put(gx + needle_dx, 9 + needle_dy, 'needle')
    c.rect(4, 20, 14, 26, 'steel_mid')
    c.hline(5, 13, 22, 'stencil')
    c.hline(5, 11, 24, 'stencil')
    for sx in (18, 22, 26):
        c.rect(sx, 21, sx + 2, 25, 'steel_deep')
        c.put(sx, 22, 'steel_hi')
    return c.to_png()


def tex_windshield():
    c = Canvas(32, 'glass_tint')
    c.rect(0, 0, 32, 3, 'olive_dark')
    c.rect(0, 29, 32, 32, 'olive_dark')
    c.rect(0, 0, 3, 32, 'olive_dark')
    c.rect(29, 0, 32, 32, 'olive_dark')
    c.rect(3, 3, 29, 4, 'steel_deep')
    c.rect(3, 28, 29, 29, 'steel_deep')
    c.rect(3, 3, 4, 29, 'steel_deep')
    c.rect(28, 3, 29, 29, 'steel_deep')
    for y in range(4, 28):
        for x in range(4, 28):
            if math.hypot(x - 16, y - 4) > 19.5:
                c.put(x, y, 'glass_dust')
    for i in range(9):
        c.put(8 + i, 8 + i, 'glass_glare')
    for x, y in ((23, 7), (22, 8), (21, 9), (20, 11), (19, 12), (22, 10), (24, 11)):
        c.put(x, y, 'glass_crack')
    return c.to_png()


def tex_roof():
    c = Canvas(32, 'olive_light')
    c.grain(3960, 4)
    c.hline(0, 32, 0, 'olive_deep')
    c.hline(0, 32, 1, 'olive_hi')
    c.hline(0, 32, 31, 'olive_deep')
    for x in (6, 15, 24):
        c.vline(x, 2, 30, 'olive_dark')
        c.vline(x + 1, 2, 30, 'olive_hi')
    return c.to_png()


def tex_slats():
    c = Canvas(32, 'olive_base')
    c.grain(3970, 5)
    for y in range(0, 32, 8):
        c.hline(0, 32, y, 'olive_deep')
        c.hline(0, 32, y + 1, 'olive_light')
        c.hline(0, 32, y + 7, 'olive_dark')
    c.rect(22, 20, 28, 25, 'yellow_mark')
    c.hline(23, 27, 22, 'steel_deep')
    c.hline(0, 32, 30, 'olive_dark')
    return c.to_png()


def make_canvas_base():
    c = Canvas(32, 'canvas_base')
    for x in range(32):
        wave = math.sin(x * math.pi / 8.0)
        tone = 'canvas_light' if wave > 0.45 else ('canvas_dark' if wave < -0.45 else 'canvas_base')
        c.vline(x, 0, 32, tone)
    c.grain(3980, 6)
    for y in (0, 24, 31):
        c.hline(0, 32, y, 'canvas_deep')
    c.hline(0, 32, 1, 'canvas_hi')
    for x in range(4, 30, 6):
        c.rect(x, 26, x + 2, 28, 'amber_dark')
        c.put(x, 26, 'amber')
        c.put(x + 1, 28, 'canvas_deep')
    return c


def tex_canvas():
    return make_canvas_base().to_png()


def tex_canvas_stripe():
    c = make_canvas_base()
    # Bold painted white convoy-leader band across the canvas tarpaulin.
    rng = random.Random(3985)
    for y in range(2, 23):
        for x in range(32):
            if y in (2, 22) and rng.random() < 0.35:
                continue
            wave = math.sin(x * math.pi / 8.0)
            tone = 'stripe_hi' if wave > 0.35 else ('stripe_wear' if wave < -0.45 else 'stripe_mid')
            if rng.random() < 0.06:
                tone = 'canvas_light'
            c.put(x, y, tone)
    c.grain(3986, 4, 2, 23)
    return c.to_png()


def tex_chassis():
    c = Canvas(32, 'steel_dark')
    c.grain(3990, 5)
    c.hline(0, 32, 0, 'steel_deep')
    c.hline(0, 32, 1, 'steel_light')
    c.hline(0, 32, 31, 'steel_deep')
    for x in (4, 15, 26):
        c.bolt(x, 4, 'steel_hi', 'steel_deep')
        c.bolt(x, 26, 'steel_hi', 'steel_deep')
    c.rust_patch(18, 16, 3991, 2)
    return c.to_png()


def tex_seat():
    c = Canvas(32, 'canvas_dark')
    c.grain(3995, 6)
    c.rect(0, 0, 32, 2, 'olive_deep')
    c.rect(0, 30, 32, 32, 'olive_deep')
    c.rect(0, 0, 2, 32, 'olive_deep')
    c.rect(30, 0, 32, 32, 'olive_deep')
    for x in (8, 16, 24):
        c.vline(x, 2, 30, 'canvas_deep')
        c.vline(x + 1, 2, 30, 'canvas_light')
    return c.to_png()


def box(x0, y0, z0, x1, y1, z1, tex, uv=None, face_tex=None):
    faces = {}
    for side in ('north', 'south', 'east', 'west', 'up', 'down'):
        t = (face_tex or {}).get(side, tex)
        face = {'texture': '#' + t}
        if uv and side in uv:
            face['uv'] = uv[side]
        faces[side] = face
    return {'from': [x0, y0, z0], 'to': [x1, y1, z1], 'faces': faces}


def validate_model(name, data):
    elements = data.get('elements', [])
    for el in elements:
        x0, y0, z0 = el['from']
        x1, y1, z1 = el['to']
        assert 0 <= x0 < x1 <= 16, (name, 'x', el)
        assert 0 <= y0 < y1 <= 16, (name, 'y', el)
        assert 0 <= z0 < z1 <= 16, (name, 'z', el)
        for face in el['faces'].values():
            if 'uv' in face:
                u0, v0, u1, v1 = face['uv']
                assert 0 <= u0 <= 16 and 0 <= u1 <= 16 and 0 <= v0 <= 16 and 0 <= v1 <= 16, (name, face)
    for i in range(len(elements)):
        a = elements[i]
        for j in range(i + 1, len(elements)):
            b = elements[j]
            for axis in range(3):
                for end in ('from', 'to'):
                    if abs(a[end][axis] - b[end][axis]) < 1e-6:
                        overlaps = all(
                            max(a['from'][k], b['from'][k]) < min(a['to'][k], b['to'][k]) - 1e-6
                            for k in range(3) if k != axis
                        )
                        assert not overlaps, f'{name}: coplanar {end}[{axis}] between parts {i} and {j}: {a} vs {b}'


def write_model(name, data):
    validate_model(name, data)
    raw = json.dumps(data, indent=2)
    if 'elements' in data:
        rows = ',\n    '.join(json.dumps(e, separators=(',', ':')) for e in data['elements'])
        raw = raw.split('  "elements":')[0] + '  "elements": [\n    ' + rows + '\n  ]\n}'
    emit(ASSETS / f'models/block/{name}.json', (raw + '\n').encode('utf-8'))


def write_facing_state(block_name, model_name):
    variants = {}
    for i, facing in enumerate(('north', 'east', 'south', 'west')):
        entry = {'model': f'warstuff:block/{model_name}'}
        if i:
            entry['y'] = i * 90
        variants[f'facing={facing}'] = entry
    emit(ASSETS / f'blockstates/{block_name}.json',
         (json.dumps({'variants': variants}, indent=2) + '\n').encode('utf-8'))


def write_variant_state(block_name, base_model, alt_model):
    variants = {}
    for alt_val, model_name in (('false', base_model), ('true', alt_model)):
        for i, facing in enumerate(('north', 'east', 'south', 'west')):
            entry = {'model': f'warstuff:block/{model_name}'}
            if i:
                entry['y'] = i * 90
            variants[f'alt={alt_val},facing={facing}'] = entry
    emit(ASSETS / f'blockstates/{block_name}.json',
         (json.dumps({'variants': variants}, indent=2) + '\n').encode('utf-8'))


def write_enum_state(block_name, prop, values, prefix):
    variants = {}
    for val in values:
        for i, facing in enumerate(('north', 'east', 'south', 'west')):
            entry = {'model': f'warstuff:block/{prefix}_{val}'}
            if i:
                entry['y'] = i * 90
            variants[f'facing={facing},{prop}={val}'] = entry
    emit(ASSETS / f'blockstates/{block_name}.json',
         (json.dumps({'variants': variants}, indent=2) + '\n').encode('utf-8'))


def write_grille_state():
    variants = {}
    for val in ('left', 'center', 'right'):
        for lower in ('false', 'true'):
            suffix = '_lower' if lower == 'true' else ''
            for i, facing in enumerate(('north', 'east', 'south', 'west')):
                entry = {'model': f'warstuff:block/truck_grille_{val}{suffix}'}
                if i:
                    entry['y'] = i * 90
                variants[f'facing={facing},lower={lower},section={val}'] = entry
    emit(ASSETS / 'blockstates/truck_grille.json',
         (json.dumps({'variants': variants}, indent=2) + '\n').encode('utf-8'))


def write_canopy_state():
    variants = {}
    for val in ('side', 'edge', 'slope', 'crown'):
        for stripe in ('false', 'true'):
            suffix = '_stripe' if stripe == 'true' else ''
            for i, facing in enumerate(('north', 'east', 'south', 'west')):
                entry = {'model': f'warstuff:block/truck_canvas_{val}{suffix}'}
                if i:
                    entry['y'] = i * 90
                variants[f'facing={facing},profile={val},stripe={stripe}'] = entry
    emit(ASSETS / 'blockstates/truck_canvas.json',
         (json.dumps({'variants': variants}, indent=2) + '\n').encode('utf-8'))


def build_models():
    t_body = 'warstuff:block/truck_body'
    t_body_stripe = 'warstuff:block/truck_body_stripe'
    t_bed = 'warstuff:block/truck_bed'
    t_shelter = 'warstuff:block/truck_shelter'
    t_chassis = 'warstuff:block/truck_chassis'
    t_grille = 'warstuff:block/truck_grille'
    t_hood = 'warstuff:block/truck_hood'
    t_door = 'warstuff:block/truck_door'
    t_dash = 'warstuff:block/truck_dash'
    t_wind = 'warstuff:block/truck_windshield'
    t_roof = 'warstuff:block/truck_roof'
    t_slats = 'warstuff:block/truck_slats'
    t_canvas = 'warstuff:block/truck_canvas'
    t_canvas_stripe = 'warstuff:block/truck_canvas_stripe'
    t_seat = 'warstuff:block/truck_seat'

    # 1. Truck body (plain & white convoy-leader band), weathered flatbed floor & signal shelter armor.
    write_model('truck_body', {'parent': 'minecraft:block/cube_all', 'textures': {'all': t_body}})
    write_model('truck_body_stripe', {
        'parent': 'minecraft:block/cube_column',
        'textures': {'end': t_body, 'side': t_body_stripe},
    })
    emit(ASSETS / 'blockstates/truck_body.json', (json.dumps({'variants': {
        'stripe=false': {'model': 'warstuff:block/truck_body'},
        'stripe=true': {'model': 'warstuff:block/truck_body_stripe'},
    }}, indent=2) + '\n').encode('utf-8'))
    write_model('truck_bed', {'parent': 'minecraft:block/cube_all', 'textures': {'all': t_bed}})
    emit(ASSETS / 'blockstates/truck_bed.json',
         (json.dumps({'variants': {'': {'model': 'warstuff:block/truck_bed'}}}, indent=2) + '\n').encode('utf-8'))
    write_model('truck_shelter', {'parent': 'minecraft:block/cube_all', 'textures': {'all': t_shelter}})
    emit(ASSETS / 'blockstates/truck_shelter.json',
         (json.dumps({'variants': {'': {'model': 'warstuff:block/truck_shelter'}}}, indent=2) + '\n').encode('utf-8'))

    # 2. M35A2 7-strip rounded off-road military tire with deep-dish olive steel rim & hub.
    wheel_tex = {
        'side': 'warstuff:block/truck_wheel_side',
        'tread': 'warstuff:block/truck_wheel_tread',
        'body': t_body,
        'steel': t_chassis,
        'particle': '#side',
    }
    wheel_el = []
    strips = (
        (5, 11, 0, 1), (3, 13, 1, 2.5), (1.5, 14.5, 2.5, 4.5),
        (0.5, 15.5, 4.5, 11.5),
        (1.5, 14.5, 11.5, 13.5), (3, 13, 13.5, 15), (5, 11, 15, 16),
    )
    for x0, x1, y0, y1 in strips:
        uv = [x0, 16 - y1, x1, 16 - y0]
        wheel_el.append(box(
            x0, y0, 1.8, x1, y1, 13.2, 'tread',
            uv={'north': uv, 'south': uv},
            face_tex={'north': 'side', 'south': 'side'},
        ))
    wheel_el.extend([
        box(4.5, 10.5, 1.2, 11.5, 11.6, 1.8, 'body'),
        box(4.5, 4.4, 1.2, 11.5, 5.5, 1.8, 'body'),
        box(4.4, 5.5, 1.2, 5.5, 10.5, 1.8, 'body'),
        box(10.5, 5.5, 1.2, 11.6, 10.5, 1.8, 'body'),
        box(6.4, 6.4, 0.7, 9.6, 9.6, 1.8, 'body'),
        box(5.5, 5.5, 13.2, 10.5, 10.5, 16, 'steel'),
    ])
    write_model('truck_wheel', {'parent': 'minecraft:block/block', 'textures': wheel_tex, 'elements': wheel_el})
    write_facing_state('truck_wheel', 'truck_wheel')

    # 3. Clean full-width M35A2 olive-drab slab front bumper with EXACTLY TWO recovery tow shackles!
    bumper_tex = {'body': t_body, 'steel': t_chassis, 'particle': '#body'}
    bumper_center = [
        box(0, 7.5, 10.4, 16, 15.0, 14.6, 'body'),
        box(0, 6.5, 11.2, 16, 7.5, 15.4, 'steel'),
        box(2, 8.0, 14.6, 5, 13.5, 16, 'steel'),
        box(11, 8.0, 14.6, 14, 13.5, 16, 'steel'),
    ]
    bumper_left = [
        box(2, 7.5, 10.4, 16, 15.0, 14.6, 'body'),
        box(0.5, 7.5, 12.0, 2, 15.0, 16.0, 'body'),
        box(2, 8.0, 14.6, 16, 12.5, 16.0, 'steel'),
        # Left recovery tow shackle aligned cleanly with left frame rail!
        box(12.2, 9.4, 8.8, 14.4, 12.8, 10.4, 'steel'),
    ]
    bumper_right = [
        box(0, 7.5, 10.4, 14, 15.0, 14.6, 'body'),
        box(14, 7.5, 12.0, 15.5, 15.0, 16.0, 'body'),
        box(0, 8.0, 14.6, 14, 12.5, 16.0, 'steel'),
        # Right recovery tow shackle aligned cleanly with right frame rail!
        box(1.6, 9.4, 8.8, 3.8, 12.8, 10.4, 'steel'),
    ]
    write_model('truck_bumper_center', {'parent': 'minecraft:block/block', 'textures': bumper_tex, 'elements': bumper_center})
    write_model('truck_bumper_left', {'parent': 'minecraft:block/block', 'textures': bumper_tex, 'elements': bumper_left})
    write_model('truck_bumper_right', {'parent': 'minecraft:block/block', 'textures': bumper_tex, 'elements': bumper_right})
    write_enum_state('truck_bumper', 'section', ('left', 'center', 'right'), 'truck_bumper')

    # 4. Full-height iconic M35A2 square wire-mesh radiator grille & brush-guarded headlights!
    grille_tex = {'grille': t_grille, 'hood': t_hood, 'body': t_body, 'steel': t_chassis,
                  'dark': 'minecraft:block/black_concrete', 'particle': '#body'}
    grille_center = [
        box(0, 0, 1.8, 16, 8.5, 16, 'body', face_tex={'up': 'hood'}),
        box(0, 8.5, 2.2, 16, 10.5, 16, 'hood'),
        box(7.3, 10.5, 2.6, 8.7, 11.1, 16, 'body'),
        box(0, 0.0, 1.1, 16, 8.1, 1.8, 'grille', uv={'north': [0, 0, 16, 9]}),
        box(0, 5.4, 0.6, 16, 6.2, 1.1, 'body'),
        box(0, 1.8, 0.6, 16, 2.6, 1.1, 'body'),
        box(7.4, 0.0, 0.3, 8.6, 8.1, 0.6, 'body'),
    ]
    grille_left = [
        box(0, 0, 1.8, 16, 6.5, 16, 'body', face_tex={'west': 'hood', 'up': 'hood'}),
        box(2, 6.5, 1.8, 16, 8.5, 16, 'hood'),
        box(4, 8.5, 2.2, 16, 10.5, 16, 'hood'),
        box(2.8, 0.8, 1.2, 9.6, 7.6, 1.8, 'dark'),
        box(3.5, 1.5, 0.8, 8.9, 6.9, 1.2, 'grille', uv={'north': [0.5, 9, 7.5, 16]}),
        box(2.3, 0.4, 0.1, 3.0, 7.8, 0.8, 'body'),
        box(9.4, 0.4, 0.1, 10.1, 7.8, 0.8, 'body'),
        box(2.3, 7.8, 0.1, 10.1, 8.5, 0.8, 'body'),
        box(2.3, 0.0, 0.1, 10.1, 0.4, 0.8, 'body'),
        box(10.6, 0.0, 1.1, 16, 8.1, 1.8, 'grille', uv={'north': [0, 0, 8, 9]}),
    ]
    grille_right = [
        box(0, 0, 1.8, 16, 6.5, 16, 'body', face_tex={'east': 'hood', 'up': 'hood'}),
        box(0, 6.5, 1.8, 14, 8.5, 16, 'hood'),
        box(0, 8.5, 2.2, 12, 10.5, 16, 'hood'),
        box(6.4, 0.8, 1.2, 13.2, 7.6, 1.8, 'dark'),
        box(7.1, 1.5, 0.8, 12.5, 6.9, 1.2, 'grille', uv={'north': [0.5, 9, 7.5, 16]}),
        box(5.9, 0.4, 0.1, 6.6, 7.8, 0.8, 'body'),
        box(13.0, 0.4, 0.1, 13.7, 7.8, 0.8, 'body'),
        box(5.9, 7.8, 0.1, 13.7, 8.5, 0.8, 'body'),
        box(5.9, 0.0, 0.1, 13.7, 0.4, 0.8, 'body'),
        box(0, 0.0, 1.1, 5.4, 8.1, 1.8, 'grille', uv={'north': [8, 0, 16, 9]}),
    ]
    # Lower radiator apron & full-height wire-mesh extension down to the top of the front bumper!
    grille_center_lower = [
        box(0, 0, 1.8, 16, 16, 16, 'body'),
        box(0, 3.0, 1.1, 16, 16.0, 1.8, 'grille', uv={'north': [0, 0, 16, 9]}),
        box(0, 11.4, 0.6, 16, 12.2, 1.1, 'body'),
        box(0, 7.0, 0.6, 16, 7.8, 1.1, 'body'),
        box(0, 2.2, 0.6, 16, 3.0, 1.1, 'body'),
        box(7.4, 3.0, 0.3, 8.6, 16.0, 0.6, 'body'),
    ]
    grille_left_lower = [
        box(0, 0, 1.8, 16, 16, 16, 'body'),
        box(10.6, 3.0, 1.1, 16, 16.0, 1.8, 'grille', uv={'north': [0, 0, 8, 9]}),
        box(9.8, 2.2, 0.6, 10.6, 16.0, 1.8, 'body'),
        box(10.6, 2.2, 0.6, 16, 3.0, 1.1, 'body'),
        box(10.6, 7.0, 0.6, 16, 7.8, 1.1, 'body'),
        box(10.6, 11.4, 0.6, 16, 12.2, 1.1, 'body'),
    ]
    grille_right_lower = [
        box(0, 0, 1.8, 16, 16, 16, 'body'),
        box(0, 3.0, 1.1, 5.4, 16.0, 1.8, 'grille', uv={'north': [8, 0, 16, 9]}),
        box(5.4, 2.2, 0.6, 6.2, 16.0, 1.8, 'body'),
        box(0, 2.2, 0.6, 5.4, 3.0, 1.1, 'body'),
        box(0, 7.0, 0.6, 5.4, 7.8, 1.1, 'body'),
        box(0, 11.4, 0.6, 5.4, 12.2, 1.1, 'body'),
    ]
    write_model('truck_grille_center', {'parent': 'minecraft:block/block', 'textures': grille_tex, 'elements': grille_center})
    write_model('truck_grille_left', {'parent': 'minecraft:block/block', 'textures': grille_tex, 'elements': grille_left})
    write_model('truck_grille_right', {'parent': 'minecraft:block/block', 'textures': grille_tex, 'elements': grille_right})
    write_model('truck_grille_center_lower', {'parent': 'minecraft:block/block', 'textures': grille_tex, 'elements': grille_center_lower})
    write_model('truck_grille_left_lower', {'parent': 'minecraft:block/block', 'textures': grille_tex, 'elements': grille_left_lower})
    write_model('truck_grille_right_lower', {'parent': 'minecraft:block/block', 'textures': grille_tex, 'elements': grille_right_lower})
    write_grille_state()

    # 5. M35A2 fenders: LEFT = sloped front fender + amber turn signal pod, CENTER = open-under wing arch, RIGHT = rear taillight corner.
    fender_tex = {'body': t_body, 'steel': t_chassis, 'grille': t_grille, 'particle': '#body'}
    fender_front = [
        box(1, 0, 1.5, 15, 3.2, 6.5, 'body'),
        box(1, 3.2, 4.5, 15, 6.8, 10.5, 'body'),
        box(1, 6.8, 8.5, 15, 10.2, 16, 'body'),
        # Iconic M35A2 amber turn-signal / blackout marker pod on front fender slope!
        box(5, 6.8, 5.4, 11, 11.4, 8.5, 'body'),
        box(5.8, 7.6, 4.8, 10.2, 10.6, 5.4, 'grille', uv={'north': [9, 9.5, 15, 15.5]}),
    ]
    fender_arch = [
        # Flat horizontal olive wheel-arch wing leaving clean open space above front wheel!
        box(1, 6.8, 0, 15, 10.2, 16, 'body'),
        box(1, 5.6, 0, 15, 6.8, 2.5, 'steel'),
        box(1, 5.6, 13.5, 15, 6.8, 16, 'steel'),
    ]
    fender_rear = [
        box(0, 2, 0, 16, 16, 15, 'body'),
        box(0, 0, 0, 16, 2, 5, 'steel'),
        # Recessed military taillight cluster on south face (faces backward when FACING=front!).
        box(3, 5, 15, 13, 11, 15.5, 'steel'),
        box(4, 6, 15.5, 8.5, 10, 16, 'grille', uv={'south': [7.5, 9.5, 9, 12.5]}),
        box(9.5, 6, 15.5, 12, 10, 16, 'grille', uv={'south': [9, 9.5, 15, 15.5]}),
    ]
    write_model('truck_fender_left', {'parent': 'minecraft:block/block', 'textures': fender_tex, 'elements': fender_front})
    write_model('truck_fender_center', {'parent': 'minecraft:block/block', 'textures': fender_tex, 'elements': fender_arch})
    write_model('truck_fender_right', {'parent': 'minecraft:block/block', 'textures': fender_tex, 'elements': fender_rear})
    write_enum_state('truck_fender', 'section', ('left', 'center', 'right'), 'truck_fender')

    # 6. Continuous rounded-top M35A2 3-section olive engine hood (z=0..16 seamlessly flush with grille!).
    hood_tex = {'hood': t_hood, 'body': t_body, 'steel': t_chassis, 'particle': '#hood'}
    hood_center = [
        box(0, 0, 0, 16, 8.5, 16, 'hood'),
        box(0, 8.5, 0, 16, 10.5, 16, 'hood'),
        box(7.3, 10.5, 0, 8.7, 11.1, 16, 'body'),
        box(3, 10.5, 12.5, 7, 11.1, 15, 'steel'),
        box(9, 10.5, 12.5, 13, 11.1, 15, 'steel'),
    ]
    hood_left = [
        box(0, 0, 0, 16, 6.5, 16, 'hood'),
        box(2, 6.5, 0, 16, 8.5, 16, 'hood'),
        box(4, 8.5, 0, 16, 10.5, 16, 'hood'),
        box(0.5, 6.5, 2, 1.8, 7.6, 4.5, 'steel'),
    ]
    hood_right = [
        box(0, 0, 0, 16, 6.5, 16, 'hood'),
        box(0, 6.5, 0, 14, 8.5, 16, 'hood'),
        box(0, 8.5, 0, 12, 10.5, 16, 'hood'),
        # Iconic M35A2 cylindrical olive air-cleaner canister drum mounted on right side of hood!
        box(14, 6.5, 6, 16, 8.5, 13, 'body'),
        box(12.2, 8.5, 6, 16, 13.0, 13, 'body'),
        box(12.8, 13.0, 7, 15.4, 14.2, 12, 'body'),
        box(13.2, 9.2, 4.5, 14.8, 11.2, 6, 'steel'),
    ]
    write_model('truck_hood_center', {'parent': 'minecraft:block/block', 'textures': hood_tex, 'elements': hood_center})
    write_model('truck_hood_left', {'parent': 'minecraft:block/block', 'textures': hood_tex, 'elements': hood_left})
    write_model('truck_hood_right', {'parent': 'minecraft:block/block', 'textures': hood_tex, 'elements': hood_right})
    write_enum_state('truck_hood', 'section', ('left', 'center', 'right'), 'truck_hood')

    # 7. Thin cab A-pillars with 3D rearview side mirrors + iconic right-side vertical M35A2 exhaust stack!
    pillar_tex = {'body': t_body, 'steel': t_chassis, 'glass': t_wind, 'particle': '#body'}
    pillar_left = [
        box(0, 0, 6, 4.5, 16, 11.5, 'body'),
        box(0, 12, 3, 2, 13, 6, 'steel'),
        box(0, 4, 3, 2, 5, 6, 'steel'),
        box(0, 5, 2, 1.8, 12, 4.2, 'steel', face_tex={'south': 'glass'}),
    ]
    pillar_right = [
        box(11.5, 0, 6, 16, 16, 11.5, 'body'),
        box(12.2, 0, 11.5, 15.8, 3, 15.2, 'body'),
        box(11.8, 3, 11.5, 16, 4.2, 15.5, 'steel'),
        box(12.2, 4.2, 11.5, 15.8, 11, 15.2, 'body'),
        box(11.8, 11, 11.5, 16, 12.2, 15.5, 'steel'),
        box(12.2, 12.2, 11.5, 15.8, 16, 15.2, 'body'),
        box(14, 11.5, 3, 16, 12.5, 6, 'steel'),
        box(14.2, 5.5, 2, 16, 11.5, 4.2, 'steel', face_tex={'south': 'glass'}),
    ]
    write_model('truck_pillar', {'parent': 'minecraft:block/block', 'textures': pillar_tex, 'elements': pillar_left})
    write_model('truck_pillar_alt', {'parent': 'minecraft:block/block', 'textures': pillar_tex, 'elements': pillar_right})
    write_variant_state('truck_pillar', 'truck_pillar', 'truck_pillar_alt')

    # 8. Truck cab door: thin stamped olive door with handle, hinges & faded tactical marking.
    door_tex = {'door': t_door, 'steel': t_chassis, 'particle': '#door'}
    door_el = [
        box(0, 0, 1, 16, 16, 4.8, 'door'),
        box(10.5, 7.2, 0.2, 13.8, 8.4, 1, 'steel'),
        box(0.5, 2.5, 0.4, 2, 4.5, 1, 'steel'),
        box(0.5, 11.5, 0.4, 2, 13.5, 1, 'steel'),
    ]
    write_model('truck_door', {'parent': 'minecraft:block/block', 'textures': door_tex, 'elements': door_el})
    write_facing_state('truck_door', 'truck_door')

    # 9. Truck dashboard: olive firewall, 32x32 analog dial cluster, large 3D steering wheel & center-side gear stick.
    dash_tex = {'dash': t_dash, 'body': t_body, 'steel': t_chassis, 'dark': 'minecraft:block/black_concrete', 'particle': '#body'}
    dash_base = [
        box(0, 0, 8.5, 16, 16, 16, 'body'),
        box(0, 6.5, 4.5, 16, 13, 8.5, 'dash', uv={'north': [0, 0, 16, 9]}),
        box(0, 13, 3.8, 16, 14, 8.5, 'body'),
    ]
    dash_wheel = list(dash_base) + [
        box(7.2, 9.5, 2.2, 8.8, 11.1, 4.5, 'steel'),
        box(3.8, 13.5, 1.0, 12.2, 14.8, 2.2, 'dark'),
        box(3.8, 6.2, 1.0, 12.2, 7.5, 2.2, 'dark'),
        box(3.8, 7.5, 1.0, 5.1, 13.5, 2.2, 'dark'),
        box(10.9, 7.5, 1.0, 12.2, 13.5, 2.2, 'dark'),
        box(5.1, 9.8, 1.2, 10.9, 10.8, 2.0, 'steel'),
        box(7.5, 7.5, 1.2, 8.5, 9.8, 2.0, 'steel'),
        # Placed on local west side so after 180-deg cab rotation it sits beside the center aisle (driver's right hand).
        box(1.8, 0, 2.2, 2.8, 8.5, 3.2, 'steel'),
        box(1.2, 8.5, 1.6, 3.4, 10.2, 3.8, 'dark'),
    ]
    dash_console = list(dash_base) + [
        box(1.5, 7.5, 3.8, 14, 12, 4.5, 'body'),
        box(6.5, 10.2, 3.2, 9.2, 11.2, 3.8, 'steel'),
        box(2, 12.2, 3.0, 13.5, 12.8, 3.8, 'steel'),
    ]
    write_model('truck_dash', {'parent': 'minecraft:block/block', 'textures': dash_tex, 'elements': dash_wheel})
    write_model('truck_dash_alt', {'parent': 'minecraft:block/block', 'textures': dash_tex, 'elements': dash_console})
    write_variant_state('truck_dash', 'truck_dash', 'truck_dash_alt')

    # 10. M35A2 split flat windshield with TOP-mounted wiper & translucent dusty glass.
    wind_tex = {'glass': t_wind, 'body': t_body, 'dark': 'minecraft:block/black_concrete', 'particle': '#body'}
    wind_el = [
        box(0, 0, 6.2, 16, 1.8, 9.8, 'body'),
        box(0, 14.2, 6.2, 16, 16, 9.8, 'body'),
        box(0, 1.8, 6.2, 1.6, 14.2, 9.8, 'body'),
        box(14.4, 1.8, 6.2, 16, 14.2, 9.8, 'body'),
        box(1.6, 1.8, 7.4, 14.4, 14.2, 8.6, 'glass', uv={'north': [1.6, 1.8, 14.4, 14.2], 'south': [1.6, 1.8, 14.4, 14.2]}),
        box(7.5, 9.2, 6.4, 8.4, 14.2, 7.0, 'dark'),
        box(4.5, 8.4, 6.4, 9.5, 9.2, 7.0, 'dark'),
    ]
    write_model('truck_windshield', {
        'parent': 'minecraft:block/block',
        'render_type': 'minecraft:translucent',
        'textures': wind_tex,
        'elements': wind_el,
    })
    write_facing_state('truck_windshield', 'truck_windshield')

    # 11. Sleek cab/shelter roof + iconic curved vertical exhaust stack tip on right-front corner.
    roof_tex = {'roof': t_roof, 'body': t_body, 'steel': t_chassis, 'grille': t_grille, 'particle': '#roof'}
    roof_center = [
        box(0, 0, 0, 16, 4.5, 16, 'roof'),
        box(2, 4.5, 2, 3.6, 5.3, 14.5, 'roof'),
        box(7.2, 4.5, 2, 8.8, 5.3, 14.5, 'roof'),
        box(12.4, 4.5, 2, 14, 5.3, 14.5, 'roof'),
        box(6.5, 4.5, 0.5, 9.5, 5.8, 2, 'grille', uv={'north': [9, 9.5, 15, 15.5]}),
    ]
    roof_left = [
        box(1, 0, 0, 16, 4.0, 16, 'roof'),
        box(2.5, 4.0, 1, 16, 5.0, 15, 'roof'),
        box(0.5, 0, 0, 1, 2.2, 16, 'steel'),
    ]
    roof_right = [
        box(0, 0, 0, 15, 3.4, 16, 'roof'),
        box(0, 3.4, 2, 12, 4.5, 15, 'roof'),
        box(12.2, 3.4, 11.5, 15.8, 12.5, 15.2, 'body'),
        box(12.4, 12.5, 12.2, 15.6, 15.2, 15.8, 'steel'),
    ]
    write_model('truck_roof_center', {'parent': 'minecraft:block/block', 'textures': roof_tex, 'elements': roof_center})
    write_model('truck_roof_left', {'parent': 'minecraft:block/block', 'textures': roof_tex, 'elements': roof_left})
    write_model('truck_roof_right', {'parent': 'minecraft:block/block', 'textures': roof_tex, 'elements': roof_right})
    write_enum_state('truck_roof', 'section', ('left', 'center', 'right'), 'truck_roof')

    # 12. Iconic M35A2 SEE-THROUGH open-slat troop cargo racks!
    slats_tex = {'slats': t_slats, 'body': t_body, 'steel': t_chassis, 'particle': '#slats'}
    slats_el = [
        box(0, 0, 1.4, 16, 5.2, 4.4, 'slats', uv={'north': [0, 10, 16, 16], 'south': [0, 10, 16, 16]}),
        box(0, 6.4, 1.8, 16, 8.4, 3.8, 'slats', uv={'north': [0, 4, 16, 6.5], 'south': [0, 4, 16, 6.5]}),
        box(0, 9.8, 1.8, 16, 11.8, 3.8, 'slats', uv={'north': [0, 2, 16, 4.5], 'south': [0, 2, 16, 4.5]}),
        box(0, 13.2, 1.8, 16, 15.4, 3.8, 'slats', uv={'north': [0, 0, 16, 2.5], 'south': [0, 0, 16, 2.5]}),
        box(1.5, 0, 0.7, 3.1, 16, 1.4, 'body'),
        box(12.9, 0, 0.7, 14.5, 16, 1.4, 'body'),
        box(1.5, 0, 4.4, 3.1, 16, 5.1, 'body'),
        box(12.9, 0, 4.4, 14.5, 16, 5.1, 'body'),
        box(7.2, 1.4, 0.6, 8.8, 2.8, 1.4, 'steel'),
    ]
    write_model('truck_slats', {'parent': 'minecraft:block/block', 'textures': slats_tex, 'elements': slats_el})
    write_facing_state('truck_slats', 'truck_slats')

    # 13. Smooth 4-profile sweeping arched military tarpaulin (standard khaki & white-striped lead truck).
    canvas_profiles = {
        'side': [
            box(0, 0, 1.2, 16, 16, 4.2, 'canvas'),
            box(1.6, 0, 4.2, 3.0, 16, 5.4, 'steel'),
            box(13.0, 0, 4.2, 14.4, 16, 5.4, 'steel'),
        ],
        'edge': [
            box(0, 0, 1.2, 16, 3.5, 6, 'canvas'),
            box(0, 2.8, 6, 16, 6.2, 11.5, 'canvas'),
            box(0, 5.2, 11.5, 16, 8.2, 16, 'canvas'),
            box(1.8, 0, 6, 3.2, 2.8, 9, 'steel'),
            box(12.8, 0, 6, 14.2, 2.8, 9, 'steel'),
        ],
        'slope': [
            box(0, 6.2, 0, 16, 9.2, 8, 'canvas'),
            box(0, 8.2, 8, 16, 11.0, 16, 'canvas'),
            box(1.8, 5.0, 0, 3.2, 6.2, 8, 'steel'),
            box(12.8, 5.0, 0, 14.2, 6.2, 8, 'steel'),
        ],
        'crown': [
            box(0, 9.2, 0, 16, 12.2, 16, 'canvas'),
            box(0, 8.0, 1.8, 16, 9.2, 3.2, 'steel'),
            box(0, 8.0, 12.8, 16, 9.2, 14.2, 'steel'),
        ],
    }
    for suffix, tex_id in (('', t_canvas), ('_stripe', t_canvas_stripe)):
        tex = {'canvas': tex_id, 'steel': t_chassis, 'particle': '#canvas'}
        for prof, elements in canvas_profiles.items():
            write_model(f'truck_canvas_{prof}{suffix}', {'parent': 'minecraft:block/block', 'textures': tex, 'elements': elements})
    write_canopy_state()

    # 14. Under-chassis: LEFT = axle tube + frame rail, CENTER = differential pumpkin, RIGHT = saddle fuel tank.
    chassis_tex = {'body': t_body, 'steel': t_chassis, 'particle': '#steel'}
    chassis_shaft = [
        # Longitudinal frame rails + continuous axle tube linking left/right wheels to differential!
        box(3, 11.5, 0, 13, 16, 16, 'steel'),
        box(0, 6.0, 6.0, 16, 10.0, 10.0, 'steel'),
    ]
    chassis_diff = [
        box(0, 11.5, 0, 16, 16, 16, 'steel'),
        box(0, 6.0, 6.0, 4.5, 10.0, 10.0, 'steel'),
        box(4.5, 4.0, 4.5, 11.5, 11.5, 11.5, 'steel'),
        box(11.5, 6.0, 6.0, 16, 10.0, 10.0, 'steel'),
    ]
    chassis_tank = [
        box(1.5, 4, 1, 14.5, 14, 3.5, 'body'),
        box(1.0, 3.6, 3.5, 15.0, 14.4, 4.8, 'steel'),
        box(1.5, 4, 4.8, 14.5, 14, 11.2, 'body'),
        box(1.0, 3.6, 11.2, 15.0, 14.4, 12.5, 'steel'),
        box(1.5, 4, 12.5, 14.5, 14, 15, 'body'),
        box(5.5, 14, 1.4, 8.5, 16, 3.4, 'steel'),
    ]
    write_model('truck_chassis_left', {'parent': 'minecraft:block/block', 'textures': chassis_tex, 'elements': chassis_shaft})
    write_model('truck_chassis_center', {'parent': 'minecraft:block/block', 'textures': chassis_tex, 'elements': chassis_diff})
    write_model('truck_chassis_right', {'parent': 'minecraft:block/block', 'textures': chassis_tex, 'elements': chassis_tank})
    write_enum_state('truck_chassis', 'section', ('left', 'center', 'right'), 'truck_chassis')

    # 15. Cab running-board step (alt=false) & sleek dropped hinged steel-and-oak rear tailgate (alt=true).
    step_tex = {'body': t_body, 'bed': t_bed, 'steel': t_chassis, 'particle': '#steel'}
    step_el = [
        box(0, 6.2, 8, 16, 8, 15.5, 'steel'),
        box(1, 0, 8.5, 3, 6.2, 10.5, 'steel'),
        box(13, 0, 8.5, 15, 6.2, 10.5, 'steel'),
        box(0, 0, 0, 16, 14, 8, 'body'),
        box(0, 14, 0, 16, 16, 8, 'steel'),
    ]
    tailgate_el = [
        # Clean horizontal hinged tailgate platform flush with flatbed deck (no hanging legs!).
        box(0, 11.2, 0, 16, 14.8, 12.5, 'body', face_tex={'up': 'bed'}),
        box(0, 10.4, 0, 16, 11.2, 3.0, 'steel'),
        box(0, 11.2, 12.5, 16, 14.8, 14.2, 'steel'),
        box(1.5, 14.8, 0.5, 3.0, 15.4, 12.5, 'steel'),
        box(13.0, 14.8, 0.5, 14.5, 15.4, 12.5, 'steel'),
    ]
    write_model('truck_step', {'parent': 'minecraft:block/block', 'textures': step_tex, 'elements': step_el})
    write_model('truck_step_alt', {'parent': 'minecraft:block/block', 'textures': step_tex, 'elements': tailgate_el})
    write_variant_state('truck_step', 'truck_step', 'truck_step_alt')

    # 16. Weathered olive-canvas military cab seat on tubular steel frame.
    seat_tex = {'seat': t_seat, 'steel': t_chassis, 'particle': '#seat'}
    seat_el = [
        box(2, 0, 2, 4, 4, 4, 'steel'),
        box(12, 0, 2, 14, 4, 4, 'steel'),
        box(2, 0, 12, 4, 4, 14, 'steel'),
        box(12, 0, 12, 14, 4, 14, 'steel'),
        box(1, 4, 1.5, 15, 7.5, 14.5, 'seat'),
        box(1.2, 7.5, 11.2, 14.8, 16, 14.5, 'seat'),
    ]
    write_model('truck_seat', {'parent': 'minecraft:block/block', 'textures': seat_tex, 'elements': seat_el})
    write_facing_state('truck_seat', 'truck_seat')


def generate():
    generators = {
        'truck_body': tex_body,
        'truck_body_stripe': tex_body_stripe,
        'truck_bed': tex_bed,
        'truck_shelter': tex_shelter,
        'truck_wheel_side': tex_wheel_side,
        'truck_wheel_tread': tex_wheel_tread,
        'truck_grille': tex_grille,
        'truck_hood': tex_hood,
        'truck_door': tex_door,
        'truck_dash': tex_dash,
        'truck_windshield': tex_windshield,
        'truck_roof': tex_roof,
        'truck_slats': tex_slats,
        'truck_canvas': tex_canvas,
        'truck_canvas_stripe': tex_canvas_stripe,
        'truck_chassis': tex_chassis,
        'truck_seat': tex_seat,
    }
    assert tuple(generators) == TRUCK_TEXTURES
    for name, fn in generators.items():
        emit(ASSETS / f'textures/block/{name}.png', fn())
    build_models()
    if '--test' not in sys.argv:
        print(f'{len(TRUCK_TEXTURES)} M35A2 32x32 truck textures & 3D relief models OK')


if __name__ == '__main__':
    generate()
