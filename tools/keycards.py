"""WarStuff access cards and case readers. Run with --test to verify committed assets."""
import json
from equipment import ASSETS, emit, png

INK = dict(k='151c21', d='28333a', f='415052', g='728076', l='a4b3a2', p='e9e4bc',
           w='ffffdf', a='9b592b', b='e6a342', h='ffe898', r='ff4930', s='65ffac')
LEVELS = dict(green=('195c48', '249662', '5edf8c', 'baffc1'),
              yellow=('98521f', 'd8841d', 'ffbf34', 'ffe995'),
              red=('792d32', 'c13b30', 'fa5943', 'ffb38b'))


def rect(grid, x, y, width, height, ink):
    for row in grid[y:y + height]:
        row[x:x + width] = [ink] * width


def panel(grid, x, y, w, h, ink):
    rect(grid, x + 1, y, w - 2, h, ink)
    rect(grid, x, y + 1, w, h - 2, ink)


def bars(grid, n, x, y, h, width, ink):
    for i in range(n):
        rect(grid, x + (1 - n + i * 2) * width, y, width, h, ink)


def model(path, data):
    emit(ASSETS / ('models/' + path + '.json'), (json.dumps(data, indent=2) + '\n').encode())


def card(color, n, palette):
    grid = [['.'] * 32 for _ in range(32)]
    panel(grid, 1, 6, 30, 20, 'k')
    panel(grid, 2, 7, 28, 18, 'f')
    panel(grid, 2, 7, 28, 16, 'C')
    rect(grid, 3, 7, 26, 1, 'D')
    rect(grid, 2, 9, 28, 3, 'k')
    rect(grid, 3, 9, 25, 1, 'd')
    rect(grid, 2, 21, 28, 2, 'B')
    rect(grid, 3, 23, 26, 1, 'A')
    # Punched eyelet, segmented copper contact and printed serial.
    rect(grid, 4, 10, 4, 1, '.')
    panel(grid, 4, 13, 8, 6, 'A')
    panel(grid, 4, 13, 8, 5, 'h')
    rect(grid, 5, 14, 6, 3, 'b')
    rect(grid, 4, 15, 8, 1, 'a')
    for x in (6, 9):
        rect(grid, x, 13, 1, 5, 'a')
    rect(grid, 7, 14, 2, 3, 'h')
    for x, w in [(4, 1), (6, 2), (9, 1), (11, 1), (13, 2)]:
        rect(grid, x, 20, w, 2, 'A')
    panel(grid, 15, 10, 14, 12, 'k')
    rect(grid, 16, 11, 12, 10, 'd')
    bars(grid, n, 21, 12, 8, 2, 'w')
    rect(grid, 3, 24, 5, 1, 'g')
    rect(grid, 24, 24, 4, 1, 'g')
    name = 'item/wkeycard_' + color
    emit(ASSETS / ('textures/' + name + '.png'), png(grid, palette))
    display = {}
    for hand in ('righthand', 'lefthand'):
        display['firstperson_' + hand] = dict(rotation=[-14, -21, 11], translation=[0, 0, 0], scale=[.275]*3)
        display['thirdperson_' + hand] = dict(rotation=[75, 0, 0], translation=[0, 1.7, 1.5], scale=[.46]*3)
    model(name, dict(parent='minecraft:item/generated', textures=dict(layer0='warstuff:' + name), display=display))


def reader(color, n, palette):
    grid = [['k'] * 16 for _ in range(16)]
    panel(grid, 0, 0, 16, 15, 'f')
    rect(grid, 1, 0, 14, 1, 'g')
    rect(grid, 1, 1, 14, 13, 'd')
    rect(grid, 1, 2, 14, 9, 'k')
    rect(grid, 2, 2, 7, 9, 'C')
    rect(grid, 2, 2, 7, 1, 'D')
    bars(grid, n, 5, 4, 5, 1, 'k')
    # Leave a colored border around every bar, including the third.
    assert all(grid[5][x] == 'C' for x in (2, 8))
    # Open or closed padlock, with a bright status lamp and card slot.
    lock = 's' if n == 0 else 'p'
    rect(grid, 10, 6, 5, 4, lock)
    rect(grid, 12, 7, 1, 2, 'k')
    rect(grid, 11, 4, 1, 2, lock)
    rect(grid, 12, 3, 2, 1, lock)
    rect(grid, 14, 4, 1, 1 if n == 0 else 2, lock)
    if not n:
        for i, y in enumerate((6, 7, 8, 7, 6, 5)):
            rect(grid, 2 + i, y, 1, 2, 'w')
    rect(grid, 2, 12, 8, 1, 'k')
    rect(grid, 2, 13, 8, 1, 'g')
    rect(grid, 12, 12, 3, 1, 's' if n == 0 else 'r')
    name = 'block/card_reader_' + color
    emit(ASSETS / ('textures/' + name + '.png'), png(grid, palette))
    faces = {face: dict(texture='#panel', uv=[0, 0, 16, 16] if face == 'north' else [1, 1, 2, 2])
             for face in ('north', 'south', 'west', 'east', 'up', 'down')}
    if color == 'open':
        steel = {face: dict(texture='#panel', uv=[1, 0, 2, 1]) for face in faces}
        model('block/card_bolt', {'parent': 'minecraft:block/block',
              'textures': {'panel': 'warstuff:' + name, 'particle': '#panel'},
              'elements': [{'from': [6.5, 7.25, .35], 'to': [9.5, 9.25, 1], 'faces': steel}]})
    model(name, {'parent': 'minecraft:block/block', 'textures': {'panel': 'warstuff:' + name, 'particle': '#panel'},
                 'elements': [{'from': [5, 1.9, .12], 'to': [11, 7.5, 1], 'faces': faces}]})


if __name__ == '__main__':
    for index, (name, colors) in enumerate(LEVELS.items(), 1):
        paints = {**INK, **dict(zip('ABCD', colors))}
        card(name, index, paints)
        reader(name, index, paints)
    reader('open', 0, dict(INK, C='28816a', D='62e8b2'))
