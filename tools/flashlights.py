"""Build the standard and optional right-angle flashlight. Run with --test to check assets."""
import json
import sys

from equipment import ASSETS, png, emit

PACK = ASSETS.parents[1] / 'resourcepacks/angle_lamp/assets/warstuff'
LENS = (14, 11, 8)
PALETTE = {
    'a': '202529', 'b': '32393b', 'c': '495252', 'd': '626d6c',
    'e': '41492f', 'f': '5a683f', 'g': '758353', 'h': '94a36a',
    'i': 'ac5c22', 'j': 'f4ac43', 'k': '839092', 'l': 'b8c5bb',
    'm': '30372a', 'n': '141a1c', 'o': 'd6d39a', 'p': 'fff4cc',
}


def box(start, end, color, **overrides):
    faces = {}
    for side in ('up', 'down', 'north', 'south', 'west', 'east'):
        index = list(PALETTE).index(overrides.get(side, color))
        u, v = index % 4 * 4, index // 4 * 4
        faces[side] = {'uv': [u + 1, v + 1, u + 3, v + 3], 'texture': '#parts'}
    return {'from': start, 'to': end, 'faces': faces}


def band(x, end, r, color, **overrides):
    # A stepped cross section with two thinner strips above and below the barrel.
    y, z = LENS[1:]
    cut = min(.75, r / 2)
    yield box((x, y-r+cut, z-r), (end, y+r-cut, z+r), color, **overrides)
    for lo, hi in ((y-r, y-r+cut), (y+r-cut, y+r)):
        yield box((x, lo, z-r+cut), (end, hi, z+r-cut), color, **overrides)


def head():
    yield from band(10, 11, 2.15, 'c', west='a')
    yield from band(11, 12.4, 2.6, 'd', west='c', up='k')
    yield from band(12.4, 12.85, 2.52, 'k')
    yield from band(12.85, 13.85, 2.65, 'b', up='c', east='a')
    yield box((13.85, 9.25, 6.25), (13.93, 12.75, 9.75), 'o')
    yield box((13.93, 9.75, 6.75), (14, 12.25, 9.25), 'p')


def tactical_elements():
    yield from band(2, 3, 1.8, 'c', west='b')
    yield from band(3, 7, 1.45, 'a')
    for i in range(4):
        x = 3.2 + i
        yield box((x, 9.45, 6.45), (x+.55, 12.55, 9.55), 'b', up='c')
    yield from band(7, 9.5, 1.8, 'f', up='g', west='e')
    yield box((7.2, 12.8, 7.05), (9.3, 13.15, 8.95), 'a')
    yield box((7.55, 13.15, 7.4), (8.95, 13.5, 8.6), 'i', up='j')
    yield from band(9.5, 10, 1.85, 'a')
    yield from head()


def lamp_elements():
    yield box((5, .5, 6), (9, 1.65, 10), 'b', up='c')
    yield box((5.25, 1.65, 6.25), (8.75, 7.55, 9.75), 'f', west='e')
    for y in (2.25, 3.5, 4.75, 6):
        yield box((5.1, y, 6.1), (8.9, y+.55, 9.9), 'e', up='g')
    yield box((5, 7.55, 6), (9, 8.6, 10), 'm')
    yield box((4.75, 8.6, 5.75), (9.25, 13.4, 10.25), 'f', up='g')
    yield box((4.45, 13.4, 5.6), (9.45, 14, 10.4), 'e', up='h')
    yield box((5.65, 14, 6.75), (8.25, 14.4, 9.25), 'm')
    yield box((6.1, 14.4, 7.2), (7.8, 14.8, 8.8), 'i', up='j')
    # Folded steel belt clip and its rivet on the back.
    yield box((3.95, 10.95, 7.1), (4.75, 12.45, 8.9), 'd', up='l')
    yield box((3.8, 11.38, 7.68), (3.95, 12, 8.32), 'b')
    yield box((3.95, 8.95, 7.35), (4.35, 10.95, 8.65), 'k', west='d')
    yield box((3.95, 8.45, 7.35), (5.0, 8.95, 8.65), 'c')
    # Inset switch on both sides. Keep its border clear of the lens collar.
    for edge, sign in ((5.75, -1), (10.25, 1)):
        a, b, c = edge, edge + sign * .2, edge + sign * .4
        yield box((5.6, 9.45, min(a, b)), (8.4, 12.55, max(a, b)), 'm')
        yield box((6.1, 10, min(b, c)), (7.9, 11.4, max(b, c)), 'g', up='h')
        yield box((6.1, 11.4, min(b, c)), (7.9, 11.9, max(b, c)), 'o')
    yield from band(9.25, 10, 1.9, 'e')
    yield from head()


def validate(elements):
    for e in elements:
        assert all(0 <= lo < hi <= 16 for lo, hi in zip(e['from'], e['to']))
    lens = [e for e in elements if e['to'][0] == LENS[0]]
    assert len(lens) == 1 and max(e['to'][0] for e in elements) == LENS[0]
    assert tuple((lens[0]['from'][i] + lens[0]['to'][i]) / 2 for i in (1, 2)) == LENS[1:]


def display(rot_x, rot_y, tx, ty, tz, scale):
    return {
        'rotation': [rot_x, rot_y, 0],
        'translation': [tx, ty, tz],
        'scale': [scale, scale, scale],
    }


def build_model(parts, trans, pitch, yaw, scale):
    elements = list(parts)
    validate(elements)
    base = {
        'textures': {'parts': 'warstuff:item/wflashlight_parts', 'particle': 'warstuff:item/wflashlight'},
        'render_type': 'minecraft:solid',
        'elements': elements,
    }
    # Minecraft negates the left-hand yaw and X translation when applying the transform.
    display_all = {
        'thirdperson_righthand': display(90, 88, 0, 0, 2, .7),
        'thirdperson_lefthand': display(90, -92, 0, 0, 2, .7),
        'firstperson_righthand': display(pitch, yaw, *trans, scale),
        'firstperson_lefthand': display(pitch, yaw - 180, *trans, scale),
        'ground': display(0, 0, 0, 2, 0, .5),
        'fixed': display(0, 0, 0, 0, 0, 1),
        'head': display(0, 0, 0, 12, 0, .65),
    }
    right, left = (display_all['firstperson_' + hand + 'hand'] for hand in ('right', 'left'))
    assert left['rotation'][1] + 180 == right['rotation'][1]
    assert left['translation'] == right['translation'] and left['scale'] == right['scale']
    base['display'] = display_all
    root = {
        'loader': 'neoforge:separate_transforms',
        'gui_light': 'front',
        'textures': {'layer0': 'warstuff:item/wflashlight', 'particle': 'warstuff:item/wflashlight'},
        'display': display_all,
        'base': base,
        'perspectives': {
            'gui': {'parent': 'minecraft:item/generated',
                    'textures': {'layer0': 'warstuff:item/wflashlight'}}}}
    return root


ICON = [
    '..........nnnn..',
    '........nnklppn.',
    '.......nldnpppn.',
    '.......nkcanppon',
    '.......nlkdanoon',
    '......nbnkkdckn.',
    '.....nhjankdcn..',
    '....ngjigenbn...',
    '...nkhgfemn.....',
    '..ndaghfmn......',
    '..ncdbemn.......',
    '.ndacban........',
    'nkdbdcn.........',
    'nbkcbn..........',
    '.nbdan..........',
    '..nnn...........',
]


def main():
    grid = [''.join(list(PALETTE)[x//4 + 4*(y//4)] for x in range(16)) for y in range(16)]
    assert len(ICON) == 16 and all(len(r) == 16 for r in ICON)
    assert 'p' in ''.join(ICON) and 'j' in ''.join(ICON)
    emit(ASSETS / 'textures/item/wflashlight_parts.png', png(grid, PALETTE))
    emit(ASSETS / 'textures/item/wflashlight.png', png(ICON, PALETTE))
    models = [
        (ASSETS, tactical_elements(), (-1.74, -1.36, -3.95), 8, 98, .66),
        (PACK, lamp_elements(), (-1.1, 2.1, -1.85), 4, 101, .57),
    ]
    for root, parts, trans, pitch, yaw, scale in models:
        path = root / 'models/item/wflashlight.json'
        if '--test' not in sys.argv:
            path.parent.mkdir(parents=True, exist_ok=True)
        model = build_model(parts, trans, pitch, yaw, scale)
        emit(path, (json.dumps(model, indent=2) + '\n').encode())


if __name__ == '__main__':
    main()
