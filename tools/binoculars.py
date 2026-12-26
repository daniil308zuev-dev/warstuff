"""Build original binocular case, inventory icon and optical overlay."""
import json
import math
import struct
import zlib
from equipment import ASSETS, emit, png, transform

COLORS = dict(k='11191d', d='273338', s='455153', l='83918b',
              g='49553d', m='697953', h='a0aa70', r='363e31',
              a='dc8334', y='ffd46c', b='112633', t='155065',
              c='48adae', i='a9efe1', w='f2ffef')
ICON = [
    '................',
    '...kkk....kkk...',
    '..klsdk..klsdk..',
    '..kdddk..kdddk..',
    '..khhmksskhhmk..',
    '..kmgmkaykmgmk..',
    '.khmgdksdkhmgdk.',
    '.kgggrkkkkgggrk.',
    'klsllsdkkslllsdk',
    'kdkkkdkddkdkkkdk',
    'kkwictkkkkwictkk',
    'kkittbkkkkitttkk',
    'kkttbbkkkkttbbkk',
    '.kbbbk....kbbbk.',
    '..kkk......kkk..',
    '................',
]


def build():
    sprite = 'warstuff:item/wbinoculars'
    elements = []

    def box(x, y, z, w, h, depth, color):
        v, u = next((i, row.index(color)) for i, row in enumerate(ICON) if color in row)
        face = dict(texture='#art', uv=[u+.25, v+.25, u+.75, v+.75])
        faces = dict.fromkeys(('south', 'north', 'up', 'down', 'west', 'east'), face)
        def end(sign):
            return [round(8 + pos + size*sign/2, 3) for pos, size in zip((x,y,z), (w,h,depth))]
        elements.append({'from': end(-1), 'to': end(1), 'faces': faces})

    def barrel(x, z, size, length, color, bevel=.7):
        box(x, 0, z, size, size-2*bevel, length, color)
        for sign in (-1, 1):
            box(x, sign*(size-bevel)/2, z, size-2*bevel, bevel, length, color)

    def glass(x, z, sign, size):
        barrel(x, z, size, .08, 'b', .5)
        pixel = size / 6
        for i, row in enumerate(['.ttt.', 'twiit', 'tittt', 'ctttb', '.bbb.']):
            for j, c in enumerate(row):
                if c != '.':
                    box(x+(j-2)*pixel, (2-i)*pixel, z+sign*.055, pixel, pixel, .03, c)

    for side in (-1, 1):
        x = side * 3.53
        barrel(x, -.85, 6.1, 6.5, 'm', 1)
        barrel(x, -4.48, 6.5, 1.4, 'd', 1)
        barrel(x, -5.28, 6.25, .24, 's', 1)
        barrel(x, -5.52, 6.4, .26, 'k', 1)
        glass(x, -5.67, -1, 4.85)
        barrel(x, -3.33, 6.2, .44, 'g', 1)
        barrel(x, 1.87, 6.25, 1.12, 'g', 1)
        barrel(x, 2.54, 5.94, .35, 'r')
        for z in (-2.15, -1.25, -.35, .55):
            box(x+side*2.97, 0, z, .44, 3.8, .48, 'r')
        box(x+side*1.61, 3.09, -.87, .53, .13, 4.1, 'h')
        box(x, 3.09, -1.4, 1.5, .13, 1.35, 'g')
        box(x, 3.18, -1.48, .88, .09, .28, 'l')
        # Stepped oculars with amber index bands and recessed blue-green glass.
        eye = side * 3.12
        barrel(eye, 3.21, 4.88, 1.04, 'd')
        barrel(eye, 3.88, 4.65, .32, 'a')
        barrel(eye, 4.61, 4.82, 1.14, 'k')
        for z in (4.25, 4.83):
            barrel(eye, z, 4.96, .22, 's')
        barrel(eye, 5.42, 5.14, .58, 'd')
        barrel(eye, 5.74, 4.66, .12, 'k')
        glass(eye, 5.83, 1, 3.25)
    box(0, 0, .32, 3.6, 2.1, 5.8, 'd')
    barrel(0, -.9, 2, 6.6, 's', .35)
    for z in (-2.35, 1.72):
        box(0, 1.88, z, 3.6, .7, .96, 'g')
    barrel(0, 3.45, 1.56, .65, 'l', .28)
    for i in range(7):
        box(0, 2.24, -1.55+i*.43, 2.15, 2.32 if i%2 else 2.02, .43, 'd' if i%2 else 's')
    box(0, 3.45, -.26, .46, .12, .42, 'y')

    display = {}
    for side in ('lefthand', 'righthand'):
        display['firstperson_'+side] = transform([0,0,0], [0,0,0], .63)
        display['thirdperson_'+side] = transform([-20,-15,0], [-3.6,.67,.1], .59)
    display['fixed'] = transform([0,180,0], [0,0,0], .91)
    display['ground'] = transform([0,0,0], [0,1,0], .45)
    display['head'] = transform([0,0,0], [0,12,8], .61)
    base = dict(textures=dict(art=sprite, particle=sprite), display=display,
                elements=elements, render_type='minecraft:solid')
    gui = dict(parent='minecraft:item/generated', textures=dict(layer0=sprite))
    model = dict(loader='neoforge:separate_transforms', gui_light='front',
                 textures=dict(layer0=sprite, particle=sprite), base=base,
                 perspectives=dict(gui=gui), display=display)
    emit(ASSETS/'textures/item/wbinoculars.png', png(ICON, COLORS))
    content = json.dumps(model, separators=(',', ':')).replace('{"from"', '\n    {"from"')
    emit(ASSETS/'models/item/wbinoculars.json', (content+'\n').encode())


def mask():
    # Generate one quadrant of the two optical fields and mirror about the reticle.
    rows = []
    for y in range(500):
        line = []
        for x in range(800):
            r = math.hypot(x-305, y)
            color = (6,8,7,255)
            if r < 446:
                color = (5,26,23, int(11 + 172*(r/446)**10))
            elif r < 449:
                color = (72,87,77,255)
            elif 455 < r < 459:
                color = (24,30,29,255)
            # Etched measuring scale with clear gap around the centre.
            if (28 < x < 258 and y < 2) or (28 < y < 119 and x < 2):
                color = (9,16,15,221)
            if 35 < x < 250 and x%24 < 3 and y < (16 if x%120 < 3 else 8):
                color = (7,14,12,224)
            if 35 < y < 115 and y%24 < 3 and x < 7:
                color = (7,14,12,224)
            if (x < 15 and y < 3) or (y < 15 and x < 3):
                color = (29,23,16,251)
            if (x < 13 and y < 1) or (y < 13 and x < 1):
                color = (255,172,54,255)
            line.append(bytes(color))
        rows.append(b'\0'+b''.join(line[::-1]+line))

    def chunk(key, data):
        return struct.pack('>I', len(data)) + key + data + struct.pack('>I', zlib.crc32(key+data))

    header = struct.pack('>IIBBBBB', 1600, 1000, 8, 6, 0, 0, 0)
    data = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', header)
    data += chunk(b'IDAT', zlib.compress(b''.join(rows[::-1]+rows), 9)) + chunk(b'IEND', b'')
    emit(ASSETS/'textures/gui/binoculars.png', data)


if __name__ == '__main__':
    build()
    mask()
