"""Planos que brigam no modelo aberto ja com as portas giradas. Fechadas, elas escondem o corte uma da outra, e a conferencia comum nao ve nada.
Uso: python tools/openfights.py [mk15_open]"""
import json, sys
from pathlib import Path
import numpy as np
R = Path(__file__).parent.parent/'src/main/resources/assets/exoarmors/exo_models'
def ry(a): c, s = np.cos(a), np.sin(a); return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
def rx(a): c, s = np.cos(a), np.sin(a); return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
def faces(parts, mole, o):
    """Os mesmos angulos do RackModel. parts: nome -> (pivo, cubos)."""
    out = []; turn, away = (1.7, 3.4) if mole else (1.35, 2.6)
    for n, (pv, cubes) in parts.items():
        pv = np.array(pv, float); M = np.eye(3); arm = 'gauntlet' in n
        if n == 'head': M = rx(-1.15*o); pv = pv+[0, -1.5*o, 0]
        elif n[-2:] in ('_l', '_r'): M = ry((-1 if n[-1] == 'l' else 1)*o*(turn if arm else 1.2 if 'thigh' in n or 'boot' in n else 1.75))
        elif n[-2:] != '_b': continue
        if arm: pv = pv+[(-1 if n.startswith('right') else 1)*o*away, 0, 0]
        for c in cubes:
            q0, s = np.array(c['o'], float), np.array(c['s'], float)
            for ax in range(3):
                for hi in (0, 1):
                    a, b = [q for q in range(3) if q != ax]; q = q0.copy(); q[ax] += s[ax]*hi; nn = np.zeros(3); nn[ax] = 1 if hi else -1
                    ua, ub = np.zeros(3), np.zeros(3); ua[a] = s[a]; ub[b] = s[b]; out.append((n, c, ax, hi, M@q+pv, M@ua, M@ub, M@nn))
    return out
def clash(F, near=.035, ang=.9995):
    N = np.array([f[7] for f in F]); D = np.array([f[4]@f[7] for f in F]); t = np.linspace(.03, .97, 9); bad = []
    for i, (n, c, ax, hi, q, ua, ub, nn) in enumerate(F):
        for j in np.nonzero((N[i+1:]@nn > ang)&(abs(D[i+1:]-D[i]) < .6))[0]+i+1:
            n2, c2, ax2, hi2, q2, va, vb, m2 = F[j]
            if c is c2: continue
            P = q+t[:, None, None]*ua+t[None, :, None]*ub-q2; d = P@m2; u = (P@va)/(va@va+1e-9); v = (P@vb)/(vb@vb+1e-9); hit = (abs(d) < near)&(u > 0)&(u < 1)&(v > 0)&(v < 1); area = hit.mean()*np.linalg.norm(ua)*np.linalg.norm(ub)
            if area > .02: bad.append((round(float(area), 2), n, c, ax, hi, n2, c2, ax2, hi2))
    return sorted(bad, key=lambda b: -b[0])
def of(m): return {p.name: (p.pivot, p.cubes) for p in m.parts.values()}
def settle(m, mole):
    """Recua em centesimos a face do cubo menor de cada par, com as portas fechadas e abertas, ate nao sobrar nenhum."""
    for k in range(40):
        bad = clash(faces(of(m), mole, 1.))+clash(faces(of(m), mole, 0.)); done = set()
        if not bad: return k
        for _, n, c, ax, hi, n2, c2, ax2, hi2 in bad:
            if np.prod(c2['s']) < np.prod(c['s']): c, ax, hi = c2, ax2, hi2
            if (id(c), ax, hi) in done or c['s'][ax] < .2: c, ax, hi = (c2, ax2, hi2) if c is not c2 else (c, ax, hi)
            if (id(c), ax, hi) in done or c['s'][ax] < .2: continue
            done.add((id(c), ax, hi)); d = .04+.011*(len(done) % 5); c['s'][ax] = round(c['s'][ax]-d, 3)
            if not hi: c['o'][ax] = round(c['o'][ax]+d, 3)
    return -len(bad)
if __name__ == '__main__':
    for n in sys.argv[1:] or ['mk1_open', 'mk15_open']:
        m = {p['name']: (p['pivot'], p['cubes']) for p in json.loads((R/f'{n}.json').read_text())['parts']}
        for o in (0., 1.): b = clash(faces(m, n.startswith('mk15'), o), .015); print(n, 'aberta' if o else 'fechada', len(b)); [print('  ', x[0], x[1], x[2]['o'], x[5], x[6]['o']) for x in b[:8]]
