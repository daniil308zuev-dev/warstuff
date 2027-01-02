"""Find faces that would flicker: two visible faces of one model on the same plane, looking the same way."""
import json
from pathlib import Path
import sys
import unittest

MODELS = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/warstuff/models/block'
SIDES = {'west': (0, 0), 'east': (0, 1), 'down': (1, 0), 'up': (1, 1), 'north': (2, 0), 'south': (2, 1)}
STEP = .01


def fights(elements):
    """Yield (side, plane, first, second) for every visible overlap with different paint."""
    flat = [e for e in elements if not e.get('rotation', {}).get('angle')]
    for side, (axis, far) in SIDES.items():
        rest = [i for i in range(3) if i != axis]
        corner = 'to' if far else 'from'
        faces = [e for e in flat if side in e['faces']]
        for i, a in enumerate(faces):
            for b in faces[i + 1:]:
                plane = a[corner][axis]
                if abs(plane - b[corner][axis]) > 1e-4:
                    continue
                low = [max(a['from'][k], b['from'][k]) for k in rest]
                high = [min(a['to'][k], b['to'][k]) for k in rest]
                if any(h - l < 1e-3 for l, h in zip(low, high)):
                    continue
                first, second = a['faces'][side], b['faces'][side]
                if (first['texture'], first.get('uv')) == (second['texture'], second.get('uv')):
                    continue
                # A face buried in another box is never drawn on screen.
                for u in (.1, .5, .9):
                    for v in (.1, .5, .9):
                        point = [0, 0, 0]
                        point[axis] = plane + (STEP if far else -STEP)
                        point[rest[0]] = low[0] + (high[0] - low[0]) * u
                        point[rest[1]] = low[1] + (high[1] - low[1]) * v
                        if not any(all(e['from'][k] < point[k] < e['to'][k] for k in range(3)) for e in flat):
                            yield side, plane, a, b
                            break
                    else:
                        continue
                    break


def main():
    found = {}
    for path in sorted(MODELS.rglob('*.json')):
        elements = json.loads(path.read_text('utf8')).get('elements', [])
        bad = list(fights(elements))
        if bad:
            found[path.relative_to(MODELS).as_posix()] = bad
    for name, bad in found.items():
        print(f'{name}: {len(bad)}')
        if '-v' in sys.argv:
            for side, plane, a, b in bad[:6]:
                print('   ', side, plane, a['from'], a['to'], '|', b['from'], b['to'])
    assert not found, f'{len(found)} models have overlapping visible faces'
    print('Model planes OK: no overlapping visible faces')


class CoplanarFacesTest(unittest.TestCase):
    def test_models(self):
        main()


if __name__ == '__main__':
    main()
