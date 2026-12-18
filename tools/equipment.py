"""Generate and validate the equipment models. Run with Python 3.10+ and --test to check."""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
OUT_DIR = ROOT / 'src/main/resources/assets/warstuff/models/item'
MATS = dict(black='black_concrete', steel='polished_deepslate', iron='iron_block',
            edge='smooth_stone', gunmetal='gray_concrete', white='white_concrete',
            olive='green_terracotta', army='green_concrete', cloth='green_wool',
            brown='brown_terracotta', leather='spruce_planks', dark='black_terracotta',
            gold='gold_block', brass='yellow_terracotta', red='red_concrete',
            ember='orange_concrete', glow='yellow_concrete', cyan='cyan_terracotta',
            lime='lime_concrete', glass='dark_prismarine', tape='light_gray_wool',
            sand='terracotta', label='white_terracotta', foil='light_gray_concrete')
SPRITES = dict(wknife='wcombatknife', wknife2='wtacticalknife', wknife3='warmyknife')


def box(mat, x, y, z, width, height, depth):
    """Centre coordinates in pixels, relative to the grip."""
    return mat, (x, y, z), (width, height, depth)


def drum(mat, y, r, h, x=0, z=0):
    # Three nested strips make a stepped octagon. Avoid coplanar faces.
    return [box(mat, x, y, z, r*2, h, r*1.1),
            box(mat, x, y, z, r*1.62, h+.014, r*1.62),
            box(mat, x, y, z, r*1.1, h+.028, r*2)]


def knife_parts(grip, blade, length):
    p = [box(grip,0,0,0,5.6,1.63,1.24), box('steel',-3,0,0,.65,1.86,1.52),
         box('gunmetal',2.92,0,0,.58,3.8,1.75), box('iron',3.4,0,0,.42,2.25,.84)]
    for x in (-2.15, -1.05, .05, 1.15, 2.25):
        p.append(box('black',x,0,0,.21,1.7,1.29))
    for x in (-1.6, 1.7):
        p.append(box('edge',x,0,0,.31,.31,1.38))
    p += [box(blade,3.5+length/2,.27,0,length,1.56,.54),
          box('iron',3.5+length/2,-.71,0,length,.42,.23),
          box('gunmetal',4.4+length*.34,.57,0,length*.68,.18,.57)]
    for i in range(5):
        h = 1.52 - i*.29
        x = 3.5 + length + .24 + i*.48
        p.extend([box(blade,x,1.05-h/2,0,.48,h,.48-i*.06),
                  box('iron',x,.9-h,0,.48,.31,.12)])
    if grip == 'olive':
        for i in range(5):
            p.append(box('steel',4+i*.7,1.13,0,.38,.16,.38))
    return p


def grenade_parts(kind):
    if kind in ('smoke','flash'):
        p = drum('foil' if kind=='flash' else 'olive',1.25,2.05,6)
        for y in (-1.8,4.35):
            p += drum('steel',y,2.13,.45)
        p += drum('brass' if kind=='flash' else 'white',3,2.1,1.05)
        if kind == 'flash':
            for x in (-.68,.68):
                for y in (-.98,.33,1.64):
                    p.append(box('black',x,y,0,.66,.68,4.14))
        else:
            p += [box('label',0,.42,2.07,2.12,2.8,.12)]
            for y in (0,.42,.84):
                p.append(box('army',0,y,2.15,1.58,.2,.08))
        top = 4.65
    elif kind == 'mk2':
        p = drum('black',.8,1.96,4.75)
        for y, r in [(-1,2.2),(.27,2.48),(1.54,2.52),(2.81,2.21),(4.08,1.72)]:
            p += drum('olive' if y < 4 else 'army',y,r,1.12)
            for x in (-.56,.56):
                p.append(box('black',x,y,0,.11,1.13,r*2+.06))
                p.append(box('black',0,y,x,r*2+.06,1.13,.11))
        top = 4.69
    else:
        mat = 'gold' if kind=='gold' else 'army'
        p = []
        for y,r,h in [(-1.75,1.5,.6),(-1.04,2.26,.83),(.78,2.76,2.82),
                      (2.59,2.26,.83),(3.3,1.5,.6)]:
            p += drum(mat,y,r,h)
        p += drum('dark' if kind=='gold' else 'brass',1.3,2.79,.41)
        top = 3.65
    p += [box('steel',0,top+.59,0,2.12,1.38,1.8),
          box('edge',-.9,top+1.38,0,4,.32,1.1),
          box('gunmetal',-2.85,top-1.11,0,.36,5.12,1.13),
          box('iron',.59,top+.8,0,.31,.31,2.65)]
    # Open pin loop, visible from the palm side.
    for x in (.47,2.28):
        p.append(box('iron',x,top-.12,1.38,.22,1.89,.23))
    for y in (top+.8,top-1.04):
        p.append(box('iron',1.38,y,1.38,1.85,.22,.23))
    return p

def medkit_parts(body, large):
    w, h = (11, 7.5) if large else (8.5, 6)
    p = [box(body,0,1,0,w,h,4.4),box('gunmetal',0,1,0,w+.09,.34,4.51),
         box('steel',0,h/2+2.34,0,3.8,.56,.78)]
    for sign in (-1,1):
        p += [box('steel',1.65*sign,h/2+1.65,0,.5,1.4,.78),
              box('iron',w*.36*sign,1.28,2.29,.75,1.18,.34),
              box('red',0,1,2.28*sign,1.14,3.58,.22),
              box('red',0,1,2.27*sign,3.58,1.14,.28)]
        for y in (1-h/2+.5,1+h/2-.5):
            p.append(box('gunmetal',(w/2-.48)*sign,y,0,1.06,1.08,4.56))
    return p


def canteen_parts(full):
    p = [box('olive',0,1,0,5.6,5.6,3.5),box('cloth',0,.9,0,6.35,4,3.2),
         box('army',0,1,0,4.6,5.8,3.9),box('iron',0,4.2,0,1.78,.65,1.78),
         box('black',0,4.72,0,2.05,.55,2.05),
         box('brass',0,.7,2.02,1.44,.81,.24)]
    for side in (-1,1):
        p.append(box('brown',side*2.08,1,0,.58,6,4.08))
    p += [box('dark',1.74,4.8,0,1.6,.33,.41),box('dark',2.45,3.84,0,.3,2,.41)]
    if full:
        p += drum('gunmetal',5.31,1.2,.72)
    else:
        p += drum('gunmetal',3.08,.82,.6,3.39)
    return p


def dynamite_parts(bundle):
    p = []
    for x in ((-2.21,0,2.21) if bundle else (0,)):
        p += drum('red',1.1,1.08,8,x)
        p += drum('dark',5.2,.95,.27,x)
    for y in (-1,3):
        p.append(box('gunmetal',0,y,0,6.72 if bundle else 2.26,.75,2.3))
    return p + [box('sand',0,5.88,0,.35,1.34,.35),
                box('sand',.39,6.44,0,1.08,.35,.35),box('ember',.96,6.47,0,.45,.5,.5)]


def molotov_parts():
    return (drum('glass',.68,1.84,6.8)+drum('army',4.42,1.39,.8)
            + drum('olive',6.08,.77,2.64)+drum('army',7.4,.96,.44)
            + drum('sand',1.2,1.9,2.79)+drum('red',1.42,1.97,.59)
            + [box('tape',0,7.88,0,1.4,.95,1.38),box('tape',-.74,7.57,0,1,1,.75),
               box('ember',-.46,8.96,0,1.45,1.62,1.24),box('glow',-.27,9.85,0,.72,1.24,.82),
               box('glow',-.62,8.74,.61,.8,1,.27)])


def bunker_parts():
    p = [box('gunmetal',0,1,0,8,6,2.3), box('black',0,1,0,7.51,5.45,2.58),
         box('army',-.73,1,1.31,5.5,4.5,.15),box('glass',-.73,1,1.4,5.14,4.14,.14),
         box('black',-3,5.6,0,.46,3.35,.55),box('brass',-3,7.23,0,.6,.54,.67)]
    for y,mat in [(2.6,'lime'),(1.45,'iron'),(.3,'iron'),(-.85,'ember')]:
        p.append(box(mat,2.79,y,1.38,.88,.68,.26))
    return p


def make_models():
    parts = dict(wknife=knife_parts('dark','edge',6.4), wknife2=knife_parts('black','gunmetal',7.3),
                 wknife3=knife_parts('olive','steel',8.4), wgrenade=grenade_parts('mk2'),
                 wgrenadem67=grenade_parts('m67'), wgrenadem67gold=grenade_parts('gold'),
                 wsmokegrenade=grenade_parts('smoke'), wflashbang=grenade_parts('flash'),
                 wmolotov=molotov_parts(), wsmallmedkit=medkit_parts('white',False),
                 wbigmedkit=medkit_parts('olive',True), wwatercanteenfull=canteen_parts(True),
                 wwatercanteenempty=canteen_parts(False), wbunkerlocator=bunker_parts(),
                 wdynamite=dynamite_parts(False), wdynamitebundle=dynamite_parts(True))
    parts['wbomb'] = (drum('steel',1,2.8,3.6)+drum('gunmetal',1,2.3,4.8)
                      + drum('black',1,1.45,5.6)+drum('iron',4.1,.81,.75)
                      + [box('brown',0,4.94,0,.47,1.3,.46),box('ember',0,5.7,0,.53,.5,.53)])
    parts['wpainkiller'] = (drum('white',.85,1.54,4.6)+drum('red',3.55,1.63,.88)
                            +drum('cyan',1,1.58,1.61)+[box('white',0,1,1.62,.65,.66,.23)])
    parts['wemergencybandage'] = [box('tape',0,1,0,6,4,2.3),box('white',0,1,0,4.3,4.22,2.38),
                                  box('red',0,1,1.2,.69,2,.18),box('red',0,1,1.2,2,.69,.22)]
    parts['wmre'] = [box('sand',0,1,0,6.3,7.5,1.65),box('brown',0,4.77,0,6.55,.61,1.13),
                    box('brown',0,-2.77,0,6.55,.61,1.13),box('label',0,.2,.9,4.39,2.76,.2)]
    for y in (.9,.4,-.1,-.6):
        parts['wmre'].append(box('dark',0,y,1.04,3.4,.21,.11))
    for k in (-1,1):
        parts['wmre'].append(box('dark',0,3,k*.84,4.9,.61,.12))
    return {name:build_model(name,boxes) for name,boxes in parts.items()}


def transform(rot, shift, scale):
    return dict(rotation=rot, translation=shift, scale=[scale]*3)


def build_model(name, parts):
    knife = name.startswith('wknife')
    big = name in ('wbigmedkit','wsmallmedkit','wbunkerlocator')
    scale = .43 if knife or big or name=='wmolotov' else .5
    # In first person the origin is the centre of the hand. Mirroring the blade
    # requires reversing the X axis, unlike the symmetrical upright objects.
    display = {}
    for hand, sign in [('righthand',1),('lefthand',-1)]:
        fp = [7,119 if sign==1 else -61,21*sign] if knife else [-9,-22,5]
        tp = [90,84 if sign==1 else -96,0] if knife else [90,0,0]
        if name == 'wbunkerlocator':
            fp = [-16,-26,0]
        display['firstperson_'+hand] = transform(fp,[-1.46,3.16 if knife else 5.2 if big else 4.23,0],scale)
        display['thirdperson_'+hand] = transform(tp,[0,-.55 if knife else 1.65,1.38 if knife else 1.55],.59 if knife else .64)
    display['ground'] = transform([0,0,0],[-1 if knife else 0,1,0],.48)
    display['fixed'] = transform([0,0,0],[-4 if knife else 0,-1,0],.7 if knife else 1)
    display['head'] = transform([0,0,0],[0,12,0],.67)
    sprite = 'warstuff:item/'+SPRITES.get(name,name)
    textures = {'particle':sprite,'layer0':sprite}
    elements = []
    for mat, xyz, whd in parts:
        textures[mat] = 'minecraft:block/'+MATS[mat]
        frm,to = [[round(8+p+s*d/2,4) for p,d in zip(xyz,whd)] for s in (-1,1)]
        faces = {f:dict(texture='#'+mat,uv=[0,0,8,8]) for f in ('north','south','east','west','up','down')}
        elements.append({'from':frm,'to':to,'faces':faces})
    base = dict(textures=textures,display=display,elements=elements,render_type='minecraft:solid')
    gui = {'parent':'minecraft:item/generated','textures':{'layer0':sprite}}
    return dict(loader='neoforge:separate_transforms',textures={'layer0':sprite,'particle':sprite},
                base=base,perspectives={'gui':gui},display=display)


def main():
    models = make_models()
    assert len(models)==20
    for name,model in models.items():
        base = model['base']
        assert base['elements'] and len(base['display']) == 7
        assert (OUT_DIR.parents[1]/'textures/item'/(SPRITES.get(name,name)+'.png')).exists()
        for el in base['elements']:
            for lo,hi in zip(el['from'],el['to']):
                assert -16 <= lo < hi <= 32, (name,el)
            for face in el['faces'].values():
                assert face['texture'][1:] in base['textures']
        path = OUT_DIR/(name+'.json')
        if '--test' in sys.argv:
            assert json.loads(path.read_text('utf8')) == model, name
        else:
            # One line per cuboid keeps generated diffs local.
            data = json.dumps(model, separators=(',',':')).replace('{"from":','\n    {"from":')
            path.write_text(data+'\n',encoding='utf8',newline='\n')
    print(len(models),'models OK')


if __name__ == '__main__':
    main()
