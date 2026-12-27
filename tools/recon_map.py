"""Folded reconnaissance map and 16px symbols in ReconNotes.Kind order."""
from equipment import ASSETS, emit, png

PALETTE = dict(k='26271f', n='715034', r='ba3721', a='e7502d', o='ce9956',
               w='fff2c5', p='eed49a', t='b39968', g='647a43', m='9fad60',
               b='5a9399', e='23473e', s='205684', d='8f3720', h='fffbdb')
ICON = [
    '................',
    '....kk.....kk...',
    '..kkwwkk.kkwwkk.',
    '.kwpppwkkwpmmpk.',
    '.kpmggpttpmggpk.',
    '.kpmmgpgtpggppk.',
    '.kwbpmpgtrpprwk.',
    '.kpbbpmtprrrppk.',
    '.kpmbbpptprpgpk.',
    '.kpgmbbprptrpmk.',
    '.kpmmpbptpppgpk.',
    '.kpwwwwtbpgwwwk.',
    '.kwwkkwwtpwkkwk.',
    '.kkk..kkwwk..kk.',
    '........kk......',
    '................',
]

# One character per pixel. Each sign has its own silhouette as well as a colour.
SIGNS = [
    '....#..../...###.../..#####../..##.##../.###.###./.##...##./###...###/##.....##/.........',
    '........./...###.../.#######./#########/###...###/###...###/###...###/#########/.........',
    '...###.../...###.../...###.../#########/#########/#########/...###.../...###.../...###...',
    '........./#########/#..###..#/#...#...#/#########/#...#...#/#...#...#/#########/.........',
    '....#..../.#######./....#..../...####../####.###./.#.#####./....#..../..######./.........',
    '......###/....####./..####.../####...../##......./##.....##/##.....##/##.....##/.........',
    '#...#...#/#.#.#.#.#/#########/#########/#########/###...###/###...###/###...###/.........',
    '.#.....#./#..###..#/#.#...#.#/#...#...#/.#..#..#./...###.../...#.#.../..#####../..#...#..',
    '####...../####...../..####.../..####.../....####./....####./......###/......###/.........',
    '####...../####.####/#########/#########/#...#####/#......../#......../#......../#........',
    '....#..../..#####../.#..#..#./.#.....#./###.#.###/.#.....#./.#..#..#./..#####../....#....',
    '...###.../.#######./#########/#...#...#/.#..#..#./..#.#.#../..#####../..#...#../..#####..',
]


def sign(i, rows):
    assert len(rows) == 9 and all(len(row) == 9 for row in rows)
    a = [['.'] * 16 for _ in range(16)]
    ink = 'd' if i == 9 else 's' if i == 10 else 'e'
    for y in range(15):
        for x in range(15):
            u, v = abs(x-7), abs(y-7)
            if u+v <= 11:
                a[y+1][x+1] = 'n'
    for y in range(15):
        for x in range(15):
            u, v = abs(x-7), abs(y-7)
            if u+v <= 11:
                a[y][x] = 'h' if max(u, v) == 7 or u+v == 11 else ink
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c == '#':
                a[y+3][x+3] = 'h'
    return [''.join(row) for row in a]


if __name__ == '__main__':
    assert len(ICON) == 16 and all(len(row) == 16 for row in ICON)
    emit(ASSETS/'textures/item/wreconmap.png', png(ICON, PALETTE))
    rows = [line for i, shape in enumerate(SIGNS) for line in sign(i, shape.split('/'))]
    emit(ASSETS/'textures/gui/recon_signs.png', png(rows, PALETTE))
    emit(ASSETS/'models/item/wreconmap.json', b'{\n  "parent": "minecraft:item/generated",\n  "textures": {"layer0": "warstuff:item/wreconmap"}\n}\n')
