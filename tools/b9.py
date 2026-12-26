"""Coletor de Dados: o aparelho que anota a Mecatronica e acelera os dados das armaduras."""
from PIL import Image, ImageDraw
import config_text, extra
from b3 import edit
X = 'exoarmors:'; TE, GO = (70, 214, 196), (255, 210, 122)
def load(g):
    P, G = g['PARTS'], g['GLOW']
    # um telefone robusto: capa de cobre nos cantos, tela com grafico e a antena no alto
    P['data_collector'] = lambda d: (d.rectangle((20, 1, 21, 5), fill=(120, 130, 146)), d.rounded_rectangle((8, 4, 23, 29), 2, fill=(58, 63, 73)), [d.rectangle(q, fill=(184, 104, 62)) for q in ((8, 4, 11, 6), (20, 4, 23, 6), (8, 27, 11, 29), (20, 27, 23, 29))], d.rectangle((10, 8, 21, 22), fill=(14, 24, 28)), d.rectangle((14, 25, 17, 26), fill=(150, 157, 166)))
    G['data_collector'] = lambda d: (d.line((11, 19, 13, 16, 15, 17, 17, 12, 20, 10), fill=TE), [d.rectangle((x, 21-h, x+1, 21), fill=(36, 122, 116)) for x, h in ((11, 1), (14, 2), (17, 1))], d.line((11, 9, 14, 9), fill=GO), d.point((20, 1), fill=GO), d.point((21, 1), fill=GO))
    extra.ADV.insert(1, ('collector', 'root', 'data_collector', ('Tudo anotado', 'Taking notes'), ('Fabrique um Coletor de Dados', 'Craft a Data Collector'), 'task', 'data_collector'))
    extra.JEI['collector'] = ('Anota os dados de Mecatrônica, a primeira pesquisa. Leve-o na barra de itens, na outra mão ou no Curios (Cinto ou Amuleto) e vista ao menos uma peça de armadura de metal, do jogo ou de outros mods. Com uma armadura exo, ele acelera os dados que ela rende.', 'Records Mechatronics data, the first research. Carry it in the hotbar, in the other hand or in Curios (Belt or Charm), and wear at least one piece of metal armor, vanilla or from other mods. With an exo suit on, it speeds up the data the suit earns.')
    edit('start', ('- Junte dados de Mecatrônica jogando sem armadura.', '- Fabrique um Coletor de Dados, deixe-o na barra de itens e vista uma peça de armadura de metal: assim você junta dados de Mecatrônica.'), ('- Earn Mechatronics data by playing without a suit.', '- Craft a Data Collector, keep it in the hotbar and wear a piece of metal armor: that is how you earn Mechatronics data.'))
    edit('data', ('- Mecatrônica: sem peitoral exo, por criaturas, minérios e fabricações inéditas.', '- Mecatrônica: sem peitoral exo, por criaturas, minérios e fabricações inéditas. Exige o Coletor de Dados e uma peça de armadura de metal no corpo.'), ('- Mechatronics: with no exo chestplate, from creatures, ores and first-time crafts.', '- Mechatronics: with no exo chestplate, from creatures, ores and first-time crafts. Needs the Data Collector and a piece of metal armor on you.'),
        ('do mesmo jeito.\n', 'do mesmo jeito.\nO Coletor de Dados funciona na barra de itens, na outra mão ou no Curios. Com ele, as armaduras rendem {0}% mais dados.\n'), ('the same way.\n', 'the same way.\nThe Data Collector works in the hotbar, in the other hand or in Curios. With it, suits earn {0}% more data.\n'))
def files(g):
    w, A, D, cube = g['w'], g['A'], g['D'], g['cube']
    w(D/'exoarmors/recipe/data_collector.json', g['shaped'](['NPN', 'CRC', 'NIN'], dict(N='#c:nuggets/iron', P='#c:glass_panes', C='#c:ingots/copper', R='minecraft:redstone', I='#c:ingots/iron'), X+'data_collector'))
    w(D/'exoarmors/tags/item/metal_armor.json', {'values': [{'id': 'mekanism:'+i, 'required': False} for i in 'mekasuit_helmet mekasuit_bodyarmor mekasuit_pants mekasuit_boots jetpack_armored free_runners_armored'.split()]}); w(D/'exoarmors/tags/item/not_metal_armor.json', {'values': []})
    im = Image.new('RGBA', (16, 16), (14, 24, 28, 255)); d = ImageDraw.Draw(im); d.line((1, 11, 4, 7, 6, 9, 10, 4, 14, 2), fill=TE+(255,)); [d.rectangle((x, 14-h, x+1, 14), fill=(36, 122, 116, 255)) for x, h in ((1, 1), (4, 3), (7, 2), (10, 4), (13, 3))]; d.line((1, 1, 5, 1), fill=GO+(255,)); im.save(A/'textures/block/collector_screen.png')
    # na mao, um aparelho de verdade: a tela fica virada para quem segura (sul)
    scr = {'from': [5.7, 4.2, 8.9], 'to': [10.3, 12.6, 9.05], 'faces': {'south': {'uv': [0, 0, 16, 16], 'texture': '#s'}}, 'neoforge_data': {'block_light': 15, 'sky_light': 15}}
    els = [cube([5, 1.5, 7.2], [11, 14, 8.9], 'm'), scr, cube([7.2, 2.3, 8.8], [8.8, 3.1, 9.15], 'l'), cube([9.4, 13.8, 7.6], [10.2, 16, 8.4], 'l'), cube([6.2, 4.5, 6.8], [9.8, 11.5, 7.3], 'v'), *[cube([x, y, 6.95], [x+1.6, y+1.6, 9.12], 'c') for x in (4.75, 9.65) for y in (1.25, 12.65)]]
    third, first = lambda s: dict(rotation=[-60, 0, 0], translation=[0, 3, .6], scale=[.5]*3), lambda s: dict(rotation=[4, 14*s, 0], translation=[.6, 3.6, -.6], scale=[.42]*3)
    w(A/'models/item/data_collector_held.json', {'textures': {'m': X+'block/metal_dark', 'l': X+'block/metal_light', 'v': X+'block/metal_vent', 'c': X+'block/copper', 's': X+'block/collector_screen', 'particle': X+'block/metal_dark'}, 'elements': els,
        'display': {'thirdperson_righthand': third(1), 'thirdperson_lefthand': third(-1), 'firstperson_righthand': first(-1), 'firstperson_lefthand': first(1)}})
    flat = {'parent': 'minecraft:item/generated', 'textures': {'layer0': X+'item/data_collector'}}; held = {'parent': X+'item/data_collector_held'}
    w(A/'models/item/data_collector.json', {**flat, 'loader': 'neoforge:separate_transforms', 'base': flat, 'perspectives': {k: held for k in ('thirdperson_righthand', 'thirdperson_lefthand', 'firstperson_righthand', 'firstperson_lefthand')}})
def lang(t):
    def many(pre, rows): [t(pre+k, a, b) for k, a, b in rows]
    t('item.exoarmors.data_collector', 'Coletor de Dados', 'Data Collector')
    many('tooltip.exoarmors.data_collector.', (('0', 'Anota Mecatrônica enquanto você veste armadura de metal', 'Records Mechatronics while you wear metal armor'), ('1', 'Com uma armadura exo: +%s%% de dados', 'With an exo suit on: +%s%% data'),
        ('carry', 'Parado: leve na barra de itens, na outra mão ou no Curios', 'Idle: carry it in the hotbar, in the other hand or in Curios'), ('armor', 'Parado: vista uma peça de armadura de metal', 'Idle: wear a piece of metal armor'), ('on', 'Coletando dados de Mecatrônica', 'Collecting Mechatronics data'), ('suit', 'Armadura exo: coletando +%s%% de dados', 'Exo suit: collecting +%s%% data')))
    many('screen.exoarmors.', (('tip.0.collector', 'Ganhe SEM armadura exo, com o Coletor de Dados e uma peça de metal:', 'Earned with NO exo suit, a Data Collector and a piece of metal armor:'), ('help.desc.0.collector', 'Leve um Coletor de Dados na barra ou no Curios e vista uma peça de armadura de metal, sem peitoral exo:', 'Carry a Data Collector in the hotbar or in Curios and wear a piece of metal armor, with no exo chestplate:'), ('source.collector', '+%s%%  em tudo, com o Coletor de Dados', '+%s%%  on everything, with a Data Collector')))
    many('exoarmors.configuration.', (('collectorRequired', 'Mecatrônica exige o Coletor de Dados', 'Mechatronics needs the Data Collector'), ('collectorBonus', 'Bônus do Coletor de Dados', 'Data Collector bonus')))
