"""Generate the radio tower console, its repair stages and four orientations."""
import json
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/warstuff"
BASE = "warstuff:block/radio_station"


def build():
    textures = {
        "particle": "warstuff:block/wcarbonwallinggray",
        "case": "warstuff:block/wcarbonwallinggreen",
        "steel": "warstuff:block/wreinforcediron",
        "dark": "minecraft:block/black_concrete",
        "edge": "minecraft:block/gray_concrete",
        "dial": "minecraft:block/iron_block",
        "cable": "minecraft:block/copper_block",
        "bridge": "minecraft:block/black_concrete",
        "lamp": "minecraft:block/red_concrete",
        "scope": "minecraft:block/black_concrete",
        "signal": "minecraft:block/gray_concrete",
    }
    elements = []

    def box(x, y, z, w, h, depth, key):
        faces = {f: {"texture": "#" + key} for f in ("up", "down", "north", "south", "west", "east")}
        elements.append({"from": [x, y, z], "to": [x + w, y + h, z + depth], "faces": faces})

    # Steel chassis, raised faceplate, recessed scope and four signal bars.
    box(0, 0, 2, 16, 16, 14, "case")
    box(0, 0, 1, 16, 1, 1, "steel")
    box(0, 15, 1, 16, 1, 1, "steel")
    box(0, 1, 1, 1, 14, 1, "steel")
    box(15, 1, 1, 1, 14, 1, "steel")
    box(5, 7, 1, 9, 7, 1, "dark")
    box(5.5, 7.5, .75, 8, 6, .25, "scope")
    for i in range(4):
        box(11.25 - 1.5 * i, 8.5, .5, 1, 1 + i, .25, "signal")
    box(2, 12, .5, 2, 2, 1.5, "lamp")
    for y in (8, 4):
        box(1.5, y - .5, .5, 3, 3, 1.5, "dark")
        box(2, y, 0, 2, 2, .5, "dial")
    # A broken copper link and a bank of ventilation slits.
    box(8, 2, 1, 6, 4, 1, "dark")
    box(8.5, 3, .5, 1.5, 2, .5, "cable")
    box(12, 3, .5, 1.5, 2, .5, "cable")
    box(10, 3.5, .5, 2, 1, .5, "bridge")
    for y in (2, 3.5, 5):
        box(5.25, y, 1, 2, .75, 1, "edge")
    models = {
        "": {"textures": textures, "elements": elements},
        "_wired": {"parent": BASE, "textures": {"bridge": "#cable", "lamp": "minecraft:block/orange_concrete"}},
        "_online": {"parent": BASE + "_wired", "textures": {
            "signal": "minecraft:block/lime_concrete", "scope": "minecraft:block/green_terracotta",
            "lamp": "minecraft:block/sea_lantern"}},
    }
    states = {}
    for index, (suffix, model) in enumerate(models.items()):
        path = ASSETS / f"models/block/radio_station{suffix}.json"
        content = json.dumps(model, indent=2)
        if "elements" in model:
            rows = ",\n    ".join(json.dumps(e, separators=(",", ":")) for e in elements)
            content = content.split('  "elements":')[0] + '  "elements": [\n    ' + rows + '\n  ]\n}'
        path.write_text(content + "\n", encoding="utf8", newline="\n")
        for i, facing in enumerate(("north", "east", "south", "west")):
            states[f"facing={facing},stage={index}"] = {"model": BASE + suffix, "y": 90 * i}
    (ASSETS / "blockstates/radio_station.json").write_text(
        json.dumps({"variants": states}, indent=2) + "\n", encoding="utf8", newline="\n")


if __name__ == "__main__":
    build()
