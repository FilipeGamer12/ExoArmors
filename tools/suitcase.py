"""Modelos da 1.2.1: MK2.5 Suitcase, leve e fragil, e a maleta em que ela cabe."""
import sys
from pathlib import Path
from PIL import Image
from exomodel import Model, Mat, SLOTS
ST, RED, ICE = (198, 203, 209), (150, 34, 40), (150, 226, 255)
B, SH, SV = 'bolts', ('seam', .5), ('seam', .5, True)
def mats(): return dict(steel=Mat(ST, 2, 22, zone=1), red=Mat(RED, 3, 24, zone=2), dark=Mat((38, 41, 48), 3, 13), grey=Mat((104, 111, 122), 3, 20), cloth=Mat((44, 47, 55), 1, 0, scales=((10, 11, 15), (138, 146, 164))), wire=Mat((186, 104, 60), 3, 18), glass=Mat((12, 16, 22), 1, 8), ice=Mat(ICE, glow=ICE), latch=Mat((206, 178, 112), 3, 26))

def mk25():
    """Parente da MK2, mas fragil: o mesmo visor e a mesma silhueta em placas finas que so cobrem a frente, sobre uma malha de escamas e hastes que dobram."""
    m = Model('mk25', mats(), tints=(ST, RED, ICE), second=(RED,))
    h = m['head'] # casca so no rosto, no topo e nas temporas; a nuca fica descoberta
    h.box(-3.9, -7.7, -3.75, 7.8, 7.55, 7.6, 'cloth').box(-.35, -4.6, 3.75, .7, 4.7, .6, 'wire')
    h.child('cap', (0, -7.8, 1)).box(-4.1, -.35, -5.05, 8.2, .75, 5.7, 'steel').box(-.65, -.6, -4.75, 1.3, .4, 5, 'red')
    q = h.child('right_temple', (-4.05, -5, -1)); q.box(-.25, -2.3, -2.85, .55, 4.6, 3.4, 'steel').box(-.45, 1, .3, .7, 1.7, 1.7, 'grey'); m.twin('right_temple')
    h.child('jaw', (0, -1.8, -4.05)).box(-3.5, -1.3, -.3, 7, 2.7, .6, 'steel').box(-1.5, .3, -.45, 3, .6, .4, 'grey')
    h.child('visor', (0, -6.7, -4.05)).box(-3.8, 0, -.45, 7.6, 3.15, .65, 'glass', north=('glass', ICE))
    c = m['body'].child('chest') # a malha tem a largura do corpo do jogador
    c.box(-3.95, 0, -2, 7.9, 9.9, 4, 'cloth').box(-2.8, -.35, -2.2, 5.6, .7, 4.4, 'grey')
    q = c.child('right_pec', (0, .7, -2.3), (0, 6, 0)); q.box(-4.1, 0, -.25, 3.5, 3.6, .6, 'steel').box(-3.6, 1.55, -.37, 1.5, .35, .3, 'ice'); m.twin('right_pec')
    c.box(-.3, .5, -2.4, .6, 5.6, .5, 'grey').box(-.65, 2, -2.65, 1.3, 1, .4, 'latch') # haste central e a trava que junta as duas metades
    for i in range(2): c.child(f'slat{i}', (0, 5.5+i*1.95, 0)).box(-2.6+i*.35, 0, -2.45, 5.2-i*.7, 1.25, .6, 'steel')
    for x in (-4.15, 3.75): c.box(x, 4.4, -.35, .4, 5.4, .7, 'grey') # hastes nas laterais
    j = c.child('pack', (0, .7, 1.95)); j.box(-2.6, 0, 0, 5.2, 3.3, .7, 'steel').box(-1.5, .6, .6, .4, .6, .7, 'grey').box(1.1, .6, .6, .4, .6, .7, 'grey').box(-1.5, .6, 1.15, 3, .5, .4, 'dark')
    for x in (-2, .9): j.box(x, 3.2, .1, 1.1, .4, .5, 'ice')
    for i in range(4): c.box(-.75, 4.5+i*1.35, 1.85, 1.5, .8, .6, 'grey') # coluna a mostra
    for x in (-1.7, 1.3): c.box(x, 4, 1.85, .4, 5.9, .4, 'wire')
    r = m['right_arm'].child('right_gauntlet'); r.box(-2.95, -1.8, -1.95, 3.9, 10.8, 3.9, 'cloth')
    r.child('right_pauldron', (-1, -2, 0)).box(-2.3, -.3, -2.25, 4.2, .6, 4.5, 'steel').box(-2.5, -.2, -2.1, .55, 2.6, 4.2, 'steel')
    r.child('right_strut', (-3.1, .9, 0)).box(-.25, 0, -.3, .4, 4, .6, 'grey').box(-.4, 3.3, -.65, .6, 1.2, 1.3, 'latch') # haste e cotovelo
    f = r.child('right_forearm', (-1, 5, 0)); f.box(-2.4, .2, -2.3, .55, 3.4, 4.6, 'steel').box(-2.4, .2, -2.4, 4.2, 3.4, .55, 'steel').box(-2.25, 3.5, -2.2, 4.5, .5, 4.4, 'red').box(-2.55, 1, -.4, .3, 1.8, .8, 'ice')
    r.box(-2.75, 8.95, -1.75, 3.5, 1.6, 3.5, 'dark')
    m.mirror('right_arm', 'left_arm')
    w = m['body'].child('waist'); w.box(-3.85, 9.85, -2.1, 7.7, 1.3, 4.2, 'grey').box(-.9, 9.7, -2.4, 1.8, 1.6, .5, 'red')
    t = m['right_leg'].child('right_thigh'); t.box(-1.95, -1.2, -1.9, 3.75, 8.5, 3.8, 'cloth')
    t.child('right_rod', (-2.15, -.2, 0)).box(-.2, 0, -.3, .45, 6.2, .6, 'grey').box(-.3, 5.6, -.65, .6, 1.2, 1.3, 'latch'); t.child('right_cuisse', (0, .9, -2.05)).box(-1.85, 0, -.3, 3.55, 3.8, .6, 'steel'); t.child('right_knee', (0, 5.4, -2)).box(-1.3, 0, -.25, 2.5, 1.2, .5, 'red')
    f = m['right_leg'].child('right_boot'); f.box(-2, 7.2, -1.95, 3.85, 3.6, 3.9, 'cloth')
    f.child('right_shin', (0, 7.3, -2.05)).box(-1.85, 0, -.3, 3.55, 2.8, .6, 'steel').box(-2.35, -.3, 1.75, .5, 3.4, .6, 'grey')
    f.child('right_foot', (0, 10.4, 0)).box(-2.15, 0, -2.75, 4.15, 1.55, 4.9, 'steel').box(-1.8, .3, -3.05, 3.45, 1.15, .5, 'red').box(-1.3, 1.45, -1.7, 2.45, .2, 2.7, 'ice')
    m.mirror('right_leg', 'left_leg')
    return m

def case():
    """Deitada no chao: y cresce para baixo, o chao e y = 0, a alca aponta para o jogador (-z) e a dobradica fica do outro lado."""
    m = Model('case', mats(), tints=(ST, RED, ICE), second=(RED,), roots=dict(base=(0, 0, 0), lid=(0, -2.1, 4.9), handle=(0, -2.1, -5), plates=(0, -1.2, 0), wing_r=(-6.6, -2.1, 0), wing_l=(6.6, -2.1, 0)))
    def half(p, y, z, out): # y: onde comeca; out: face de fora
        p.box(-7, y, z, 14, .6, 10, 'steel', **{out: [('seam', .5), B]}).box(-7.25, y, z-.25, 1.4, 2.1, 1.4, 'grey').box(5.85, y, z-.25, 1.4, 2.1, 1.4, 'grey').box(-7.25, y, z+8.85, 1.4, 2.1, 1.4, 'grey').box(5.85, y, z+8.85, 1.4, 2.1, 1.4, 'grey')
        yy = y if out == 'bottom' else y+.02
        p.box(-7, yy, z+1, .7, 2, 8, 'steel', west=('stripe', RED, .5, 3)).box(6.3, yy, z+1, .7, 2, 8, 'steel', east=('stripe', RED, .5, 3)).box(-5.9, yy, z, 11.8, 2, .7, 'steel').box(-5.9, yy, z+9.3, 11.8, 2, .7, 'steel')
    half(m['base'], -.7, -5, 'bottom'); m['base'].cubes[0]['o'][1] = -.6
    for c in m['base'].cubes[1:]: c['o'][1] = -2.1
    for c in m['base'].cubes[1:]: c['s'][1] = min(c['s'][1], 2.08)
    m['base'].box(-6.2, -.95, -4.2, 12.4, .4, 8.4, 'dark')
    half(m['lid'], -2.1, -9.9, 'top'); m['lid'].box(-6.2, -1.55, -9.1, 12.4, .4, 8.4, 'dark', bottom=('hex', (70, 80, 96), .5)).box(-4.6, -2.3, -7.6, 9.2, .3, 5.2, 'cloth').box(-1.1, -2.42, -9.6, 2.2, .4, 9.2, 'red').box(-2.9, -2.42, -6.4, 1.1, .3, 2.8, 'ice').box(1.8, -2.42, -6.4, 1.1, .3, 2.8, 'ice')
    for x in (-4.6, 3.4): m['lid'].box(x, -1.1, -10.35, 1.2, 1.2, .6, 'latch', north=SH); m['base'].box(x+.1, -1.9, -5.3, 1, .9, .5, 'grey')
    h = m['handle']; h.box(-2.3, -.45, -1.5, .7, .8, 1.7, 'grey').box(1.6, -.45, -1.5, .7, .8, 1.7, 'grey').box(-2.3, -.5, -2.2, 4.6, .9, .9, 'dark', north=SV)
    p = m['plates'] # laminas dobradas: e o que sobe pelo corpo
    for i in range(5): p.box(-5.6, -.35-(i % 2)*.12, -3.9+i*1.6, 11.2, .7, 1.35, 'steel' if i % 2 == 0 else 'grey')
    p.box(-4.9, -.62, -.9, 2.4, .5, 1.8, 'dark').box(2.5, -.62, -.9, 2.4, .5, 1.8, 'dark').box(-4.6, -.72, -.3, 1.8, .2, .6, 'ice').box(2.8, -.72, -.3, 1.8, .2, .6, 'ice')
    for n, s in (('wing_r', -1), ('wing_l', 1)): # abas laterais que se abrem no chao
        x = -.2 if s > 0 else -3.8; m[n].box(x, -.02, -3.9, 4, .5, 7.8, 'grey').box(x+.35, -.28, -3.3, 3.3, .35, 2, 'steel').box(x+.35, -.28, -1, 3.3, .35, 2, 'grey').box(x+.35, -.28, 1.3, 3.3, .35, 2, 'steel')
    return m

if __name__ == '__main__':
    root = Path(__file__).parent.parent; res = root/'src/main/resources/assets/exoarmors'; prev = Path(sys.argv[1]); a, k = mk25(), case()
    for m in (a, k): m.export(res); print(m.name, 'atlas', m.size, 'cubos', sum(len(p.cubes) for p in m.parts.values()), 'coincidentes', len(m.fights()))
    for piece, roots in SLOTS.items(): a.render(256, -28, 14, only=roots).resize((64, 64), Image.LANCZOS).save(res/f'textures/item/mk25_{piece}.png')
    (res/'textures/suit/case_c.png').unlink(missing_ok=True) # a maleta nao passa pelo editor de blocos
    shut = [n for n in k.parts if not n.startswith('wing')]
    from suits import mk2; z = mk2(); z.settle(); z.pack(); z.paint(); im = Image.new('RGBA', (2240, 700), (92, 104, 118, 255))
    for i, y in enumerate((-28, 152)): im.alpha_composite(a.render(680, y, 10), (i*560, 10))
    im.alpha_composite(z.render(680, -28, 10), (1560, 10)); im.alpha_composite(k.render(330, -28, -28, only=shut), (1160, 10)); im.alpha_composite(k.render(380, -28, -28, pose=dict(lid=(-108, 0, 0), wing_r=(0, 0, 8), wing_l=(0, 0, -8))), (1130, 310)); im.convert('RGB').save(prev/'mk25.png')
