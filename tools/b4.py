"""Textos da beta 4 da 1.1: nomes dos dados, zangoes que esperam, busca na bancada, navegacao unica."""
import extra
from b3 import edit
DATA = (('Mecatrônica', 'Mechatronics'), ('Armaduras Motorizadas', 'Power Armors'), ('Automação', 'Automation'), ('Inteligência Artificial', 'Artificial Intelligence'))
def load(g):
    G = extra.GUIDE; a, b, _, _ = G['data']
    G['data'] = (a, b, '''Dados pagam a pesquisa. O tipo que você ganha depende do peitoral que está vestindo.
- Mecatrônica: sem peitoral exo, por criaturas, minérios e fabricações inéditas.
- Armaduras Motorizadas: com a MK1, por combate e mineração.
- Automação: com a MK2, também voando e escaneando.
- Inteligência Artificial: com a MK3 ou a MK4, do mesmo jeito.
Passe o mouse sobre os números à esquerda, ou clique em Obter dados, para ver os valores.''', '''Data pays for research. The kind you earn depends on the chestplate you wear.
- Mechatronics: with no exo chestplate, from creatures, ores and first-time crafts.
- Power Armors: with the MK1, from combat and mining.
- Automation: with the MK2, also by flying and scanning.
- Artificial Intelligence: with the MK3 or MK4, the same way.
Hover the numbers on the left, or click Get data, to see the amounts.''')
    edit('start', ('Junte dados de campo jogando sem armadura.', 'Junte dados de Mecatrônica jogando sem armadura.'), ('Earn field data by playing', 'Earn Mechatronics data by playing'), ('- Monte as quatro peças da MK1.', '- Monte as quatro peças da MK1 e uma Doca MK1, que é onde ela se veste.'), ('- Build the four MK1 pieces.', '- Build the four MK1 pieces and an MK1 Dock, which is where you put it on.'))
    edit('mk1', ('Pode ser vestida à mão ou na Doca MK1.', 'Ela não se veste pelo inventário: use a Doca MK1, ou entre nela quando estiver aberta.'), ('Can be put on by hand or at the MK1 Dock.', 'It cannot be put on from the inventory: use the MK1 Dock, or step into it while it stands open.'))
    edit('mk1', ('Com Sobrepressão, incendeia.', 'Com Sobrepressão, vira lança-chamas e bota fogo nos blocos.'), ('With Overpressure, it burns.', 'With Overpressure, it becomes a flamethrower and sets blocks on fire.'))
    edit('mk3', ('- Plasma teleguiado e seis zangões. Cada zangão derruba um zumbi.', '- Plasma teleguiado e seis zangões. Cada zangão derruba um zumbi. Sem ameaça à vista, eles circulam acima de você por até {2} s. Mire em qualquer criatura e clique com o botão esquerdo para mandá-los atacar; bichos com dono e aliados ficam de fora.'), ('- Homing plasma and six drones. Each drone can take down a zombie.', '- Homing plasma and six drones. Each drone can take down a zombie. With no threat in sight, they circle above you for up to {2} s. Aim at any creature and left-click to send them after it; tamed animals and allies are left out.'))
    edit('vision', ('fornalhas acesas e líquidos quentes de outros mods.', 'fornalhas acesas, líquidos quentes de outros mods, tiros de plasma e o sol.'), ('lit furnaces and hot liquids from other mods.', 'lit furnaces, hot liquids from other mods, plasma shots and the sun.'))
    edit('bench', ('- Conjunto encomenda', '- A busca, no alto da janela, vale para a aba aberta. Na Pesquisa, Enter pula para o próximo resultado.\n- Conjunto encomenda'), ('- Full suit orders', '- The search box at the top works on the open tab. In Research, Enter jumps to the next result.\n- Full suit orders'))
    edit('jervis', ('- Navegação e Piloto automático, com a câmera livre para olhar em volta: doca, cama, última morte ou pontos marcados, com nome, ícone e cor.', '- Navegação: doca, cama, última morte ou pontos marcados, com nome, ícone e cor. Em cada destino, Guiar mostra o caminho e Voar liga o piloto automático, com a câmera livre para olhar em volta.'), ('- Navigation and Autopilot, with the camera free to look around: dock, bed, last death or marked points, with a name, icon and color.', '- Navigation: dock, bed, last death or marked points, with a name, icon and color. On each destination, Guide shows the way and Fly turns on the autopilot, with the camera free to look around.'),
        ('o Piloto automático veste a armadura', 'Voar veste a armadura'), ('the Autopilot suits you up, flies there', 'Fly suits you up, takes you there'))
def lang(t):
    def many(pre, rows): [t(pre+k, a, b) for k, a, b in rows]
    many('message.exoarmors.', (('drones.wait', 'Zangões em órbita: mire num alvo e aperte %s', 'Drones circling: aim at a target and press %s'), ('drones.target', 'Zangões: atacando %s', 'Drones: attacking %s'), ('fail.drones_out', 'Os seis zangões já estão no ar', 'All six drones are already out'), ('fail.drone_friend', 'É um aliado: os zangões não atacam', 'That is an ally: the drones will not attack'), ('fail.dock_only.mk1', 'Vista a MK1 na Doca MK1, ou entre nela quando estiver aberta', 'Put the MK1 on at the MK1 Dock, or step into it while it stands open')))
    many('tooltip.exoarmors.', (('dock_only.mk1', 'Vista na Doca MK1, ou entre nela aberta', 'Put it on at the MK1 Dock, or step into it while open'),))
    many('screen.exoarmors.', (('search', 'Buscar', 'Search'), ('search.none', 'Nada encontrado', 'Nothing found')))
    many('jervis.exoarmors.', (('place.go.short', 'Guiar', 'Guide'), ('place.fly.short', 'Voar', 'Fly')))
    many('exoarmors.configuration.', (('mk1DockOnly', 'MK1 só pela doca ou aberta', 'MK1 dock only'), ('droneOrbitSeconds', 'Segundos dos zangões em órbita', 'Drone circling seconds')))
    many('exoarmors.configuration.', (('mk1FlamesIgnite', 'Chamas da MK1 incendeiam blocos', 'MK1 flames ignite blocks'),))
    many('subtitles.exoarmors.', (('punch_piston', 'Pistão do soco', 'Punch piston'), ('mk1_boot', 'MK1 ganha pressão', 'MK1 builds pressure'), ('thermal_on', 'Lentes ligam', 'Optics switch on'), ('thermal_off', 'Lentes desligam', 'Optics switch off'), ('shift_end', 'Salto Espacial chega', 'Space Shift arrives'), ('drone_lock', 'Zangões marcam o alvo', 'Drones lock on')))
