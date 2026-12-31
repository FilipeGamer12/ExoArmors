"""Gera texturas, modelos, pesquisa, receitas e traducoes do ExoArmors."""
import json, random, sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw
R = Path(__file__).parent.parent/'src/main/resources'; A = R/'assets/exoarmors'; D = R/'data'
def w(p, o): p.parent.mkdir(parents=True, exist_ok=True); p.write_text(json.dumps(o, ensure_ascii=False, indent=1), encoding='utf-8')
X = 'exoarmors:'

# ---------------------------------------------------------------- icones de componentes (32x32)
def canvas(n=32): im = Image.new('RGBA', (n, n)); return im, ImageDraw.Draw(im)
def finish(im, seed):
    """Contorno escuro, luz no topo-esquerda e leve ruido."""
    a = np.asarray(im).astype(int).copy(); m = a[..., 3] > 0; rng = np.random.default_rng(seed)
    a[..., :3] += (rng.normal(0, 4, m.shape)[..., None]*m[..., None]).astype(int)
    up = np.zeros_like(m); up[1:, 1:] = m[:-1, :-1]; dn = np.zeros_like(m); dn[:-1, :-1] = m[1:, 1:]
    a[..., :3][m & ~up] += 38; a[..., :3][m & ~dn] -= 42
    out = np.zeros_like(m)
    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)): out |= np.roll(m, (dy, dx), (0, 1))
    a[out & ~m] = (18, 18, 24, 255)
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA')
def item(name, fn):
    im, d = canvas(); fn(d); im = finish(im, hash(name) % 999 if False else sum(map(ord, name)))
    if name in GLOW: # pontos luminosos por cima do sombreamento
        d2 = ImageDraw.Draw(im); GLOW[name](d2)
    p = A/f'textures/item/{name}.png'; p.parent.mkdir(parents=True, exist_ok=True); im.save(p)
AM, CY, VI = (255, 158, 60), (120, 238, 255), (190, 110, 255)
GLOW = dict(pressure_core=lambda d: (d.rectangle((13, 12, 18, 19), fill=AM), d.rectangle((14, 13, 16, 16), fill=(255, 226, 150))),
    control_circuit=lambda d: [(d.rectangle((x+1, 8, x+3, 14), fill=AM), d.rectangle((x+1, 9, x+2, 12), fill=(255, 232, 170))) for x in (7, 14, 21)],
    ion_circuit=lambda d: (d.rectangle((13, 12, 18, 17), fill=CY), d.rectangle((14, 13, 16, 15), fill=(232, 252, 255)), d.line((19, 14, 25, 14), fill=CY), d.line((25, 14, 25, 20), fill=CY), d.line((6, 15, 12, 15), fill=CY), d.line((6, 9, 6, 15), fill=CY), d.line((15, 18, 15, 23), fill=CY)),
    swarm_circuit=lambda d: (d.line((16, 8, 16, 23), fill=VI), d.line((9, 12, 23, 20), fill=VI), d.line((23, 12, 9, 20), fill=VI), [d.rectangle((x-1, y-1, x+1, y+1), fill=(226, 190, 255)) for x, y in ((16, 8), (23, 12), (23, 20), (16, 24), (9, 20), (9, 12))], d.rectangle((14, 14, 18, 18), fill=(236, 214, 255))),
    ion_thruster=lambda d: (d.rectangle((11, 23, 20, 25), fill=CY), d.rectangle((13, 24, 18, 27), fill=(224, 252, 255))),
    ion_cell=lambda d: (d.rectangle((13, 9, 18, 23), fill=CY), d.rectangle((14, 10, 15, 21), fill=(235, 253, 255))),
    dock_kit=lambda d: (d.line((11, 19, 20, 19), fill=(70, 214, 196)), d.line((17, 16, 20, 19), fill=(70, 214, 196)), d.line((17, 22, 20, 19), fill=(70, 214, 196))),
    dock_bay=lambda d: (d.line((9, 25, 22, 25), fill=(70, 214, 196)),), net_coupler=lambda d: (d.rectangle((14, 13, 17, 18), fill=(70, 214, 196)), d.line((9, 9, 22, 9), fill=(70, 214, 196)), d.line((9, 22, 22, 22), fill=(70, 214, 196))),
    hexalloy_scale=lambda d: d.line((16, 9, 16, 22), fill=VI), nano_link=lambda d: (d.ellipse((13, 13, 18, 18), fill=VI), d.arc((4, 4, 27, 27), 200, 250, fill=VI), d.arc((4, 4, 27, 27), 20, 70, fill=VI)),
    swarm_core=lambda d: [d.rectangle((x, y, x+2, y+2), fill=VI) for x, y in ((14, 14), (14, 6), (21, 10), (21, 19), (14, 23), (7, 19), (7, 10))])
def rivets(d, pts, c=(40, 40, 44)): [d.point(p, fill=c) for p in pts]
def plate(c1, c2):
    def f(d): d.polygon([(5, 8), (22, 4), (27, 22), (10, 27)], fill=c1); d.polygon([(9, 11), (20, 8), (23, 20), (12, 23)], fill=c2); rivets(d, [(7, 9), (21, 6), (25, 21), (11, 25)])
    return f
PARTS = dict(
    reinforced_plate=plate((104, 100, 98), (122, 116, 112)),
    servo_motor=lambda d: (d.rectangle((8, 7, 23, 22), fill=(96, 98, 104)), d.rectangle((8, 11, 23, 13), fill=(178, 136, 66)), d.rectangle((8, 17, 23, 19), fill=(178, 136, 66)), d.rectangle((14, 3, 17, 7), fill=(190, 194, 200)), d.rectangle((11, 23, 20, 27), fill=(60, 62, 68))),
    pressure_core=lambda d: (d.ellipse((5, 5, 26, 26), fill=(170, 100, 64)), d.rectangle((3, 14, 28, 17), fill=(178, 136, 66)), d.rectangle((14, 3, 17, 28), fill=(178, 136, 66)), d.rectangle((11, 10, 20, 21), fill=(50, 44, 40))),
    # MK1: chapa de latao com valvulas; MK2: placa ceramica com trilhas; MK3: hexaliga com uma malha de nos
    control_circuit=lambda d: (d.rectangle((4, 17, 27, 26), fill=(116, 74, 44)), d.rectangle((4, 16, 27, 17), fill=(178, 136, 66)), [(d.rectangle((x, 7, x+4, 15), fill=(96, 84, 72)), d.rectangle((x, 15, x+4, 17), fill=(60, 54, 50)), d.point((x+2, 5), fill=(150, 150, 150)), d.point((x+2, 6), fill=(150, 150, 150))) for x in (7, 14, 21) if x < 24], [d.line((x, 19, x, 24), fill=(214, 150, 84)) for x in (7, 11, 15, 19, 23)], d.line((7, 22, 23, 22), fill=(214, 150, 84)), rivets(d, [(5, 18), (26, 18), (5, 25), (26, 25)], (70, 50, 30))),
    ion_circuit=lambda d: (d.rectangle((4, 6, 27, 25), fill=(208, 213, 218)), d.rectangle((4, 6, 27, 8), fill=(38, 66, 128)), d.rectangle((11, 10, 20, 19), fill=(44, 50, 62)), [d.rectangle((x, 26, x+1, 28), fill=(38, 66, 128)) for x in range(6, 26, 4)], d.rectangle((21, 21, 25, 23), fill=(120, 128, 140))),
    swarm_circuit=lambda d: (d.polygon([(16, 2), (28, 9), (28, 22), (16, 29), (4, 22), (4, 9)], fill=(66, 69, 84)), d.polygon([(16, 5), (25, 10), (25, 21), (16, 26), (7, 21), (7, 10)], fill=(30, 31, 40))),
    ceramic_plate=plate((206, 211, 216), (226, 230, 234)),
    ion_thruster=lambda d: (d.polygon([(11, 4), (20, 4), (23, 14), (25, 24), (6, 24), (8, 14)], fill=(150, 158, 168)), d.rectangle((9, 11, 22, 13), fill=(38, 66, 128)), d.rectangle((8, 18, 23, 19), fill=(44, 48, 58))),
    ion_cell=lambda d: (d.rectangle((10, 5, 21, 26), fill=(66, 72, 84)), d.rectangle((13, 3, 18, 5), fill=(190, 196, 204)), d.rectangle((9, 7, 22, 8), fill=(38, 66, 128)), d.rectangle((9, 24, 22, 25), fill=(38, 66, 128))),
    hexalloy_scale=lambda d: (d.polygon([(16, 3), (27, 9), (27, 21), (16, 28), (5, 21), (5, 9)], fill=(74, 77, 92)), d.polygon([(16, 7), (23, 11), (23, 20), (16, 24), (9, 20), (9, 11)], fill=(56, 58, 70))),
    nano_link=lambda d: (d.rectangle((9, 9, 22, 22), fill=(56, 58, 70)), d.rectangle((6, 14, 25, 17), fill=(146, 150, 166)), d.rectangle((14, 6, 17, 25), fill=(146, 150, 166)), d.rectangle((11, 11, 20, 20), fill=(34, 35, 44))),
    dock_kit=lambda d: (d.rectangle((4, 9, 27, 26), fill=(86, 91, 101)), d.rectangle((4, 9, 27, 12), fill=(184, 104, 62)), d.rectangle((11, 5, 20, 9), fill=(58, 62, 70)), d.rectangle((13, 6, 18, 8), fill=(158, 164, 172)), d.rectangle((8, 15, 23, 23), fill=(40, 44, 52))),
    dock_bay=lambda d: (d.rectangle((6, 4, 25, 27), fill=(86, 91, 101)), d.rectangle((9, 7, 22, 24), fill=(30, 32, 38)), d.ellipse((13, 8, 18, 13), fill=(206, 211, 216)), d.rectangle((12, 14, 19, 22), fill=(206, 211, 216))),
    net_coupler=lambda d: (d.rectangle((3, 13, 28, 18), fill=(58, 62, 70)), d.rectangle((9, 8, 22, 23), fill=(86, 91, 101)), d.rectangle((12, 11, 19, 20), fill=(30, 32, 38))),
    swarm_core=lambda d: [d.polygon([(x, y-5), (x+4, y-2), (x+4, y+2), (x, y+5), (x-4, y+2), (x-4, y-2)], fill=(74, 77, 92)) for x, y in ((15, 15), (15, 7), (22, 11), (22, 20), (15, 24), (8, 20), (8, 11))])

# ---------------------------------------------------------------- texturas dos blocos (32x32, folha por material)
def tex(name, fn, n=32):
    im, d = canvas(n); fn(d); a = np.asarray(im).astype(int).copy(); a[..., :3] += np.random.default_rng(5).normal(0, 3.5, (n, n))[..., None].astype(int)
    p = A/f'textures/block/{name}.png'; p.parent.mkdir(parents=True, exist_ok=True); Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA').save(p)
def metal(c, vents=False):
    def f(d):
        d.rectangle((0, 0, 31, 31), fill=c); d.rectangle((0, 0, 31, 0), fill=tuple(v+30 for v in c)); d.rectangle((0, 0, 0, 31), fill=tuple(v+18 for v in c)); d.rectangle((0, 31, 31, 31), fill=tuple(v-26 for v in c)); d.rectangle((31, 0, 31, 31), fill=tuple(v-20 for v in c))
        d.rectangle((3, 3, 28, 28), outline=tuple(v-18 for v in c)); rivets(d, [(2, 2), (29, 2), (2, 29), (29, 29)], tuple(v-34 for v in c))
        if vents: [d.rectangle((7, y, 24, y+1), fill=(20, 22, 26)) for y in range(8, 25, 4)]
    return f
def screen(d):
    d.rectangle((0, 0, 31, 31), fill=(10, 16, 22)); d.rectangle((1, 1, 30, 30), outline=(40, 96, 110))
    [d.line((4, y, 4+l, y), fill=(84, 232, 255)) for y, l in ((5, 14), (8, 9), (11, 17), (14, 6))]
    [d.rectangle((5+i*4, 27-h, 7+i*4, 27), fill=(60, 170, 190)) for i, h in enumerate((4, 7, 5, 9, 3, 8))]
    [d.rectangle((x, y, x+2, y+2), fill=(255, 158, 60)) for x, y in ((24, 4), (24, 9), (20, 13))]; d.line((25, 6, 25, 10), fill=(180, 110, 50)); d.line((21, 11, 25, 11), fill=(180, 110, 50))
def desk(d):
    """Teclado, mouse e mouse pad da bancada, desenhados como quem senta nela os ve; 5 pixels por unidade do modelo."""
    gap, cap, top = (20, 23, 28), (50, 56, 66), (78, 86, 99); teal, amber = ((36, 132, 124), (70, 214, 196)), ((150, 92, 34), (232, 160, 66)); d.rectangle((0, 0, 63, 63), fill=gap)
    rows = [[4, -1, 3, 3, 3, 3, -1, 3, 3, 3, 3, -1, 3, 3, 3, 3], [3]*12+[7], [5]+[3]*12+[2], [6]+[3]*10+[9], [4, 4, 5, 21, 5, 4, 5]] # larguras; -1 e um vao
    for r, ks in enumerate(rows):
        x, y = 0, r*5
        for i, k in enumerate(ks):
            if k < 0: x += 1; continue
            c, h = teal if (r, i) == (0, 0) else amber if (r, i) == (3, 11) else (cap, top); w = min(k, 56-x)
            if w > 0: d.rectangle((x, y, x+w-1, y+3), fill=c); d.rectangle((x, y, x+w-1, y+1), fill=h)
            x += k+1
    d.rectangle((0, 28, 22, 52), fill=(30, 34, 42)); d.rectangle((0, 28, 22, 52), outline=(58, 66, 78)); d.line((3, 49, 7, 49), fill=(70, 214, 196)) # mouse pad
    d.rectangle((26, 28, 33, 40), fill=(126, 135, 148)); d.line((29, 28, 29, 33), fill=(40, 45, 54)); d.line((30, 28, 30, 33), fill=(40, 45, 54)); d.line((26, 34, 33, 34), fill=(64, 71, 83)); d.line((26, 28, 26, 40), fill=(150, 159, 171)) # botoes, vao da roda e palma
    for i, c in enumerate(((36, 41, 50), (34, 38, 46), (92, 100, 113), (84, 240, 220), (18, 20, 24), (138, 147, 160))): d.rectangle((58, i*6, 63, i*6+5), fill=c)
def pad(d):
    metal((66, 72, 84))(d); d.ellipse((5, 5, 26, 26), outline=(84, 232, 255)); d.rectangle((10, 8, 14, 23), fill=(40, 44, 52)); d.rectangle((17, 8, 21, 23), fill=(40, 44, 52)); d.line((15, 3, 16, 3), fill=(255, 158, 60))
def fire(lit):
    def f(d):
        metal((92, 88, 84))(d); d.rectangle((6, 10, 25, 25), fill=(24, 20, 18))
        for x in range(8, 25, 4): d.rectangle((x, 11, x+1, 24), fill=(255, 150, 44) if lit else (56, 48, 44))
        d.rectangle((6, 5, 25, 7), fill=(178, 136, 66))
    return f
CF, CL, CD, CR, CW = (68, 74, 85), (90, 97, 110), (34, 38, 45), (80, 87, 100), (17, 25, 28) # moldura, brilho, sombra, anilha e vidro do cabo
def cable_tex(d):
    """Braco do cabo, 4 pixels por unidade: 20 de largura e 20 de comprimento, da emenda (x 0) ate o miolo. Igual dos dois lados do eixo, e com meia anilha na emenda: dois bracos se completam em qualquer posicao."""
    d.rectangle((0, 0, 31, 31), fill=CF); [d.line((0, y, 31, y), fill=c) for y, c in ((0, CL), (3, CD), (16, CD), (19, CL))]; d.rectangle((3, 4, 16, 15), fill=CW); [d.line((3, y, 16, y), fill=(9, 14, 16)) for y in (4, 15)]
    for a, b in ((0, 1), (18, 20)): d.rectangle((a, 0, b, 19), fill=CR)
    for x in (2, 17): d.line((x, 0, x, 19), fill=CD)
    d.line((3, 4, 3, 15), fill=(9, 14, 16)); d.line((16, 4, 16, 15), fill=(9, 14, 16))
def cable_duct(d): d.rectangle((0, 0, 31, 31), fill=(46, 50, 58)); [d.rectangle((0, y, 31, y+2), fill=(66, 72, 83)) for y in (0, 29)]; d.rectangle((0, 12, 31, 19), fill=(26, 30, 36)); [d.rectangle((x, 9, x+2, 22), fill=(74, 81, 93)) for x in (3, 14, 25)]
def cable_core(d):
    """Miolo: 23 pixels de lado, com a janela no mesmo lugar da dos bracos."""
    d.rectangle((0, 0, 31, 31), fill=CR); d.rectangle((0, 0, 22, 22), outline=CL); d.rectangle((1, 1, 21, 21), outline=CF); d.rectangle((4, 4, 18, 18), outline=CD); d.rectangle((5, 5, 17, 17), fill=CW, outline=(9, 14, 16))
    [d.point(q, fill=(40, 44, 52)) for q in ((2, 2), (20, 2), (2, 20), (20, 20))]
TEX = dict(cable=cable_tex, cable_duct=cable_duct, cable_core=cable_core, metal_dark=metal((58, 63, 73)), metal_light=metal((150, 157, 166)), metal_vent=metal((72, 78, 90), True), brass=metal((170, 130, 66)), copper=metal((164, 94, 62)), iron=metal((92, 88, 84)), screen=screen, desk=desk, pad=pad)

def cube(f, t, tex, emit=0, rot=None, **over):
    def uv(face):
        x0, y0, z0 = f; x1, y1, z1 = t
        u = dict(north=(x0, 16-y1, x1, 16-y0), south=(x0, 16-y1, x1, 16-y0), west=(z0, 16-y1, z1, 16-y0), east=(z0, 16-y1, z1, 16-y0), up=(x0, z0, x1, z1), down=(x0, z0, x1, z1))[face]
        def fit(a, b): # fora do bloco, a textura recomeca em vez de esticar a borda
            if a >= 0 and b <= 16: return a, b
            if b-a >= 16: return 0, 16
            k = a % 16; k = min(k, 16-(b-a)); return round(k, 3), round(k+b-a, 3)
        (a, c), (b, d) = fit(u[0], u[2]), fit(u[1], u[3]); return [a, b, c, d]
    e = {'from': f, 'to': t, 'faces': {k: {'uv': [0, 0, 16, 16] if k in over else uv(k), 'texture': '#'+over.get(k, tex)} for k in ('north', 'south', 'east', 'west', 'up', 'down')}}
    if emit: e['neoforge_data'] = {'block_light': emit, 'sky_light': emit}
    if rot: e['rotation'] = rot
    return e
T = lambda *n, p='metal_dark': {**{k: X+'block/'+k for k in n}, 'particle': X+'block/'+p}
DISP = {'display': {'gui': {'rotation': [30, 225, 0], 'scale': [.6]*3}, 'ground': {'translation': [0, 3, 0], 'scale': [.25]*3}, 'fixed': {'scale': [.5]*3}, 'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [.375]*3}, 'firstperson_righthand': {'rotation': [0, 135, 0], 'scale': [.4]*3}, 'firstperson_lefthand': {'rotation': [0, 225, 0], 'scale': [.4]*3}}}
MODELS = {
}
def bit(f, t, flat, img=None, emit=0):
    """Peca pintada pela folha desk.png: cor lisa nos lados e, em cima, o recorte img (esquerda, topo, direita, base) de quem olha."""
    e = cube(f, t, 'desk', emit); side = [14.75, flat*1.5+.25, 15.5, flat*1.5+1]
    for k in e['faces'].values(): k['uv'] = side
    if img: l, tp, r, b = (v/4 for v in img); e['faces']['up']['uv'] = [r, b, l, tp]; e['sheet'] = True # a direita de quem olha e o x menor
    return e
KEYBOARD = [bit([-5.4, 11, 2.4], [6.4, 11.34, 6.7], 0), *[bit([-5.1, 11.34, 2.66+i*.74], [6.1, 11.56+i*.07, 3.32+i*.74], 1, (0, 20-i*5, 56, 24-i*5)) for i in range(5)], bit([-5.1, 11.34, 6.42], [6.1, 11.42, 6.54], 3, emit=9),
    bit([-11.2, 11, 1.9], [-6.6, 11.07, 6.9], 4, (0, 28, 23, 53)), bit([-9.9, 11.07, 2.75], [-7.9, 11.46, 5.85], 2), bit([-9.75, 11.46, 2.95], [-8.05, 11.8, 5.65], 5, (26, 28, 34, 41)), bit([-9.55, 11.8, 3.15], [-8.25, 12, 4.35], 5), bit([-9.03, 11.72, 4.75], [-8.77, 11.96, 5.25], 3, emit=9), bit([-8.98, 11.02, 5.8], [-8.82, 11.2, 11.35], 4)]
# Bancada: 2 blocos de largura. A metade principal vai de x 0 a 16 e a outra de -16 a 0 (a direita de quem olha de frente).
LIFT = 3 # altura dos pes a mais; o tampo fica a 14
lift = lambda els: [{**e, 'from': [e['from'][0], e['from'][1]+LIFT, e['from'][2]], 'to': [e['to'][0], e['to'][1]+LIFT, e['to'][2]]} for e in els]
BENCH = [cube([10, 0, 2], [15, 12, 15], 'metal_vent'), cube([-15, 0, 2], [-10, 12, 15], 'metal_dark'), cube([-10, 3.8, 12], [10, 12, 13.5], 'metal_dark'), cube([-10, 2.3, 12.4], [10, 3.8, 13.1], 'copper'),
    *[cube([-14.4, y, 1.4], [-10.6, y+3.2, 2], 'metal_light') for y in (.8, 4.4, 8)], *[cube([-13.4, y+1.3, 1], [-11.6, y+2, 1.4], 'brass') for y in (.8, 4.4, 8)]] + lift([
    cube([-16, 9, 1], [16, 11, 16], 'metal_light'), cube([-15.6, 9.5, .6], [15.6, 10.4, 1], 'copper'),
    *KEYBOARD,
    cube([-4, 11, 10.6], [4, 11.7, 14.6], 'metal_dark'), cube([-1.6, 11.7, 12.9], [1.6, 17, 14], 'metal_light'),
    cube([-11, 12.4, 11.7], [11, 23.6, 12.9], 'metal_dark', 6, south='metal_vent'), cube([-11.4, 11.9, 11.3], [11.4, 12.8, 13.2], 'copper'), cube([-11.3, 23.2, 11.4], [11.3, 24, 13.1], 'metal_light'), cube([-11.4, 12.8, 11.4], [-10.6, 23.2, 13.1], 'metal_light'), cube([10.6, 12.8, 11.4], [11.4, 23.2, 13.1], 'metal_light'),
    # impressora de pecas, a esquerda de quem olha
    cube([10.6, 11, 2.8], [15.4, 11.7, 7.6], 'metal_dark'), cube([11.1, 11.7, 3.3], [14.9, 12, 7.1], 'pad', 7, up='pad'), cube([13.9, 12.2, 8.6], [15.5, 19, 10.2], 'metal_light'), cube([13.4, 11, 8.1], [16, 12.2, 10.7], 'brass'), cube([12.3, 18.1, 4.4], [13.7, 19.3, 9.9], 'copper'), cube([13.7, 18.4, 8.9], [14.4, 19.6, 9.9], 'metal_dark'), cube([12.5, 16.4, 4.7], [13.5, 18.1, 5.7], 'metal_dark'), cube([12.75, 15.6, 4.95], [13.25, 16.4, 5.45], 'screen', 13),
    # medidor de energia, a direita
    cube([-15.4, 11, 9.4], [-12.2, 12, 13.4], 'brass'), cube([-15, 12, 10], [-12.6, 20, 12.8], 'metal_dark'), cube([-15.3, 20, 9.7], [-12.3, 20.7, 13.1], 'brass')])
def half(els, side):
    lo, hi, out = (-16, 0, []) if side else (0, 16, [])
    for e in els:
        a, b = max(e['from'][0], lo), min(e['to'][0], hi)
        if b-a < .01: continue
        f = {k: dict(v) for k, v in e['faces'].items()}; n = {**e, 'from': [a-lo, *e['from'][1:]], 'to': [b-lo, *e['to'][1:]], 'faces': f}
        whole = e['to'][0]-e['from'][0]
        if n.pop('sheet', 0): u, w = f['up']['uv'][0], f['up']['uv'][2]; at = lambda q: round(u+(q-e['from'][0])/whole*(w-u), 4); f['up']['uv'] = [at(a), f['up']['uv'][1], at(b), f['up']['uv'][3]]
        elif e['faces']['up']['texture'] == '#desk': pass
        else:
         for k in ('north', 'south', 'up', 'down'): f[k]['uv'] = [round(v, 3) for v in ((a-lo), f[k]['uv'][1], (b-lo), f[k]['uv'][3])] if whole > 6 else f[k]['uv']
        if a > e['from'][0]+.01: f.pop('west')
        if b < e['to'][0]-.01: f.pop('east')
        out.append(n)
    return out
BT = T('metal_dark', 'metal_light', 'metal_vent', 'screen', 'desk', 'brass', 'copper', 'pad')
MODELS['exo_bench'] = dict(textures=BT, elements=half(BENCH, 0)); MODELS['exo_bench_side'] = dict(textures=BT, elements=half(BENCH, 1))
# o Gerador a Vapor e feito por tools/generator.py

def coplanar(name, els):
    """Recusa modelos com faces no mesmo plano (z-fighting)."""
    for i, a in enumerate(els):
        for b in els[i+1:]:
            for ax in range(3):
                for k in ('from', 'to'):
                    o = [q for q in range(3) if q != ax]
                    assert abs(a[k][ax]-b[k][ax]) > .01 or any(min(a['to'][q], b['to'][q])-max(a['from'][q], b['from'][q]) < .05 for q in o), (name, a['from'], b['from'], 'xyz'[ax], k)
# ---------------------------------------------------------------- pesquisa
c = lambda *p: [{'tier': t, 'amount': a} for t, a in p]
def ing(i, n=1): return {('tag' if i[0] == '#' else 'item'): i.lstrip('#') if ':' in i else X+i.lstrip('#'), 'count': n}
RESEARCH = {
 'foundations': ('control_circuit', 0, 0, [], c((0, 15)), [('minecraft:redstone', 8), ('#c:ingots/copper', 8)], 0, []),
 'mk1_frame': ('mk1_chestplate', 1, 0, ['foundations'], c((0, 40)), [('#c:ingots/iron', 16), ('#c:ingots/copper', 8)], 2000, []),
 'mk1_piston': ('minecraft:iron_pickaxe', 2, -1, ['mk1_frame'], c((1, 30)), [('minecraft:piston', 4)], 6000, ['mining']),
 'mk1_overpressure': ('minecraft:blaze_powder', 2, 1, ['mk1_frame'], c((1, 40)), [('pressure_core', 1), ('minecraft:blaze_powder', 4)], 8000, ['overpressure']),
 'ion_theory': ('ion_cell', 3, 0, ['mk1_piston', 'mk1_overpressure'], c((1, 90)), [('minecraft:amethyst_shard', 16), ('#c:ingots/gold', 8)], 20000, []),
 'mk2_frame': ('mk2_chestplate', 4, 0, ['ion_theory'], c((1, 160)), [('ion_cell', 2), ('#c:gems/diamond', 4)], 50000, []),
 'mk2_afterburner': ('ion_thruster', 5, -1, ['mk2_frame'], c((2, 40)), [('ion_thruster', 2)], 40000, ['boost']),
 'mk2_optics': ('minecraft:spyglass', 5, 0, ['mk2_frame'], c((2, 40)), [('ion_circuit', 3), ('minecraft:spyglass', 1)], 40000, ['scanner', 'night_vision']),
 'mk2_excavation': ('minecraft:diamond_pickaxe', 5, 1, ['mk2_frame'], c((2, 70)), [('servo_motor', 6), ('#c:gems/diamond', 4)], 60000, ['area_mining']),
 'swarm_theory': ('swarm_core', 6, 0, ['mk2_afterburner', 'mk2_optics', 'mk2_excavation'], c((2, 180)), [('minecraft:ender_pearl', 8), ('minecraft:echo_shard', 2)], 100000, []),
 'mk3_frame': ('mk3_chestplate', 7, 0, ['swarm_theory'], c((2, 300)), [('nano_link', 2), ('#c:ingots/netherite', 1)], 150000, []),
 'mk3_recall': ('nano_link', 8, -1, ['mk3_frame'], c((3, 40)), [('nano_link', 4), ('minecraft:ender_eye', 4)], 120000, ['recall']),
 'mk3_drones': ('hexalloy_scale', 8, 0, ['mk3_frame'], c((3, 80)), [('swarm_core', 1), ('swarm_circuit', 2)], 150000, ['drones']),
 'mk3_shield': ('minecraft:shield', 8, 1, ['mk3_frame'], c((3, 120)), [('ion_cell', 6), ('minecraft:nether_star', 1)], 180000, ['shield']),
}
# ---------------------------------------------------------------- montagem na bancada
I, CU, AU = '#c:ingots/iron', '#c:ingots/copper', '#c:ingots/gold'
def alt(*default, **mods):
    """Ingrediente que muda com os mods presentes; a ordem dos argumentos e a prioridade. Um valor pode ser um item ou uma lista deles."""
    many = lambda v: list(v) if isinstance(v, (list, tuple)) and isinstance(v[0], (list, tuple)) else [v]
    return {'choose': [{'mod': m, 'items': [ing(*i) for i in many(v)]} for m, v in mods.items()]+[{'items': [ing(*i) for i in default]}]}
RP, CP, PL, HX = 'reinforced_plate', 'ceramic_plate', '#c:plates/', 'hexalloy_scale'
def brass(n, keep, sheets): return alt((RP, n), create=[(RP, keep), (PL+'brass', sheets)], mekanism=[(RP, keep), ('#c:ingots/steel', n-keep)], immersiveengineering=[(RP, keep), (PL+'steel', n-keep)])
def sturdy(n, keep): return alt((CP, n), create=[(CP, keep), ('create:sturdy_sheet', (n-keep+1)//2)], mekanism=[(CP, keep), ('mekanism:hdpe_sheet', n-keep)], immersiveengineering=[(CP, keep), (PL+'aluminum', n-keep)])
def cell(n): return alt(('ion_cell', n), ae2=[('ion_cell', n-1), ('ae2:energy_cell', 1)], mekanism=[('ion_cell', n-1), ('mekanism:energy_tablet', 2)])
ASM = [ # resultado, qtd, pesquisa, energia, ticks, ingredientes
 ('reinforced_plate', 2, 'foundations', 400, 40, [alt((I, 3), create=(PL+'iron', 3), mekanism=('#c:ingots/steel', 2), immersiveengineering=(PL+'steel', 2)), ('minecraft:coal', 1)]), ('servo_motor', 1, 'foundations', 800, 60, [(I, 2), alt((CU, 2), create=('create:cogwheel', 1), mekanism=('mekanism:alloy_infused', 1), immersiveengineering=('immersiveengineering:component_iron', 1)), ('minecraft:redstone', 3)]),
 ('pressure_core', 1, 'foundations', 1500, 100, [alt((CU, 6), create=(PL+'copper', 6), immersiveengineering=(PL+'copper', 6)), ('minecraft:blast_furnace', 1), alt(('minecraft:bucket', 1), create=('create:fluid_tank', 1))]), ('control_circuit', 1, 'foundations', 1000, 60, [('minecraft:redstone', 4), alt((AU, 1), create=('create:electron_tube', 1), immersiveengineering=('immersiveengineering:electron_tube', 1)), alt(('#c:gems/quartz', 1), ae2=('ae2:logic_processor', 1), refinedstorage=('refinedstorage:basic_processor', 1), mekanism=('#c:circuits/basic', 1), immersiveengineering=('immersiveengineering:component_electronic', 1))]),
 ('net_coupler', 1, 'foundations', 1500, 60, [('control_circuit', 1), alt((CU, 2), ae2=('#c:gems/fluix', 2), refinedstorage=('refinedstorage:quartz_enriched_iron', 2)), ('minecraft:redstone', 2)]),
 ('mk1_helmet', 1, 'mk1_frame', 4000, 160, [brass(5, 3, 4), ('#c:glass_blocks', 2), ('control_circuit', 2)]), ('mk1_chestplate', 1, 'mk1_frame', 8000, 240, [brass(9, 5, 8), ('pressure_core', 1), ('servo_motor', 3), ('control_circuit', 2), ('minecraft:leather', 4)]),
 ('mk1_leggings', 1, 'mk1_frame', 6000, 200, [brass(7, 4, 6), ('servo_motor', 2), ('control_circuit', 1), ('minecraft:leather', 3)]), ('mk1_boots', 1, 'mk1_frame', 4000, 160, [brass(4, 2, 4), alt(('minecraft:piston', 2), create=('create:mechanical_piston', 2)), ('servo_motor', 1), ('control_circuit', 1)]),
 ('ceramic_plate', 2, 'ion_theory', 3000, 60, [('minecraft:clay_ball', 4), alt(('#c:gems/quartz', 3), ae2=('#c:gems/certus_quartz', 3)), alt((I, 1), mekanism=('mekanism:hdpe_sheet', 1), immersiveengineering=(PL+'aluminum', 1))]), ('ion_cell', 1, 'ion_theory', 8000, 100, [('minecraft:amethyst_shard', 4), alt(('minecraft:redstone_block', 1), ae2=('ae2:fluix_crystal', 4), mekanism=('mekanism:energy_tablet', 1)), alt((AU, 2), create=(PL+'gold', 2), immersiveengineering=(PL+'electrum', 2))]),
 ('ion_circuit', 1, 'ion_theory', 6000, 100, [('control_circuit', 1), ('minecraft:amethyst_shard', 2), alt(('#c:gems/quartz', 3), ae2=('ae2:engineering_processor', 1), refinedstorage=('refinedstorage:improved_processor', 1), mekanism=('#c:circuits/advanced', 1), immersiveengineering=('immersiveengineering:component_electronic_adv', 1)), alt((AU, 1), create=('create:polished_rose_quartz', 2))]),
 ('ion_thruster', 1, 'ion_theory', 12000, 140, [('ion_cell', 1), ('ceramic_plate', 2), alt(('minecraft:breeze_rod', 1), create=('create:propeller', 2), mekanism=('mekanism:electrolytic_core', 1)), ('servo_motor', 1)]),
 ('mk2_helmet', 1, 'mk2_frame', 30000, 240, [sturdy(6, 4), ('ion_circuit', 3), ('#c:glass_blocks', 2), alt(('#c:gems/diamond', 1), ae2=('ae2:charged_certus_quartz_crystal', 4))]), ('mk2_chestplate', 1, 'mk2_frame', 60000, 360, [sturdy(12, 8), cell(4), ('ion_thruster', 2), alt(('servo_motor', 4), create=[('servo_motor', 2), ('create:precision_mechanism', 1)]), ('ion_circuit', 2), ('#c:gems/diamond', 3)]),
 ('mk2_leggings', 1, 'mk2_frame', 45000, 300, [sturdy(9, 6), ('ion_cell', 2), ('servo_motor', 4), ('ion_circuit', 1), ('#c:gems/diamond', 2)]), ('mk2_boots', 1, 'mk2_frame', 35000, 260, [sturdy(5, 3), ('ion_thruster', 2), ('servo_motor', 2), ('ion_circuit', 1)]),
 ('dock_kit', 1, 'ion_theory', 20000, 200, [('reinforced_plate', 8), alt(('servo_motor', 8), create=[('servo_motor', 4), ('create:brass_hand', 4)]), ('ceramic_plate', 4), ('ion_circuit', 2), ('ion_cell', 1)]), ('dock_bay', 1, 'ion_theory', 12000, 120, [('ceramic_plate', 4), ('servo_motor', 2), ('ion_circuit', 1), alt(('minecraft:chest', 1), ae2=('ae2:cell_component_1k', 1), refinedstorage=('refinedstorage:1k_storage_part', 1), create=('create:item_vault', 1))]),
 ('hexalloy_scale', 2, 'swarm_theory', 20000, 80, [('#c:ingots/netherite', 1), alt(('minecraft:obsidian', 4), create=(PL+'obsidian', 4), mekanism=('#c:ingots/refined_obsidian', 1)), ('minecraft:amethyst_shard', 4)]), ('nano_link', 1, 'swarm_theory', 25000, 120, [('ion_circuit', 2), alt(('minecraft:ender_pearl', 2), ae2=('ae2:wireless_receiver', 1), refinedstorage=('refinedstorage:range_upgrade', 1), mekanism=('mekanism:teleportation_core', 1)), ('minecraft:echo_shard', 1)]),
 ('swarm_circuit', 1, 'swarm_theory', 40000, 140, [('ion_circuit', 2), (HX, 1), alt(('minecraft:ender_pearl', 2), ae2=('ae2:calculation_processor', 3), refinedstorage=('refinedstorage:advanced_processor', 1), mekanism=('#c:circuits/elite', 1), immersiveengineering=('immersiveengineering:component_electronic_adv', 2)), alt(('#c:gems/diamond', 1), create=('create:precision_mechanism', 1))]),
 ('swarm_core', 1, 'swarm_theory', 60000, 200, [('nano_link', 2), cell(4), ('swarm_circuit', 1), (HX, 2)]),
 ('mk3_helmet', 1, 'mk3_frame', 150000, 400, [(HX, 5), ('nano_link', 1), ('swarm_circuit', 2), ('ion_cell', 2)]), ('mk3_chestplate', 1, 'mk3_frame', 200000, 600, [(HX, 8), ('swarm_core', 1), ('swarm_circuit', 2), alt(('ion_cell', 4), ae2=('ae2:dense_energy_cell', 1), mekanism=('#c:alloys/ultimate', 2)), ('ion_thruster', 2)]),
 ('mk3_leggings', 1, 'mk3_frame', 180000, 500, [(HX, 7), ('nano_link', 1), ('swarm_circuit', 1), ('ion_cell', 3)]), ('mk3_boots', 1, 'mk3_frame', 150000, 400, [(HX, 4), ('swarm_circuit', 1), ('ion_thruster', 2)]),
]
def shaped(pat, key, res, n=1): return {'type': 'minecraft:crafting_shaped', 'pattern': pat, 'key': {k: ({'tag': v[1:]} if v[0] == '#' else {'item': v}) for k, v in key.items()}, 'result': {'id': res, 'count': n}}
def cable():
    a, b = 5.5, 10.5; core = cube([a-.4]*3, [b+.4]*3, 'cable_core'); core['faces'] = {k: {'uv': [0, 0, 11.5, 11.5], 'texture': '#cable_core'} for k in core['faces']}
    L = a-.4; side = {'east': ([L*2, 0, 0, 10], 0), 'west': ([0, 0, L*2, 10], 0), 'up': ([0, 0, L*2, 10], 90), 'down': ([L*2, 0, 0, 10], 90)} # u corre da emenda para o miolo em todas as faces
    arm = {'from': [a, a, 0], 'to': [b, b, L], 'faces': {k: {'uv': u, 'texture': '#cable', **({'rotation': r} if r else {})} for k, (u, r) in side.items()}} # sem tampas: na emenda ninguem as ve
    lid = lambda e, k: {**e, 'faces': {**e['faces'], k: {'uv': [0, 0, 11.5, 11.5], 'texture': '#cable_core'}}}
    TX = T('cable', 'cable_core', p='cable_core'); w(A/'models/block/exo_cable.json', {'parent': 'minecraft:block/block', 'render_type': 'minecraft:solid', 'textures': TX, 'elements': [core]}); w(A/'models/block/exo_cable_arm.json', {'render_type': 'minecraft:solid', 'textures': TX, 'elements': [arm]})
    flip = {'east': ([0, 0, L*2, 10], 0), 'west': ([L*2, 0, 0, 10], 0), 'up': ([L*2, 0, 0, 10], 90), 'down': ([0, 0, L*2, 10], 90)}; back = {'from': [a, a, b+.4], 'to': [b, b, 16], 'faces': {k: {'uv': u, 'texture': '#cable', **({'rotation': r} if r else {})} for k, (u, r) in flip.items()}}
    w(A/'models/item/exo_cable.json', {'parent': 'minecraft:block/block', 'textures': TX, 'render_type': 'minecraft:solid', 'elements': [core, lid(arm, 'north'), lid(back, 'south')], **DISP})
    turn = dict(north={}, east={'y': 90}, south={'y': 180}, west={'y': 270}, up={'x': 270}, down={'x': 90})
    w(A/'blockstates/exo_cable.json', {'multipart': [{'apply': {'model': X+'block/exo_cable'}}]+[{'when': {k: 'true'}, 'apply': {'model': X+'block/exo_cable_arm', **v}} for k, v in turn.items()]})
    w(D/'exoarmors/loot_table/blocks/exo_cable.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': X+'exo_cable'}]}]})
    opt = lambda i: {'id': i, 'required': False}
    w(D/'exoarmors/tags/block/linkable_cables.json', {'values': [opt('ae2:cable_bus'), opt('refinedstorage:cable')]+[opt(f'refinedstorage:{c}_cable') for c in 'white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black'.split()]})
def when(mod, r): return {'neoforge:conditions': [{'type': 'neoforge:mod_loaded', 'modid': mod}], **r}
def recipes():
    b = D/'exoarmors/recipe'
    for n, (r, q, res, fe, t, ins) in enumerate(ASM): w(b/f'assembly/{r}.json', dict(type=X+'assembly', ingredients=[i if isinstance(i, dict) else ing(*i) for i in ins], result={'id': X+r, 'count': q}, energy=fe, time=t, order=n, research=X+res))
    w(b/'exo_bench.json', shaped(['GRG', 'ICI', 'I I'], dict(G='#c:glass_blocks', R='minecraft:redstone_block', I=I, C='minecraft:crafting_table'), X+'exo_bench'))
    w(b/'steam_generator.json', shaped(['CCC', 'IFI', 'IRI'], dict(C=CU, I=I, F='minecraft:furnace', R='minecraft:redstone'), X+'steam_generator'))
    w(b/'suit_rack.json', shaped(['PCP', ' S ', 'PPP'], dict(P=X+'reinforced_plate', S=X+'servo_motor', C=X+'control_circuit'), X+'suit_rack'))
    w(b/'exo_cable.json', shaped(['III', 'RCR', 'III'], dict(I='#c:nuggets/iron', R='minecraft:redstone', C=CU), X+'exo_cable', 8))
    # Caminhos alternativos com maquinas de outros mods: mais baratos que a bancada.
    w(b/'compat/create_plate.json', when('create', dict(type='create:pressing', ingredients=[{'tag': 'c:storage_blocks/iron'}], results=[{'id': X+'reinforced_plate', 'count': 8}])))
    w(b/'compat/create_servo.json', when('create', dict(type='create:mechanical_crafting', accept_mirrored=False, category='misc', key={'S': {'item': 'create:shaft'}, 'C': {'item': 'create:cogwheel'}, 'P': {'tag': 'c:plates/iron'}, 'R': {'item': 'minecraft:redstone'}}, pattern=[' P ', 'CSC', ' R '], result={'id': X+'servo_motor', 'count': 2}, show_notification=False)))
    w(b/'compat/ae2_circuit.json', when('ae2', shaped([' R ', 'LFL', ' R '], dict(R='minecraft:redstone', L='ae2:logic_processor', F='#c:gems/fluix'), X+'control_circuit', 3)))
    w(b/'compat/ae2_nano_link.json', when('ae2', shaped(['CEC', 'WNW', 'CEC'], dict(C='ae2:calculation_processor', E='ae2:engineering_processor', W='ae2:wireless_receiver', N='minecraft:ender_pearl'), X+'nano_link', 2)))
    w(b/'compat/rs_circuit.json', when('refinedstorage', shaped([' R ', 'PSP', ' R '], dict(R='minecraft:redstone', P='refinedstorage:improved_processor', S='#c:silicon'), X+'control_circuit', 3)))
    w(b/'compat/mek_circuit.json', when('mekanism', shaped([' R ', 'CGC', ' R '], dict(R='minecraft:redstone', C='#c:circuits/basic', G='#c:ingots/gold'), X+'control_circuit', 3)))
    w(b/'compat/mek_scale.json', when('mekanism', shaped(['PAP', 'AOA', 'PAP'], dict(P='mekanism:pellet_polonium', A='#c:alloys/ultimate', O='#c:ingots/refined_obsidian'), X+'hexalloy_scale', 8)))
    w(b/'compat/mek_cell.json', when('mekanism', shaped(['SAS', 'ATA', 'SAS'], dict(S='#c:ingots/steel', A='minecraft:amethyst_shard', T='#c:alloys/advanced'), X+'ion_cell', 2)))

# ---------------------------------------------------------------- traducoes: chave -> (pt, en)
L = {}
def t(k, pt, en): L[k] = (pt, en)
def lang():
    t('itemGroup.exoarmors', 'ExoArmors', 'ExoArmors'); t('key.categories.exoarmors', 'ExoArmors', 'ExoArmors')
    for k, pt, en in (('exo_bench', 'Bancada Exo', 'Exo Bench'), ('suit_dock', 'Doca MK2', 'MK2 Dock'), ('suit_rack', 'Doca MK1', 'MK1 Dock'), ('exo_cable', 'Cabo Exo', 'Exo Cable'), ('steam_generator', 'Gerador a Vapor', 'Steam Generator')): t('block.exoarmors.'+k, pt, en)
    for k, pt, en in (('reinforced_plate', 'Placa Reforçada', 'Reinforced Plate'), ('servo_motor', 'Servomotor', 'Servo Motor'), ('pressure_core', 'Núcleo de Pressão', 'Pressure Core'), ('control_circuit', 'Circuito Valvulado', 'Valve Circuit'), ('ion_circuit', 'Circuito Iônico', 'Ion Circuit'), ('swarm_circuit', 'Circuito Neural', 'Neural Circuit'), ('ceramic_plate', 'Placa Cerâmica', 'Ceramic Plate'), ('ion_thruster', 'Propulsor Iônico', 'Ion Thruster'), ('ion_cell', 'Célula Iônica', 'Ion Cell'), ('hexalloy_scale', 'Escama de Hexaliga', 'Hexalloy Scale'), ('nano_link', 'Nanoenlace', 'Nano Link'), ('swarm_core', 'Núcleo de Enxame', 'Swarm Core')): t('item.exoarmors.'+k, pt, en)
    for m, pt, en in (('mk1', 'Ferrolho', 'Deadbolt'), ('mk2', 'Ranger', 'Ranger'), ('mk3', 'Enxame', 'Swarm')):
        t('suit.exoarmors.'+m, f'{m.upper()} {pt.upper()}', f'{m.upper()} {en.upper()}')
        for p, a, b in (('helmet', 'Capacete', 'Helmet'), ('chestplate', 'Peitoral', 'Chestplate'), ('leggings', 'Calças', 'Leggings'), ('boots', 'Botas', 'Boots')): t(f'item.exoarmors.{m}_{p}', f'{a} {m.upper()} {pt}', f'{m.upper()} {en} {b}')
    t('tooltip.exoarmors.energy', '%s / %s FE', '%s / %s FE'); t('tooltip.exoarmors.integrity', 'Integridade: %s%%', 'Integrity: %s%%')
    for k, pt, en in (('mk1.helmet', 'Escafandro com leitura básica de pressão', 'Diving helmet with a basic pressure readout'), ('mk1.chestplate', 'Lança-chamas no braço esquerdo, pistão no direito', 'Flamethrower on the left arm, piston on the right'), ('mk1.leggings', 'Estrutura de carga hidráulica', 'Hydraulic load frame'), ('mk1.boots', 'Agache e pule para o salto a vapor', 'Crouch and jump for a steam leap'),
        ('mk2.helmet', 'HUD tático, scanner e oxigênio', 'Tactical HUD, scanner and oxygen'), ('mk2.chestplate', 'Canhões iônicos, feixe carregado e asas', 'Ion cannons, charged beam and wings'), ('mk2.leggings', 'Servos de alta velocidade', 'High-speed servos'), ('mk2.boots', 'Propulsores de voo', 'Flight thrusters'),
        ('mk3.helmet', 'Consciência situacional completa', 'Full situational awareness'), ('mk3.chestplate', 'Plasma teleguiado, feixe, seis zangões e escudo', 'Homing plasma, beam, six drones and a shield'), ('mk3.leggings', 'Escamas adaptativas', 'Adaptive scales'), ('mk3.boots', 'Voo de alto desempenho', 'High-performance flight')): t('tooltip.exoarmors.'+k, pt, en)
    t('key.exoarmors.menu', 'Menu de habilidades (segurar)', 'Ability menu (hold)'); t('key.exoarmors.use', 'Usar habilidade selecionada', 'Use selected ability')
    more(); docks(); extra.lang(t); v11.lang(t); b3.lang(t); b4.lang(t); b5.lang(t); b6.lang(t); b7.lang(t); b8.lang(t); b9.lang(t); b10.lang(t); b11.lang(t); b12.lang(t)
    for k, pt, en in (('researched', 'Pesquisa concluída: %s', 'Research complete: %s'), ('dock_linked', 'Doca vinculada a você (%s no total)', 'Dock linked to you (%s total)'), ('calling', 'Armadura a caminho', 'Suit inbound'), ('sending', 'Armadura voltando para a doca', 'Suit returning to dock'),
        ('mining.0', 'Mineração: desligada', 'Mining: off'), ('mining.1', 'Mineração: rápida', 'Mining: fast'), ('mining.2', 'Mineração: área 3x3', 'Mining: 3x3 area'), ('night_vision.on', 'Visão noturna ligada', 'Night vision on'), ('night_vision.off', 'Visão noturna desligada', 'Night vision off'), ('shield.on', 'Escudo ativo', 'Shield up'), ('shield.off', 'Escudo desligado', 'Shield down'),
        ('fail.locked', 'Pesquisa necessária na Bancada Exo', 'Research required at the Exo Bench'), ('fail.materials', 'Faltam materiais', 'Missing materials'), ('fail.parents', 'Pesquise os pré-requisitos primeiro', 'Research the prerequisites first'), ('fail.data', 'Dados insuficientes', 'Not enough data'), ('fail.energy', 'Energia insuficiente', 'Not enough energy'), ('fail.boots', 'Requer as botas do mesmo modelo', 'Requires the matching boots'), ('fail.need_mk3', 'Somente a MK3 tem escudo', 'Only the MK3 has a shield'),
        ('fail.no_dock', 'Nenhuma doca vinculada (agache e clique em uma)', 'No linked dock (sneak-click one)'), ('fail.dimension', 'A doca está fora de alcance', 'The dock is out of reach'), ('fail.dock_empty', 'Não há armadura compatível na doca', 'No callable suit in the dock'), ('fail.dock_full', 'A doca está ocupada', 'The dock is occupied')): t('message.exoarmors.'+k, pt, en)
    for k, pt, en in (('research', 'Pesquisa', 'Research'), ('assembly', 'Montagem', 'Assembly'), ('storage', 'Estoque', 'Storage'), ('data', 'DADOS', 'DATA'), ('energy', 'ENERGIA', 'ENERGY'), *((f'tier.{i}', *n) for i, n in enumerate(b4.DATA)), ('building', 'Montando %s%%', 'Building %s%%'), ('inputs', 'Materiais', 'Materials'), ('output', 'Saída', 'Output'),
        ('research.hint', 'Selecione um projeto. Role para aproximar e arraste para mover. Passe o mouse sobre os dados à esquerda para ver como consegui-los.', 'Pick a project. Scroll to zoom and drag to move. Hover the data on the left to see how to earn it.'),
        ('done', 'Concluída', 'Complete'), *((f'cost.{i}', '%s '+a, '%s '+b) for i, (a, b) in enumerate(b4.DATA)), ('unlock', 'Pesquisar', 'Research'), ('build', 'Montar', 'Build'), ('needs', 'Requer: %s', 'Requires: %s'),
        ('hud', 'Editor do HUD', 'HUD Editor'), ('hud.help', 'Arraste para mover  |  Botão direito liga/desliga  |  Roda muda o tamanho', 'Drag to move  |  Right-click toggles  |  Wheel resizes'), ('reset', 'Restaurar', 'Reset'), ('advanced', 'Avançado...', 'Advanced...'), ('opacity', 'Opacidade: %s%%', 'Opacity: %s%%'), ('color', 'Cor do HUD', 'HUD color'), ('color.suit', 'Cor: armadura', 'Color: suit')): t('screen.exoarmors.'+k, pt, en)
    for k, pt, en in (('status', 'Status', 'Status'), ('compass', 'Bússola', 'Compass'), ('target', 'Scanner', 'Scanner'), ('flight', 'Voo', 'Flight'), ('abilities', 'Habilidades', 'Abilities'), ('alerts', 'Alertas', 'Alerts'), ('nominal', 'Sistemas normais', 'Systems nominal'), ('shield_on', 'Escudo ativo', 'Shield up'), ('mine_on', 'Mineração rápida', 'Fast mining'), ('mine_area', 'Mineração 3x3', '3x3 mining'), ('armor', 'Armadura %s', 'Armor %s'), ('slots', 'Itens: %s/%s espaços', 'Items: %s/%s slots'), ('altitude', 'ALT %s', 'ALT %s'), ('ground', 'SOLO %s m', 'GND %s m'), ('boosting', 'IMPULSO', 'BOOST'), ('hovering', 'PAIRANDO', 'HOVER'),
        ('alert.sample', 'ALERTA', 'ALERT'), ('alert.empty', 'SEM ENERGIA', 'NO POWER'), ('alert.low', 'ENERGIA BAIXA', 'LOW POWER'), ('alert.health', 'SINAIS VITAIS CRÍTICOS', 'VITALS CRITICAL'), ('alert.creeper', 'EXPLOSÃO IMINENTE', 'EXPLOSION IMMINENT'), ('boot.servo', 'Servos', 'Servos'), ('boot.power', 'Energia', 'Power'), ('boot.optics', 'Óptica', 'Optics')): t('hud.exoarmors.'+k, pt, en)
    for k, pt, dp, en, de in (
        ('foundations', 'Fundamentos', 'Placas, servos, circuitos e núcleos de pressão.', 'Foundations', 'Plates, servos, circuits and pressure cores.'), ('mk1_frame', 'MK1 Ferrolho', 'Um escafandro de sucata movido a vapor. Pesado, barulhento e quase indestrutível.', 'MK1 Deadbolt', 'A steam-driven diving suit made of scrap. Heavy, loud and nearly indestructible.'),
        ('mk1_piston', 'Martelo-pistão', 'Libera a mineração rápida com as mãos.', 'Piston Hammer', 'Unlocks fast bare-handed mining.'), ('mk1_overpressure', 'Sobrepressão', 'O lança-chamas ganha pressão: mais dano, e fogo em alvos e blocos.', 'Overpressure', 'The flamethrower gains pressure: more damage, and fire on targets and blocks.'),
        ('ion_theory', 'Teoria Iônica', 'Cerâmica, células iônicas, propulsores e o Gerador MK2.', 'Ion Theory', 'Ceramics, ion cells, thrusters and the MK2 Generator.'), ('mk2_frame', 'MK2 Ranger', 'Traje de piloto com voo, canhões iônicos e HUD tático.', 'MK2 Ranger', 'A pilot suit with flight, ion cannons and a tactical HUD.'),
        ('mk2_afterburner', 'Pós-combustor', 'Corra enquanto voa para entrar em impulso.', 'Afterburner', 'Sprint while flying to boost.'), ('mk2_optics', 'Óptica de Varredura', 'Libera a visão noturna e o scanner: vida, energia, itens e fluidos do que você olha.', 'Scanning Optics', 'Unlocks night vision and the scanner: health, energy, items and fluids of what you look at.'), ('mk2_excavation', 'Escavação', 'Libera a mineração em área 3x3.', 'Excavation', 'Unlocks 3x3 area mining.'),
        ('swarm_theory', 'Teoria de Enxame', 'Hexaliga, nanoenlaces, núcleos de enxame e o Gerador MK3.', 'Swarm Theory', 'Hexalloy, nano links, swarm cores and the MK3 Generator.'), ('mk3_frame', 'MK3 Enxame', 'Cada placa é autônoma. Plasma teleguiado e voo de alto desempenho.', 'MK3 Swarm', 'Every plate is autonomous. Homing plasma and high-performance flight.'),
        ('mk3_recall', 'Chamada', 'As peças saem da doca e voam até você, de qualquer lugar.', 'Recall', 'The pieces leave the dock and fly to you, from anywhere.'), ('mk3_drones', 'Zangões', 'Lança seis zangões que caçam ameaças.', 'Drones', 'Launches six drones that hunt threats.'), ('mk3_shield', 'Escudo de Fase', 'Converte energia em bloqueio total de dano.', 'Phase Shield', 'Turns energy into full damage blocking.')):
        t('research.exoarmors.'+k, pt, en); t(f'research.exoarmors.{k}.desc', dp, de)
    names = dict(capacity='Capacidade por peça (FE)', chargeRate='Recarga (FE/t)', primaryDamage='Dano primário', primaryCost='Custo primário (FE)', primaryCooldown='Recarga primária (ticks)', secondaryDamage='Dano especial', secondaryCost='Custo especial (FE)', secondaryCooldown='Recarga especial (ticks)', damageReduction='Redução de dano', energyPerDamage='FE por dano', mineSpeed='Velocidade de mineração', mineTier='Nível de mineração', moveSpeed='Velocidade no chão', flightSpeed='Velocidade de voo', callable='Pode ser chamada',
        abilities='Habilidades', research='Pesquisa', machines='Máquinas', hud='HUD', visual='Visual', hoverCost='Custo pairando', boostCost='Custo em impulso', nightVisionCost='Custo da visão noturna', mineCost='Custo por bloco', shieldCost='Custo do escudo', steamJumpCost='Custo do salto a vapor', steamJumpLift='Altura do salto a vapor', steamJumpThrust='Alcance do salto a vapor', areaMining='Mineração em área', crossDimensionCall='Chamada entre dimensões', scanRange='Alcance do scanner', requireResearch='Exigir pesquisa', dataMultiplier='Multiplicador de dados', dataPerKill='Dados por abate', dataPerScan='Dados por escaneamento', flightSecondsPerData='Segundos de voo por dado', blocksPerData='Blocos por dado', benchCapacity='Capacidade da bancada', benchUsesNeighbors='Bancada usa vizinhos', dockCapacity='Capacidade da doca', dockRate='Recarga da doca', generatorRate='Produção do gerador',
        enabled='HUD ligado', scale='Escala', opacity='Opacidade', useSuitColor='Usar cor da armadura', color='Cor (hex)', textShadow='Sombra no texto', brackets='Marcar ameaças', maxBrackets='Máximo de marcadores', threatRange='Alcance de ameaças', bootAnimation='Animação de início', clock='Relógio', layout='Posições dos módulos', flightFov='Campo de visão no voo', firstPersonGauntlet='Manopla em primeira pessoa', mk1='MK1 Ferrolho', mk2='MK2 Ranger', mk3='MK3 Enxame')
    import re
    for k, pt in names.items():
        en = {'mk1': 'MK1 Deadbolt', 'mk2': 'MK2 Ranger', 'mk3': 'MK3 Swarm', 'hud': 'HUD'}.get(k) or re.sub(r'(?<=[a-z])(?=[A-Z])', ' ', k).capitalize()
        t('exoarmors.configuration.'+k, pt, en)
    t('exoarmors.configuration.title', 'Configuração do ExoArmors', 'ExoArmors Configuration')
    for i, c2 in enumerate(('pt_br', 'en_us')): w(A/f'lang/{c2}.json', {k: v[i] for k, v in L.items()})
    import idiomas; others, miss = idiomas.build({k: v[1] for k, v in L.items()})
    for c2, d in others.items(): w(A/f'lang/{c2}.json', d)
    if miss: print(len(miss), 'textos sem traducao:', miss[:5])

def more():
    def many(prefix, rows): [t(prefix+k, pt, en) for k, pt, en in rows]
    many('ability.exoarmors.', (('primary.mk1', 'Lança-chamas', 'Flamethrower'), ('primary.mk1.info', 'Segure para manter as chamas', 'Hold to keep the flames going'), ('primary.mk2', 'Pulso iônico', 'Ion Pulse'), ('primary.mk2.info', 'Segure para disparar sem parar', 'Hold for rapid fire'), ('primary.mk3', 'Plasma teleguiado', 'Homing Plasma'), ('primary.mk3.info', 'Segure; os disparos curvam até o alvo', 'Hold; shots curve to the target'),
        ('secondary.mk1', 'Golpe de pistão', 'Piston Slam'), ('secondary.mk1.info', 'Onda de choque à sua frente', 'Shockwave in front of you'), ('secondary.mk2', 'Feixe carregado', 'Charged Beam'), ('secondary.mk2.info', 'Segure 2 s e solte: atravessa blocos', 'Hold 2 s and release: tears through blocks'), ('secondary.mk3', 'Zangões', 'Drones'), ('secondary.mk3.info', 'Caçam ameaças, ou o alvo que você clicar', 'Hunt threats, or the target you click'),
        ('flight', 'Voo', 'Flight'), ('flight.info', 'Também liga com pulo duplo; corra para impulso', 'Double jump also works; sprint to boost'), ('mining', 'Mineração', 'Mining'), ('mining.info', 'Alterna: rápida, 3x3, desligada', 'Cycles: fast, 3x3, off'), ('night_vision', 'Visão noturna', 'Night Vision'), ('night_vision.info', 'Liga e desliga', 'Toggle'), ('shield', 'Escudo de Fase', 'Phase Shield'), ('shield.info', 'Bloqueia todo dano enquanto houver energia', 'Blocks all damage while energy lasts'), ('call', 'Chamar armadura', 'Call Suit'), ('call.info', 'Chama da doca ou manda de volta', 'Calls from a dock or sends it back'), ('hud.info', 'Mover, colorir e redimensionar', 'Move, recolor and resize')))
    many('screen.exoarmors.', (('radial', 'Escolha uma habilidade', 'Pick an ability'), ('wheel', 'Escolha uma armadura', 'Pick a suit'), ('wheel.info', '%s%% de carga  |  %s/4 peças  |  %s', '%s%% charge  |  %s/4 pieces  |  %s'), ('paint', 'Pintura', 'Paint'), ('paint.0', 'Cor 1', 'Color 1'), ('paint.1', 'Cor 2', 'Color 2'), ('paint.2', 'Luzes', 'Lights'), ('paint.apply', 'Pintar', 'Paint'), ('paint.info', 'Pinta o que está com você e em docas a até 8 blocos.', 'Paints what you carry and docks within 8 blocks.'),
        ('help', 'Obter dados', 'Get data'), *((f'tier.long.{i}', *n) for i, n in enumerate(b4.DATA)), ('tip.0', 'Ganhe jogando SEM armadura exo:', 'Earned while NOT wearing an exo suit:'), ('tip.1', 'Ganhe jogando COM a %s vestida:', 'Earned while wearing the %s:'),
        ('help.title.0', 'Mecatrônica: para chegar à MK1', 'Mechatronics: gets you to the MK1'), ('help.desc.0', 'Você ganha jogando normalmente, sem peitoral exo:', 'Earned by just playing, without an exo chestplate:'), ('help.title.1', 'Dados das armaduras: para a próxima MK', 'Suit data: gets you to the next MK'), ('help.desc.1', 'A MK1 gera Armaduras Motorizadas; a MK2, Automação; a MK3, Inteligência Artificial. Vista e use:', 'The MK1 earns Power Armors, the MK2 Automation, the MK3 Artificial Intelligence. Wear it and use it:'),
        ('source.kill', '+%s  ao derrotar uma criatura', '+%s  per creature defeated'), ('source.boss', '+%s  se ela tiver 100 de vida ou mais', '+%s  if it has 100 health or more'), ('source.ore', '+%s  ao quebrar um minério', '+%s  per ore broken'), ('source.craft', '+%s  ao fabricar um item pela 1ª vez', '+%s  the first time you craft an item'), ('source.mine', '+%s  a cada %s blocos minerados', '+%s  every %s blocks mined'), ('source.flight', '+%s  a cada %s segundos de voo', '+%s  every %s seconds of flight'), ('source.scan', '+%s  ao escanear algo novo (mods: o dobro)', '+%s  per new scan (modded: double)')))
    many('data.exoarmors.', (('kill', 'Combate', 'Combat'), ('ore', 'Minério', 'Ore'), ('craft', 'Fabricação inédita', 'New craft'), ('mine', 'Mineração', 'Mining'), ('flight', 'Voo', 'Flight'), ('scan', 'Escaneamento', 'Scan')))
    many('hud.exoarmors.', (('use', 'usar', 'use'), ('menu', 'menu', 'menu'), ('release', 'SOLTE', 'RELEASE')))
    many('message.exoarmors.', (('dock_unlinked', 'Doca desvinculada (restam %s)', 'Dock unlinked (%s left)'), ('painted', 'Pintura aplicada em %s peças', 'Painted %s pieces'), ('fail.dock_limit', 'Limite de docas vinculadas atingido (%s)', 'Linked dock limit reached (%s)'), ('fail.space', 'A doca precisa de uma área livre de 3x3', 'The dock needs a clear 3x3 area'), ('fail.stand', 'Suba na plataforma para vestir ou retirar', 'Stand on the platform to suit up or down'), ('fail.dock_only', 'A MK2 só pode ser vestida na Doca MK2', 'The MK2 can only be equipped at the MK2 Dock'), ('fail.optics', 'Requer o capacete MK2 ou MK3', 'Requires an MK2 or MK3 helmet'), ('fail.paint', 'Nenhuma peça desse modelo por perto', 'No pieces of that model nearby')))
    t('tooltip.exoarmors.dock_only', 'Só pode ser vestida na doca', 'Can only be equipped at the dock'); t('block.exoarmors.suit_dock_part', 'Doca MK2', 'MK2 Dock')
    many('subtitles.exoarmors.', (('laser_ion', 'Pulso iônico', 'Ion pulse'), ('laser_plasma', 'Disparo de plasma', 'Plasma shot'), ('beam_charge', 'Feixe carregando', 'Beam charging'), ('beam_ready', 'Feixe pronto', 'Beam ready'), ('beam_fire', 'Feixe disparado', 'Beam fired'), ('shield_up', 'Escudo sobe', 'Shield rises'), ('shield_down', 'Escudo cai', 'Shield drops'), ('shield_hit', 'Escudo absorve', 'Shield absorbs'), ('lock', 'Peça encaixa', 'Plate locks'), ('servo', 'Braço se move', 'Arm moves'), ('hatch', 'Alçapão', 'Hatch')))
    many('exoarmors.configuration.', (('beamChargeTicks', 'Tempo de carga do feixe (ticks)', 'Beam charge time (ticks)'), ('beamDamage', 'Dano do feixe', 'Beam damage'), ('beamRange', 'Alcance do feixe', 'Beam range'), ('beamBreaksBlocks', 'Feixe quebra blocos', 'Beam breaks blocks'), ('beamRadius', 'Raio do feixe', 'Beam radius'), ('beamMaxBlocks', 'Máximo de blocos por feixe', 'Max blocks per beam'), ('beamMaxHardness', 'Dureza máxima do feixe', 'Beam max hardness'), ('mk2DockOnly', 'MK2 só pela doca', 'MK2 dock only'), ('maxLinkedDocks', 'Docas por jogador', 'Docks per player'), ('dataPopups', 'Avisos de dados', 'Data popups'), ('dockCamera', 'Câmera da doca', 'Dock camera'), ('cameraShake', 'Tremor de câmera', 'Camera shake'), ('dataPerOre', 'Dados por minério', 'Data per ore'), ('dataPerNewCraft', 'Dados por criação inédita', 'Data per new craft')))

def docks():
    def many(prefix, rows): [t(prefix+k, pt, en) for k, pt, en in rows]
    many('item.exoarmors.', (('dock_kit', 'Kit de Conversão MK2', 'MK2 Conversion Kit'), ('dock_bay', 'Módulo de Vagas', 'Bay Module'), ('net_coupler', 'Acoplador de Rede', 'Network Coupler')))
    many('tooltip.exoarmors.', (('dock_kit', 'Use em uma Doca MK1 com espaço livre de 3x3', 'Use on an MK1 Dock with a clear 3x3 area'), ('dock_bay', 'Use em uma Doca MK2 ou MK3: +2 vagas (até 10)', 'Use on an MK2 or MK3 Dock: +2 bays (up to 10)'), ('coupler.0', 'Use em um cabo do AE2 ou Refined Storage.', 'Use on an AE2 or Refined Storage cable.'), ('coupler.1', 'Um junto à bancada e outro junto à doca, na mesma rede.', 'One next to the bench, one next to the dock, same network.'), ('punch', '+%s de dano no soco', '+%s punch damage'),
        ('exo_bench', 'Abastece docas encostadas ou ligadas por cabo', 'Powers docks touching it or linked by cable'), ('exo_cable', 'Liga a bancada às docas e abastece as máquinas encostadas', 'Links the bench to docks and powers machines it touches')))
    many('message.exoarmors.', (('coupler.on', 'Acoplador instalado neste cabo', 'Coupler installed on this cable'), ('coupler.off', 'Acoplador removido', 'Coupler removed'), ('bays', 'Doca ampliada: %s vagas', 'Dock expanded: %s bays'), ('step_on', 'Suba na plataforma para começar', 'Step on the platform to begin'),
        ('fail.bays', 'A doca já tem 10 vagas', 'The dock already has 10 bays'), ('fail.busy', 'A doca está ocupada', 'The dock is busy'), ('fail.dock_energy', 'Doca sem energia', 'The dock has no power'), ('fail.dock_offline', 'Doca sem energia: encoste na bancada ou ligue com Cabo Exo', 'No power: place it next to the bench or link it with Exo Cable'),
        ('fail.bay_empty', 'A vaga selecionada está vazia', 'The selected bay is empty'), ('fail.step_off', 'Saia de cima do elevador', 'Step off the elevator'), ('fail.crate_up', 'Recolha o baú primeiro', 'Lower the crate first'), ('fail.paint_mk1', 'A MK1 não aceita pintura', 'The MK1 cannot be painted'), ('fail.deposit', 'Nenhuma peça para guardar, ou estoque cheio', 'Nothing to store, or storage is full'),
        ('fail.rack_space', 'A Doca MK1 precisa de 3 blocos de altura', 'The MK1 Dock needs 3 blocks of height'), ('fail.rack_mk1', 'Esta doca só serve para a MK1', 'This dock only fits the MK1'), ('fail.rack_empty', 'Pendure a MK1 clicando com as peças na mão', 'Hang the MK1 by clicking with its pieces'), ('fail.need_ion', 'Pesquise Teoria Iônica primeiro', 'Research Ion Theory first')))
    many('screen.exoarmors.', (('crate', 'Armadura empacotada', 'Packed suit'), ('dock.locked', 'Vaga bloqueada: use um Módulo de Vagas na doca', 'Locked bay: use a Bay Module on the dock'), ('dock.bay', 'Vaga %s: %s%% de carga', 'Bay %s: %s%% charge'), ('dock.free', 'Vazia', 'Empty'), ('dock.link.on', 'Ligada à bancada', 'Linked to the bench'), ('dock.link.off', 'Sem ligação com a bancada', 'Not linked to a bench'), ('dock.link.tip', 'Encoste na bancada, use Cabo Exo ou acopladores no AE2/Refined', 'Touch the bench, use Exo Cable, or couplers on AE2/Refined'),
        ('dock.wear', 'Vestir', 'Suit up'), ('dock.undress', 'Guardar armadura vestida', 'Store worn suit'), ('dock.pack', 'Trazer empacotada', 'Bring packed'), ('dock.unpack', 'Recolher baú', 'Lower crate'), ('dock.deposit', 'Guardar peças do inventário', 'Store from inventory'), ('dock.display', 'Modo exibição', 'Display mode'), ('dock.call', 'Vinculada à chamada', 'Linked for recall'),
        ('dock.hint.busy', 'Em operação...', 'Working...'), ('dock.hint.crate', 'O baú está erguido. Clique nele para pegar as peças.', 'The crate is up. Click it to take the pieces.'), ('dock.hint.energy', 'Energia insuficiente para operar.', 'Not enough power to operate.'), ('dock.hint.ready', 'A vaga selecionada é a que será vestida, empacotada ou pintada.', 'The selected bay is the one worn, packed or painted.'), ('dock.hint.empty', 'Vaga vazia. Clique na doca com uma peça ou use o botão acima.', 'Empty bay. Click the dock with a piece or use the button above.'),
        ('paint.none', 'Selecione uma vaga com uma armadura que aceite pintura.', 'Select a bay holding a paintable suit.'), ('paint.energy', 'Energia insuficiente para pintar.', 'Not enough power to paint.')))
    t('screen.exoarmors.paint.info', 'Os braços pintam a armadura da vaga selecionada.', 'The arms paint the suit in the selected bay.'); t('key.exoarmors.call', 'Chamar / devolver armadura', 'Call / return suit'); t('hud.exoarmors.return', 'devolver', 'send back')
    many('rack.exoarmors.', (('off', 'SEM ENERGIA', 'NO POWER'), ('busy', 'AGUARDE', 'STAND BY'), ('empty', 'VAZIO', 'EMPTY'), ('energy', 'Carga', 'Charge'), ('integrity', 'Casco', 'Hull'), ('pieces', 'Peças', 'Pieces'), ('link', 'Bancada', 'Bench')))
    many('exoarmors.configuration.', (('punchDamage', 'Dano extra do soco', 'Bonus punch damage'), ('punchWithItem', 'Bônus com item na mão', 'Bonus with held item'), ('dockUseCost', 'Energia por uso da doca', 'Energy per dock use'), ('linkRate', 'FE/t da bancada para docas', 'Bench to dock FE/t'), ('benchReserve', 'Reserva da bancada', 'Bench reserve'), ('rackCapacity', 'Energia da Doca MK1', 'MK1 Dock energy'), ('rackRate', 'Recarga da Doca MK1', 'MK1 Dock charge rate'), ('rackUseCost', 'Energia por uso da Doca MK1', 'Energy per MK1 Dock use')))

def main():
    for n, f in PARTS.items(): item(n, f)
    for n, f in TEX.items(): tex(n, f, 64 if n == 'desk' else 32)
    im, d = canvas(204); im = im.crop((0, 0, 204, 12)); d = ImageDraw.Draw(im); W = (255, 255, 255, 255)
    def at(i, pts, kind='line'): getattr(d, kind)([(x+i*12, y) for x, y in pts], fill=W)
    at(0, [(1, 6), (7, 6)]); at(0, [(7, 3), (10, 6), (7, 9)]); at(0, [(1, 4), (4, 4)]); at(0, [(1, 8), (4, 8)])          # disparo
    [at(1, p) for p in ([(6, 1), (6, 4)], [(6, 8), (6, 11)], [(1, 6), (4, 6)], [(8, 6), (11, 6)], [(3, 3), (4, 4)], [(9, 3), (8, 4)], [(3, 9), (4, 8)], [(9, 9), (8, 8)])]  # especial
    at(2, [(6, 1), (6, 8)]); at(2, [(3, 4), (6, 1), (9, 4)]); at(2, [(4, 10), (8, 10)])                                   # voo
    at(3, [(2, 10), (8, 4)]); at(3, [(4, 2), (8, 3), (9, 7)]); at(3, [(3, 10), (8, 5)])                                   # mineracao
    at(4, [(1, 6), (4, 3), (8, 3), (11, 6), (8, 9), (4, 9), (1, 6)]); at(4, [(5, 5), (7, 5), (7, 7), (5, 7)], 'polygon') # visao
    at(5, [(2, 2), (6, 1), (10, 2), (10, 6), (6, 11), (2, 6), (2, 2)])                                                    # escudo
    at(6, [(6, 1), (6, 6)]); at(6, [(4, 4), (6, 6), (8, 4)]); at(6, [(2, 8), (2, 10), (10, 10), (10, 8)])                 # chamada
    at(7, [(1, 2), (11, 2), (11, 9), (1, 9), (1, 2)]); at(7, [(3, 4), (6, 4)]); at(7, [(3, 6), (8, 6)])                    # hud
    at(8, [(1, 5), (6, 5)]); at(8, [(1, 6), (11, 6)]); at(8, [(1, 7), (6, 7)]); at(8, [(6, 2), (9, 6), (6, 10)]); at(8, [(2, 2), (3, 3)]); at(8, [(2, 10), (3, 9)])             # feixe da MK3
    at(9, [(6, 1), (6, 7)]); at(9, [(2, 3), (4, 1), (8, 1), (10, 3)]); at(9, [(4, 7), (8, 7), (8, 10), (4, 10), (4, 7)])                                     # ferramentas nano
    at(10, [(3, 10), (3, 5), (5, 2), (7, 2), (9, 5), (9, 10)]); [at(10, [(x, y), (x+1, y)]) for x, y in ((1, 4), (10, 4), (1, 7), (10, 7), (5, 5), (5, 8))]       # camuflagem
    at(11, [(6, 1), (10, 5), (6, 10), (2, 5), (6, 1)]); at(11, [(6, 4), (6, 7)]); at(11, [(1, 1), (2, 2)]); at(11, [(10, 1), (9, 2)]); at(11, [(1, 9), (2, 8)]); at(11, [(10, 9), (9, 8)]) # salto
    d.arc((145, 2, 154, 16), 180, 360, fill=W); at(12, [(0, 10), (11, 10)]); at(12, [(6, 5), (6, 8)]); at(12, [(4, 8), (8, 8)])                               # cupula
    d.ellipse((158, 2, 166, 10), outline=W); at(13, [(6, 5), (6, 7)]); at(13, [(5, 6), (7, 6)]); at(13, [(6, 0), (6, 1)]); at(13, [(6, 11), (6, 11)]); at(13, [(0, 6), (1, 6)]); at(13, [(11, 6), (11, 6)]) # reator
    d.arc((173, 1, 177, 5), 180, 360, fill=W); at(14, [(5, 3), (5, 7)]); at(14, [(9, 3), (9, 7)]); d.ellipse((172, 6, 178, 11), outline=W); at(14, [(7, 4), (7, 9)]); at(14, [(1, 3), (2, 3)]); at(14, [(1, 6), (2, 6)]) # visao termica: termometro
    at(15, [(7, 0), (4, 5), (7, 5), (5, 10)]); at(15, [(1, 2), (0, 5), (1, 8)]); at(15, [(10, 2), (11, 5), (10, 8)]) # carregador sem fio
    at(16, [(1, 2), (10, 2), (10, 9), (1, 9), (1, 2)]); at(16, [(3, 4), (4, 4)]); at(16, [(7, 4), (8, 4)]); at(16, [(3, 7), (8, 7)]) # atalhos: tecla
    (A/'textures/gui').mkdir(parents=True, exist_ok=True); im.save(A/'textures/gui/icons.png')
    for m in ('mk1', 'mk2', 'mk3', 'mk4'):
        for p in ('helmet', 'chestplate', 'leggings', 'boots'): w(A/f'models/item/{m}_{p}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{X}item/{m}_{p}'}})
    for n in PARTS: w(A/f'models/item/{n}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': X+'item/'+n}})
    for n in ('suit_dock', 'suit_dock_part', 'suit_rack', 'nano_dock', 'nano_dock_part'): w(A/f'models/block/{n}.json', {'textures': {'particle': X+'block/metal_dark'}}); w(A/f'blockstates/{n}.json', {'variants': {'': {'model': X+'block/'+n}}})
    for n, m in MODELS.items(): coplanar(n, BENCH if n.startswith('exo_bench') else m['elements'])
    for n, m in MODELS.items(): w(A/f'models/block/{n}.json', {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', **m, **DISP})
    rot = dict(north=0, east=90, south=180, west=270)
    for n in ('exo_bench', 'suit_dock', 'suit_rack', 'steam_generator', 'nano_dock'):
        if n != 'steam_generator': w(A/f'models/item/{n}.json', {'parent': X+'block/'+n} if n not in ('suit_dock', 'suit_rack', 'nano_dock') else {'parent': 'minecraft:item/generated', 'textures': {'layer0': X+'item/'+n}})
        v = {}
        if n == 'exo_bench': # no inventario aparece inteira
            v = {f'facing={f},side={str(q).lower()}': {'model': X+'block/exo_bench'+('_side' if q else ''), 'y': y} for f, y in rot.items() for q in (False, True)}
            D2 = {k: {**o, 'scale': [round(c*.62, 3) for c in o['scale']]} for k, o in DISP['display'].items()}; D2['gui']['translation'] = [0, -2, 0]; w(A/'models/item/exo_bench.json', {'parent': 'minecraft:block/block', 'textures': BT, 'elements': [{**{k: v for k, v in e.items() if k != 'sheet'}, 'from': [e['from'][0]+8, *e['from'][1:]], 'to': [e['to'][0]+8, *e['to'][1:]]} for e in BENCH], 'display': D2})
        for f, y in rot.items() if n != 'exo_bench' else ():
            for lit in (('', 'false'), ('_on', 'true')) if n == 'steam_generator' else (('', None),): v[f'facing={f}'+(f',lit={lit[1]}' if lit[1] else '')] = {'model': X+'block/'+n+lit[0], 'y': y}
        if n not in ('suit_dock', 'suit_rack', 'nano_dock'): w(A/f'blockstates/{n}.json', {'variants': v})
        w(D/f'exoarmors/loot_table/blocks/{n}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': X+n}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]+([{'condition': 'minecraft:block_state_property', 'block': X+n, 'properties': {'part': '0'}}] if n == 'suit_rack' else [{'condition': 'minecraft:block_state_property', 'block': X+n, 'properties': {'side': 'false'}}] if n == 'exo_bench' else [])}]})
    cable()
    w(D/'minecraft/tags/block/mineable/pickaxe.json', {'values': [X+n for n in ('exo_bench', 'suit_dock', 'suit_dock_part', 'suit_rack', 'exo_cable', 'steam_generator', 'nano_dock', 'nano_dock_part')]})
    slots = dict(helmet='head_armor', chestplate='chest_armor', leggings='leg_armor', boots='foot_armor')
    for p, tg in slots.items(): w(D/f'minecraft/tags/item/{tg}.json', {'values': [f'{X}{m}_{p}' for m in ('mk1', 'mk2', 'mk3', 'mk4')]})
    w(D/'c/tags/item/plates.json', {'values': [X+'reinforced_plate']})
    for k, (icon, x, y, par, cost, items, fe, feats) in RESEARCH.items():
        w(D/f'exoarmors/exoarmors/research/{k}.json', dict(icon=icon if ':' in icon else X+icon, x=x, y=y, parents=[X+p for p in par], cost=cost, items=[ing(*i) for i in items], energy=fe, features=feats))
    recipes(); extra.conditions(globals()); lang(); extra.advancements(globals()); extra.scenes(A); v11.files(globals()); b3.files(globals()); b5.files(globals()); b6.files(globals()); b7.files(globals()); b8.files(globals()); b9.files(globals()); b10.files(globals()); b11.files(globals())
    prev = Image.new('RGBA', ((len(PARTS)+12)*70, 90), (92, 104, 118, 255)); i = 0
    for n in list(PARTS)+[f'{m}_{p}' for m in ('mk1', 'mk2', 'mk3') for p in slots]: prev.alpha_composite(Image.open(A/f'textures/item/{n}.png').convert('RGBA').resize((64, 64), 0), (i*70+3, 13)); i += 1
    prev.convert('RGB').save(Path(sys.argv[1])/'icons.png'); print('ok', len(L), 'textos,', len(ASM), 'montagens,', len(RESEARCH), 'pesquisas')
import extra, v11, b3, b4, b5, b6, b7, b8, b9, b10, b11, b12; v11.load(globals()); b3.load(globals()); b4.load(globals()); b5.load(globals()); b6.load(globals()); b7.load(globals()); b9.load(globals()); b10.load(globals()); b11.load(globals()); b12.load(globals()); extra.check(R.parent/'java/dev/exoarmors'); extra.load(globals()); b8.load(globals())
main()
