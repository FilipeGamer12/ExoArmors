"""Conteudo da beta 3 da 1.1: chave, carregador sem fio, visao termica, abafador, MK1 aberta, atalhos e guia em grupos."""
import extra, v11
from PIL import Image, ImageDraw
X = 'exoarmors:'; GO, TE, HO, GY, W2 = (255, 194, 60), (70, 214, 196), (255, 122, 58), (154, 168, 182), (240, 246, 250)

def parts(P, G):
    R = lambda d, c, *r: [d.rectangle(q, fill=c) for q in r]
    P['exo_wrench'] = lambda d: (d.line((8, 25, 21, 12), fill=(38, 46, 66), width=6), d.line((9, 24, 20, 13), fill=(120, 130, 146), width=2), d.ellipse((4, 21, 12, 29), fill=(180, 189, 204)), d.ellipse((16, 3, 29, 16), fill=(180, 189, 204)), d.polygon([(21, 11), (24, 0), (32, 8)], fill=(0, 0, 0, 0)), d.ellipse((6, 23, 10, 27), fill=(38, 46, 66)))
    G['exo_wrench'] = lambda d: (d.line((13, 20, 17, 16), fill=TE, width=2), d.point((8, 25), fill=TE))
def glyphs():
    L = lambda d, c, *p, w=1: [d.line(q, fill=c, width=w) for q in p]; A = lambda d, r, a, b, c: d.arc(r, a, b, fill=c)
    return dict(wireless=(GO, lambda d: (d.polygon([(16, 7), (12, 15), (15, 15), (14, 22), (20, 13), (17, 13), (18, 7)], fill=GO), A(d, (6, 8, 14, 21), 110, 250, W2), A(d, (18, 8, 26, 21), -70, 70, W2))),
        heat_vision=(HO, lambda d: (d.polygon([(8, 15), (12, 10), (19, 10), (23, 15), (19, 20), (12, 20)], outline=W2), d.ellipse((12, 11, 19, 18), fill=HO), d.ellipse((14, 13, 17, 16), fill=(255, 236, 150)))),
        muffler=(GY, lambda d: (d.polygon([(9, 13), (12, 13), (16, 9), (16, 20), (12, 16), (9, 16)], fill=GY), L(d, (255, 122, 92), (19, 12, 23, 17), (23, 12, 19, 17)))))
NAMES = dict(wireless=('Carregador sem Fio', 'Wireless Charger', 'Carrega com a energia da armadura os itens que você leva. No nível 4, também os blocos a até 3 de distância. Ajuste no menu de configurações', 'Charges the items you carry from the suit. At level 4, also blocks up to 3 away. Adjust it in the settings menu'),
 heat_vision=('Visão Térmica', 'Thermal Vision', 'Mostra o calor de seres vivos, blocos e líquidos na MK2. Gasta muita energia. A MK3 e a MK4 já têm', 'Shows the heat of creatures, blocks and liquids on the MK2. Uses a lot of power. The MK3 and MK4 have it built in'),
 muffler=('Abafador', 'Muffler', 'Cala os passos, os socos e os motores da armadura. Não ocupa vaga', 'Silences the suit steps, punches and engines. Takes no slot'))
MODS = [('wireless', 'module_field', 60000, 200, [('ion_circuit', 2), ('ion_cell', 2), ('nano_link', 1), ('#c:ingots/copper', 8)]),
 ('heat_vision', 'module_tactical', 25000, 160, [('ion_circuit', 1), ('ceramic_plate', 1), ('minecraft:blaze_powder', 4), ('minecraft:amethyst_shard', 4)]),
 ('muffler', 'module_field', 3000, 80, [('#minecraft:wool', 4), ('minecraft:slime_ball', 1), ('#c:ingots/iron', 1)])]

def edit(k, *pairs):
    a, b, pt, en = extra.GUIDE[k]
    for o, n in pairs: assert (pt.count(o), en.count(o)) in ((1, 0), (0, 1), (1, 1)), (k, o); pt, en = pt.replace(o, n), en.replace(o, n)
    extra.GUIDE[k] = (a, b, pt, en)
def guide():
    extra.GUIDE['vision'] = ('Visões', 'Vision modes', '''Ficam no capacete e se ligam pelo menu de habilidades.
- Visão noturna: MK2 em diante, com a pesquisa Óptica.
- Visão térmica: de fábrica na MK3 e na MK4. Na MK2, instale o módulo Visão Térmica, que gasta muita energia.
Na térmica, tudo fica frio e escuro, e o calor salta aos olhos: seres vivos, lava, fogo, fornalhas acesas e líquidos quentes de outros mods.
- Mortos-vivos são mais frios. Criaturas de fogo são as mais quentes.
- Carrinhos, barcos e suportes de armadura não têm calor.
- Ela não atravessa paredes.''', '''They live in the helmet and are switched from the ability menu.
- Night vision: MK2 and up, with the Optics research.
- Thermal vision: built into the MK3 and MK4. On the MK2, install the Thermal Vision module, which uses a lot of power.
In thermal, everything turns cold and dark, and heat stands out: creatures, lava, fire, lit furnaces and hot liquids from other mods.
- The undead are colder. Fire creatures are the hottest.
- Minecarts, boats and armor stands have no heat.
- It does not see through walls.''')
    extra.GUIDE['controls'] = ('Controles', 'Controls', '''- [{0}] segure: escolhe a habilidade.
- [{1}] usa a habilidade escolhida.
- [{2}] toque: chama a armadura favorita, ou a única disponível. Vestindo, devolve. Segure para escolher.
- [{3}] segure: ajustes. HUD, módulos, reator, carregador e atalhos.
- Atalhos: cada habilidade pode ter uma tecla própria, na categoria ExoArmors: habilidades dos controles do jogo.
- Pulo duplo: levanta voo com MK2, MK3 e MK4. Corra voando para o impulso. Voe contra o chão para um pouso pesado.
- MK1: agache e pule para o salto a vapor.
A armadura vestida não sai pelo inventário: use a doca ou [{2}].''', '''- [{0}] hold: pick an ability.
- [{1}] uses the picked ability.
- [{2}] tap: calls the favorite suit, or the only one available. While worn, sends it back. Hold to choose.
- [{3}] hold: settings. HUD, modules, reactor, charger and shortcuts.
- Shortcuts: each ability can have its own key, in the ExoArmors: abilities category of the game controls.
- Double jump: take off with MK2, MK3 and MK4. Sprint while flying to boost. Fly into the ground for a heavy landing.
- MK1: sneak and jump for the steam leap.
A worn suit cannot be taken off in the inventory: use the dock or [{2}].''')
    extra.GUIDE['network'] = ('Cabos e redes', 'Cables and networks', '''O Cabo Exo liga a bancada às docas e abastece sozinho qualquer máquina encostada, também as de outros mods. Cada ligação passa até {0} FE/t.
A rede inteira divide uma reserva: o que sobra fica nos cabos até alguém precisar. De mãos vazias, clique num cabo para ver o que entra, o que sai e a reserva.
A Chave Exo configura cada lado do cabo. Clique num braço, ou na face do miolo:
- Automático: recebe de quem manda energia e entrega a quem precisa, em partes iguais. É o que você quer quase sempre.
- Puxar: tira energia do bloco vizinho, como uma bateria. Gola azul.
- Enviar: só entrega ao vizinho, sem aceitar nada dele. Gola laranja.
- Desligado: nada passa por ali.
- Agachado, a chave recolhe o cabo. Chaves de outros mods também configuram.
O Acoplador de Rede faz o papel do cabo num cabo do Applied Energistics 2 ou do Refined Storage:
- Use um acoplador no cabo ao lado da bancada e outro no cabo ao lado da doca, na mesma rede.
- Use o acoplador de novo no cabo para retirar.''', '''Exo Cable links the bench to docks and powers any machine it touches by itself, other mods' included. Each connection passes up to {0} FE/t.
The whole network shares one reserve: what is left over stays in the cables until something needs it. With empty hands, click a cable to see what goes in, what goes out and the reserve.
The Exo Wrench sets each side of the cable. Click an arm, or a face of the core:
- Automatic: takes power from whoever sends it and delivers it to whoever needs it, in equal shares. This is what you want almost every time.
- Pull: takes power from the block next to it, such as a battery. Blue collar.
- Send: only gives power to that block and accepts none from it. Orange collar.
- Off: nothing goes through.
- While sneaking, the wrench picks up the cable. Wrenches from other mods can set it too.
The Network Coupler does the cable's job on an Applied Energistics 2 or Refined Storage cable:
- Use one coupler on the cable next to the bench and another on the cable next to the dock, on the same network.
- Use a coupler on the cable again to take it back.''')
    edit('mk1', ('Pode ser vestida à mão ou na Doca MK1.', '- [{0}]: a armadura se abre onde você estiver e você sai. Ela fica ali, aberta, até alguém entrar com um clique ou quebrá-la a socos.\nPode ser vestida à mão ou na Doca MK1.'), ('Can be put on by hand or at the MK1 Dock.', '- [{0}]: the suit opens wherever you are and you step out. It stays there, open, until someone clicks to enter or punches it apart.\nCan be put on by hand or at the MK1 Dock.'))
    edit('mk3', ('- Escudo de energia.', '- Escudo de energia e visão térmica.\n- Voar gasta bastante energia: fique de olho na carga.'), ('- Energy shield.', '- Energy shield and thermal vision.\n- Flying uses a lot of power: keep an eye on the charge.'))
    edit('mk4', ('- O casco se refaz', '- Voar sem reator esgota a armadura em menos de 5 min.\n- O casco se refaz'), ('- The hull rebuilds', '- Flying without a reactor drains the suit in under 5 min.\n- The hull rebuilds'))
    edit('dock', ('- Agache e clique para vincular.', '- Clique no nome, no alto da tela, para renomear a doca. O Jervis e a roda de chamada usam esse nome.\n- A estrela marca a armadura favorita, da MK3 em diante: um toque em [{1}] traz direto ela.\n- Agache e clique para vincular.'), ('- Sneak and click to link.', '- Click the name at the top of the screen to rename the dock. Jervis and the call wheel use that name.\n- The star marks the favorite suit, MK3 and up: a tap on [{1}] brings it straight to you.\n- Sneak and click to link.'))
    edit('nanodock', ('- Na aba Pintura,', '- Agachado, clique na doca com a MK4 no núcleo: os nanobôs deixam você e entram pelas mini portas.\n- Na aba Pintura,'), ('- In the Paint tab,', '- While sneaking, click the dock with the MK4 in your core: the nanobots leave you and go in through the small doors.\n- In the Paint tab,'))
    edit('modules', ('use o menu de habilidades.', 'use o menu de ajustes.'), ('use the ability menu.', 'use the settings menu.'))
    edit('reactors', ('Abra a tela dele pelo menu de habilidades.', 'Abra a tela dele segurando [{3}].'), ('Open its screen from the ability menu.', 'Open its screen by holding [{3}].'),
        ('O reator para quando a armadura está cheia.', '- O reator liga quando a energia cai abaixo de 98% e trabalha até encher. Com Surto ligado, ele responde a cada FE gasto.\nCom um reator ligado, o Painel Solar não trabalha.'), ('The reactor stops while the suit is full.', '- The reactor starts when power drops below 98% and runs until full. With Surge on, it answers every FE spent.\nWith a reactor on, the Solar Panel does not work.'))
    edit('jervis', ('Navegação e Piloto automático:', 'Navegação e Piloto automático, com a câmera livre para olhar em volta:'), ('Navigation and Autopilot:', 'Navigation and Autopilot, with the camera free to look around:'), ('- Local: bioma', '- Com a MK4 guardada no núcleo, o Piloto automático veste a armadura, voa até lá e a recolhe na chegada.\n- Local: bioma'), ('- Site: biome', '- With the MK4 stored in the core, the Autopilot suits you up, flies there and puts it away on arrival.\n- Site: biome'))
def load(g):
    parts(g['PARTS'], g['GLOW']); before, more = extra.glyphs, glyphs(); extra.glyphs = lambda: {**before(), **more}; extra.NAMES.update(NAMES); extra.MODS += MODS; guide()
    a, b, _, _ = extra.NAMES['nutrition']; extra.NAMES['nutrition'] = (a, b, 'Usa energia para manter a fome cheia e a saciedade alta', 'Spends power to keep hunger full and saturation high')
    a, b, c, d = extra.NAMES['solar']; extra.NAMES['solar'] = (a, b, c+'. Não funciona junto com um reator', d+'. Does not work alongside a reactor')
    extra.JEI.update(wrench=('Clique num lado do Cabo Exo para trocar o que ele faz: automático, puxar, enviar ou desligado. Agachado, recolhe o cabo.', 'Click a side of the Exo Cable to change what it does: automatic, pull, send or off. While sneaking, picks up the cable.'))
    m = g['metal']; g['TEX'].update(cable_pull=m((58, 128, 204)), cable_push=m((216, 126, 44)))
def files(g):
    w, D = g['w'], g['D']; opt = lambda i: {'id': i, 'required': False}
    w(D/'c/tags/item/tools/wrench.json', {'values': [X+'exo_wrench']})
    w(D/'exoarmors/recipe/exo_wrench.json', {**g['shaped'](['I I', ' R ', ' I '], dict(I='#c:ingots/iron', R='minecraft:redstone'), X+'exo_wrench', 1)})
    w(D/'exoarmors/tags/block/hot_blocks.json', {'values': ['#minecraft:fire', 'minecraft:magma_block', 'minecraft:torch', 'minecraft:wall_torch', 'minecraft:soul_torch', 'minecraft:soul_wall_torch', 'minecraft:lantern', 'minecraft:soul_lantern', '#minecraft:campfires', 'minecraft:lava_cauldron', '#minecraft:candles', opt('create:blaze_burner'), opt('create:lit_blaze_burner'), opt('#c:hot')]})
    w(D/'exoarmors/tags/block/cold_blocks.json', {'values': ['minecraft:redstone_ore', 'minecraft:deepslate_redstone_ore', 'minecraft:redstone_torch', 'minecraft:redstone_wall_torch', 'minecraft:redstone_lamp', '#minecraft:cave_vines', *['minecraft:'+a+b+'copper_bulb' for a in ('', 'waxed_') for b in ('', 'exposed_', 'weathered_', 'oxidized_')]]})
def lang(t):
    def many(pre, rows): [t(pre+k, a, b) for k, a, b in rows]
    t('item.exoarmors.exo_wrench', 'Chave Exo', 'Exo Wrench'); t('entity.exoarmors.open_suit', 'MK1 aberta', 'Open MK1')
    many('tooltip.exoarmors.', (('exo_wrench.0', 'Clique num lado do Cabo Exo para configurar', 'Click a side of the Exo Cable to set it'), ('exo_wrench.1', 'Agachado: recolhe o cabo', 'Sneaking: picks up the cable'), ('off.mk1', '%s: abre e deixa a armadura parada no lugar', '%s: opens and leaves the suit standing there'), ('off.call', 'Só sai na doca ou com %s', 'Only comes off at the dock or with %s'), ('off.dock', 'Só sai na doca', 'Only comes off at the dock'), ('favorite', 'Favorita: vem com um toque na tecla de chamar', 'Favorite: comes with a tap of the call key')))
    many('cable.exoarmors.', (('set', 'Lado %s: %s', '%s side: %s'), ('net', '%s cabos, %s ligações · entram %s FE/t, saem %s FE/t · reserva %s%%', '%s cables, %s connections · %s FE/t in, %s FE/t out · reserve %s%%'), ('auto', 'automático', 'automatic'), ('cut', 'desligado', 'off'), ('pull', 'puxar energia do vizinho', 'pull power from it'), ('push', 'só enviar energia', 'only send power'), ('side.north', 'norte', 'North'), ('side.south', 'sul', 'South'), ('side.east', 'leste', 'East'), ('side.west', 'oeste', 'West'), ('side.up', 'de cima', 'Top'), ('side.down', 'de baixo', 'Bottom')))
    many('message.exoarmors.', (('thermal.on', 'Visão térmica ligada', 'Thermal vision on'), ('thermal.off', 'Visão térmica desligada', 'Thermal vision off'), ('favorite.on', 'Favorita: %s', 'Favorite: %s'), ('favorite.off', '%s não é mais a favorita', '%s is no longer the favorite'),
        ('fail.need_thermal', 'Requer o capacete da MK3, ou o módulo Visão Térmica na MK2', 'Requires the MK3 helmet, or the Thermal Vision module on the MK2'), ('fail.favorite_mk3', 'Só armaduras que vêm quando chamadas, da MK3 em diante', 'Only suits that come when called, MK3 and up'), ('fail.many_suits', 'Há mais de uma armadura: segure %s para escolher, ou marque uma favorita na doca', 'More than one suit: hold %s to choose, or star a favorite at the dock'), ('fail.dock_out', 'Esta armadura só sai na doca', 'This suit only comes off at the dock'),
        ('fail.locked_on', 'Tire a armadura na doca antes', 'Take the suit off at the dock first'), ('fail.mk1_ground', 'Fique parado no chão para sair da armadura', 'Stand on the ground to leave the suit'), ('fail.already_worn', 'Você já está vestindo uma armadura', 'You are already wearing a suit'), ('fail.not_here', 'Esta armadura não faz isso agora', 'This suit cannot do that right now'), ('fail.module_builtin', 'A MK3 e a MK4 já têm visão térmica', 'The MK3 and MK4 already have thermal vision')))
    many('ability.exoarmors.', (('thermal', 'Visão térmica', 'Thermal vision'), ('thermal.info', 'Mostra o calor de seres vivos, blocos e líquidos', 'Shows the heat of creatures, blocks and liquids')))
    many('config.exoarmors.', (('hud', 'Editor do HUD', 'HUD editor'), ('hud.info', 'Mude posições, cores e escala', 'Change positions, colors and scale'), ('modules', 'Módulos', 'Modules'), ('modules.info', 'Liga e desliga os módulos instalados', 'Switch installed modules on and off'), ('reactor', 'Reator', 'Reactor'), ('reactor.info', 'Abre a grade de combustível', 'Opens the fuel grid'), ('charger', 'Carregador sem Fio', 'Wireless Charger'), ('charger.info', 'O que carregar e quanta energia guardar', 'What to charge and how much power to keep'), ('keys', 'Atalhos', 'Shortcuts'), ('keys.info', 'Dê uma tecla a cada habilidade', 'Give each ability its own key')))
    many('charger.exoarmors.', (('rate', '%s FE/t', '%s FE/t'), ('items', 'Itens que você leva', 'Items you carry'), ('blocks', 'Blocos em volta', 'Blocks around you'), ('blocks.locked', 'Blocos em volta: requer nível %s', 'Blocks around you: needs level %s'), ('range', 'Alcance: %s', 'Range: %s'), ('reserve', 'Reserva: %s%%', 'Reserve: %s%%'), ('info', 'Abaixo da reserva, nada é carregado.', 'Below it, nothing is charged.')))
    many('reactor.exoarmors.', (('surge', 'Surto', 'Surge'), ('surge.tip', 'Liga a cada FE gasto. Desligado, o reator só parte abaixo de 98% e vai até encher', 'Starts on every FE spent. When off, the reactor only starts below 98% and runs until full'), ('suit', 'Energia da armadura: %s%%. O reator parte abaixo de 98%% e vai até encher', 'Suit power: %s%%. The reactor starts below 98%% and runs until full'), ('suit.surge', 'Energia da armadura: %s%%. Surto: o reator responde a cada FE gasto', 'Suit power: %s%%. Surge: the reactor answers every FE spent'), ('off.short', 'Desligado', 'Off')))
    many('screen.exoarmors.', (('config', 'Ajustes', 'Settings'), ('dock.rename', 'Renomear a doca', 'Rename the dock'), ('dock.favorite.on', 'Marcar como favorita: vem com um toque na tecla de chamar', 'Mark as favorite: comes with a tap of the call key'), ('dock.favorite.off', 'Favorita. Clique para desmarcar', 'Favorite. Click to unmark'), ('module.solar_off', 'Parado: há um reator ligado', 'Idle: a reactor is on')))
    many('guide.exoarmors.group.', (('basics', 'Começo', 'Basics'), ('power', 'Energia', 'Power'), ('suits', 'Armaduras', 'Suits'), ('docks', 'Docas', 'Docks'), ('systems', 'Sistemas', 'Systems'), ('extra', 'Mais', 'More')))
    many('jervis.exoarmors.', (('pilot.dress', 'Vestindo a MK4 para voar. Destino: %s.', 'Suiting up in the MK4 to fly. Destination: %s.'), ('pilot.stow', 'Chegamos. Recolhendo a armadura.', 'We have arrived. Putting the suit away.'), ('pilot.keep', 'Chegamos, mas sem chão firme. Fique com a armadura.', 'We have arrived, but there is no solid ground. Keep the suit on.'), ('pilot.no', 'Não posso voar sem uma armadura que voe, vestida ou no núcleo.', 'I cannot fly without a suit that flies, worn or in the core.')))
    t('key.exoarmors.config', 'Menu de ajustes (segurar)', 'Settings menu (hold)'); t('key.categories.exoarmors.abilities', 'ExoArmors: habilidades', 'ExoArmors: abilities')
    many('key.exoarmors.ability.', (('primary', 'Ataque principal', 'Primary attack'), ('secondary', 'Especial', 'Special'), ('flight', 'Voo', 'Flight'), ('mining', 'Modo mineração', 'Mining mode'), ('night_vision', 'Visão noturna', 'Night vision'), ('shield', 'Escudo', 'Shield'), ('beam', 'Feixe de plasma', 'Plasma beam'), ('tools', 'Ferramentas nano', 'Nano tools'), ('cloak', 'Camuflagem', 'Cloak'), ('shift', 'Salto Espacial', 'Space Shift'), ('dome', 'Cúpula', 'Dome'), ('reactor', 'Tela do reator', 'Reactor screen'), ('thermal', 'Visão térmica', 'Thermal vision')))
    many('exoarmors.configuration.', (('energyUse', 'Gasto de energia (× MK1)', 'Energy use (× MK1)'), ('cableRate', 'FE/t do Cabo Exo', 'Exo Cable FE/t'), ('thermalVisionCost', 'Custo da visão térmica', 'Thermal vision cost'), ('chargerRange', 'Alcance do Carregador sem Fio', 'Wireless Charger range'), ('chargerBlockLevel', 'Nível que alcança blocos', 'Level that reaches blocks')))
    many('subtitles.exoarmors.', (('flight_start', 'Armadura levanta voo', 'Suit takes off'), ('flight_stop', 'Propulsores desligam', 'Thrusters shut down'), ('flight_loop', 'Propulsores', 'Thrusters'), ('step_steam', 'Passos a vapor', 'Steam footsteps'), ('step_servo', 'Passos de armadura', 'Suit footsteps'), ('step_nano', 'Passos de nanobôs', 'Nanobot footsteps'), ('punch_servo', 'Servo do soco', 'Punch servo')))
