"""Generate WarStuff block textures using the equipment palette.

Everything is drawn on a 16x16 grid, then smoothed to 32x32 with a light grain so that
it matches the trucks, the complex and the helicopter.
"""
import argparse
import json
from pathlib import Path
import re
import zlib

import numpy as np
from PIL import Image, ImageColor, ImageDraw

from patterns import PALETTE
from helicopter_model import HELICOPTER_TEXTURES
from cases import STYLES
from truck_models import TRUCK_TEXTURES
from complex_models import COMPLEX_TEXTURES
from hazard_models import HAZARD_TEXTURES
from field_base_models import FIELD_BASE_TEXTURES
from coop_models import COOP_TEXTURES

ASSETS = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/warstuff'
TEXTURES = ASSETS / 'textures/block'
# These cover whole walls: three versions with matching edges hide the repetition.
VARIED = ('fcamo', 'dcamo', 'scamo', 'fcamonet', 'dcamonet', 'scamonet',
          'wreinforcediron', 'wreinforcedstone', 'wcarbonwallinggreen')
VARIANTS = 3
PRESERVED_TEXTURES = {
    'wparachute_canopy', 'wparachute_rope',
    'wmine_side', 'wmine_top', 'wmine_top_armed',
    'wsupplycrate_side', 'wsupplycrate_top', 'wsupplycrate_bottom',
    'convoy_cache', 'convoy_cache_top', 'convoy_cache_opened', 'convoy_cache_opened_top',
    *(name + '_case' for name in STYLES),
    *TRUCK_TEXTURES,
    *COMPLEX_TEXTURES,
    *HAZARD_TEXTURES,
    *FIELD_BASE_TEXTURES,
    *COOP_TEXTURES,
    *('card_reader_' + color for color in ('green', 'yellow', 'red', 'open')),
    *(color + '_backpack' for color in ('forest', 'desert', 'snow')),
    *HELICOPTER_TEXTURES,
}
CLOTH = {'f': 'efghi', 'd': 'ABCDE', 's': '34567'}
STEEL = '#01234'
DYES = dict(zip(
    'white orange magneta lightblue yellow lime pink gray lightgray cyan purple blue brown green red'.split(),
    'd6dce2 b66638 a5589c 6096b5 c5a54d 829b4b c87991 525762 949da8 42838c 75528f 475985 7b5b47 657548 9e4848'.split(),
))


def rgb(color):
    return ImageColor.getrgb('#' + PALETTE.get(color, color))


def mix(a, b, amount):
    return tuple(round(x + (y - x) * amount) for x, y in zip(rgb(a), rgb(b)))


class Tile:
    def __init__(self, color):
        self.image = Image.new('RGB', (16, 16), rgb(color))
        self.draw = ImageDraw.Draw(self.image)

    def rect(self, box, color):
        self.draw.rectangle(box, fill=rgb(color) if isinstance(color, str) else color)

    def poly(self, points, color):
        self.draw.polygon(points, fill=rgb(color))

    def dot(self, x, y, color):
        self.rect((x, y, x, y), color)


def noise(seed, cells):
    """Smooth value noise on a 16x16 tile that wraps around both edges."""
    grid = np.random.default_rng(seed).random((cells, cells))
    at = (np.arange(16) + .5) * cells / 16
    low = at.astype(int)
    part = at - low
    part = part * part * (3 - 2*part)
    low, high = low % cells, (low + 1) % cells
    rows = grid[low] * (1 - part[:, None]) + grid[high] * part[:, None]
    return rows[:, low] * (1 - part) + rows[:, high] * part


def camo(ramp, variant=0):
    """Soft blotches. Variants differ inside and share the outer pixels, so they join in any order."""
    edge = np.minimum(np.arange(16), np.arange(15, -1, -1))
    inside = np.clip((np.minimum.outer(edge, edge) - 1) / 3, 0, 1)

    def field(seed):
        base = noise(seed, 4)*.75 + noise(seed + 50, 8)*.25
        if variant:
            other = noise(seed + 100*variant, 4)*.75 + noise(seed + 100*variant + 50, 8)*.25
            base = base*(1 - inside) + other*inside
        return base

    tile = Tile(ramp[2])
    dark, light = field(3), field(11)
    for y in range(16):
        for x in range(16):
            if dark[y, x] > .60:
                tile.dot(x, y, mix(ramp[2], ramp[1], .62))
            elif light[y, x] > .60:
                tile.dot(x, y, mix(ramp[2], ramp[3], .48))
            elif dark[y, x] < .30:
                tile.dot(x, y, mix(ramp[2], ramp[1], .28))
    return tile


def finish(image, name):
    """Smooth 16x16 pixels to 32x32 and add a light grain."""
    p = np.asarray(image.convert('RGB')).astype(int)
    pad = np.pad(p, ((1, 1), (1, 1), (0, 0)), 'edge')
    up, down, left, right = pad[:-2, 1:-1], pad[2:, 1:-1], pad[1:-1, :-2], pad[1:-1, 2:]
    same = lambda a, b: (a == b).all(-1)
    corner = ~same(up, down) & ~same(left, right)
    out = np.repeat(np.repeat(p, 2, 0), 2, 1)
    for dy, dx, v, h in ((0, 0, up, left), (0, 1, up, right), (1, 0, down, left), (1, 1, down, right)):
        out[dy::2, dx::2] = np.where((corner & same(v, h))[..., None], h, p)
    random = np.random.default_rng(zlib.crc32(name.encode()))
    grain = random.choice((-5, -2, 0, 0, 2, 4), (32, 32)) + np.repeat(random.integers(-2, 3, (32, 16)), 2, 1)
    return Image.fromarray(np.clip(out + grain[..., None], 0, 255).astype(np.uint8))


def fabric(ramp, roof=False):
    tile = camo(ramp)
    if roof:
        tile.rect((0, 0, 15, 1), ramp[1])
        tile.rect((0, 2, 15, 2), ramp[3])
        for x in (2, 6, 10, 14):
            tile.dot(x, 1, ramp[4])
    else:
        tile.rect((0, 0, 0, 15), ramp[1])
        tile.rect((1, 0, 1, 15), ramp[3])
        for y in (2, 6, 10, 14):
            tile.dot(0, y, ramp[4])
    return tile


def bags(ramp):
    # Top half: the side of one bag. Bottom half: its broad cloth surface.
    tile = Tile(ramp[1])
    tile.rect((1, 1, 14, 6), ramp[2])
    tile.rect((2, 1, 13, 1), ramp[3])
    tile.rect((2, 6, 13, 6), ramp[0])
    tile.rect((3, 3, 5, 4), ramp[3])
    tile.rect((8, 4, 10, 5), ramp[1])
    tile.rect((14, 2, 14, 5), ramp[0])
    for y in (2, 4):
        tile.dot(13, y, ramp[3])
    tile.rect((1, 8, 14, 15), ramp[2])
    tile.rect((2, 8, 13, 8), ramp[3])
    tile.rect((1, 9, 1, 14), ramp[3])
    tile.rect((3, 10, 6, 11), ramp[3])
    tile.rect((9, 12, 12, 13), ramp[1])
    tile.rect((14, 9, 14, 14), ramp[0])
    for x in (3, 6, 9, 12):
        tile.dot(x, 15, ramp[3])
    return tile


def rivets(tile, positions, light='4', dark='0'):
    for x, y in positions:
        tile.dot(x, y, light)
        tile.dot(x, y+1, dark)


def stripes(tile, start=0, stop=16, reverse=False):
    direction = -1 if reverse else 1
    for y in range(start, stop):
        for x in range(16):
            phase = (x + direction*(y-start)) % 8
            tile.dot(x, y, ('b', 'c', 'c', 'd', '#', '0', '0', '1')[phase])


def barricade(ramp, face):
    tile = Tile('1')
    for x in range(1, 15, 4):
        tile.rect((x, 1, x+2, 14), ramp[1])
        tile.rect((x, 1, x, 13), ramp[2])
        tile.rect((x+2, 3, x+2, 14), ramp[0])
    tile.rect((0, 0, 15, 0), '3' if face != 'bot' else '1')
    tile.rect((0, 14, 15, 15), '0')
    rivets(tile, ((2, 12), (13, 12)))
    if face == 'side':
        stripes(tile, 0, 3)
        tile.rect((0, 3, 15, 3), '#')
    return tile


def panel(dye=None, variant=0):
    tile = Tile('0')
    base = mix('2', dye, .52) if dye else '2'
    edge = mix('3', dye, .52) if dye else '3'
    shade = mix('0', dye, .37) if dye else '0'
    for x in (1, 6, 11):
        tile.rect((x, 1, x+3, 14), shade)
        tile.rect((x, 1, x+2, 13), base)
        tile.rect((x, 1, x, 12), edge)
    rivets(tile, ((2, 2), (12, 2), (2, 12), (12, 12)), '3')
    # Chipped paint and streaks.
    if variant == 1:
        tile.rect((7, 8, 8, 9), shade)
        tile.rect((12, 5, 12, 8), edge)
    elif variant == 2:
        tile.rect((2, 6, 2, 9), shade)
        tile.rect((7, 4, 8, 4), edge)
        tile.dot(13, 9, '3')
    return tile


def carbon():
    tile = Tile('0')
    for y in range(0, 16, 4):
        for x in range(0, 16, 4):
            if (x+y) % 8:
                tile.rect((x, y, x+3, y+1), '1')
                tile.rect((x, y, x+2, y), '2')
            else:
                tile.rect((x+1, y, x+2, y+3), '1')
                tile.rect((x+1, y, x+1, y+2), '2')
    return tile


def stone(variant=0):
    tile = camo('12345', variant)
    tile.rect((0, 0, 15, 0), '4')
    tile.rect((0, 15, 15, 15), '1')
    tile.rect((0, 0, 0, 15), '2')
    return tile


def iron(variant=0):
    tile = Tile('2')
    for y in (0, 8):
        tile.rect((0, y, 15, y+1), '3')
        tile.rect((0, y+7, 15, y+7), '0')
        rivets(tile, ((2, y+3), (7, y+3), (12, y+3)))
    # Scratches and rust runs, kept away from the edges.
    if variant == 1:
        tile.rect((4, 5, 9, 5), '3')
        tile.rect((12, 12, 12, 14), mix('2', 'a', .45))
    elif variant == 2:
        tile.rect((7, 4, 7, 6), mix('2', 'a', .45))
        tile.rect((3, 13, 6, 13), '1')
        tile.dot(10, 10, '1')
    return tile


def glass(ramp, warning=False):
    tile = Tile(ramp[2])
    tile.rect((2, 2, 13, 13), ramp[3])
    tile.rect((0, 0, 15, 0), ramp[4])
    tile.rect((0, 1, 0, 15), ramp[3])
    tile.rect((15, 1, 15, 15), ramp[0])
    tile.rect((1, 15, 15, 15), ramp[0])
    if warning:
        for x in (2, 6, 10, 14):
            tile.rect((x, 0, x+1, 1), 'c')
            tile.rect((x, 14, x+1, 15), 'b')
        for y in (3, 7, 11):
            tile.dot(0, y, 'c')
            tile.dot(15, y, 'b')
    else:
        rivets(tile, ((1, 1), (14, 1), (1, 13), (14, 13)), ramp[4], ramp[0])
    return tile


def lamp(on):
    tile = carbon()
    for x, y in ((3, 3), (10, 3), (3, 10), (10, 10)):
        tile.rect((x-1, y-1, x+3, y+3), '#')
        tile.rect((x, y, x+2, y+2), 'c' if on else '2')
        tile.rect((x, y, x+1, y+1), '8' if on else '4')
        tile.dot(x+2, y+2, 'b' if on else '1')
    return tile


def camp(ramp, kind):
    tile = camo(ramp)
    tile.rect((2, 3, 13, 13), '0')
    tile.rect((2, 3, 13, 3), '3')
    tile.rect((3, 4, 12, 12), '2')
    if kind == 'bunker':
        tile.poly([(4,9),(6,6),(11,6),(12,8),(12,10),(4,10)], '4')
        tile.rect((5, 9, 11, 10), '1')
        tile.rect((6, 8, 10, 8), '#')
        tile.rect((4, 11, 12, 11), '3')
    else:
        tile.poly([(4,11),(8,5),(12,11)], ramp[4])
        tile.poly([(8,5),(12,11),(9,11)], ramp[2])
        tile.poly([(6,11),(8,8),(9,11)], '0')
        if kind == 'bigtent':
            tile.rect((4, 12, 12, 12), 'c')
    return tile


def draw_tile(name, variant=0):
    if match := re.fullmatch(r'([fds])camo(net)?', name):
        return camo(CLOTH[match[1]], variant)
    if match := re.fullmatch(r'wtent(canvas|roof)_([fds])', name):
        return fabric(CLOTH[match[2]], roof=match[1] == 'roof')
    if match := re.fullmatch(r'([fds])sandbags', name):
        return bags(CLOTH[match[1]])
    if match := re.fullmatch(r'w([fds]?)barricade_(top|bot|side)', name):
        return barricade(CLOTH.get(match[1], STEEL), match[2])
    if match := re.fullmatch(r'wcarbonwalling(.*)', name):
        return panel(DYES[match[1]] if match[1] else None, variant)
    if match := re.fullmatch(r'w([fds])window', name):
        return glass(CLOTH[match[1]])
    if match := re.fullmatch(r'w([fds])(smalltent|bigtent|bunker)', name):
        return camp(CLOTH[match[1]], match[2])
    if name.startswith('wkeepclear'):
        tile = Tile('#')
        stripes(tile, reverse=name.endswith('2'))
        return tile
    if name in ('wcarbonglass', 'wreinforcedglass', 'whazardglass'):
        return glass('01234' if name == 'wcarbonglass' else '12345', name == 'whazardglass')
    if name in ('wcarbonlighton', 'wcarbonlightoff'):
        return lamp(name.endswith('on'))
    if name == 'wmine_indicator':
        tile = Tile('G')
        tile.rect((2, 2, 13, 13), 'H')
        tile.rect((4, 4, 11, 11), 'I')
        tile.rect((6, 6, 9, 9), 'J')
        return tile
    if name == 'wcarbonfiber':
        return carbon()
    return {'wreinforcediron': iron, 'wreinforcedstone': stone}[name](variant)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true', help='Verify the checked-in textures')
    args = parser.parse_args()

    def texture(name, image, alpha):
        image.putalpha(alpha)
        path = TEXTURES / (name + '.png')
        if args.check:
            if not path.exists() or Image.open(path).convert('RGBA').tobytes() != image.tobytes():
                parser.error(f'Texture differs from generator: {path.name}')
        else:
            image.save(path, optimize=True)

    def data(path, value):
        if args.check:
            if json.loads(path.read_text('utf8')) != value:
                parser.error(f'Data differs from generator: {path.name}')
        else:
            path.write_text(json.dumps(value, indent=2) + '\n', 'utf8', newline='\n')

    extra = {f'{name}_{i}' for name in VARIED for i in range(1, VARIANTS)}
    for path in sorted(TEXTURES.glob('*.png')):
        name = path.stem
        if name in PRESERVED_TEXTURES or name in extra:
            continue
        with Image.open(path) as source:
            alpha = source.convert('RGBA').getchannel('A').resize((32, 32), Image.Resampling.NEAREST)
        for i in range(VARIANTS if name in VARIED else 1):
            version = f'{name}_{i}' if i else name
            texture(version, finish(draw_tile(name, i).image, version), alpha)
    for name in VARIED:
        base = json.loads((ASSETS / f'models/block/{name}.json').read_text('utf8'))
        for i in range(1, VARIANTS):
            raw = json.dumps(base).replace(f'"warstuff:block/{name}"', f'"warstuff:block/{name}_{i}"')
            data(ASSETS / f'models/block/{name}_{i}.json', json.loads(raw))
        models = [name] + [f'{name}_{i}' for i in range(1, VARIANTS)]
        data(ASSETS / f'blockstates/{name}.json',
             {'variants': {'': [{'model': 'warstuff:block/' + model} for model in models]}})


if __name__ == '__main__':
    main()
