"""Build the goggles' 16px item sprite and the head model's colour swatches."""
from equipment import ASSETS, emit, png

# 32x16 slots in the same order as NightVisionModel.
PALETTE = dict(k='101718', d='273032', s='445154', l='94a198',
               r='353e31', g='536446', m='899866', a='edb758',
               b='0c423e', t='218a62', c='69ec93', w='e1ffcf')
ICON = [
    '................',
    '....kkkkkkkk....',
    '..kkmmggggmmkk..',
    '.kmgrkkkkkkrgmk.',
    '.kgk..kllk..kgk.',
    '.krk..kaak..krk.',
    '.kggkkkddkkkggk.',
    'ksllsdksskdsllsk',
    'kdsssdkkkkdsssdk',
    'kkbbbkkddkkbbbkk',
    'kbwctbkkkkbwctbk',
    'kbcttbk..kbcttbk',
    'kbttbbk..kbttbbk',
    '.kbbbk....kbbbk.',
    '..kkk......kkk..',
    '................',
]


def build():
    assert len(ICON) == 16 and all(len(row) == 16 for row in ICON)
    emit(ASSETS/'textures/item/wnvg.png', png(ICON, PALETTE))
    tiles = list(PALETTE) + ['k']*4
    rows = [''.join(c*32 for c in tiles[i:i+4]) for i in range(0,16,4) for _ in range(16)]
    emit(ASSETS/'textures/models/armor/wnvg_layer_1.png', png(rows, PALETTE))
    emit(ASSETS/'models/item/wnvg.json', b'{\n  "parent": "minecraft:item/generated",\n  "textures": {"layer0": "warstuff:item/wnvg"}\n}\n')


if __name__ == '__main__':
    build()
