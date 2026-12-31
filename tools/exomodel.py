"""Mini motor de modelos: define cubos, empacota UV, pinta texturas e renderiza previas."""
import json, math, random
import numpy as np
from PIL import Image

S = 4  # pixels de textura por unidade de modelo
EVEN = ('mk2', 'mk25', 'mk26', 'mk3', 'mk36')  # modelos de textura simetrica; os a vapor sao remendados de proposito

class Mat:
    def __init__(self, rgb, noise=6, bevel=26, rough=0, glow=None, panels=0, zone=0, scales=None):
        self.scales = scales; self.panels = panels; self.zone = zone; self.rgb, self.noise, self.bevel, self.rough, self.glow = rgb, noise, bevel, rough, glow

def scales(w, h, dark, light, pw=11, ph=8):
    """Escamas de metal sobrepostas como telhas: cada fileira cobre a de baixo com a ponta redonda e faz sombra nela."""
    k = 4; yy, xx = np.mgrid[0:h*k, 0:w*k]/k+.5/k; xx = xx-w/2; own = np.full(yy.shape, -1); val = np.zeros(yy.shape)
    for r in range(int(h/ph)+1, -3, -1): # de baixo para cima: a ultima desenhada e a de cima
        c = np.round((xx-(pw/2 if r % 2 else 0))/pw); dx = (xx-(pw/2 if r % 2 else 0)-c*pw)/(pw/2); dy = yy-r*ph; end = ph*.75+(ph*1.0)*np.sqrt(np.clip(1-dx*dx, 0, 1)); m = (dy >= 0) & (dy <= end); near = (dy > end) & (dy <= end+1.7); val[near] *= .35 # sombra na de baixo
        v = np.clip(dy/(ph*1.75), 0, 1); e = end-dy; shine = np.exp(-(((dx+.32)/.34)**2+((v-.66)/.2)**2)); q = .16+.34*v-.10*dx+.42*shine+.26*(e < 1.3)*(dx < .55)-.12*(np.abs(dx) > .9); q = q*(1+.13*np.sin(r*2.3+c*4.1)); val[m] = q[m]
    val = val.reshape(h, k, w, k).mean((1, 3)); return np.array(dark)[None, None]*(1-val[..., None])+np.array(light)[None, None]*val[..., None]

class Part:
    def __init__(self, model, name, parent, pivot, rot):
        self.model, self.name, self.parent = model, name, parent
        self.pivot, self.rot, self.cubes = pivot, rot, []
    def box(self, x, y, z, w, h, d, mat, **faces):
        self.cubes.append(dict(o=[x, y, z], s=[w, h, d], mat=mat, faces=faces)); return self
    def child(self, name, pivot=(0, 0, 0), rot=(0, 0, 0)):
        return self.model.part(name, self.name, pivot, rot)

class Model:
    def __init__(self, name, mats, tints=None, roots=None, second=()):
        # tints: cores padrao das zonas pintaveis (cor 1, cor 2, luz); second: cores de detalhe que contam como cor 2
        self.name, self.mats, self.parts, self.tints, self.second = name, mats, {}, tints, second
        self.split = bool(roots) and not name.endswith('_open')
        for n, pv in (roots or dict(head=(0,0,0), body=(0,0,0), right_arm=(-5,2,0), left_arm=(5,2,0),
                          right_leg=(-1.9,12,0), left_leg=(1.9,12,0))).items():
            self.part(n, None, pv)
    def part(self, name, parent, pivot=(0,0,0), rot=(0,0,0)):
        assert name not in self.parts, name
        p = Part(self, name, parent, tuple(pivot), tuple(rot)); self.parts[name] = p; return p
    def __getitem__(self, n): return self.parts[n]

    def mirror(self, src, dst):
        """Copia os filhos de um membro direito para o esquerdo, espelhando em X."""
        def cp(sname, dparent):
            for p in [q for q in self.parts.values() if q.parent == sname]:
                n = p.name.replace('right', 'left')
                q = self.part(n, dparent, (-p.pivot[0], p.pivot[1], p.pivot[2]), (p.rot[0], -p.rot[1], -p.rot[2]))
                for c in p.cubes:
                    x, y, z = c['o']; w, h, d = c['s']; f = dict(c['faces'])
                    if 'west' in f or 'east' in f:
                        a, b = f.pop('west', None), f.pop('east', None)
                        if a: f['east'] = a
                        if b: f['west'] = b
                    q.cubes.append(dict(o=[-x-w, y, z], s=[w, h, d], mat=c['mat'], faces=f))
                cp(p.name, n)
        cp(src, dst)

    def twin(self, *names):
        """Cria a peca esquerda a partir de cada peca direita, no mesmo pai."""
        for name in names:
            p = self.parts[name]; tmp = p.parent; hold = {}
            for q in list(self.parts.values()):
                if q.parent == tmp and q.name != name: hold[q.name] = q.parent; q.parent = '#'
            self.mirror(tmp, tmp)
            for n, par in hold.items(): self.parts[n].parent = par

    # ---------- UV ----------
    def pack(self):
        cubes = [c for p in self.parts.values() for c in p.cubes]
        for c in cubes:
            w, h, d = c['s']; c['foot'] = (math.ceil(2*(w+d))+1, math.ceil(h+d)+1)
        for size in (64, 128, 256, 512):
            x = y = row = 0; ok = True
            for c in sorted(cubes, key=lambda c: -c['foot'][1]):
                fw, fh = c['foot']
                if x + fw > size: x, y, row = 0, y+row, 0
                if fw > size or y + fh > size: ok = False; break
                c['uv'] = [x, y]; x += fw; row = max(row, fh)
            if ok: self.size = size; return
        raise RuntimeError('atlas cheio')

    # ---------- pintura ----------
    def paint(self):
        N = self.size*S; rng = random.Random(self.name)
        base = np.zeros((N, N, 4), np.float32); glow = np.zeros((N, N, 4), np.float32); zones = np.zeros((N, N), int)
        nrng = np.random.default_rng(7); twins = {}; tiles = {}
        for p in self.parts.values():
            for i, c in enumerate(p.cubes):
                u, v = c['uv']; w, h, d = c['s']
                rects = dict(top=(u+d, v, w, d), bottom=(u+d+w, v, w, d), west=(u, v+d, d, h),
                             north=(u+d, v+d, w, h), east=(u+d+w, v+d, d, h), south=(u+d+w+d, v+d, w, h))
                for face, (fx, fy, fw, fh) in rects.items():
                    x0, y0 = int(math.floor(fx*S)), int(math.floor(fy*S))
                    x1, y1 = max(x0+1, int(math.ceil((fx+fw)*S))), max(y0+1, int(math.ceil((fy+fh)*S)))
                    self.z = np.full((y1-y0, x1-x0), self.mats[c['mat']].zone)
                    self.mid = (fx+fw/2)*S-x0; left = p.name.startswith('left'); k = (p.name.replace('left', 'right', 1) if left else p.name, i, {'west': 'east', 'east': 'west'}.get(face, face) if left else face); own = x1-x0 > 14 and y1-y0 > 14; self.inner = twins.setdefault(k, own) and x1-x0 > 9 and y1-y0 > 9 if self.name in EVEN else own # o lado esquerdo repete a escolha do direito
                    tile, gl = self.face(self.mats[c['mat']], x1-x0, y1-y0, face, c['faces'].get(face), rng, nrng)
                    tiles[p.name, i, face] = [tile, gl, self.z, self.mid, x0, y0]
        if self.name in EVEN: self.even(tiles)
        for tile, gl, z, _, x0, y0 in tiles.values(): h, w = z.shape; base[y0:y0+h, x0:x0+w] = tile; glow[y0:y0+h, x0:x0+w] = gl; zones[y0:y0+h, x0:x0+w] = z
        self.layers = {}
        if self.tints:
            for k in (1, 2): # camada em tons de cinza: pixel / cor padrao, para multiplicar pela cor escolhida
                L = np.zeros((N, N, 4), np.float32); m = (zones == k) & (base[..., 3] > 0)
                v = (base[..., :3]/np.maximum(1, np.array(self.tints[k-1])*1.25)).mean(-1)*255
                for i in range(3): L[..., i][m] = v[m]
                L[..., 3][m] = 255; self.layers['ab'[k-1]] = Image.fromarray(np.clip(L, 0, 255).astype(np.uint8), 'RGBA')
            G = np.zeros((N, N, 4), np.float32); m = glow[..., 3] > 0; v = glow[..., :3].max(-1)/max(self.tints[2])*255
            for i in range(3): G[..., i][m] = v[m]
            G[..., 3][m] = 255; self.layers['glow'] = Image.fromarray(np.clip(G, 0, 255).astype(np.uint8), 'RGBA')
            N0 = base.copy(); N0[zones > 0] = 0; N0[m] = (13, 13, 16, 255); self.layers['base'] = Image.fromarray(np.clip(N0, 0, 255).astype(np.uint8), 'RGBA')
        if self.tints: # folha em cinza de tudo, por bloco: a cor que o jogador der a um bloco vale mesmo onde o metal era fixo
            C = np.zeros((N, N, 4), np.float32); lum = base[..., :3].mean(-1)
            for p in self.parts.values():
                for c in p.cubes:
                    u, v = c['uv']; w, h, d = c['s']; x0, y0, x1, y1 = int(u*S), int(v*S), int(math.ceil((u+2*(w+d))*S)), int(math.ceil((v+h+d)*S)); m = base[y0:y1, x0:x1, 3] > 0; L = lum[y0:y1, x0:x1]
                    if not m.any(): continue
                    k = np.clip(204*(np.clip(L, 0, None)/max(1, np.median(L[m])))**.8, 34, 255); t = C[y0:y1, x0:x1]
                    for i in range(3): t[..., i][m] = k[m]
                    t[..., 3][m] = 255
            self.layers['c'] = Image.fromarray(np.clip(C, 0, 255).astype(np.uint8), 'RGBA')
        self.img = Image.fromarray(np.clip(base, 0, 255).astype(np.uint8), 'RGBA')
        self.glow = Image.fromarray(np.clip(glow, 0, 255).astype(np.uint8), 'RGBA')

    def even(self, tiles):
        """Simetria: o lado esquerdo vira o espelho do direito, e as pecas do meio, o espelho delas mesmas. Fica de fora o que so existe de um lado e os desenhos com sentido (listras, reflexo, mostrador)."""
        SWAP = {'west': 'east', 'east': 'west'}; names = lambda c, f: [d if isinstance(d, str) else d[0] for d in ([c['faces'].get(f)] if isinstance(c['faces'].get(f), (str, tuple)) else c['faces'].get(f) or [])]
        def copy(to, src, only=None): # cada pixel de to busca em src o que fica a mesma distancia do meio visivel, do outro lado
            t, s = tiles[to], tiles[src]; (h, w), (sh, sw) = t[2].shape, s[2].shape; xs = np.arange(w); ys = np.arange(h); ys = np.where(ys < h/2, np.minimum(ys, sh-1), np.maximum(ys+sh-h, 0)); at = np.clip(np.round(s[3]+t[3]-1-xs).astype(int), 0, sw-1)
            pick = xs >= 0 if only is None else (xs+.5-t[3])*only > .01; new = [a[ys][:, at] for a in s[:3]]
            for k in range(3): v = t[k].copy(); v[:, pick] = new[k][:, pick]; t[k] = v
        def alike(a, b): return a['mat'] == b['mat'] and abs(a['o'][0]+b['o'][0]+b['s'][0]) < .1 and all(abs(a['o'][k]-b['o'][k]) < .1 for k in (1, 2)) and all(abs(a['s'][k]-b['s'][k]) < .1 for k in range(3))
        def side(p):
            while p:
                if p.name.startswith(('right', 'left')): return p.name[0]
                p = self.parts.get(p.parent)
        def axis(p): # a parte esta no eixo do corpo?
            while p:
                if p.pivot[0] or p.rot[1] or p.rot[2]: return False
                p = self.parts.get(p.parent)
            return True
        FACES = ('top', 'bottom', 'west', 'east', 'north', 'south'); done = set()
        for p in self.parts.values():
            q = self.parts.get(p.name.replace('left', 'right', 1)) if p.name.startswith('left') else None if side(p) else p
            if q is None or q is p and not axis(p): continue
            for i, c in enumerate(p.cubes):
                j = next((j for j, d in enumerate(q.cubes) if alike(c, d) and (q is not p or j <= i)), None)
                if j is None: continue
                d = q.cubes[j]
                for f in FACES:
                    g = SWAP.get(f, f)
                    if (c['faces'].get(f) or None) != (d['faces'].get(g) or None) or {'hazard', 'glass', 'gauge'} & set(names(c, f)): continue
                    if q is p and j == i: # peca do meio
                        if f == 'east': copy((p.name, i, f), (p.name, i, 'west'))
                        elif f != 'west':
                            copy((p.name, i, f), (p.name, i, f), 1); t = tiles[p.name, i, f]
                            for e in c['faces'].get(f) if isinstance(c['faces'].get(f), list) else [c['faces'].get(f)]:
                                if e and e[0] == 'mark': self.z = t[2]; h, w = t[2].shape; yy, xx = np.mgrid[0:h, 0:w]; self.d_mark(t[0], t[1], w, h, xx, yy, *e[1:]) # a marca e de um lado so, de proposito
                    else: copy((p.name, i, f), (q.name, j, g))
    def scale(self, k=3):
        """Refaz em k vezes a resolucao os materiais de escamas; o resto da folha so e ampliado, sem mudar um pixel."""
        up = lambda i: i.resize((i.width*k, i.height*k), Image.NEAREST); base = self.img; self.img, self.glow = up(base), up(self.glow); self.layers = {n: up(i) if n in ('base', 'c') else i for n, i in self.layers.items()} # as camadas de cor nao tem escamas
        for p in self.parts.values():
            for c in p.cubes:
                m = self.mats[c['mat']]
                if not m.scales: continue
                u, v = c['uv']; w, h, d = c['s']; q = S*k
                for face, (fx, fy, fw, fh) in dict(top=(u+d, v, w, d), bottom=(u+d+w, v, w, d), west=(u, v+d, d, h), north=(u+d, v+d, w, h), east=(u+d+w, v+d, d, h), south=(u+d+w+d, v+d, w, h)).items():
                    x0, y0, x1, y1 = int(math.floor(fx*q)), int(math.floor(fy*q)), int(math.ceil((fx+fw)*q)), int(math.ceil((fy+fh)*q))
                    if x1 <= x0 or y1 <= y0: continue
                    t = scales(x1-x0, y1-y0, *m.scales); t = t*{'top': 1.1, 'bottom': .7}.get(face, 1); im = Image.fromarray(np.clip(np.dstack([t, np.full(t.shape[:2], 255.)]), 0, 255).astype(np.uint8), 'RGBA'); self.img.paste(im, (x0, y0))
                    if self.layers:
                        self.layers['base'].paste(im, (x0, y0)); g = np.clip(204*(t.mean(-1)/max(1, np.median(t.mean(-1))))**.8, 34, 255); self.layers['c'].paste(Image.fromarray(np.dstack([g, g, g, np.full(g.shape, 255.)]).astype(np.uint8), 'RGBA'), (x0, y0))

    def face(self, m, w, h, face, deco, rng, nrng):
        t = np.zeros((h, w, 4), np.float32); t[..., 3] = 255
        g = np.zeros((h, w, 4), np.float32)
        yy, xx = np.mgrid[0:h, 0:w]
        shade = {'top': 14, 'bottom': -26, 'north': 4, 'south': -8}.get(face, -4)
        grad = (0.5 - yy/max(1, h-1))*18 if face not in ('top', 'bottom') else 0
        n = nrng.normal(0, m.noise, (h, w)); streak = nrng.normal(0, m.noise*.5, (1, w))
        for i in range(3): t[..., i] = m.rgb[i] + shade + grad + n + streak
        if m.rough:   # manchas de ferrugem / desgaste
            for _ in range(int(w*h/260*m.rough)+1):
                cx, cy, r = rng.uniform(0, w), rng.uniform(0, h), rng.uniform(1, 4.5)
                k = np.clip(1-((xx-cx)**2+(yy-cy)**2)/r**2, 0, 1)*.6
                for i, col in enumerate((112, 62, 36)): t[..., i] = t[..., i]*(1-k)+col*k
        if m.glow:
            for i in range(3): t[..., i] = m.glow[i]*.2; g[..., i] = m.glow[i]*.9
            g[..., 3] = 255
        elif w > 3 and h > 3:
            b = m.bevel
            t[0, :, :3] += b; t[:, 0, :3] += b*.6; t[-1, :, :3] -= b; t[:, -1, :3] -= b*.7
            if m.panels and w > 9 and h > 9:   # recortes de blindagem com parafusos e desgaste nas quinas
                px, py = rng.randint(3, w-4), rng.randint(3, h-4); d = b*1.5
                if rng.random() < .5:
                    t[py, 1:px, :3] -= d; t[min(py+1, h-1), 1:px, :3] += b*.5; t[py:-1, px, :3] -= d
                else:
                    t[py, px:-1, :3] -= d; t[min(py+1, h-1), px:-1, :3] += b*.5; t[1:py, px, :3] -= d
                for bx, by in ((2, 2), (w-3, h-3)): t[by, bx, :3] -= d*1.3
                for _ in range(m.panels): ex = rng.randint(1, w-2); t[0, ex, :3] += b*1.4; t[-1, rng.randint(1, w-2), :3] += b
            elif self.inner if hasattr(self, 'inner') else w > 14 and h > 14:   # linha de painel interna
                t[3, 3:-3, :3] -= b*.8; t[-4, 3:-3, :3] -= b*.8; t[3:-3, 3, :3] -= b*.8; t[3:-3, -4, :3] -= b*.8
                t[4, 4:-4, :3] += b*.35
        for dname in ([deco] if isinstance(deco, (str, tuple)) else deco or []):
            args = () if isinstance(dname, str) else dname[1:]
            getattr(self, 'd_'+(dname if isinstance(dname, str) else dname[0]))(t, g, w, h, xx, yy, *args)
        return t, g

    # ---------- decoracoes ----------
    def balanced(self): return getattr(self, 'name', '') in EVEN
    def axis(self, w): return self.mid-.5 if self.balanced() else (w-1)/2 # a coluna do meio do que aparece
    def _put(self, t, mask, rgb, a=1.0):
        if tuple(rgb) in self.second: self.z[mask] = 2
        elif a > .85 and max(rgb)-min(rgb) > 60: self.z[mask] = 0 # detalhe colorido fixo
        for i in range(3): t[..., i] = np.where(mask, t[..., i]*(1-a)+rgb[i]*a, t[..., i])
    def _glow(self, t, g, mask, rgb):
        self.z[mask] = 0
        self._put(t, mask, [v*.2 for v in rgb])
        for i in range(3): g[..., i] = np.where(mask, rgb[i]*.9, g[..., i])
        g[..., 3] = np.where(mask, 255, g[..., 3])
    def d_rivets(self, t, g, w, h, xx, yy, step=9):
        for cx in np.linspace(4, w-5, max(2, w//step)):
            for cy in (3, h-4):
                r = (xx-cx)**2+(yy-cy)**2
                self._put(t, r < 2.6, (28, 24, 22), .55); self._put(t, (xx-cx+.5)**2+(yy-cy+.5)**2 < .9, (225, 205, 170), .6)
    def d_lining(self, t, g, w, h, xx, yy):  # forro acolchoado do lado de dentro
        for i, v in enumerate((58, 42, 32)): t[..., i] = v+(t[..., i]-t[..., i].mean())*.35
        a = ((xx+yy) % 10 == 0) | ((xx-yy) % 10 == 0); self._put(t, a, (24, 17, 14), .7)
    def d_bolts(self, t, g, w, h, xx, yy):
        for cx in (2, w-3):
            for cy in (2, h-3): self._put(t, (xx == cx) & (yy == cy), (24, 26, 32), .75); self._put(t, (xx == cx+1) & (yy == cy+1), (240, 244, 250), .35)
    def d_seam(self, t, g, w, h, xx, yy, pos=.5, vertical=False):
        if vertical and pos == .5 and self.balanced(): # no meio do que aparece da face: um ou dois pixels, o que ficar mais centrado, e sem brilho de um lado so
            c = getattr(self, 'mid', w/2); one, two = math.floor(c), round(c); a = (xx == one) if abs(one+.5-c) <= abs(two-c) else (xx == two-1) | (xx == two); self._put(t, a, (18, 20, 26), .6); return
        a = (xx == int(w*pos)) if vertical else (yy == int(h*pos)); b = (xx == int(w*pos)+1) if vertical else (yy == int(h*pos)+1)
        self._put(t, a, (18, 20, 26), .6); self._put(t, b, (255, 255, 255), .16)
    def d_mark(self, t, g, w, h, xx, yy, rgb, x=.7, y=.75):
        cx, cy = int(w*x), int(h*y)
        self._put(t, (yy == cy) & (xx >= cx) & (xx < cx+4), rgb, .9); self._put(t, (yy == cy+2) & (xx >= cx) & (xx < cx+2), rgb, .9)
    def d_glass(self, t, g, w, h, xx, yy, rgb):
        for i in range(3): t[..., i] = 12+rgb[i]*.16*(1-yy/max(1, h-1))
        self._put(t, (xx+yy*1.4 > w*.62) & (xx+yy*1.4 < w*.74), (120, 150, 175), .28)
        self._glow(t, g, (yy == h-3) & (xx > 1) & (xx < w-2), rgb)
    def d_grate(self, t, g, w, h, xx, yy, rgb=(255, 140, 40), step=5):
        inner = (xx > 1) & (xx < w-2) & (yy > 1) & (yy < h-2)
        self._put(t, inner, (18, 14, 12)); self._glow(t, g, inner & (xx % step >= 2), rgb)
    def d_slits(self, t, g, w, h, xx, yy, rgb, step=5):
        inner = (xx > 2) & (xx < w-3) & (yy > 1) & (yy < h-2)
        self._put(t, inner, (16, 18, 24)); self._glow(t, g, inner & (yy % step >= 3), rgb)
    def d_vents(self, t, g, w, h, xx, yy, step=4):
        inner = (xx > 2) & (xx < w-3) & (yy > 2) & (yy < h-3)
        self._put(t, inner & (yy % step < 2), (16, 17, 20), .8)
    def d_gauge(self, t, g, w, h, xx, yy):
        cx, cy, r = (w-1)/2, (h-1)/2, min(w, h)/2-1; q = np.hypot(xx-cx, yy-cy)
        self._put(t, q < r, (232, 222, 190)); self._put(t, (q < r) & (q > r-1.2), (70, 50, 24))
        self._put(t, (q < r-1.5) & (q > r-3) & (xx > cx+1), (190, 40, 30))
    def d_hazard(self, t, g, w, h, xx, yy):
        self._put(t, ((xx+yy)//4) % 2 == 0, (222, 170, 30), .85); self._put(t, ((xx+yy)//4) % 2 == 1, (30, 28, 26), .8)
    def d_bands(self, t, g, w, h, xx, yy, rgb=(176, 134, 62), step=12):
        self._put(t, yy % step < 3, rgb, .9); self._put(t, yy % step == 3, (30, 20, 14), .5)
    def d_line(self, t, g, w, h, xx, yy, rgb, pos=.5, th=2):
        self._glow(t, g, (np.abs(yy-h*pos) < th/2) & (xx > 1) & (xx < w-2), rgb)
    def d_vline(self, t, g, w, h, xx, yy, rgb, pos=.5, th=2):
        self._glow(t, g, (np.abs(xx-(self.axis(w) if pos == .5 and self.balanced() else w*pos)) < th/2+.01*self.balanced()) & (yy > 1) & (yy < h-2), rgb)
    def d_stripe(self, t, g, w, h, xx, yy, rgb, pos=.3, th=4):
        self._put(t, np.abs(yy-h*pos) < th/2, rgb, .92)
    def d_chevron(self, t, g, w, h, xx, yy, rgb, th=3):
        q = np.abs(yy-(h*.3+np.abs(xx-self.axis(w))*-.7+h*.35)); self._glow(t, g, (q < th/2) & (xx > 1) & (xx < w-2), rgb)
    def d_edge(self, t, g, w, h, xx, yy, rgb, th=2):
        self._put(t, (yy >= h-th) | (xx < th) | (xx >= w-th), rgb, .85)
    def d_hex(self, t, g, w, h, xx, yy, rgb, a=.5):
        s = 9.0; qx = np.mod(xx+(np.floor(yy/7.8) % 2)*s/2, s)-s/2; qy = np.mod(yy, 7.8)-3.9
        q = np.maximum(np.abs(qx), np.abs(qx)*.5+np.abs(qy)*.87); self._put(t, q > 3.9, rgb, a)
    def d_ygrid(self, t, g, w, h, xx, yy, rgb):
        cx = self.axis(w); a = (np.abs(xx-cx) < 1.6) & (yy > h*.45) & (yy < h*.95)
        b = (np.abs((h*.45-yy)-np.abs(xx-cx)*.75) < 1.7) & (yy > h*.04)
        self._glow(t, g, a | b, rgb)

    # ---------- verificacao ----------
    def fights(self, eps=.012):
        """Faces visiveis no mesmo plano e viradas para o mesmo lado: e isso que pisca no jogo (z-fighting)."""
        out = []; groups = {}
        for p in self.parts.values():
            off = np.zeros(3); q = p; key = p.name if self.split and p.parent is None else ''
            while q:
                if any(q.rot): key = p.name; break
                off += q.pivot; q = self.parts.get(q.parent)
            for c in p.cubes: groups.setdefault(key, []).append((p.name, np.array(c['o'], float)+(0 if key else off), np.array(c['s'], float), c))
        for cs in groups.values():
            for i, (n, o, s, c1) in enumerate(cs):
                for n2, o2, s2, c2 in cs[i+1:]:
                    for ax in range(3):
                        for hi in (0, 1):
                            if abs((o+s*hi)[ax]-(o2+s2*hi)[ax]) > eps: continue
                            a, b = [k for k in range(3) if k != ax]
                            lo = np.maximum(o, o2); up = np.minimum(o+s, o2+s2)
                            if up[a]-lo[a] < .06 or up[b]-lo[b] < .06: continue
                            seen = False
                            for fa in (.1, .5, .9):
                                for fb in (.1, .5, .9):
                                    q = np.zeros(3); q[a] = lo[a]+(up[a]-lo[a])*fa; q[b] = lo[b]+(up[b]-lo[b])*fb; q[ax] = (o+s*hi)[ax]+(.03 if hi else -.03)
                                    if not any((q > r).all() and (q < r+t).all() for _, r, t, _c in cs): seen = True
                            if seen: out.append((n, n2, 'xyz'[ax]+'-+'[hi], c2 if (s2 <= s).sum() >= 2 else c1, ax, hi, [round(float(v), 2) for v in o], [round(float(v), 2) for v in o2]))
        return out

    def settle(self):
        """Recua em centesimos a face menor de cada par coincidente, ate nao sobrar nenhum."""
        for k in range(40):
            f = self.fights()
            if not f: return k
            done = set()
            for _, _, _, c, ax, hi, *_ in f:
                if (id(c), ax, hi) in done or c['s'][ax] < .15: continue
                done.add((id(c), ax, hi)); d = .02+.004*(len(done) % 4); c['s'][ax] = round(c['s'][ax]-d, 3)
                if not hi: c['o'][ax] = round(c['o'][ax]+d, 3)
        return -1

    # ---------- exportacao ----------
    def export(self, res):
        self.settle()
        self.pack(); self.paint()
        if any(m.scales for m in self.mats.values()): self.scale()
        out = dict(texture=self.size, parts=[dict(name=p.name, parent=p.parent, pivot=p.pivot,
              rot=[math.radians(a) for a in p.rot],
              cubes=[dict(o=[round(v, 3) for v in c['o']], s=[round(v, 3) for v in c['s']], uv=c['uv']) for c in p.cubes]) for p in self.parts.values()])
        for sub in ('exo_models', 'textures/suit'): (res/sub).mkdir(parents=True, exist_ok=True)
        (res/'exo_models'/f'{self.name}.json').write_text(json.dumps(out, separators=(',', ':')))
        d = res/'textures/suit'
        if self.tints:
            self.layers['base'].save(d/f'{self.name}.png')
            for k in ('a', 'b', 'c', 'glow'): self.layers[k].save(d/f'{self.name}_{k}.png')
        else: self.img.save(d/f'{self.name}.png'); self.glow.save(d/f'{self.name}_glow.png')

    # ---------- renderizador ----------
    def matrix(self, name, pose):
        p = self.parts[name]; rx, ry, rz = [math.radians(a) for a in pose.get(name, p.rot)]
        cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
        R = np.array([[cz,-sz,0],[sz,cz,0],[0,0,1]])@np.array([[cy,0,sy],[0,1,0],[-sy,0,cy]])@np.array([[1,0,0],[0,cx,-sx],[0,sx,cx]])
        M = np.eye(4); M[:3, :3] = R; M[:3, 3] = p.pivot
        return M if p.parent is None else self.matrix(p.parent, pose)@M

    def render(self, size=520, yaw=30, pitch=12, only=None, pose={}, zoom=None, center=None):
        a, b = math.radians(yaw), math.radians(pitch)
        V = np.array([[1,0,0],[0,math.cos(b),math.sin(b)],[0,-math.sin(b),math.cos(b)]])@np.array([[math.cos(a),0,math.sin(a)],[0,1,0],[-math.sin(a),0,math.cos(a)]])
        tex = np.asarray(self.img, np.float32); gl = np.asarray(self.glow, np.float32)
        quads = []
        for p in self.parts.values():
            if only and not self.under(p.name, only): continue
            M = self.matrix(p.name, pose)
            for c in p.cubes:
                x, y, z = c['o']; w, h, d = c['s']; u, v = c['uv']; X, Y, Z = x+w, y+h, z+d
                F = [((x,y,Z),(X,y,Z),(X,y,z),(x,y,z),(u+d,v,w,d),(0,-1,0)), ((x,Y,z),(X,Y,z),(X,Y,Z),(x,Y,Z),(u+d+w,v,w,d),(0,1,0)),
                     ((x,y,Z),(x,y,z),(x,Y,z),(x,Y,Z),(u,v+d,d,h),(-1,0,0)), ((x,y,z),(X,y,z),(X,Y,z),(x,Y,z),(u+d,v+d,w,h),(0,0,-1)),
                     ((X,y,z),(X,y,Z),(X,Y,Z),(X,Y,z),(u+d+w,v+d,d,h),(1,0,0)), ((X,y,Z),(x,y,Z),(x,Y,Z),(X,Y,Z),(u+2*d+w,v+d,w,h),(0,0,1))]
                for f in F:
                    P = np.array([V@(M@np.array([*q, 1.]))[:3] for q in f[:4]]); nrm = V@(M[:3, :3]@np.array(f[5], float))
                    if nrm[2] < -1e-3: quads.append((P, f[4], nrm))
        if not quads: return Image.new('RGBA', (size, size))
        allp = np.concatenate([q[0] for q in quads]); lo, hi = allp.min(0), allp.max(0)
        k = zoom or size*.92/max(hi[0]-lo[0], hi[1]-lo[1]); c = center if center is not None else (lo+hi)/2
        out = np.zeros((size, size, 4), np.float32); zb = np.full((size, size), 1e9)
        L = np.array([-.35, -.75, -.6]); L /= np.linalg.norm(L); T = tex.shape[0]; Q = T/self.size
        for P, (u, v, w, h), nrm in quads:
            o = (P[0]-c)*k+size/2; e1 = (P[1]-P[0])*k; e2 = (P[3]-P[0])*k
            det = e1[0]*e2[1]-e1[1]*e2[0]
            if abs(det) < 1e-6: continue
            q = np.array([o, o+e1, o+e2, o+e1+e2]); x0, y0 = np.maximum(np.floor(q[:, :2].min(0)), 0).astype(int); x1, y1 = np.minimum(np.ceil(q[:, :2].max(0))+1, size).astype(int)
            if x1 <= x0 or y1 <= y0: continue
            yy, xx = np.mgrid[y0:y1, x0:x1]; dx, dy = xx+.5-o[0], yy+.5-o[1]
            s = (dx*e2[1]-dy*e2[0])/det; t = (dy*e1[0]-dx*e1[1])/det
            z = o[2]+s*e1[2]+t*e2[2]; m = (s >= 0) & (s <= 1) & (t >= 0) & (t <= 1) & (z < zb[y0:y1, x0:x1])
            if not m.any(): continue
            tx = np.clip(((u+s*w)*Q).astype(int), 0, T-1); ty = np.clip(((v+t*h)*Q).astype(int), 0, T-1)
            li = .5+.6*max(0, float(nrm@L)); col = tex[ty, tx].copy(); col[..., :3] *= li
            ga = gl[ty, tx]; gm = ga[..., 3] > 0; col[gm] = ga[gm]
            out[y0:y1, x0:x1][m] = col[m]; zb[y0:y1, x0:x1][m] = z[m]
        return Image.fromarray(np.clip(out, 0, 255).astype(np.uint8), 'RGBA')

    def under(self, name, roots):
        while name:
            if name in roots: return True
            name = self.parts[name].parent
        return False

SLOTS = dict(helmet=['head'], chestplate=['chest', 'right_arm', 'left_arm'],
             leggings=['waist', 'right_thigh', 'left_thigh'], boots=['right_boot', 'left_boot'])
