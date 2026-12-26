"""Pixel art for three field map sheets, five archive documents and the stamp."""
from equipment import ASSETS, emit, png
import math
import random

IDS = ('wtopographic','wrecondata','wofficerplan','worder','wsignallog','wpatrolroute','wflightlog','wclassified')
PALETTE = dict(k='322d23', d='60472e', b='996a3e', o='b48c56', m='d6b477', p='eacb91',
               l='f3dba5', w='ffebbf', i='3b473a', e='737140', g='899456', h='acb266',
               r='a03321', t='c44d2a', n='8e4126', a='447281', z='82a6a2', s='58655c')


def rect(x, y, w, h, c):
    for v in range(y, y + h):
        for u in range(x, x + w):
            if 0 <= u < len(grid[0]) and 0 <= v < len(grid):
                grid[v][u] = c


def line(x,y,u,v,c,w=1):
    count = max(abs(x-u), abs(y-v), 1)
    for i in range(count+1):
        rect(x+round((u-x)*i/count), y+round((v-y)*i/count), w, w, c)


def stamp(x,y,r):
    for i in range(360):
        angle = math.radians(i)
        for a in (r, r-2):
            if rnd.random() > .14:
                rect(x+round(math.cos(angle)*a),y+round(math.sin(angle)*a),1,1,'r')
    for i in range(5):
        a,b = [math.radians(i*72+q) for q in (-106,38)]
        u,v = [round(math.cos(k)*(r-4)) for k in (a,b)]
        f,g = [round(math.sin(k)*(r-4)) for k in (a,b)]
        line(x+u,y+f,x+v,y+g,'r',2)


def page(n):
    global grid
    grid = [['.']*32 for _ in range(32)]
    for y in range(2,30):
        left = (3 if n < 3 else 5) + (1 if (y//4 + n)%3==1 else 0)
        right = 28 - (y//3+n)%2 - max(0,7-y)
        if n < 3:
            right -= (y*7+n*2)%3
        for x in range(left, right+1):
            edge=min(x-left,right-x,y-2,29-y)
            grid[y][x] = 'k' if edge==0 else ('b' if edge==1 else rnd.choice('plllpppw'))
    rect(7,5,14,2,'i')
    rect(7,5,3,2,'r')
    rect(22,5,2,2,'o')
    if n < 3:
        for i in range(5):
            line(7,9+i*4,24,9+i*4,'m')
            line(7+i*4,9,7+i*4,25,'m')
        rect(8,10,6,4,'h')
        rect(11,12,5,4,'g')
        rect(8,21,5,4,'e')
        rect(19,19,5,5,'h')
        if n==0:
            for a,b in [((17,8),(19,12)),((19,12),(13,19)),((13,19),(17,26))]:
                line(*a,*b,'a',3)
                line(*a,*b,'z')
            line(8,14,10,11,'i')
            line(10,11,12,14,'i')
        if n==1:
            for x,y in [(9,20),(14,15),(21,10)]:
                line(x,y,x+4,y+4,'r',2)
                line(x+4,y,x,y+4,'r',2)
            rect(7,8,7,2,'s')
            rect(19,23,5,2,'i')
        if n==2:
            for x,y,w,h in [(9,11,9,4),(8,17,4,8),(15,17,9,8),(19,10,4,5)]:
                rect(x,y,w,h,'i')
                rect(x+1,y+1,w-2,h-2,'m')
            rect(18,20,5,5,'r')
            rect(20,19,1,7,'w')
            rect(17,22,7,1,'w')
        rect(5,25,4,1,'b')
        for i in range(n+1):
            rect(19+i*2,26,1,2,'d')
    else:
        for y in [10,12,14,17,19,22,24]:
            rect(9,y,rnd.randint(9,16),1,rnd.choice('bbde'))
        if n==3:
            rect(20,19,6,7,'n')
            rect(21,20,4,4,'t')
            rect(22,21,2,2,'o')
        elif n==4 or n==6:
            binding='e' if n==4 else 'a'
            rect(5,4,4,24,binding)
            rect(9,5,16,11,binding)
            if n==4:
                for h in range(4):
                    rect(12+h*3,12-h*2,2,2+h*2,'w')
            else:
                rect(16,6,2,9,'w')
                line(12,11,16,9,'w',2)
                line(17,9,21,11,'w',2)
                rect(14,14,6,1,'w')
        elif n==5:
            rect(8,9,17,17,'m')
            line(10,23,12,14,'i',2)
            line(12,14,20,18,'i',2)
            line(20,18,22,10,'r',2)
            for x,y in [(9,22),(11,13),(19,17),(21,9)]:
                rect(x,y,3,3,'r')
        else:
            rect(6,5,3,22,'r')
            rect(7,15,20,7,'n')
            rect(9,16,16,5,'t')
            for x in range(11,24,3):rect(x,17,2,3,'w')
    return [''.join(r) for r in grid]


if __name__ == '__main__':
    rnd=random.Random(360)
    for n,name in enumerate(IDS):
        emit(ASSETS/f'textures/item/{name}.png',png(page(n),PALETTE))
        emit(ASSETS/f'models/item/{name}.json', ('{\n  "parent": "minecraft:item/generated",\n  "textures": {"layer0": "warstuff:item/'+name+'"}\n}\n').encode())
    grid=[['.']*262 for _ in range(192)]
    for y in range(192):
        for x in range(262):
            d=min(x,261-x,y,191-y)
            if d < 2 and rnd.random()<.3:continue
            grid[y][x] = 'd' if d<2 else 'b' if d<4 else 'm' if d<6 or x in (14,130) or y==94 else rnd.choice('plllllllllll')
    for y in [30,96,161]:
        rect(6,y,5,6,'o')
        rect(6,y+1,4,4,'k')
    for y in (36,133,164):
        line(22,y,244,y,'b')
    stamp(218,105,20)
    emit(ASSETS/'textures/gui/recon_archive.png',png([''.join(r) for r in grid],PALETTE))
    grid=[['.']*40 for _ in range(40)]
    stamp(19,19,18)
    emit(ASSETS/'textures/gui/recon_stamp.png',png([''.join(r) for r in grid],PALETTE))
