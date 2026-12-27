"""Field packs. One model for the ground, the item and the player's back."""
import json
from equipment import ASSETS, emit, png, transform

CAMO = {
    "forest": ("394133", "525d3f", "687849", "92975b", "343831", "555941", "858561"),
    "desert": ("765437", "a57b4e", "c39d6a", "e0c28e", "544132", "88664a", "bb9767"),
    "snow": ("57636b", "87979e", "bac5c1", "e5e9de", "414c54", "66757c", "9facae"),
}

# The bottom row is a swatch strip for trims, straps, buckles and the ID patch.
CLOTH = [
    "bbcccaaabbccddcc", "bbccaabbbccdddcc", "cccaabddbcbbccca",
    "cacbbbddbccbbbaa", "aabcccbbbcccaaab", "bbcccaabbddbaabb",
    "bcccaabccdcbabdd", "dccbbacccaabbbdd", "ddcbbbccaaabccbb",
    "cccddbaabbbbccca", "bbdddbaabbccccaa", "abbccccbbccaaabb",
    "aabbcccaaddbbccc", "bbbbaabaadddcccb", "ccbbbbbccbbccaaa",
    "abcdefg0123oywkk",
]
PAL = dict(k="1d2223", **dict(zip("0123oyw", ("292e2e", "404541", "79817a", "b2b6a0",
                                                 "b95d26", "ecac45", "e4dbb0"))))


def geometry():
    parts = []

    def box(x, y, z, X, Y, Z, tint="cloth"):
        faces = {}
        for face in ("north", "south", "east", "west", "up", "down"):
            if tint == "cloth":
                u, v, w, h = ((x, 15-Y, X, 15-y) if face in ("north", "south") else
                              (z, 15-Y, Z, 15-y) if face in ("east", "west") else (x, z, X, Z))
                uv = [u, v, w, h]
            else:
                i = CLOTH[-1].index(tint)
                uv = [i+.2, 15.2, i+.8, 15.8]
            faces[face] = {"texture": "#fabric", "uv": uv}
        parts.append({"from": [x,y,z], "to": [X,Y,Z], "faces": faces})

    # Padded base and back panel, canvas body, overhanging storm flap.
    box(3,0,5, 13,1,12.6, "e")
    box(3,1,5, 13,11.5,12.6)
    box(3.4,.6,12.6, 12.6,11,12.72, "e")
    for x in (4.15,10.15):
        box(x,1.1,12.72, x+1.7,11.4,12.96, "0")
        box(x+.15,5.5,12.96, x+1.55,11,13, "f")
        box(x,4.5,12.96, x+1.7,5.1,13, "2")
    box(2.8,8.25,4.6, 13.2,8.65,12.65, "e")
    box(2.8,8.65,4.6, 13.2,11.6,12.65)
    box(3.35,11.6,5, 12.65,12,12.2, "f")
    # Two gusseted side pockets.
    for x in (1,13):
        box(x,.8,6, x+2,6.6,11.6)
        box(x,.55,6, x+2,1.1,11.6, "e")
        box(x-.1,5.5,5.85, x+2.1,6,11.75, "e")
        box(x-.1,6,5.85, x+2.1,6.95,11.75, "g")
        box(x+.55,4.6,5.62, x+1.45,6.8,6, "0")
    # Relief on the zipped front pouch and two webbing loops.
    box(3.6,1,3.12, 12.4,5.65,5)
    box(3.6,5.65,3.12, 12.4,6,5, "k")
    box(3.6,6,3.12, 12.4,6.65,5, "g")
    box(4,4.96,2.96, 4.45,5.87,3.16, "3")
    for y in (2,3.6):
        box(4,y,2.98, 12,y+.72,3.12, "e")
        for x in (4.2,6.95,9.7):
            box(x,y+.1,2.91, x+2.1,y+.72,2.98, "f")
    # Buckles and cloth recognition tab.
    for x in (4,10.8):
        box(x,6.7,4.26, x+1.2,11.6,5, "e")
        box(x-.22,7.27,4.07, x+1.42,8.52,4.35, "0")
        box(x,7.54,4, x+1.2,7.98,4.07, "2")
    box(6.1,9.05,4.39, 9.9,10.86,4.6, "e")
    box(6.35,9.3,4.32, 9.65,10.58,4.39, "w")
    box(6.35,9.3,4.26, 7.15,10.58,4.32, "o")
    box(7.55,9.6,4.26, 9.46,9.98,4.32, "1")
    # Rolled sleeping mat with stepped ends and two compression straps.
    for x, width, fabric, edge in ((2,12,"f","g"), (4,1.2,"0","1"), (10.8,1.2,"0","1")):
        pad = 0 if width == 12 else .14
        box(x,12-pad,6.2-pad, x+width,15+pad,10.2+pad, fabric)
        box(x,12.55-pad,5.65-pad, x+width,14.45+pad,6.2-pad, edge)
        box(x,12.55-pad,10.2+pad, x+width,14.45+pad,10.75+pad, fabric)
    for x in (1.89,14):
        box(x,12.5,6.75, x+.11,14.5,9.65, "e")
        box(x-.03,13.1,7.32, x+.14,13.9,9.12, "g")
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
        emit(ASSETS / f"textures/block/{name}.png", png(CLOTH, {**PAL, **dict(zip("abcdefg", shades))}))
        write(f"blockstates/{name}.json", {"variants": {
            "facing="+direction: dict(model=ref, y=i*90)
            for i, direction in enumerate(("north","east","south","west"))}})
        block = dict(textures=dict(particle=ref, fabric=ref))
        if color == "forest":
            block["elements"] = geometry()
        else:
            block["parent"] = "warstuff:block/forest_backpack"
        write(f"models/block/{name}.json", block)
        display = dict(gui=transform([22,148,0], [0,.4,0], .86),
                       ground=transform([0,0,0], [0,3,0], .46),
                       fixed=transform([0,0,0], [0,0,0], .85))
        for hand in ("lefthand", "righthand"):
            display["thirdperson_"+hand] = transform([65,0,0], [0,-2,1], .56)
        write(f"models/item/{name}.json", dict(parent=ref, display=display))


if __name__ == "__main__":
    build()
