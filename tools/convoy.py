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

    def box(x, y, z, w, h, depth, color, pivot=None):
        c = colors.index(color)
        u, v = c % 16, c // 16
        face = {"texture": "#metal", "uv": [u+.2, v+.2, u+.8, v+.8]}
        part = {"from": [round(n, 3) for n in (x, y, z)],
                "to": [round(n, 3) for n in (x+w, y+h, z+depth)],
                "faces": {d: face for d in "south north east west up down".split()}}
        if pivot:
            part["rotation"] = {"origin": pivot, "axis": "x", "angle": 22.5}
        parts.append(part)

    # The hub is pinned to the end of the shaft. Tilt the entire search head
    # together so the rim sits level when the detector points at the ground.
    hub = [8, 4, -7.5]

    def coil(x, z, w, length, color, y=3.35, height=1.3):
        radius = .88
        box(8+x*radius, y, -7.5+z*radius, w*radius, height, length*radius, color, hub)

    # Stepped, open ring. Adjacent segments share an edge, never a surface.
    for z in (-8, 6.5):
        coil(-3.5, z, 7, 1.5, '0')
        coil(-1.5, z, 3, 1.5, 'c', 4.65, .16)
    for sign in (-1, 1):
        def edge(offset, z, w, length, color):
            coil(offset if sign > 0 else -offset-w, z, w, length, color)
        edge(6.5, -3.5, 1.5, 7, '1')
        for z in (-7, 5.5):
            edge(3.5, z, 2, 1.5, '1')
        for z in (-5.5, 3.5):
            edge(5, z, 2, 2, '0')
        # Raised wear strips on the two lateral skids.
        coil(6.5 if sign > 0 else -8, -2, 1.5, 4, '3', 4.65, .18)
    coil(-.58, -6.5, 1.16, 13, '2', 3.55, .8)
    coil(-6.5, -.72, 13, 1.44, '1', 3.50, .96)
    coil(-1.6, -1.35, 3.2, 2.7, 'e', 3.45, 1.48)
    box(6.8, 4.1, -8.55, 2.4, 2.7, 2.1, '1')
    box(6.45, 5, -8.15, 3.1, 1.1, 1.1, '5')

    # Two telescopic tubes, clamp and cable clips.
    box(7.35, 5.45, -6.45, 1.3, 1.3, 7.45, '5')
    box(7.15, 5.25, 1, 1.7, 1.7, 8.4, 'g')
    for z in (-6.45, -3.5, 3.6, 6.7):
        box(7.02, 5.12, z, 1.96, 1.96, .6, '0')
    box(6.86, 4.96, .1, 2.28, 2.28, 1.45, '1')
    box(6.84, 4.94, .53, 2.32, 2.32, .5, 'c')
    box(8.91, 5.88, -7.6, .35, .45, 13.25, '#')
    box(8.86, 5.9, 5.4, .44, 4, .46, '#')

    # Rubber handgrip and the U-shaped padded forearm rest.
    box(7, 6.95, 7, 2, 4.2, 2, '0')
    for y in (7.35, 8.35, 9.35):
        box(6.92, y, 6.92, 2.16, .48, 2.16, '2')
    # The rest is behind the wrist in first person. Omit the rear assembly
    # there so the player's own forearm can occupy that space.
    cuff_start = len(parts)
    box(7.15, 5.25, 9.4, 1.7, 1.7, 6.1, 'g')
    box(7.02, 5.12, 10.4, 1.96, 1.96, .6, '0')
    box(4.8, 5.35, 13.6, 6.4, 1.8, 4.3, 'e')
    box(5, 7.15, 13.6, 6, .45, 4.3, '1')
    for x in (4, 11.2):
        box(x, 5.9, 13.6, .8, 4.25, 4.3, 'f')
        box(x-.06, 9.4, 13.54, .92, .85, 4.42, '2')

    cuff_end = len(parts)

    # Compact olive instrument housing with rubber bezel, tick marks and
    # independent LEDs. The needle moves in all five powered states.
    box(6.85, 9.45, 5.1, 2.3, 1.55, 3.2, 'e')
    panel_start = len(parts)
    box(4.85, 10, 6.45, 6.3, 4.1, 2.8, 'f')
    for y in (10.85, 11.6, 12.35):
        box(6.55, y, 6.31, 2.9, .32, .14, 'e')
    for x in (5.18, 10.42):
        box(x, 13.25, 6.29, .4, .4, .16, '3')
    box(5, 10.16, 9.25, 6, 3.78, .2, 'g')
    box(5.24, 11.05, 9.45, 5.52, 2.72, .15, '0')
    box(5.46, 11.25, 9.6, 5.08, 2.3, .08, 'C' if level < 0 else 'E')
    for i in range(7):
        box(5.68+i*.73, 12.98, 9.68, .27, .52 if i%2 == 0 else .32, .06, 'r' if i >= 5 else '1')
    for i in range(5):
        x = 8 + (max(level, 0)-2)*.92*i/4
        box(x-.24, 11.46+i*.31, 9.68, .48, .31, .16, 'q' if level < 3 else 'r')
    box(7.45, 11.25, 9.68, 1.1, .48, .29, '1')
    for i in range(4):
        box(5.4+i*.92, 10.38, 9.45, .75, .47, .18,
            ('o' if level == 4 else 's' if level == 3 else 'i') if i < level else '0')
    box(9.74, 10.3, 9.45, .82, .64, .24, 'o' if level == 4 else 'a')

    shaft_yaw = 20
    display = {}
    for hand in ('lefthand', 'righthand'):
        display['firstperson_'+hand] = dict(rotation=[11, shaft_yaw, 0], translation=[0, .18, -1.05], scale=[.55]*3)
        display['thirdperson_'+hand] = dict(rotation=[55, 0, 0], translation=[0, 0, 0], scale=[.91]*3)
    display['ground'] = dict(scale=[.34]*3)
    display['fixed'] = dict(rotation=[0, 65, 0], scale=[.48]*3)
    tex = {"metal":art,"particle":art}
    # Keep the dial facing 5 degrees inward regardless of the shaft yaw.
    # A child transform supports angles outside vanilla's 22.5 degree steps.
    def close_view(side):
        swivel = {"origin": "center", "rotation": [0, -side * (shaft_yaw + 5), 0]}
        return {"loader": "neoforge:composite", "textures": tex, "display": display,
                "children": {
                    "shaft": {"textures": tex, "elements": parts[:cuff_start] + parts[cuff_end:panel_start]},
                    "dial": {"textures": tex, "transform": swivel, "elements": parts[panel_start:]}}}

    return {"loader": "neoforge:separate_transforms", "gui_light": "front", "textures": tex,
            "base": {"textures": tex, "display": display, "elements": parts},
            "display": display, "perspectives": {
                "firstperson_righthand": close_view(1), "firstperson_lefthand": close_view(-1),
                "gui": {"parent": "minecraft:item/generated", "textures": icon["textures"]}}}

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
