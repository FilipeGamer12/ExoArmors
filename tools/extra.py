"""Modulos, guia, conquistas, paginas do JEI e cenas do Ponder. Chamado por gen_data.py."""
import gzip, struct
from pathlib import Path
X = 'exoarmors:'
Y, B2, G2, R2, V2, T2 = (255, 194, 60), (127, 216, 255), (124, 224, 160), (255, 122, 92), (184, 98, 255), (70, 214, 196)
W2 = (240, 246, 250)

# ---------------------------------------------------------------- icones: o mesmo cartucho, com simbolo e cor por funcao
def chip(c):
    def f(d):
        d.rectangle((6, 4, 25, 25), fill=(70, 75, 86)); d.rectangle((4, 7, 27, 21), fill=(70, 75, 86)); d.rectangle((8, 7, 23, 22), fill=(22, 25, 31))
        [d.rectangle((x, 26, x+1, 28), fill=(200, 168, 80)) for x in (9, 13, 17, 21)]; d.rectangle((6, 23, 25, 24), fill=tuple(int(v*.6) for v in c))
    return f
def glyphs():
    L = lambda c, *p, w=1: (lambda d: [d.line(q, fill=c, width=w) for q in p])
    def many(*fs): return lambda d: [f(d) for f in fs]
    P = lambda c, p: (lambda d: d.polygon(p, fill=c)); R = lambda c, *r: (lambda d: [d.rectangle(q, fill=c) for q in r]); E = lambda c, *r: (lambda d: [d.ellipse(q, outline=c) for q in r]); F = lambda c, *r: (lambda d: [d.ellipse(q, fill=c) for q in r])
    return dict(
        battery=(Y, many(R(Y, (11, 10, 20, 20), (14, 8, 17, 9)), R((22, 25, 31), (12, 11, 19, 12)), R(W2, (13, 14, 18, 15), (13, 17, 18, 18)))),
        solar=(Y, many(R(Y, (10, 9, 13, 12), (14, 9, 17, 12), (18, 9, 21, 12), (10, 14, 13, 17), (14, 14, 17, 17), (18, 14, 21, 17)), L((22, 25, 31), ((13, 9), (13, 17)), ((17, 9), (17, 17))), R(Y, (15, 19, 16, 20)))),
        life_support=(B2, many(E(B2, (9, 11, 17, 19), (17, 8, 22, 13)), F(B2, (18, 17, 21, 20)), L(W2, ((11, 13), (12, 13))))),
        nutrition=(G2, many(F(G2, (10, 11, 16, 20), (15, 11, 21, 20)), L((190, 140, 80), ((16, 11), (17, 8))), L(W2, ((12, 13), (12, 15))))),
        filter=(G2, many(P(G2, [(9, 9), (22, 9), (17, 15), (17, 21), (14, 19), (14, 15)]), L(W2, ((11, 10), (20, 10))))),
        regeneration=(G2, many(R(G2, (14, 9, 17, 20), (10, 13, 21, 16)), L(W2, ((14, 9), (14, 12))))),
        thermal=(B2, many(P(R2, [(15, 8), (15, 21), (11, 20), (10, 16), (12, 12)]), L(B2, ((17, 9), (17, 20)), ((17, 14), (22, 11)), ((17, 15), (22, 18)), ((19, 9), (19, 12)), ((19, 17), (19, 20))))),
        reactive=(R2, many(L(R2, ((15, 8), (15, 21)), ((9, 14), (22, 14)), ((11, 10), (20, 19)), ((20, 10), (11, 19))), F(W2, (14, 13, 17, 16)))),
        amplifier=(R2, many(P(R2, [(15, 8), (16, 8), (21, 13), (10, 13)]), P(R2, [(15, 14), (16, 14), (21, 19), (10, 19)]), L(W2, ((15, 9), (16, 9))))),
        shield_core=(V2, many(P(V2, [(10, 9), (21, 9), (21, 15), (16, 21), (15, 21), (10, 15)]), P(W2, [(15, 12), (16, 12), (18, 14), (16, 17), (15, 17), (13, 14)]))),
        sprint=(T2, L(T2, ((10, 9), (15, 14), (10, 20)), ((16, 9), (21, 14), (16, 20)), w=2)),
        gyro=(T2, many(E(T2, (9, 8, 22, 21)), E(T2, (13, 8, 18, 21)), F(W2, (14, 13, 17, 16)))),
        hydro=(T2, L(T2, *[((9, y+1), (12, y-1), (15, y+1), (18, y-1), (22, y+1)) for y in (11, 15, 19)])),
        jump=(T2, many(P(T2, [(15, 8), (16, 8), (21, 13), (10, 13)]), R(T2, (14, 13, 17, 17), (10, 20, 21, 21)))),
        magnet=(T2, many(R(T2, (10, 8, 13, 17), (18, 8, 21, 17), (11, 17, 20, 20)), R(W2, (10, 8, 13, 10), (18, 8, 21, 10)))),
        gravity=(B2, many(F(B2, (11, 16, 20, 25)), R((22, 25, 31), (8, 22, 23, 22)), P(W2, [(12, 11), (19, 11), (16, 15), (15, 15)]), R(W2, (15, 8, 16, 11)))))

NAMES = dict(battery=('Banco de Células', 'Cell Bank', 'Mais 50% de energia na peça, por nível', '50% more energy in the piece, per level'),
 solar=('Painel Solar', 'Solar Panel', 'Recarrega a armadura inteira sob o céu; rende mais no espaço', 'Recharges the whole suit under the sky; better in space'),
 life_support=('Suporte de Vida', 'Life Support', 'Mais ar debaixo d’água por nível. Com MK2 ou MK3 completa, respira no vácuo', 'More air under water per level. With a full MK2 or MK3, breathe in vacuum'),
 nutrition=('Nutrição', 'Nutrition', 'Usa energia para matar a fome', 'Spends power to keep you fed'),
 filter=('Filtro Hermético', 'Hermetic Filter', 'Elimina veneno, wither e outros efeitos ruins. No espaço, barra a chuva ácida', 'Removes poison, wither and other bad effects. In space, blocks acid rain'),
 regeneration=('Nanomédico', 'Nanomedic', 'Recupera vida aos poucos', 'Slowly restores health'),
 thermal=('Regulador Térmico', 'Thermal Regulator', 'Fogo, lava e congelamento não ferem. No espaço, segura calor e frio extremos', 'Fire, lava and freezing do no harm. In space, holds back extreme heat and cold'),
 reactive=('Blindagem Reativa', 'Reactive Plating', 'Quem bate de perto leva choque e é empurrado', 'Melee attackers get shocked and pushed back'),
 amplifier=('Amplificador', 'Amplifier', 'Mais 15% de dano nas armas da armadura, por nível', '15% more suit weapon damage, per level'),
 shield_core=('Capacitor de Escudo', 'Shield Capacitor', 'O escudo aguenta mais 10 de dano antes de quebrar, por nível', 'The shield takes 10 more damage before breaking, per level'),
 sprint=('Servos de Corrida', 'Sprint Servos', 'Corrida mais rápida, por nível', 'Faster sprinting, per level'),
 gyro=('Giroestabilizador', 'Gyro Stabilizer', 'Menos recuo ao apanhar; voar ou mergulhar não atrasa a mineração', 'Less knockback; flying or diving does not slow mining'),
 hydro=('Hidropropulsor', 'Hydro Thruster', 'Anda e nada mais rápido na água, por nível', 'Move faster in water, per level'),
 jump=('Salto Hidráulico', 'Hydraulic Jump', 'Pulos mais altos, por nível', 'Higher jumps, per level'),
 magnet=('Ímã', 'Magnet', 'Puxa itens e experiência; 4 blocos por nível', 'Pulls items and experience; 4 blocks per level'),
 gravity=('Estabilizador Gravitacional', 'Gravity Stabilizer', 'Gravidade da Terra em qualquer planeta ou órbita (Ad Astra)', 'Earth gravity on any planet or orbit (Ad Astra)'))
I, AU, Q, D2 = '#c:ingots/iron', '#c:ingots/gold', '#c:gems/quartz', '#c:gems/diamond'
CC, C2 = ('control_circuit', 1), ('ion_circuit', 1)
MODS = [ # modulo, pesquisa, energia, ticks, ingredientes
 ('battery', 'module_field', 6000, 100, [CC, ('minecraft:redstone_block', 2), ('#c:ingots/copper', 6)]), ('solar', 'module_field', 6000, 100, [CC, ('minecraft:daylight_detector', 2), ('#c:glass_blocks', 3)]),
 ('life_support', 'module_field', 8000, 120, [CC, ('pressure_core', 1), ('minecraft:pufferfish', 1), ('#c:glass_blocks', 2)]), ('sprint', 'module_field', 6000, 100, [CC, ('servo_motor', 3), ('minecraft:sugar', 4)]),
 ('jump', 'module_field', 6000, 100, [CC, ('servo_motor', 2), ('minecraft:slime_ball', 2)]), ('magnet', 'module_tactical', 12000, 120, [C2, ('minecraft:redstone', 8), (I, 6), (AU, 2)]),
 ('hydro', 'module_tactical', 12000, 120, [C2, ('servo_motor', 2), ('minecraft:prismarine_shard', 4)]),
 ('nutrition', 'module_tactical', 15000, 140, [C2, ('minecraft:golden_carrot', 4), ('pressure_core', 1)]), ('regeneration', 'module_tactical', 25000, 160, [C2, ('ion_cell', 1), ('minecraft:ghast_tear', 1), ('minecraft:glistering_melon_slice', 2)]),
 ('reactive', 'module_tactical', 20000, 140, [C2, ('ceramic_plate', 3), ('ion_cell', 1), ('minecraft:cactus', 4)]), ('amplifier', 'module_tactical', 30000, 160, [C2, ('ion_cell', 2), ('minecraft:blaze_powder', 4), (D2, 1)]),
 ('gyro', 'module_tactical', 15000, 120, [C2, ('servo_motor', 4), ('minecraft:compass', 1)]),
 ('thermal', 'module_sealed', 35000, 180, [C2, ('ceramic_plate', 4), ('minecraft:magma_cream', 3), ('minecraft:blue_ice', 1)]), ('filter', 'module_sealed', 30000, 160, [C2, ('ceramic_plate', 2), ('#minecraft:wool', 4), ('minecraft:honeycomb', 4)]),
 ('gravity', 'module_sealed', 40000, 200, [C2, ('ion_thruster', 1), ('minecraft:lodestone', 1)]), ('shield_core', 'mk3_shield', 80000, 240, [('swarm_circuit', 1), ('ion_cell', 4), ('hexalloy_scale', 4)])]

RES = dict(module_field=('module_battery', 2, 2, ['mk1_frame'], ((1, 25),), [('control_circuit', 2), ('minecraft:redstone', 16)], 8000),
 module_tactical=('module_amplifier', 5, 2, ['module_field', 'mk2_frame'], ((2, 50),), [('ion_circuit', 3), ('ion_cell', 1)], 40000),
 module_sealed=('module_life_support', 6, 2, ['module_tactical'], ((2, 60),), [('ceramic_plate', 8), ('minecraft:magma_cream', 2)], 60000))

# ---------------------------------------------------------------- guia da bancada
GUIDE = dict(
 start=('Começando', 'Getting started', '''O ExoArmors tem quatro armaduras: MK1, MK2, MK3 e MK4. Cada uma se pesquisa e se monta aqui, na Bancada Exo.
- Junte dados de campo jogando sem armadura.
- Pesquise Fundamentos e depois MK1 Ferrolho.
- Ligue um Gerador a Vapor na bancada.
- Monte as quatro peças da MK1.
- Use cada armadura para juntar os dados da próxima.''', '''ExoArmors has four suits: MK1, MK2, MK3 and MK4. Each is researched and built here, at the Exo Bench.
- Earn field data by playing without a suit.
- Research Foundations, then MK1 Deadbolt.
- Connect a Steam Generator to the bench.
- Build the four MK1 pieces.
- Wear each suit to collect data for the next one.'''),
 data=('Dados', 'Data', '''Dados pagam a pesquisa. O tipo que você ganha depende do peitoral que está vestindo.
- Sem peitoral: dados de campo, por criaturas, minérios e fabricações inéditas.
- Com uma MK: dados daquela MK, por combate e mineração. MK2 e MK3 também rendem voando e escaneando.
Passe o mouse sobre os números à esquerda, ou clique em Obter dados, para ver os valores.''', '''Data pays for research. The kind you earn depends on the chestplate you wear.
- No chestplate: field data, from creatures, ores and first-time crafts.
- With an MK: that MK's data, from combat and mining. MK2 and MK3 also earn by flying and scanning.
Hover the numbers on the left, or click Get data, to see the amounts.'''),
 bench=('Bancada', 'Bench', '''Montar usa itens da bancada, do seu inventário e de baús ou redes encostados nela.
- Se faltar uma peça intermediária e houver material, a bancada fabrica a peça antes. O número fica amarelo.
- Ela ocupa 2 blocos de largura. A tela mostra o que você já pesquisou.
- A fila aceita até {0} pedidos. Os materiais saem quando o pedido entra.
- Clique num pedido da fila para cancelar e receber os materiais de volta.
- Conjunto encomenda as quatro peças da armadura de uma vez.
- Shift + clique em Montar pede 5.
As peças prontas ficam em Estoque.''', '''Building uses items from the bench, your inventory, and chests or networks touching it.
- If an intermediate part is missing but you have its materials, the bench builds it first. The number turns yellow.
- It is 2 blocks wide. Its screen shows what you have researched.
- The queue holds up to {0} orders. Materials are taken when the order is placed.
- Click an order in the queue to cancel it and get the materials back.
- Full suit orders all four pieces at once.
- Shift + click Build to order 5.
Finished pieces wait in Storage.'''),
 energy=('Energia', 'Power', '''Tudo usa FE, a energia comum dos mods.
- O Gerador a Vapor queima qualquer combustível de fornalha e produz {0} FE/t. Encoste-o na bancada, numa doca ou num Cabo Exo.
- Ele reparte a energia entre os vizinhos e, com o depósito cheio, para de queimar até haver espaço.
- A vaga de baixo da tela dele carrega um item, como uma peça de armadura.
- A bancada repassa até {1} FE/t para cada doca encostada nela ou ligada por Cabo Exo.
- Cabos e geradores de outros mods também servem.
- As armaduras recarregam na doca, ou em qualquer carregador de itens.''', '''Everything runs on FE, the common mod energy.
- The Steam Generator burns any furnace fuel and makes {0} FE/t. Place it against the bench, a dock or an Exo Cable.
- It splits the power among its neighbors and, when full, stops burning until there is room.
- The lower slot on its screen charges an item, such as a suit piece.
- The bench passes up to {1} FE/t to each dock touching it or linked by Exo Cable.
- Cables and generators from other mods work too.
- Suits recharge at the dock, or in any item charger.'''),
 controls=('Controles', 'Controls', '''- [{0}] segure: escolhe a habilidade.
- [{1}] usa a habilidade escolhida.
- [{2}] chama a armadura ou devolve a que está vestida.
- Pulo duplo: levanta voo com MK2 e MK3. Corra voando para o impulso. Voe contra o chão para um pouso pesado.
- MK1: agache e pule para o salto a vapor.
No menu de habilidades também ficam o editor do HUD e os módulos vestidos. As teclas mudam nas opções do jogo.''', '''- [{0}] hold: pick an ability.
- [{1}] uses the picked ability.
- [{2}] calls the suit or sends back the one you wear.
- Double jump: take off with MK2 and MK3. Sprint while flying to boost. Fly into the ground for a heavy landing.
- MK1: sneak and jump for the steam leap.
The ability menu also holds the HUD editor and the worn modules. Keys can be changed in the game options.'''),
 mk1=('MK1 Ferrolho', 'MK1 Deadbolt', '''Traje de mergulho feito de sucata, movido a vapor. Lento e muito resistente.
- Lança-chamas: jato contínuo de fogo. Com Sobrepressão, incendeia.
- Golpe de pistão: onda de choque à frente.
- Salto a vapor: agache e pule.
- Martelo-pistão libera a mineração rápida.
Pode ser vestida à mão ou na Doca MK1.''', '''A diving suit built from scrap, driven by steam. Slow and very tough.
- Flamethrower: a continuous jet of fire. With Overpressure, it burns.
- Piston slam: a shockwave ahead of you.
- Steam leap: sneak and jump.
- Piston Hammer unlocks fast mining.
Can be put on by hand or at the MK1 Dock.'''),
 mk2=('MK2 Ranger', 'MK2 Ranger', '''Traje de piloto: voo, HUD completo e armas de íons. Só se veste na Doca MK2.
- Pulso iônico: disparos rápidos.
- Feixe carregado: segure por {0} s e solte. Atravessa blocos e tudo que estiver na linha.
- Óptica: visão noturna e scanner.
- Escavação: mineração em área 3x3.''', '''A pilot suit: flight, full HUD and ion weapons. Can only be put on at the MK2 Dock.
- Ion pulse: quick shots.
- Charged beam: hold for {0} s and release. Goes through blocks and everything in line.
- Optics: night vision and scanner.
- Excavation: 3x3 area mining.'''),
 mk3=('MK3 Enxame', 'MK3 Swarm', '''Placas autônomas que voam até você.
- [{0}] chama a armadura de uma doca vinculada, até de outra dimensão. Vestindo, a tecla devolve. Armaduras do jogo base vão para o inventário; as outras precisam ser tiradas antes.
- Plasma teleguiado e seis zangões. Cada zangão derruba um zumbi.
- Feixe de plasma: segure por {1} s e solte. Mais forte e mais rápido que o da MK2.
- Escudo de energia.
- Se você morrer com ela, as peças voltam para a doca em vez de cair no chão. É preciso ter uma vaga livre numa doca vinculada.''', '''Autonomous plates that fly to you.
- [{0}] calls the suit from a linked dock, even across dimensions. While worn, the key sends it back. Vanilla armor goes to your inventory; take any other armor off first.
- Homing plasma and six drones. Each drone can take down a zombie.
- Plasma beam: hold for {1} s and release. Stronger and faster than the MK2's.
- Energy shield.
- If you die wearing it, the pieces return to the dock instead of dropping. A linked dock needs a free bay.'''),
 shield=('Escudo', 'Shield', '''O escudo da MK3 absorve todo o dano enquanto houver energia, mas tem limite.
- Se receber mais de {0} de dano em {1} s, ele quebra. Só o que passar do limite atinge você.
- Quebrado, volta sozinho depois de {2} s.
- O HUD mostra quanto ele ainda aguenta.
- O Capacitor de Escudo aumenta o limite.''', '''The MK3 shield absorbs all damage while there is power, but it has a limit.
- If it takes more than {0} damage within {1} s, it breaks. Only the excess reaches you.
- Once broken, it comes back by itself after {2} s.
- The HUD shows how much it can still take.
- The Shield Capacitor raises the limit.'''),
 rack=('Doca MK1', 'MK1 Dock', '''Guarda e recarrega a MK1.
- Clique com as peças na mão para pendurar.
- Vestir: clique de mão vazia, espere ela abrir e suba na base. Ela se fecha em volta de você.
- Guardar: suba na base vestido e agache, ou clique na doca.
- Agache e clique de fora da base: módulos, modo privado e acesso.
- O Kit de Conversão transforma esta doca na Doca MK2.''', '''Stores and recharges the MK1.
- Click with the pieces in hand to hang them.
- Wear: click empty-handed, wait for it to open and step on the base. It closes around you.
- Store: step on the base wearing it and sneak, or click the dock.
- Sneak and click from outside the base: modules, private mode and access.
- The Conversion Kit turns this dock into the MK2 Dock.'''),
 dock=('Doca MK2', 'MK2 Dock', '''Não tem receita: use um Kit de Conversão numa Doca MK1 com área livre de 3x3.
- A tela abre vagas, ações, pintura e módulos.
- Vestir: suba no elevador e os braços montam a armadura.
- Trazer empacotada: a armadura sobe num baú.
- Módulo de Vagas: mais 2 vagas, até 10.
- Agache e clique para vincular. Cada jogador vincula até {0}.
- Privada: só o dono e quem ele liberar em Acesso podem usar ou chamar. Só o dono quebra. Canos ficam de fora.
- Acesso: escolha jogadores pelo nome. Com o FTB Teams, libere também o time e os aliados.
- Conserta as peças aos poucos.''', '''It has no recipe: use a Conversion Kit on an MK1 Dock with a clear 3x3 area.
- The screen opens bays, actions, paint and modules.
- Suit up: step on the elevator and the arms assemble the suit.
- Bring packed: the suit comes up in a crate.
- Bay Module: 2 more bays, up to 10.
- Sneak and click to link. Each player links up to {0}.
- Private: only the owner and the people allowed under Access can use or call it. Only the owner can break it. Pipes are kept out.
- Access: pick players by name. With FTB Teams, you can also allow your team and its allies.
- Slowly repairs the pieces.'''),
 network=('Cabos e redes', 'Cables and networks', '''O Cabo Exo liga a bancada às docas e leva energia.
O Acoplador de Rede faz o mesmo papel num cabo do Applied Energistics 2 ou do Refined Storage:
- Use um acoplador no cabo ao lado da bancada.
- Use outro no cabo ao lado da doca.
- Ele estende um duto até a máquina encostada.
- Use o acoplador de novo no cabo para retirar.
Os dois pontos precisam estar na mesma rede.''', '''Exo Cable links the bench to docks and carries power.
The Network Coupler does the same job on an Applied Energistics 2 or Refined Storage cable:
- Use one coupler on the cable next to the bench.
- Use another on the cable next to the dock.
- It extends a duct to the machine next to it.
- Use a coupler on the cable again to take it back.
Both points must be on the same network.'''),
 modules=('Módulos', 'Modules', '''Módulos dão funções extras a cada peça. Monte-os aqui e instale numa doca.
- Doca MK2: aba Módulos, na vaga selecionada.
- Doca MK1: agache e clique.
- Repetir o mesmo módulo aumenta o nível.
- Para ligar e desligar vestindo a armadura, use o menu de habilidades.
Cada peça aceita 3 tipos na MK1, 4 na MK2, 6 na MK3 e 8 na MK4 no ajuste padrão. Alguns módulos só servem a partir da MK2.''', '''Modules give each piece extra functions. Build them here and install them at a dock.
- MK2 Dock: Modules tab, on the selected bay.
- MK1 Dock: sneak and click.
- Adding the same module again raises its level.
- To switch them while wearing the suit, use the ability menu.
Each piece takes 3 kinds on the MK1, 4 on the MK2, 6 on the MK3 and 8 on the MK4 by default. Some modules need at least an MK2.'''),
 space=('Espaço', 'Space', '''Com o Ad Astra, uma MK2 ou MK3 completa serve de traje espacial. A MK1 não veda.
Para a Lua bastam Suporte de Vida e Regulador Térmico. Vênus pede também o Filtro Hermético, por causa da chuva ácida.
Sem energia, os módulos param e o vácuo volta a ferir.''', '''With Ad Astra, a full MK2 or MK3 works as a space suit. The MK1 is not airtight.
For the Moon, Life Support and Thermal Regulator are enough. Venus also needs the Hermetic Filter, because of the acid rain.
Without power the modules stop and vacuum hurts again.'''),
 compat=('Outros mods', 'Other mods', '''- Auto craft: encoste na bancada um Pattern Provider (AE2) ou um Autocrafter virado para ela (Refined Storage), com padrões de processamento das montagens. O pronto volta para a rede. A bancada só monta o que alguém que já a abriu pesquisou.
- Se faltar uma peça que a rede sabe fabricar, a bancada encomenda e monta quando ela chegar.
- As receitas da bancada usam peças dos mods presentes, como chapas de latão do Create na MK1 e processadores do AE2 ou Refined Storage nos circuitos.
- Jade e parecidos: com a armadura, a identificação do capacete toma o lugar deles.
- Create: prensa e montador mecânico fazem placas e servomotores. Os capacetes MK2 e MK3 valem como óculos do engenheiro.
- Create Aeronautics: docas, servidores e cabos funcionam a bordo dos navios, e a MK3 acha a doca com o navio em movimento.
- Mekanism: receitas próprias e proteção contra radiação.
- Applied Energistics 2 e Refined Storage: a bancada usa os itens da rede encostada nela.
- Ad Astra: módulos espaciais.
- FTB Teams: libera docas privadas para o time e aliados.
- Better Combat: os golpes funcionam com as armaduras.
- JEI e EMI: receitas da bancada e páginas de informação.
- Ponder: demonstrações em 3D dos blocos.''', '''- Autocrafting: place a Pattern Provider (AE2) or an Autocrafter facing the bench (Refined Storage) next to it, with processing patterns for the assemblies. Results go back to the network. The bench only builds what someone who opened it has researched.
- If a part is missing and the network can craft it, the bench requests it and builds once it arrives.
- Bench recipes use parts from the mods you have, such as Create brass sheets for the MK1 and AE2 or Refined Storage processors for circuits.
- Jade and similar: while suited, the helmet readout replaces them.
- Create: the press and mechanical crafter make plates and servos. MK2 and MK3 helmets count as engineer's goggles.
- Create Aeronautics: docks, servers and cables work aboard ships, and the MK3 finds its dock while the ship moves.
- Mekanism: extra recipes and radiation shielding.
- Applied Energistics 2 and Refined Storage: the bench uses items from a network touching it.
- Ad Astra: space modules.
- FTB Teams: opens private docks to your team and allies.
- Better Combat: weapon swings work with the suits.
- JEI and EMI: bench recipes and information pages.
- Ponder: 3D demonstrations of the blocks.'''))

# ---------------------------------------------------------------- falas do Ponder, na ordem das cenas
PONDER = dict(
 bench=('Usando a Bancada Exo', 'Using the Exo Bench', ('Aqui se pesquisa e se monta tudo do mod', 'Everything in the mod is researched and built here'), ('Ela precisa de energia FE, de qualquer cabo ou gerador', 'It needs FE power, from any cable or generator'), ('Baús e redes encostados servem de estoque', 'Chests and networks touching it count as storage'), ('Peças que faltam são fabricadas antes do pedido, se houver material', 'Missing parts are built before the order, if you have the materials'), ('O botão ? na tela abre o guia completo', 'The ? button on the screen opens the full guide')),
 energy=('Levando energia às docas', 'Powering the docks', ('O Gerador a Vapor queima qualquer combustível', 'The Steam Generator burns any fuel'), ('Encostado na bancada, ele a abastece', 'Placed against the bench, it feeds it'), ('O Cabo Exo leva a energia da bancada até as docas', 'Exo Cable carries power from the bench to the docks'), ('Na doca, a armadura recarrega sozinha', 'At the dock, the suit recharges by itself')),
 rack=('Vestindo a MK1', 'Wearing the MK1', ('A Doca MK1 guarda e recarrega a MK1', 'The MK1 Dock stores and recharges the MK1'), ('Clique com as peças na mão para pendurar', 'Click with the pieces in hand to hang them'), ('De mão vazia, a armadura se abre. Suba na base para vestir', 'Empty-handed, the suit opens. Step on the base to wear it'), ('Agache e clique para instalar módulos ou tornar a doca privada', 'Sneak and click to install modules or make the dock private')),
 kit=('Convertendo para a Doca MK2', 'Upgrading to the MK2 Dock', ('A Doca MK2 nasce de uma Doca MK1 com 3x3 livre em volta', 'The MK2 Dock starts as an MK1 Dock with a clear 3x3 around it'), ('O Kit de Conversão faz a troca e mantém armadura e energia', 'The Conversion Kit swaps it and keeps the suit and the power')),
 dock=('Usando a Doca MK2', 'Using the MK2 Dock', ('A tela controla vagas, pintura e módulos', 'The screen controls bays, paint and modules'), ('Suba no elevador para vestir. No modo exibição, a armadura fica à mostra', 'Step on the elevator to suit up. In display mode, the suit stays on show'), ('Os braços também pintam a armadura', 'The arms can also paint the suit'), ('O Módulo de Vagas acrescenta duas vagas', 'The Bay Module adds two bays'), ('Agache e clique para vincular: a MK3 vem daqui quando chamada', 'Sneak and click to link: the MK3 comes from here when called'), ('No modo privado, só entram o dono e quem ele liberar', 'In private mode, only the owner and those they allow can use it')),
 network=('Usando o Acoplador de Rede', 'Using the Network Coupler', ('Já tem cabos do AE2 ou do Refined Storage no caminho?', 'Already have AE2 or Refined Storage cables in the way?'), ('Um acoplador ao lado da bancada e outro ao lado da doca', 'One coupler next to the bench and another next to the dock'), ('A rede passa a fazer o papel do Cabo Exo', 'The network now does the job of the Exo Cable')))

# ---------------------------------------------------------------- conquistas: id, pai, icone, titulo, descricao, moldura, gatilho
ADV = [
 ('root', None, 'exo_bench', ('ExoArmors', 'ExoArmors'), ('Monte uma Bancada Exo', 'Craft an Exo Bench'), 'task', 'exo_bench'),
 ('generator', 'root', 'steam_generator', ('Primeira faísca', 'First spark'), ('Consiga um Gerador a Vapor', 'Get a Steam Generator'), 'task', 'steam_generator'),
 ('mk1', 'root', 'mk1_chestplate', ('Homem de lata', 'Tin can'), ('Vista a MK1 completa', 'Wear the full MK1'), 'goal', None),
 ('rack', 'mk1', 'suit_rack', ('Cabide de respeito', 'A proper hanger'), ('Consiga uma Doca MK1', 'Get an MK1 Dock'), 'task', 'suit_rack'),
 ('module', 'rack', 'module_battery', ('Um extra', 'A little extra'), ('Instale um módulo', 'Install a module'), 'task', None),
 ('module_full', 'module', 'module_amplifier', ('Sem espaço para mais nada', 'Fully loaded'), ('Encha todas as vagas de módulos de uma peça', 'Fill every module slot of a piece'), 'goal', None),
 ('space', 'module', 'module_life_support', ('Respire fundo', 'Deep breath'), ('Respire fora da Terra dentro da armadura', 'Breathe away from Earth inside the suit'), 'goal', None),
 ('dock', 'rack', 'suit_dock', ('Oficina de gente grande', 'Serious workshop'), ('Converta uma Doca MK1 em Doca MK2', 'Turn an MK1 Dock into an MK2 Dock'), 'goal', None),
 ('coupler', 'dock', 'net_coupler', ('Gambiarra oficial', 'Official workaround'), ('Consiga um Acoplador de Rede', 'Get a Network Coupler'), 'task', 'net_coupler'),
 ('paint', 'dock', 'minecraft:brush', ('Do seu jeito', 'Your colors'), ('Pinte uma armadura na doca', 'Paint a suit at the dock'), 'task', None),
 ('mk2', 'dock', 'mk2_chestplate', ('Pronto para decolar', 'Cleared for takeoff'), ('Vista a MK2 completa', 'Wear the full MK2'), 'goal', None),
 ('flight', 'mk2', 'minecraft:feather', ('Sem asas de galinha', 'No chicken wings'), ('Levante voo com uma armadura', 'Take off in a suit'), 'task', None),
 ('fan', 'paint', 'minecraft:red_dye', ('Fã do homem de ferro', 'Iron Man fan'), ('Pinte uma armadura de vermelho, amarelo e azul', 'Paint a suit red, yellow and blue'), 'challenge', None),
 ('landing', 'flight', 'mk2_boots', ('Entrada triunfal', 'Grand entrance'), ('Voe contra o chão e pouse com tudo', 'Fly into the ground and land hard'), 'task', None),
 ('beam', 'mk2', 'ion_cell', ('Todos na fila', 'Form a line'), ('Acerte 3 criaturas com um só feixe', 'Hit 3 creatures with one beam'), 'challenge', None),
 ('mk3', 'mk2', 'mk3_chestplate', ('O enxame', 'The swarm'), ('Vista a MK3 completa', 'Wear the full MK3'), 'goal', None),
 ('call', 'mk3', 'nano_link', ('Vem cá', 'Come here'), ('Chame uma armadura', 'Call a suit'), 'task', None),
 ('homecoming', 'call', 'minecraft:totem_of_undying', ('Ela sabe o caminho', 'It knows the way'), ('Morra de MK3 e deixe as peças voltarem à doca', 'Die in the MK3 and let the pieces return to the dock'), 'task', None),
 ('shield_break', 'mk3', 'minecraft:shield', ('Tudo tem limite', 'Everything has a limit'), ('Tenha o escudo quebrado', 'Have your shield broken'), 'task', None),
 ('all_research', 'mk3', 'swarm_core', ('Nada a descobrir', 'Nothing left to learn'), ('Conclua a árvore de pesquisa', 'Complete the research tree'), 'challenge', None)]

JEI = dict(
 dock=('Não tem receita. Coloque uma Doca MK1 com área livre de 3x3 em volta e use nela um Kit de Conversão MK2. A armadura e a energia guardadas são mantidas.', 'It has no recipe. Place an MK1 Dock with a clear 3x3 area around it and use an MK2 Conversion Kit on it. The stored suit and power are kept.'),
 kit=('Use numa Doca MK1 com área livre de 3x3 para transformá-la em Doca MK2. Requer a pesquisa Teoria Iônica.', 'Use on an MK1 Dock with a clear 3x3 area to turn it into an MK2 Dock. Requires the Ion Theory research.'),
 bay=('Use numa Doca MK2 ou MK3 para ganhar 2 vagas de armadura. A doca começa com 2 e vai até 10. Os módulos voltam para você se a doca for quebrada.', 'Use on an MK2 or MK3 Dock to gain 2 suit bays. A dock starts with 2 and goes up to 10. The modules are returned if the dock is broken.'),
 coupler=('Faz um cabo do Applied Energistics 2 ou do Refined Storage funcionar como Cabo Exo. Use um acoplador no cabo ao lado da bancada e outro no cabo ao lado da doca. Use de novo no mesmo cabo para retirar.', 'Makes an Applied Energistics 2 or Refined Storage cable work as Exo Cable. Use one coupler on the cable next to the bench and another on the cable next to the dock. Use it again on the same cable to take it back.'),
 rack=('Guarda, recarrega e veste a MK1. Clique com as peças para pendurar. De mão vazia, a armadura abre: suba na base para vestir. Para guardar, suba vestido e agache. Agache e clique de fora para módulos e acesso.', 'Stores, recharges and puts on the MK1. Click with the pieces to hang them. Empty-handed, the suit opens: step on the base to wear it. To store it, step on wearing it and sneak. Sneak and click from outside for modules and access.'),
 bench=('Pesquisa e montagem do mod. Precisa de energia FE. O botão ? na tela abre o guia.', 'Research and assembly for the mod. Needs FE power. The ? button on its screen opens the guide.'),
 cable=('Liga a bancada às docas e abastece sozinho qualquer máquina encostada, dividindo a energia por igual.', 'Links the bench to the docks and powers any machine it touches by itself, splitting the power evenly.'),
 generator=('Queima combustível e produz FE. Encoste-o na bancada, numa doca ou num cabo. Só gasta combustível quando há espaço para a energia, e também carrega um item.', 'Burns fuel and makes FE. Place it against the bench, a dock or a cable. It only uses fuel when there is room for the power, and it also charges an item.'))

# ---------------------------------------------------------------- estruturas (.nbt) das cenas
def nbt(v): # dict, str, int, list
    if isinstance(v, dict): return 10, b''.join(bytes([nbt(x)[0]])+s16(k)+nbt(x)[1] for k, x in v.items())+b'\0'
    if isinstance(v, str): return 8, s16(v)
    if isinstance(v, int): return 3, struct.pack('>i', v)
    k = nbt(v[0])[0] if v else 0; return 9, bytes([k])+struct.pack('>i', len(v))+b''.join(nbt(x)[1] for x in v)
def s16(t): e = t.encode(); return struct.pack('>H', len(e))+e
def structure(path, size, blocks):
    pal, out = [], []
    for (x, y, z), (name, props) in sorted(blocks.items(), key=lambda q: (q[0][1], q[0][2], q[0][0])):
        e = {'Name': name, **({'Properties': props} if props else {})}
        if e not in pal: pal.append(e)
        out.append({'state': pal.index(e), 'pos': [x, y, z]})
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(gzip.compress(b'\x0a\0\0'+nbt({'DataVersion': 3955, 'size': list(size), 'palette': pal, 'blocks': out, 'entities': []})[1], mtime=0))
def scenes(A):
    def plate(n): return {(x, 0, z): ('minecraft:white_concrete' if (x+z) % 2 else 'minecraft:light_gray_concrete', None) for x in range(n) for z in range(n)}
    F = {'facing': 'north'}; rack = lambda x, z: {(x, 1+i, z): (X+'suit_rack', {**F, 'part': str(i)}) for i in range(3)}
    cable = lambda x: {(x, 1, 3): (X+'exo_cable', {**{k: 'false' for k in ('north', 'south', 'up', 'down')}, 'east': 'true', 'west': 'true'})}
    bench = lambda x, z: {(x, 1, z): (X+'exo_bench', {**F, 'side': 'false'}), (x-1, 1, z): (X+'exo_bench', {**F, 'side': 'true'})}
    p = A/'ponder'
    structure(p/'bench.nbt', (5, 4, 5), {**plate(5), **bench(2, 2), (3, 1, 2): ('minecraft:chest', {**F, 'type': 'single', 'waterlogged': 'false'})})
    structure(p/'energy.nbt', (7, 5, 7), {**plate(7), (1, 1, 3): (X+'steam_generator', {**F, 'lit': 'false'}), **bench(3, 3), **cable(4), **rack(5, 3)})
    structure(p/'rack.nbt', (5, 5, 5), {**plate(5), **rack(2, 2)})
    structure(p/'dock.nbt', (7, 5, 7), {**plate(7), (3, 1, 3): (X+'suit_dock', {**F, 'crate': 'false'}), **{(2+i % 3, 1, 2+i//3): (X+'suit_dock_part', {'cell': str(i), 'console': str(i == 3).lower()}) for i in range(9) if i != 4}})
    for n in ('nanodock', 'editor'): structure(p/f'{n}.nbt', (7, 5, 7), {**plate(7), (3, 1, 3): (X+('nano_dock' if n == 'editor' else 'suit_dock'), {**F, 'crate': 'false'}), **{(2+i % 3, 1, 2+i//3): (X+('nano_dock_part' if n == 'editor' else 'suit_dock_part'), {'cell': str(i), 'console': str(i == 3).lower()}) for i in range(9) if i != 4}})
    structure(p/'network.nbt', (7, 5, 7), {**plate(7), **bench(1, 3), **cable(2), **cable(3), **cable(4), **rack(5, 3)})

# ---------------------------------------------------------------- ligacao com gen_data
def load(g):
    for k, (c, f) in glyphs().items(): g['PARTS']['module_'+k] = chip(c); g['GLOW']['module_'+k] = f
    for k, res, fe, t, ins in MODS: g['ASM'].append(('module_'+k, 1, res, fe, t, ins))
    for k, (icon, x, y, par, cost, items, fe) in RES.items(): g['RESEARCH'][k] = (icon, x, y, par, g['c'](*cost), items, fe, [])
def conditions(g):
    """A receita do estabilizador so existe com o Ad Astra."""
    p = g['D']/'exoarmors/recipe/assembly/module_gravity.json'; import json; g['w'](p, g['when']('ad_astra', json.loads(p.read_text(encoding='utf-8'))))
def lang(t):
    def many(prefix, rows): [t(prefix+k, pt, en) for k, pt, en in rows]
    for k, (pt, en, dp, de) in NAMES.items(): t(f'item.exoarmors.module_{k}', pt, en); t('module.exoarmors.'+k, dp, de); t('exoarmors.configuration.'+k, pt, en)
    many('module.exoarmors.slot.', (('0', 'capacete', 'helmet'), ('1', 'peitoral', 'chestplate'), ('2', 'calças', 'leggings'), ('3', 'botas', 'boots')))
    many('module.exoarmors.', (('fits', 'Vai em: %s  |  nível máx. %s  |  a partir da %s', 'Fits: %s  |  max level %s  |  from %s'),))
    many('tooltip.exoarmors.', (('module', 'Instale na Doca MK2 (aba Módulos) ou agachando na Doca MK1', 'Install at the MK2 Dock (Modules tab) or by sneaking at the MK1 Dock'),))
    many('exoarmors.configuration.', (('moduleEnabled', 'Permitido', 'Allowed'), ('moduleMax', 'Nível máximo', 'Max level'), ('moduleCost', 'Custo (FE)', 'Cost (FE)'), ('modulePower', 'Potência por nível', 'Power per level'), ('modules', 'Módulos', 'Modules'), ('moduleSlots', 'Tipos de módulos por peça', 'Module kinds per piece'),
        ('shieldLimit', 'Dano que quebra o escudo', 'Damage that breaks the shield'), ('shieldWindow', 'Janela do escudo (ticks)', 'Shield window (ticks)'), ('shieldRestore', 'Volta do escudo (ticks)', 'Shield restore (ticks)'), ('returnOnDeath', 'Voltar à doca ao morrer', 'Return to dock on death'), ('benchAutoParts', 'Fabricar peças que faltam', 'Build missing parts')))
    many('hud.exoarmors.', (('shield_left', 'Escudo %s%%', 'Shield %s%%'), ('shield_broken', 'Escudo volta em %ss', 'Shield back in %ss'), ('alert.shield', 'ESCUDO QUEBRADO: %ss', 'SHIELD BROKEN: %ss')))
    many('screen.exoarmors.generator.', (('burning', 'Queimando', 'Burning'), ('full', 'Depósito cheio', 'Storage full'), ('empty', 'Sem combustível', 'Out of fuel'), ('time', 'Fogo por %s', 'Fire for %s'),
        ('fuel', 'Combustível: tudo o que serve na fornalha', 'Fuel: anything a furnace accepts'), ('charge', 'Item para carregar, como uma peça de armadura', 'Item to charge, such as a suit piece')))
    t('subtitles.exoarmors.generator_chug', 'Gerador a Vapor sopra', 'Steam Generator puffs'); t('exoarmors.configuration.generatorCapacity', 'Capacidade do gerador', 'Generator capacity')
    many('ability.exoarmors.', (('modules.info', 'Liga e desliga os módulos instalados', 'Switch installed modules on and off'),)); t('subtitles.exoarmors.shield_break', 'Escudo quebra', 'Shield breaks')
    many('screen.exoarmors.', (('modules', 'Módulos', 'Modules'), ('guide', 'Guia do mod', 'Mod guide'), ('suit', 'Conjunto', 'Full suit'), ('suit.tip', 'Encomenda as quatro peças desta armadura', 'Orders all four pieces of this suit'), ('build.tip', 'Shift: monta 5', 'Shift: build 5'), ('steps', '+ %s etapas de peças', '+ %s part steps'),
        ('queue', 'Fila vazia', 'Queue empty'), ('queue.steps', 'Etapas que faltam: %s', 'Steps left: %s'), ('queue.cancel', 'Clique para cancelar', 'Click to cancel'),
        ('dock.private', 'Privada', 'Private'), ('dock.public', 'Pública', 'Public'), ('dock.yours', 'sua', 'yours'), ('dock.private.tip', 'Privada: só o dono e quem ele liberar em Acesso', 'Private: only the owner and those allowed under Access'),
        ('module.none', 'Selecione uma vaga com armadura.', 'Select a bay holding a suit.'), ('module.empty', 'Nenhum módulo nesta peça.', 'No modules in this piece.'), ('module.worn', 'Para instalar ou retirar, guarde a armadura numa doca.', 'To install or remove, store the suit in a dock.'), ('module.stock', 'No inventário', 'In inventory'), ('module.bring', 'Traga módulos no inventário para instalar.', 'Carry modules in your inventory to install them.'),
        ('module.install', 'Clique para instalar', 'Click to install'), ('module.remove', 'Retirar um nível', 'Remove one level')))
    many('message.exoarmors.', (('ordered', 'Peças encomendadas: %s de 4', 'Pieces ordered: %s of 4'), ('private.on', 'Doca privada: só você e quem você liberar', 'Dock is private: only you and those you allow'), ('private.off', 'Doca pública', 'Dock is public'), ('death_return', 'A armadura voltou para a doca em %s, %s, %s', 'The suit returned to the dock at %s, %s, %s'), ('death_drop', 'Nenhuma doca vinculada tinha vaga: a armadura caiu onde você morreu', 'No linked dock had a free bay: the suit dropped where you died'),
        ('fail.private', 'Doca privada de %s', 'Private dock of %s'), ('fail.not_owner', 'Só %s pode mudar isso', 'Only %s can change this'), ('fail.queue', 'A fila está cheia', 'The queue is full'), ('fail.shield_broken', 'Escudo quebrado: volta em %s s', 'Shield broken: back in %s s'),
        ('fail.module_piece', 'Não serve nesta peça', 'Does not fit this piece'), ('fail.module_tier', 'Precisa de uma armadura melhor', 'Needs a better suit'), ('fail.module_max', 'Já está no nível máximo', 'Already at max level'), ('fail.module_room', 'Sem vagas de módulo nesta peça', 'No module slots left in this piece'), ('fail.module_disabled', 'Desativado neste servidor', 'Disabled on this server')))
    for k, pt, dp, en, de in (('module_field', 'Módulos de Campo', 'Bateria, painel solar, suporte de vida, corrida e salto.', 'Field Modules', 'Battery, solar panel, life support, sprint and jump.'), ('module_tactical', 'Módulos Táticos', 'Nutrição, regeneração, blindagem reativa, amplificador, giroestabilizador, água e ímã. Só para MK2 e MK3, salvo a blindagem.', 'Tactical Modules', 'Nutrition, regeneration, reactive plating, amplifier, gyro, water and magnet. MK2 and MK3 only, except the plating.'), ('module_sealed', 'Vedação', 'Regulador térmico e filtro. Com o Ad Astra, a armadura vira traje espacial.', 'Sealing', 'Thermal regulator and filter. With Ad Astra, the suit works in space.')): t('research.exoarmors.'+k, pt, en); t(f'research.exoarmors.{k}.desc', dp, de)
    many('message.exoarmors.', (('fail.unknown_player', 'Jogador não encontrado', 'Player not found'), ('fail.trust_full', 'A lista de acesso está cheia', 'The access list is full'), ('trusted', '%s agora pode usar esta doca', '%s can now use this dock'),
        ('coupler.alone', 'Acoplador instalado, mas não há bancada nem doca encostada neste cabo', 'Coupler installed, but no bench or dock touches this cable'), ('rack_open', 'Suba na base para vestir', 'Step on the base to suit up'), ('rack_step', 'Suba na base para guardar a armadura', 'Step on the base to store the suit')))
    many('dock.exoarmors.', (('empty', 'VAGA %s LIVRE', 'BAY %s FREE'), ('used', 'Ocupadas', 'In use'), ('reserve', 'Doca', 'Dock'), ('on', 'ligada', 'linked'), ('off', 'sem ligação', 'no link'), ('dress', 'VESTINDO', 'SUITING UP'), ('undress', 'RETIRANDO', 'REMOVING'), ('pack', 'EMPACOTANDO', 'PACKING'), ('paint', 'PINTANDO', 'PAINTING')))
    many('ability.exoarmors.', (('beam', 'Feixe de plasma', 'Plasma beam'), ('beam.info', 'Segure para carregar e solte', 'Hold to charge, then release')))
    many('screen.exoarmors.', (('ask', 'A rede fabrica o que falta: %s', 'Network will craft missing: %s'), ('build.ask', 'Encomendar', 'Request'), ('queue.net', 'Esperando a rede fabricar', 'Waiting for the network')))
    many('exoarmors.configuration.', (('benchAsksNetwork', 'Encomendar à rede o que faltar', 'Request missing parts from the network'),))
    many('message.exoarmors.', (('asked', 'Encomendado à rede: %s', 'Requested from the network: %s'), ('fail.asked', 'A rede não conseguiu fabricar as peças de %s', 'The network could not craft the parts for %s'), ('fail.other_armor', 'Tire a outra armadura antes de chamar', 'Take off the other armor before calling'), ('fail.bench_space', 'A Bancada Exo ocupa 2 blocos: libere o espaço à direita', 'The Exo Bench is 2 blocks wide: clear the space on the right')))
    many('exoarmors.configuration.', (('droneDamage', 'Dano de cada zangão', 'Damage per drone'), ('mk3BeamDamage', 'Dano do feixe da MK3', 'MK3 beam damage'), ('mk3BeamChargeTicks', 'Tempo de carga do feixe da MK3 (ticks)', 'MK3 beam charge time (ticks)'), ('mk3BeamCost', 'Energia por feixe da MK3', 'Energy per MK3 beam'), ('mk3BeamCooldown', 'Espera entre feixes da MK3 (ticks)', 'MK3 beam cooldown (ticks)'), ('replaceTooltips', 'Tomar o lugar do Jade e parecidos', 'Replace Jade and similar')))
    many('hud.exoarmors.', (('grown', 'Crescimento %s%%', 'Growth %s%%'), ('wrong_tool', 'Não rende com esta ferramenta', 'No drops with this tool'), ('radar', 'Radar', 'Radar'), ('left', 'resta %s', '%s left'), ('idle', 'em espera', 'idle'), ('hull', 'CASCO', 'HULL'), ('shield', 'ESCUDO', 'SHIELD'), ('off', 'desligado', 'off'), ('hostile', 'HOSTIL', 'HOSTILE'), ('neutral', 'NEUTRO', 'NEUTRAL'), ('player', 'JOGADOR', 'PLAYER'), ('drones', 'Zangões', 'Drones'), ('threats', '%s hostis', '%s hostile'), ('threats.one', '1 hostil', '1 hostile'), ('clear', 'área limpa', 'area clear'), ('boot.link', 'Enlace', 'Link'), ('boot.swarm', 'Enxame', 'Swarm'), ('boot.shield', 'Escudo', 'Shield')))
    many('entity.exoarmors.', (('suit_piece', 'Peça de armadura', 'Suit piece'), ('bolt', 'Disparo', 'Bolt')))
    many('bench.exoarmors.', (('idle', 'PESQUISAS', 'RESEARCH'), ('building', 'MONTANDO', 'BUILDING'), ('none', 'SEM PROJETO', 'NO PROJECT'), ('off', 'SEM ENERGIA', 'NO POWER')))
    t('rack.exoarmors.enter', 'SUBA NA BASE', 'STEP ON'); t('exoarmors.configuration.heroLanding', 'Pouso pesado', 'Heavy landing')
    many('screen.exoarmors.', (('access', 'Acesso', 'Access'), ('access.owner', 'Dono: %s', 'Owner: %s'), ('access.name', 'Nome do jogador', 'Player name'), ('access.add', 'Liberar', 'Allow'), ('access.empty', 'Ninguém liberado', 'Nobody allowed yet'), ('access.online', 'No servidor agora', 'On the server now'),
        ('access.info', 'Quem está na lista pode usar', 'People listed can use it'), ('access.team.0', 'FTB Teams: não', 'FTB Teams: no'), ('access.team.1', 'FTB Teams: meu time', 'FTB Teams: my team'), ('access.team.2', 'FTB Teams: time e aliados', 'FTB Teams: team and allies')))
    many('hud.exoarmors.', (('boot.valves', 'Válvulas', 'Valves'), ('boot.boiler', 'Caldeira', 'Boiler'), ('boot.pressure', 'Pressão', 'Pressure')))
    for k, (pt, en, a, b) in GUIDE.items(): t('guide.exoarmors.'+k, pt, en); t(f'guide.exoarmors.{k}.text', a, b)
    t('guide.exoarmors.ponder', 'Passe o mouse sobre o bloco e segure a tecla do Ponder para ver em 3D.', 'Hover the block and hold the Ponder key to see it in 3D.')
    for k, (pt, en, *say) in PONDER.items():
        t(f'exoarmors.ponder.{k}.header', pt, en)
        for i, (a, b) in enumerate(say): t(f'exoarmors.ponder.{k}.text_{i+1}', a, b)
    t('exoarmors.ponder.tag.machines', 'ExoArmors', 'ExoArmors'); t('exoarmors.ponder.tag.machines.description', 'Armaduras, docas e energia', 'Suits, docks and power')
    for k, (a, b) in JEI.items(): t('jei.exoarmors.'+k, a, b)
    for k, _, _, (a, b), (c, d), _, _ in ADV: t(f'advancements.exoarmors.{k}', a, b); t(f'advancements.exoarmors.{k}.desc', c, d)
def advancements(g):
    for k, par, icon, _, _, frame, got in ADV:
        o = {'display': {'icon': {'id': icon if ':' in icon else X+icon}, 'title': {'translate': 'advancements.exoarmors.'+k}, 'description': {'translate': f'advancements.exoarmors.{k}.desc'}, 'frame': frame}, 'criteria': {'done': {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [{'items': X+got}]}} if got else {'trigger': 'minecraft:impossible'}}}
        if par: o['parent'] = X+par
        if k == 'fan': o['display']['hidden'] = True # secreta: so aparece depois de conquistada
        else: o['display'] |= {'background': 'exoarmors:textures/block/metal_dark.png', 'show_toast': True, 'announce_to_chat': False}
        g['w'](g['D']/f'exoarmors/advancement/{k}.json', g['when']('ad_astra', o) if k == 'space' else o)
def check(src):
    """Cada fala do codigo precisa de um texto e vice-versa."""
    import re; s = (src/'compat/PonderCompat.java').read_text(encoding='utf-8')
    for part in s.split('private static void ')[1:]:
        m = re.search(r's\.title\("(\w+)"', part)
        if m: n = len(re.findall(r'\bsay\(s,|showText\(', part.split('// ---- cenas')[0] if 'void say' not in part[:12] else '')); assert n == len(PONDER[m[1]])-2, (m[1], n, len(PONDER[m[1]])-2)
    gui = (src/'client/screen/GuidePanel.java').read_text(encoding='utf-8'); assert set(re.findall(r'[ (]page\("(\w+)"', gui)) == set(GUIDE)
