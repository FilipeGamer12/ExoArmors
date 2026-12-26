"""Espanhol, frances e russo. idiomas.json guarda {texto em ingles: [espanhol, frances, russo]}: um texto novo ou mudado fica em ingles ate ganhar traducao aqui.
Quando uma palavra inglesa tem dois sentidos ("Back" e costas e voltar), "key:<chave>" vale so para aquela chave."""
import json, re
from pathlib import Path
CODES = ('es_es', 'fr_fr', 'ru_ru')
# o jogo nao aproveita um espanhol para outro: cada variante precisa do seu arquivo
SAME = {'es_mx': 'es_es', 'es_ar': 'es_es', 'es_cl': 'es_es', 'es_ec': 'es_es', 'es_uy': 'es_es', 'es_ve': 'es_es', 'fr_ca': 'fr_fr'}
def marks(s): return sorted(re.findall(r'%(?:\d\$)?s|%%|\{\d\}', s)), s.count('\n')
def build(en):
    """en: {chave: texto em ingles}. Devolve {codigo: {chave: texto}} e o que falta traduzir."""
    table = json.loads((Path(__file__).parent/'idiomas.json').read_text(encoding='utf-8')); own = {k[4:]: table.pop(k) for k in list(table) if k.startswith('key:')}; out = {};
    lost = [k for k in own if k not in en]
    if lost: raise SystemExit(f'traducao para chave que nao existe: {lost}')
    miss = sorted({v for v in en.values() if v not in table})
    for v in set(en.values()) & set(table):
        for c, t in zip(CODES, table[v]):
            if marks(v) != marks(t): raise SystemExit(f'{c}: marcadores diferentes em {t[:80]!r}')
    for i, c in enumerate(CODES): out[c] = {k: own.get(k, table[v])[i] for k, v in en.items() if v in table}
    for c, base in SAME.items(): out[c] = out[base]
    return out, miss
