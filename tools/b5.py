"""Atualizacao discreta da 1.1: blindagem contra as armas do TaCZ, exocabo do Ender IO e XNet."""
import extra
from b3 import edit
from PIL import Image, ImageDraw
import numpy as np
X = 'exoarmors:'; TE, TD = (70, 214, 196), (36, 132, 124)
def load(g):
    extra.GUIDE['armor'] = ('Blindagem', 'Bullet armor', '''Com o Timeless and Classics Zero, a armadura completa e com energia para as balas conforme o calibre.
- MK1: calibres baixos, como 9 mm e .45 ACP.
- MK2: até o 5,56.
- MK3: até o .45-70.
- MK4: qualquer bala. Só foguetes de RPG e a .50 BMG perfurante ferem, e com dano reduzido.
Acima do limite, a blindagem só diminui o dano: quanto maior o calibre, mais ele passa.
- Uma .50 BMG é perfurante com a munição encamisada (FMJ) na arma.
- Parar uma bala gasta energia. Sem carga, não há blindagem.
- Com o escudo ou a cúpula erguidos, quem segura os tiros são eles.
Com uma arma na mão, as teclas que os dois mods dividem ficam com ela: por padrão, [{0}], [{1}], [{2}] e [{3}]. Troque-as em Controles para usar tudo junto.''', '''With Timeless and Classics Zero, a full suit with power stops bullets by caliber.
- MK1: low calibers, such as 9 mm and .45 ACP.
- MK2: up to 5.56.
- MK3: up to .45-70.
- MK4: any bullet. Only RPG rockets and armor-piercing .50 BMG hurt, with reduced damage.
Past that limit the armor only lowers the damage: the bigger the caliber, the more gets through.
- A .50 BMG is armor-piercing with Full Metal Jacket ammo fitted to the gun.
- Stopping a bullet uses power. No charge, no bullet armor.
- With the shield or the dome up, they take the shots instead.
With a gun in hand, keys shared by both mods go to the gun: by default [{0}], [{1}], [{2}] and [{3}]. Change them in Controls to use everything at once.''')
    edit('network', ('num cabo do Applied Energistics 2 ou do Refined Storage:', 'num cabo do Applied Energistics 2, do Refined Storage ou do XNet:'), ('on an Applied Energistics 2 or Refined Storage cable:', 'on an Applied Energistics 2, Refined Storage or XNet cable:'),
        ('- Use o acoplador de novo no cabo para retirar.', '- Use o acoplador de novo no cabo para retirar.\n- No XNet, os dois cabos precisam ter a mesma cor e estar ligados a um controlador.\nCom o Ender IO existe o Exoconduto: faz tudo o que o Cabo Exo faz e divide o bloco com os outros condutos. Na tela dele, Extrair traz energia do bloco ao lado e Inserir envia o que sobrar.'),
        ('- Use a coupler on the cable again to take it back.', '- Use a coupler on the cable again to take it back.\n- With XNet, both cables must share a color and be connected to a controller.\nWith Ender IO there is the Exo Conduit: it does everything Exo Cable does and shares its block with other conduits. On its screen, Extract brings power in from the block next to it and Insert sends out what is left over.'))
    edit('compat', ('- Ad Astra: módulos espaciais.', '- Ender IO: o Exoconduto leva a rede das docas junto dos outros condutos.\n- XNet: energia e itens chegam às docas e à bancada, e o Acoplador de Rede funciona nos cabos dele.\n- Timeless and Classics Zero: blindagem conforme o calibre.\n- Ad Astra: módulos espaciais.'), ('- Ad Astra: space modules.', '- Ender IO: the Exo Conduit carries the dock network alongside other conduits.\n- XNet: power and items reach docks and the bench, and the Network Coupler works on its cables.\n- Timeless and Classics Zero: bullet armor by caliber.\n- Ad Astra: space modules.'))
    a, b = extra.JEI['coupler']; f = lambda s, o, n: s.replace(o, n) if o in s else 1/0
    extra.JEI['coupler'] = (f(a, 'Applied Energistics 2 ou do Refined Storage', 'Applied Energistics 2, do Refined Storage ou do XNet'), f(b, 'Applied Energistics 2 or Refined Storage', 'Applied Energistics 2, Refined Storage or XNet'))
def conduit(g):
    """64x64 no molde do Ender IO: a coluna da esquerda e o braco (os 6 primeiros pixels sao a boca), e o canto de baixo a direita e o miolo."""
    im = Image.new('RGBA', (64, 64), (255, 255, 255, 255)); d = ImageDraw.Draw(im)
    d.rectangle((0, 0, 15, 51), fill=(46, 50, 58)); d.rectangle((0, 0, 15, 5), fill=(30, 33, 40)); d.rectangle((0, 4, 15, 5), fill=(150, 157, 166))
    for x in (0, 1, 14, 15): d.line((x, 6, x, 51), fill=(72, 79, 91) if x in (1, 14) else (58, 63, 73))
    d.rectangle((6, 6, 9, 51), fill=TD); d.rectangle((7, 6, 8, 51), fill=TE)
    for y in (12, 26, 40): d.rectangle((3, y, 12, y+3), fill=(30, 33, 40)); d.line((3, y, 12, y), fill=(86, 91, 101))
    d.rectangle((40, 40, 63, 63), fill=(86, 91, 101)); d.rectangle((40, 40, 63, 63), outline=(116, 122, 134)); d.rectangle((45, 45, 58, 58), fill=(30, 33, 40)); d.rectangle((48, 48, 55, 55), fill=TD); d.rectangle((49, 49, 54, 54), fill=TE)
    a = np.asarray(im).astype(int).copy(); a[..., :3] += np.random.default_rng(5).normal(0, 3, (64, 64))[..., None].astype(int); a[:, 16:40] = 255; a[52:, :40] = 255; a[:40, 16:] = 255
    p = g['A']/'textures/block/conduit/exo.png'; p.parent.mkdir(parents=True, exist_ok=True); Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA').save(p)
    im = Image.new('RGBA', (24, 24), (38, 38, 40, 255)); d = ImageDraw.Draw(im); d.rectangle((3, 3, 20, 20), fill=(46, 50, 58)); d.rectangle((4, 4, 19, 19), outline=TD)
    for q in ((1, 1), (21, 1), (1, 21), (21, 21)): d.rectangle((*q, q[0]+1, q[1]+1), fill=TE)
    d.line((8, 11, 15, 11), fill=TE, width=2); d.rectangle((6, 9, 8, 14), fill=(150, 157, 166)); d.rectangle((15, 9, 17, 14), fill=(150, 157, 166)); d.rectangle((10, 9, 13, 14), fill=TE)
    p = g['A']/'textures/gui/sprites/conduit_icon/exo.png'; p.parent.mkdir(parents=True, exist_ok=True); im.save(p)
def files(g):
    w, D = g['w'], g['D']; only = {'neoforge:conditions': [{'type': X+'ender_conduit'}]}; conduit(g)
    w(D/'exoarmors/enderio/conduit/exo.json', {**only, 'type': X+'exo', 'description': {'translate': 'conduit.exoarmors.exo'}, 'texture': X+'block/conduit/exo'})
    r = g['shaped'](['BBB', 'CCC', 'BBB'], dict(B='enderio:conduit_binder', C=X+'exo_cable'), 'enderio:conduit', 3); r['result']['components'] = {'enderio:conduit': X+'exo'}; w(D/'exoarmors/recipe/compat/enderio_conduit.json', {**only, **r})
    p = D/'exoarmors/tags/block/linkable_cables.json'; import json; t = json.loads(p.read_text(encoding='utf-8')); t['values'] += [{'id': f'xnet:{i}', 'required': False} for i in ('netcable', 'connector', 'advanced_connector')]; w(p, t)
def lang(t):
    t('conduit.exoarmors.exo', 'Exoconduto', 'Exo Conduit')
    t('tooltip.exoarmors.exo_conduit.0', 'Liga a bancada às docas e leva até %s FE/t', 'Links the bench to docks and carries up to %s FE/t'); t('tooltip.exoarmors.exo_conduit.1', 'Também conversa com o Cabo Exo', 'Also connects to Exo Cable')
    t('tooltip.exoarmors.bulletproof', 'À prova de balas até o calibre %s', 'Bulletproof up to %s')
    t('gui.exoarmors.conduit.channel', 'Canal de redstone', 'Redstone channel'); t('gui.exoarmors.conduit.redstone', 'Modo de redstone', 'Redstone mode')
    for k, a, b in (('bulletproof', 'Blindagem contra balas', 'Bullet armor'), ('caliberForce', 'Força dos calibres', 'Caliber force'), ('bulletLimit', 'Limite da blindagem', 'Bullet armor limit'), ('gunKeysFirst', 'Teclas divididas ficam com a arma', 'Shared keys go to the gun')): t('exoarmors.configuration.'+k, a, b)
