"""As tres exoarmaduras do ExoArmors. Designs originais."""
import math, sys
from pathlib import Path
from PIL import Image
sys.path.insert(0, str(Path(__file__).parent))
from exomodel import Model, Mat, SLOTS

AMBER, CYAN, VIOLET = (255, 150, 44), (84, 232, 255), (184, 98, 255)

def mk1():
    """MK1 Ferrolho: escafandro a vapor, assimetrico, braco-pistao e caldeira nas costas."""
    m = Model('mk1', dict(iron=Mat((86, 84, 82), 7, 26, 1), dark=Mat((48, 47, 48), 5, 18, .5), brass=Mat((178, 136, 66), 6, 34, .4),
        copper=Mat((170, 96, 62), 6, 30, .5), rust=Mat((124, 76, 50), 9, 24, 1.5), leather=Mat((88, 60, 40), 5, 16),
        amber=Mat(AMBER, glow=AMBER), steel=Mat((150, 150, 152), 5, 30, .2)))
    h = m['head']
    h.box(-4.7, -8.7, -4.7, 9.4, 8.4, 9.4, 'iron', west='rivets', east='rivets', south='rivets', top='rivets')
    h.box(-5.3, -1.5, -5.3, 10.6, 1.9, 10.6, 'brass', north='rivets', south='rivets', west='rivets', east='rivets')
    h.box(-2.6, -9.9, -2.6, 5.2, 1.4, 5.2, 'brass').box(-1, -10.8, -1, 2, 1, 2, 'dark')
    h.box(-5.7, -6.6, -1.9, 1.2, 3.8, 3.8, 'brass', west='gauge').box(4.5, -6.2, -1.6, 1.1, 3.2, 3.2, 'brass')
    h.box(3.2, -10.1, -4.4, 2.2, 2.2, 3.4, 'dark').box(3.5, -9.8, -4.8, 1.6, 1.6, .5, 'amber')
    h.box(5, -5.2, 1.4, 1, 1, 4.4, 'copper').box(2, -5.2, 5, 4, 1, 1, 'copper')
    v = h.child('visor', (0, -7, -4.7))
    v.box(-3.7, -.4, -1.3, 7.4, 5.2, 1.4, 'brass', north='rivets').box(-2.9, .5, -1.6, 5.8, 3.4, .5, 'dark', north=('grate', AMBER, 5))
    c = m['body'].child('chest')
    c.box(-4.9, -.4, -3.3, 9.8, 10, 6.4, 'iron', north='rivets', west='rivets', east='rivets')
    c.box(-4.4, .4, -4.1, 4.4, 4.6, 1, 'rust', north='rivets').box(.4, 4.6, -3.9, 4, 1.4, .8, 'steel')
    c.box(-3, 6.2, -4.3, 6, 3, 1.2, 'dark', north=('grate', AMBER, 5)).box(-3.5, 5.7, -4, 7, .7, 1, 'brass').box(-3.5, 9, -4, 7, .7, 1, 'brass')
    c.box(1, .7, -4.2, 3.2, 3.2, 1.1, 'brass', north='gauge')
    c.child('needle', (2.6, 2.3, -4.35)).box(-.15, -1.2, 0, .3, 1.3, .1, 'dark')
    c.box(-5.2, -1.2, -2.6, 10.4, 1.3, 5.2, 'leather').box(-1.6, -.8, -3.7, 1.2, 6.5, .6, 'leather')
    b = c.child('boiler', (0, 0, 3))
    b.box(-3.9, -1.6, 0, 7.8, 10.4, 4.8, 'copper', south=('bands',), west=('bands',), east=('bands',))
    b.box(-3.1, -2.6, .6, 6.2, 1.2, 3.6, 'brass').box(-1.6, 5.2, 4.6, 3.2, 2.4, .7, 'dark', south=('grate', AMBER, 5))
    b.box(-3.4, -7.4, 1, 2.2, 5.8, 2.2, 'dark').box(-3.7, -8.2, .7, 2.8, 1.1, 2.8, 'brass')
    b.box(1.3, -5, 1.2, 1.8, 3.4, 1.8, 'dark').box(1, -5.7, .9, 2.4, .9, 2.4, 'copper')
    b.box(-5.6, 1, 1.4, 1.8, 1.2, 1.2, 'copper').box(3.8, 2.4, 1.4, 1.6, 1.2, 1.2, 'brass')
    r = m['right_arm'].child('right_gauntlet')          # braco-pistao
    r.box(-4.6, -3.6, -3.4, 5.6, 5, 6.8, 'iron', west='rivets', north='rivets', south='rivets').box(-5, -4.1, -2.4, 5.2, .9, 4.8, 'brass')
    r.box(-3.4, 1, -2.4, 4.6, 3.4, 4.8, 'dark').box(-4.3, 3.8, -3.2, 6, 4.4, 6.4, 'iron', west='rivets', north=('hazard',), south='rivets')
    r.box(-5.2, 4.4, -1.2, 1, 3.2, 2.4, 'copper').box(-2.6, -1, 2.6, 1.2, 5.6, 1.2, 'copper')
    k = r.child('piston', (0, 8, 0))
    k.box(-2.5, -5, -1.6, 2.4, 6.4, 3.2, 'dark')  # nucleo do pistao, comprido para nao abrir vao no golpe
    k.box(-3.4, -.6, -2, 1, 2, 1, 'steel').box(-.2, -.6, -2, 1, 2, 1, 'steel').box(-3.4, -.6, 1, 1, 2, 1, 'steel').box(-.2, -.6, 1, 1, 2, 1, 'steel')
    k.box(-4.2, 1, -3.1, 5.8, 3, 6.2, 'brass', north='rivets', south='rivets', west='rivets', bottom=('hazard',))
    l = m['left_arm'].child('left_gauntlet')            # braco do lanca-vapor
    l.box(-1.3, -3, -2.9, 4.8, 3.8, 5.8, 'brass', east='rivets').box(-1.2, .4, -2.3, 4.4, 4, 4.6, 'leather')
    l.box(-1.5, 4, -2.7, 5, 4.6, 5.4, 'rust', east='rivets', north='rivets').box(-1.2, 8.4, -2.4, 4.4, 2, 4.8, 'dark')
    l.box(3.3, 2.6, -1, 1.8, 6.6, 2, 'copper', east=('bands', (178, 136, 66), 9)).box(3, 9, -1.3, 2.4, 1.6, 2.6, 'dark').box(3.5, 10.4, -.8, 1.4, .4, 1.6, 'amber')
    w = m['body'].child('waist')
    w.box(-4.7, 9.4, -2.9, 9.4, 2.2, 5.8, 'leather').box(-1.6, 9.1, -3.5, 3.2, 2.7, .8, 'brass', north='rivets')
    w.box(-4.4, 11.4, -3.1, 3, 3.2, .8, 'iron', north='rivets').box(1.4, 11.4, -3.1, 3, 2.5, .8, 'rust', north='rivets').box(-3, 11.4, 2.3, 6, 3, .8, 'iron', south='rivets')
    t = m['right_leg'].child('right_thigh')
    t.box(-2.5, .4, -2.5, 4.7, 5.4, 5, 'iron', west='rivets', north='rivets').box(-2.9, 1, -1.4, .6, 4, 2.8, 'brass').box(-2.2, 5.2, -3.4, 4, 2.4, 1.4, 'brass', north='rivets')
    J = ('bands', (52, 36, 26), 5); t.box(-2.2, -1.2, -2.2, 4.1, 2, 4.2, 'leather', west=J, south=J).box(-2.3, 5.4, -2.3, 4.3, 2.3, 4.5, 'leather', west=J, south=J, east=J)  # foles do quadril e do joelho
    f = m['right_leg'].child('right_boot')
    f.box(-2.7, 7, -2.7, 5, 3, 5.4, 'iron', north='rivets', west='rivets').box(-2.9, 9.8, -4.4, 5.4, 2.4, 7.2, 'dark').box(-2.7, 9.4, -4.7, 5, 1.8, 2, 'brass', north='rivets')
    f.box(-1.6, 6.6, 2.4, 2.8, 4, 1.4, 'copper', south=('bands',))
    m.mirror('right_leg', 'left_leg')
    return m

def mk2():
    """MK2 Ranger: traje de piloto. Capacete liso de visor panoramico, placas justas e asas guardadas nas costas."""
    CO = (38, 66, 128); OR = (226, 122, 48)
    m = Model('mk2', tints=((206, 211, 216), CO, CYAN), second=(CO,), mats=dict(white=Mat((206, 211, 216), 2, 20, zone=1), cobalt=Mat(CO, 3, 22, zone=2), dark=Mat((42, 46, 55), 3, 13), grey=Mat((122, 130, 141), 3, 20), glass=Mat((14, 20, 30), 1, 8), cyan=Mat(CYAN, glow=CYAN)))
    B = 'bolts'; SV = ('seam', .5, True); SH = ('seam', .62)
    h = m['head']
    h.box(-3.9, -7.9, -3.8, 7.8, 7.7, 7.7, 'white', west=[SH, B], east=[SH, B], south=[SH, B]).box(-3.2, -8.5, -3.1, 6.4, .8, 6.5, 'white', top=B).box(-.9, -8.7, -3, 1.8, .4, 6.3, 'cobalt', top=SV)
    h.box(-4.4, -5.3, -.9, .6, 2.9, 2.9, 'grey', west=B).box(3.8, -5.3, -.9, .6, 2.9, 2.9, 'grey', east=B)
    h.box(-2.5, -4.7, 3.8, 5, 3.5, .6, 'grey', south='vents').box(-2.8, -.5, -2.2, 5.6, .8, 4.6, 'dark')  # pescoco: recuado, para nao raspar na faixa do peito ao olhar para baixo
    h.box(-3.4, -3.1, -4.4, 6.8, 2.8, .8, 'white', north=[SV, ('mark', OR, .74, .5)]).box(-1.8, -1.7, -4.7, 3.6, 1.3, .5, 'grey', north='vents')
    h.child('visor', (0, -6.6, -3.8)).box(-3.6, 0, -.7, 7.2, 3.1, .9, 'glass', north=('glass', CYAN)).box(-4.15, .1, -.3, .5, 2.9, 2.6, 'glass', west=('glass', CYAN)).box(3.65, .1, -.3, .5, 2.9, 2.6, 'glass', east=('glass', CYAN))
    c = m['body'].child('chest')
    c.box(-4.1, 0, -2.1, 8.2, 5.8, 4.2, 'grey', west='vents', east='vents').box(-3.3, -.6, -2.6, 6.6, 1, 5.2, 'cobalt', north=B)
    q = c.child('right_pec', (0, .5, -2.5), (0, 7, 0)); q.box(-4.4, 0, -.4, 4, 3.4, 1.1, 'white', north=[('seam', .3), B]).box(-3.9, 1.5, -.55, 1.9, .4, .3, 'cyan').box(-4.1, 3.55, -.2, 3.75, 1.6, .75, 'white', north=[SV])
    m.twin('right_pec')
    c.box(-.5, .7, -3, 1, 4.8, .8, 'cobalt', north=SH).box(-.375, 4.4, -3.12, .75, .4, .25, 'dark')  # fecho no pe da faixa, no centro
    c.box(-3.1, 5.5, -1.6, 6.2, 4.8, 3.2, 'dark')  # miolo do abdomen, atras das frestas
    for i in range(3): c.box(-3.4+i*.12, 5.8+i*1.3, -1.9, 6.8-i*.24, 1.1, 3.8, 'dark').box(-1.875+i*.25, 5.8+i*1.3, -2.35, 3.75-i*.5, 1.1, .5, 'white', north=SV)  # larguras de numero impar de pixels: o risco cai bem no meio
    j = c.child('pack', (0, .6, 2)); j.box(-3, 0, 0, 6, 5.8, 1.5, 'white', south=[SH, B]).box(-.8, .5, 1.4, 1.6, 4.8, .3, 'cobalt', south=('vline', CYAN, .5, 1))
    for x in (-2.5, .8): j.box(x, 5.7, .1, 1.7, .7, 1.2, 'dark').box(x+.35, 6.2, .3, 1, .4, .8, 'cyan')
    for i, ln in enumerate((6.6, 5.8)):   # recolhidas: duas laminas chatas rente a mochila
        w = j.child('right_wing'+('' if i == 0 else '2'), (-2.1, .3, 1.75+i*.35)); w.box(-.9, 0, -.15, 1.9, ln, .3, 'grey' if i else 'white', south=[SV, ('stripe', CO, .88, 3)], north=('stripe', CO, .88, 3))
    m.twin('right_wing', 'right_wing2')
    r = m['right_arm'].child('right_gauntlet')
    r.box(-2.6, -1.6, -1.6, 3.2, 11, 3.2, 'dark', west='vents')
    p = r.child('right_pauldron', (-1, -2, 0)); p.box(-2.3, -.2, -2.4, 4.2, 3.2, 4.8, 'white', west=[SH, B], north=SH, south=SH).box(-1.8, -.75, -1.9, 3.3, .7, 3.8, 'white').box(-2.5, .4, -.9, .3, .9, 1.8, 'cobalt')
    r.box(-2.9, 1.9, -1.9, 3.7, 1.4, 3.8, 'grey', west=B)
    q = r.child('right_forearm', (-1, 4.5, 0)); q.box(-2.1, 0, -2.1, 4.1, 3.7, 4.2, 'white', west=[SV, B], north=SV, south=SV).box(-2.2, 3.3, -2.2, 4.3, .8, 4.4, 'cobalt').box(-2.45, .5, -.8, .5, 2.5, 1.6, 'grey', west=('vline', CYAN, .5, 1))
    r.box(-2.4, 8.7, -1.5, 2.8, 2, 3, 'dark', west=[('seam', .33, True), ('seam', .66, True)])
    m.mirror('right_arm', 'left_arm')
    w = m['body'].child('waist'); w.box(-3.8, 9.7, -2.2, 7.6, 1.6, 4.4, 'grey', south=B).box(-1, 9.6, -2.6, 2, 1.8, .6, 'cobalt', north=B).box(-4.1, 10.1, -1.5, .6, 2.5, 3, 'white', west=B).box(3.5, 10.1, -1.5, .6, 2.5, 3, 'white', east=B)
    t = m['right_leg'].child('right_thigh'); t.box(-1.8, -1.2, -1.8, 3.6, 8.6, 3.6, 'dark', south='vents').box(-2.1, .7, -2.1, 3.9, 4, 3.2, 'white', north=[SV, B], west=[SH, B])
    t.box(-1.5, 5.1, -2.3, 3, 1.6, .9, 'cobalt', north=B)
    f = m['right_leg'].child('right_boot'); f.box(-2.1, 7, -2.1, 4.1, 3.4, 4.2, 'white', north=[SV, B], west=[SH, B], south='vents').box(-1.6, 7.4, 2, 3, 2.4, .5, 'grey', south=('line', CYAN, .85, 1))
    f.box(-2.2, 10.2, -2.9, 4.3, 1.8, 5.1, 'grey', west=SH).box(-2, 10.5, -3.3, 3.9, 1.5, .8, 'cobalt', north=SV).box(-1.4, 11.9, -1.8, 2.6, .2, 2.9, 'cyan')
    m.mirror('right_leg', 'left_leg')
    return m

def mk3():
    """MK3 Enxame: grafite fosco. Escamas sobrepostas rentes ao corpo, visor de guelras e zangoes encaixados nas costas."""
    SI = (112, 116, 132)
    m = Model('mk3', tints=((84, 87, 102), (146, 150, 166), VIOLET), second=(SI,), mats=dict(graph=Mat((60, 62, 74), 3, 20, zone=1), slate=Mat((84, 87, 102), 3, 22, zone=1), dark=Mat((30, 31, 39), 3, 12), silver=Mat((146, 150, 166), 3, 24, zone=2), violet=Mat(VIOLET, glow=VIOLET)))
    B = 'bolts'; SV = ('seam', .5, True); SH = ('seam', .6); ED = ('edge', SI, 1); HX = ('hex', (16, 16, 22), .5)
    h = m['head']
    h.box(-3.8, -7.8, -3.6, 7.6, 7.6, 7.5, 'graph', west=[SH, B], east=[SH, B], south=[HX, ED]).box(-3.1, -8.4, -2.9, 6.2, .8, 6.3, 'slate', top=[SV, B]).box(-3, -.5, -2.9, 6, .9, 5.8, 'dark')
    v = h.child('visor', (0, -7.7, -3.9))
    q = v.child('right_mask', (0, 0, -.6), (0, 9, 0)); q.box(-3.7, 0, 0, 3.6, 7.2, 1, 'slate', north=B)
    for i, wd in enumerate((2.7, 2, 1.3)): q.box(-.6-wd, 2.2+i*1, -.12, wd, .42, .3, 'violet')
    q.box(-3, 5.5, -.2, 2.6, 1.2, .4, 'graph', north='vents')
    m.twin('right_mask'); v.box(-.25, .2, -.75, .5, 6.8, .5, 'dark')
    h.box(-4.2, -6.3, -2, .6, 4.9, 4.3, 'slate', west=[HX, ED]).box(3.6, -6.3, -2, .6, 4.9, 4.3, 'slate', east=[HX, ED])
    c = m['body'].child('chest'); c.box(-4, 0, -2, 8, 9.6, 4, 'dark', west=HX, east=HX, north=HX).box(-3.1, -.6, -2.5, 6.2, 1, 5, 'graph', north=B)
    for i, (y, wd, ht, mt) in enumerate(((.5, 4.1, 2.9, 'slate'), (3, 3.8, 2.5, 'graph'), (5.1, 3.4, 2.2, 'slate'), (7, 3, 2, 'graph'))):
        c.child(f'right_plate{i}', (0, y, -2.3+i*.05), (-5, 6, 0)).box(-wd-.3, 0, -.5, wd, ht, .9, mt, north=[ED, B])
    m.twin(*[f'right_plate{i}' for i in range(4)])
    c.box(-.22, .8, -2.75, .44, 7.8, .6, 'violet')
    c.box(-3.4, .4, 1.9, 6.8, 8, .9, 'graph', south=ED)
    for i in range(6):
        q = c.child(f'drone{i}', ((-1.6 if i < 3 else 1.6), 1.9+(i % 3)*2.5, 2.9)); q.box(-1.2, -.7, -.2, 2.4, 1.4, .6, 'slate').box(-.8, -1, -.2, 1.6, 2, .55, 'slate').box(-.35, -.35, .3, .7, .7, .2, 'violet')
    r = m['right_arm'].child('right_gauntlet'); r.box(-2.6, -1.6, -1.6, 3.2, 11, 3.2, 'dark', west=HX, north=HX, south=HX)
    p = r.child('right_pauldron', (-1, -2.3, 0)); p.box(-2.4, 0, -2.4, 4.2, 1.9, 4.8, 'slate', west=[ED, B], north=ED, south=ED).box(-1.9, -.5, -1.9, 3.3, .6, 3.8, 'slate')
    r.child('right_pauldron2', (-1, -.2, 0)).box(-2.2, 0, -2.2, 3.8, 1.6, 4.4, 'graph', west=[ED, ('line', VIOLET, .4, 1)], north=ED, south=ED)
    q = r.child('right_vambrace', (-1, 4.4, 0)); q.box(-2.1, 0, -2.1, 4, 2.2, 4.2, 'slate', west=ED, north=ED, south=ED).box(-1.95, 2.1, -1.95, 3.7, 2.1, 3.9, 'graph', west=ED, north=ED, south=ED)
    q.child('right_blade', (-2.3, .4, 0)).box(-.15, 0, -.45, .35, 3.6, .9, 'silver', west=('vline', VIOLET, .5, 1))
    r.box(-2.4, 8.7, -1.5, 2.8, 2, 3, 'graph', west=[('seam', .33, True), ('seam', .66, True)])
    m.mirror('right_arm', 'left_arm')
    w = m['body'].child('waist'); w.box(-3.7, 9.6, -2.1, 7.4, 1.7, 4.2, 'graph', south=B).box(-1, 9.5, -2.5, 2, 2.3, .6, 'slate', north=[ED])
    q = w.child('right_tasset', (-3.6, 10.2, 0), (0, 0, 4)); q.box(-.4, 0, -1.7, .7, 2.8, 3.4, 'slate', west=[ED, B]); m.twin('right_tasset')
    t = m['right_leg'].child('right_thigh'); t.box(-1.8, -1.2, -1.8, 3.6, 8.6, 3.6, 'dark', south=HX, west=HX)
    t.box(-2, .7, -2.2, 3.8, 2.2, 3, 'slate', north=ED, west=ED).box(-1.9, 2.8, -2.1, 3.6, 1.9, 2.8, 'graph', north=ED, west=ED).box(-1.4, 5.1, -2.3, 2.8, 1.6, .9, 'silver', north=SV)
    f = m['right_leg'].child('right_boot'); f.box(-2, 7, -2.1, 3.9, 1.9, 4.1, 'slate', north=ED, west=ED, south=ED).box(-1.9, 8.8, -2, 3.7, 1.7, 3.9, 'graph', north=ED, west=ED, south=ED).box(-.2, 7.2, -2.25, .4, 3, .3, 'violet')
    f.box(-2.1, 10.3, -2.9, 4.1, 1.7, 5, 'graph', west=[ED]).box(-1.8, 10.6, -3.3, 3.5, 1.4, .7, 'slate', north=SV).box(-1.3, 11.9, -1.7, 2.4, .2, 2.8, 'violet')
    m.mirror('right_leg', 'left_leg')
    return m

def dock():
    """Plataforma de montagem 3x3: piso baixo de grafite, alcapoes nos cantos, disco central e braco articulado (usado 4 vezes)."""
    TE = (70, 214, 196)
    R0 = ('platform', 'plate', 'door', 'hatch', 'arm', 'mast', 'console', 'crate', 'lid')
    m = Model('dock', dict(floor=Mat((58, 62, 70), 3, 16), plate=Mat((86, 91, 101), 3, 20), dark=Mat((30, 32, 38), 3, 10), pit=Mat((14, 15, 19), 2, 4), steel=Mat((158, 164, 172), 3, 26), copper=Mat((184, 104, 62), 4, 24),
        lamp=Mat(TE, glow=TE), weld=Mat((255, 214, 150), glow=(255, 214, 150)), glass=Mat((10, 20, 24), 1, 6)), roots={r: (0, 0, 0) for r in R0})
    B = 'bolts'; HZ = 'hazard'; SV = ('seam', .5, True); SH = ('seam', .5)
    p = m['platform']  # y = 0 e o topo do piso, crescendo para baixo
    for z in (-24, 8): p.box(-8, 0, z, 16, 5, 16, 'floor', top=[SH, B], north='vents', south='vents')
    for s in (-1, 1):  # moldura do elevador central
        p.box(-8 if s < 0 else 7, 0, -8, 1, 5, 16, 'plate').box(-7, 0, -8 if s < 0 else 7, 14, 5, 1, 'plate')
    p.box(-7, 4.4, -7, 14, .6, 14, 'pit')
    for s in (-1, 1): p.box(-6.6, 4.3, s*5-.4, 13.2, .3, .8, 'lamp')
    for s in (-1, 1):
        x = -24 if s < 0 else 8
        p.box(x, 0, -8, 16, 5, 16, 'floor', top=[SV, B], west='vents', east='vents')
        for z in (-24, 8):  # cantos: moldura fechada e poco recuado, sem planos coincidentes
            p.box(x+3, 4.4, z+3, 10, .6, 10, 'pit')
            p.box(x, 0, z, 3, 5, 16, 'plate', top=B).box(x+13, 0, z, 3, 5, 16, 'plate', top=B).box(x+3, 0, z, 10, 5, 3, 'plate', top=B).box(x+3, 0, z+13, 10, 5, 3, 'plate', top=B)
    for s in (-1, 1): p.box(-7, -.2, s*17-.6, 14, .5, 1.2, 'lamp').box(s*17-.6, -.2, -7, 1.2, .5, 14, 'lamp')
    for s in (-1, 1): p.box(-24.3, 2, -24.3 if s < 0 else 23.5, 48.6, 1, .8, 'copper').box(-24.3 if s < 0 else 23.5, 2, -23.5, .8, 1, 47, 'copper')
    d = m['plate']; d.box(-6.8, .1, -6.8, 13.6, 1, 13.6, 'plate', top=[SV, SH, B]).box(-2, 1.1, -2, 4, 60, 4, 'steel')  # prato do elevador e o pistao embaixo dele
    for s in (-1, 1): d.box(-4, -.12, s*5.6-.3, 8, .4, .6, 'lamp').box(s*3-1.4, -.06, -4, 2.8, .4, 8, 'dark', top='vents')
    m['door'].box(-6.9, .35, -6.9, 6.9, .7, 13.8, 'dark', top=[HZ]).box(-1.1, .15, -5, .9, .3, 10, 'lamp')
    h = m['hatch']; h.box(-5, .1, -5, 5, .8, 10, 'plate', top=[HZ]); h.child('hatch2').box(0, .1, -5, 5, .8, 10, 'plate', top=[HZ])
    k = m['console']; k.box(-2.6, -1, -2.6, 5.2, 1, 5.2, 'plate').box(-1.3, -11, -1.3, 2.6, 10, 2.6, 'dark', north=SV)
    c = k.child('panel', (0, -12.4, 0), (-32, 0, 0)); c.box(-5.4, -3.6, -.8, 10.8, 7.2, 1.9, 'plate', south='vents').box(-4.7, -3, -1.05, 9.4, 6, .4, 'glass').box(-5, 3.9, -1.2, 10, .7, 2, 'copper')
    q = m['crate']; q.box(-6, -9, -5, 12, 9, 10, 'plate', north=[SV, B], south=[SV, B], west=[HZ, B], east=[HZ, B], top=B)
    for s in (-1, 1): q.box(s*4.6-.8, -9.3, -5.3, 1.6, 9.2, 10.6, 'steel')
    q = m['lid']; q.box(-6.2, -2.6, -10.2, 12.4, 2.6, 10.4, 'dark', top=[SH, B]).box(-1.4, -1.8, -10.7, 2.8, 2.6, .6, 'lamp').box(-4, -3, -7, 8, .5, 4, 'copper')
    a = m['arm']; a.box(-3.4, -3, -3.4, 6.8, 3.6, 6.8, 'plate', north=B, south=B, west='vents', east='vents').box(-2.2, -5, -2.2, 4.4, 2, 4.4, 'steel')
    u = a.child('upper', (0, -5, 0))  # osso 1: 18 unidades para cima
    u.box(-2.6, -2, -2, 5.2, 4, 4, 'copper', west=B, east=B).box(-1.5, -17, -1.6, 3, 16, 3.2, 'plate', north=[SV, B], south=[SV, B]).box(-.7, -14, 1.6, 1.4, 11, 1.2, 'steel').box(-1.8, -11, -1.9, 3.6, 2.4, 3.8, 'dark', west=HZ, east=HZ)
    f = u.child('fore', (0, -18, 0))  # osso 2: 18 unidades
    f.box(-2.3, -1.8, -1.8, 4.6, 3.6, 3.6, 'copper', west=B, east=B).box(-1.2, -16, -1.2, 2.4, 15, 2.4, 'steel', north=SV, south=SV).box(-1.6, -9, -1.6, 3.2, 3, 3.2, 'plate').box(-.3, -15, 1.2, .6, 12, .6, 'dark')
    g = f.child('grip', (0, -17, 0)); g.box(-1.8, -1.2, -1.8, 3.6, 2.2, 3.6, 'dark', north=B, south=B).box(-.5, -1.9, -.5, 1, .8, 1, 'weld')
    g.child('claw1', (-1.4, -1, 0)).box(-.6, -3.4, -1, 1.1, 3.6, 2, 'steel'); g.child('claw2', (1.4, -1, 0)).box(-.5, -3.4, -1, 1.1, 3.6, 2, 'steel')
    q = m['mast']; q.box(-1.8, -7, -1.8, 3.6, 7, 3.6, 'plate', north=[SH, B]).box(-1, -6.4, -2.1, 2, 5.4, .4, 'lamp').box(-2.2, -8, -2.2, 4.4, 1, 4.4, 'copper')
    return m

def rack():
    """Doca MK1: poste com gancho e um painel simples. O traje fica pendurado na frente do poste."""
    m = Model('rack', dict(iron=Mat((86, 84, 82), 7, 26, 1), dark=Mat((46, 46, 48), 5, 16, .5), brass=Mat((178, 136, 66), 6, 34, .4), copper=Mat((170, 96, 62), 6, 30, .5), steel=Mat((150, 150, 152), 5, 30, .2),
        amber=Mat(AMBER, glow=AMBER), glass=Mat((20, 14, 8), 1, 6)), roots=dict(frame=(0, 0, 0), hook=(0, 0, 0)))
    f = m['frame']; f.box(-8, -2, -8, 16, 2, 16, 'iron', top=['rivets'], north='rivets').box(-5, -2.3, -7, 10, .5, 9, 'dark', top='vents')
    f.box(-2, -40, 5.4, 4, 38, 2.4, 'iron', south='rivets').box(-3.4, -9, 5, 6.8, 7, 2.9, 'brass', north='rivets')
    for s in (-1, 1): f.box(s*4.6-.7, -38, 5.8, 1.4, 36, 1.4, 'copper')
    f.box(-6, -30, 5.2, 12, 2, 2.4, 'steel').box(-6.2, -14, 5.2, 12.4, 2, 2.4, 'steel')
    f.box(-1.4, -38, -4, 2.8, 2.2, 9.6, 'iron').box(-7.4, -46.6, 2.2, 14.8, 8.6, 3.4, 'iron', south='rivets', west='rivets', east='rivets').box(-6.6, -45.8, 1.9, 13.2, 7, .5, 'glass')
    f.box(-7.6, -47.2, 1.4, 15.2, .8, 4.6, 'brass').box(4.6, -37.8, 2.8, 1.6, 1.6, 1.2, 'amber')
    h = m['hook']; h.box(-.4, -36, -3.4, .8, 3, .8, 'steel').box(-3.2, -33.2, -3.6, 6.4, .9, 1.2, 'steel')
    return m

def opened(src, name='mk1_open'):
    """Versao da MK1 cortada em portas articuladas nas costas, para o jogador entrar nela. Partes: nome_l, nome_r (portas) e nome_b (fundo)."""
    at = dict(head=(0, 0, 0), chest=(0, 0, 0), waist=(0, 0, 0), right_gauntlet=(-5, 2, 0), left_gauntlet=(5, 2, 0), right_thigh=(-1.9, 12, 0), left_thigh=(1.9, 12, 0), right_boot=(-1.9, 12, 0), left_boot=(1.9, 12, 0))
    mid = dict(right_gauntlet=-1, left_gauntlet=1); m = Model(name, src.mats, roots=dict(base=(0, 0, 0))); T = .9
    def flat(name, off):  # cubos da parte e das subpartes, em coordenadas da parte principal
        for c in src.parts[name].cubes: yield name, [c['o'][i]+off[i] for i in range(3)], c
        for q in list(src.parts.values()):
            if q.parent == name and q.name not in at: yield from flat(q.name, [off[i]+q.pivot[i] for i in range(3)])
    for name, pv in at.items():
        cs = list(flat(name, (0, 0, 0))); cx = mid.get(name, 0)
        if name == 'head':
            r = m.part('head', None, (0, 0, 5))
            for _, o, c in cs:
                (x, y, z), (ww, h, d), F = o, c['s'], c['faces']; z -= 5
                if ww < 8 or d < 8: r.box(x, y, z, ww, h, d, c['mat'], **F); continue
                t = .6; top = t if y < -6 else 0  # capacete oco: teto e quatro paredes forradas; a gola e so um aro
                G = {k: v for k, v in F.items()}; L = 'lining'
                if top: r.box(x, y, z, ww, t, d, c['mat'], **{**G, 'bottom': L})
                r.box(x, y+top, z, ww, h-top, t, c['mat'], north=F.get('north'), south=L).box(x, y+top, z+d-t, ww, h-top, t, c['mat'], south=F.get('south'), north=L)
                r.box(x, y+top, z+t, t, h-top, d-2*t, c['mat'], west=F.get('west'), east=L).box(x+ww-t, y+top, z+t, t, h-top, d-2*t, c['mat'], east=F.get('east'), west=L)
            continue
        big = [i for i, (n, o, c) in enumerate(cs) if c['s'][0] >= 4 and c['s'][2] >= 4 and o[0] < cx < o[0]+c['s'][0] and o[2] < 0 < o[2]+c['s'][2] and n == name]
        zb = max(cs[i][1][2]+cs[i][2]['s'][2] for i in big); w = max(cs[i][2]['s'][0] for i in big)/2
        D = {k: m.part(f'{name}_{k}', None, (pv[0]+cx+v*(w-.4), pv[1], pv[2]+zb-T)) for k, v in (('l', 1), ('r', -1))}; bk = m.part(f'{name}_b', None, pv)
        inner = None if m.name.startswith('mk1_') or name in ('chest', 'waist') else 'l' if name.startswith('right') else 'r' # nas outras, bracos e pernas so abrem para fora: a folha de dentro atravessaria o tronco
        def put(k, x, y, z, ww, h, d, mat, **f):
            if k == inner:
                if 'gauntlet' in name and d > 1.5: return # o lado do tronco fica aberto: o braco fecha contra ele, como uma pinca
                k = 'b' if d > 1.5 else 'r' if inner == 'l' else 'l'
            q = D.get(k)
            if q: x -= q.pivot[0]-pv[0]; z -= q.pivot[2]-pv[2]
            (q or bk).box(x, y, z, ww, h, d, mat, **{a: b for a, b in f.items() if b})
        for i, (n, o, c) in enumerate(cs):
            x, y, z = o; ww, h, d = c['s']; F = c['faces']
            if n == 'piston' and h > 6: h -= 5; y += 5  # so a ponta do nucleo: o resto ocuparia o lugar do braco
            tube = inner and 'gauntlet' in name and ww >= 4 and d >= 4 and x < cx < x+ww and z < 0 < z+d and -4.2 < y < 8.4 and not n.startswith(('drill', 'bit', 'claw')) # ombreira, punho e faixas tambem sao ocos
            if tube or i in big and (h > 1.5 or name == 'chest'):  # casca oca: frente em duas folhas, laterais presas a elas e fundo fixo
                e = .004*i  # evita planos coincidentes entre cascas empilhadas
                put('r', x, y, z, cx-x, h, T, c['mat'], north=F.get('north'), south='lining'); put('l', cx, y, z, x+ww-cx, h, T, c['mat'], north=F.get('north'), south='lining')
                put('r', x, y+e, z+T, T, h-2*e, d-2*T, c['mat'], west=F.get('west'), east='lining'); put('l', x+ww-T, y+e, z+T, T, h-2*e, d-2*T, c['mat'], east=F.get('east'), west='lining')
                put('b', x, y, z+d-T, ww, h, T, c['mat'], south=F.get('south'), north='lining')
            elif not m.name.startswith('mk1_') and 'gauntlet' in name and z+d/2 <= 1.2: put('r' if name.startswith('right') else 'l', x, y, z, ww, h, d, c['mat'], **F) # ombreira e punho abrem inteiros, para fora
            elif not m.name.startswith('mk1_') and name in ('chest', 'waist') and z+d <= -1 and min(cx-x, x+ww-cx) > .8: # placa inteirica na frente: parte ao meio, uma metade em cada porta
                a = {k: v for k, v in F.items() if k != 'east'}; b = {k: v for k, v in F.items() if k != 'west'}; put('r', x, y, z, cx-x, h, d, c['mat'], **a); put('l', cx, y, z, x+ww-cx, h, d, c['mat'], **b)
            else: put('b' if z+d/2 > 1.2 or n in ('piston', 'boiler') else 'l' if x+ww/2 > cx else 'r', x, y, z, ww, h, d, c['mat'], **F)
    if m.name == 'mk15_open': # dobradica do capacete: dois montantes na gola de tras e o eixo em que ele gira
        m['chest_b'].box(-3.5, 1, 4, 7, 1.1, 2.2, 'gold').box(-3.1, -2.4, 4.25, 1.3, 3.5, 1.5, 'iron').box(1.8, -2.4, 4.25, 1.3, 3.5, 1.5, 'iron').box(-3.3, -.2, 5.6, 6.6, .8, .7, 'steel')
        m['head'].box(-3.6, -.6, -.6, 7.2, 1.2, 1.2, 'steel').box(-1.5, -2.2, -1.3, 3, 2.6, 1.7, 'iron')
    from openfights import settle; print(m.name, 'ajuste com as portas abertas:', settle(m, m.name.startswith('mk15')), 'passadas')
    return m

OPEN = {'right_wing': (0, -8, 82), 'right_wing2': (0, -8, 58), 'left_wing': (0, 8, -82), 'left_wing2': (0, 8, -58)}

if __name__ == '__main__':
    root = Path(__file__).parent.parent; res = root/'src/main/resources/assets/exoarmors'; prev = Path(sys.argv[1])
    sheet = Image.new('RGBA', (2*760, 2*760), (92, 104, 118, 255))
    done = []
    for i, mk in enumerate((mk1, mk2, mk3)):
        m = mk(); m.export(res); done.append(m); pose = OPEN if m.name == 'mk2' else {}
        for row, yaw in enumerate((-28, 152) if i else ()):
            im = m.render(740, yaw, 10, pose=pose if row else {}); sheet.alpha_composite(im, ((i-1)*760+10, row*760+10))
        (res/'textures/item').mkdir(parents=True, exist_ok=True)
        for piece, roots in SLOTS.items():
            ic = m.render(256, -28, 14, only=roots); ic.resize((64, 64), Image.LANCZOS).save(res/f'textures/item/{m.name}_{piece}.png')
        if m.tints: assert m.layers
        print(m.name, 'atlas', m.size, 'cubos', sum(len(p.cubes) for p in m.parts.values()), 'partes', len(m.parts))
    sheet.convert('RGB').save(prev/'suits.png')
    d = dock(); d.export(res); k = rack(); k.export(res); o = opened(mk1()); o.export(res)
    bad = 0
    for m in done+[d, k, o]:
        for f in m.fights(): bad += 1; print('  COINCIDENTE', m.name, *f[:3], *f[6:])
    print('planos coincidentes:', bad, '| atlas', d.size, k.size, o.size)
    LR = {'panel': (-32, 0, 0)}
    im = Image.new('RGBA', (1860, 640), (92, 104, 118, 255))
    im.alpha_composite(d.render(600, 30, -28, only=['platform', 'plate', 'hatch']), (0, 10)); im.alpha_composite(k.render(600, 28, 8), (620, 10))
    ang = {n: (0, (-100 if n.endswith('_l') else 100), 0) for n in o.parts if n[-2:] in ('_l', '_r')} | {'head': (-60, 0, 0)}
    im.alpha_composite(o.render(300, -28, 8), (1240, 10)); im.alpha_composite(o.render(400, -28, 8, pose=ang), (1440, 200)); im.convert('RGB').save(prev/'dock.png')
    d.render(256, 30, -28, only=['platform']).resize((64, 64), Image.LANCZOS).save(res/'textures/item/suit_dock.png'); k.render(256, 28, 8).resize((64, 64), Image.LANCZOS).save(res/'textures/item/suit_rack.png')
