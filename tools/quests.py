"""Capitulo de exemplo do FTB Quests e as tabelas de conquistas do guia de modpacks, tirados das conquistas do mod. Uso: python tools/quests.py"""
import glob, hashlib, io, json, os
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__))); A = ROOT+'/src/main/resources/'
T = {os.path.basename(f)[:-5]: json.load(open(f, encoding='utf-8')) for f in glob.glob(A+'data/exoarmors/advancement/*.json')}
T = {k: v for k, v in T.items() if not v['display'].get('hidden')}  # as secretas continuam secretas
up = lambda k: T[k].get('parent', ':').split(':')[1]
kids = lambda k: sorted((c for c in T if up(c) == k), key=lambda c: (weight(c), c))
def weight(k): return 1+sum(weight(c) for c in T if up(c) == k)
def ident(s): return '0E0A'+hashlib.md5(('exoarmors/'+s).encode()).hexdigest()[:12].upper()

def layout():
    """Arvore da esquerda para a direita: o ramo principal segue reto e os outros se encaixam acima e abaixo, o mais perto que der."""
    def place(k):
        at, lo, hi = {k: (0, 0)}, {0: 0}, {0: 0}
        for i, c in enumerate(reversed(kids(k))):
            a, l, h = place(c)
            if i == 0: off = 0
            elif i % 2: off = max([hi[d+1]-l[d]+1 for d in l if d+1 in hi])
            else: off = min([lo[d+1]-h[d]-1 for d in h if d+1 in lo])
            for n, (d, y) in a.items(): at[n] = (d+1, y+off)
            for d in l: lo[d+1] = min(lo.get(d+1, 1e9), l[d]+off); hi[d+1] = max(hi.get(d+1, -1e9), h[d]+off)
        return at, lo, hi
    return place('root')[0]

def chapter():
    at = layout(); o = ['{', '\tdefault_hide_dependency_lines: false', '\tdefault_quest_shape: ""', '\tfilename: "exoarmors"', '\tgroup: ""', '\ticon: { id: "exoarmors:mk2_helmet" }', f'\tid: "{ident("chapter")}"', '\torder_index: 0', '\tquest_links: [ ]', '\tquests: [']
    for k in sorted(T, key=lambda k: at[k]):
        f = T[k]['display'].get('frame', 'task'); x, y = at[k][0]*1.5, at[k][1]*1.25; o.append('\t\t{')
        if k != 'root': o.append(f'\t\t\tdependencies: ["{ident(up(k))}"]')
        o.append(f'\t\t\tid: "{ident(k)}"')
        if f != 'task': o += [f'\t\t\tshape: "{"gear" if f == "challenge" else "hexagon"}"', '\t\t\tsize: 1.25d']
        o += [f'\t\t\trewards: [{{ id: "{ident(k+"/xp")}", type: "xp", xp: {dict(task=25, goal=75, challenge=200)[f]} }}]', f'\t\t\ttasks: [{{ advancement: "exoarmors:{k}", criterion: "", id: "{ident(k+"/task")}", type: "advancement" }}]', f'\t\t\tx: {x}d', f'\t\t\ty: {y}d', '\t\t}']
    return '\n'.join(o+['\t]', '}', ''])

def table(lang, head):
    L = json.load(open(A+f'assets/exoarmors/lang/{lang}.json', encoding='utf-8')); o = [f'| {head[0]} | {head[1]} | {head[2]} |', '|---|---|---|']
    def walk(k):
        o.append(f'| `exoarmors:{k}` | {L[f"advancements.exoarmors.{k}"]} | {L[f"advancements.exoarmors.{k}.desc"]} |')
        for c in kids(k): walk(c)
    walk('root'); return '\n'.join(o)

def inject(path, text):
    a, b = '<!-- conquistas -->', '<!-- /conquistas -->'
    if not os.path.exists(path): return
    s = io.open(path, encoding='utf-8').read(); i, j = s.index(a)+len(a), s.index(b); io.open(path, 'w', encoding='utf-8', newline='\n').write(s[:i]+'\n'+text+'\n'+s[j:])

if __name__ == '__main__':
    io.open(ROOT+'/pack-exemplo/config/ftbquests/quests/chapters/exoarmors.snbt', 'w', encoding='utf-8', newline='\n').write(chapter())
    inject(ROOT+'/MODPACKS.md', table('en_us', ('Advancement', 'Name', 'How to earn it'))); inject(ROOT+'/MODPACKS.pt-BR.md', table('pt_br', ('Conquista', 'Nome', 'Como ganhar')))
    print(len(T), 'conquistas,', ident('chapter'))
