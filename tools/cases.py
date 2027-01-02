"""Build the hinged cases. The air drop retains its original cube and pivot."""
import json
import re
from equipment import ASSETS, emit, png
from patterns import smooth

# Order matches wSupplyCrateBlock.Style after AIRDROP.
PALETTES = {
    'rescue': ['161b1e','2b3132','424d4e','84918a','823b23','b25428','db7833','f3984d','ffe3a0','fff1cd','f1bd52','995223'],
    'command': ['10171b','252d2e','41494c','89938a','1d3235','2e4746','41615b','628074','ddbb76','e4dcb4','bf9149','795634'],
    'camp': ['201a12','2e2618','4a3d26','6b5a36','7a6a42','8c7a4d','a8966b','c4b184','d9c69a','e8d9b4','3a2a16','8c3b1c'],
    'medical': ['1a1a1a','2e2e2e','4d4d4d','8a8a8a','b8b8b8','d8d4c4','e9e4d2','f4efe0','ffffff','c7231d','a51a15','6e6e6e'],
    'cargo': ['1a1108','2e1c0c','4a2c12','6b4018','a06a2c','b97c34','cf9245','e0ab5c','f0c87a','ffe0a0','17171a','3a2410'],
    'checkpoint': ['14181c','222a30','34404a','4a5864','5d6c78','7a8894','96a4b0','b6c2cc','e6d24a','f2e26a','1a1a1a','f0f0f0'],
    'signals': ['101820','1c2834','263646','34485c','3f556b','52697f','688097','88a0b4','b87333','d08a45','f0c040','2a3038'],
    'barracks': ['15170f','22261a','333a26','454e34','4f5a3c','5f6a48','77835c','93a074','b8a878','d4c490','2a2010','8a8a70'],
    'armory': ['0e130d','182014','242f1e','2e3b26','39482f','44553a','55684a','6a7e58','e0c020','f0d840','a02020','c0c0b0'],
    'storage': ['0c1618','142224','1c2e30','243a3c','2c4648','365456','426466','527678','e8e0c8','f2ecd8','1a1a1a','8a9a98'],
    'workshop': ['1a0e0c','2e1612','44201a','5a2e24','6e3a2c','8a4a38','a85a44','c07058','c8c8c8','e8e8e8','2a2a2a','d0d0d0'],
    'bunker': ['141414','202020','2e2e2e','3c3c3c','4a4a4a','5a5a5a','6e6e6e','848484','e0c020','f0d840','2a2a2a','a0a0a0'],
}
STYLES = tuple(PALETTES)


def validate_geometry(body, lid, style):
    """Assert bounds, lid/body separation, UV sanity."""
    for el in body + lid:
        x0, y0, z0 = el['from']
        x1, y1, z1 = el['to']
        assert 0 <= x0 < x1 <= 16, f'{style} body x out of range: {el}'
        assert 0 <= z0 < z1 <= 16, f'{style} z out of range: {el}'
        assert 0 <= y0 < y1 <= 11, f'{style} y out of range: {el}'
        for f in el['faces'].values():
            u0, v0, u1, v1 = f['uv']
            assert 0 <= u0 < u1 <= 16 and 0 <= v0 < v1 <= 16, f'{style} bad uv {f["uv"]}'
    for el in body:
        assert el['to'][1] <= 8, f'{style} body exceeds y=8: {el}'
    for el in lid:
        assert el['from'][1] >= 8, f'{style} lid below y=8: {el}'
    assert body and lid, f'{style} missing geometry'


def hardware(style, box):
    """Features that identify a case even when its lid isn't visible."""
    fabric = style in ('camp', 'barracks')
    straps = dict(camp='a', cargo='k', medical='a', signals='w', barracks='i', armory='d')
    trim = straps.get(style, 's')
    catch = dict(camp='w', signals='y', workshop='w', armory='b', storage='b', bunker='b').get(style, 'i')
    for x in (2.5, 11.5):
        box(x, 6.5, 15, x+2, 8, 15.25, 'k')
        box(x, 8, 15, x+2, 9, 15.25, 's')
        if style in straps:
            box(x, 1, .75, x+2, 7.5, 1, trim)
            box(x, 10.5, 1, x+2, 10.85, 9.75 if style == 'camp' else 15, trim)
        box(x, 8, .65, x+2, 10.5, 1, trim)
        box(x, 5, .45, x+2, 8, .75 if style in straps else 1, 'k')
        box(x+.25, 5.4, .25, x+1.75, 7.6, .45, catch)
        box(x+.5, 6, .19, x+1.5, 6.6, .25, 'd')
    for x in (.75, 14.25):
        for z in (1, 13):
            # The corners wrap around the shell: sharing its planes made the paint flicker.
            near, far = (z-.15, z+2) if z == 1 else (z, z+2.15)
            box(x, .25, near, x+1, 7.5 if fabric else 2.5, far, trim)
            box(x, 8.5, near, x+1, 10.65, far, trim)
        if style in ('armory', 'bunker', 'storage', 'signals'):
            for z in (4, 7, 10):
                box(x, 2, z, x+1, 6.5, z+1.5, 'g')
        elif style == 'cargo':
            for y in (3, 5.5):
                box(x, y, .9, x+1, y+.25, 15.1, 'g')

    def handle(x, y, z, color):
        for a in (x, 15-x):
            box(a, y, z, a+1, y+.9, z+1.5, catch)
        box(x, y+.9, z, 16-x, y+1.7, z+1.5, color)

    def mark(pattern, ink, top=False, size=1):
        # Merge adjacent pixels into thin enamel strips on the front or top.
        x0 = (16 - len(pattern[0])*size)/2
        for j, row in enumerate(pattern):
            for run in re.finditer('#+', row):
                a, b = x0 + run.start()*size, x0 + run.end()*size
                if top:
                    z = 8 + (j-len(pattern)/2)*size
                    box(a, 10.5, z, b, 10.58, z+size, ink)
                else:
                    y = 4.5 + (len(pattern)/2-j-1)*size
                    box(a, y, .82, b, y+size, 1, ink)

    if style == 'medical':
        cross = ('..##..', '..##..', '######', '######', '..##..', '..##..')
        mark(cross, 'y', size=.9)
        mark(cross, 'y', True)
    elif style == 'cargo':
        arrows = ('.#...#.', '###.###', '.#...#.', '.#...#.', '#######')
        mark(arrows, 'k', size=.8)
        mark(arrows, 'k', True, .9)
        for z in (3, 12):
            box(4.5, 10.5, z, 11.5, 10.6, z+.25, 'g')
    elif style == 'checkpoint':
        pattern = ('##..##..', '.##..##.', '..##..##', '#..##..#')
        box(4.75, 2.75, .9, 11.25, 6.25, 1, 'k')
        mark(pattern, 'y', size=.75)
        box(3, 10.5, 5.5, 13, 10.55, 10.5, 'k')
        mark(pattern, 'y', True)
        for z in (2, 12):
            box(2, 10.5, z, 14, 11, z+1.5, 's')
    elif style == 'signals':
        mark(('...##', '..##.', '.##..', '#####', '..##.', '.##..', '##...'), 'a', True, 1.25)
        for x in (5.25, 6.5, 7.75):
            box(x, 2.5, .65, x+.75, 6.5, 1, 'k')
        for y, c in ((2.5, 'y'), (5, 'a')):
            box(9, y, .5, 11, y+2, 1, 'd')
            box(9.4, y+.4, .28, 10.6, y+1.6, .5, c)
    elif style in ('camp', 'barracks'):
        # A roll secured under two ties, or an ID tag on a locker.
        if style == 'camp':
            box(1.875, 10.5, 10, 14.125, 10.9, 14, 'g')
            for x in (3, 12):
                box(x, 10.5, 9.75, x+1, 11, 14.25, 'a')
            box(5, 3, .4, 11, 6, 1, 'g')
            box(5, 4.75, .2, 11, 6, .4, 'm')
            box(7.5, 3.75, .1, 8.5, 5.25, .2, 'w')
        else:
            box(5, 3, .8, 11, 6, 1, 'a')
            box(5.5, 3.5, .65, 10.5, 5.5, .8, 'y')
            box(6, 4.25, .5, 9, 4.75, .65, 's')
            mark(('.#..#.', '######', '######', '.#..#.'), 'w', True)
    elif style == 'armory':
        mark(('.#..#..#.', '##.##.##.', '##.##.##.', '##.##.##.', '.........', '##.##.##.'), 'y', size=.68)
        for z in (3, 11):
            box(4.5, 10.5, z, 11.5, 10.65, z+.75, 'w')
        box(5, 10.5, 7, 11, 11, 9, 'd')
    elif style == 'storage':
        code = ('###..#..', '#.#.##..', '#.#..#..', '#.#..#..', '###.###.')
        mark(code, 'w', size=.8)
        mark(code, 'w', True)
        for x in (1.25, 12.25):
            box(x, 10.5, 1, x+2.5, 11, 15, 's')
    elif style == 'workshop':
        handle(5, 9.25, 7, 'k')
        for y in (2, 4, 6):
            box(4.75, y, .72, 11.25, y+.4, 1, 'g')
        box(6, 4.5, .5, 10, 5.4, 1, 'w')
    elif style == 'bunker':
        box(4.5, 8.8, .75, 11.5, 9.8, 1, 'y')
        for y in (2.5, 4, 5.5):
            box(5, y, .75, 11, y+.75, 1, 'k')
        for x in (2, 5, 9, 12):
            box(x, 10.5, 2, x+2, 11, 14, 's')
        box(7, 10.5, 1, 9, 10.6, 15, 'w')


def model(style):
    rescue = style == 'rescue'
    name = style + '_case'
    # Keyed palette, chipped paint, dark interior, metal catches and an inset lid stencil.
    colors = dict(zip('kdsigrmhwyab', PALETTES[style]))
    tile = [
        'kdsigrmhwyabkkkk',
        'rmmmmhmmmmmmmrmm',
        'mmmrmmmmhmrmmmmm',
        'mmgmmrrmmmmmhmrm',
        'mrmmmhmrmmmrmrmm',
        'mmrmmmmmhmmmmgmm',
        'mrmmmmrmmrmmmmmm',
        'mmmmhmrmmmmrmrmm',
        'mmmmrmmmgmrmmmmm',
        'kkddddsdddddsdkk',
        'kdddkkkkkkkkdddk',
        'kdddksdddddkkddk',
        'ksddkddddddkkddk',
        'kdddkkkkkkkkdddk',
        'kkdddsdddsddddkk',
        'kkkkkkkkkkkkkkkk',
    ]
    emit(ASSETS/f'textures/block/{name}.png', png(smooth(tile, flat=1), colors))
    textures = dict(paint='warstuff:block/'+name, particle='#paint')
    pieces = {'body': [], 'lid': []}

    def box(x, y, z, X, Y, Z, c, face=None):
        u = tile[0].index(c)
        uv = [u+.2, .2, u+.8, .8]
        faces = {}
        for side in ('up','down','north','south','east','west'):
            coords = uv
            if face == 'panel' and side in ('north','south','east','west'):
                coords = [1,2,15,8]
            if face == 'top' and side == 'up':
                coords = [1,1,15,9]
            if face == 'inside' and side == 'up':
                coords = [0,9,16,16]
            faces[side] = dict(texture='#paint', uv=coords)
        pieces['body' if y < 8 else 'lid'].append({'from':[x,y,z], 'to':[X,Y,Z], 'faces':faces})

    # Hollow lower shell. Hinges sit on z=15 at y=8.
    box(1,.05 if style in ('rescue', 'command') else 0,1,15,1.25,15,'d')
    box(2,1.25,2,14,2,14,'d','inside')
    for z in (1,14):
        box(1,1.25,z,15,7.5,z+1,'r','panel')
        box(1,7.5,z,15,8,z+1,'k')
    for x in (1,14):
        box(x,1.25,2,x+1,7.5,14,'r','panel')
        box(x,7.5,2,x+1,8,14,'k')
    box(1,8,1,15,8.5,15,'d')
    box(1,8.5,1,15,9.25 if style == 'workshop' else 10.5,15,'r','top')
    if style not in ('rescue', 'command'):
        hardware(style, box)
    else:
        for x in (1,13):
            for z in (1,13):
                box(x-.125,0,z-.125,x+2.125,1.95,z+2.125,'s')
                box(x-.125,8.5,z-.125,x+2.125,10.75,z+2.125,'s' if rescue else 'b')
                box(x+.5,10.75,z+.5,x+1.5,10.9,z+1.5,'i' if rescue else 'a')
        for x in (3,11):
            box(x,1.25,.8,x+2,7.5,1,'d' if rescue else 'g')
            box(x,5.25,.54,x+2,8, .8,'k')
            box(x+.25,5.7,.43,x+1.75,7.55,.54,'i' if rescue else 'a')
            box(x+.5,6.25,.39,x+1.5,6.75,.43,'d')
            box(x,8,.75,x+2,10.5,1,'s' if rescue else 'b')
            box(x,6.75,15,x+2,8,15.25,'d')
            box(x,8,15,x+2,9,15.25,'s')
            box(x,10.5,1,x+2,11,15,'d' if rescue else 'g')
        for x in (1,14.75):
            for z in (3,6,9,12):
                box(x-.25,2,z,x+.5,7,z+1,'r')
        for x in (5.75,9.25):
            box(x,3,.5,x+1,5,1,'s')
        box(6,3.25,.15,10,4.35,.5,'k')
        box(6,4.35,.15,10,4.5,.5,'i')
        box(5.75,10.5,5.75,10.25,10.6,10.25,'r' if rescue else 'g')
        if rescue:
            box(7.25,10.6,6,8.75,10.7,10,'y')
            for x in (6,8.75):
                box(x,10.6,7.25,x+1.25,10.7,8.75,'y')
            for x in (1.4,13.35):
                box(x,3,.9,x+1.25,5.5,1,'w')
        else:
            for z in (6.5,8.25):
                for i in range(5):
                    x = 6.25+i*.7
                    start = z+.36*abs(i-2)
                    box(x,10.6,start,x+.7,10.7,start+.68,'w')
            box(7,5.35,.8,9,7.35,1,'b')
            box(7.25,5.6,.7,8.75,7.1,.8,'w')
            box(7.75,5.9,.65,8.25,6.8,.7,'k')
    validate_geometry(pieces['body'], pieces['lid'], style)
    pieces['closed'] = pieces['body'] + pieces['lid']
    for part, elements in pieces.items():
        data = dict(parent='minecraft:block/block', textures=textures, elements=elements)
        raw = json.dumps(data, separators=(',', ':')).replace('{"from"', '\n    {"from"')
        suffix = '' if part == 'closed' else '_' + part
        emit(ASSETS/f'models/block/{name}{suffix}.json', (raw+'\n').encode())


def generate():
    # Catch a mismatched inventory model before launching the client.
    block = ASSETS.parents[2] / 'java/warstuff/block/wSupplyCrateBlock.java'
    order = re.findall(r'^[ ]+[A-Z]+\("([a-z]+)"\)', block.read_text('utf8'), re.MULTILINE)
    assert order == ['airdrop', *STYLES] and len(STYLES) <= 16, order
    for lang in ('en_us', 'ru_ru'):
        labels = json.loads((ASSETS / f'lang/{lang}.json').read_text('utf8'))
        assert len({labels['container.warstuff.case.' + s] for s in STYLES}) == len(STYLES)
    variants = {}
    for style in ('airdrop', *STYLES):
        if style != 'airdrop':
            model(style)
        body = 'wsupplycrate_body' if style == 'airdrop' else style + '_case_body'
        for direction, y in zip(('north','east','south','west','up','down'), (0,90,180,270,0,0)):
            value = dict(model='warstuff:block/'+body)
            if y:
                value['y'] = y
            variants[f'facing={direction},style={style}'] = value
    emit(ASSETS/'blockstates/wsupplycrate.json', (json.dumps(dict(variants=variants), indent=2)+'\n').encode())
    assert len(variants) == 6 * (len(STYLES) + 1)
    # Item overrides: exact order, clamped client property.
    overrides = [dict(predicate={'warstuff:case_style': (i + 1) / 16},
                      model='warstuff:block/' + style + '_case')
                 for i, style in enumerate(STYLES)]
    item = dict(parent='warstuff:block/wsupplycrate', overrides=overrides)
    emit(ASSETS / 'models/item/wsupplycrate.json',
         (json.dumps(item, indent=2) + '\n').encode())


if __name__ == '__main__':
    generate()
