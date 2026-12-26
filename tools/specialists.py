"""Armaduras especialistas: MK1.5 Toupeira (escavacao), MK2.6 DeepSea (mar) e MK3.6 Operaria (construcao), mais a abelha e o arpao. Designs originais."""
import sys
from pathlib import Path
from PIL import Image
sys.path.insert(0, str(Path(__file__).parent))
from exomodel import Model, Mat, SLOTS
B, SH, SV, HZ = 'bolts', ('seam', .5), ('seam', .5, True), ('hazard',)
AMBER, AQUA, HONEY = (255, 176, 64), (96, 240, 214), (255, 196, 72)

def slim(m, root, kx, kz, cx=0):
    """Afina tudo o que pende de uma parte principal, em largura e profundidade, em torno de x = cx."""
    def go(n, c):
        for q in [q for q in m.parts.values() if q.parent == n]:
            turned = abs(q.rot[1]) > 45; x, y, z = q.pivot; q.pivot = (c+(x-c)*kx, y, z*kz)
            for b in q.cubes: o = c if n == root else 0; (b['o'][0], b['o'][2]) = (o+(b['o'][0]-o)*kx, b['o'][2]*kz); b['s'][0] *= kx; b['s'][2] *= kz
            go(q.name, 0)
    go(root, cx)

def mk15():
    """Mineradora parruda: tronco de barril em placas grossas sobrepostas, gola alta, ombreiras enormes, faixa escura na barriga e saia de blindagem. Capacete de obra com lampada, oculos, broca na esquerda e garra na direita."""
    m = Model('mk15', dict(gold=Mat((232, 158, 40), 5, 36), rust=Mat((204, 98, 30), 5, 32), iron=Mat((96, 100, 104), 5, 28), dark=Mat((38, 41, 45), 3, 14), quilt=Mat((50, 54, 58), 4, 16), hide=Mat((112, 72, 40), 5, 18),
        steel=Mat((166, 170, 172), 5, 34), lamp=Mat(AMBER, glow=AMBER), glass=Mat((16, 14, 12), 1, 8)))
    def studs(q, z, *at, r=1.2): # parafusos grandes, em relevo
        for x, y in at: q.box(x-r/2, y-r/2, z-.45, r, r, .6, 'steel')
    h = m['head'] # baixa e larga, afundada na gola
    h.box(-4.1, -7.4, -4, 8.2, 7.2, 8.1, 'quilt').box(-4.7, -8.6, -4.7, 9.4, 2.9, 9.5, 'gold', west=B, east=B, south=B).box(-3.8, -9.6, -3.7, 7.6, 1.1, 7.5, 'gold').box(-5.3, -6.2, -6.1, 10.6, .8, 11.4, 'rust').box(-1, -10, -4.2, 2, 1.6, 8.6, 'rust')
    h.box(-1.9, -9.6, -5.8, 3.8, 3.2, 1.6, 'iron', west=B, east=B).box(-1.45, -9.15, -5.95, 2.9, 2.3, .3, 'glass'); h.child('lamp').box(-1.35, -9.05, -6.05, 2.7, 2.1, .4, 'lamp') # acende e apaga
    v = h.child('visor', (0, -5.5, -4)); v.box(-4.3, 0, -.5, 8.6, 2.6, .8, 'dark')
    for x in (-3.8, .4): v.box(x, -.05, -1.5, 3.4, 2.7, 1.2, 'steel', west=B, east=B).box(x+.45, .4, -1.65, 2.5, 1.8, .3, 'glass', north=('glass', AMBER))
    h.box(-2.7, -2.8, -4.7, 5.4, 2.6, 1, 'iron', north='vents')
    for s in (-1, 1): h.box(s*4.65-.55, -4.8, -1.6, 1.1, 3.2, 3.2, 'iron', west=B, east=B)
    c = m['body'].child('chest'); c.box(-5.2, 0, -3.4, 10.4, 10, 6.6, 'quilt')
    g = c.child('gorget', (0, .5, 0)); g.box(-5.8, -.7, -4.5, 11.6, 1.2, 1.3, 'gold').box(-5.8, -.7, 3, 11.6, 1.2, 1.3, 'gold').box(-6, -.6, -3.3, 1.3, 1.1, 6.4, 'gold').box(4.7, -.6, -3.3, 1.3, 1.1, 6.4, 'gold') # gola baixa, um aro aberto no meio: o pescoco passa por ela
    g.box(-6.1, .5, -4.8, 12.2, .7, 1.5, 'rust').box(-6.1, .5, 3.1, 12.2, .7, 1.5, 'rust').box(-6.2, .5, -3.4, 1.4, .7, 6.6, 'rust').box(4.8, .5, -3.4, 1.4, .7, 6.6, 'rust')
    q = c.child('plate', (0, 1.7, -3.4)); q.box(-5.8, 0, -1.8, 11.6, 3.1, 2.2, 'gold').box(-4.6, .3, -2.6, 9.2, 2.4, 1.2, 'gold').box(-6, 2.8, -2, 12, .8, 2.5, 'rust'); studs(q, -1.8, (-5.2, 1.6), (5.2, 1.6))
    q.box(-3.4, .8, -2.85, 2.8, 1.4, .5, 'dark', north=('grate', AMBER, 4)).box(.8, .5, -2.9, 2.1, 2.1, .6, 'steel', north='gauge'); c.child('needle', (1.85, 3.45, -6.36)).box(-.12, -.8, 0, .24, .9, .08, 'dark')
    q = c.child('belly', (0, 5.1, -3.3)); q.box(-5, 0, -1.9, 10, 3.6, 2.2, 'iron', north=[SV, SH]).box(-3.6, .3, -2.5, 7.2, 3, 1, 'iron', north=[SV, SH]) # barriga
    for s in (-1, 1): c.box(s*5.6-.6, 1.6, -2.6, 1.2, 3.4, 5.2, 'gold', west=B, east=B).box(s*5.4-.6, 5.2, -2.4, 1.2, 3.4, 4.8, 'iron')
    b = c.child('boiler', (0, 0, 3.2)); b.box(-4.6, .6, 0, 9.2, 8.6, 3.2, 'gold', south=B, west=B, east=B).box(-3.4, 1.6, 2.9, 6.8, 4, 1.4, 'rust', south=B).box(-1.8, 6.2, 2.9, 3.6, 2.2, .8, 'dark', south=('grate', AMBER, 4))
    for s in (-1, 1): b.box(s*3.1-1.1, -1.2, 1.4, 2.2, 2.2, 2.2, 'dark').box(s*3.1-1.35, -2, 1.15, 2.7, 1, 2.7, 'steel')
    r = m['right_arm'].child('right_gauntlet'); r.box(-4.3, -2.4, -2.6, 5, 6.4, 5.2, 'quilt') # direita: garra
    def shoulder(n, x, s):
        q = (r if s < 0 else l).child(n, (x, -1.7, 0), (0, 0, s*10)); q.box(-3.3, -1.8, -4.1, 6.6, 4.2, 8.2, 'gold').box(-2.5, -2.7, -3.2, 5, 1.1, 6.4, 'gold').box(-3.7, 2.1, -3.8, 7.4, 1.4, 7.6, 'rust')
        studs(q, -4.1, (s*1.6, .2), r=1.5); q.box(s*3.3-.35, -.6, -.75, .7, 1.5, 1.5, 'steel')
    shoulder('right_pauldron', -2.8, -1)
    r.box(-4.9, 3.2, -3.4, 6, 4.6, 6.8, 'gold', west=B, south=B).box(-5.1, 6.9, -3.6, 6.4, 1.2, 7.2, 'rust').box(-5.3, 4, -1.6, .8, 2.6, 3.2, 'iron', west='vents'); studs(r, -3.4, (-3.9, 4.6), (.1, 4.6), r=1)
    k = r.child('claw', (-1.9, 8, 0)); k.box(-2.7, -.1, -2.7, 5.4, 1.6, 5.4, 'dark').box(-1.4, 1.3, -1.4, 2.8, .9, 2.8, 'steel')
    for n, (x, z, ry) in enumerate(((0, -2.2, 0), (-1.9, 1.4, 125), (1.9, 1.4, -125))): # tres dedos em volta da palma
        t = k.child(f'talon{n}', (x, 1.3, z), (-16, ry, 0)); t.box(-.95, 0, -.7, 1.9, 2.7, 1.4, 'gold', north=B); t.child(f'tip{n}', (0, 2.5, 0), (30, 0, 0)).box(-.6, 0, -.5, 1.2, 2.7, 1, 'steel')
    l = m['left_arm'].child('left_gauntlet'); l.box(-.7, -2.4, -2.6, 5, 6.4, 5.2, 'quilt') # esquerda: broca
    shoulder('left_pauldron', 2.8, 1)
    l.box(-1.3, 3, -3.6, 6.6, 4.6, 7.2, 'gold', east=B, south=B).box(-1.5, 3.9, -3.8, 7, 1.5, 7.6, 'dark', north=[HZ], south=[HZ], east=[HZ]).box(-.9, 7.5, -3.1, 5.8, 1.3, 6.2, 'iron', north=B)
    d = l.child('drill', (2, 8.7, 0))
    for i, (w, y, n) in enumerate(((5.6, 0, 'iron'), (4.9, 1.5, 'steel'), (4, 3, 'iron'), (3, 4.5, 'steel'), (2, 5.9, 'iron'), (1, 7.2, 'steel'))): d.child(f'bit{i}', (0, y, 0), (0, i*30, 0)).box(-w/2, 0, -w/2, w, 1.8, w, n, north=SH, west=SH)
    w = m['body'].child('waist'); w.box(-5.3, 8.9, -3.7, 10.6, 2.3, 7.2, 'hide').box(-1.8, 8.6, -5.6, 3.6, 2.9, 1.5, 'steel', north=B).box(-1.1, 9.3, -5.8, 2.2, 1.5, .5, 'rust')
    q = w.child('apron', (0, 10.6, -3.6), (-7, 0, 0)); q.box(-4.4, 0, -1.5, 8.8, 4.6, 1.8, 'gold').box(-3, 4.4, -1.3, 6, 1.5, 1.4, 'gold'); studs(q, -1.5, (-3.5, 3.5), (3.5, 3.5))
    for s in (-1, 1): w.child(('right' if s < 0 else 'left')+'_tasset', (s*4.6, 10.4, 0), (0, 0, -s*8)).box(-1 if s > 0 else -1.4, 0, -3, 2.4, 4.4, 6, 'gold', west=B, east=B).box(-1.2 if s > 0 else -1.6, 3.9, -3.2, 2.8, 1, 6.4, 'rust') # caixas do quadril
    w.child('tail', (0, 10.6, 3.3), (6, 0, 0)).box(-3.8, 0, -.4, 7.6, 4, 1.4, 'gold', south=B)
    t = m['right_leg'].child('right_thigh'); t.box(-2.8, -.6, -2.6, 4.8, 8.2, 5.2, 'quilt'); t.child('right_knee', (-.4, 4.9, -2.5)).box(-2.6, 0, -1.4, 4.9, 2.9, 1.9, 'gold', north=B).box(-1.2, .7, -1.8, 2.1, 1.5, .6, 'steel')
    f = m['right_leg'].child('right_boot'); f.box(-3.6, 6.9, -3, 5.2, 3.5, 6, 'gold', west=B, south=B).box(-3.8, 9.8, -4.4, 5.55, 2.3, 7.8, 'dark').box(-3.65, 9.3, -5, 5.3, 2.1, 2.4, 'gold').box(-3.4, 7.4, -3.5, 4.8, 1.6, .7, 'rust', north=B); m.mirror('right_leg', 'left_leg')
    slim(m, 'body', .87, .86); slim(m, 'right_arm', .86, .86, -1); slim(m, 'left_arm', .86, .86, 1); slim(m, 'right_leg', .93, .92); slim(m, 'left_leg', .93, .92); return m

def mk26():
    """Mergulhador: cupula de vidro, casco liso azul-petroleo com amarelo de sinalizacao, dois propulsores nas costas, nadadeiras e lanca-arpao no antebraco."""
    NV, YE = (32, 78, 98), (232, 182, 56)
    m = Model('mk26', tints=(NV, YE, AQUA), second=(YE,), mats=dict(hull=Mat(NV, 3, 24, zone=1), mark=Mat(YE, 3, 24, zone=2), dark=Mat((30, 34, 40), 3, 13), grey=Mat((118, 128, 138), 3, 22), rubber=Mat((38, 42, 48), 2, 9), glass=Mat((8, 22, 30), 1, 8), aqua=Mat(AQUA, glow=AQUA)))
    h = m['head']; h.box(-4.2, -8.3, -3.7, 8.4, 8, 8, 'hull', west=[SH, B], east=[SH, B], south=[SH, B]).box(-3.4, -9, -3, 6.8, .9, 6.6, 'hull', top=B).box(-.8, -9.2, -3.6, 1.6, .5, 7.4, 'mark')
    h.box(-4.6, -1.3, -4.5, 9.2, 1.6, 9.1, 'grey', north=B, south=B, west=B, east=B) # colar
    v = h.child('visor', (0, -7.9, -3.8)); v.box(-3.7, 0, -1.2, 7.4, 6.2, 1.5, 'glass', north=('glass', AQUA)).box(-4.15, -.35, -.8, .6, 6.9, 1.2, 'mark').box(3.55, -.35, -.8, .6, 6.9, 1.2, 'mark').box(-3.7, -.4, -.9, 7.4, .5, 1.1, 'mark').box(-3.7, 6.1, -.9, 7.4, .5, 1.1, 'mark')
    for s in (-1, 1): h.box(s*4.5-.5, -5.8, -1.6, 1, 3.2, 3.2, 'grey', west=B, east=B).box(s*3.85-1.15, -9, -4.7, 2.3, 1.9, 2.2, 'grey', west=B, east=B, top=B).box(s*3.85-.85, -8.7, -4.95, 1.7, 1.3, .4, 'glass') # farois
    h.child('lamp').box(-4.5, -8.5, -5.1, 1.3, .9, .25, 'aqua').box(3.2, -8.5, -5.1, 1.3, .9, .25, 'aqua') # acendem com a lanterna
    c = m['body'].child('chest'); c.box(-4.2, 0, -2.3, 8.4, 9.8, 4.6, 'rubber', west='vents', east='vents')
    q = c.child('keel', (0, .4, -2.3)); q.box(-3.9, 0, -.9, 7.8, 5, 1.2, 'hull', north=[SV, B]).box(-3, .9, -1.1, 1.8, .5, .3, 'aqua').box(1.2, .9, -1.1, 1.8, .5, .3, 'aqua').box(-1.1, 2.4, -1.2, 2.2, 2.2, .5, 'grey', north='gauge')
    for i in range(2): c.child(f'rib{i}', (0, 5.6+i*1.9, -2.2)).box(-3.3+i*.3, 0, -.6, 6.6-i*.6, 1.6, .8, 'hull', north=SV)
    c.box(-3.6, -.6, -2.6, 7.2, 1, 5.2, 'mark')
    j = c.child('pack', (0, .6, 2.2)); j.box(-1.4, 0, 0, 2.8, 7.4, 1.8, 'grey', south=[SH, B]).box(-.6, 1, 1.7, 1.2, 4.6, .3, 'aqua')
    p = j.child('right_tank', (-2.7, .3, 1.2)); p.box(-1.4, 0, -1.3, 2.8, 6.4, 2.8, 'hull', south=SH, west=SH).box(-1.55, 1, -1.45, 3.1, .8, 3.1, 'mark').box(-1.7, 6.2, -1.6, 3.4, 1.8, 3.4, 'dark') # turbina
    p.child('right_prop', (0, 7.9, .1)).box(-1.3, 0, -.25, 2.6, .35, .5, 'grey').box(-.25, .05, -1.3, .5, .35, 2.6, 'grey').box(-.35, -.1, -.35, .7, .7, .7, 'aqua'); m.twin('right_tank')
    r = m['right_arm'].child('right_gauntlet'); r.box(-2.7, -1.7, -1.8, 3.5, 11, 3.6, 'rubber', west='vents')
    p = r.child('right_pauldron', (-1, -2, 0)); p.box(-2.4, -.5, -2.5, 4.3, 3.4, 5, 'hull', west=[SH, B], north=SH, south=SH).box(-2.65, .5, -1, .4, 1.4, 2, 'mark')
    q = r.child('right_forearm', (-1, 4.4, 0)); q.box(-2.3, 0, -2.3, 4.3, 4, 4.6, 'hull', west=[SV, B], north=SV, south=SV).box(-2.45, 3.2, -2.45, 4.6, .7, 4.9, 'mark')
    q.child('right_fin', (-2.3, .4, .6), (0, 0, 10)).box(-1.7, 0, -.2, 1.9, 3.4, .45, 'mark').box(-2.4, .9, -.12, .9, 2.2, .3, 'aqua'); r.box(-2.4, 8.8, -1.6, 2.9, 1.9, 3.2, 'dark'); m.mirror('right_arm', 'left_arm')
    g = r.child('launcher', (-1, 4.6, -2.4)); g.box(-1.1, -1.6, -1.6, 2.2, 5.6, 1.7, 'grey', north=B, west=B).box(-.8, 3.8, -1.35, 1.6, .9, 1.3, 'dark'); g.child('dart', (0, 4.4, -.75)).box(-.25, 0, -.25, .5, 2.2, .5, 'aqua').box(-.55, 1.4, -.12, 1.1, .5, .24, 'grey') # arpao carregado
    q = m['left_gauntlet'].child('cannon', (1, 4.4, -2.4)); q.box(-1.2, -1.6, -1.9, 2.4, 4.4, 2, 'grey', north=B, east=B).box(-1.35, -1, -1.35, 2.7, 2.2, .9, 'mark').box(-.75, 2.7, -1.65, 1.5, 3.4, 1.5, 'dark').box(-.95, 3.6, -1.85, 1.9, .5, 1.9, 'aqua').box(-.95, 5.6, -1.85, 1.9, .9, 1.9, 'grey').box(-.45, 6.4, -1.35, .9, .25, .9, 'aqua') # canhao de ions: bobina e boca
    w = m['body'].child('waist'); w.box(-4, 9.6, -2.4, 8, 1.8, 4.8, 'grey', south=B).box(-1.1, 9.5, -2.8, 2.2, 1.9, .6, 'mark', north=B)
    for s in (-1, 1): w.box(s*3.9-.4, 10.4, -1.6, .8, 2.8, 3.2, 'hull', west=B, east=B)
    t = m['right_leg'].child('right_thigh'); t.box(-1.95, -1.2, -1.95, 3.85, 8.6, 3.9, 'rubber', south='vents').box(-2.2, .8, -2.3, 4.1, 3.9, 3.2, 'hull', north=[SV, B], west=[SH, B]).box(-1.5, 5.2, -2.5, 3, 1.7, .9, 'mark', north=B)
    f = m['right_leg'].child('right_boot'); f.box(-2.15, 7, -2.15, 4.2, 3.3, 4.3, 'hull', north=[SV, B], west=[SH, B]).child('right_flap', (0, 7.2, 2.1), (14, 0, 0)).box(-1.5, 0, 0, 2.9, 3.4, .4, 'mark') # leme na panturrilha
    f.child('right_flipper', (0, 10.3, 0)).box(-2.3, 0, -3.1, 4.5, 1.7, 5.3, 'grey', west=SH).box(-2.5, .7, -4.7, 4.9, .8, 2, 'mark', top='vents').box(-1.3, 1.65, -1.8, 2.5, .2, 2.8, 'aqua')
    m.mirror('right_leg', 'left_leg'); return m

def hive_bee(p, x=0, y=0, z=0):
    """Abelha: corpo listrado, dois olhos, asas e garrinhas. O rosto aponta para -z."""
    p.box(x-1.1, y-1, z-1.2, 2.2, 2, 1, 'graph').box(x-1.3, y-1.2, z-.2, 2.6, 2.4, 1.1, 'honey').box(x-1.15, y-1.05, z+.9, 2.3, 2.1, .7, 'graph').box(x-1, y-.9, z+1.6, 2, 1.8, .9, 'honey').box(x-.5, y-.4, z+2.5, 1, .8, .5, 'graph')
    p.box(x-1.2, y-.8, z-1.4, .8, .8, .5, 'light').box(x+.4, y-.8, z-1.4, .8, .8, .5, 'light')

def mats36(): return dict(honey=Mat((226, 170, 52), 3, 26, zone=1), graph=Mat((58, 60, 70), 3, 20, zone=2), dark=Mat((30, 31, 38), 3, 12), grey=Mat((128, 132, 142), 3, 22), light=Mat(HONEY, glow=HONEY), wing=Mat((206, 226, 236), 2, 14), glass=Mat((18, 16, 12), 1, 8))
T36 = dict(tints=((226, 170, 52), (58, 60, 70), HONEY), second=((58, 60, 70),))
def mk36():
    """Parente da MK3 (mascara em duas metades, escamas no peito), com corpo de operaria: olhos hexagonais, ombreiras em favo, arnes e cinto de obra, braco-ferramenta na direita, carretel na esquerda e uma colmeia saliente nas costas, com quatro abelhas pousadas."""
    BK, HN = (30, 31, 38), (226, 170, 52); m = Model('mk36', mats=mats36(), **T36); ED = ('edge', BK, 1); HX = ('hex', (14, 14, 18), .55); ST = ('seam', .6)
    h = m['head'] # casco redondo, com uma aba curta sobre os olhos
    h.box(-3.8, -7.6, -3.6, 7.6, 7.4, 7.4, 'graph', west=B, east=B, south=[HX, ED]).box(-4.3, -8.5, -3.9, 8.6, 3, 8.2, 'honey', west=[ST, B], east=[ST, B], south=B).box(-3.3, -9.2, -3, 6.6, .9, 6.4, 'honey', top=B).box(-1.1, -9.5, -3.6, 2.2, .6, 7.2, 'graph').box(-3.9, -5.9, -5.1, 7.8, .7, 1.5, 'honey').box(-3, -.5, -2.9, 6, .9, 5.8, 'dark')
    v = h.child('visor', (0, -5.3, -3.7)); v.box(-3.3, 0, .1, 6.6, 4.9, .6, 'dark')
    q = v.child('right_mask', (0, 0, -1), (0, 8, 0)); q.box(-3.75, .1, 0, 3.5, 2.7, 1, 'graph').box(-3.35, -.15, .06, 2.7, 3.2, .9, 'graph')
    for x, y in ((-3.45, .15), (-2.25, .35), (-1.05, .75), (-2.85, 1.35), (-1.65, 1.65)): q.box(x, y, -.2, .95, .95, .4, 'light') # olho composto: cinco favos em declive para o centro
    q.box(-3.2, 3.2, .1, 2.9, 1.5, .8, 'graph', north='vents').box(-3.4, 2.9, .16, 3.1, .35, .8, 'honey'); m.twin('right_mask')
    for s in (-1, 1): h.box(s*4.15-.45, -5, -1.4, .9, 3.2, 3.2, 'honey', west=B, east=B).box(s*4.5-.25, -4.2, -.6, .5, 1.6, 1.6, 'graph')
    c = m['body'].child('chest'); c.box(-4.1, 0, -2.2, 8.2, 9.7, 4.4, 'dark', west=HX, east=HX, north=HX).box(-3.6, -.7, -2.8, 7.2, 1.2, 5.6, 'graph', north=B)
    for i, (y, wd, ht, mt) in enumerate(((.5, 4.3, 3, 'honey'), (3.2, 3.9, 1.9, 'graph'))): c.child(f'right_plate{i}', (0, y, -2.5+i*.05), (-5, 7, 0)).box(-wd-.3, 0, -.6, wd, ht, 1.1, mt, north=[ED, B])
    m.twin('right_plate0', 'right_plate1'); c.box(-.75, 1.1, -3.5, 1.5, 1.7, .8, 'graph').box(-.45, 1.45, -3.65, .9, 1, .3, 'light')
    for s in (-1, 1): c.box(s*2.9-.6, 5, -2.75, 1.2, 4.6, .7, 'grey', north=('seam', .5)).box(s*2.9-.85, 6.4, -3, 1.7, 1.1, .7, 'honey', north=B) # correias do arnes
    c.child('sash', (0, 7.8, -2.5)).box(-3.9, 0, -.6, 7.8, 1.7, 1, 'graph', north=[HZ]); c.box(-1.7, 5.3, -2.6, 3.4, 2.2, .6, 'graph', north=('vents',))
    j = c.child('hive', (0, .1, 2.1)) # tres degraus fazem o barril hexagonal
    j.box(-2.6, -1.1, 0, 5.2, 10.6, 3, 'honey', south=[('hex', BK, .75), ED]).box(-3.7, .2, .05, 7.4, 8, 2.9, 'honey', west=[('hex', BK, .75)], east=[('hex', BK, .75)], south=[('hex', BK, .75)]).box(-4.6, 1.8, .1, 9.2, 4.8, 2.6, 'graph', west=B, east=B).box(-1.6, -1.7, .4, 3.2, .8, 2.2, 'graph').box(-.45, 3.3, 2.9, .9, 1.8, .4, 'light')
    for i, (x, y) in enumerate(((-2, 1.5), (2, 1.5), (-2, 6.4), (2, 6.4))): b = j.child(f'bee{i}', (x, y, 4.1), (90, 0, 0)); hive_bee(b); b.box(-1.9, -.15, -.2, .8, .1, 1.6, 'wing').box(1.1, -.15, -.2, .8, .1, 1.6, 'wing')
    for s in (-1, 1): c.box(s*3.6-.5, -1.6, -.6, 1, 1.4, 3.6, 'grey').box(s*3.6-.35, -1.3, -2.2, .7, .9, 1.7, 'dark') # mangueiras por cima dos ombros
    def shoulder(q, s): # ombreira hexagonal: um favo com luz no centro
        q.box(-2.6, -.7, -2.1, 5, 4.4, 4.2, 'graph').box(-2.4, .2, -3, 4.6, 2.6, 6, 'honey', north=ED, south=ED).box((-3 if s < 0 else 1.9), -.2, -2, .9, 3.4, 4, 'honey', west=[('hex', BK, .7), ED], east=[('hex', BK, .7), ED]).box((-3.25 if s < 0 else 2.65), .9, -.7, .4, 1.4, 1.4, 'light')
    r = m['right_arm'].child('right_gauntlet'); r.box(-2.6, -1.6, -1.6, 3.2, 11, 3.2, 'dark', west=HX, north=HX, south=HX); shoulder(r.child('right_pauldron', (-1.2, -2.2, 0)), -1)
    q = r.child('right_vambrace', (-1, 3.8, 0)); q.box(-2.8, 0, -2.7, 5, 4.9, 5.4, 'graph', west=[HZ], north=B, south=B).box(-2.3, -.4, -2.2, 4, .7, 4.4, 'honey').box(-2.95, 4.2, -2.85, 5.3, 1, 5.7, 'honey', west=B, north=B, south=B) # braco-ferramenta
    q.child('right_blade', (-1, 2, -2.9)).box(-1, 0, -.9, 2, 3.4, 1.2, 'grey', north=SV).box(-.6, 3.3, -.65, 1.2, 1.6, .8, 'honey').box(-.35, 4.8, -.5, .7, .6, .5, 'light') # bico que sai ao construir
    r.box(-2.4, 8.7, -1.5, 2.8, 2, 3, 'graph', west=[('seam', .33, True), ('seam', .66, True)])
    l = m['left_arm'].child('left_gauntlet'); l.box(-.6, -1.6, -1.6, 3.2, 11, 3.2, 'dark', east=HX, north=HX, south=HX); shoulder(l.child('left_pauldron', (1.2, -2.2, 0)), 1)
    q = l.child('left_vambrace', (1, 4.4, 0)); q.box(-2.1, 0, -2.1, 4.2, 3.9, 4.2, 'honey', north=[SV, ED], south=[SV, ED]); w = q.child('spool', (2.3, 1.9, 0)); w.box(-.1, -1.9, -1.2, 1.3, 3.8, 2.4, 'grey').box(-.1, -1.2, -1.9, 1.3, 2.4, 3.8, 'grey').box(1.1, -.6, -.6, .3, 1.2, 1.2, 'light') # carretel
    l.box(-.4, 8.7, -1.5, 2.8, 2, 3, 'graph', east=[('seam', .33, True), ('seam', .66, True)])
    w = m['body'].child('waist'); w.box(-4.3, 9.4, -2.6, 8.6, 1.7, 5.2, 'graph', south=B, north=B).box(-1.2, 9.1, -3.1, 2.4, 2.3, .7, 'honey', north=[ED, B])
    for s in (-1, 1): w.box(s*3.1-1, 9.9, -3.4, 2, 2.4, 1.2, 'grey', north=[('seam', .35)]).box(s*4.3-.7, 9.8, -1.9, 1.4, 3.4, 3.8, 'honey', west=[ST, B], east=[ST, B]).box(s*2.2-1, 10, 2.3, 2, 2, 1, 'grey', south=[('seam', .35)]) # bolsas
    t = m['right_leg'].child('right_thigh'); t.box(-1.8, -1.2, -1.8, 3.6, 8.6, 3.6, 'dark', south=HX, west=HX).box(-2.2, .9, -2.3, 4, 3.5, 3.4, 'honey', north=[ED, B], west=[ED, B])
    t.child('right_knee', (0, 4.7, -2.1)).box(-1.9, 0, -1.1, 3.7, 2.8, 1.5, 'graph', north=[HZ]).box(-1.2, -.35, -.9, 2.3, 3.5, 1.2, 'graph')
    f = m['right_leg'].child('right_boot'); f.box(-2.3, 7, -2.3, 4.2, 3.2, 4.7, 'graph', west=[ED, B], south='vents').box(-2.45, 6.7, -2.45, 4.45, .9, 5, 'honey').box(-2.5, 10, -3.3, 4.5, 2, 5.9, 'graph').box(-2.3, 9.7, -3.9, 4.15, 1.8, 2.4, 'honey', north=[ED, B]).box(-1.3, 11.9, -1.7, 2.4, .2, 2.8, 'light')
    m.mirror('right_leg', 'left_leg'); return m

def bee():
    """A abelha solta, com asas que batem e o gancho em que leva o bloco."""
    m = Model('bee', mats=mats36(), roots=dict(body=(0, 0, 0)), **T36); b = m['body']; hive_bee(b)
    for s, n in ((-1, 'right'), (1, 'left')): b.child(n+'_wing', (s*.8, -1.1, .2)).box(-3 if s < 0 else 0, -.06, -.9, 3, .12, 1.9, 'wing')
    b.box(-.25, 1.1, .1, .5, 1, .5, 'grey').box(-.9, 2, -.2, 1.8, .3, 1.1, 'grey'); return m

def harpoon():
    m = Model('harpoon', dict(grey=Mat((150, 160, 170), 3, 26), mark=Mat((232, 182, 56), 3, 24), aqua=Mat(AQUA, glow=AQUA)), roots=dict(body=(0, 0, 0))); b = m['body'] # a ponta fica em -z
    b.box(-.3, -.3, -5, .6, .6, 11, 'grey').box(-.5, -.5, 3.5, 1, 1, 2, 'mark').box(-.42, -.42, -5.6, .84, .84, 1.4, 'aqua')
    for s in (-1, 1): b.child('barb'+('r' if s < 0 else 'l'), (s*.2, 0, -4.4), (0, s*28, 0)).box(-.2, -.2, 0, .4, .4, 2.6, 'grey')
    return m

def zipline():
    """Tirolesa: tripe com carretel, um trecho de cabo de 1 bloco (ao longo de +z) e o gancho cravado na parede."""
    m = Model('zipline', dict(gold=Mat((232, 158, 40), 5, 36), iron=Mat((96, 100, 104), 5, 28), dark=Mat((38, 41, 45), 3, 14), steel=Mat((166, 170, 172), 5, 34), rope=Mat((92, 95, 100), 9, 10), lamp=Mat(AMBER, glow=AMBER)), roots=dict(post=(0, 0, 0), cable=(0, 0, 0), hook=(0, 0, 0)))
    p = m['post']; p.box(-1, -30, -1, 2, 24, 2, 'iron', north=SV, south=SV).box(-2.4, -32.6, -2.4, 4.8, 4.6, 4.8, 'gold', north=B, south=B, west=B, east=B).box(-3.1, -31.4, -1.3, 6.2, 2.4, 2.6, 'dark').box(-.8, -33.4, -.8, 1.6, .9, 1.6, 'lamp').box(-1.6, -8, -1.6, 3.2, 3, 3.2, 'gold', north=[HZ], south=[HZ], west=[HZ], east=[HZ])
    for i in range(3): p.child(f'leg{i}', (0, -7, 0), (0, i*120, 0)).child(f'shin{i}', (0, 0, -1), (-38, 0, 0)).box(-.7, 0, -.6, 1.4, 9.4, 1.2, 'steel').box(-1.2, 8.4, -1.1, 2.4, .8, 2.2, 'dark')
    m['cable'].box(-.25, -.25, 0, .5, .5, 16, 'rope', top=('bands', (120, 124, 128), 6), west=('bands', (120, 124, 128), 6), east=('bands', (120, 124, 128), 6), bottom=('bands', (120, 124, 128), 6))
    h = m['hook']; h.box(-1.3, -1.3, -4, 2.6, 2.6, 4.4, 'gold', west=B, east=B).box(-.7, -.7, -5.4, 1.4, 1.4, 1.6, 'iron').box(-.6, -1.9, -2.6, 1.2, .7, 1.2, 'lamp')
    for i in range(4): h.child(f'prong{i}', (0, 0, -.6), (0, 0, i*90)).box(-.5, -3, -.4, 1, 2.2, 1.6, 'steel')
    return m

if __name__ == '__main__':
    from suits import opened
    root = Path(__file__).parent.parent; res = root/'src/main/resources/assets/exoarmors'; prev = Path(sys.argv[1]); a, d, o = mk15(), mk26(), mk36(); op = opened(mk15(), 'mk15_open')
    for m in (a, d, o, op, bee(), harpoon(), zipline()):
        m.export(res); print(m.name, 'atlas', m.size, 'cubos', sum(len(p.cubes) for p in m.parts.values()), 'coincidentes', len(m.fights()))
        if m.name in ('bee', 'harpoon', 'zipline'): (res/f'textures/suit/{m.name}_c.png').unlink(missing_ok=True); small = globals().setdefault('SMALL', {}); small[m.name] = m
    for m in (a, d, o):
        for piece, roots in SLOTS.items(): m.render(256, -28, 14, only=roots).resize((64, 64), Image.LANCZOS).save(res/f'textures/item/{m.name}_{piece}.png')
    im = Image.new('RGBA', (2130, 1460), (92, 104, 118, 255))
    for i, m in enumerate((a, d, o)):
        for r, y in enumerate((-28, 152)): im.alpha_composite(m.render(700, y, 10), (i*710+5, r*720+10))
    im.alpha_composite(SMALL['bee'].render(170, -35, 20), (1960, 10)); im.alpha_composite(SMALL['harpoon'].render(170, -50, 20), (1250, 10)); im.convert('RGB').save(prev/'especialistas.png')
