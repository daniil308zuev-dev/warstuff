"""Build the shared relief models and their camouflage variants."""
import argparse
import json
from pathlib import Path

MODELS = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/warstuff/models/block'


def box(start, end, side, top=None, bottom=None, pouch=None):
    x, y, z = start
    X, Y, Z = end
    # Use the same local block projection as vanilla cube models for the concrete.
    uv = {
        'north': [16-X, 16-Y, 16-x, 16-y],
        'south': [x, 16-Y, X, 16-y],
        'west': [z, 16-Y, Z, 16-y],
        'east': [16-Z, 16-Y, 16-z, 16-y],
        'up': [x, z, X, Z],
        'down': [x, 16-Z, X, 16-z],
    }
    if pouch:
        along_x, course = pouch
        for name in ('north', 'south', 'west', 'east'):
            long_face = (name in ('north', 'south')) == along_x
            uv[name] = [0 if long_face else 4, 8-(Y-course),
                        16 if long_face else 12, 8-(y-course)]
        uv['up'] = uv['down'] = [0, 8, 16, 16]

    faces = {}
    for name, coords in uv.items():
        texture = top if name == 'up' else bottom if name == 'down' else side
        faces[name] = {'texture': texture or side, 'uv': coords}
    for name, at_edge in {
        'north': z == 0, 'south': Z == 16, 'west': x == 0,
        'east': X == 16, 'down': y == 0, 'up': Y == 16,
    }.items():
        if at_edge:
            faces[name]['cullface'] = name
    return {'from': list(start), 'to': list(end), 'faces': faces}


def sandbag_stack():
    elements = []
    for y, along_x in ((0, True), (8, False)):
        for lane in (0, 8):
            # A one-pixel step at the rim gives each bag a rounded pixel outline.
            for low, high, inset in ((0, 1, 1), (1, 7, 0), (7, 8, 1)):
                if along_x:
                    start = (inset, y+low, lane+inset)
                    end = (16-inset, y+high, lane+8-inset)
                else:
                    start = (lane+inset, y+low, inset)
                    end = (lane+8-inset, y+high, 16-inset)
                elements.append(box(start, end, '#bag', pouch=(along_x, y)))
    return elements


def barricade():
    elements = [
        box((0, 0, 0), (16, 2, 16), '#bottom'),
        box((1, 2, 1), (15, 13, 15), '#side'),
        box((0, 13, 0), (16, 16, 16), '#side', top='#top'),
    ]
    # Four-sided raised strengthening ribs. The base and cap meet adjoining blocks.
    for i in (1, 5, 9, 13):
        elements.extend((
            box((i, 2, 0), (i+2, 13, 1), '#side'),
            box((i, 2, 15), (i+2, 13, 16), '#side'),
            box((0, 2, i), (1, 13, i+2), '#side'),
            box((15, 2, i), (16, 13, i+2), '#side'),
        ))
    return elements


def models():
    yield 'sandbag_stack', {
        'parent': 'minecraft:block/block',
        'textures': {'particle': '#bag'},
        'elements': sandbag_stack(),
    }
    yield 'barricade_relief', {
        'parent': 'minecraft:block/block',
        'textures': {'particle': '#side'},
        'elements': barricade(),
    }
    for color in 'fds':
        tex = f'warstuff:block/{color}sandbags'
        yield f'w{color}sandbags', {
            'parent': 'warstuff:block/sandbag_stack',
            'textures': {'bag': tex},
        }
    for color in ('', 'f', 'd', 's'):
        base = f'w{color}barricade'
        for marked in (False, True):
            side = 'side' if marked else 'top'
            yield base + ('kc' if marked else ''), {
                'parent': 'warstuff:block/barricade_relief',
                'textures': {
                    'side': f'warstuff:block/{base}_{side}',
                    'top': f'warstuff:block/{base}_top',
                    'bottom': f'warstuff:block/{base}_bot',
                },
            }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    generated = dict(models())
    for name, model in generated.items():
        for element in model.get('elements', []):
            assert all(0 <= low < high <= 16 for low, high in zip(element['from'], element['to'])), name
            assert all(0 <= p <= 16 for face in element['faces'].values() for p in face['uv']), name
        path = MODELS / (name + '.json')
        if args.check:
            assert json.loads(path.read_text(encoding='utf-8')) == model, name
        else:
            # Compact per box makes geometry easy to read in the model files.
            data = json.dumps(model, ensure_ascii=False, indent=2)
            if 'elements' in model:
                header = {key: value for key, value in model.items() if key != 'elements'}
                data = json.dumps(header, indent=2)[:-2] + ',\n  "elements": [\n'
                data += ',\n'.join('    ' + json.dumps(e, separators=(',', ':')) for e in model['elements'])
                data += '\n  ]\n}'
            path.write_text(data + '\n', encoding='utf-8')
    print(f'{len(generated)} fortification models OK')


if __name__ == '__main__':
    main()
