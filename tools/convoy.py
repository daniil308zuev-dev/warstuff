"""Pixel art, 3D equipment models and buried cache relief models for convoy gear. Run with --test to compare."""
import json
from equipment import ASSETS, png, emit
from patterns import PALETTE, smooth

COLORS = list(PALETTE)
ART_TEX = 'warstuff:item/detector_metal'


def write(path, obj):
    emit(ASSETS / path, (json.dumps(obj, indent=2) + '\n').encode())


def make_box(parts, x, y, z, w, h, depth, color, rot=None):
    c = COLORS.index(color)
    u, v = c % 16, c // 16
    face = {"texture": "#metal", "uv": [u + .2, v + .2, u + .8, v + .8]}
    part = {
        "from": [round(n, 3) for n in (x, y, z)],
        "to": [round(n, 3) for n in (x + w, y + h, z + depth)],
        "faces": {d: face for d in ("south", "north", "east", "west", "up", "down")},
    }
    if rot:
        part["rotation"] = rot
    parts.append(part)


def validate_no_overlap(name, parts):
    """Ensure axis-aligned boxes do not share overlapping coplanar faces (prevents z-fighting)."""
    aligned = [p for p in parts if "rotation" not in p]
    for i in range(len(aligned)):
        a = aligned[i]
        for j in range(i + 1, len(aligned)):
            b = aligned[j]
            for axis in range(3):
                for end in ("from", "to"):
                    if abs(a[end][axis] - b[end][axis]) < 1e-4:
                        overlaps = all(
                            max(a["from"][k], b["from"][k]) < min(a["to"][k], b["to"][k]) - 1e-4
                            for k in range(3) if k != axis
                        )
                        assert not overlaps, f"{name}: coplanar {end}[{axis}] overlap between {i} and {j}: {a} vs {b}"


def ensure_palette_atlas():
    grid = ''.join(COLORS).ljust(256, '0')
    emit(ASSETS / "textures/item/detector_metal.png", png([grid[i:i + 16] for i in range(0, 256, 16)]))


def separate_3d(icon_name, parts, display, validate=True):
    if validate:
        validate_no_overlap(icon_name, parts)
    icon_tex = "warstuff:item/" + icon_name
    tex = {"metal": ART_TEX, "particle": icon_tex}
    return {
        "loader": "neoforge:separate_transforms",
        "gui_light": "front",
        "textures": {"layer0": icon_tex, "particle": icon_tex},
        "base": {"textures": tex, "display": display, "elements": parts, "render_type": "minecraft:solid"},
        "display": display,
        "perspectives": {
            "gui": {"parent": "minecraft:item/generated", "textures": {"layer0": icon_tex}},
        },
    }


def entrenching_tool_3d(icon_name):
    """Full 3D military folding entrenching shovel (D-handle, hardwood shaft, locking collar, cupped steel spade)."""
    parts = []
    b = lambda x, y, z, w, h, d, c: make_box(parts, x, y, z, w, h, d, c)

    # Rubberized D-grip crossbar & tubular steel handle frame (y 0.4..5.2).
    b(6.2, 0.4, 7.25, 3.6, 1.25, 1.5, '0')
    b(5.4, 0.55, 7.4, 0.8, 0.95, 1.2, '3')
    b(9.8, 0.55, 7.4, 0.8, 0.95, 1.2, '3')
    b(5.4, 1.5, 7.4, 0.95, 2.5, 1.2, '4')
    b(9.65, 1.5, 7.4, 0.95, 2.5, 1.2, '4')
    b(5.4, 4.0, 7.25, 5.2, 0.95, 1.5, '3')

    # Turned ash-wood military shaft (player grips y 6..9).
    b(7.2, 4.95, 7.2, 1.6, 6.25, 1.6, 'w')
    b(7.1, 6.3, 7.1, 1.8, 0.45, 1.8, 'x')
    b(7.1, 8.9, 7.1, 1.8, 0.45, 1.8, 'x')

    # Folding steel lock collar, knurled nut & hinge bolt (y 11.2..13.2).
    b(6.9, 11.2, 6.9, 2.2, 0.55, 2.2, '1')
    b(6.72, 11.75, 6.72, 2.56, 0.65, 2.56, '5')
    b(6.9, 12.4, 6.9, 2.2, 0.85, 2.2, '2')
    b(6.15, 12.55, 7.55, 0.75, 0.55, 0.9, '6')
    b(9.1, 12.55, 7.55, 0.75, 0.55, 0.9, '6')

    # Stamped olive-drab steel spade blade with boot-steps, center spine rib, cupped sides & sharpened point!
    b(7.1, 13.25, 7.15, 1.8, 1.2, 1.7, 'e')
    # Folded boot-step shoulders on top of spade.
    b(4.3, 13.65, 7.55, 2.8, 0.8, 1.25, 'e')
    b(8.9, 13.65, 7.55, 2.8, 0.8, 1.25, 'e')
    # Raised central stiffening rib running down the middle of the spade.
    b(7.2, 14.45, 7.25, 1.6, 4.0, 1.35, 'g')
    # Left & right spade plate wings + upturned cupped side flanges.
    b(4.8, 14.45, 7.6, 2.4, 4.0, 0.7, 'f')
    b(8.8, 14.45, 7.6, 2.4, 4.0, 0.7, 'f')
    b(4.2, 14.45, 7.3, 0.6, 3.8, 0.9, 'e')
    b(11.2, 14.45, 7.3, 0.6, 3.8, 0.9, 'e')
    # Serrated root-saw notches along left steel edge.
    for sy in (14.8, 15.85, 16.9):
        b(3.82, sy, 7.45, 0.38, 0.55, 0.55, '6')
    # Honed bright-steel pentagonal digging edge taper (y 18.45..20.85).
    b(4.8, 18.45, 7.65, 6.4, 0.75, 0.55, '5')
    b(5.55, 19.2, 7.7, 4.9, 0.65, 0.45, '6')
    b(6.4, 19.85, 7.73, 3.2, 0.55, 0.38, '7')
    b(7.25, 20.4, 7.76, 1.5, 0.45, 0.32, '7')

    display = {
        "firstperson_righthand": {"rotation": [-18, 14, 4], "translation": [-0.35, 2.45, -1.15], "scale": [0.60, 0.60, 0.60]},
        "firstperson_lefthand": {"rotation": [-18, 14, 4], "translation": [-0.35, 2.45, -1.15], "scale": [0.60, 0.60, 0.60]},
        "thirdperson_righthand": {"rotation": [12, 0, 0], "translation": [0.0, 2.2, 1.3], "scale": [0.78, 0.78, 0.78]},
        "thirdperson_lefthand": {"rotation": [12, 0, 0], "translation": [0.0, 2.2, 1.3], "scale": [0.78, 0.78, 0.78]},
        "ground": {"rotation": [90, 0, 28], "translation": [0.0, 1.2, 0.0], "scale": [0.52, 0.52, 0.52]},
        "fixed": {"rotation": [0, 0, -45], "translation": [0.0, -0.5, 0.0], "scale": [0.72, 0.72, 0.72]},
    }
    return separate_3d(icon_name, parts, display)


def convoy_log_3d(icon_name):
    """Full 3D military field journal (front embossed cover on +Z facing player, spine ribs, recessed pages & pencil)."""
    parts = []
    b = lambda x, y, z, w, h, d, c: make_box(parts, x, y, z, w, h, d, c)

    # Binding spine on left edge + 3 raised stitched spine bands.
    b(3.75, 2.8, 7.05, 0.65, 10.2, 1.9, 'u')
    for sy in (4.3, 7.6, 10.9):
        b(3.55, sy, 6.95, 0.2, 0.6, 2.1, '#')

    # Back cover (-Z) & front weathered field-brown cover (+Z facing the player in first-person!).
    b(4.4, 2.8, 6.95, 7.4, 10.2, 0.5, 'v')
    b(4.4, 2.8, 8.55, 7.4, 10.2, 0.5, 'w')

    # Brass corner reinforcements on front cover (+Z).
    b(10.8, 12.0, 9.05, 1.0, 1.0, 0.17, 'c')
    b(10.8, 2.8, 9.05, 1.0, 1.0, 0.17, 'c')

    # Embossed parchment title label + red tactical bar on front cover (+Z).
    b(5.4, 8.2, 9.05, 5.2, 3.2, 0.19, 'D')
    b(5.7, 10.45, 9.24, 4.6, 0.45, 0.12, 'r')
    b(5.7, 9.6, 9.24, 3.8, 0.35, 0.12, '1')
    b(5.7, 8.85, 9.24, 4.3, 0.35, 0.12, '2')

    # Leather clasp strap wrapping around right side + brass snap stud on front (+Z).
    b(9.6, 6.7, 6.75, 2.2, 0.95, 0.2, 'u')
    b(11.8, 6.7, 6.75, 0.25, 0.95, 2.5, 'u')
    b(9.6, 6.7, 9.05, 2.2, 0.95, 0.2, 'u')
    b(9.85, 6.92, 9.25, 0.5, 0.5, 0.19, 'c')

    # Recessed thick stacked cream parchment pages (visible between covers on top, bottom, right!).
    b(4.4, 3.15, 7.45, 7.05, 9.5, 0.36, 'D')
    b(4.4, 3.15, 7.81, 7.0, 9.5, 0.38, 'C')
    b(4.4, 3.15, 8.19, 7.05, 9.5, 0.36, 'E')

    # Hanging red cloth bookmark ribbon below bottom page edge.
    b(8.6, 1.45, 7.85, 0.9, 1.7, 0.28, 'r')
    b(8.8, 1.05, 7.85, 0.5, 0.4, 0.28, 'p')

    # Wooden field pencil clipped vertically beside the journal clasp!
    b(12.05, 4.1, 7.62, 0.68, 6.8, 0.76, 'b')
    b(12.05, 10.9, 7.62, 0.68, 0.65, 0.76, '5')
    b(12.05, 11.55, 7.62, 0.68, 0.65, 0.76, 'p')
    b(12.14, 3.45, 7.72, 0.5, 0.65, 0.56, 'D')
    b(12.24, 3.0, 7.82, 0.3, 0.45, 0.36, '0')

    display = {
        "firstperson_righthand": {"rotation": [-16, -22, 6], "translation": [-0.76, 2.28, -0.20], "scale": [0.47, 0.47, 0.47]},
        "firstperson_lefthand": {"rotation": [-16, -22, 6], "translation": [-0.76, 2.28, -0.20], "scale": [0.47, 0.47, 0.47]},
        "thirdperson_righthand": {"rotation": [76, 168, 0], "translation": [0.0, 1.5, 1.4], "scale": [0.58, 0.58, 0.58]},
        "thirdperson_lefthand": {"rotation": [76, 168, 0], "translation": [0.0, 1.5, 1.4], "scale": [0.58, 0.58, 0.58]},
        "ground": {"rotation": [-90, 0, 15], "translation": [0.0, 0.8, 0.0], "scale": [0.55, 0.55, 0.55]},
        "fixed": {"rotation": [0, 0, 0], "translation": [0.0, 0.0, -0.5], "scale": [0.92, 0.92, 0.92]},
    }
    return separate_3d(icon_name, parts, display)


def driver_tag_3d(icon_name):
    """Full 3D twin military stainless-steel dog tags (embossed front on +Z facing player + continuous 3D steel chain)."""
    parts = []
    b = lambda x, y, z, w, h, d, c: make_box(parts, x, y, z, w, h, d, c)

    # Rear stainless-steel tag plate (shifted right & back in -Z for crisp 3D fanned parallax!).
    b(7.2, 3.0, 7.12, 4.3, 5.8, 0.48, '5')
    b(7.65, 2.55, 7.12, 3.4, 0.45, 0.48, '4')
    b(7.65, 8.8, 7.12, 3.4, 0.45, 0.48, '6')
    # Subtle embossed text lines on rear tag front face (+Z).
    b(9.45, 6.9, 7.6, 1.6, 0.35, 0.14, '3')
    b(9.45, 5.8, 7.6, 1.5, 0.35, 0.14, '3')
    b(9.45, 4.7, 7.6, 1.7, 0.35, 0.14, '3')

    # Front brushed-steel tag plate (+Z facing player!) with rubber silencer rim & embossed callsign!
    b(4.65, 2.5, 8.33, 4.5, 6.0, 0.52, '6')
    b(5.15, 2.0, 8.33, 3.5, 0.5, 0.52, '5')
    b(5.15, 8.5, 8.33, 3.5, 0.5, 0.52, '7')
    # Dark rubber silencer edge bumper wrapping outer left, right & bottom of front tag.
    b(4.3, 2.5, 8.23, 0.35, 6.0, 0.72, '0')
    b(9.15, 2.5, 8.23, 0.35, 6.0, 0.72, '0')
    b(5.15, 1.65, 8.23, 3.5, 0.35, 0.72, '0')
    # Raised embossed identification lines + brass unit stripe facing +Z!
    b(5.35, 7.1, 8.85, 3.1, 0.42, 0.17, '2')
    b(5.35, 6.1, 8.85, 2.5, 0.38, 0.17, '3')
    b(5.35, 5.15, 8.85, 3.0, 0.38, 0.17, '3')
    b(5.35, 3.6, 8.85, 2.9, 0.55, 0.17, 'c')
    # Stamped eyelets on top of both plates.
    b(6.4, 8.55, 8.85, 1.0, 0.75, 0.2, '4')
    b(8.85, 8.85, 7.6, 1.0, 0.75, 0.2, '4')

    # Continuous non-floating 3D linked steel ball-chain arch connecting both eyelets!
    chain_links = (
        # Left ascending strand from front eyelet (6.6, 9.0, 8.35) up to crown (7.8, 13.7, 7.95).
        (6.6, 9.0, 8.25, 0.55, 0.9, 0.55, '5'),
        (6.2, 9.9, 8.15, 0.55, 0.9, 0.55, '7'),
        (5.9, 10.8, 8.05, 0.55, 0.9, 0.55, '5'),
        (5.9, 11.7, 7.95, 0.55, 0.85, 0.55, '7'),
        (6.25, 12.55, 7.88, 0.65, 0.75, 0.55, '5'),
        (6.9, 13.25, 7.82, 0.8, 0.6, 0.55, '7'),
        # Top arch crown.
        (7.7, 13.5, 7.76, 1.0, 0.55, 0.55, '5'),
        # Right descending strand down to rear eyelet (9.1, 9.25, 7.25).
        (8.7, 13.2, 7.70, 0.75, 0.6, 0.55, '7'),
        (9.3, 12.5, 7.62, 0.6, 0.75, 0.55, '5'),
        (9.6, 11.65, 7.52, 0.55, 0.85, 0.55, '7'),
        (9.55, 10.75, 7.42, 0.55, 0.9, 0.55, '5'),
        (9.25, 9.85, 7.32, 0.55, 0.9, 0.55, '7'),
        (9.0, 9.25, 7.22, 0.55, 0.6, 0.55, '5'),
        # Short secondary tag connector bridging front & rear eyelets.
        (7.15, 9.3, 7.85, 0.9, 0.45, 0.45, '6'),
        (8.05, 9.45, 7.45, 0.95, 0.45, 0.45, '5'),
    )
    for bx, by, bz, bw, bh, bd, col in chain_links:
        b(bx, by, bz, bw, bh, bd, col)

    display = {
        "firstperson_righthand": {"rotation": [-12, -16, 6], "translation": [-0.76, 2.24, -0.18], "scale": [0.47, 0.47, 0.47]},
        "firstperson_lefthand": {"rotation": [-12, -16, 6], "translation": [-0.76, 2.24, -0.18], "scale": [0.47, 0.47, 0.47]},
        "thirdperson_righthand": {"rotation": [12, 162, 0], "translation": [0.0, 1.3, 1.2], "scale": [0.58, 0.58, 0.58]},
        "thirdperson_lefthand": {"rotation": [12, 162, 0], "translation": [0.0, 1.3, 1.2], "scale": [0.58, 0.58, 0.58]},
        "ground": {"rotation": [-90, 0, -20], "translation": [0.0, 0.7, 0.0], "scale": [0.56, 0.56, 0.56]},
        "fixed": {"rotation": [0, 0, 0], "translation": [0.0, 0.0, -0.4], "scale": [0.95, 0.95, 0.95]},
    }
    return separate_3d(icon_name, parts, display)


def detector(icon, level):
    parts = []

    def box(x, y, z, w, h, depth, color, pivot=None):
        rot = {"origin": pivot, "axis": "x", "angle": 22.5} if pivot else None
        make_box(parts, x, y, z, w, h, depth, color, rot)

    # The hub is pinned to the end of the shaft. Tilt the entire search head
    # together so the rim sits level when the detector points at the ground.
    hub = [8, 4, -7.5]

    def coil(x, z, w, length, color, y=3.35, height=1.25):
        radius = .86
        box(8 + x * radius, y, -7.5 + z * radius, w * radius, height, length * radius, color, hub)

    # Sleeker continuous octagonal search coil ring with flush yellow skid bumpers & cross-spokes.
    for z in (-7.6, 6.2):
        coil(-3.8, z, 7.6, 1.4, '0')
        coil(-1.6, z, 3.2, 1.4, 'c', 4.6, .16)
    for sign in (-1, 1):
        def edge(offset, z, w, length, color):
            coil(offset if sign > 0 else -offset - w, z, w, length, color)
        edge(6.2, -3.8, 1.4, 7.6, '1')
        for z in (-6.6, 5.1):
            edge(3.8, z, 1.6, 1.5, '1')
        for z in (-5.3, 3.7):
            edge(5.1, z, 1.6, 1.6, '0')
        coil(6.2 if sign > 0 else -7.6, -2.0, 1.4, 4.0, '3', 4.6, .18)
    coil(-.55, -6.2, 1.1, 12.4, '2', 3.55, .75)
    coil(-6.2, -.68, 12.4, 1.36, '1', 3.50, .92)
    coil(-1.55, -1.3, 3.1, 2.6, 'e', 3.45, 1.45)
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
    cuff_start = len(parts)
    box(7.15, 5.25, 9.4, 1.7, 1.7, 6.1, 'g')
    box(7.02, 5.12, 10.4, 1.96, 1.96, .6, '0')
    box(4.8, 5.35, 13.6, 6.4, 1.8, 4.3, 'e')
    box(5, 7.15, 13.6, 6, .45, 4.3, '1')
    for x in (4, 11.2):
        box(x, 5.9, 13.6, .8, 4.25, 4.3, 'f')
        box(x - .06, 9.4, 13.54, .92, .85, 4.42, '2')
    cuff_end = len(parts)

    # Compact olive instrument housing with rubber bezel, tick marks and independent LEDs.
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
        box(5.68 + i * .73, 12.98, 9.68, .27, .52 if i % 2 == 0 else .32, .06, 'r' if i >= 5 else '1')
    for i in range(5):
        x = 8 + (max(level, 0) - 2) * .92 * i / 4
        box(x - .24, 11.46 + i * .31, 9.68, .48, .31, .16, 'q' if level < 3 else 'r')
    box(7.45, 11.25, 9.68, 1.1, .48, .29, '1')
    for i in range(4):
        box(5.4 + i * .92, 10.38, 9.45, .75, .47, .18,
            ('o' if level == 4 else 's' if level == 3 else 'i') if i < level else '0')
    box(9.74, 10.3, 9.45, .82, .64, .24, 'o' if level == 4 else 'a')

    shaft_yaw = 20
    display = {}
    for hand in ('lefthand', 'righthand'):
        display['firstperson_' + hand] = dict(rotation=[11, shaft_yaw, 0], translation=[0, .75, -1.65], scale=[.56] * 3)
        display['thirdperson_' + hand] = dict(rotation=[55, 0, 0], translation=[0, 0, 0], scale=[.91] * 3)
    display['ground'] = dict(scale=[.36] * 3)
    display['fixed'] = dict(rotation=[0, 65, 0], scale=[.48] * 3)
    tex = {"metal": ART_TEX, "particle": ART_TEX}

    def close_view(side):
        swivel = {"origin": "center", "rotation": [0, -side * (shaft_yaw + 5), 0]}
        return {
            "loader": "neoforge:composite", "textures": tex, "display": display,
            "children": {
                "shaft": {"textures": tex, "elements": parts[:cuff_start] + parts[cuff_end:panel_start]},
                "dial": {"textures": tex, "transform": swivel, "elements": parts[panel_start:]},
            },
        }

    return {
        "loader": "neoforge:separate_transforms", "gui_light": "front", "textures": tex,
        "base": {"textures": tex, "display": display, "elements": parts},
        "display": display,
        "perspectives": {
            "firstperson_righthand": close_view(1),
            "firstperson_lefthand": close_view(-1),
            "gui": {"parent": "minecraft:item/generated", "textures": icon["textures"]},
        },
    }


def cache_block_3d(opened):
    """Full 3D watertight military supply cache case with corner bumpers, latches, handles & open cavity."""
    name = 'convoy_cache' + ('_opened' if opened else '')
    tex_side = 'warstuff:block/' + name
    tex_top = tex_side + '_top'
    tex = {'side': tex_side, 'top': tex_top, 'bottom': 'warstuff:block/convoy_cache', 'particle': tex_side}
    els = []

    def el(x0, y0, z0, x1, y1, z1, side_t='side', up_t=None):
        faces = {}
        for d in ('north', 'south', 'east', 'west', 'up', 'down'):
            t = (up_t if d == 'up' and up_t else ('bottom' if d == 'down' else side_t))
            faces[d] = {'texture': '#' + t}
        els.append({'from': [x0, y0, z0], 'to': [x1, y1, z1], 'faces': faces})

    def corner_ribs(top_y):
        # Non-overlapping L-shaped steel corner bumpers strictly outside the [1..15] crate body!
        for x0, x1 in ((0.4, 1.0), (15.0, 15.6)):
            el(x0, 0, 0.4, x1, top_y, 2.4, 'bottom')
            el(x0, 0, 13.6, x1, top_y, 15.6, 'bottom')
        for z0, z1 in ((0.4, 1.0), (15.0, 15.6)):
            el(1.0, 0, z0, 2.4, top_y, z1, 'bottom')
            el(13.6, 0, z0, 15.0, top_y, z1, 'bottom')

    if not opened:
        # Rugged recessed steel body + 4 non-overlapping corner bumpers + overhanging watertight lid + clasps & handles.
        el(1, 0, 1, 15, 11.5, 15, 'side', 'top')
        corner_ribs(11.5)
        # Watertight sealed lid overhanging slightly + protective top rails.
        el(0.5, 11.5, 0.5, 15.5, 15.0, 15.5, 'side', 'top')
        el(1.5, 15.0, 1.5, 14.5, 15.8, 3.0, 'bottom')
        el(1.5, 15.0, 13.0, 14.5, 15.8, 14.5, 'bottom')
        # Front & back brass/steel toggle latches.
        for lx in (3.2, 10.6):
            el(lx, 9.2, 0.0, lx + 2.2, 13.2, 0.5, 'side')
            el(lx, 9.2, 15.5, lx + 2.2, 13.2, 16.0, 'side')
        # Left & right folding carry handles.
        el(0.0, 6.2, 5.0, 0.5, 8.2, 11.0, 'bottom')
        el(15.5, 6.2, 5.0, 16.0, 8.2, 11.0, 'bottom')
    else:
        # Open military case: solid lower floor, 4 thin rim walls revealing deep dark cavity + hinged open lid at rear!
        el(1, 0, 1, 15, 9.0, 15, 'side', 'top')
        el(1, 9.0, 1, 15, 12.2, 2.5, 'side', 'bottom')
        el(1, 9.0, 13.5, 15, 12.2, 15, 'side', 'bottom')
        el(1, 9.0, 2.5, 2.5, 12.2, 13.5, 'side', 'bottom')
        el(13.5, 9.0, 2.5, 15, 12.2, 13.5, 'side', 'bottom')
        corner_ribs(12.2)
        # Flipped-open rear lid resting upright against back hinge!
        el(0.8, 12.2, 13.4, 15.2, 16.0, 15.8, 'side', 'bottom')
        # Unlatched front clasps & side carry handles.
        for lx in (3.2, 10.6):
            el(lx, 8.5, 0.0, lx + 2.2, 11.2, 0.5, 'side')
        el(0.0, 6.2, 5.0, 0.5, 8.2, 11.0, 'bottom')
        el(15.5, 6.2, 5.0, 16.0, 8.2, 11.0, 'bottom')

    validate_no_overlap(name, els)
    return {'parent': 'minecraft:block/block', 'textures': tex, 'elements': els}


def sprite(name, pattern, parent="generated", overrides=None):
    rows = pattern.strip().split()
    assert len(rows) == 16 and all(len(r) <= 16 for r in rows), name
    emit(ASSETS / f'textures/item/{name}.png', png([r.ljust(16, '.') for r in rows]))
    model = {"parent": "minecraft:item/" + parent, "textures": {"layer0": "warstuff:item/" + name}}
    if overrides:
        model["overrides"] = overrides
    if name.startswith("metal_detector"):
        level = -1 if overrides else int(name[-1])
        model = detector(model, level)
        if overrides:
            model["overrides"] = overrides
        emit(ASSETS / f'models/item/{name}.json', (json.dumps(model, separators=(',', ':')) + '\n').encode())
    elif name == "entrenching_tool":
        emit(ASSETS / f'models/item/{name}.json', (json.dumps(entrenching_tool_3d(name), separators=(',', ':')) + '\n').encode())
    elif name == "convoy_log":
        emit(ASSETS / f'models/item/{name}.json', (json.dumps(convoy_log_3d(name), separators=(',', ':')) + '\n').encode())
    elif name == "driver_tag":
        emit(ASSETS / f'models/item/{name}.json', (json.dumps(driver_tag_3d(name), separators=(',', ':')) + '\n').encode())
    else:
        write(f'models/item/{name}.json', model)


ensure_palette_atlas()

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
    overrides.append({"predicate": {"warstuff:signal": (i + 1) / 5}, "model": "warstuff:item/" + name})
sprite("metal_detector", '\n'.join(dial), overrides=overrides)

for opened in (False, True):
    name = 'convoy_cache' + ('_opened' if opened else '')
    lock = "##212##3663##212" if opened else "##212##bcd3##212"
    side = [
        "1gghghggghgghgg1", "1ffghgfgfggfgff1", "1eeeeeeeeeeeeee1",
        "0000000000000000", lock, "1gg21ff2112ff3g1",
        "1fg21fgeeeegf2f1", "1fg21ggggfgff2f1", "1fh21ggggggfg2g1",
        "1fg21gcbbbcgf2g1", "1fg21ggghgggf2f1", "1fg21fgffgfgf2f1",
        "1fg21fffffgff2f1", "1ff21eeefeeef2f1", "1332111111111231", "0000000000000000"]
    top = ["0111111111111110", "1hggggggggggggh1", "1g433333333333g1"]
    top += ["1g3" + ("0000000000" if opened else ("gcbbbbbccg" if i in (4, 5) else "ggfggfggfg")) + "2f1" for i in range(10)]
    top += ["1f222222222222f1", "1fffff1221fffff1", "0111111111111110"]
    for suffix, rows in (("", side), ("_top", top)):
        emit(ASSETS / f'textures/block/{name}{suffix}.png', png(smooth(rows)))
    write('models/block/' + name + '.json', cache_block_3d(opened))
write("blockstates/convoy_cache.json", {"variants": {
    "open=false": {"model": "warstuff:block/convoy_cache"},
    "open=true": {"model": "warstuff:block/convoy_cache_opened"}}})
