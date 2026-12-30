"""Pixel art and meter positions for the convoy equipment. Run with --test to compare."""
import json
from equipment import ASSETS, png, emit
from patterns import PALETTE

def write(path, obj):
    emit(ASSETS / path, (json.dumps(obj, indent=2) + '\n').encode())

def sprite(name, pattern, parent="generated", overrides=None):
    rows = pattern.strip().split()
    assert len(rows) == 16 and all(len(r) <= 16 for r in rows), name
    emit(ASSETS / f'textures/item/{name}.png', png([r.ljust(16,'.') for r in rows]))
    model = {"parent": "minecraft:item/" + parent, "textures": {"layer0": "warstuff:item/" + name}}
    if overrides:
        model["overrides"] = overrides
    if name.startswith("metal_detector"):
        level = -1 if overrides else int(name[-1])
        model = detector(model, level)
        if overrides:
            model["overrides"] = overrides
        emit(ASSETS / f'models/item/{name}.json', (json.dumps(model, separators=(',', ':'))+'\n').encode())
    else:
        write(f'models/item/{name}.json', model)


def detector(icon, level):
    art = 'warstuff:item/detector_metal'
    colors = list(PALETTE)
    grid = ''.join(colors).ljust(256, '0')
    if level == -1:
        emit(ASSETS / "textures/item/detector_metal.png", png([grid[i:i+16] for i in range(0,256,16)]))
    parts = []

    def box(x, y, z, w, h, depth, color):
        c = colors.index(color)
        u, v = c % 16, c // 16
        face = {"texture":"#metal", "uv":[u+.2,v+.2,u+.8,v+.8]}
        parts.append({"from":[x,y,z], "to":[round(x+w,3),round(y+h,3),round(z+depth,3)],
                      "faces":{d:face for d in "south north east west up down".split()}})

    # Pistol grip, alloy shaft, locking collars and split search coil.
    box(7,4,7,2,6,2,'0')
    for y in (4, 5.5, 7, 8.5):
        box(6.9,y,6.9,2.2,.5,2.2,'2')
    box(7.2,7,-8,1.6,1.5,15,'4')
    for z in (-8,-4,2,5):
        box(7,6.8,z,2,1.9,.9,'1')
    box(7.2,5.2,-9,1.6,3.4,1.5,'2')
    for x in (2,12.5):
        box(x,4.4,-11,1.5,1.15,6,'1')
    for x in (3.5,11):
        for z in (-12.5,-5):
            box(x,4.4,z,1.5,1.15,1.5,'2')
    for z in (-13,-4.5):
        box(5,4.4,z,6,1.15,1.5,'0')
    box(7.5,4.6,-11.5,1,1,7,'3')
    box(3.8,9,5,8.4,5.25,3,'e')
    box(4,9.25,8,8,4.75,.3,'f')
    box(4.3,10.4,8.3,7.4,3.3,.2,'0')
    box(4.6,10.7,8.5,6.8,2.7,.1,'D' if level < 0 else 'E')
    for n in range(9):
        box(5+n*.72,12.7,8.6,.3,.65 if n%2==0 else .35,.1,'r' if n>5 else '2')
    for n in range(6):
        x = 8 + (max(level,0)-2)*1.33*n/5
        box(round(x-.22,2),10.98+n*.35,8.71,.44,.4,.1,'q' if level<3 else 'r')
    box(7.3,10.65,8.84,1.4,.65,.15,'1')
    for n in range(4):
        box(4.7+n*1.18,9.58,8.31,.92,.52,.25,
            ('o' if level==4 else 's' if level==3 else 'i') if n<level else '0')
    box(10.3,9.48,8.31,1,.72,.25,'o' if level==4 else 'a')
    display = {}
    for hand in ('lefthand','righthand'):
        display['firstperson_'+hand] = dict(rotation=[-14,-14,0],translation=[0,0,0],scale=[.48]*3)
        display['thirdperson_'+hand] = dict(rotation=[-62,0,0],translation=[0,1,0],scale=[.66]*3)
    display['ground'] = dict(scale=[.35]*3)
    display['fixed'] = dict(rotation=[0,65,0],scale=[.55]*3)
    tex = {"metal":art,"particle":art}
    return {"loader":"neoforge:separate_transforms","gui_light":"front","textures":tex,
            "base":{"textures":tex,"display":display,"elements":parts},
            "display":display, "perspectives":{"gui":{"parent":"minecraft:item/generated",
            "textures":icon["textures"]}}}

sprite('convoy_log', """
................
...###########..
..#xDDDDDDDDDv#.
.#vBBCCCCCCCvu#.
.#xvyyyyyyyyvu#.
.#xvxxwwwxxxvu#.
.#xvwwDDDDwxvu#.
.#xvwwBBBbwxvu#.
.#xvwwCCCCwxvu#.
.#xvwwwwwwwwvu#.
.#xvxxxxxxxwvu#.
.#vvwwwwwwwvuu#.
.#uuvvvvvvvvv#..
..#BDEDDDDprA#..
...######.ppr#..
.........#.##...
""")
sprite('driver_tag', """
.....#5#.#5#....
....#4#.#6#4#...
...#6#..#4#.#6#.
...#4#.#6#..#4#.
..#5#..#3#.#6#..
..#3###5#.#4#...
..#86#4####5#...
..#676654#65#...
..#512365#54#...
..#675555#23#...
..#433465#54#...
..#665554#34#...
..#3cbb43#4#....
...#44432##.....
....#####.......
................
""")
sprite('entrenching_tool', """
..........####..
.........#6654#.
........#776654#
........#56553#
........#3463#
.......#3432#
......#xw#02#
.....#yw#.##
....#xw#
...#43#
..#6x#
.#5#34#
#3#.#4#
#53#3#
.#43#
..##
""", "handheld")

dial = """
......######....
.....#566663#...
.....#0EEEr1#...
.....#0EEE01#...
.....#001101#...
.....#3gggb2#...
......##42##....
.......#32#.....
....####32##....
...#44543214#...
..#63##432#35#..
.#53..#310..34#.
.#42.##21##.25#.
..#3444544433#..
...##222222##...
.....######.....
""".strip().split()
overrides = []
for i, col in enumerate([7, 8, 9, 10, 10]):
    name = f'metal_detector_{i}'
    rows = [list(row) for row in dial]
    rows[3][8 if i < 2 else 9] = 'q'
    rows[2][col] = 'p'
    rows[5][10] = 'o' if i == 4 else 'r' if i == 3 else 'c'
    for x in range(7, 7 + i):
        rows[5][x] = 'o' if i == 4 else 's' if i == 3 else 'i'
    sprite(name, '\n'.join(map(''.join, rows)))
    overrides.append({"predicate":{"warstuff:signal": (i+1)/5}, "model":"warstuff:item/"+name})
sprite("metal_detector", '\n'.join(dial), overrides=overrides)

for opened in (False, True):
    name = 'convoy_cache' + ('_opened' if opened else '')
    lock = "##212##3663##212" if opened else "##212##bcd3##212"
    side = [
        "1gghghggghgghgg1","1ffghgfgfggfgff1","1eeeeeeeeeeeeee1",
        "0000000000000000", lock, "1gg21ff2112ff3g1",
        "1fg21fgeeeegf2f1","1fg21ggggfgff2f1","1fh21ggggggfg2g1",
        "1fg21gcbbbcgf2g1","1fg21ggghgggf2f1","1fg21fgffgfgf2f1",
        "1fg21fffffgff2f1","1ff21eeefeeef2f1","1332111111111231","0000000000000000"]
    top = ["0111111111111110","1hggggggggggggh1","1g433333333333g1"]
    top += ["1g3" + ("0000000000" if opened else ("gcbbbbbccg" if i in (4,5) else "ggfggfggfg")) + "2f1" for i in range(10)]
    top += ["1f222222222222f1","1fffff1221fffff1","0111111111111110"]
    for suffix, rows in (("",side),("_top",top)):
        emit(ASSETS / f'textures/block/{name}{suffix}.png', png(rows))
    tex = "warstuff:block/"+name
    write('models/block/'+name+'.json',{"parent":"minecraft:block/cube_bottom_top","textures":{
        "side":tex, "bottom":"warstuff:block/convoy_cache", "top":tex+"_top"}})
write("blockstates/convoy_cache.json", {"variants":{
    "open=false":{"model":"warstuff:block/convoy_cache"},
    "open=true":{"model":"warstuff:block/convoy_cache_opened"}}})
