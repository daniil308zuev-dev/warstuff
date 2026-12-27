"""Build the field radio sprite and its first-person case with inset display."""
import json
from equipment import ASSETS, emit, png, transform

PALETTE = dict(k='151a1c', d='283032', s='465353', l='82928a', w='ffffff',
               g='46523f', m='687354', h='98a475', b='192e2c',
               t='a5e89c', o='d27430', y='ffce66')
ICON = [
    '....k...........',
    '....w...........',
    '....s...........',
    '....d...........',
    '....d.....kkk...',
    '...klk.kk.oyk...',
    '..kshhhhhhhmdk..',
    '..khkkkkkkkmgk..',
    '..kmbbybbtbmgk..',
    '..kmbyyyttbmgk..',
    '..kmbbytttbmgk..',
    '..kgkkkkkkkgdk..',
    '..ksmgggggosdk..',
    '..kdskkkkksddk..',
    '..kddsssssdgdk..',
    '...kkkkkkkkkk...',
]


def build():
    sprite = 'warstuff:item/wfieldradio'
    elements = []

    def box(x1, y1, z1, x2, y2, z2, color):
        y, x = next((i, row.index(color)) for i, row in enumerate(ICON) if color in row)
        face = dict(texture='#art', uv=[x+.2, y+.2, x+.8, y+.8])
        faces = dict.fromkeys(('south', 'north', 'up', 'down', 'west', 'east'), face)
        elements.append(dict(zip(('from', 'to', 'faces'), ([x1,y1,z1], [x2,y2,z2], faces))))

    # Rubber bumpers, olive faceplate, raised edges around the glass.
    box(5, 4, 6.6, 11, 12.7, 9.4, 'g')
    box(5.15, 5, 9.4, 10.85, 12.4, 9.5, 'm')
    box(4.86, 4, 6.48, 11.14, 4.85, 9.55, 'd')
    box(5, 12.7, 6.65, 11, 12.94, 9.35, 'h')
    for x in (4.68, 10.86):
        box(x, 4.35, 6.5, x+.46, 12.62, 9.56, 'd')
        box(x, 12.62, 6.5, x+.46, 12.87, 9.56, 's')
        for y in (5, 5.9, 6.8, 7.7):
            box(x-.06, y, 6.47, x+.52, y+.45, 9.64, 's')
    box(5.2, 8.74, 9.5, 10.8, 12.18, 9.55, 'b')
    for x in (5.14, 10.56):
        box(x, 8.74, 9.55, x+.3, 12.18, 9.78, 'k')
    for y in (8.66, 11.94):
        box(5.14, y, 9.55, 10.86, y+.28, 9.78, 'd')
    # Speaker grille and amber status light.
    box(5.62, 5.1, 9.5, 10.38, 7.53, 9.58, 'k')
    for y in (5.36, 5.96, 6.56, 7.16):
        box(5.6, y, 9.58, 10.4, y+.32, 9.74, 's')
    box(5.65, 7.82, 9.5, 7.06, 8.28, 9.59, 'h')
    box(9.5, 7.82, 9.5, 10.33, 8.28, 9.66, 'o')
    box(9.58, 8.08, 9.66, 10.24, 8.28, 9.71, 'y')
    # Aerial with collar, tuning and squelch knobs, side switch.
    box(5.18, 12.94, 7.19, 6.75, 13.5, 8.76, 'k')
    box(5.4, 13.5, 7.4, 6.53, 14.26, 8.53, 's')
    box(5.63, 14.26, 7.62, 6.3, 18.48, 8.29, 'd')
    box(5.6, 18.48, 7.59, 6.33, 18.9, 8.32, 's')
    box(7.48, 12.94, 7.36, 8.54, 13.56, 8.42, 'd')
    box(9, 12.94, 7.02, 10.76, 13.55, 8.78, 'o')
    box(9, 13.55, 7.02, 10.76, 14.2, 8.78, 'd')
    box(9.68, 13.67, 8.78, 10.03, 14.2, 8.82, 'y')
    box(4.44, 9, 7.05, 4.68, 11.18, 8.92, 'o')
    # Battery cover, spring clip and catches visible from the front of the player.
    box(5.38, 5.12, 6.37, 10.62, 9.5, 6.6, 'd')
    box(5.62, 5.35, 6.31, 10.38, 9.25, 6.37, 'm')
    box(6.94, 7.42, 6.02, 9.06, 11.94, 6.6, 'k')
    box(7.18, 7.62, 5.95, 8.82, 11.6, 6.02, 's')
    box(7.18, 7.62, 5.84, 8.82, 8.02, 5.95, 'd')
    for x in (5.67, 9.83):
        box(x, 11.58, 6.42, x+.5, 12.08, 6.6, 'h')

    display = {}
    for side in ('lefthand', 'righthand'):
        display['firstperson_'+side] = transform([-19,-20,4], [-.31,2.07,-.34], .56)
        display['thirdperson_'+side] = transform([11,-27,3], [-.25,1.55,1.15], .55)
    display['fixed'] = transform([0,0,0], [0,-2,0], .88)
    display['ground'] = transform([0,0,0], [0,1,0], .45)
    base = dict(textures=dict(art=sprite, particle=sprite), display=display,
                elements=elements, render_type='minecraft:solid')
    gui = dict(parent='minecraft:item/generated', textures=dict(layer0=sprite))
    model = dict(loader='neoforge:separate_transforms', gui_light='front',
                 textures=dict(layer0=sprite, particle=sprite), base=base,
                 perspectives=dict(gui=gui), display=display)
    emit(ASSETS/'textures/item/wfieldradio.png', png(ICON, PALETTE))
    content = json.dumps(model, separators=(',', ':')).replace('{"from"', '\n    {"from"')
    emit(ASSETS/'models/item/wfieldradio.json', (content+'\n').encode())


if __name__ == '__main__':
    build()
