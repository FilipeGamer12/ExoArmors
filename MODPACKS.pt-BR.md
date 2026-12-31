# ExoArmors em modpacks

*Prefer English? This text is also available in [English](MODPACKS.md).*

**Você pode colocar o ExoArmors em qualquer modpack, em qualquer plataforma, público ou particular, sem pedir.** São só duas regras: mantenha o jar como foi publicado e não o reenvie como download separado. Em vez disso, use o link da página do mod.

Os exemplos foram testados no jogo com KubeJS 2101.7.2 e FTB Quests 2101.1.42. Eles também estão em [pack-exemplo](pack-exemplo/): copie as pastas para a sua instância e fique só com o que quiser. O arquivo de configuração que está lá sobe a dificuldade e desliga a MK4, só para mostrar como se faz.

## Onde cada armadura entra

Custo bruto de uma armadura completa, sem nenhum outro mod instalado. Docas, Fábrica Exo e pesquisa são à parte.

| Armadura | Materiais principais | Energia gasta na bancada | Entra em |
|---|---|---|---|
| MK1 Ferrolho | 50 ferros, 42 redstones, 18 cobres | 39 kFE | primeiros dias |
| MK1.5 Toupeira | 49 ferros, 41 redstones, 20 cobres | 45 kFE | logo depois da MK1; opcional |
| MK2 Ranger | 88 quartzos, 70 redstones, 54 ametistas, 48 ferros, 34 ouros, 6 diamantes, 4 bastões de Breeze | 418 kFE | depois do Nether e de uma câmara de provações |
| MK2.5 Suitcase | 47 ferros, 42 redstones, 30 quartzos, 30 ametistas, 2 bastões de Breeze | 212 kFE | junto da MK2 |
| MK2.6 DeepSea | 75 quartzos, 57 redstones, 44 ametistas, 39 ferros, 28 ouros, 12 blocos de alga seca, 3 bastões de Breeze, 1 concha de náutilo | 359 kFE | junto da MK2; opcional |
| MK3 Enxame | 178 ametistas, 100 quartzos, 78 ouros, 66 obsidianas, 22 pérolas do Ender, 16 lingotes de netherite, 4 fragmentos de eco | 1,8 MFE | depois da netherite e de uma cidade ancestral |
| MK3.6 Operária | 164 ametistas, 92 quartzos, 74 ouros, 56 obsidianas, 20 pérolas do Ender, 16 favos de mel, 14 lingotes de netherite, 4 blocos de favo | 1,7 MFE | junto da MK3; opcional |
| MK4 Ultimate | 608 ametistas, 492 quartzos, 328 ouros, 96 pérolas do Ender, 52 lingotes de netherite, 32 fragmentos de eco, 6 estrelas do Nether | 6,4 MFE | fim de jogo |

As receitas trocam parte disso por peças dos mods que você tiver: Mekanism, Create, Oritech, Immersive Engineering, Applied Energistics 2, Just Dire Things, Refined Storage e Powah. Não precisa configurar nada.

## Configuração

As opções de jogo ficam em `config/exoarmors-server.toml` e chegam sozinhas aos jogadores. O visor e os efeitos ficam em `config/exoarmors-client.toml`. As duas também podem ser mudadas dentro do jogo, em Mods > ExoArmors > Configuração, e cada opção tem uma explicação ali e no arquivo.

O seu pack só precisa levar o que ele muda. O jogo completa o resto:

```toml
[balance]
	preset = "HARD"

[mk4]
	suitEnabled = false

[abilities]
	mk3NeedsSurface = false

[modules.godus]
	moduleEnabled = false
```

| Quero | Opção |
|---|---|
| deixar o mod todo mais fácil ou mais difícil | `preset` em `[balance]`: `EASY`, `NORMAL` ou `HARD` |
| tirar uma armadura | `suitEnabled = false` em `[mk1]`, `[mk15]`, `[mk2]`, `[mk26]`, `[mk25]`, `[mk3]`, `[mk36]` ou `[mk4]`. Ela some da pesquisa, da bancada e do JEI, e as pesquisas seguintes continuam alcançáveis |
| tirar um módulo | `moduleEnabled = false` em `[modules.<nome>]` |
| usar um mundo sem superfície, como os de pedra | `mk3NeedsSurface = false`; sem isso a MK3 não vem quando é chamada |
| atrasar ou acelerar a pesquisa | `dataMultiplier`; `requireResearch = false` libera tudo desde o início |
| mudar o que a primeira pesquisa exige | `collectorRequired = false` dá dados de Mecatrônica sem o Coletor de Dados e sem armadura de metal; `collectorBonus` é o que as armaduras rendem a mais com ele |
| corrigir o que conta como armadura de metal | tags de item `exoarmors:metal_armor` e `exoarmors:not_metal_armor`. Armaduras consertadas com lingotes já contam |
| usar menos máquinas | `suitsNeedStation = false` (sem Fábrica Exo), `jervisNeedsServer = false` e `mk4NeedsServer = false` (sem Servidor do Jervis) |
| proteger o terreno | `beamBreaksBlocks = false`, `mk1FlamesIgnite = false`. `meltdown` já vem desligado |
| ajustar as armaduras especialistas | a seção `[specialists]`: tamanho do veio, tirolesas, segundos na lava, teto de voo, sonar, arpão e blocos por obra das abelhas |
| proibir viagem entre dimensões | `crossDimensionCall = false`, `shiftCrossDimension = false` |
| cobrir as suas dimensões com os Range Boosters | `rangeBooster1Dimensions` e `rangeBooster2Dimensions`; o terceiro cobre todas |
| equilibrar armas de outros pacotes do TaCZ | `caliberForce` |

O `EASY` corta o gasto de energia pela metade, aumenta em 25% o dano das armas e dobra os dados de pesquisa. O `HARD` dobra o gasto de energia, tira 30% do dano das armas e 20% da redução de dano, e corta pela metade o limite do escudo e os dados de pesquisa. Os dois valem por cima dos outros valores.

## Receitas com o KubeJS

O tipo das receitas da bancada é `exoarmors:assembly`, e o KubeJS já o conhece. Em `kubejs/server_scripts/exoarmors.js`:

```js
ServerEvents.recipes(event => {
  // Prende uma armadura ao fim do seu pack: a MK4 vem do Núcleo Nano, então basta mudar o núcleo.
  // Num pack com AllTheModium, troque o núcleo pesado por 'allthemodium:unobtainium_ingot'.
  event.remove({ id: 'exoarmors:assembly/nano_core' })
  event.recipes.exoarmors.assembly('exoarmors:nano_core', [
    '4x exoarmors:nano_brain', '4x exoarmors:swarm_core', '32x exoarmors:hexalloy_scale',
    '4x exoarmors:ion_thruster', '16x exoarmors:ion_cell', '8x #c:ingots/netherite',
    '2x minecraft:nether_star', '4x minecraft:heavy_core'
  ]).research('exoarmors:mk4_frame').energy(1000000).time(900).order(36).station(2).id('exoarmors:assembly/nano_core')

  // Tira uma receita.
  event.remove({ id: 'exoarmors:assembly/module_space_shift' })

  // Troca um ingrediente em todas as receitas da bancada.
  event.replaceInput({ type: 'exoarmors:assembly' }, 'minecraft:echo_shard', 'minecraft:amethyst_shard')
})
```

- São até 9 ingredientes por receita.
- `research`: o que libera a receita. Sem ela, a receita está sempre disponível.
- `time` é em ticks, e `order` é a posição na lista da bancada.
- `station`: 0 monta na bancada, 1 exige uma Fábrica Exo, 2 exige uma fábrica MK2. Sem ela, peças da MK2 e da MK3 pedem uma fábrica, e as da MK4 pedem uma fábrica MK2.
- O id da receita acompanha o do item: `exoarmors:assembly/mk2_chestplate`, `exoarmors:assembly/module_battery`, `exoarmors:assembly/suitcase`.
- A bancada, a Doca MK1, o cabo, a chave e o gerador são receitas comuns de bancada de trabalho: `exoarmors:exo_bench`, `exoarmors:suit_rack` e assim por diante.
- Se o seu pack criar uma receita comum de bancada de trabalho para um item que a bancada monta, ela também aparece na bancada como alternativa, sem pesquisa nem custo de energia.

Sem o KubeJS, as mesmas receitas funcionam num datapack, em `data/exoarmors/recipe/assembly/<nome>.json`. O formato está no [ADDONS.pt-BR.md](ADDONS.pt-BR.md#4-receitas-e-pesquisas).

## Pesquisa

Cada pesquisa é um arquivo. Para mudar uma, ponha a sua em `kubejs/data/exoarmors/exoarmors/research/<nome>.json` ou, num datapack, em `data/exoarmors/exoarmors/research/<nome>.json`. Esta faz a MK4 pedir o ovo do dragão e mais dados:

```json
{
  "icon": "exoarmors:nano_core", "x": 11, "y": 0,
  "parents": ["exoarmors:nano_theory"],
  "cost": [ { "tier": 3, "amount": 600 } ],
  "items": [
    { "item": "exoarmors:nano_brain", "count": 1 },
    { "item": "minecraft:nether_star", "count": 1 },
    { "item": "minecraft:dragon_egg", "count": 1 }
  ],
  "energy": 500000,
  "server": true
}
```

O arquivo substitui a pesquisa inteira. Por isso, comece pelo [original](src/main/resources/data/exoarmors/exoarmors/research/) e mantenha a lista `features`: é ela que libera o voo, o scanner e outras habilidades. Para prender uma armadura a uma missão, peça um item que só a missão dê.

## Missões

Cada marco do mod é uma conquista, então qualquer mod de missões consegue acompanhar. No FTB Quests, use a tarefa de avanço: o nome e o ícone vêm da conquista.

O [pack-exemplo](pack-exemplo/config/ftbquests/quests/chapters/exoarmors.snbt) tem um capítulo com todas, já ligadas entre si. Copie para `config/ftbquests/quests/chapters/`. Para dar nome ao capítulo, acrescente esta linha ao seu `config/ftbquests/quests/lang/en_us.snbt`:

```
chapter.0E0A45E11CC9E4F3.title: "ExoArmors"
```

Se você desligou uma armadura, apague as missões dela do capítulo.

No KubeJS, as mesmas conquistas disparam eventos:

```js
PlayerEvents.advancement('exoarmors:mk1', event => {
  event.player.give('8x minecraft:cooked_beef')
})
```

<!-- conquistas -->
| Conquista | Nome | Como ganhar |
|---|---|---|
| `exoarmors:root` | ExoArmors | Monte uma Bancada Exo |
| `exoarmors:collector` | Tudo anotado | Fabrique um Coletor de Dados |
| `exoarmors:generator` | Primeira faísca | Consiga um Gerador a Vapor |
| `exoarmors:mk1` | Homem de lata | Vista a MK1 completa |
| `exoarmors:mk15` | Tatu-bola | Vista a MK1.5 Toupeira completa |
| `exoarmors:zipline` | Pés fora do chão | Estique uma tirolesa com a garra da MK1.5 |
| `exoarmors:rack` | Cabide de respeito | Consiga uma Doca MK1 |
| `exoarmors:module` | Um extra | Instale um módulo |
| `exoarmors:module_full` | Sem espaço para mais nada | Encha todas as vagas de módulos de uma peça |
| `exoarmors:space` | Respire fundo | Respire fora da Terra dentro da armadura |
| `exoarmors:dock` | Oficina de gente grande | Converta uma Doca MK1 em Doca MK2 |
| `exoarmors:coupler` | Gambiarra oficial | Consiga um Acoplador de Rede |
| `exoarmors:paint` | Do seu jeito | Pinte uma armadura na doca |
| `exoarmors:fab` | Linha de montagem | Construa uma Fábrica Exo |
| `exoarmors:fab2` | Precisão nanométrica | Leve a fábrica ao nível MK2 |
| `exoarmors:mk2` | Pronto para decolar | Vista a MK2 completa |
| `exoarmors:beam` | Todos na fila | Acerte 3 criaturas com um só feixe |
| `exoarmors:mk25` | Bagagem de mão | Vista a MK2.5 a partir da maleta |
| `exoarmors:mk26` | Vinte mil léguas | Vista a MK2.6 DeepSea completa |
| `exoarmors:flight` | Sem asas de galinha | Levante voo com uma armadura |
| `exoarmors:landing` | Entrada triunfal | Voe contra o chão e pouse com tudo |
| `exoarmors:mk3` | O enxame | Vista a MK3 completa |
| `exoarmors:all_research` | Nada a descobrir | Conclua a árvore de pesquisa |
| `exoarmors:shield_break` | Tudo tem limite | Tenha o escudo quebrado |
| `exoarmors:mk36` | Colmeia nas costas | Vista a MK3.6 Operária completa |
| `exoarmors:worker` | Trabalho em equipe | Construa 100 blocos numa só obra das abelhas |
| `exoarmors:jervis` | Às suas ordens | Peça ao Jervis para encontrar algo |
| `exoarmors:butler` | Casa arrumada | Deixe o Jervis guardar seus itens |
| `exoarmors:lifesaver` | Anjo da guarda | Seja salvo pelo Jervis |
| `exoarmors:server` | Casa própria | Instale o Jervis num servidor |
| `exoarmors:booster` | Sinal em todo lugar | Instale três Range Boosters num servidor |
| `exoarmors:server_full` | Sabe-tudo | Libere todas as funções do Jervis |
| `exoarmors:call` | Vem cá | Chame uma armadura |
| `exoarmors:homecoming` | Ela sabe o caminho | Morra de MK3 e deixe as peças voltarem à doca |
| `exoarmors:nano_dock` | Quatro portinhas | Converta uma Doca MK2 em Doca MK3 |
| `exoarmors:mk4` | Ultimate | Vista a MK4 completa |
| `exoarmors:godus` | Além do limite | Use o Godus |
| `exoarmors:scram` | Avisou que estava quente | Deixe o reator de fissão superaquecer |
| `exoarmors:sculpt` | Obra de arte | Aplique um desenho seu na MK4 |
| `exoarmors:shift` | Atalho | Use o Salto Espacial |
| `exoarmors:nano` | Cabe no bolso | Vista a MK4 a partir do Núcleo Nano |
| `exoarmors:rescue` | Ainda não | Seja salvo pelo resgate automático |
<!-- /conquistas -->

## Com outros mods

- **JEI e EMI** mostram as receitas da bancada, com a pesquisa que cada uma pede.
- **Create Aeronautics**: docas, bancadas, servidores e cabos funcionam a bordo de navios e mantêm tudo o que têm dentro quando o navio é montado ou desmontado. A MK3 pode ser chamada de uma doca a bordo e também por quem está num navio, e o Jervis leva o jogador até lá. Se o navio estiver longe demais para estar carregado, o jogador é avisado.
- **Create**: contraptions e trens não movem docas, servidores nem fábricas.
- **Better Combat**: os golpes funcionam com as armaduras. Para ver as manoplas em primeira pessoa, o jogador liga os braços nas opções do Better Combat.
- **Curios**: o mod acrescenta um espaço de ouvido para o Comunicador e um de cinto para o Núcleo Nano.
- **FTB Teams**: uma doca ou um servidor particular pode ser aberto ao time do dono, e também aos aliados.
- **AE2 e Refined Storage**: o autocrafting pode usar a Bancada Exo, e a bancada encomenda o que falta.
