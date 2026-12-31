"""Marca, nos modelos ja exportados, as faces que nenhuma camera ve: as que ficam inteiras dentro de outra caixa opaca da mesma peca. O jogo deixa de mandar essas faces; a imagem nao muda.
Rodar depois de qualquer exportacao de modelo: python tools/slim.py"""
import json, sys
from pathlib import Path
import numpy as np
from PIL import Image
A = Path(__file__).parent.parent/'src/main/resources/assets/exoarmors'; SIDES = ('down', 'up', 'west', 'north', 'east', 'south')
def solid(n, size):
    """Alfa da folha, contando as camadas de pintura que cobrem os buracos da base. Nulo se falta a folha."""
    f = A/f'textures/suit/{n}.png'
    if not f.exists(): return None
    a = np.asarray(Image.open(f).convert('RGBA'))[..., 3]
    for k in 'ab':
        g = A/f'textures/suit/{n}_{k}.png'
        if g.exists(): b = np.asarray(Image.open(g).convert('RGBA'))[..., 3]; a = np.maximum(a, b) if b.shape == a.shape else a
    return a, a.shape[0]/size
def rects(c): u, v = c['uv']; w, h, d = c['s']; return dict(down=(u+d, v, w, d), up=(u+d+w, v, w, d), west=(u, v+d, d, h), north=(u+d, v+d, w, h), east=(u+d+w, v+d, d, h), south=(u+d+w+d, v+d, w, h))
def opaque(c, tex):
    a, k = tex
    for u, v, w, h in rects(c).values():
        t = a[int(v*k):max(int(v*k)+1, int(np.ceil((v+h)*k))), int(u*k):max(int(u*k)+1, int(np.ceil((u+w)*k)))]
        if t.size == 0 or t.min() < 250: return False
    return True
def run(f):
    o = json.loads(f.read_text(encoding='utf-8'))
    if not isinstance(o.get('parts'), list): return 0, 0
    tex = solid(f.stem, o['texture']); all = gone = 0
    for p in o['parts']:
        cs = p['cubes']; big = [np.array([c['o'], np.add(c['o'], c['s'])], float) for c in cs]; ok = [tex is not None and opaque(c, tex) for c in cs]
        for i, c in enumerate(cs):
            c.pop('hide', None); lo, hi = big[i]; hide = 0
            for n, s in enumerate(SIDES):
                ax = (1, 1, 0, 2, 0, 2)[n]; top = n in (1, 4, 5); at = (hi if top else lo)[ax]; o2 = [k for k in range(3) if k != ax]; all += 1
                if any(ok[j] and j != i and big[j][0][ax] < at-.004 and big[j][1][ax] > at+.004 and all_in(big[j], lo, hi, o2) for j in range(len(cs))): hide |= 1 << n; gone += 1
            if hide: c['hide'] = hide
    if '--dry' not in sys.argv: f.write_text(json.dumps(o, separators=(',', ':')), encoding='utf-8')
    return all, gone
def all_in(b, lo, hi, ax): return all(b[0][k] <= lo[k]+.001 and b[1][k] >= hi[k]-.001 for k in ax)
if __name__ == '__main__':
    T = [0, 0]
    for f in sorted((A/'exo_models').glob('*.json')): a, g = run(f); T[0] += a; T[1] += g; print(f'{f.stem:14s} {a:5d} faces, {g:4d} escondidas') if a else None
    print('total', T)
