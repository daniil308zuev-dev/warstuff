"""Shared pixels for the three field uniforms and their inventory art."""
from patterns import grid

# Ink and buckles are common to all uniforms. Only canvas is dyed.
DYES = {'f':'efghi', 'd':'uvwxD', 's':'23456'}


def dye(rows, code):
    return [s.translate(str.maketrans('efghi', DYES[code])) for s in rows]


ARMOR = dict(
    helmet="""
................
................
.....######.....
...##iiihhg##...
..#hggihhggff#..
..#ihggggffgf#..
.#gffgghhggffe#.
.#01110dc01100#.
.#ghggfffggffe#.
.#gf########fe#.
.#gf#......#fe#.
.#ff#......#ef#.
..##........##..
................
................
................
""",
    body="""
...###....###...
..#ig1####1gi#..
.#hhg3effe3ghh#.
#hgff2hhgg2gfgh#
#dc0g1gggf1g0cd#
#ff0g2ffff2f0ef#
.##0fbcddcbf0##.
...#ggggffgf#...
...#effeefee#...
...#hgg00ggh#...
...#gcf00fcg#...
...#ffe11eff#...
...#111dc111#...
...#00ecae00#...
....########....
................
""",
    legs="""
................
...##########...
.#1212dca2121#..
.#1e0faba0fe1#..
.#gfhffeffgff#..
.#hgghhggfgfe#..
.#fffgg##ggff#..
.#ffgf#..#gff#..
.#0220#..#0220#.
.#1331#..#1331#.
.#0220#..#0220#.
.#hgff#..#hggf#.
.#gfef#..#geff#.
.#ffee#..#eeef#.
..####....####..
................
""",
    boots="""
................
................
................
...####...####..
..#hgff#.#ggff#.
..#ffgf#.#ffgf#.
..#2110#.#2110#.
..#0ca0#.#0ca0#.
..#vuvu#.#vuvu#.
.##2210#.#0221##
#543321#.#123345
#332210#.#012233
#100000#.#000001
.######...######
................
................
""",
    camocloth="""
................
.........####...
.......##ihgg#..
.....##iiiggff#.
...##ihgggfffg#.
.##ihggffgghhf#.
#ihhggfgghgggf#.
#gggfgggiigff#..
#fgghhiihggf#...
#ghhghhhfff#....
#ihggffff##.....
#hggfff##.......
#ggff##.........
.####...........
................
................
""")


def gear_icons():
    for code in DYES:
        for part,pattern in ARMOR.items():
            yield 'w'+code+part, dye(grid(pattern),code)
    yield 'wgasmask', grid("""
................
.....######.....
...##543333##...
..#4322222110#..
..#1###00###1#..
..##8ml##8ml##..
..##nlj##nlj##..
..#0###11###0#..
.##2103443012##.
#cd31#2112#13dc#
#ab20#3443#02ba#
#1120#1001#0211#
.###10####01###.
....##0110##....
......####......
................
""")
    yield 'whazardtape', grid("""
................
................
.....######.....
...##ddcccc##...
..#dc######cb#..
.#cb#......#ba#.
.#cb#......#ba#.
.#01##....##10#.
.#001c####c110#.
.#bcc001cc001b#.
.#cba00cb001ca#.
.#ba00cb001ca0#.
..#00cb001ca0#..
...##aa0010##...
.....######.....
................
""")
    yield 'wrawcarbon', grid("""
................
..........###...
........##331#..
......##33211#..
.....#42311201#.
....#331134310#.
...#421134230#..
..#3311342101#..
.#3211342101#...
.#211342101#....
.#11342101#.....
..#332101#......
..#2101##.......
...####.........
................
................
""")
    plate = grid("""
................
..........##....
........##76#...
......##76554#..
....##76555433#.
..##76555443331#
.#7655544333321#
.#6555443332110#
..#5443332110##.
...#4332110##...
....#2110##.....
.....#0##.......
......#.........
................
................
................
""")
    yield 'wheavyplating',plate
    yield 'wcarbonplating',[s.translate(str.maketrans('76543210','54322100')) for s in plate]
    yield 'wbag', grid("""
................
.....#....#.....
....#CB..#BA....
....#DCBBBA#....
.....#vwu#......
....#EDDDC#.....
...#EDCCBBA#....
..#EDCDCCCBA#...
..#DCCCBCCBA#...
.#EDDCBBBCBAA#..
.#DCBBCCBBAAA#..
.#CCBBBAAAAuu#..
..#BAAAAAuuu#...
...#########....
................
................
""")


def detail_tile(canvas, x, y, depth, face, tones):
    # Координаты соответствуют кубам FieldArmorModels. Строки face рисуют переднюю грань.
    width = len(face[0])
    stride = 2 * (width + depth)
    top, shadow, side, back = tones
    rows = [top * stride] * depth
    rows += [shadow * depth + row + side * depth + back * width for row in face]
    assert x >= 32 and x + stride <= 64 and y + len(rows) <= 16
    for j, row in enumerate(rows):
        assert len(row) == stride and canvas[y + j][x:x + stride] == ['.'] * stride
        canvas[y + j][x:x + stride] = row


def armor_details(canvas, code, number):
    if code == 'mask':
        if number == 1:
            detail_tile(canvas, 32, 0, 1, ('6m', 'ln'), '2010')
            detail_tile(canvas, 40, 0, 2, ('233332', '110011', '000000'), '2101')
            detail_tile(canvas, 32, 5, 2, ('333', '212'), '4202')
            detail_tile(canvas, 44, 6, 1, ('212', '101'), '2101')
    elif number == 1:
        detail_tile(canvas, 32, 0, 3, ('211111112',), 'h01f')
        detail_tile(canvas, 32, 4, 4, ('f', '2', '1'), 'g01f')
        detail_tile(canvas, 42, 4, 1, ('hggggh', 'gfgffg', 'fggggf', 'gffgfg', 'effffe'), 'hegf')
        detail_tile(canvas, 32, 11, 2, ('hgh', 'f1f', 'ece'), 'hegf')
        detail_tile(canvas, 48, 10, 4, ('2332', '1001'), '3012')
    else:
        detail_tile(canvas, 32, 0, 1, ('2332', '3443', '2112'), '4012')
        detail_tile(canvas, 44, 0, 2, ('gh', '1g', 'ff'), 'hegf')


def layer(code, number):
    # 64x32 humanoid UV net. The two legs and arms are mirrored by Minecraft.
    canvas = [list('.'*64) for _ in range(32)]

    def stamp(x, y, tile):
        for i, row in enumerate(tile.split()):
            for k, pixel in enumerate(row):
                canvas[y+i][x+k] = pixel

    def wrap(x,y,width,height,seed=0):
        weave = ['ghhhggff','hhgffggf','hggfghgg','fggghhgf',
                 'gfgghggf','hggffggg','ghggghhh','ggffghgg']
        for j in range(height):
            canvas[y+j][x:x+width] = [weave[(j+seed)%8][(k+seed)%8] for k in range(width)]

    if code == 'mask':
        wrap(8,0,8,8)
        wrap(0,8,32,8)
        canvas = [list(''.join(r).translate(str.maketrans('fgh','011'))) for r in canvas]
        stamp(8,8,'''
            23333332
            10####01
            211##112
            11100111
            10133101
            c034430c
            a021120a
            01033010
        ''')
        for x in (0,16):
            stamp(x,8,'32222223 10000001 34333343 11101111 00000000')
        stamp(24,9,'11111111 33333333 22211222 00000000 10011001 01100110')
        stamp(5,12,'210 03b 11a 000')
        stamp(16,12,'012 b30 a11 000')
    elif number == 1:
        # Helmet with broad shadow below the rim and cloth at the nape.
        wrap(8,0,8,8)
        wrap(0,8,32,8)
        stamp(0,10,'11001100110011001100110011001100')
        stamp(8,8,'hhiihghg ggghhhff 010bc010 fgggfffe ........ ........ ........ ........')
        stamp(0,11,'fggfggee fggfffe. egfffe.. efefe... ee......')
        stamp(16,11,'eefggfgf .effgfgf ..effgfe ...eeffe ......ee')
        stamp(24,14,'effgeeee ee......')
        # Vest. The waist row matches the belt on the separate leggings.
        wrap(20,16,16,4)
        wrap(16,20,24,12)
        stamp(20,20,'''
            h2eeee2h
            g3fggf3g
            f2hghg2f
            f1ggff1f
            g4cddc4g
            g2eeee2g
            fggggggf
            ehh00hhe
            egc00cge
            eff11ffe
            010dc010
            000aa000
        ''')
        stamp(32,20,'''
            g2fggf2g
            e1eeee1e
            fhhghhgf
            fgghggff
            e1c11c1e
            fgfgfgff
            eeeeeeee
            fhhffhhf
            fggffggf
            effeeffe
            01011010
            00000000
        ''')
        for x in (16,28):
            stamp(x,27,'1111 gfgf efef 0101 0000')
        wrap(44,16,4,4)  # Sleeve stops before the wrist, leave the palm face clear.
        wrap(40,20,16,12,2)
        stamp(40,20,'ghhg fggf 0110 0dc0 0110')
        stamp(40,28,'eeeeeeeeeeeeeeee 1111111111111111 ................ ................')
        # Boots start below the knee. Keep the hidden upper area transparent.
        stamp(8,16,'0000 0110 0110 0000')
        for x in (0,4,8,12):
            stamp(x,27,'1211 0ca0 uvuv 2221 0000')
        stamp(4,30,'3432')
    else:
        wrap(20,16,16,4)
        wrap(16,20,24,12,3)
        wrap(4,16,8,4)
        wrap(0,20,16,12,1)
        stamp(16,29,'222222222222222222222222 1101100dc001101101101101 0000000aa000000000000000')
        stamp(4,23,'effe 1221 1331 1221 efff')
        stamp(0,21,'1111 hgfg fffe efef')
    armor_details(canvas, code, number)
    rows = [''.join(row) for row in canvas]
    assert len(rows)==32 and all(len(r)==64 for r in rows)
    return rows if code == 'mask' else dye(rows,code)


def flare_materials():
    # Keep the existing grip and barrel. Short colour ramps for their little UV islands.
    pattern = grid("""
        33333332
        32222221
        32122221
        32222321
        32222221
        32222111
        32111111
        11111110
    """)
    for slot, ramp in [('steel','0124'),('flare','GIst'),('olive','efgh'),('band','abcd'),('wood','uvwx')]:
        ramp_map = str.maketrans('0123',ramp)
        # Match the 16 px atlas grid so distant blocks retain four mip levels.
        yield 'wflaregun_'+slot, [''.join(p*2 for p in r.translate(ramp_map))
                                 for r in pattern for _ in range(2)]
