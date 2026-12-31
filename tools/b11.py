"""Geradores MK2, MK3 e MK4 e os Kits de Melhoria. Os modelos ficam em generator.py."""
import json
import extra
X = 'exoarmors:'; HX = 'hexalloy_scale'
TIERS = {2: ((58, 82, 142), (206, 211, 216), (84, 232, 255)), 3: ((70, 73, 88), (146, 150, 166), (184, 98, 255)), 4: ((38, 46, 66), (180, 189, 204), (70, 255, 200))}
NAMES = ('steam_generator', 'generator_mk2', 'generator_mk3', 'generator_mk4')
def load(g):
    P, G, A, alt = g['PARTS'], g['GLOW'], g['ASM'], g['alt']; at = lambda n: next(i for i, a in enumerate(A) if a[0] == n)+1
    for t, (a, b, l) in TIERS.items(): # caixa com alca, na cor do nivel, e um raio; os tracos embaixo dizem qual e
        P[f'generator_kit_mk{t}'] = lambda d, a=a, b=b: (d.rectangle((4, 9, 27, 26), fill=a), d.rectangle((4, 9, 27, 11), fill=b), d.rectangle((12, 5, 19, 9), fill=b), d.rectangle((8, 13, 23, 23), fill=(26, 29, 36)))
        G[f'generator_kit_mk{t}'] = lambda d, l=l, t=t: (d.polygon([(17, 13), (12, 18), (15, 18), (14, 22), (19, 17), (16, 17)], fill=l), d.rectangle((13, 6, 18, 7), fill=l), [d.rectangle((16-t*2+i*4, 25, 17-t*2+i*4, 25), fill=l) for i in range(t)])
    A.insert(at('dock_kit'), ('generator_kit_mk2', 1, 'ion_theory', 15000, 160, [('ceramic_plate', 4), ('ion_cell', 2), ('ion_circuit', 1), ('servo_motor', 2), alt(('minecraft:copper_block', 1), mekanism=('#c:alloys/advanced', 2), immersiveengineering=('immersiveengineering:coil_lv', 1))]))
    A.insert(at('swarm_core'), ('generator_kit_mk3', 1, 'swarm_theory', 80000, 220, [(HX, 4), ('swarm_circuit', 1), ('ion_cell', 4), ('nano_link', 1), ('ceramic_plate', 4)]))
    A.insert(at('nano_kit'), ('generator_kit_mk4', 1, 'nano_theory', 250000, 320, [('nano_brain', 1), ('swarm_core', 1), (HX, 8), ('ion_cell', 6)]))
    extra.JEI['generator_kit'] = ('Use num gerador já colocado para levá-lo ao nível seguinte: do Gerador a Vapor ao MK2, do MK2 ao MK3 e do MK3 ao MK4. Energia, combustível e posição são mantidos. Também se junta ao gerador na mesa de trabalho.', 'Use on a placed generator to bring it to the next tier: from the Steam Generator to MK2, from MK2 to MK3 and from MK3 to MK4. Power, fuel and position are kept. It can also be combined with the generator in a crafting table.')
    extra.ADV.append(('generator4', 'generator', 'generator_mk4', ('Do carvão ao nanobô', 'From coal to nanobots'), ('Leve um gerador ao nível MK4', 'Bring a generator to tier MK4'), 'goal', None))
    order = list(extra.GUIDE.items()); order.insert(next(i for i, q in enumerate(order) if q[0] == 'energy')+1, ('generators', ('Geradores', 'Generators', '''Todos queimam combustível de fornalha. Kits de Melhoria, montados na bancada, levam o gerador ao nível seguinte: clique com o kit no gerador colocado. Energia, combustível e posição são mantidos.
- Gerador a Vapor: {0} FE/t, 1 vaga de combustível.
- MK2, com a Teoria Iônica: {1} FE/t, 2 vagas. O mesmo combustível rende 1,5 vez.
- MK3, com a Teoria de Enxame: {2} FE/t, 3 vagas. Rende 2 vezes.
- MK4, com a Nanotecnologia: {3} FE/t, 4 vagas. Rende 3 vezes.
- Cada nível guarda mais energia e queima mais depressa: use um funil ou tubo para manter o combustível.
- Do MK2 em diante, um Abafador instalado na tela cala o gerador.
- Um comparador de redstone mostra quanto combustível resta.
- Os níveis não podem ser pulados.''', '''They all burn furnace fuel. Upgrade Kits, built at the bench, bring the generator to the next tier: click the placed generator with the kit. Power, fuel and position are kept.
- Steam Generator: {0} FE/t, 1 fuel slot.
- MK2, with Ion Theory: {1} FE/t, 2 slots. The same fuel goes 1.5 times as far.
- MK3, with Swarm Theory: {2} FE/t, 3 slots. Goes 2 times as far.
- MK4, with Nanotechnology: {3} FE/t, 4 slots. Goes 3 times as far.
- Each tier stores more power and burns faster: use a hopper or a pipe to keep it fueled.
- From the MK2 on, a Muffler installed on its screen silences the generator.
- A redstone comparator shows how much fuel is left.
- Tiers cannot be skipped.'''))); extra.GUIDE.clear(); extra.GUIDE.update(order)
def files(g):
    w, A, D = g['w'], g['A'], g['D']; rot = dict(north=0, east=90, south=180, west=270)
    for n in NAMES[1:]:
        w(A/f'blockstates/{n}.json', {'variants': {f'facing={f},lit={l}': {'model': X+'block/'+n+s, 'y': y} for f, y in rot.items() for s, l in (('', 'false'), ('_on', 'true'))}})
        w(D/f'exoarmors/loot_table/blocks/{n}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': X+n}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
    f = D/'minecraft/tags/block/mineable/pickaxe.json'; o = json.loads(f.read_text(encoding='utf-8')); o['values'] += [X+n for n in NAMES[1:] if X+n not in o['values']]; w(f, o)
    for i, n in enumerate(NAMES[1:]): w(D/f'exoarmors/recipe/{n}.json', {'type': 'minecraft:crafting_shapeless', 'category': 'misc', 'ingredients': [{'item': X+NAMES[i]}, {'item': f'{X}generator_kit_mk{i+2}'}], 'result': {'id': X+n, 'count': 1}})
def lang(t):
    def many(pre, rows): [t(pre+k, a, b) for k, a, b in rows]
    for i in (2, 3, 4):
        t(f'block.exoarmors.generator_mk{i}', f'Gerador MK{i}', f'MK{i} Generator'); t(f'item.exoarmors.generator_kit_mk{i}', f'Kit de Melhoria: Gerador MK{i}', f'Upgrade Kit: MK{i} Generator')
        t(f'tooltip.exoarmors.generator_kit_mk{i}', *(('Use num Gerador a Vapor', 'Use on a Steam Generator') if i == 2 else (f'Use num Gerador MK{i-1}', f'Use on an MK{i-1} Generator')))
        t(f'exoarmors.configuration.generatorMk{i}Rate', f'Produção do gerador MK{i}', f'MK{i} generator rate'); t(f'exoarmors.configuration.generatorMk{i}Capacity', f'Capacidade do gerador MK{i}', f'MK{i} generator capacity')
    many('message.exoarmors.fail.', (('generator_kit', 'Este kit serve num %s', 'This kit fits a %s'), ('need_swarm', 'Pesquise Teoria de Enxame primeiro', 'Research Swarm Theory first')))
    many('jade.exoarmors.cable.', (('own', '%s / %s FE', '%s / %s FE'), ('net', 'Rede: %s / %s FE (%s%%)', 'Network: %s / %s FE (%s%%)'), ('flow', 'Entram %s FE/t, saem %s FE/t', '%s FE/t in, %s FE/t out'))); t('config.jade.plugin_exoarmors.cable', 'Energia dos Cabos Exo', 'Exo Cable power')
    t('screen.exoarmors.generator.muffler', 'Abafador: instale o módulo aqui para calar o gerador', 'Muffler: install the module here to silence the generator')
    t('module.exoarmors.muffler', 'Cala os passos, socos e motores da armadura. Não ocupa vaga. Também serve nos geradores do MK2 em diante', 'Silences the suit steps, punches and engines. Takes no slot. Also fits generators from the MK2 on')
    t('energy.exoarmors.yield', 'Combustível rende %s vezes o do MK1', 'Fuel goes %s times as far as in the MK1'); t('subtitles.exoarmors.generator_hum', 'Gerador zumbe', 'Generator hums')
