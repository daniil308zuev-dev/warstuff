"""Generate WarStuff block textures using the equipment palette."""
import argparse
from pathlib import Path
import re

from PIL import Image, ImageColor, ImageDraw

from patterns import PALETTE
from cases import STYLES
from truck_models import TRUCK_TEXTURES
from complex_models import COMPLEX_TEXTURES
from hazard_models import HAZARD_TEXTURES
from field_base_models import FIELD_BASE_TEXTURES
from coop_models import COOP_TEXTURES

TEXTURES = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/warstuff/textures/block'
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


def camo(ramp):
    tile = Tile(ramp[2])
    for pts, tone in (
        ([(0,0),(5,0),(5,1),(8,1),(8,3),(5,3),(5,4),(2,4),(2,3),(0,3)], 1),
        ([(11,0),(15,0),(15,2),(13,2),(13,4),(10,4),(10,2),(11,2)], 3),
        ([(0,7),(3,7),(3,6),(6,6),(6,8),(8,8),(8,10),(4,10),(4,11),(1,11),(1,9),(0,9)], 3),
        ([(11,6),(15,6),(15,9),(13,9),(13,11),(10,11),(10,8),(11,8)], 1),
        ([(0,14),(3,14),(3,13),(6,13),(6,15),(0,15)], 1),
        ([(9,13),(11,13),(11,12),(14,12),(14,14),(15,14),(15,15),(9,15)], 3),
    ):
        tile.poly(pts, ramp[tone])
    tile.rect((4, 7, 6, 7), ramp[4])
    tile.rect((11, 9, 12, 9), ramp[0])
    tile.rect((1, 1, 3, 1), ramp[0])
    return tile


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


def panel(dye=None):
    tile = Tile('0')
    base = mix('2', dye, .52) if dye else '2'
    edge = mix('3', dye, .52) if dye else '3'
    shade = mix('0', dye, .37) if dye else '0'
    for x in (1, 6, 11):
        tile.rect((x, 1, x+3, 14), shade)
        tile.rect((x, 1, x+2, 13), base)
        tile.rect((x, 1, x, 12), edge)
    rivets(tile, ((2, 2), (12, 2), (2, 12), (12, 12)), '3')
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


def stone():
    tile = camo('12345')
    tile.rect((0, 0, 15, 0), '4')
    tile.rect((0, 15, 15, 15), '1')
    tile.rect((0, 0, 0, 15), '2')
    return tile


def iron():
    tile = Tile('2')
    for y in (0, 8):
        tile.rect((0, y, 15, y+1), '3')
        tile.rect((0, y+7, 15, y+7), '0')
        rivets(tile, ((2, y+3), (7, y+3), (12, y+3)))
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


def draw_tile(name):
    if match := re.fullmatch(r'([fds])camo(net)?', name):
        return camo(CLOTH[match[1]])
    if match := re.fullmatch(r'wtent(canvas|roof)_([fds])', name):
        return fabric(CLOTH[match[2]], roof=match[1] == 'roof')
    if match := re.fullmatch(r'([fds])sandbags', name):
        return bags(CLOTH[match[1]])
    if match := re.fullmatch(r'w([fds]?)barricade_(top|bot|side)', name):
        return barricade(CLOTH.get(match[1], STEEL), match[2])
    if match := re.fullmatch(r'wcarbonwalling(.*)', name):
        return panel(DYES[match[1]] if match[1] else None)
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
    return {'wcarbonfiber': carbon, 'wreinforcediron': iron, 'wreinforcedstone': stone}[name]()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true', help='Verify the checked-in textures')
    args = parser.parse_args()
    for path in sorted(TEXTURES.glob('*.png')):
        if path.stem in PRESERVED_TEXTURES:
            continue
        with Image.open(path) as source:
            current = source.convert('RGBA')
        result = draw_tile(path.stem).image.resize(current.size, Image.Resampling.NEAREST)
        result.putalpha(current.getchannel('A'))
        if args.check:
            if result.tobytes() != current.tobytes():
                parser.error(f'Texture differs from generator: {path.name}')
        else:
            result.save(path, optimize=True)


if __name__ == '__main__':
    main()
