"""Desenhos da tela da Bancada Exo: planta de cada armadura (contornos do proprio modelo) e um desenho por pesquisa. Branco sobre transparente; a cor vem do jogo."""
import json, math, sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw
import suits, nano
W, H, T = 128, 192, 48 # celula das armaduras e das pesquisas
NODES = 'foundations mk1_frame mk1_piston mk1_overpressure ion_theory mk2_frame mk2_afterburner mk2_optics mk2_excavation swarm_theory mk3_frame mk3_recall mk3_drones mk3_shield module_field module_tactical module_sealed ai_theory nano_theory mk4_frame mk4_fission mk4_fusion mk4_shift mk4_king mk4_godus mk25_frame mk15_frame mk26_frame mk36_frame'.split()

def plan(m, pose):
    k = 5.4; im = np.asarray(m.render(420, 0, 0, pose=pose, zoom=k*2, center=np.array([0, 8, 0]))).astype(float)
    a = im[..., 3] > 0; g = im[..., :3].mean(-1)
    d = np.zeros(a.shape)
    for ax in (0, 1):
        d = np.maximum(d, np.abs(np.roll(g, 1, ax)-g)*(a & np.roll(a, 1, ax))); edge = a ^ np.roll(a, 1, ax); d[edge] = 400
    line = np.clip((d-16)/60, 0, 1); al = np.where(a, 26, 0)+line*229
    q = Image.fromarray(np.clip(al, 0, 255).astype(np.uint8)).resize((210, 210), Image.LANCZOS)
    return q.crop((41, 9, 169, 201))
def tech(n):
    s = 4; im = Image.new('L', (T*s, T*s)); d = ImageDraw.Draw(im); w = 2*s
    P = lambda *p: [(x*s, y*s) for x, y in p]
    def L(*p, c=255): d.line(P(*p), fill=c, width=w, joint='curve')
    def O(x0, y0, x1, y1, c=255, f=None): d.ellipse([v*s for v in (x0, y0, x1, y1)], outline=c, width=w, fill=f)
    def R(x0, y0, x1, y1, c=255, f=None): d.rectangle([v*s for v in (x0, y0, x1, y1)], outline=c, width=w, fill=f)
    def A(x0, y0, x1, y1, a, b, c=255): d.arc([v*s for v in (x0, y0, x1, y1)], a, b, fill=c, width=w)
    hexa = lambda cx, cy, r: [(cx+r*math.sin(i*math.pi/3), cy-r*math.cos(i*math.pi/3)) for i in range(7)]
    G = 120
    if n == 'foundations': # engrenagem
        pts = [(24+(19 if i % 4 < 2 else 14)*math.cos(i*math.pi/16+.1), 24+(19 if i % 4 < 2 else 14)*math.sin(i*math.pi/16+.1)) for i in range(33)]; L(*pts); O(17, 17, 31, 31); L((24, 6), (24, 42), c=G); L((6, 24), (42, 24), c=G)
    elif n == 'mk1_frame': R(11, 9, 37, 38); L((8, 38), (40, 38)); R(15, 15, 33, 25); [L((x, 15), (x, 25)) for x in (20, 24, 28)]; [O(x-1.5, 30, x+1.5, 33) for x in (16, 24, 32)]; L((20, 9), (20, 5), (28, 5), (28, 9))
    elif n == 'mk1_piston': R(5, 15, 24, 33); [L((x, 15), (x, 33), c=G) for x in (11, 17)]; L((24, 21), (34, 21)); L((24, 27), (34, 27)); R(34, 12, 40, 36); [L((43, y), (47, y)) for y in (16, 24, 32)]
    elif n == 'mk1_overpressure': O(8, 12, 36, 40); L((22, 26), (31, 17)); A(12, 16, 32, 36, 150, 390, c=G); L((22, 12), (22, 6), (38, 6)); [A(36, y, 46, y+6, 180, 360) for y in (2, 9)]
    elif n == 'ion_theory': [d.line([((24+20*math.cos(t)*math.cos(r)-7*math.sin(t)*math.sin(r))*s, (24+20*math.cos(t)*math.sin(r)+7*math.sin(t)*math.cos(r))*s) for t in [i*math.pi/24 for i in range(49)]], fill=255, width=w) for r in (0, math.pi/3, 2*math.pi/3)]; O(20, 20, 28, 28, f=255)
    elif n == 'mk2_frame': L((14, 38), (10, 26), (12, 12), (20, 6), (28, 6), (36, 12), (38, 26), (34, 38), (14, 38)); d.polygon(P((12, 18), (36, 18), (33, 27), (15, 27)), outline=255, fill=90); L((20, 32), (28, 32)); L((24, 6), (24, 14), c=G)
    elif n == 'mk2_afterburner': L((16, 6), (32, 6), (36, 24), (12, 24), (16, 6)); L((14, 15), (34, 15), c=G); L((14, 24), (24, 44), (34, 24)); L((19, 24), (24, 35), (29, 24), c=G)
    elif n == 'mk2_optics': L(*[(4+i*2, 24-13*math.sin(i*math.pi/20)) for i in range(21)]); L(*[(4+i*2, 24+13*math.sin(i*math.pi/20)) for i in range(21)]); O(16, 16, 32, 32); O(21, 21, 27, 27, f=255)
    elif n == 'mk2_excavation': [R(7+i*12, 7+j*12, 16+i*12, 16+j*12, c=255 if (i, j) != (1, 1) else 120, f=70 if (i, j) == (1, 1) else None) for i in range(3) for j in range(3)]
    elif n == 'swarm_theory': [L(*hexa(x, y, 8.5)) for x, y in ((24, 24), (24, 8.5), (24, 39.5), (10.5, 16.2), (37.5, 16.2), (10.5, 31.8), (37.5, 31.8))]
    elif n == 'mk3_frame': L((24, 5), (37, 12), (38, 28), (29, 41), (19, 41), (10, 28), (11, 12), (24, 5)); L((13, 22), (21, 26)); L((35, 22), (27, 26)); L((24, 5), (24, 18), c=G); L((18, 33), (30, 33), c=G)
    elif n == 'mk3_recall': O(20, 19, 28, 27, f=255); [(L((24+20*math.cos(a), 24+20*math.sin(a)), (24+9*math.cos(a), 24+9*math.sin(a))), L((24+13*math.cos(a+.3), 24+13*math.sin(a+.3)), (24+9*math.cos(a), 24+9*math.sin(a)), (24+13*math.cos(a-.3), 24+13*math.sin(a-.3)))) for a in [i*math.pi/3+.52 for i in range(6)]]
    elif n == 'mk3_drones': [(L(*hexa(24+15*math.cos(a), 24+15*math.sin(a), 5)),) for a in [i*math.pi/3 for i in range(6)]]; O(9, 9, 39, 39, c=G); O(21, 21, 27, 27, f=255)
    elif n == 'mk3_shield': L((24, 4), (40, 10), (39, 26), (24, 44), (9, 26), (8, 10), (24, 4)); L((24, 11), (33, 15), (32, 25), (24, 35), (16, 25), (15, 15), (24, 11), c=G)
    elif n == 'ai_theory': R(11, 11, 37, 37); R(18, 18, 30, 30, f=90); [(L((x, 11), (x, 5)), L((x, 37), (x, 43)), L((11, x), (5, x)), L((37, x), (43, x))) for x in (17, 24, 31)]; L((24, 21), (24, 27)); L((21, 24), (27, 24))
    elif n == 'nano_theory': [O(24+r*math.cos(a)-2, 24+r*math.sin(a)-2, 24+r*math.cos(a)+2, 24+r*math.sin(a)+2, f=255 if r < 12 else 120) for r, k in ((9, 6), (18, 12)) for a in [i*2*math.pi/k for i in range(k)]]; O(21, 21, 27, 27, f=255); [L((24, 24), (24+18*math.cos(a), 24+18*math.sin(a)), c=G) for a in [i*math.pi/3 for i in range(6)]]
    elif n == 'mk4_frame': L((24, 4), (36, 9), (38, 24), (33, 38), (24, 43), (15, 38), (10, 24), (12, 9), (24, 4)); L((13, 18), (22, 21)); L((35, 18), (26, 21)); L((24, 4), (24, 15), c=G); L((19, 31), (29, 31)); [L((x, 27), (x, 36), c=G) for x in (17, 31)]
    elif n == 'mk4_fission': [d.pieslice([v*s for v in (6, 6, 42, 42)], a, a+60, outline=255, width=w, fill=70) for a in (-120, 0, 120)]; O(19, 19, 29, 29, f=0); O(21.5, 21.5, 26.5, 26.5, f=255)
    elif n == 'mk4_fusion': O(5, 14, 43, 34); O(14, 19, 34, 29); O(20, 20, 28, 28, f=255); [L((24, 14 if k else 34), (24, 5 if k else 43)) for k in (0, 1)]
    elif n == 'mk4_shift': [A(6+i*5, 6+i*5, 42-i*5, 42-i*5, i*70, i*70+270) for i in range(3)]; O(21.5, 21.5, 26.5, 26.5, f=255)
    elif n == 'mk4_king': L((8, 36), (8, 14), (16, 24), (24, 9), (32, 24), (40, 14), (40, 36), (8, 36)); L((8, 41), (40, 41)); O(21, 26, 27, 32, f=255)
    elif n == 'mk25_frame': R(6, 14, 42, 38); L((6, 25), (42, 25), c=G); L((18, 14), (18, 8), (30, 8), (30, 14)); R(12, 22, 16, 28, f=255); R(32, 22, 36, 28, f=255); L((24, 25), (24, 34), c=G)
    elif n == 'mk15_frame': R(15, 5, 33, 12); L((13, 12), (35, 12), (24, 44), (13, 12)); L((15, 18), (32, 22)); L((18, 26), (29, 30)); L((21, 34), (26, 37)); L((24, 12), (24, 40), c=G)
    elif n == 'mk26_frame': O(9, 5, 39, 35); O(15, 10, 33, 28, f=60); L((14, 34), (14, 40), (34, 40), (34, 34)); [A(4+i*14, 40, 18+i*14, 48, 180, 360, c=G) for i in range(3)]; O(5, 16, 11, 22); O(37, 16, 43, 22)
    elif n == 'mk36_frame': [L(*hexa(x, y, 9), c=255 if i else G) for i, (x, y) in enumerate(((24, 34), (16, 20), (32, 20), (24, 7)))]; O(13, 17, 19, 23, f=255); O(29, 17, 35, 23, f=255)
    elif n == 'mk4_godus': L(*[(24+17*math.sin(a), 24+9*math.sin(a)*math.cos(a)*1.6) for a in [i*math.pi/32 for i in range(65)]]); [L((24+22*math.cos(a), 24+22*math.sin(a)), (24+18*math.cos(a), 24+18*math.sin(a)), c=G) for a in [i*math.pi/8 for i in range(16)]]
    else:
        R(11, 9, 37, 35); [(L((x, 35), (x, 41)), L((x, 9), (x, 4))) for x in (17, 24, 31)]
        if n == 'module_field': R(17, 17, 30, 27); L((33, 20), (33, 24)); L((20, 20), (20, 24)); L((24, 20), (24, 24))
        elif n == 'module_tactical': O(17, 15, 31, 29); L((24, 12), (24, 32), c=160); L((14, 22), (34, 22), c=160)
        else: L((24, 13), (30, 23), (28, 29), (20, 29), (18, 23), (24, 13))
    return im.resize((T, T), Image.LANCZOS)
def main():
    res = Path(__file__).parent.parent/'src/main/resources/assets/exoarmors'; al = Image.new('L', (512, 512))
    for i, (f, pose) in enumerate(((suits.mk1, {}), (suits.mk2, {'right_wing': (0, -8, 62), 'left_wing': (0, 8, -62)}), (suits.mk3, {}))): m = f(); m.export(res); al.paste(plan(m, pose), (i*W, 0))
    al.paste(plan(nano.model(nano.default(nano.presets())), {}), (3*W, 0))
    for i, n in enumerate(NODES): al.paste(tech(n), (i % 10*T, H+i//10*T))
    im = Image.merge('RGBA', [Image.new('L', al.size, 255)]*3+[al]); im.save(res/'textures/gui/blueprint.png')
    (res/'textures/gui/blueprint.png.mcmeta').write_text(json.dumps({'texture': {'blur': True, 'clamp': True}}))
    bg = Image.new('RGBA', al.size, (10, 20, 30, 255)); bg.alpha_composite(im); bg.crop((0, 0, 512, 290)).resize((1024, 580)).save(Path(sys.argv[1])/'blue.png')
main()
