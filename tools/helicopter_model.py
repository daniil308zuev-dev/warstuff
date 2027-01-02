"""Собирает сбитый вертолёт из одной объёмной модели и режет её на блоки.

Корпус рисуется в сетке с шагом 2 пикселя (1/8 блока), затем каждая клетка 16x16x16 превращается
в набор непересекающихся коробок. Поэтому швов и мерцания граней не бывает по построению.

Запуск без аргументов пишет модели, текстуры, blockstate и HelicopterShape.java, --test сверяет их.
--preview FILE рисует вертолёт с двух сторон, чтобы посмотреть на него без игры.
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'src/main/resources/assets/warstuff'
JAVA = ROOT / 'src/main/java/warstuff/block/HelicopterShape.java'

# Границы в блоках относительно центра постройки: нос смотрит на -Z, грузовая дверь на +X.
LO = np.array((-8, 0, -8))
HI = np.array((7, 8, 12))
STEP = 2
PER = 16 // STEP
SIZE = tuple((HI - LO) * PER)

AIR = 0
NAMES = ('air', 'hull', 'dark', 'scorch', 'soot', 'metal', 'inner', 'glass', 'blade', 'tip', 'rust', 'seat', 'mark',
         'stripe', 'panel')
M = {name: i for i, name in enumerate(NAMES)}
GLASS = M['glass']

rng = np.random.default_rng(1968)
grid = np.zeros(SIZE, np.uint8)
ix, iy, iz = np.indices(SIZE)
# Центры вокселей в пикселях постройки.
X = (ix + .5) * STEP + LO[0] * 16
Y = (iy + .5) * STEP + LO[1] * 16
Z = (iz + .5) * STEP + LO[2] * 16
CX = 8.0


def smooth_noise(cell, seed):
    """Плавный шум: случайная решётка с линейной интерполяцией."""
    r = np.random.default_rng(seed)
    shape = [int(s * STEP / cell) + 3 for s in SIZE]
    lattice = r.random(shape)
    out = 0
    p = [(i * STEP) / cell for i in (ix, iy, iz)]
    f = [np.floor(a).astype(int) for a in p]
    t = [a - b for a, b in zip(p, f)]
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                w = ((t[0] if dx else 1 - t[0]) * (t[1] if dy else 1 - t[1]) * (t[2] if dz else 1 - t[2]))
                out = out + w * lattice[f[0] + dx, f[1] + dy, f[2] + dz]
    return out


BROAD = smooth_noise(18, 7)
FINE = smooth_noise(8, 11)


def put(mask, name):
    grid[mask] = M[name]


def box(x0, y0, z0, x1, y1, z1, name):
    put((X > x0) & (X < x1) & (Y > y0) & (Y < y1) & (Z > z0) & (Z < z1), name)


def body(z):
    """Полуширина, низ и верх корпуса в сечении z."""
    nose = np.clip((-46 - z) / 48, 0, 1)
    rear = np.clip((z - 54) / 30, 0, 1)
    half = 28 * np.sqrt(np.clip(1 - .88 * nose ** 2.6, 0, 1)) * (1 - .70 * rear)
    low = 17 + 9 * nose ** 2 + 29 * rear ** 1.2
    high = 76 - 36 * nose ** 1.35 - 8 * rear
    return half, low, high


def inside(shrink=0.0, power=4.5):
    half, low, high = body(Z)
    half, mid, tall = half - shrink, (low + high) / 2, (high - low) / 2 - shrink
    good = (half > 1) & (tall > 1) & (Z > -94 + shrink) & (Z < 84 - shrink)
    with np.errstate(all='ignore'):
        r = (np.abs(X - CX) / half) ** power + (np.abs(Y - mid) / tall) ** power
    return good & (r < 1)


def build():
    hull = inside()
    put(hull, 'hull')
    put(hull & (Y < 24), 'dark')
    # Салон выше пола. Задняя переборка у z = 56, хвостовой отсек сплошной.
    cabin = inside(4) & (Y > 32) & (Z < 56)
    lining = inside(2) & (Y > 30) & (Z < 58)
    put(lining & ~cabin, 'inner')
    put(cabin, 'air')
    box(-16, 32, -48, 32, 64, 56, 'air')

    # Остекление: лобовое стекло со стойками, боковые окна кабины, нижние окна носа, окна салона.
    shell = hull & ~inside(2)
    outer = hull & ~inside(4)
    side = np.abs(X - CX)
    front = (Z < -50) & (Y > 46) & (Y < 72)
    post = (side < 2) | ((Z > -60) & (Z < -56) & (side > 14))
    chin = (Z < -64) & (Z > -86) & (Y > 28) & (Y < 40) & (side > 6)
    cockpit = (Z > -46) & (Z < -34) & (Y > 44) & (Y < 66) & (side > 20)
    windows = (X < 0) & (Y > 44) & (Y < 62) & ((Z > -28) & (Z < -8) | (Z > -4) & (Z < 12))
    for area in (front & ~post, chin, cockpit, windows):
        put(outer & area, 'air')
        put(shell & area, 'glass')
    # Правое лобовое стекло выбито, на левом краю остались осколки.
    put(shell & front & ~post & (X > CX) & (FINE > .36), 'air')
    put(shell & cockpit & (X > CX) & (FINE > .5), 'air')

    # Кабина: пульт, приборы, два кресла.
    box(-12, 32, -72, 28, 44, -66, 'dark')
    box(-10, 44, -70, 26, 48, -66, 'dark')
    box(4, 32, -66, 12, 38, -50, 'dark')
    for x in (-12, 14):
        box(x, 32, -58, x + 14, 38, -46, 'seat')
        box(x, 38, -50, x + 14, 56, -46, 'seat')
        box(x + 4, 56, -50, x + 10, 60, -46, 'seat')
    # Скамья вдоль левого борта и сетка с грузом у переборки.
    box(-16, 36, -32, -6, 40, 2, 'seat')
    box(-16, 40, -32, -14, 54, 2, 'seat')
    for z in (-32, -16, 0):
        box(-8, 32, z, -6, 36, z + 2, 'metal')
    box(20, 32, 50, 30, 44, 56, 'panel')

    # Грузовая дверь справа: весь проём свободен, сверху направляющая.
    box(32, 16, 0, 48, 64, 32, 'air')
    box(30, 64, -6, 38, 66, 44, 'metal')
    for z in (-2, 32):
        put(hull & (X > 30) & (Y > 32) & (Y < 64) & (Z > z) & (Z < z + 2), 'metal')
    # Рваный пролом в левом борту.
    hole = ((Z - 24) / 10) ** 2 + ((Y - 46) / 11) ** 2
    put((X < -14) & (hole < .75 + FINE * .6) & (Z > 12) & (Z < 38) & (Y > 33), 'air')

    # Двигатель на крыше: кожух, воздухозаборник, выхлоп и открытая створка.
    half = 17 - np.clip((Z - 36) / 30, 0, 1) * 5 - np.clip((-10 - Z) / 16, 0, 1) * 5
    top = 94 - np.clip((Z - 30) / 32, 0, 1) * 8 - np.clip((-6 - Z) / 20, 0, 1) * 8
    cowl = (Z > -26) & (Z < 62) & (Y > 70) & (Y < top) & (np.abs(X - CX) < half - np.clip(Y - top + 5, 0, 5))
    put(cowl & (grid == AIR), 'hull')
    box(CX - 8, 78, -28, CX + 8, 86, -22, 'dark')
    box(CX + 10, 76, 2, CX + 18, 88, 26, 'metal')
    for z in range(4, 26, 4):
        box(CX + 14, 78, z, CX + 18, 86, z + 2, 'soot')
    pipe = (X - CX) ** 2 + (Y - 84) ** 2
    put((pipe < 40) & (Z > 58) & (Z < 76), 'metal')
    put((pipe < 18) & (Z > 64) & (Z < 76), 'soot')

    # Вал, втулка и лопасти. Чем дальше от втулки, тем сильнее лопасть провисла.
    mast = (X - CX) ** 2 + (Z + 8) ** 2
    put((mast < 12) & (Y > 84) & (Y < 104), 'metal')
    put((mast < 34) & (Y > 98) & (Y < 102), 'dark')
    box(CX - 8, 102, -12, CX + 8, 106, -4, 'metal')
    box(CX - 4, 102, -20, CX + 4, 106, 4, 'metal')
    for axis, sign, length, sag in (('x', -1, 112, 7), ('x', 1, 78, 5), ('z', -1, 106, 9), ('z', 1, 52, 3)):
        along = sign * ((X - CX) if axis == 'x' else (Z + 8))
        across = (Z + 8) if axis == 'x' else (X - CX)
        drop = 2 * np.round(sag * np.clip(along / 110, 0, 1) ** 1.6 / 2 * (2 if sign < 0 else 1))
        blade = (along > 8) & (along < length) & (np.abs(across) < 5) & (Y > 103 - drop) & (Y < 105 - drop + .01)
        # Обломанный конец неровный.
        if length < 100:
            blade &= along < length - 8 * FINE - np.abs(across)
        put(blade, 'blade')
        if length > 100:
            put(blade & (along > length - 10), 'tip')

    # Хвостовая балка сужается к килю, на правом боку рваная дыра с рёбрами.
    t = np.clip((Z - 76) / 92, 0, 1)
    r = 11 - 5.5 * t
    cy = 57 + 5 * t
    boom = (Z > 74) & (Z < 172) & (((X - CX) / r) ** 2 + ((Y - cy) / (r + 1)) ** 2 < 1)
    put(boom, 'hull')
    put(boom & (Z > 134) & (Z < 140), 'stripe')
    put(boom & (Z > 112) & (Z < 128) & (X < CX - r * .5), 'mark')
    gap = boom & (X > CX) & (((Z - 98) / 9) ** 2 + ((Y - 58) / 9) ** 2 < .6 + FINE)
    put(gap, 'air')
    put(gap & (np.floor(Z / 2) % 4 == 0) & (X < CX + r * .6), 'metal')
    put(gap & (X < CX + 2), 'soot')
    box(CX - 30, 58, 120, CX + 30, 60, 134, 'hull')
    box(CX + 22, 58, 120, CX + 30, 60, 128, 'air')
    # Киль стреловидный, хвостовой винт слева.
    lean = (Y - 56) * .42
    fin = (np.abs(X - CX) < 2) & (Y > 54) & (Y < 104) & (Z > 146 + lean) & (Z < 168 + lean * .55)
    put(fin, 'hull')
    put(fin & (Y > 92), 'stripe')
    put((np.abs(X - CX) < 2) & (Y > 38) & (Y < 54) & (Z > 156) & (Z < 168), 'dark')
    hub = (Y - 92) ** 2 + (Z - 168) ** 2
    put((X > CX - 10) & (X < CX) & (hub < 9), 'metal')
    put((X > CX - 8) & (X < CX - 6) & (np.abs(Z - 168 - (Y - 92) * .5) < 3) & (Y > 64) & (Y < 104), 'blade')
    put((X > CX - 8) & (X < CX - 6) & (np.abs(Z - 168 - (Y - 92) * .5) < 3) & (Y > 64) & (Y < 70), 'tip')

    # Полозья. Правый сломан там, где упёрлась сорванная дверь.
    for x, cuts in ((-24, ()), (36, ((0, 32),))):
        up = np.where(Z < -62, (-62 - Z) * .45, 0)
        tube = (X > x) & (X < x + 4) & (Y > up) & (Y < up + 4) & (Z > -78) & (Z < 62)
        for a, b in cuts:
            tube &= ~((Z > a) & (Z < b))
        put(tube, 'dark')
    for z in (-42, 38):
        rise = np.clip((np.abs(X - CX) - 14) / 16, 0, 1)
        leg = (Z > z) & (Z < z + 4) & (np.abs(X - CX) < 32) & (Y < 20 - rise * 14) & (Y > 14 - rise * 14)
        put(leg & (grid == AIR), 'dark')

    # Копоть вокруг двигателя и пролома, ржавчина по низу, заплаты другого тона.
    fire = np.exp(-(((Z - 34) / 30) ** 2 + ((Y - 84) / 22) ** 2 + ((X - 20) / 26) ** 2))
    fire += .9 * np.exp(-(((Z - 24) / 15) ** 2 + ((Y - 52) / 16) ** 2 + ((X + 22) / 10) ** 2))
    fire += .8 * np.exp(-(((Z - 98) / 15) ** 2 + ((Y - 60) / 12) ** 2 + ((X - 14) / 12) ** 2))
    heat = fire + (BROAD - .5) * .5
    paint = (grid == M['hull']) | (grid == M['panel']) | (grid == M['inner'])
    put(paint & (heat > .36), 'scorch')
    put(paint & (heat > .62), 'soot')
    put((grid == M['hull']) & (BROAD > .73) & (Y < 46), 'rust')
    put((grid == M['hull']) & (Z > -30) & (Z < -6) & (Y > 32) & (Y < 42), 'panel')
    put((grid == M['hull']) & (Z > 40) & (Z < 56) & (Y > 40) & (Y < 60), 'panel')


def debris():
    """Четыре отдельных обломка на грунт. Каждый рисуется в своей клетке 8x8x8."""
    out = []
    a, b, c = np.indices((PER, PER, PER))
    # Сорванная дверь: лежит плашмя, стекло разбито.
    door = np.zeros((PER,) * 3, np.uint8)
    door[:, 0, :] = M['hull']
    door[:, 1, [0, 7]] = M['metal']
    door[2:6, 0, 2:5] = M['glass']
    door[4, 0, 3] = AIR
    door[6:, 0, 6:] = M['scorch']
    out.append(door)
    # Обломок лопасти и такой же с цветным концом.
    for tip in (False, True):
        part = np.zeros((PER,) * 3, np.uint8)
        part[:, 0, 2:6] = M['blade']
        if tip:
            part[5:, 0, 2:6] = M['tip']
            part[7, 0, 2] = AIR
        else:
            part[0, 0, 4:6] = AIR
        out.append(part)
    # Смятый кусок обшивки.
    skin = np.zeros((PER,) * 3, np.uint8)
    bend = np.maximum(0, a - 3)
    skin[(b == bend) & (c > 0) & (a < 7)] = M['hull']
    skin[(b == bend) & (c > 4) & (a < 7)] = M['rust']
    skin[(b == 0) & (a == 0)] = M['metal']
    out.append(skin)
    return out


def boxes_of(cell):
    """Жадно собирает воксели одного материала в коробки."""
    left = cell.copy()
    out = []
    n = cell.shape[0]
    for y in range(n):
        for z in range(n):
            for x in range(n):
                m = left[x, y, z]
                if not m:
                    continue
                x1 = x + 1
                while x1 < n and left[x1, y, z] == m:
                    x1 += 1
                z1 = z + 1
                while z1 < n and (left[x:x1, y, z1] == m).all():
                    z1 += 1
                y1 = y + 1
                while y1 < n and (left[x:x1, y1, z:z1] == m).all():
                    y1 += 1
                left[x:x1, y:y1, z:z1] = 0
                out.append((x, y, z, x1, y1, z1, int(m)))
    return out


SIDES = {'west': (0, -1), 'east': (0, 1), 'down': (1, -1), 'up': (1, 1), 'north': (2, -1), 'south': (2, 1)}


def model(cell, around):
    """around — та же клетка с каймой в один воксель от соседей."""
    elements, used = [], set()
    for x0, y0, z0, x1, y1, z1, m in boxes_of(cell):
        lo, hi = [x0, y0, z0], [x1, y1, z1]
        faces = {}
        for side, (axis, sign) in SIDES.items():
            part = [slice(l + 1, h + 1) for l, h in zip(lo, hi)]
            edge = hi[axis] if sign > 0 else lo[axis] - 1
            part[axis] = slice(edge + 1, edge + 2)
            near = around[tuple(part)]
            border = edge in (-1, PER)
            # Грань нужна у воздуха и стекла. На стыке блоков непрозрачную грань оставляем:
            # иначе после поломки соседа корпус просвечивал бы насквозь.
            hidden = (near == GLASS) | (near == AIR) if m != GLASS else near == AIR
            if not hidden.any() and not (border and m != GLASS):
                continue
            a = [v * STEP for v in lo]
            b = [v * STEP for v in hi]
            uv = {'west': (a[2], 16 - b[1], b[2], 16 - a[1]), 'east': (16 - b[2], 16 - b[1], 16 - a[2], 16 - a[1]),
                  'north': (16 - b[0], 16 - b[1], 16 - a[0], 16 - a[1]), 'south': (a[0], 16 - b[1], b[0], 16 - a[1]),
                  'up': (a[0], a[2], b[0], b[2]), 'down': (a[0], 16 - b[2], b[0], 16 - a[2])}[side]
            faces[side] = {'uv': list(uv), 'texture': '#' + NAMES[m]}
        if faces:
            used.add(m)
            elements.append({'from': [v * STEP for v in lo], 'to': [v * STEP for v in hi], 'faces': faces})
    names = [NAMES[m] for m in sorted(used)]
    data = {'parent': 'minecraft:block/block'}
    if GLASS in used:
        data['render_type'] = 'minecraft:translucent'
    solid = [n for n in names if n != 'glass'] or ['hull']
    data['textures'] = {n: 'warstuff:block/helicopter_' + n for n in names}
    data['textures']['particle'] = 'warstuff:block/helicopter_' + solid[0]
    data['elements'] = elements
    return data


def collision(cell):
    """Форма в четвертях блока, по шесть цифр на коробку."""
    half = PER // 4
    coarse = cell.reshape(4, half, 4, half, 4, half).astype(bool)
    filled = coarse.any(axis=(1, 3, 5)).astype(np.uint8)
    return ''.join(''.join(map(str, b[:6])) for b in boxes_of(filled))


# ---------- текстуры 32x32 ----------

def noise32(seed, sizes=(4, 8, 16), amp=1.0):
    r = np.random.default_rng(seed)
    out = np.zeros((32, 32))
    for s in sizes:
        g = r.random((s, s))
        p = np.arange(32) * s / 32
        f = np.floor(p).astype(int)
        t = p - f
        t = t * t * (3 - 2 * t)
        n = (f + 1) % s
        rows = g[f] * (1 - t)[:, None] + g[n] * t[:, None]
        out += (rows[:, f] * (1 - t) + rows[:, n] * t) * (1 / s ** .5)
    out -= out.mean()
    return out / np.abs(out).max() * amp


def sheet(color, seed, amp=7, grain=3):
    r = np.random.default_rng(seed + 99)
    base = np.array(color, float)[None, None] + noise32(seed)[..., None] * amp + r.normal(0, grain, (32, 32, 1))
    return base


def seams(img, dark=-15, light=9):
    """Шов обшивки по границе блока и строчка заклёпок рядом с ним."""
    img[0, :] += dark
    img[1, :] += light
    img[:, 0] += dark * .7
    for p in range(3, 32, 6):
        img[3, p] += light * 1.6
        img[4, p] += dark
        img[p, 2] += light
    return img


def finish(img, alpha=None):
    out = np.zeros((32, 32, 4), np.uint8)
    out[..., :3] = np.clip(np.round(img), 0, 255)
    out[..., 3] = 255 if alpha is None else alpha
    return Image.fromarray(out, 'RGBA')


def textures():
    olive, tex = (84, 92, 58), {}
    hull = seams(sheet(olive, 1))
    tex['hull'] = finish(hull)
    tex['panel'] = finish(seams(sheet((74, 84, 62), 2), -18, 12))
    tex['dark'] = finish(sheet((42, 45, 44), 3, 5, 2))
    tex['metal'] = finish(seams(sheet((112, 117, 117), 4, 10, 4), -20, 14))
    inner = sheet((104, 110, 92), 5, 5, 2)
    for p in range(0, 32, 8):
        inner[p, :] -= 14
        inner[:, p] -= 14
    tex['inner'] = finish(inner)
    n = noise32(6, (4, 8), 1)[..., None]
    soot = sheet((30, 28, 26), 7, 8, 3)
    tex['soot'] = finish(soot)
    blend = np.clip(.5 + n * .9, .15, .85)
    tex['scorch'] = finish(hull * (1 - blend) + soot * blend + np.array((6, 2, 0)))
    rust = sheet((122, 72, 42), 8, 20, 6)
    blend = np.clip(.5 + noise32(9, (4, 8), 1)[..., None] * 1.3, 0, 1)
    tex['rust'] = finish(hull * (1 - blend) + rust * blend)
    blade = sheet((52, 54, 55), 10, 4, 2)
    blade[::8] += 8
    tex['blade'] = finish(blade)
    tex['tip'] = finish(sheet((190, 152, 58), 11, 12, 5))
    seat = sheet((98, 80, 54), 12, 8, 4)
    seat[::4] -= 9
    seat[:, ::4] -= 6
    tex['seat'] = finish(seat)
    # Бортовой номер: пиксельные цифры с потёртостями.
    digits = {'3': ('###', '..#', '.##', '..#', '###'), '1': ('.#.', '##.', '.#.', '.#.', '###'),
              '7': ('###', '..#', '.#.', '.#.', '.#.')}
    mark, r = hull.copy(), np.random.default_rng(13)
    for k, d in enumerate('317'):
        for row, line in enumerate(digits[d]):
            for col, ch in enumerate(line):
                if ch == '#':
                    y, x = 9 + row * 3, 2 + k * 10 + col * 3
                    keep = r.random((3, 3, 1)) > .14
                    mark[y:y + 3, x:x + 3] = np.where(keep, (206, 202, 180), mark[y:y + 3, x:x + 3])
    tex['mark'] = finish(mark)
    stripe = np.where(((np.arange(32)[:, None] + np.arange(32)[None]) // 8 % 2)[..., None] == 0,
                      (176, 58, 44), (204, 198, 180)).astype(float)
    tex['stripe'] = finish(stripe + sheet((0, 0, 0), 14, 9, 5))
    glass = np.zeros((32, 32, 3)) + (128, 156, 158)
    alpha = np.full((32, 32), 92)
    for k in range(32):
        for w in (0, 1, 2):
            alpha[k, (k + 6 + w) % 32] = 130
            glass[k, (k + 6 + w) % 32] = (196, 214, 212)
    # Трещины лучами из одной точки.
    for angle in (0.3, 1.2, 2.1, 3.3, 4.4, 5.3):
        for d in range(2, 15):
            y, x = int(12 + np.sin(angle + d * .03) * d), int(19 + np.cos(angle + d * .03) * d)
            if 0 <= x < 32 and 0 <= y < 32:
                glass[y, x], alpha[y, x] = (226, 234, 232), 190
    tex['glass'] = finish(glass, alpha)
    return tex


# ---------- запись ----------

def rusty_plating():
    img = sheet((104, 92, 80), 20, 10, 4)
    rust = sheet((136, 78, 42), 21, 26, 7)
    blend = np.clip(.55 + noise32(22, (4, 8), 1)[..., None] * 1.5, 0, 1)
    img = img * (1 - blend) + rust * blend
    for y in (0, 16):
        img[y] += 16
        img[y + 15] -= 26
        for x in (4, 14, 24):
            img[y + 6, x:x + 2] += 26
            img[y + 7, x:x + 2] -= 26
            img[y + 8:y + 13, x] += np.array((14, -4, -12))
    return finish(img)


def outputs():
    build()
    cells, shapes, models = [], [], []
    padded = np.pad(grid, 1)
    for cx in range(HI[0] - LO[0]):
        for cy in range(HI[1] - LO[1]):
            for cz in range(HI[2] - LO[2]):
                s = [c * PER for c in (cx, cy, cz)]
                cell = grid[s[0]:s[0] + PER, s[1]:s[1] + PER, s[2]:s[2] + PER]
                # Пара случайных крошек не стоит отдельного блока.
                if (cell > 0).sum() < 4:
                    continue
                around = padded[s[0]:s[0] + PER + 2, s[1]:s[1] + PER + 2, s[2]:s[2] + PER + 2]
                cells.append([int(v) for v in np.array((cx, cy, cz)) + LO])
                shapes.append(collision(cell))
                models.append(model(cell, around))
    body_cells = len(cells)
    engine = cells.index([0, 5, 1])
    for part in debris():
        cells.append([0, 0, 0])
        shapes.append(collision(part))
        models.append(model(part, np.pad(part, 1)))
    for cell in ([2, 2, 0], [2, 3, 0], [2, 2, 1], [2, 3, 1], [2, 1, 0], [2, 1, 1], [2, 0, 0], [2, 0, 1],
                 [-1, 2, 2], [-1, 3, 2], [0, 2, 1], [0, 2, 0], [0, 3, 1], [0, 0, 0], [1, 2, 0], [1, 2, 1]):
        assert cell not in cells[:body_cells], f'проход занят: {cell}'
    for cell in ([0, 6, -1], [-7, 5, -1], [0, 3, 8], [0, 1, 1], [-1, 1, 2]):
        assert cell in cells[:body_cells], f'нет опорной клетки {cell}'
    assert all(0 <= v <= 16 for m in models for e in m['elements'] for v in e['from'] + e['to'])

    files = {}
    dump = lambda data: (json.dumps(data, separators=(',', ':')) + '\n').encode()
    for i, data in enumerate(models):
        files[ASSETS / f'models/block/helicopter/part_{i}.json'] = dump(data)
    turns = (('north', 0), ('east', 90), ('south', 180), ('west', 270))
    state = lambda i, y: {'model': f'warstuff:block/helicopter/part_{i}', **({'y': y} if y else {})}
    files[ASSETS / 'blockstates/helicopter_part.json'] = dump({'variants': {
        f'cell={i},facing={side}': state(i, y) for i in range(len(models)) for side, y in turns}})
    files[ASSETS / 'blockstates/helicopter_engine.json'] = dump({'variants': {
        f'facing={side}': state(engine, y) for side, y in turns}})
    files[ASSETS / 'blockstates/rusty_plating.json'] = dump({'variants': {'': {'model': 'warstuff:block/rusty_plating'}}})
    files[ASSETS / 'models/block/rusty_plating.json'] = dump(
        {'parent': 'minecraft:block/cube_all', 'textures': {'all': 'warstuff:block/rusty_plating'}})
    row = lambda items: ''.join(f'            {item},\n' for item in items)
    files[JAVA] = f'''package warstuff.block;

/** Создан tools/helicopter_model.py, вручную не править. */
public final class HelicopterShape {{
    private HelicopterShape() {{
    }}

    /** Клеток самого вертолёта. Дальше идут обломки, у них своего места нет. */
    public static final int BODY = {body_cells};
    public static final int ENGINE = {engine};
    public static final int DOOR = {body_cells};
    public static final int BLADE = {body_cells + 1};
    public static final int BLADE_TIP = {body_cells + 2};
    public static final int SKIN = {body_cells + 3};

    /** Место клетки относительно середины вертолёта, нос на север. */
    public static final int[][] CELLS = {{
{row('{%d, %d, %d}' % tuple(c) for c in cells)}    }};

    /** Форма для столкновений: x0 y0 z0 x1 y1 z1 в четвертях блока. */
    static final String[] BOXES = {{
{row('"' + s + '"' for s in shapes)}    }};
}}
'''.encode()
    images = {'helicopter_' + n: img for n, img in textures().items()}
    images['rusty_plating'] = rusty_plating()
    count = sum(len(m['elements']) for m in models)
    return files, images, f'{body_cells} клеток, {len(models)} моделей, {count} коробок, двигатель {engine}'


HELICOPTER_TEXTURES = tuple('helicopter_' + n for n in NAMES[1:]) + ('rusty_plating',)


def preview(path):
    """Простая изометрия: для каждого пикселя берём ближайший воксель."""
    images = {m: np.asarray(img.convert('RGB'), float).mean(axis=(0, 1)) for n, img in textures().items()
              for m in [M[n]]}
    pictures = []
    for flip in (False, True):
        g = grid[::-1, :, ::-1] if flip else grid
        x, y, z = np.nonzero(g)
        m = g[x, y, z]
        # Смотрим со стороны +X, -Z, сверху.
        depth = x - z + y
        u = (x + z) * 3
        v = (-y * 7 + (x - z) * 1.5).astype(int)
        u, v = u - u.min() + 10, v - v.min() + 10
        pad = np.pad(g, 1)
        top = pad[x + 1, y + 2, z + 1] == 0
        right = pad[x + 2, y + 1, z + 1] == 0
        canvas = np.zeros((v.max() + 20, u.max() + 20, 3), np.uint8) + np.array((150, 170, 190), np.uint8)
        for i in np.argsort(depth, kind='stable'):
            c = images[int(m[i])]
            canvas[v[i]:v[i] + 4, u[i]:u[i] + 6] = np.clip(c * (1.25 if top[i] else .8), 0, 255)
            canvas[v[i] + 3:v[i] + 10, u[i]:u[i] + 3] = np.clip(c * .7, 0, 255)
            canvas[v[i] + 3:v[i] + 10, u[i] + 3:u[i] + 6] = np.clip(c * (1.0 if right[i] else .8), 0, 255)
        pictures.append(Image.fromarray(canvas))
    w = max(p.width for p in pictures)
    sheet_ = Image.new('RGB', (w, sum(p.height for p in pictures)))
    y = 0
    for p in pictures:
        sheet_.paste(p, (0, y))
        y += p.height
    sheet_.save(path)


def main():
    files, images, info = outputs()
    if '--preview' in sys.argv:
        preview(sys.argv[sys.argv.index('--preview') + 1])
        print(info)
        return
    if '--test' in sys.argv:
        for path, data in files.items():
            assert path.read_bytes().replace(b'\r\n', b'\n') == data, f'устарел {path}'
        for name, img in images.items():
            with Image.open(ASSETS / f'textures/block/{name}.png') as old:
                assert old.convert('RGBA').tobytes() == img.tobytes(), f'устарела текстура {name}'
        print('helicopter_model --test OK:', info)
        return
    folder = ASSETS / 'models/block/helicopter'
    folder.mkdir(parents=True, exist_ok=True)
    for old in folder.glob('part_*.json'):
        old.unlink()
    for path, data in files.items():
        path.write_bytes(data)
    for name, img in images.items():
        img.save(ASSETS / f'textures/block/{name}.png', optimize=True)
    print(info)


if __name__ == '__main__':
    main()
