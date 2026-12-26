"""Conteudo voltado a modpacks: niveis de equilibrio, armaduras que se desligam, pecas de mais mods e explicacao de cada opcao."""
import config_text
PL = '#c:plates/'
def load(g):
    alt, A, ing = g['alt'], g['ASM'], g['ing']; name = lambda i: (i.get('item') or '#'+i['tag']).replace('minecraft:', '').replace('exoarmors:', '')
    def also(recipe, default, **mods):
        """Acrescenta opcoes por mod ao ingrediente cujo padrao e este; entram depois das que ja existem."""
        at = next(i for i, a in enumerate(A) if a[0] == recipe); r = A[at]; l = list(r[5]); new = alt((default, 0), **mods)['choose'][:-1]
        for i, q in enumerate(l):
            q = q if isinstance(q, dict) and 'choose' in q else {'choose': [{'items': [ing(*q)]}]}
            if name(q['choose'][-1]['items'][0]) == default.replace('minecraft:', ''): l[i] = {'choose': q['choose'][:-1]+new+q['choose'][-1:]}; A[at] = (*r[:5], l); return
        raise SystemExit(f'{recipe}: sem {default}')
    SV, IC, CP, RP = 'servo_motor', 'ion_cell', 'ceramic_plate', 'reinforced_plate'; carbon, steel, ferri, blaze, eclipse, niotic = '#c:carbon_fibre', '#c:ingots/steel', '#c:ingots/ferricore', '#c:ingots/blazegold', '#c:ingots/eclipsealloy', 'powah:crystal_niotic'
    # pecas proprias, que aparecem mesmo num pack com todos os mods
    also(IC, 'amethyst_shard', powah=[('minecraft:amethyst_shard', 2), ('powah:capacitor_basic', 1)])
    also('hexalloy_scale', 'amethyst_shard', justdirethings=('justdirethings:celestigem', 1))
    also('mk2_chestplate', '#c:gems/diamond', justdirethings=(blaze, 3)); also('mk2_leggings', '#c:gems/diamond', justdirethings=(blaze, 2)); also('mk2_leggings', SV, oritech=[(SV, 2), ('oritech:motor', 2)])
    also('mk3_helmet', IC, powah=[(IC, 1), (niotic, 2)]); also('mk3_leggings', IC, powah=[(IC, 2), (niotic, 2)]); also('mk3_boots', 'ion_thruster', oritech=[('ion_thruster', 1), ('oritech:ion_thruster', 1)])
    also('nano_core', '#c:ingots/netherite', justdirethings=[('#c:ingots/netherite', 4), (eclipse, 4)])
    also('module_solar', 'daylight_detector', powah=('powah:photoelectric_pane', 2)); also('module_battery', 'redstone_block', powah=('powah:battery_basic', 1)); also('module_thermal', 'blue_ice', powah=('powah:dry_ice', 1))
    # no lugar de Create, Mekanism e Immersive Engineering, para packs que nao os tem
    also(RP, '#c:ingots/iron', oritech=(steel, 2), justdirethings=(ferri, 1)); also(SV, '#c:ingots/copper', oritech=('oritech:motor', 1)); also(CP, '#c:ingots/iron', oritech=(PL+'plastic', 1))
    also(IC, 'redstone_block', oritech=('oritech:basic_battery', 1)); also('ion_circuit', '#c:gems/quartz', oritech=('oritech:processing_unit', 1)); also('ion_thruster', 'breeze_rod', oritech=('oritech:motor', 2))
    also('nano_link', 'ender_pearl', oritech=('oritech:enderic_lens', 1)); also('swarm_circuit', 'ender_pearl', oritech=('oritech:processing_unit', 3)); also('suitcase', 'chain', oritech=(carbon, 6)); also('nano_brain', 'nether_star', powah=('powah:crystal_nitro', 4))
    also('fuel_rod', 'blaze_rod', powah=('powah:uraninite', 3), oritech=('#c:dusts/uranium', 3)); also('dock_kit', SV, oritech=[(SV, 4), ('oritech:motor', 4)])
    for p, n, k in (('helmet', 5, 3), ('chestplate', 9, 5), ('leggings', 7, 4), ('boots', 4, 2)): also('mk1_'+p, RP, oritech=[(RP, k), (steel, n-k)], justdirethings=[(RP, k), (ferri, n-k)])
    for p, n, k in (('helmet', 6, 4), ('chestplate', 12, 8), ('leggings', 9, 6), ('boots', 5, 3)): also('mk2_'+p, CP, oritech=[(CP, k), (carbon, 2*(n-k))])
    for r, _, _, _, _, l in A: # a bancada aceita ate 9 ingredientes, em qualquer combinacao de mods
        n = sum(max(len(c['items']) for c in i['choose']) if isinstance(i, dict) and 'choose' in i else 1 for i in l); assert n <= 9, (r, n)
# Para o KubeJS: event.recipes.exoarmors.assembly(resultado, [ingredientes]).research(..).energy(..)
def field(n, t, role='other', **k): return {'name': n, 'role': role, 'type': t, **k}
KUBE = {'keys': [field('result', 'item_stack', 'output'), field('ingredients', 'exoarmors:ingredients', 'input'), field('research', 'string', default_optional=True),
    *(field(n, 'non_negative_int', default_optional=True) for n in ('energy', 'time', 'order', 'station'))], 'unique': ['result']}
def files(g): config_text.java(g['R'].parent/'java/dev/exoarmors/ExoConfig.java'); g['w'](g['D']/'exoarmors/kubejs/recipe_schema/assembly.json', KUBE)
def lang(t):
    def many(pre, rows): [t(pre+k, a, b) for k, a, b in rows]
    t('fml.menu.mods.info.description.exoarmors', 'Armaduras energizadas, do vapor à nanotecnologia: docas que vestem você, pesquisa por etapas, voo, um assistente e integração com mods técnicos.', 'Powered armor from steam to nanotech: docks that suit you up, step-by-step research, flight, an assistant, and integration with tech mods.')
    many('exoarmors.configuration.', (('balance', 'Equilíbrio', 'Balance'), ('preset', 'Nível', 'Level'), ('preset.easy', 'Fácil', 'Easy'), ('preset.normal', 'Normal', 'Normal'), ('preset.hard', 'Difícil', 'Hard'), ('suitEnabled', 'Armadura permitida', 'Suit allowed')))
    for k, (a, b) in config_text.TEXT.items(): t(f'exoarmors.configuration.{k}.tooltip', a, b)
    t('message.exoarmors.fail.suit_disabled', 'Esta armadura está desligada neste mundo', 'This suit is turned off in this world')
    t('message.exoarmors.fail.ship_away', 'O navio está longe demais para responder', 'The ship is too far away to answer')
    t('message.exoarmors.fail.dock_moving', 'A doca está em movimento: espere ela parar', 'The dock is on the move: wait for it to stop')
    many('message.exoarmors.death_drop.', (('ship_away', 'O navio da doca estava longe demais: a armadura caiu onde você morreu', 'The ship carrying the dock was too far away: the suit dropped where you died'), ('dock_moving', 'A doca estava em movimento: a armadura caiu onde você morreu', 'The dock was on the move: the suit dropped where you died')))
    t('screen.exoarmors.wheel.ship', 'em um navio, longe', 'on a ship, far away')
    t('tooltip.exoarmors.communicator.ship', 'Servidor: a bordo de um navio', 'Server: aboard a ship')
    t('hud.exoarmors.shift.ship', 'navio longe', 'ship too far')
