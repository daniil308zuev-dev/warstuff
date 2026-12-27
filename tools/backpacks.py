"""Field packs. One model for the ground, the item and the player's back."""
import json
from equipment import ASSETS, emit, png, transform

CAMO = {
    "forest": ("394133", "525d3f", "687849", "92975b", "343831", "555941", "858561"),
    "desert": ("765437", "a57b4e", "c39d6a", "e0c28e", "544132", "88664a", "bb9767"),
    "snow": ("57636b", "87979e", "bac5c1", "e5e9de", "414c54", "66757c", "9facae"),
}

# Cloth, webbing and trim share an atlas with the embroidered insignia and hardware.
CLOTH = [
    "bbcccaaabbccddcc", "bbccaabbbccdddcc", "cccaabddbcbbccca",
    "cacbbbddbccbbbaa", "aabcccbbbcccaaab", "bbcccaabbddbaabb",
    "bcccaabccdcbabdd", "dccbbacccaabbbdd", "ddcbbbccaaabccbb",
    "cccddbaabbbbccca", "bbdddbaabbccccaa", "abbccccbbccaaabb",
    "aabbcccaaddbbccc", "bbbbaabaadddcccb", "ccbbbbbccbbccaaa",
    "baaccbbddbbbaabb",
]
SWATCH = "abcdefgk0123oywihjlm"
PAL = dict(k="191d20", **dict(zip("0123oyw", ("292e2e", "404541", "79817a", "b6c4bc",
                                                 "cd692b", "ffb844", "ffde85"))))
PAL.update(i="3d482f", h="788844", j="a3ad65", l="424d5b", m="899eab")

# One pixel per GUI unit. Keep the outline, chevron and paired pouches legible
# without sampling the 3D straps and seams at hotbar resolution.
ICON = [
    "......kkkk......",
    ".....k3111k.....",
    "...kkkkkkkkkk...",
    "..kdcccccccbbk..",
    "..kcckkkkkkcbk..",
    "..kcbkkyykkbbk..",
    "..kcbkykkykbbk..",
    ".kkcbkkkkkkbak..",
    "k3kccccccbbbak..",
    "khkaaaaaaaaabkk.",
    "kjkdccckdccckcbk",
    "khkcbcbkcbcbkbak",
    "kbkbk3kbk3kbkbak",
    "kakbbbbaabbbkaak",
    ".kkaaaaaaaaakkk.",
    "...kkkkkkkkk....",
]

# Pixel coordinates in the 32 x 32 texture. Artwork is shared by the three colours.
TILES = {
    "rank": (16, 0, [
        "11111111111111",
        "100000ww000001",
        "1000wwyyww0001",
        "10wwyy00yyww01",
        "10yy000000yy01",
        "100000yy000001",
        "1000yyooyy0001",
        "10yyoo00ooyy01",
        "10oo000000oo01",
        "11111111111111",
    ]),
    "webbing": (16, 10, [
        "eggggeggggegggge",
        "effffeffffeffffe",
        "eeeeeeeeeeeeeeee",
    ]),
    "clasp": (16, 14, [
        "011110",
        "2kkkk2",
        "2k11k2",
        "033330",
        "kkkkkk",
    ]),
    "binding": (23, 14, [
        "geffefgg", "feffefgf", "eeffeeef",
    ]),
    "bottle": (16, 20, [
        "ijjjhhhi", "ijhhhhhi", "ihhhhhhi", "ihhhhhhi", "ihhhhhhi",
        "ihhhhihi", "ihhhhhhi", "iihiiihi",
    ]),
    "lid": (25, 20, [
        "333mmm", "mlmlml", "ll0l00",
    ]),
}


def atlas():
    rows = [list(row * 2) for row in CLOTH * 2]
    used = set()
    for u, v, tile in TILES.values():
        assert 16 <= u and u+len(tile[0]) <= 32 and 0 <= v and v+len(tile) <= 31
        for i, row in enumerate(tile):
            assert len(row) == len(tile[0])
            pixels = {(u+j, v+i) for j in range(len(row))}
            assert used.isdisjoint(pixels)
            used.update(pixels)
            rows[v+i][u:u+len(row)] = row
    rows[-1][:len(SWATCH)] = SWATCH
    return ["".join(row) for row in rows]


def geometry():
    parts = []

    def box(x, y, z, X, Y, Z, tint="cloth", **panels):
        faces = {}
        for face in ("north", "south", "east", "west", "up", "down"):
            material = panels.get(face, tint)
            if material == "cloth":
                uv = ((x, 16-Y, X, 16-y) if face in ("north", "south") else
                      (z, 16-Y, Z, 16-y) if face in ("east", "west") else (x, z, X, Z))
            elif material in TILES:
                u, v, tile = TILES[material]
                uv = (u, v, u+len(tile[0]), v+len(tile))
            else:
                i = SWATCH.index(material)
                uv = (i+.2, 31.2, i+.8, 31.8)
            faces[face] = {"texture": "#fabric", "uv": [round(p/2, 3) for p in uv]}
        parts.append({"from": [x,y,z], "to": [round(p, 3) for p in (X,Y,Z)], "faces": faces})

    # Narrow padded frame with a reinforced boot, shoulder yoke and grab loop.
    box(3.6,0,5.4, 12.4,.95,12.65, "e")
    box(3.6,.95,5.4, 12.4,13.45,12.65)
    box(4,13.45,5.8, 12,14.2,12.35)
    box(4.6,14.2,6.4, 11.4,14.55,11.85, "f")
    for x in (6,9.25):
        box(x,14.55,9.3, x+.75,15.25,10.35, "0")
    box(6,15.25,9.3, 10,15.85,10.35, "1")
    box(4,.7,12.65, 12,13,12.74, "e")
    for x in (4.2,10.1):
        box(x,1.1,12.74, x+1.7,13.4,13, "0")
        box(x+.15,5.5,13, x+1.55,12.9,13.1, "f")
        box(x,4.5,13, x+1.7,5.1,13.1, "2")

    # Main zipper and compression bands wrap around both side walls.
    box(3.48,1.2,8, 12.52,13.55,8.45, "0")
    box(3.93,13.55,8, 12.07,14.29,8.45, "0")
    box(4.55,14.29,8, 11.45,14.64,8.45, "0")
    for y in (9,11.55):
        box(3.36,y,5.28, 12.64,y+.92,12, "e", east="binding", west="binding")
        for x in (3.18,12.64):
            box(x,y-.16,6.28, x+.18,y+1.08,7.6, "0", east="clasp", west="clasp")

    # Upper admin pocket, sewn chevrons and three raised rows of MOLLE loops.
    box(3.97,6.2,4.2, 12.03,12.9,5.4)
    box(4.27,12.9,4.52, 11.73,13.38,5.4, "e")
    box(3.9,12.36,4.12, 12.1,12.65,5.35, "0")
    box(4.45,11.53,3.92, 4.83,12.54,4.12, "3")
    box(5.54,9.76,4, 10.46,12,4.2, "k")
    box(5.75,9.91,3.89, 10.25,11.85,4, "0", north="rank")
    for y in (6.35,7.5,8.65):
        box(4.12,y,3.94, 11.88,y+.82,4.2, "e", north="webbing", up="g")

    # Twin bellows pouches with individual flaps, retaining straps and buckles.
    for x in (4,8.2):
        box(x,1.18,3.35, x+3.8,6.13,5.4)
        box(x,.62,3.35, x+3.8,1.18,5.4, "e")
        box(x,4.16,3.1, x+3.8,4.55,3.35, "e")
        box(x,4.55,3.1, x+3.8,6.13,3.35)
        box(x,6.13,3.1, x+3.8,6.3,4.2, "g")
        box(x+1.36,1.3,3.07, x+2.44,4.16,3.35, "f")
        box(x+1.36,4.16,2.96, x+2.44,6.28,3.1, "e")
        box(x+1,3.17,2.8, x+2.8,4.72,3.07, "k", north="clasp")

    # Utility pouch on the right. The pull tab is visible in profile.
    box(1.8,1.55,6, 3.6,8.25,11.5)
    box(1.72,.82,5.96, 3.6,1.55,11.55, "e")
    box(1.68,7.45,5.88, 3.55,7.83,11.58, "0")
    box(1.6,6.48,6.48, 1.8,7.66,6.88, "3")
    for y in (2.1,4.7):
        box(1.6,y,5.85, 3.55,y+.92,11.6, "e", west="webbing", up="g")

    # WarStuff canteen: olive bottle, brass collar, ribbed cap and canvas cradle.
    box(12.4,4.42,6.3, 14.89,6.52,10.68, "h", east="bottle", north="bottle")
    box(12.56,6.52,6.64, 14.72,7.17,10.34, "h", up="j")
    box(12.83,7.17,7.13, 14.46,7.68,9.85, "j")
    box(13.05,7.68,7.77, 14.24,8.09,9.21, "y")
    box(12.89,8.09,7.62, 14.4,8.97,9.36, "l", east="lid", north="lid", south="lid", up="m")
    box(12.4,.88,6.06, 15,1.56,10.92, "e")
    box(12.4,1.56,6.06, 15,3.55,10.92)
    box(12.4,3.55,5.96, 15.06,4.42,11.02, "e", east="binding", north="binding", up="g")
    box(15,1.18,7.92, 15.12,4.15,9.06, "0")
    box(15.12,3.28,7.78, 15.25,4.52,9.2, "k", east="clasp")
    return parts


def build():
    def write(name, data):
        emit(ASSETS / name, (json.dumps(data, separators=(",", ":")).replace('{"from"', '\n    {"from"')+'\n').encode())

    emit(ASSETS / "textures/entity/backpack_straps.png", png(
        ["0101001101001101"]*5 + ["0101011010101001"]*4 + ["0101000010101001", "0101022010101001"]
        + ["0101000010101001"] + ["0101011010101001"]*4, PAL))
    for color, shades in CAMO.items():
        name = color + "_backpack"
        ref = "warstuff:block/" + name
        emit(ASSETS / f"textures/block/{name}.png", png(atlas(), {**PAL, **dict(zip("abcdefg", shades))}))
        write(f"blockstates/{name}.json", {"variants": {
            "facing="+direction: dict(model=ref, y=i*90)
            for i, direction in enumerate(("north","east","south","west"))}})
        block = dict(textures=dict(particle=ref, fabric=ref))
        if color == "forest":
            block["elements"] = geometry()
        else:
            block["parent"] = "warstuff:block/forest_backpack"
        write(f"models/block/{name}.json", block)
        sprite = "warstuff:item/" + name
        emit(ASSETS / f"textures/item/{name}.png", png(ICON, {**PAL, **dict(zip("abcdefg", shades))}))
        display = dict(ground=transform([0,0,0], [0,3,0], .46),
                       fixed=transform([0,0,0], [0,0,0], .85))
        for hand in ("lefthand", "righthand"):
            display["firstperson_"+hand] = transform([6,164,-7], [-2.45,-4.05,.75], .47)
            display["thirdperson_"+hand] = transform([77,0,0], [.45,-2.0,-2.55], .445)
        gui = dict(parent="minecraft:item/generated", textures=dict(layer0=sprite))
        write(f"models/item/{name}.json", dict(
            loader="neoforge:separate_transforms", gui_light="front",
            textures=dict(layer0=sprite, particle=ref), display=display,
            base=dict(parent=ref, display=display), perspectives=dict(gui=gui)))


if __name__ == "__main__":
    build()
