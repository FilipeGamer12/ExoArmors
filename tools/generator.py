"""Geradores. MK1, a vapor: caldeira de cobre sobre a fornalha, com cilindro, volante e dinamo. MK2: turbina de ions. MK3: nucleo de plasma com seis placas soltas, como a armadura. MK4: nucleo nano entre dois aneis.
O corpo vira um modelo de bloco comum (o jogo o desenha junto com o terreno, sem custo por quadro); as partes moveis sao desenhadas a parte por GeneratorModel.
As medidas sao as do bloco virado para o norte: x para o leste, y para cima, z para o sul, de 0 a 16."""
import json, math, sys
from pathlib import Path
import numpy as np
from PIL import Image
from exomodel import Model, Mat, S
FIRE, DIM = (255, 150, 44), (52, 40, 34)
AXLE, CRANK, ROD, WHEEL = (6., 10.), 1.4, 5., 3.9 # altura e z do eixo, braco da manivela, biela e raio do volante: iguais em GeneratorModel
DIAL = (7., 9.4, 1.42)

CY, PU, MI = (84, 232, 255), (184, 98, 255), (60, 255, 180)
def mats(tier, hot):
    L = {1: (255, 176, 84), 2: CY, 3: PU, 4: MI}[tier]; F = FIRE if tier == 1 else L; off = tuple(int(v*.2+14) for v in L); lit = dict(ember=Mat(F, glow=F) if hot else Mat(DIM if tier == 1 else off, 3, 4), lamp=Mat(L, glow=L) if hot else Mat((74, 58, 44) if tier == 1 else off, 1, 8))
    return {**lit, **{
     1: dict(iron=Mat((66, 63, 64), 3, 20, rough=.25), dark=Mat((36, 35, 38), 2, 12), plate=Mat((84, 81, 82), 3, 22, rough=.2), copper=Mat((178, 101, 62), 4, 24), brass=Mat((186, 143, 70), 3, 28), steel=Mat((156, 162, 170), 3, 26),
        soot=Mat((16, 14, 14), 2, 0), coil=Mat((150, 78, 44), 3, 14), face=Mat((232, 222, 190), 1, 4), red=Mat((158, 42, 34), 3, 24)),
     2: dict(shell=Mat((202, 208, 214), 2, 22), navy=Mat((42, 68, 128), 3, 22), dark=Mat((38, 43, 53), 2, 14), steel=Mat((146, 154, 166), 3, 24), soot=Mat((15, 18, 24), 1, 0)),
     3: dict(graph=Mat((58, 61, 73), 3, 20), light=Mat((142, 147, 164), 3, 24), dark=Mat((26, 26, 34), 2, 12), scale=Mat((84, 88, 106), 3, 28)),
     4: dict(navy=Mat((38, 46, 66), 2, 20), silver=Mat((180, 189, 204), 3, 26), dark=Mat((20, 24, 34), 2, 10))}[tier]}

HOT = ('ember', 'lamp')
class Solid:
    """Caixa ou prisma de oito lados, em coordenadas do bloco. axis: eixo do prisma; hole: raio do furo, se for um aro."""
    def __init__(self, part, mat, a, b, faces, axis=None, r=0, hole=0, cap=None): self.part, self.mat, self.a, self.b, self.faces, self.axis, self.r, self.hole, self.cap = part, mat, [float(v) for v in a], [float(v) for v in b], faces, axis, r, hole, cap
    def inside(self, q, e=.004):
        if self.axis is None: return all(self.a[i]+e < q[i] < self.b[i]-e for i in range(3))
        i = self.axis; u, v = [n for n in range(3) if n != i]
        if not self.a[i]+e < q[i] < self.b[i]-e: return False
        x, y = abs(q[u]-self.a[u]), abs(q[v]-self.a[v]); d = max(x, y, (x+y)/math.sqrt(2)); return self.hole+e < d < self.r-e if self.hole else d < self.r-e
class Quad:
    """Quatro cantos a partir do alto a esquerda, no sentido anti-horario de quem olha de fora, e a uv de cada um dentro do azulejo."""
    def __init__(self, pts, uv, tile, side, own): self.p, self.uv, self.tile, self.side, self.own = np.array(pts, float), uv, tile, side, own; n = np.cross(self.p[1]-self.p[0], self.p[2]-self.p[0]); n = n if np.linalg.norm(n) > 1e-9 else np.cross(self.p[2]-self.p[0], self.p[3]-self.p[0]); self.n = n/np.linalg.norm(n)
    def spots(self, k=7):
        at = (.012, .035, *((i+.5)/k for i in range(k)), .965, .988) # perto das bordas tambem: ali sobra o friso de uma peca maior
        for s in at:
            for t in at: yield (self.p[0]*(1-s)+self.p[3]*s)*(1-t)+(self.p[1]*(1-s)+self.p[2]*s)*t
UV = [(0, 0), (0, 1), (1, 1), (1, 0)]
def boxquads(s):
    (x0, y0, z0), (x1, y1, z1) = s.a, s.b; w, h, d = x1-x0, y1-y0, z1-z0
    F = dict(north=([(x1,y1,z0),(x1,y0,z0),(x0,y0,z0),(x0,y1,z0)], w, h), south=([(x0,y1,z1),(x0,y0,z1),(x1,y0,z1),(x1,y1,z1)], w, h), west=([(x0,y1,z0),(x0,y0,z0),(x0,y0,z1),(x0,y1,z1)], d, h), east=([(x1,y1,z1),(x1,y0,z1),(x1,y0,z0),(x1,y1,z0)], d, h),
        bottom=([(x0,y0,z1),(x0,y0,z0),(x1,y0,z0),(x1,y0,z1)], w, d), top=([(x0,y1,z0),(x0,y1,z1),(x1,y1,z1),(x1,y1,z0)], w, d))
    return [Quad(p, UV, ('face', s.mat, round(tw, 3), round(th, 3), f if f in ('top', 'bottom') else 'north', s.faces.get(f)), f, s) for f, (p, tw, th) in F.items()]
def prismquads(s):
    i = s.axis; u, v = [n for n in range(3) if n != i]; lo, hi = s.a[i], s.b[i]; c = (s.a[u], s.a[v]); t = math.tan(math.pi/8); out = []
    def at(r, k, w): q = [0, 0, 0]; a = math.pi/8+k*math.pi/4; R = r/math.cos(math.pi/8); q[u], q[v], q[i] = c[0]+R*math.cos(a), c[1]+R*math.sin(a), w; return q
    def put(p, uv, tile, side, n): # confere o sentido: a face olha para n
        q = Quad(p, uv, tile, side, s)
        if q.n@np.array(n) < 0: q = Quad([p[0], p[3], p[2], p[1]], [uv[0], uv[3], uv[2], uv[1]], tile, side, s)
        out.append(q)
    for k in range(8):
        a = math.pi/4+k*math.pi/4; n = [0, 0, 0]; n[u], n[v] = math.cos(a), math.sin(a)
        put([at(s.r, k, lo), at(s.r, k, hi), at(s.r, k+1, hi), at(s.r, k+1, lo)], UV, ('side', s.mat, round(2*s.r*t, 3), round(hi-lo, 3), s.faces.get('side')), 'side', n)
        if s.hole: put([at(s.hole, k, lo), at(s.hole, k, hi), at(s.hole, k+1, hi), at(s.hole, k+1, lo)], UV, ('side', s.mat, round(2*s.hole*t, 3), round(hi-lo, 3), None), 'side', [-q for q in n])
    M = s.r/math.cos(math.pi/8); f = lambda q: ((q[u]-c[0])/(2*s.r)+.5, (q[v]-c[1])/(2*s.r)+.5); tile = ('cap', s.mat, round(s.r, 3), round(s.hole, 3), s.cap)
    for w, sg, side in ((lo, -1, ('west', 'bottom', 'north')[i]), (hi, 1, ('east', 'top', 'south')[i])):
        n = [0, 0, 0]; n[i] = sg
        for g in ([[at(s.hole, k, w), at(s.r, k, w), at(s.r, k+1, w), at(s.hole, k+1, w)] for k in range(8)] if s.hole else [[at(s.r, k, w) for k in g] for g in ((0, 1, 2, 3), (0, 3, 4, 7), (4, 5, 6, 7))]): put(g, [f(q) for q in g], tile, side, n)
    return out
def quads(s):
    if s.axis is not None: return prismquads(s)
    q = boxquads(s); d = [b-a for a, b in zip(s.a, s.b)]
    if s.mat in HOT and min(d) <= .35: k = d.index(min(d)); q = [f for f in q if abs(f.n[k]) > .5] # filete de luz: so a face larga aparece
    return q

class Scene:
    def __init__(self, tier): self.tier, self.all = tier, []
class Box:
    """Escreve pecas numa parte da cena. As faces que ninguem pode ver somem sozinhas."""
    def __init__(self, m, part): self.m, self.part = m, part
    def __call__(self, a, b, mat, hide='', **faces): self.m.all.append(Solid(self.part, mat, a, b, faces)); return self
    def octo(self, axis, c, r, lo, hi, mat, ends=True, cap=None, side=None, hole=0, **deco):
        i = 'xyz'.index(axis); a, b = list(c), list(c); a.insert(i, lo); b.insert(i, hi); self.m.all.append(Solid(self.part, mat, a, b, dict(side=side or next(iter(deco.values()), None)), i, r, hole, cap)); return self
def ring(b, axis, c, r, lo, hi, th, mat, **deco): return b.octo(axis, c, r, lo, hi, mat, hole=r-th, **deco)

def overlaps(a, b):
    """Duas faces no mesmo plano, viradas para o mesmo lado e que se cobrem: e o que pisca no jogo."""
    if a.n@b.n < .999 or abs((a.p[0]-b.p[0])@a.n) > .012: return False
    def within(q, f):
        for i in range(4):
            e = f.p[(i+1) % 4]-f.p[i]
            if np.linalg.norm(e) > 1e-6 and np.cross(e, q-f.p[i])@f.n < .03*np.linalg.norm(e): return False
        return True
    return any(within(q, b) for q in a.spots(5)) or any(within(q, a) for q in b.spots(5))
def visible(all):
    """Faces que aparecem. Quem coincide com outra recua dois centesimos, ate nada mais piscar."""
    for turn in range(30):
        out = [q for s in all for q in quads(s) if not all_in(q, [t for t in all if t is not s])]; bad = 0; done = set()
        for i, a in enumerate(out):
            for b in out[i+1:]:
                if a.own is b.own or a.side == 'side' or b.side == 'side' or not overlaps(a, b): continue
                bad += 1; q = a if np.ptp(a.p, 0).sum() <= np.ptp(b.p, 0).sum() else b; ax = int(np.argmax(np.abs(q.n)))
                if (id(q.own), ax, q.n[ax] > 0) in done: continue
                done.add((id(q.own), ax, q.n[ax] > 0)); d = .02+.005*(len(done) % 3)
                if q.n[ax] > 0: q.own.b[ax] -= d
                else: q.own.a[ax] += d
        if not bad: return out
    print('faces coincidentes:', bad); return out
def all_in(q, others): return all(any(o.inside(p+q.n*.01, .001) for o in others) for p in q.spots())

def body1(m):
    b = Box(m, 'body'); B = 'bolts'
    b((1, 0, 1), (15, 1.2, 15), 'iron', 'bottom', north=B, south=B, west=B, east=B)((1.6, 1.2, 1.6), (14.4, 1.7, 14.4), 'dark', 'bottom', top='bolts')
    # fornalha: porta com grade, puxador e dobradicas
    b((2.2, 1.7, 1.9), (11.8, 6.9, 8.4), 'plate', 'bottom', north='rivets', west='rivets', east='rivets')
    b((3.7, 2.1, 1.45), (10.3, 6.5, 1.9), 'brass', 'south', north=B)((4.3, 2.7, 1.3), (9.7, 5.9, 1.45), 'ember', 'south top bottom west east')
    for i in range(5): x = 4.62+i*1.09; b((x, 2.6, 1.05), (x+.4, 6, 1.3), 'dark', 'south')
    b((4.2, 4.1, .95), (9.8, 4.5, 1.2), 'dark', 'south')((9.9, 3.8, .75), (10.2, 4.8, 1.45), 'steel')
    for y in (2.6, 5.4): b((3.3, y, 1.25), (4.1, y+.6, 1.6), 'steel')
    b((2.15, 1.7, 1.6), (2.75, 7.1, 2.2), 'brass', 'bottom')((11.25, 1.7, 1.6), (11.85, 7.1, 2.2), 'brass', 'bottom')
    # caldeira deitada, com cintas, tampas e manometro
    b.octo('z', (7, 9.4), 3.5, 2.5, 14.3, 'copper', west='seam', east='seam', top='seam')
    for z in (2.3, 5.6, 9.4, 13.4): b.octo('z', (7, 9.4), 3.72, z, z+.75, 'brass', cap='studs' if z == 2.3 else None)
    b.octo('z', (7, 9.4), 2.9, 2.0, 2.4, 'iron')
    b.octo('z', (7, 9.4), 2.2, 1.55, 2.1, 'brass')((5.4, 7.8, 1.45), (8.6, 11, 1.6), 'face', 'south', north='gauge')
    # chamine, domo e valvula de alivio
    b.octo('y', (7, 11.6), 2.1, 12.5, 13.2, 'brass').octo('y', (7, 11.6), 1.45, 13, 15.2, 'iron', ends=False).octo('y', (7, 11.6), 1.95, 14.9, 15.8, 'brass')((6.1, 15.7, 10.7), (7.9, 15.84, 12.5), 'soot', 'bottom north south west east')
    b.octo('y', (7, 7.5), 1.5, 12.6, 14, 'brass').octo('y', (7, 7.5), 1.1, 14, 14.5, 'copper')((6.8, 14.5, 7.3), (7.2, 15.3, 7.7), 'steel', 'bottom')((6.1, 15.1, 7.35), (7.9, 15.35, 7.65), 'red')
    # tubo de vapor, cilindro e mancal, no lado do volante
    b((10.2, 9.05, 2.95), (14.95, 9.75, 3.65), 'copper', 'west')((14.2, 6.9, 2.94), (14.96, 9.2, 3.66), 'copper', 'top bottom')((10.3, 8.8, 2.7), (10.9, 10, 3.9), 'brass')((13.98, 7.05, 2.72), (15.18, 7.45, 3.88), 'brass')
    b((11.9, 9.75, 3.15), (12.2, 10.6, 3.45), 'steel', 'bottom')((11.35, 10.6, 2.6), (12.75, 10.85, 4), 'red')
    b((13.5, 4.9, 1.6), (15.6, 7.1, 4), 'copper', east='seam', top='seam')((13.3, 4.7, 1.3), (15.8, 7.3, 1.8), 'brass', north=B)((13.3, 4.7, 3.6), (15.8, 7.3, 4.1), 'brass')((14, 1.6, 2), (15.1, 4.9, 3.6), 'iron', 'top bottom')
    b((11.7, 1.7, 8.9), (12.6, 5.2, 11.1), 'iron', 'bottom')((11.6, 5, 9.2), (12.7, 7, 10.8), 'brass')((11.4, 5.6, 9.6), (13.2, 6.4, 10.4), 'steel', 'west east')
    # dinamo: carcaca com aberturas, bobinas e luz de funcionamento
    b((2.4, 1.7, 8.6), (11.6, 6.3, 14.4), 'dark', 'bottom', west='vents', east='vents', south='vents')
    for z in (9.3, 12.5): b((2, 1.7, z), (12 if z > 11 else 11.65, 6.6, z+1.2), 'coil', 'bottom', west=('slot',), east=('slot',), top=('slot',))
    b((2.1, 3.7, 10.75), (2.45, 4.3, 12.25), 'lamp', 'east')((4.6, 5.2, 14.35), (9.4, 5.6, 14.6), 'lamp', 'north')
    # tomadas de energia, na altura em que o cabo chega
    b((6.7, 6.7, 14), (9.3, 9.3, 15.5), 'dark', 'north south')((6, 6, 15.4), (10, 10, 15.98), 'plate', south=B)((7, 7, 15.7), (9, 9, 16), 'copper', 'north')
    b((.5, 6.7, 6.7), (4, 9.3, 9.3), 'dark', 'west east')((.02, 6, 6), (.6, 10, 10), 'plate', west=B)((0, 7, 7), (.3, 9, 9), 'copper', 'east')

def moving1(m):
    y, z = AXLE; w = Box(m, 'wheel'); w.octo('x', (y, z), WHEEL, 13.1, 14, 'red', side='seam', hole=WHEEL-.8)((13.35, y-WHEEL+.6, z-.28), (13.75, y+WHEEL-.6, z+.28), 'brass')((13.36, y-.28, z-WHEEL+.6), (13.74, y+.28, z+WHEEL-.6), 'brass')
    w((12.9, y-.8, z-.8), (14.3, y+.8, z+.8), 'brass')((13.95, y-.4, z-.5), (14.45, y+CRANK+.6, z+.5), 'steel')((14.35, y+CRANK-.3, z-.3), (15.05, y+CRANK+.3, z+.3), 'steel')((13.12, y-3.2, z-1.3), (13.98, y-1.7, z+1.3), 'iron')
    p = y+CRANK; Box(m, 'rod')((14.55, p-.24, z-ROD), (14.95, p+.24, z), 'steel', east='seam')((14.5, p-.48, z-.48), (15, p+.48, z+.48), 'brass')((14.5, p-.42, z-ROD-.42), (15, p+.42, z-ROD+.42), 'brass')
    c = z-math.sqrt(ROD**2-CRANK**2); Box(m, 'cross')((14.15, y-.6, c-.6), (15.15, y+.6, c+.6), 'steel')((14.35, y-.2, c-3), (14.75, y+.2, c-.4), 'steel')
    x, q, f = DIAL; Box(m, 'needle')((x-.14, q-.3, f-.05), (x+.14, q+1.25, f+.03), 'dark')((x-.3, q-.3, f-.09), (x+.3, q+.3, f+.01), 'steel')

def sockets(b, sides, arm, plate, core, reach=3.4):
    """Tomadas de energia na altura em que o cabo chega: w, e, s."""
    for k in sides:
        def put(x0, y0, x1, y1, d0, d1, mat, **f): # d conta a partir da face do bloco
            if k == 'w': b((d0, y0, x0), (d1, y1, x1), mat, **f)
            if k == 'e': b((16-d1, y0, x0), (16-d0, y1, x1), mat, **f)
            if k == 's': b((x0, y0, 16-d1), (x1, y1, 16-d0), mat, **f)
        n = dict(w='west', e='east', s='south')[k]
        if arm: put(6.7, 6.7, 9.3, 9.3, .5, reach, arm)
        put(6, 6, 10, 10, .02, .6, plate, **{n: 'bolts'}); put(7, 7, 9, 9, 0, .3, core)

def body2(m):
    b = Box(m, 'body'); B = 'bolts'
    b((1, 0, 1), (15, 1.2, 15), 'dark', 'bottom', north=B, south=B, west=B, east=B)((1.7, 1.2, 1.7), (14.3, 1.8, 14.3), 'steel', 'bottom')
    # camara de queima, com o painel da frente: fendas acesas e a barra de carga
    b((2.6, 1.8, 2.4), (13.4, 6, 13.8), 'shell', 'bottom', west='vents', east='vents', south=('seam', .5))
    for x in (2.3, 12.7): 
        for z in (2.1, 13.1): b((x, 1.8, z), (x+1, 6.3, z+1), 'navy', 'bottom')
    b((3.9, 2.2, 1.9), (12.1, 5.7, 2.4), 'dark', 'south', north=B)
    for i in range(3): b((4.6, 4.9-i*.62, 1.75), (11.4, 5.25-i*.62, 1.95), 'ember', 'south')
    b((4.4, 2.6, 1.72), (11.6, 3.35, 1.95), 'soot', 'south') # leito da barra de carga: 8 celas desenhadas por GeneratorModel
    # turbina: carenagem branca, cintas azuis e o anel de ions
    b.octo('z', (8, 9.8), 3.7, 2.6, 13.4, 'shell')
    ring(b, 'z', (8, 9.8), 4.1, 1.5, 3, .75, 'navy'); b.octo('z', (8, 9.8), 3.3, 2.35, 2.7, 'soot')
    for z in (4.4, 11.6): b.octo('z', (8, 9.8), 3.95, z, z+.9, 'navy')
    b.octo('z', (8, 9.8), 3.86, 7.7, 8.3, 'lamp'); b.octo('z', (8, 9.8), 3.4, 13.2, 14.1, 'dark', cap='vents')
    for i in range(4): b((5.6, 13.2, 5.9+i*1.25), (10.4, 14.8, 6.4+i*1.25), 'steel', 'bottom')
    b((5.2, 13, 5.5), (10.8, 13.7, 10.6), 'dark', 'bottom')
    for x in (4.2, 11.2): b((x, 5.9, 5.4), (x+.6, 8, 6.2), 'steel')((x, 5.9, 9.8), (x+.6, 8, 10.6), 'steel')
    for x in (2.75, 12.65): b((x, 6, 4), (x+.6, 6.7, 12), 'steel') # dutos sobre a camara
    sockets(b, 'wes', 'dark', 'navy', 'lamp', 4.4)
def moving2(m):
    b = Box(m, 'fan')
    for t in range(4): b.m.all.append(Solid('fan', 'steel', (7.5, 6.6, 1.86-t*.02), (8.5, 13, 2.08), {})); b.m.all[-1].turn = t*45
    b.octo('z', (8, 9.8), 1, 1.2, 2.2, 'navy')((7.55, 9.35, 1.15), (8.45, 10.25, 1.45), 'lamp')

def body3(m):
    b = Box(m, 'body'); B = 'bolts'
    b.octo('y', (8, 8), 7, 0, 1.4, 'graph', cap=('hex', (92, 96, 116), .5)).octo('y', (8, 8), 5.6, 1.3, 2.1, 'light').octo('y', (8, 8), 4.9, 2, 2.3, 'dark')
    ring(b, 'y', (8, 8), 5.2, 2.1, 2.35, .35, 'lamp')
    # gaveta de combustivel e barra de carga
    b((4.9, .35, .75), (11.1, 2.9, 2.6), 'graph', 'south bottom', north=B)((5.5, 1.75, .6), (10.5, 2.35, .8), 'ember', 'south')((5.3, .75, .62), (10.7, 1.4, .8), 'dark', 'south')
    # quatro colunas, com um filete de luz do lado de fora
    for x in (2.1, 12.5):
        for z in (2.1, 12.5):
            b((x, 1.2, z), (x+1.4, 13.8, z+1.4), 'graph', 'top bottom')((x-.25, 4, z-.25), (x+1.65, 5, z+1.65), 'light')((x-.25, 11, z-.25), (x+1.65, 12, z+1.65), 'light')
            o = x-.12 if x < 8 else x+1.3; b((o, 5.4, z+.5), (o+.22, 10.6, z+.9), 'lamp')
            o = z-.12 if z < 8 else z+1.3; b((x+.5, 5.4, o), (x+.9, 10.6, o+.22), 'lamp')
    b.octo('y', (8, 8), 6.8, 13.6, 14.9, 'graph', cap=('hex', (92, 96, 116), .5)).octo('y', (8, 8), 4.4, 14.8, 15.5, 'light').octo('y', (8, 8), 3, 15.3, 15.85, 'dark'); ring(b, 'y', (8, 8), 3.6, 15.4, 15.7, .5, 'lamp')
    # emissores que seguram o plasma
    b.octo('y', (8, 8), 2.4, 2.2, 3.3, 'graph').octo('y', (8, 8), 1.7, 3.2, 4.1, 'light').octo('y', (8, 8), 1.1, 4, 4.3, 'lamp').octo('y', (8, 8), 2.4, 12.6, 13.7, 'graph').octo('y', (8, 8), 1.7, 11.8, 12.7, 'light').octo('y', (8, 8), 1.1, 11.6, 11.9, 'lamp')
    # travessas com as tomadas; a frente fica aberta
    for x in (1.9, 13.3): b((x, 7.2, 3.4), (x+.8, 8.8, 12.6), 'graph', 'north south', west=('seam', .5), east=('seam', .5))
    b((3.4, 7.2, 13.3), (12.6, 8.8, 14.1), 'graph', 'west east', south=('seam', .5)); sockets(b, 'wes', 'dark', 'light', 'lamp', 2.1)
def moving3(m):
    Box(m, 'core').octo('y', (8, 8), 1.2, 5, 11, 'lamp')
    Box(m, 'plate')((6.85, 6.1, 4.1), (9.15, 9.9, 4.7), 'scale', north='bolts', south='seam')((7.25, 5.5, 4.16), (8.75, 10.5, 4.64), 'graph')((7.8, 6.6, 3.98), (8.2, 9.4, 4.18), 'lamp') # a mesma placa, desenhada seis vezes

def body4(m):
    b = Box(m, 'body')
    b.octo('y', (8, 8), 6.9, 0, .9, 'dark').octo('y', (8, 8), 6.4, .8, 1.5, 'navy', cap=('hex', (62, 74, 104), .5)); ring(b, 'y', (8, 8), 7.05, .35, .65, .5, 'lamp')
    b.octo('y', (8, 8), 3.6, 1.4, 2.1, 'silver').octo('y', (8, 8), 2.7, 2, 2.9, 'navy').octo('y', (8, 8), 1.9, 2.8, 3.1, 'lamp')
    b((5.2, .9, .85), (10.8, 2.5, 2.4), 'navy', 'south bottom')((5.6, 1.75, .72), (10.4, 2.15, .9), 'ember', 'south')((5.6, 1.1, .74), (10.4, 1.5, .9), 'dark', 'south') # entrada de combustivel e barra
    # quatro garras que sobem pelos cantos e apontam para o nucleo
    for sx in (0, 1):
        for sz in (0, 1):
            def f(a, c, mat): b(tuple(16-c[i] if (sx, 0, sz)[i] else a[i] for i in range(3)), tuple(16-a[i] if (sx, 0, sz)[i] else c[i] for i in range(3)), mat); return f
            f((2.2, 1.2, 2.2), (4, 4.4, 4), 'navy')((1.4, 3.8, 1.4), (3, 9.6, 3), 'silver'); f((1.15, 5, 1.15), (3.2, 5.6, 3.2), 'navy')((1.15, 8.2, 1.15), (3.2, 8.8, 3.2), 'navy')
            f((1.7, 9.2, 1.7), (3.4, 12.4, 3.4), 'navy')((2.5, 11.8, 2.5), (4.6, 13.4, 4.6), 'silver'); f((3.9, 13, 3.9), (5.4, 14.1, 5.4), 'navy')((4.9, 12.6, 4.9), (5.7, 13.3, 5.7), 'lamp')
            f((1.28, 6.2, 1.9), (1.5, 7.8, 2.5), 'lamp')((1.9, 6.2, 1.28), (2.5, 7.8, 1.5), 'lamp')
    for k, (a, c) in dict(w=((.35, 1, 7), (1.1, 6.2, 9)), e=((14.9, 1, 7), (15.65, 6.2, 9)), s=((7, 1, 14.9), (9, 6.2, 15.65))).items(): b(a, c, 'navy', 'bottom')
    sockets(b, 'wes', None, 'silver', 'lamp')
def moving4(m):
    b = Box(m, 'core'); b((6.7, CORE4-1.3, 6.7), (9.3, CORE4+1.3, 9.3), 'lamp')
    for i in range(3): b((6.69-.01*i, CORE4-1.31-.01*i, 6.69-.01*i), (9.31+.01*i, CORE4+1.31+.01*i, 9.31+.01*i), 'lamp'); m.all[-1].tilt = i
    for n, ax, r, mat in (('outer', 'y', 4.9, 'silver'), ('inner', 'x', 3.7, 'navy')):
        w = Box(m, n); mid = CORE4 if ax == 'y' else 8; ring(w, ax, dict(y=(8, 8), x=(CORE4, 8))[ax], r, mid-.35, mid+.35, .6, mat)
        for s in (-1, 1): a = [8, CORE4, 8]; a[0 if ax == 'y' else 2] += s*(r-.3); w(tuple(v-.5 for v in a), tuple(v+.5 for v in a), 'lamp') # contas de luz nos polos
CORE4 = 8.2

PIVOT = {1: dict(wheel=(8, *AXLE), rod=(8, AXLE[0]+CRANK, AXLE[1]), cross=(8, AXLE[0], AXLE[1]-math.sqrt(ROD**2-CRANK**2)), needle=DIAL), 2: dict(fan=(8, 9.8, 8)), 3: dict(core=(8, 8, 8), plate=(8, 8, 8)), 4: dict(core=(8, CORE4, 8), outer=(8, CORE4, 8), inner=(8, CORE4, 8))}
NAMES = {1: 'steam_generator', 2: 'generator_mk2', 3: 'generator_mk3', 4: 'generator_mk4'}
def spin(p, axis, deg, c):
    a = math.radians(deg); q = np.array(p, float)-c; u, v = [n for n in range(3) if n != axis]; x, y = (u, v) if axis != 1 else (2, 0); X, Y = q[..., x].copy(), q[..., y].copy(); q[..., x], q[..., y] = X*math.cos(a)-Y*math.sin(a), X*math.sin(a)+Y*math.cos(a); return q+c
def parts(tier):
    """Faces visiveis de cada parte, na posicao de repouso."""
    m = Scene(tier); globals()[f'body{tier}'](m); globals()[f'moving{tier}'](m); out = {}
    for n in ('body', *PIVOT[tier]):
        mine = [s for s in m.all if s.part == n]; q = visible([s for s in mine if not hasattr(s, 'turn') and not hasattr(s, 'tilt')])
        for s in mine: # pecas giradas dentro da parte
            c = np.array(PIVOT[tier].get(n, (8, 8, 8)), float)
            if hasattr(s, 'turn'): r = quads(s); [setattr(f, 'p', spin(f.p, 2, s.turn, c)) for f in r]; q += [f for f in r if f.side in ('north', 'east', 'west')]
            if hasattr(s, 'tilt'): r = quads(s); [setattr(f, 'p', spin(f.p, s.tilt, 45, c)) for f in r]; q += r
        for f in q: f.n = Quad(f.p, f.uv, f.tile, f.side, f.own).n
        out[n] = q
    return out
def rest(tier, P):
    """Tudo junto, para o item e a previa; no MK3, com as seis placas."""
    out = [q for n in P for q in P[n]]
    if tier == 3:
        import copy
        for i in range(1, 6):
            for q in P['plate']: c = copy.copy(q); c.p = spin(q.p, 1, 60*i, np.array((8, 8, 8.))); c.side = 'side'; out.append(c)
    return out

def slot(self, t, g, w, h, xx, yy): self._put(t, xx % 4 == 3, (74, 34, 20), .7); self._put(t, xx % 4 == 0, (222, 142, 92), .35)
def studs(self, t, g, w, h, xx, yy): # oito parafusos em volta da tampa da caldeira
    for i in range(8):
        a = math.pi*(i+.5)/4; x, y = w/2+w*.43*math.cos(a), h/2+w*.43*math.sin(a); q = np.maximum(np.abs(xx+.5-x), np.abs(yy+.5-y)); self._put(t, q < 1.6, (70, 52, 26), .8); self._put(t, q < 1.1, (176, 182, 190))
Model.d_slot, Model.d_studs = slot, studs

# ---------------------------------------------------------------- pintura e exportacao
BRUSH = Model('gerador', {}, roots={})
def cap(M, r, hole, deco):
    """Tampa de oito lados pintada de uma vez so: quina clara nas bordas de cima, um friso por dentro e, se pedido, um desenho no meio."""
    n = max(4, round(2*r*S)); yy, xx = np.mgrid[0:n, 0:n]; x, y = (xx+.5)/n*2*r-r, (yy+.5)/n*2*r-r; d = np.maximum(np.maximum(np.abs(x), np.abs(y)), (np.abs(x)+np.abs(y))/math.sqrt(2)); px = 1/S; g = np.zeros((n, n, 4), np.float32); t = np.zeros((n, n, 4), np.float32); t[..., 3] = 255
    BRUSH.z = np.zeros((n, n), int); rng = np.random.default_rng(int(r*100)); noise = rng.normal(0, M.noise, (n, n))
    for i in range(3): t[..., i] = M.rgb[i]+10+noise
    if M.glow: t[..., :3] = np.array(M.glow); return t
    if deco: name, *args = (deco,) if isinstance(deco, str) else deco; getattr(BRUSH, 'd_'+name)(t, g, n, n, xx, yy, *args)
    b = M.bevel; e = d > r-1.3*px; t[..., :3][e] += b*.7; k = (d > r-3.3*px) & (d <= r-2.3*px); t[..., :3][k] -= b*.55
    if hole: e = d < hole+1.2*px; t[..., :3][e] -= b*.6
    return t
def paint(key, M):
    kind, mat, *a = key
    if kind == 'cap': return cap(M[mat], *a)
    w, h = (a[0], a[1]); face, deco = (a[2], a[3]) if kind == 'face' else ('north', a[2]); pw, ph = max(1, round(w*S)), max(1, round(h*S)); BRUSH.z = np.zeros((ph, pw), int)
    import random, zlib
    seed = zlib.crc32(repr(key).encode()); t, g = BRUSH.face(M[mat], pw, ph, face, deco, random.Random(seed), np.random.default_rng(seed)); return np.where(g[..., 3:] > 0, np.maximum(t, g), t)
def sheet(tier, P):
    cold, hot = mats(tier, False), mats(tier, True); tiles = {}
    for q in (q for n in P for q in P[n]):
        for lit in ((0, 1) if q.tile[1] in HOT else (0,)):
            if (q.tile, lit) not in tiles: tiles[q.tile, lit] = np.pad(paint(q.tile, hot if lit else cold), ((1, 1), (1, 1), (0, 0)), 'edge')
    order = sorted(tiles, key=lambda k: (-tiles[k].shape[0], -tiles[k].shape[1])); at = {}
    for W, H in ((128, 128), (256, 128), (256, 256), (512, 256), (512, 512)):
        x = y = row = 0; at.clear()
        for k in order:
            h, w = tiles[k].shape[:2]
            if x+w > W: x, y, row = 0, y+row, 0
            if y+h > H or w > W: break
            at[k] = (x, y); x += w; row = max(row, h)
        if len(at) == len(tiles): break
    im = np.zeros((H, W, 4), np.float32)
    for k, (x, y) in at.items(): h, w = tiles[k].shape[:2]; im[y:y+h, x:x+w] = tiles[k]
    def uv(q, lit): (x, y), (h, w) = at[q.tile, lit], tiles[q.tile, lit].shape[:2]; return [((x+1+u*(w-2))/W, (y+1+v*(h-2))/H) for u, v in q.uv]
    return Image.fromarray(np.clip(im, 0, 255).astype(np.uint8), 'RGBA'), uv, sum(t.shape[0]*t.shape[1] for t in tiles.values())/W/H
CULL = dict(bottom=0, top=1, north=2, south=3, west=4, east=5)
def flat(q, uv): return [round(float(v), 4) for i in range(4) for v in (*q.p[i], *(c*16 for c in uv[i]))]
def edge(q): # rente a borda do bloco: some quando o vizinho e um bloco inteiro
    k = CULL.get(q.side, -1)
    if k < 0: return -1
    ax = (1, 1, 2, 2, 0, 0)[k]; return k if np.all(np.abs(q.p[:, ax]-(16 if k in (1, 3, 5) else 0)) < .001) else -1
def export(root, tier):
    A = root/'src/main/resources/assets/exoarmors'; name = NAMES[tier]; P = parts(tier); im, uv, full = sheet(tier, P); im.quantize(256, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE).save(A/f'textures/block/{name}.png', optimize=True)
    w = lambda p, o: p.write_text(json.dumps(o, separators=(',', ':')), encoding='utf-8'); D = json.loads((A/'models/block/exo_bench.json').read_text(encoding='utf-8'))['display']
    base = {'parent': 'minecraft:block/block', 'loader': 'exoarmors:mesh', 'render_type': 'minecraft:solid', 'textures': {'sheet': 'exoarmors:block/'+name, 'particle': 'exoarmors:block/'+{1: 'iron', 2: 'metal_light', 3: 'metal_vent', 4: 'metal_dark'}[tier]}, 'display': D}
    def rows(qs, lit): return [flat(q, uv(q, int(lit and q.tile[1] in HOT)))+[15 if lit and q.tile[1] in HOT else 0, edge(q)] for q in qs]
    for n, lit in (('', False), ('_on', True)): w(A/f'models/block/{name}{n}.json', {**base, 'quads': rows(P['body'], lit)})
    w(A/f'models/item/{name}.json', {**base, 'quads': rows(rest(tier, P), tier > 1)})
    w(A/f'exo_models/generator{tier}.json', {'texture': 'exoarmors:block/'+name, 'parts': {n: {'pivot': [round(v, 4) for v in PIVOT[tier][n]], 'quads': [flat(q, uv(q, 0)) for q in P[n]], 'glow': [flat(q, uv(q, 1)) for q in P[n] if q.tile[1] in HOT]} for n in PIVOT[tier]}})
    print(name, 'folha', im.size, 'cheia', round(full, 2), 'faces no bloco', len(P['body']), 'moveis', {n: len(P[n]) for n in P if n != 'body'}); return P, im, uv
def render(tier, P, im, uv, size, yaw, pitch):
    a, b = math.radians(yaw), math.radians(pitch); V = np.array([[1,0,0],[0,math.cos(b),math.sin(b)],[0,-math.sin(b),math.cos(b)]])@np.array([[math.cos(a),0,math.sin(a)],[0,1,0],[-math.sin(a),0,math.cos(a)]])@np.diag([-1., -1., 1.]); tex = np.asarray(im.convert('RGBA'), np.float32); out = np.zeros((size, size, 4), np.float32); zb = np.full((size, size), 1e9); k = size/23; L = np.array([-.35, -.75, -.6]); L /= np.linalg.norm(L)
    for q in rest(tier, P):
        n = V@q.n
        if n[2] > -1e-3: continue
        p = (q.p-8)@V.T*k; p[:, :2] += size/2; lit = q.tile[1] in HOT; U = np.array(uv(q, int(lit))); li = 1 if lit else .5+.6*max(0, float(n@L))
        for tri in ((0, 1, 2), (0, 2, 3)):
            A, B, C = p[list(tri)]; det = (B[0]-A[0])*(C[1]-A[1])-(B[1]-A[1])*(C[0]-A[0])
            if abs(det) < 1e-6: continue
            x0, y0 = np.maximum(np.floor(np.minimum(np.minimum(A, B), C)[:2]), 0).astype(int); x1, y1 = np.minimum(np.ceil(np.maximum(np.maximum(A, B), C)[:2])+1, size).astype(int); yy, xx = np.mgrid[y0:y1, x0:x1]; X, Y = xx+.5-A[0], yy+.5-A[1]
            s = (X*(C[1]-A[1])-Y*(C[0]-A[0]))/det; t = (Y*(B[0]-A[0])-X*(B[1]-A[1]))/det; z = A[2]+s*(B[2]-A[2])+t*(C[2]-A[2]); m = (s >= -1e-4) & (t >= -1e-4) & (s+t <= 1.0001) & (z < zb[y0:y1, x0:x1])
            if not m.any(): continue
            T = U[tri[0]]+s[..., None]*(U[tri[1]]-U[tri[0]])+t[..., None]*(U[tri[2]]-U[tri[0]]); c = tex[np.clip((T[..., 1]*tex.shape[0]).astype(int), 0, tex.shape[0]-1), np.clip((T[..., 0]*tex.shape[1]).astype(int), 0, tex.shape[1]-1)].copy(); c[..., :3] *= li; c[..., 3] = 255; out[y0:y1, x0:x1][m] = c[m]; zb[y0:y1, x0:x1][m] = z[m]
    return Image.fromarray(np.clip(out, 0, 255).astype(np.uint8), 'RGBA')

if __name__ == '__main__':
    root = Path(__file__).parent.parent; im = Image.new('RGBA', (2080, 2080), (120, 130, 142, 255))
    for r, t in enumerate((1, 2, 3, 4)):
        P, s, uv = export(root, t)
        for i, (yaw, pitch) in enumerate(((35, -24), (150, -30), (0, -80), (30, 35))): im.alpha_composite(render(t, P, s, uv, 500, yaw, pitch), (10+i*520, 10+r*520))
    im.convert('RGB').save(Path(sys.argv[1])/'generator.png')
