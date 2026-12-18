"""Build original WarStuff sprites and relief models with matching pixel boundaries."""
import json
from itertools import groupby
from math import cos, radians, sin
import struct
import sys
import zlib
from pathlib import Path

from uniforms import flare_materials, gear_icons, layer
from patterns import PALETTE, THROW_PALETTE, PATTERNS, icon

ASSETS = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/warstuff'
SPRITES = dict(wknife='wcombatknife', wknife2='wtacticalknife', wknife3='warmyknife')


def png(rows, palette=PALETTE):
    def chunk(tag, data):
        return struct.pack('>I', len(data)) + tag + data + struct.pack('>I', zlib.crc32(tag + data))

    colors = {k: bytes.fromhex(v+'ff') for k, v in palette.items()}
    colors['.'] = bytes(4)
    w, h = len(rows[0]), len(rows)
    assert all(len(row) == w for row in rows)
    raw = b''.join(b'\0' + b''.join(colors[p] for p in row) for row in rows)
    return (b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0))
            + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))


def rectangles(grid, depths):
    seen = set()
    out = []
    for y in range(len(grid)):
        for x in range(len(grid[y])):
            if grid[y][x] == '.' or (x, y) in seen:
                continue
            d = depths[y][x]
            w = 1
            while x + w < len(grid[y]) and grid[y][x+w] != '.' and depths[y][x+w] == d and (x+w, y) not in seen:
                w += 1
            h = 1
            while y + h < len(grid):
                ok = True
                for xx in range(x, x+w):
                    if grid[y+h][xx] == '.' or depths[y+h][xx] != d or (xx, y+h) in seen:
                        ok = False
                        break
                if not ok:
                    break
                h += 1
            out.append((x, y, w, h, d))
            for yy in range(y, y+h):
                for xx in range(x, x+w):
                    seen.add((xx, yy))
    return out


# One unit of relief corresponds to one painted pixel, before grip scaling.
# Pitch, pivot on the silhouette and thickness of each horizontal band.
GRENADE = (2, 2, 3, 4, 4, 4, 6, 8, 9, 9, 9, 8, 8, 7, 6, 4)
ROUND = (2, 2, 3, 4, 4, 4, 6, 8, 9, 9, 9, 9, 8, 8, 6, 5)
CAN = (2, 2, 3, 4, 4, 4, 7, 8, 8, 8, 7, 7, 7, 7, 8, 6)
PROFILES = {
    'wgrenade': (.48, (8, 10.6), GRENADE),
    'wgrenadem67': (.47, (7.5, 10.6), ROUND),
    'wgrenadem67gold': (.47, (7.5, 10.6), ROUND),
    'wsmokegrenade': (.49, (8, 11), CAN),
    'wflashbang': (.49, (8, 11), CAN),
    'wmolotov': (.70, (8, 12), (1,1,1,2,2,4,3,3,5,6,6,6,6,6,6,5)),
    'wbomb': (.47, (8, 11), (1,1,1,1,1,4,5,8,10,10,10,10,10,8,6,4)),
    'wdynamite': (.62, (8, 11), (1,1,1,1,2)+(4,)*11),
    'wdynamitebundle': (.59, (7.5, 11), (1,1,1,1,3,4,4,5,5,4,4,5,5,4,3,3)),
    'wbunkerlocator': (.53, (8, 12), (2,2,2,2,2,4,5,5,5,5,5,5,5,5,5,4)),
    'wbigmedkit': (.65, (8, 11), (6,2,2,2)+(6,)*12),
    'wsmallmedkit': (.6, (8, 11), (6,6,2,2,2)+(6,)*11),
    'wemergencybandage': (.46, (8, 10), (5,)*16),
    'wpainkiller': (.43, (8, 10), (6,)*16),
    'wmre': (.49, (8, 10), (3,)*16),
    'wwatercanteenfull': (.49, (8, 11), (3,4,4,4,5,6)+(7,)*10),
    'wwatercanteenempty': (.49, (8, 11), (3,4,4,4,5,6)+(7,)*10),
    **{name: (length, (5, 16), (1,)*32)
       for name,length in zip(SPRITES, (.49, .505, .52))}
}


def thickness(name, x, y, width, left, right):
    if name in SPRITES:
        return 2.4 if x < 10 else 3.4 if x < 12 else .85
    if name.startswith('wgrenade') or name in ('wflashbang', 'wsmokegrenade'):
        if y < 6 and (x < 4 or x >= 9):
            return 1.4
    if name == 'wmolotov' and (y <= 4 or (x < 5 and y < 9)):
        return 1.15
    if name == 'wbunkerlocator':
        if 7 <= y <= 13 and 2 <= x <= 10:
            return 5.55
        if x in (12,13) and y in (7,8,10,11,12):
            return 5.8
        return width
    if name == 'wdynamitebundle' and y >= 5 and width == 4:
        return 5 if 5 <= x <= 9 else 4
    edge = min(x-left, right-x)
    if name == 'wgrenade' and y in (8,11):
        return width - 2
    if name not in ('wbigmedkit','wsmallmedkit','wmre') and width >= 5:
        return width - (3 if edge == 0 else 1 if edge == 1 else 0)
    return width


def knife_sections(rows, depths):
    """Keep texture coordinates, but split the blade wherever its cross-section changes."""
    spans = []
    for x, column in enumerate(zip(*rows)):
        occupied = [i for i, pixel in enumerate(column) if pixel != '.']
        if not occupied:
            spans.append(None)
            continue
        y, h = occupied[0], len(occupied)
        d = depths[y][x]
        assert occupied[-1] == y+h-1 and all(depths[v][x] == d for v in occupied), x
        spans.append((y, h, d))

    x = 0
    for span, columns in groupby(spans):
        w = len(list(columns))
        if span:
            y, h, d = span
            yield x, y, w, h, d
        x += w


def shape(name, rows):
    pitch, (px, py), profile = PROFILES[name]
    unit_y = pitch * .78 if name in SPRITES else pitch

    def model_x(column):
        dx = column - px
        if name in SPRITES:
            # Stretch only the grip (columns 0..9) about its pivot at column 5.
            # Shift the guard and blade together, preserving their pixel pitch.
            dx += .36 * min(dx, 5)
        return 8 + dx * pitch

    depths = []
    for y, row in enumerate(rows):
        left = len(row) - len(row.lstrip('.'))
        right = len(row.rstrip('.')) - 1
        depths.append([thickness(name, x, y, profile[y], left, right) if ch != '.' else 0
                       for x, ch in enumerate(row)])
    elements = []
    size = len(rows)
    assert all(len(row) == size for row in rows)
    coverage = [[0]*size for _ in rows]
    rects = knife_sections(rows, depths) if name in SPRITES else rectangles(rows, depths)
    for x, y, w, h, d in rects:
        assert d > 0, (name, x, y)
        for v in range(y, y+h):
            for u in range(x, x+w):
                coverage[v][u] += 1
        # The front/back follow the entire drawing. Sides sample the same
        # uninterrupted run, so bands and marks continue around a curved body.
        i, k = x, x+w
        while i and all(row[i-1] != '.' for row in rows[y:y+h]):
            i -= 1
        while k < size and all(row[k] != '.' for row in rows[y:y+h]):
            k += 1
        trim = 1 if k-i >= 4 else 0
        sides = [i+trim, y, k-trim, y+h]
        uv = dict(south=[x,y,x+w,y+h], north=[x+w,y,x,y+h],
                  west=sides, east=sides, up=[x,y,x+w,y+1], down=[x,y+h-1,x+w,y+h])
        # Centre the grip, guard and taper on one axis, even for an asymmetric drawing.
        pivot_y = y + h/2 if name in SPRITES else py
        start = (model_x(x), 8+(pivot_y-y-h)*unit_y, 8-d*pitch/2)
        end = (model_x(x+w), 8+(pivot_y-y)*unit_y, 8+d*pitch/2)
        elements.append({'from':[round(t,4) for t in start], 'to':[round(t,4) for t in end],
                         'faces':{f:dict(texture='#art',uv=[p*16/size for p in coords]) for f,coords in uv.items()}})
    for y, row in enumerate(rows):
        assert coverage[y] == [int(c != '.') for c in row], name
    return elements


def transform(rot, shift, scale):
    return dict(rotation=rot, translation=shift, scale=[scale]*3)


# First-person translation, rotation and scale about the vanilla hand centre.
# Both hands use the same transform. Minecraft mirrors X, yaw and roll.
THROW_GRIPS = {
    **{name: ([-.88, 2.20, -.23], [-6, 10, 5], .51)
       for name in ('wgrenade', 'wgrenadem67', 'wgrenadem67gold')},
    **{name: ([-.89, 2.23, -.24], [-5, 10, 4], .52)
       for name in ('wsmokegrenade', 'wflashbang')},
    'wmolotov': ([-.84, 2.24, -.20], [-7, 10, 6], .47),
    'wbomb': ([-.88, 2.23, -.23], [-6, 10, 5], .59),
}

OTHER_GRIPS = {
    'wdynamite': ([-.84, 2.12, -.20], [-6, 10, 5], .49),
    'wdynamitebundle': ([-.75, 2.49, -.22], [-7, 10, 5], .48),
    'wbunkerlocator': ([-.72, 2.29, -.18], [-22, -16, 4], .48),
    'wsmallmedkit': ([-.74, 2.58, -.20], [-18, -16, 5], .46),
    'wbigmedkit': ([-.77, 2.68, -.17], [-18, -16, 5], .44),
    'wemergencybandage': ([-.77, 2.06, -.19], [-9, 12, 5], .49),
    'wpainkiller': ([-.83, 2.02, -.20], [-6, 10, 5], .49),
    'wmre': ([-.78, 2.22, -.20], [-10, 12, 5], .48),
    **{name: ([-.82, 2.18, -.21], [-7, 10, 5], .50)
       for name in ('wwatercanteenempty', 'wwatercanteenfull')},
}


def grip(name):
    """Translations from the hand origin, in model pixels. Minecraft mirrors X."""
    if name.startswith('wknife'):
        # Move toward the wrist along the arm, keeping the guard above the palm.
        return [-.672, .012, .238]
    # The palm masks the lower edge. Give deep bodies clearance behind it.
    if name in THROW_GRIPS:
        return THROW_GRIPS[name][0]
    return OTHER_GRIPS[name][0]


def build_model(name, rows):
    knife = name.startswith('wknife')
    scale = .82
    shift = grip(name)
    third = [0,-2,1.7] if knife else [0,1.65,1.55]
    if name in THROW_GRIPS:
        third = [0,.8,1.8]
    # In first person the origin is the centre of the hand. Mirroring the blade
    # requires reversing the X axis, unlike the symmetrical upright objects.
    display = {}
    for hand, sign in [('righthand',1),('lefthand',-1)]:
        # Follow the arm yaw in EquipmentInHand. Minecraft mirrors the 10° offset on the left.
        fp = [0,90*sign + 10,85*sign] if knife else None
        tp = [90,90 if sign==1 else -90,-6*sign] if knife else [90,0,0]
        if not knife:
            _, fp, scale = (THROW_GRIPS if name in THROW_GRIPS else OTHER_GRIPS)[name]
        display['firstperson_'+hand] = transform(fp,shift,scale)
        third_scale = .74 if knife else .72 if name == 'wbomb' else .64
        display['thirdperson_'+hand] = transform(tp,third,third_scale)
    display['ground'] = transform([0,0,0],[-1 if knife else 0,1,0],.48)
    display['fixed'] = transform([0,0,0],[-4 if knife else 0,-1,0],.7 if knife else 1)
    display['head'] = transform([0,0,0],[0,12,0],.67)
    sprite = 'warstuff:item/'+SPRITES.get(name,name)
    art = 'warstuff:item/'+name+'_edge' if knife else sprite
    base = dict(textures=dict(art=art, particle=sprite),display=display,
                elements=shape(name,rows),render_type='minecraft:solid')
    gui = {'parent':'minecraft:item/generated','textures':{'layer0':sprite}}
    # SeparateTransformsModel uses the outer lighting setting even for its GUI child.
    return dict(loader='neoforge:separate_transforms',gui_light='front',textures={'layer0':sprite,'particle':sprite},
                base=base,perspectives={'gui':gui},display=display)


def emit(path, content):
    if '--test' in sys.argv:
        if path.suffix == '.json':
            assert json.loads(path.read_text('utf-8')) == json.loads(content), path
        else:
            assert path.read_bytes() == content, path
    else:
        path.write_bytes(content)


def check_throw_grip(name, display):
    fp = display['firstperson_righthand']
    assert fp == display['firstperson_lefthand'], name
    assert display['thirdperson_righthand'] == display['thirdperson_lefthand'], name
    assert 0 < display['thirdperson_righthand']['translation'][1] < 1, name
    x, y, z = fp['translation']
    scale = fp['scale'][0]
    assert -.95 <= x <= -.80 and -.30 < z < -.15 and .46 <= scale <= .62, name
    pitch, yaw, roll = map(radians, fp['rotation'])
    # Local up after Rx Ry Rz. Mirroring both the hand and item preserves distance.
    ux = -cos(yaw)*sin(roll)
    uy = cos(pitch)*cos(roll) - sin(pitch)*sin(yaw)*sin(roll)
    uz = sin(pitch)*cos(roll) + cos(pitch)*sin(yaw)*sin(roll)
    assert uy > .96 and ux < 0 and uz < 0, (name, 'tilt')
    nx = sin(radians(10))*cos(radians(74))
    ny = sin(radians(74))
    nz = cos(radians(10))*cos(radians(74))
    unit, (_, pivot), _ = PROFILES[name]
    centre = nx*x + ny*y + nz*z - 1.8
    bottom = centre - (16-pivot)*unit*scale*(nx*ux + ny*uy + nz*uz)
    assert .12 <= centre <= .35 and -1.45 <= bottom <= -.55, (name, 'palm contact', centre, bottom)


def main():
    assert len(PATTERNS) == 20 and set(PATTERNS) == set(PROFILES)
    assert len(rectangles(['#'*16]+['#'+'.'*14+'#']*14+['#'*16],[[1]*16]*16)) == 4
    for code in ('f','s','d'):
        torso = layer(code,1)
        assert all(torso[y][48:52] == '....' for y in range(16,20)), 'Floating cuff'
    for _, material in flare_materials():
        assert len(material) == 16 and all(len(row)==16 for row in material)
    for name,rows in PATTERNS.items():
        model = build_model(name,rows)
        assert model.get('gui_light') == 'front', name
        assert model['perspectives']['gui']['textures']['layer0'] == 'warstuff:item/'+SPRITES.get(name,name), name
        right = model['display']['firstperson_righthand']['translation']
        left = model['display']['firstperson_lefthand']['translation']
        # The renderer flips X once. A negative sign here on just one side would flip it twice.
        assert left == right == grip(name), name
        x,y,z = right
        if name.startswith('wknife'):
            assert .20 <= z <= .28, (name, 'grip depth', z)
            for e in model['base']['elements']:
                assert abs(e['from'][1] + e['to'][1] - 16) < .001, name
                assert abs(e['from'][2] + e['to'][2] - 16) < .001, name
            handle, = (p for p in model['base']['elements'] if p['from'][0] < 8 < p['to'][0])
            assert abs(handle['from'][0] + handle['to'][0] - 16) < .001, name
            length = handle['to'][0] - handle['from'][0]
            # Cancel the vanilla layer's +2 px forward offset to centre the handle.
            assert model['display']['thirdperson_righthand']['translation'][1] == -2, name
            # Minecraft negates yaw and roll on the left. Reverse local +X as well.
            for view in ('firstperson_', 'thirdperson_'):
                r = model['display'][view+'righthand']
                l = model['display'][view+'lefthand']
                pitch, yaw, roll = r['rotation']
                assert all(abs(a-b) < 1e-9 for a,b in zip(l['rotation'], [pitch, yaw-180, -roll])), (name,view)
                assert l['scale'] == r['scale'] and l['translation'] == r['translation'], name
            fp_scale = model['display']['firstperson_righthand']['scale'][0]
            assert 5.4 <= length * fp_scale <= 5.9, (name, length * fp_scale)
            # Rx Ry Rz applied to the blade (+X) and its cutting edge (-Y).
            for hand, side in (('righthand', 1), ('lefthand', -1)):
                pitch, yaw, roll = map(radians, model['display']['firstperson_'+hand]['rotation'])
                yaw, roll = side * yaw, side * roll
                cp, sp = cos(pitch), sin(pitch)
                cy, sy = cos(yaw), sin(yaw)
                cr, sr = cos(roll), sin(roll)
                edge_x = cy * sr
                hx, hy, hz = cy*cr, cp*sr + sp*sy*cr, sp*sr - cp*sy*cr
                edge_y = -cp*cr + sp*sy*sr
                edge_z = -sp*cr - cp*sy*sr
                yaw_arm, pitch_arm = radians(10), radians(74)
                # The edge should have no sideways component across the wrist.
                lateral = edge_x*cos(yaw_arm) - side*edge_z*sin(yaw_arm)
                assert abs(lateral) < 1e-6, (name, hand, 'edge across wrist', lateral)
                assert -.02 < side*hx < 0 and hy > .97, (name, hand, 'tip')
                assert -.105 < hz < -.069, (name, hand, 'hz')
                assert -.105 < edge_y < -.069, (name, hand, 'edge_y')
                assert edge_z < -.97, (name, hand, 'edge_z')
                # The palm plane follows the vanilla arm in EquipmentInHand.
                # Its surface is 2 skin pixels from the pivot, scaled by .90.
                nx = side * sin(yaw_arm) * cos(pitch_arm)
                ny = sin(pitch_arm)
                nz = cos(yaw_arm) * cos(pitch_arm)
                gx = side * x + hx * length / 2 * fp_scale
                gy = y + hy * length / 2 * fp_scale
                gz = z + hz * length / 2 * fp_scale
                dist = nx*gx + ny*gy + nz*gz - 1.8
                assert .65 <= dist <= 1.02, (name, hand, 'guard clearance', dist)
                assert -.8 <= side * gx <= -.5, (name, hand, 'guard lateral', side * gx)
                # The guard's lower corner can still clip even if its centre clears the hand.
                guard = next(e for e in model['base']['elements'] if e['from'][0] == handle['to'][0])
                half_span = (guard['to'][1] - 8) * fp_scale
                half_depth = (guard['to'][2] - 8) * fp_scale
                across = abs(nx*edge_x + ny*edge_y + nz*edge_z)
                depth = abs(nx*sy - ny*sp*cy + nz*cp*cy)
                clearance = dist - half_span*across - half_depth*depth
                assert clearance >= 0, (name, hand, 'guard intersects palm', clearance)
                nx, ny, nz = sy, -sp*cy, cp*cy
                vx, vy, vz = -side * (.315 + x/16), .324 - y/16, .625 - z/16
                facing = abs(nx*vx + ny*vy + nz*vz) / (vx*vx + vy*vy + vz*vz)**.5
                assert .15 < facing < .6, (name, hand, 'blade too flat or edge-on')
        elif name in THROW_GRIPS:
            check_throw_grip(name, model['display'])
        else:
            fp = model['display']['firstperson_righthand']
            assert fp == model['display']['firstperson_lefthand'], name
            assert -.95 <= x <= -.6 and -.4 <= z <= 0, (name, right)
            scale = fp['scale'][0]
            assert .42 <= scale <= .54, (name, scale)
            pitch, yaw, roll = map(radians, fp['rotation'])
            if name in ('wbunkerlocator', 'wsmallmedkit', 'wbigmedkit'):
                # The readable face points inward and upward toward the player's eye.
                assert -.5 < sin(yaw) < -.12 and -.5 < sin(pitch) < -.20, (name, 'face angle')
            # Projection of the local up axis onto the vanilla palm's outward normal.
            ux = -cos(yaw)*sin(roll)
            uy = cos(pitch)*cos(roll) - sin(pitch)*sin(yaw)*sin(roll)
            uz = sin(pitch)*cos(roll) + cos(pitch)*sin(yaw)*sin(roll)
            nx = sin(radians(10))*cos(radians(74))
            ny = sin(radians(74))
            nz = cos(radians(10))*cos(radians(74))
            bottom_y = min(e['from'][1] for e in model['base']['elements']) - 8
            centre = nx*x + ny*y + nz*z - 1.8
            bottom = centre + bottom_y*scale*(nx*ux + ny*uy + nz*uz)
            assert -.2 <= centre <= .85 and -1.7 <= bottom <= 0, (name, centre, bottom)
        for part in model['base']['elements']:
            assert all(-16 <= a < b <= 32 for a,b in zip(part['from'],part['to'])), name
            for face in part['faces'].values():
                assert all(0 <= p <= 16 for p in face['uv']), name
        data = json.dumps(model, separators=(',',':')).replace('{"from":','\n    {"from":')
        emit(ASSETS/'models/item'/(name+'.json'),(data+'\n').encode())
        palette = THROW_PALETTE if name in THROW_GRIPS else PALETTE
        emit(ASSETS/'textures/item'/(SPRITES.get(name,name)+'.png'),png(icon(name), palette))
        if name in SPRITES:
            emit(ASSETS/'textures/item'/(name+'_edge.png'),png(rows))
    for name,rows in gear_icons():
        assert len(rows)==16 and all(len(row)==16 for row in rows), name
        emit(ASSETS/'textures/item'/(name+'.png'),png(rows))
    for name,rows in flare_materials():
        emit(ASSETS/'textures/item'/(name+'.png'),png(rows))
    for code in ('f','s','d','mask'):
        material = 'wgasmask' if code == 'mask' else 'w'+code+'armor'
        for number in (1,2):
            rows = layer(code,number)
            emit(ASSETS/'textures/models/armor'/f'{material}_layer_{number}.png',png(rows))
    print(len(PATTERNS),'models OK')


if __name__ == '__main__':
    main()
