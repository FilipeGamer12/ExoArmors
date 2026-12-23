"""MK4 Ultimate: as formas prontas do editor de nanotecnologia e a Doca MK3. Designs originais."""
import json, math, sys
from pathlib import Path
from PIL import Image
sys.path.insert(0, str(Path(__file__).parent))
from exomodel import Model, Mat
P, Q, D, L = 0, 1, 2, 3                                             # cor 1, cor 2, grafite, luz
PLAIN, PANEL, HEX, VENTS, FIBER, LIGHT, GLASS, CIRC = range(8)
FLY, FIGHT = 1, 2
HEAD, CHEST, WAIST, RA, LA, RT, LT, RB, LB = range(9)
GROUPS = ('helmet', 'torso', 'back', 'shoulders', 'arms', 'belt', 'thighs', 'boots')
SIDE = {RA: LA, RT: LT, RB: LB}
class Set:
    def __init__(s, region): s.r, s.o, s.k = region, [], 0
    def b(s, x, y, z, w, h, d, c, m=PLAIN, rot=(0, 0, 0), when=0, step=True):
        if step: s.k += 1
        e = .02*(s.k*3 % 5); e = 0 if min(w, h, d) < .28 else e # recuo proprio de cada bloco: dois nunca ficam no mesmo plano
        s.o.append([s.r, m, when, c, *[round(v, 2) for v in (x+e, y+e, z+e, w-2*e, h-2*e, d-2*e)], *rot]); return s
    def m(s, x, y, z, w, h, d, c, m=PLAIN, rot=(0, 0, 0), when=0): # o par espelhado, na mesma parte do corpo
        s.b(x, y, z, w, h, d, c, m, rot, when); return s.b(-x-w, y, z, w, h, d, c, m, (rot[0], -rot[1], -rot[2]), when, False)
    def both(s): return s.o+[[SIDE[s.r], *q[1:4], round(-q[4]-q[7], 2), *q[5:11], -q[11], -q[12]] for q in s.o]

# ---------------------------------------------------------------- capacetes
def head(): return Set(HEAD).b(-3.8, -7.8, -3.7, 7.6, 7.6, 7.5, D, FIBER)
def helmets():
    a = head().b(-3.95, -8.1, -3.3, 7.9, 4, 7.4, P, PANEL).b(-1.1, -8.5, -3.6, 2.2, .7, 7.6, Q).b(-.35, -8.65, -3.2, .7, .3, 6.6, L, LIGHT)
    a.b(-3.3, -7.9, -4.3, 6.6, 2.6, .9, P, PLAIN, (8, 0, 0)).m(-3.9, -4.4, -4.25, 3.6, 4.1, .9, Q, PLAIN, (0, 7, 0)).b(-.5, -5, -4.75, 1, 4.4, .8, P).m(-3.5, -5.05, -4.5, 2.8, .62, .6, L, LIGHT, (0, 7, 9))
    a.b(-1.7, -1.7, -4.75, 3.4, 1.5, .7, D, VENTS).m(-4.35, -5.6, -1.6, .6, 4.2, 4, P, HEX).m(-4.5, -4.5, -.4, .3, 1.9, 1.9, L, CIRC).b(-3, -.5, -2.9, 6, .9, 5.8, D).b(-2.9, -4, 3.5, 5.8, 3.4, .7, Q, VENTS)
    b = head().b(-3.95, -8.1, -3.6, 7.9, 2.9, 7.7, P, PANEL).b(-3.9, -5.4, -4.5, 7.8, 3, 1.1, D, GLASS).m(-4.2, -5.4, -3.6, .6, 3, 3.6, D, GLASS).b(-3.7, -4, -4.65, 7.4, .3, .3, L, LIGHT).b(-3.6, -2.6, -4.2, 7.2, 2.4, .9, Q).b(-1.4, -1.6, -4.5, 2.8, 1.1, .5, D, VENTS).m(-4.15, -5.4, .1, .5, 4.4, 3.4, P, HEX).b(-3, -.5, -2.9, 6, .9, 5.8, D).b(-3.2, -5.2, 3.5, 6.4, 4.4, .7, P, PANEL)
    c = head().b(-3.95, -8.1, -3.7, 7.9, 7.4, 7.8, P, PANEL).b(-3.4, -8.5, -2.6, 6.8, .7, 5.8, P).b(-3.5, -5.6, -4.3, 7, 4.9, .8, Q).b(-3, -5, -4.5, 6, .8, .5, L, LIGHT).b(-.45, -4.3, -4.5, .9, 3.4, .5, L, LIGHT).m(-4.3, -4.9, -1.4, .6, 2.9, 2.9, Q, HEX).b(-3, -.5, -2.9, 6, .9, 5.8, D)
    d = head().b(-3.95, -8.1, -3.5, 7.9, 4.4, 7.6, P, PANEL).b(-.55, -9, -3.7, 1.1, 1.3, 7.6, Q).b(-.2, -8.4, -4.2, .4, 3, .7, L, LIGHT).m(-4.2, -4.4, -4.3, 2.5, 4.9, 3.2, P, PLAIN, (0, 4, 0)).b(-1.7, -3.6, -4, 3.4, 3.6, .7, D, VENTS).m(-3.3, -5, -4.35, 2.7, .8, .7, L, LIGHT, (0, 0, 12)).b(-3.9, -5.9, -4.2, 7.8, 1, .8, Q, PLAIN, (6, 0, 0)).b(-3, -.5, -2.9, 6, .9, 5.8, D)
    e = head().b(-3.95, -8.05, -3.95, 7.9, 7.6, 7.9, P, HEX).b(-3.4, -8.4, -3.4, 6.8, .6, 6.8, P).b(-4.05, -4.6, -4.05, 8.1, .5, 5, L, LIGHT).b(-3, -.5, -2.9, 6, .9, 5.8, D)
    return [('ultimate', a), ('visor', b), ('sentinel', c), ('knight', d), ('blank', e)]

# ---------------------------------------------------------------- peito e costas
def body(): return Set(CHEST).b(-4, 0, -2, 8, 9.8, 4, D, FIBER).b(-3.1, -.6, -2.4, 6.2, 1, 4.8, D)
def torsos():
    a = body().m(-4.3, .4, -2.95, 4, 3.6, 1.1, P, PANEL, (0, 7, 0)).m(-3.9, 3.9, -2.7, 3.2, 1.9, .9, Q, PLAIN, (0, 5, 5)).b(-.55, .5, -3.15, 1.1, 5.6, .9, D).b(-.25, .9, -3.3, .5, 4.7, .4, L, LIGHT).m(-1.5, 1.7, -3.35, 1, .35, .5, L, LIGHT, (0, 0, 32))
    for i in range(3): a.b(-3.1+i*.2, 6+i*1.25, -2.3, 6.2-i*.4, 1.05, .7, P if i % 2 == 0 else Q)
    a.m(-4.3, 1, -1.6, .5, 4.6, 3.4, P, HEX).m(-4.2, 6, -1.3, .4, 3, 2.6, D, VENTS).b(-3.7, .2, 1.8, 7.4, 6.6, .8, P, PANEL)
    b = body(); [b.m(-3.9+i*.15, .4+i*1.8, -2.6+i*.04, 3.75-i*.15, 1.7, .8, P if i % 2 == 0 else Q, HEX, (-6, 5, 0)) for i in range(5)]; b.b(-.2, .6, -2.75, .4, 8.6, .4, L, LIGHT).b(-3.7, .2, 1.8, 7.4, 8.6, .7, P, HEX)
    c = body().b(-4.5, .2, -3.2, 9, 5.2, 1.4, P, PANEL).m(-4.7, 4.9, -2.8, 3.4, 1.4, 1.2, Q).b(-1.5, 1.5, -3.6, 3, 2.4, .6, D, GLASS).b(-1.1, 1.9, -3.75, 2.2, 1.6, .3, L, CIRC).b(-3.5, 6.2, -2.6, 7, 3.3, 1, P, PANEL).b(-4.4, .2, 1.8, 8.8, 7, 1, P, PANEL).m(-4.6, .8, -1.8, .7, 5, 3.6, Q, VENTS)
    d = body().b(-3.6, .5, -2.4, 7.2, 8.8, .6, P, CIRC).m(-4.2, .3, -2.6, 1.3, 9, 4.9, P).m(-2.7, .6, -2.65, .25, 8.6, .3, L, LIGHT).b(-3.6, .5, 1.8, 7.2, 8.6, .5, P, CIRC)
    return [('ultimate', a), ('scales', b), ('titan', c), ('circuit', d)]
def backs():
    a = Set(CHEST).b(-1.2, .4, 2.5, 2.4, 6.6, .8, Q, PANEL).b(-.3, .8, 3.2, .6, 5.8, .3, L, LIGHT).m(-3, 1, 2.5, 1.5, 3, .7, D, VENTS)
    for i, (ln, an, y) in enumerate(((9.5, 58, 1.2), (8, 78, 2.6), (6.4, 100, 4))): # laminas que nascem no voo, de dentro para fora
        r = math.radians(an); cx = -(1.7+math.sin(r)*ln/2); cy = y-math.cos(r)*ln/2
        a.m(cx-.9, cy-ln/2, 3.1+i*.3, 1.8, ln, .35, P if i != 1 else Q, PLAIN, (0, 0, -an), FLY).m(cx-.15+math.cos(r)*.75, cy-ln/2+.3+math.sin(r)*.75, 3.05+i*.3, .3, ln-.6, .5, L, LIGHT, (0, 0, -an), FLY)
    b = Set(CHEST).b(-1, .3, 2.5, 2, 7, .8, D, VENTS).m(-3.6, .6, 2.4, 2.4, 5.6, 2, P, PANEL).m(-3.2, 6, 2.7, 1.6, 1, 1.4, D).m(-2.9, 6.8, 3, 1, .5, .8, L, LIGHT).m(-3, 1.2, 4.2, 1.2, 3, .4, Q)
    c = Set(CHEST); [c.b(-1+i*.08, .5+i*1.5, 2.4, 2-i*.16, 1.2, 1-i*.06, P if i % 2 == 0 else Q).b(-.3, .7+i*1.5, 3.2-i*.05, .6, .8, .4, L, LIGHT) for i in range(6)]
    d = Set(CHEST).b(-1.3, .4, 2.5, 2.6, 5, .7, Q, PANEL)
    for i in range(3): d.m(-4.2+i*.5, .8+i*1.9, 2.9+i*.2, 3.4, 1.3, .4, P, HEX, (0, 16, -14-i*6)).m(-4.3+i*.5, 2+i*1.9, 2.95+i*.2, 3.4, .2, .45, L, LIGHT, (0, 16, -14-i*6), FLY)
    return [('wings', a), ('thrusters', b), ('spine', c), ('fins', d), ('none', Set(CHEST))]

# ---------------------------------------------------------------- bracos (o direito; o esquerdo e espelhado)
def shoulders():
    a = Set(RA).b(-3.5, -2.7, -2.4, 4.2, 2.6, 4.8, P, PANEL, (0, 0, -6)).b(-3.1, -3.15, -1.9, 3.4, .7, 3.8, Q, PLAIN, (0, 0, -6)).b(-3.35, -.2, -2.2, 3.4, 1.3, 4.4, P, HEX).b(-3.55, -.35, -1.9, .4, .35, 3.8, L, LIGHT)
    b = Set(RA).b(-4.3, -3.6, -2.9, 5.2, 4.2, 5.8, P, PANEL).b(-4.6, -2.8, -1.9, .5, 2.6, 3.8, Q, HEX).b(-3.9, .4, -2.6, 4.2, 1, 5.2, Q).b(-4.7, -1.7, -1.5, .3, .4, 3, L, LIGHT)
    c = Set(RA).b(-3.4, -2.5, -2.3, 4, 2.2, 4.6, P, PANEL).b(-3.2, -.4, -2.1, 3.4, 1.1, 4.2, Q)
    c.b(-3.2, -4.4, -2.6, 2.2, 1.8, 5, D, PANEL, (0, 0, 0), FIGHT).b(-2.8, -4, -4.2, 1.4, 1.1, 1.8, Q, PLAIN, (0, 0, 0), FIGHT).b(-2.5, -3.7, -4.5, .8, .5, .5, L, LIGHT, (0, 0, 0), FIGHT)
    return [('ultimate', a), ('titan', b), ('cannons', c), ('none', Set(RA))]
def arms():
    def base(): return Set(RA).b(-2.6, -1.6, -1.6, 3.2, 11, 3.2, D, FIBER).b(-2.4, 8.7, -1.5, 2.8, 2, 3, D, PANEL)
    a = base().b(-2.95, 1.6, -1.8, 3.6, 1.6, 3.6, Q, PANEL).b(-3.1, 4.3, -2.1, 4.1, 4.2, 4.2, P, PANEL).b(-3.45, 4.7, -1.1, .6, 3.4, 2.2, Q).b(-3.6, 5, -.2, .3, 2.8, .4, L, LIGHT).b(-2.7, 8.3, -1.9, 3.4, .7, 3.8, Q).b(-2.6, 9, -1.75, 1.6, 1.4, .4, P)
    b = base().b(-3.5, 3.6, -2.6, 5, 5.2, 5.2, P, PANEL).b(-3.8, 4.4, -1.6, .5, 3.4, 3.2, Q, VENTS).b(-3.2, 8.6, -2.3, 4.2, 1.5, 4.6, Q).b(-2.9, 1.2, -1.9, 3.7, 1.6, 3.8, P, HEX).b(-3, 3.2, -2.75, 4, .3, .4, L, LIGHT)
    c = base().b(-2.9, 4.4, -2, 3.8, 4, 4, P, PANEL).b(-3.3, 4.6, -.8, .6, 3.6, 1.6, Q).b(-2.9, 1.7, -1.8, 3.6, 1.3, 3.6, Q).b(-3.45, 7.6, -.5, .35, 7, 1, Q, PLAIN, (0, 0, 0), FIGHT).b(-3.5, 7.8, -.75, .3, 6.6, .3, L, LIGHT, (0, 0, 0), FIGHT)
    d = base(); [d.b(-2.8, 1.5+i*1.9, -1.85, 3.6, 1.2, 3.7, P if i % 2 == 0 else Q) for i in range(4)]; d.b(-2.95, 1.6, -.2, .3, 6.8, .4, L, LIGHT)
    return [('ultimate', a), ('titan', b), ('blade', c), ('bands', d)]

# ---------------------------------------------------------------- cintura, pernas e botas
def belts():
    def base(): return Set(WAIST).b(-3.8, 9.6, -2.1, 7.6, 1.8, 4.2, D, PANEL)
    a = base().b(-1.1, 9.5, -2.65, 2.2, 2.4, .7, Q).b(-.3, 9.8, -2.8, .6, 1.4, .3, L, LIGHT).m(-4.15, 10, -1.7, .7, 2.8, 3.4, P, HEX, (0, 0, 4)).b(-2.6, 9.7, 2, 5.2, 1.5, .5, P)
    b = base().b(-3.9, 9.7, -2.4, 7.8, 1, 4.8, P).b(-.9, 9.5, -2.7, 1.8, 1.5, .5, L, CIRC)
    c = base().b(-1.6, 10, -2.6, 3.2, 3.6, .6, P, PANEL).m(-4.3, 9.8, -2, .8, 4, 4, P, PANEL, (0, 0, 6)).b(-2.4, 10, 2, 4.8, 3.4, .6, P, PANEL).b(-3.9, 9.5, -2.3, 7.8, .5, 4.6, Q)
    return [('ultimate', a), ('slim', b), ('tassets', c)]
def thighs():
    def base(): return Set(RT).b(-1.8, -1.2, -1.8, 3.6, 8.6, 3.6, D, FIBER)
    a = base().b(-2.1, .6, -2.25, 3.9, 4, 4.3, P, PANEL).b(-2.35, 1, -.9, .5, 3.4, 2, Q, VENTS).b(-1.5, 5, -2.45, 3, 1.8, 1, Q).b(-.2, 5.2, -2.6, .4, 1.4, .3, L, LIGHT)
    b = base().b(-2.4, .3, -2.5, 4.4, 4.9, 4.8, P, PANEL).b(-1.8, 5, -2.8, 3.5, 2.1, 1.4, Q, PANEL).b(-2.6, 1, -.3, .4, 3, .6, L, LIGHT)
    c = base(); [c.b(-2, .6+i*1.5, -2.1, 3.8, 1.2, 3.9, P if i % 2 == 0 else Q) for i in range(3)]; c.b(-1.3, 5.2, -2.3, 2.6, 1.5, .8, P, HEX)
    return [('ultimate', a), ('titan', b), ('bands', c)]
def boots():
    def base(): return Set(RB).b(-1.75, 6.9, -1.75, 3.5, 4, 3.5, D, FIBER)
    a = base().b(-2.1, 7, -2.2, 4, 3.6, 4.2, P, PANEL).b(-1.4, 7.3, -2.45, 2.6, 2.9, .5, Q).b(-.2, 7.6, -2.6, .4, 2.4, .3, L, LIGHT).b(-2.15, 10.3, -3, 4.1, 1.6, 5.1, P).b(-1.8, 10.6, -3.4, 3.4, 1.3, .7, Q).b(-1.4, 11.85, -1.9, 2.6, .25, 3.2, L, LIGHT).b(-1.2, 7.6, 1.9, 2.2, 2.4, .6, D, VENTS)
    b = base().b(-2.5, 6.7, -2.6, 4.7, 3.6, 5, P, PANEL).b(-2.6, 10, -3.6, 4.9, 2, 6.2, Q, PANEL).b(-2.1, 10.2, -3.9, 3.9, 1.4, .6, P).b(-1.5, 11.85, -2.4, 2.8, .25, 3.8, L, LIGHT)
    c = base().b(-1.95, 7.2, -2, 3.7, 3, 3.8, P, HEX).b(-2, 10.3, -2.8, 3.8, 1.6, 4.8, P).b(-2.1, 10.6, -2.9, 4, .3, 5, L, LIGHT)
    return [('ultimate', a), ('titan', b), ('light', c)]

def presets():
    out = []
    for g, l in zip(GROUPS, (helmets(), torsos(), backs(), shoulders(), arms(), belts(), thighs(), boots())):
        out.append(dict(id=g, variants=[dict(id=n, boxes=s.both() if s.r in SIDE else s.o) for n, s in l]))
    return out

# ---------------------------------------------------------------- ferramentas: em pe, com o punho moldado na base (y cresce para baixo, de -11 a 11)
def tools():
    def grip(top=8): return Set(HEAD).b(-1.7, 5, -1.7, 3.4, 5.5, 3.4, P, PANEL).b(-1.95, 7.6, -1.95, 3.9, 1.1, 3.9, Q).b(-.75, -top, -.75, 1.5, top+5.5, 1.5, D, FIBER).b(-.2, 1-top, -.95, .4, top+3.5, 1.9, L, LIGHT)
    pick = grip().b(-2, -10.4, -1.2, 4, 3.4, 2.4, P, PANEL).m(-6, -9.9, -.9, 4.4, 1.9, 1.8, Q, PLAIN, (0, 0, -14)).m(-9.3, -8.4, -.6, 4, 1.3, 1.2, P, PLAIN, (0, 0, -34)).m(-6, -9.95, -1, 3.6, .3, 2, L, LIGHT, (0, 0, -14))
    axe = grip().b(-1.6, -10.2, -1.1, 3.2, 5.6, 2.2, P, PANEL).b(1.2, -10.8, -.7, 3.4, 6.6, 1.4, Q).b(4.2, -11.6, -.4, 2, 8.2, .8, P).b(6, -11.4, -.2, .4, 7.8, .4, L, LIGHT).b(-3.2, -9.2, -.8, 1.8, 3.2, 1.6, P)
    shovel = grip(6).b(-1.4, -6.8, -1, 2.8, 2, 2, P, PANEL).b(-2.7, -11, -.6, 5.4, 4.6, 1.2, Q).b(-1.7, -13, -.5, 3.4, 2.4, 1, P).b(-.2, -12.6, -.75, .4, 6, 1.5, L, LIGHT)
    hoe = grip().b(-1.5, -10.2, -1.1, 3, 3, 2.2, P, PANEL).b(1.2, -10, -.8, 6.4, 1.8, 1.6, Q).b(6.4, -9.2, -.7, 1.4, 3.6, 1.4, P).b(1.4, -10.3, -.3, 5.8, .4, .6, L, LIGHT)
    shears = grip(6).b(-1.5, -6.4, -1, 3, 2, 2, P, PANEL).m(-2.3, -12.4, -.4, 1.5, 6.6, .8, Q, PLAIN, (0, 0, 9)).m(-1, -12, -.5, .25, 5.8, 1, L, LIGHT, (0, 0, 9))
    light = grip(6).b(-1.7, -8, -1.3, 3.4, 3, 2.6, P, PANEL).m(-1.6, -10.4, -.5, .7, 2.6, 1, Q).b(-.4, -10, -.4, .8, 1.6, .8, L, LIGHT)
    brush = grip(6).b(-1.3, -7.6, -1.3, 2.6, 2.2, 2.6, P, PANEL).b(-1.7, -8.4, -1.7, 3.4, 1, 3.4, Q); [brush.b(-1.4+i*.6, -11.4, -1.4+j*1.05, .4, 3.2, .4, L if (i+j) % 3 == 0 else Q, LIGHT if (i+j) % 3 == 0 else PLAIN) for i in range(5) for j in range(3)]
    rod = grip(6).b(-.5, -12, -.5, 1, 6.4, 1, Q).b(-.3, -16.4, -.3, .6, 4.6, .6, P).b(.9, 1, -1, 1.6, 2.4, 2, P, PANEL).b(-.4, -16.8, -.4, .8, .5, .8, L, LIGHT)
    return [dict(id=n, boxes=s.o) for n, s in (('pickaxe', pick), ('axe', axe), ('shovel', shovel), ('hoe', hoe), ('shears', shears), ('lighter', light), ('brush', brush), ('rod', rod))]

# ---------------------------------------------------------------- Doca MK3
def nano_dock():
    """Plataforma 3x3 de vidro negro: elevador no centro, dois bracos finos atras e, nos quatro cantos, os ninhos dos nanobos."""
    TE = (70, 255, 200)
    m = Model('nano_dock', dict(glass=Mat((20, 24, 32), 2, 8), deck=Mat((32, 37, 48), 2, 14), plate=Mat((52, 59, 74), 2, 18), silver=Mat((176, 185, 198), 2, 26), dark=Mat((16, 18, 24), 2, 8), pit=Mat((8, 10, 13), 1, 2),
        lamp=Mat(TE, glow=TE), weld=Mat((210, 255, 240), glow=(210, 255, 240)), screen=Mat((6, 14, 16), 1, 4)), roots={r: (0, 0, 0) for r in ('platform', 'plate', 'door', 'mini', 'hatch', 'arm', 'mast', 'console', 'crate', 'lid')})
    B = 'bolts'; SV = ('seam', .5, True); HX = ('hex', (60, 74, 92), .55); HL = ('hex', TE, .35); SH = ('seam', .5)
    p = m['platform']
    p.box(-8, 0, -24, 16, 5, 16, 'glass', top=HX, north='vents') # frente
    for s in (-1, 1): p.box(-24 if s < 0 else 8, 0, -8, 16, 5, 16, 'glass', top=HX, west='vents', east='vents')
    p.box(-4, 0, 8, 8, 5, 16, 'glass', top=HX, south='vents')
    for s in (-1, 1): # poco dos bracos, atras
        x = -14 if s < 0 else 4
        p.box(x, 4.4, 13, 10, .6, 10, 'pit').box(x, 0, 8, 10, 5, 5, 'deck', top=B).box(x, 0, 23, 10, 5, 1, 'deck')
    for sx in (-1, 1):
        for sz in (-1, 1): # ninhos: moldura e poco de 6x6 no canto, centrados em 18.5
            cx, cz = sx*18.5, sz*18.5; w0 = 10 if sz > 0 else 16; x0 = (14 if sx > 0 else -24) if sz > 0 else (8 if sx > 0 else -24); z0 = 8 if sz > 0 else -24
            p.box(cx-3, 4.4, cz-3, 6, .6, 6, 'pit'); hx0, hx1, hz0, hz1 = cx-3, cx+3, cz-3, cz+3
            p.box(x0, 0, z0, hx0-x0, 5, 16, 'deck', top=B).box(hx1, 0, z0, x0+w0-hx1, 5, 16, 'deck').box(hx0, 0, z0, 6, 5, hz0-z0, 'deck', top=B).box(hx0, 0, hz1, 6, 5, z0+16-hz1, 'deck')
            for k in (-1, 1): p.box(cx-3.7, -.22, cz+k*3.5-.25, 7.4, .5, .5, 'lamp').box(cx+k*3.5-.25, -.2, cz-3.2, .5, .5, 6.4, 'lamp')
    for s in (-1, 1): p.box(-8 if s < 0 else 7, -.15, -8, 1, 5.1, 16, 'silver').box(-7, -.15, -8 if s < 0 else 7, 14, 5.1, 1, 'silver') # aro do elevador
    p.box(-7, 4.4, -7, 14, .6, 14, 'pit')
    for s in (-1, 1): p.box(-6.6, 4.3, s*5-.3, 13.2, .3, .6, 'lamp').box(s*12-.2, -.18, -14, .4, .4, 24, 'lamp').box(-7, -.18, s*8.9-.2, 14, .4, .4, 'lamp')
    p.box(-11.8, -.16, -14.2, 23.6, .4, .4, 'lamp')
    for s in (-1, 1): p.box(-24.3, 1.8, -24.3 if s < 0 else 23.6, 48.6, 1.2, .7, 'silver').box(-24.3 if s < 0 else 23.6, 1.8, -23.6, .7, 1.2, 47.2, 'silver').box(-24.36, 3.4, -24.4 if s < 0 else 23.9, 48.7, .35, .5, 'lamp')
    d = m['plate']; d.box(-6.8, .1, -6.8, 13.6, 1, 13.6, 'deck', top=HL).box(-1.6, 1.1, -1.6, 3.2, 60, 3.2, 'silver', north=SV, south=SV)
    for s in (-1, 1): d.box(-5, -.1, s*6-.2, 10, .4, .4, 'lamp').box(s*6-.2, -.1, -5, .4, .4, 10, 'lamp')
    m['door'].box(-6.9, .35, -6.9, 6.9, .7, 13.8, 'glass', top=HX).box(-.55, .2, -5.6, .4, .3, 11.2, 'lamp')
    m['mini'].box(-3, .15, -3, 3, .5, 6, 'plate', top=SH).box(-.35, .05, -2.2, .25, .3, 4.4, 'lamp') # meia porta; a outra e o mesmo desenho girado
    h = m['hatch']; h.box(-5, .1, -5, 5, .7, 10, 'plate', top=[HX, B]); h.child('hatch2').box(0, .1, -5, 5, .7, 10, 'plate', top=[HX, B])
    k = m['console']; k.box(-2.4, -.8, -2.4, 4.8, .8, 4.8, 'silver').box(-.8, -10.6, -.5, 1.6, 9.8, 1, 'dark').box(-.25, -10.4, -.7, .5, 9.4, .3, 'lamp')
    c = k.child('panel', (0, -12.4, 0), (-32, 0, 0)); c.box(-5.6, -3.7, -.7, 11.2, 7.4, 1.1, 'plate', south='vents').box(-4.7, -3, -1.05, 9.4, 6, .4, 'screen').box(-5.8, 3.8, -1, 11.6, .4, 1.5, 'lamp').box(-5.8, -4.1, -1, 11.6, .35, 1.5, 'silver')
    q = m['crate']; q.box(-6, -9, -5, 12, 9, 10, 'deck', north=[HL], south=[HL], west=HL, east=HL)
    for s in (-1, 1): q.box(s*4.6-.6, -9.3, -5.3, 1.2, 9.2, 10.6, 'silver')
    q = m['lid']; q.box(-6.2, -2.2, -10.2, 12.4, 2.2, 10.4, 'glass', top=HX).box(-3, -1.4, -10.6, 6, .5, .5, 'lamp')
    a = m['arm']; a.box(-3, -2.6, -3, 6, 3.2, 6, 'plate', north=B, south=B).box(-2.1, -5, -2.1, 4.2, 2.6, 4.2, 'silver').box(-3.15, -1.4, -3.15, 6.3, .4, 6.3, 'lamp')
    u = a.child('upper', (0, -5, 0)); u.box(-1.9, -1.9, -1.9, 3.8, 3.8, 3.8, 'dark', west=HL, east=HL).box(-1.05, -17, -1.2, 2.1, 15.6, 2.4, 'silver', north=SV, south=SV).box(-1.25, -14, -.35, 2.5, 10, .7, 'lamp').box(-1.4, -9, -1.6, 2.8, 3, 3.2, 'plate')
    f = u.child('fore', (0, -18, 0)); f.box(-1.7, -1.7, -1.7, 3.4, 3.4, 3.4, 'dark', west=HL, east=HL).box(-.85, -16, -.95, 1.7, 14.6, 1.9, 'silver', north=SV, south=SV).box(-1.05, -13, -.3, 2.1, 9, .6, 'lamp').box(-1.2, -15.4, -1.3, 2.4, 2.2, 2.6, 'plate')
    g = f.child('grip', (0, -17, 0)); g.box(-1.5, -1, -1.5, 3, 1.8, 3, 'dark').box(-.4, -1.7, -.4, .8, .8, .8, 'weld')
    g.child('claw1', (-1.2, -.9, 0)).box(-.45, -3.4, -.7, .8, 3.5, 1.4, 'silver'); g.child('claw2', (1.2, -.9, 0)).box(-.35, -3.4, -.7, .8, 3.5, 1.4, 'silver')
    q = m['mast']; q.box(-1.6, -9, -1.6, 3.2, 9, 3.2, 'dark', north=HL, south=HL, west=HL, east=HL).box(-2, -9.8, -2, 4, .8, 4, 'silver').box(-.5, -11.4, -.5, 1, 1.6, 1, 'lamp')
    return m

# ---------------------------------------------------------------- previa com o motor em Python
COL = ((38, 46, 66), (180, 189, 204), (32, 35, 42), (60, 255, 180))
def model(pick, fly=False, fight=False, paint=True):
    mats = {}
    for i, c in enumerate(COL[:3]):
        for m in range(8): mats[f'{i}{m}'] = Mat(c, 3, 20)
        mats[f'{i}{LIGHT}'] = Mat(COL[3], glow=COL[3])
    for m in range(8): mats[f'3{m}'] = Mat(COL[3], glow=COL[3])
    M = Model('mk4', mats); par = {HEAD: 'head', CHEST: 'body', WAIST: 'body', RA: 'right_arm', LA: 'left_arm', RT: 'right_leg', LT: 'left_leg', RB: 'right_leg', LB: 'left_leg'}; k = 0; M.src = {}
    fx = {PANEL: ['bolts', ('seam', .6)], HEX: ('hex', (12, 14, 18), .5), VENTS: 'vents', FIBER: ('hex', (14, 15, 19), .6), CIRC: ('hex', COL[3], .5), GLASS: ('glass', COL[3])}
    for r, m, w, c, x, y, z, a, b, d, rx, ry, rz in pick:
        if w == FLY and not fly or w == FIGHT and not fight: continue
        k += 1; M.src[f'q{k}'] = (r, x, y, z, a, b, d, rx, ry, rz); q = M.part(f'q{k}', par[r], (x+a/2, y+b/2, z+d/2), (rx, ry, rz)); f = fx.get(m); q.box(-a/2, -b/2, -d/2, a, b, d, f'{c}{m}', **({s: f for s in ('north', 'south', 'east', 'west')} if f else {}))
    if paint: M.pack(); M.paint()
    return M
def default(G, idx=0): return [b for g in G for b in g['variants'][min(idx, len(g['variants'])-1)]['boxes']]

def settle(G):
    """Procura faces no mesmo plano em combinacoes sorteadas do modo simples e recua a menor, junto com o par espelhado."""
    import random; rnd = random.Random(4); legs = {RT, LT, RB, LB}; clean = 0; left = 0
    for turn in range(40):
        pick = [b for g in G for b in rnd.choice(g['variants'])['boxes']]; M = model(pick, True, True, False); done = set(); left = 0
        for n1, n2, _, c, ax, hi, *_ in M.fights():
            a, b = M.src[n1], M.src[n2]
            if a[0] in legs and b[0] in legs and a[0] % 2 != b[0] % 2: continue # pernas encostadas: mesma cor, nao pisca
            left += 1; big = lambda q: q[4]*q[5]*q[6]; t = a if big(a) <= big(b) else b
            if (t, ax, hi) in done: continue
            done.add((t, ax, hi)); tw = (SIDE.get(t[0]) or {v: k for k, v in SIDE.items()}.get(t[0], t[0]), round(-t[1]-t[4], 2), *t[2:8], -t[8] or 0, -t[9] or 0)
            for g in G:
                for v in g['variants']:
                    for q in v['boxes']:
                        for w, h in ((t, hi), (tw, hi if ax else 1-hi)):
                            if q[0] == w[0] and all(abs(q[4+i]-w[1+i]) < .006 for i in range(9)) and q[7+ax] > .15:
                                q[7+ax] = round(q[7+ax]-.03, 2)
                                if not h: q[4+ax] = round(q[4+ax]+.03, 2)
                                break
        clean = clean+1 if not left else 0
        if clean >= 10: break
    return left

if __name__ == '__main__':
    root = Path(__file__).parent.parent; res = root/'src/main/resources/assets/exoarmors'; prev = Path(sys.argv[1]); G = presets()
    (res/'nano').mkdir(exist_ok=True); (res/'nano/presets.json').write_text(json.dumps(dict(groups=G), separators=(',', ':')))
    print('caixas do padrao:', len(default(G)), '| variantes:', [len(g['variants']) for g in G])
    print('planos coincidentes que sobraram:', settle(G)); (res/'nano/presets.json').write_text(json.dumps(dict(groups=G, tools=tools()), separators=(',', ':')))
    W = 560; sh = Image.new('RGBA', (W*4, W*2), (92, 104, 118, 255)); fly = {'right_arm': (8, 0, 24), 'left_arm': (8, 0, -24)}
    views = [(default(G), -28, 0, 0), (default(G), 152, 0, 0), (default(G), 160, 1, 0), (default(G), 20, 0, 1), (default(G, 1), -28, 0, 0), (default(G, 2), -28, 0, 1), (default(G, 3), -28, 0, 0), (default(G, 4), 150, 1, 0)]
    ims = [model(b, f, a).render(W-10, y, 8) for b, y, f, a in views]
    for i, im in enumerate(ims): sh.alpha_composite(im, (i % 4*W+5, i//4*W+5))
    sh.convert('RGB').save(prev/'nano.png')
    d = nano_dock(); d.export(res); print('doca: atlas', d.size, 'coincidentes', len(d.fights())); d.render(256, 30, -28, only=['platform']).resize((64, 64), Image.LANCZOS).save(res/'textures/item/nano_dock.png')
    im = Image.new('RGBA', (1500, 900), (92, 104, 118, 255)); im.alpha_composite(d.render(880, 30, -30, only=['platform', 'hatch', 'console', 'mast']), (0, 0)); im.alpha_composite(d.render(440, 30, 8, only=['arm']), (880, 0))
    for i, q in enumerate(tools()): im.alpha_composite(model([b for b in q['boxes']]).render(150, 20, 6), (880+i % 4*152, 450+i//4*200))
    im.convert('RGB').save(prev/'nanodock.png')
    q = model(default(G)); q.render(256, -28, 14, only=['head']).resize((64, 64), Image.LANCZOS).save(res/'textures/item/mk4_helmet.png')
    for piece, rg in (('chestplate', (CHEST, RA, LA)), ('leggings', (WAIST, RT, LT)), ('boots', (RB, LB))): model([b for b in default(G) if b[0] in rg]).render(256, -28, 14).resize((64, 64), Image.LANCZOS).save(res/f'textures/item/mk4_{piece}.png')
