"""Recursos do addon de exemplo (addon-exemplo): modelo e texturas do Falcao, icones, textos, receitas e pesquisas."""
import json, sys
from pathlib import Path
from PIL import Image, ImageDraw
import suits, gen_data as G
R = Path(__file__).parent.parent/'addon-exemplo/src/main/resources'; NS = 'exofalcao'; A, D = R/'assets'/NS, R/'data'/NS
def w(p, o): p.parent.mkdir(parents=True, exist_ok=True); p.write_text(json.dumps(o, indent=1, ensure_ascii=False), encoding='utf-8')
def main():
    m = suits.mk2(); m.name = 'falcon'
    h = m['head'] # crista baixa e duas lascas laterais; ombreiras com aletas
    h.box(-.55, -9.6, -1.2, 1.1, 1.1, 5.2, 'cobalt').box(-4.75, -6.6, .6, .5, 1.1, 3.9, 'cobalt').box(4.25, -6.6, .6, .5, 1.1, 3.9, 'cobalt')
    m['right_pauldron'].box(-2.95, -1.35, -1.1, .5, 2.2, 3.6, 'grey'); m['left_pauldron'].box(2.45, -1.35, -1.1, .5, 2.2, 3.6, 'grey')
    m.export(A); bad = list(m.fights()); print('coincidentes', len(bad), bad[:3])
    pal = ((0x3A, 0x40, 0x48), (0xD9, 0x77, 0x2B), (0xFF, 0xC9, 0x4A)) # as cores do Paint do addon
    def painted():
        out = m.layers['base'].copy()
        for k, c in zip(('a', 'b', 'glow'), pal):
            t = m.layers[k].convert('RGBA'); px = Image.merge('RGBA', [t.getchannel(i).point(lambda v, q=c[i]: min(255, v*q*(4 if k == 'glow' else 5)//(255*4))) for i in range(3)]+[t.getchannel('A')]); out.alpha_composite(px)
        return out
    m.img = painted(); m.glow = Image.new('RGBA', m.img.size)
    (A/'textures/item').mkdir(parents=True, exist_ok=True)
    for piece, roots in suits.SLOTS.items(): m.render(256, -28, 14, only=roots).resize((64, 64), Image.LANCZOS).save(A/f'textures/item/falcon_{piece}.png'); w(A/f'models/item/falcon_{piece}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/falcon_{piece}'}})
    sheet = Image.new('RGBA', (1000, 520), (92, 104, 118, 255)); sheet.alpha_composite(m.render(500, -28, 10), (0, 10)); sheet.alpha_composite(m.render(500, 152, 10), (500, 10)); sheet.save(Path(sys.argv[1])/'falcon.png')
    def icon(n, f):
        im = Image.new('RGBA', (32, 32)); f(ImageDraw.Draw(im)); im.resize((64, 64), Image.NEAREST).save(A/f'textures/item/{n}.png'); w(A/f'models/item/{n}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{n}'}})
    icon('aero_alloy', lambda d: (d.polygon([(3, 20), (12, 9), (29, 9), (20, 20)], fill=(200, 208, 216)), d.polygon([(3, 20), (20, 20), (20, 25), (3, 25)], fill=(140, 148, 158)), d.polygon([(20, 20), (29, 9), (29, 14), (20, 25)], fill=(104, 110, 122)), d.line((10, 13, 24, 13), fill=(255, 179, 56)), d.line((7, 17, 21, 17), fill=(255, 179, 56))))
    chip = lambda c, art: lambda d: (d.rectangle((5, 5, 26, 24), fill=(52, 57, 68)), d.rectangle((8, 7, 23, 21), fill=(20, 24, 32)), [d.rectangle((x, 25, x+1, 28), fill=(214, 178, 84)) for x in range(7, 26, 4)], art(d, c))
    icon('module_reach', chip((255, 179, 56), lambda d, c: (d.line((10, 14, 21, 14), fill=c), d.line((18, 11, 21, 14), fill=c), d.line((18, 17, 21, 14), fill=c), d.line((10, 11, 10, 17), fill=c))))
    icon('module_self_repair', chip((124, 224, 160), lambda d, c: (d.arc((10, 8, 21, 19), 40, 320, fill=c), d.line((20, 9, 20, 12), fill=c), d.line((17, 12, 20, 12), fill=c), d.rectangle((15, 13, 16, 14), fill=c))))
    # desenho da pesquisa na tela da Bancada Exo: branco sobre transparente
    im = Image.new('L', (192, 192)); d = ImageDraw.Draw(im); pts = [(96, 30), (182, 74), (124, 92), (108, 160), (96, 130), (84, 160), (68, 92), (10, 74), (96, 30)]; d.line(pts, fill=255, width=8, joint='curve'); d.line([(96, 30), (96, 130)], fill=140, width=6)
    al = im.resize((48, 48), Image.LANCZOS); (A/'textures/gui/research').mkdir(parents=True, exist_ok=True); Image.merge('RGBA', [Image.new('L', (48, 48), 255)]*3+[al]).save(A/'textures/gui/research/falcon_frame.png')
    X = 'exoarmors:'; it = lambda i, n: ({'tag': i[1:]} if i[0] == '#' else {'item': i}) | {'count': n}
    w(D/'exoarmors/research/falcon_frame.json', dict(icon=f'{NS}:falcon_helmet', x=5, y=-2, parents=[X+'mk2_frame'], cost=[dict(tier=2, amount=80)], items=[it(X+'ion_circuit', 2), it('minecraft:phantom_membrane', 4)], energy=60000))
    def asm(n, count, time, energy, ins, order): w(D/f'recipe/assembly/{n}.json', dict(type=X+'assembly', ingredients=ins, result=dict(id=f'{NS}:{n}', count=count), energy=energy, time=time, order=order, research=f'{NS}:falcon_frame'))
    asm('aero_alloy', 2, 80, 3000, [it(X+'ceramic_plate', 2), it('minecraft:phantom_membrane', 1), {'choose': [{'mod': 'create', 'items': [it('create:andesite_alloy', 2)]}, {'items': [it('#c:ingots/iron', 2)]}]}], 500)
    for i, (p, a, c) in enumerate((('helmet', 5, 2), ('chestplate', 9, 3), ('leggings', 7, 1), ('boots', 4, 1))): asm(f'falcon_{p}', 1, 300, 60000, [it(f'{NS}:aero_alloy', a), it(X+'ion_circuit', c), it(X+'ion_cell', 2), it(X+('ion_thruster' if p in ('chestplate', 'boots') else 'servo_motor'), 2)], 501+i)
    asm('module_reach', 1, 120, 9000, [it(X+'ion_circuit', 1), it(X+'servo_motor', 2), it('minecraft:stick', 4)], 510); asm('module_self_repair', 1, 140, 14000, [it(X+'ion_circuit', 1), it(f'{NS}:aero_alloy', 2), it('minecraft:slime_ball', 2)], 511)
    T = {f'suit.{NS}.falcon': ('MK2-F FALCÃO', 'MK2-F FALCON'), f'item.{NS}.falcon_helmet': ('Capacete MK2-F Falcão', 'MK2-F Falcon Helmet'), f'item.{NS}.falcon_chestplate': ('Peitoral MK2-F Falcão', 'MK2-F Falcon Chestplate'), f'item.{NS}.falcon_leggings': ('Calças MK2-F Falcão', 'MK2-F Falcon Leggings'), f'item.{NS}.falcon_boots': ('Botas MK2-F Falcão', 'MK2-F Falcon Boots'),
         f'tooltip.{NS}.falcon.helmet': ('HUD completo e scanner', 'Full HUD and scanner'), f'tooltip.{NS}.falcon.chestplate': ('Íons e rajada de vento', 'Ion bolts and wind blast'), f'tooltip.{NS}.falcon.leggings': ('Servos leves', 'Light servos'), f'tooltip.{NS}.falcon.boots': ('Voo mais rápido', 'Faster flight'),
         f'ability.{NS}.secondary.falcon': ('Rajada de vento', 'Wind blast'), f'ability.{NS}.secondary.falcon.info': ('Empurra o que estiver na frente', 'Pushes everything ahead of you'), f'item.{NS}.aero_alloy': ('Liga Aeronáutica', 'Aero Alloy'),
         f'item.{NS}.module_reach': ('Módulo: Alcance', 'Module: Reach'), f'module.{NS}.reach': ('Alcança blocos mais longe', 'Reaches blocks from farther away'), f'item.{NS}.module_self_repair': ('Módulo: Autorreparo', 'Module: Self-repair'), f'module.{NS}.self_repair': ('Conserta a peça mais gasta com energia', 'Repairs the most worn piece using energy'),
         f'research.{NS}.falcon_frame': ('MK2-F Falcão', 'MK2-F Falcon'), f'research.{NS}.falcon_frame.desc': ('Variante leve da MK2: voa mais rápido e troca o feixe por uma rajada de vento.', 'Light MK2 variant: flies faster and trades the beam for a wind blast.'),
         f'{NS}.configuration.falcon': ('MK2-F Falcão', 'MK2-F Falcon'), f'{NS}.configuration.modules': ('Módulos', 'Modules'), f'{NS}.configuration.reach': ('Alcance', 'Reach'), f'{NS}.configuration.self_repair': ('Autorreparo', 'Self-repair')}
    for i, l in enumerate(('pt_br', 'en_us')): w(A/f'lang/{l}.json', {k: v[i] for k, v in T.items()})
if __name__ == '__main__': main()
