# Addons para o ExoArmors

*This page is also available in [English](ADDONS.md).*

Um addon é um mod NeoForge 1.21.1 comum que depende do ExoArmors. Ele pode criar:

- **armaduras** completas (4 peças, modelo, voo, HUD, habilidades, pintura, doca);
- **upgrades** (módulos instaláveis, com atributo, efeito contínuo ou os dois);
- **itens** (peças e materiais);
- **receitas** da Bancada Exo e **pesquisas** da árvore, só com arquivos JSON.

A pasta [addon-exemplo](addon-exemplo/) é um addon pronto e testado. Copie, troque os nomes e rode `gradlew build`. O jar do ExoArmors vai em `libs/`.

## 1. Dependência

`neoforge.mods.toml`:

```toml
[[dependencies.meuaddon]]
modId="exoarmors"
type="required"
versionRange="[1.0.0,2)"
ordering="AFTER"
side="BOTH"
```

## 2. Registro

Tudo passa por `ExoAddon`, no construtor do mod. `register()` vem por último.

```java
public MeuAddon(IEventBus bus, ModContainer container) {
    ExoAddon exo = ExoAddon.create(container, bus);

    LIGA = exo.item("liga");

    FALCAO = exo.suit("falcon", SuitType.MK2, s -> s
        .color(0xFFB338)                                       // cor da interface
        .paint(new Paint(0x3A4048, 0xD9772B, 0xFFC94A))        // blindagem, detalhes, luzes
        .repair(() -> LIGA.get())
        .stats(v -> { v.flightSpeed = 1.75; v.capacity = 650_000; })
        .secondary((player, suit) -> { /* seu especial */ }));

    ALCANCE = exo.module("reach", m -> m
        .slots(SuitModule.CHESTPLATE).tier(1).max(3).power(1)
        .attribute(Attributes.BLOCK_INTERACTION_RANGE, AttributeModifier.Operation.ADD_VALUE));

    exo.register();
}
```

### Armadura

A **base** (`MK1`, `MK2` ou `MK3`) define o que não for trocado: ataques, estilo do HUD, animações e números.

| Base | Ataque | Especial | HUD |
|---|---|---|---|
| MK1 | lança-chamas | martelo-pistão | latão e vapor |
| MK2 | íons | feixe carregado | visor digital |
| MK3 | plasma teleguiado, feixe | zangões, escudo | cyberpunk |

- `tier` vai de 1 a 4: módulos que aceita e dados que ela coleta (na 3 e na 4, os da MK3).
- `stats` tem todos os números, em `SuitStats`. `hoverCost` e `boostCost` são o gasto do voo em FE/t, e `energyUse` multiplica o custo de todas as outras ações. `bulletLimit` é o maior calibre que a blindagem para (600 = 9 mm e .45 ACP, 1750 = 5,56, 4200 = .45-70, 9000 = .50 BMG); sem mexer, vale o da armadura base.
- `SuitModule.Builder.free()` cria um módulo que não ocupa vaga na peça.
- Os números de `stats` viram valores padrão em `config/<addon>-exoarmors.toml`.
- `primary` e `secondary` trocam as habilidades. Rodam no servidor, com energia e espera já cobradas. O dano configurado está em `suit.config().secondaryDamage`.
- `paint(null)`: não aceita pintura.
- A Doca MK1 guarda só a MK1. As armaduras de addons usam a Doca MK2.

Itens criados: `falcon_helmet`, `falcon_chestplate`, `falcon_leggings`, `falcon_boots`.

### Upgrade

- `slots`: soma de `HELMET`, `CHESTPLATE`, `LEGGINGS`, `BOOTS`.
- `attribute`: soma potência × nível ao atributo enquanto o módulo estiver ligado e a armadura tiver energia.
- `tick((player, module, level) -> ...)`: chamado a cada tick no servidor. `module.pay(player)` cobra o custo; `module.force(level)` devolve potência × nível.
- Em eventos seus, `Modules.active(player, MODULO)` devolve o nível ativo, ou 0.

Item criado: `module_reach`.

## 3. Arquivos de recursos

Em `assets/<addon>/`:

| Arquivo | Para quê |
|---|---|
| `exo_models/falcon.json` | modelo 3D; sem ele, vale o da base |
| `textures/suit/falcon.png`, `_glow`, `_a`, `_b` | textura, luzes e as duas camadas pintáveis (tons de cinza); o que faltar vem da base |
| `models/item/...`, `textures/item/...` | ícones das peças, módulos e itens |
| `textures/gui/research/falcon_frame.png` | desenho na tela da bancada, 48x48, branco sobre transparente; opcional |
| `textures/suit/falcon_c.png` | folha em cinza de todos os blocos, para o editor de cores; opcional |

O modelo é uma lista de partes com nome, pai, pivô, rotação e cubos; veja `falcon.json` no exemplo. As partes `head`, `body`, `right_arm`, `left_arm`, `right_leg`, `left_leg`, `chest`, `waist`, `right_thigh`, `left_thigh`, `right_boot` e `left_boot` são obrigatórias. As animações da base mexem nas partes pelo nome (`right_wing`, `visor`...); as que não existirem são ignoradas. Para somar movimento seu, no cliente: `ExoSuitModel.animator(FALCAO, (model, anim, partialTick, age) -> model.p("aleta").zRot += anim.wings)`.

### Textos

| Chave | Texto |
|---|---|
| `suit.<addon>.falcon` | nome no HUD e nas docas |
| `item.<addon>.falcon_helmet` | nome da peça (e das outras três) |
| `tooltip.<addon>.falcon.helmet` | descrição da peça |
| `ability.<addon>.secondary.falcon` e `.info` | nome e explicação, se você trocou a habilidade |
| `item.<addon>.module_reach`, `module.<addon>.reach` | nome e descrição do módulo |
| `research.<addon>.falcon_frame` e `.desc` | pesquisa |

## 4. Receitas e pesquisas

Bancada Exo, em `data/<addon>/recipe/assembly/falcon_helmet.json`:

```json
{
  "type": "exoarmors:assembly",
  "ingredients": [
    { "item": "meuaddon:liga", "count": 5 },
    { "tag": "c:ingots/iron", "count": 2 },
    { "choose": [
      { "mod": "create", "items": [ { "item": "create:andesite_alloy", "count": 2 } ] },
      { "items": [ { "tag": "c:ingots/copper", "count": 2 } ] }
    ] }
  ],
  "result": { "id": "meuaddon:falcon_helmet", "count": 1 },
  "energy": 60000, "time": 300, "order": 501,
  "research": "meuaddon:falcon_frame"
}
```

`choose` usa a primeira opção cujo mod está instalado. `order` é a posição na lista da bancada. No máximo 9 ingredientes.

`station` é opcional: 0 monta na bancada, 1 exige uma Fábrica Exo, 2 exige uma fábrica MK2. Sem ele, peças de armaduras de nível 2 e 3 pedem uma fábrica, e as de nível 4, uma fábrica MK2.

Pesquisa, em `data/<addon>/exoarmors/research/falcon_frame.json`:

```json
{
  "icon": "meuaddon:falcon_helmet", "x": 5, "y": -2,
  "parents": ["exoarmors:mk2_frame"],
  "cost": [ { "tier": 2, "amount": 80 } ],
  "items": [ { "item": "exoarmors:ion_circuit", "count": 2 } ],
  "energy": 60000
}
```

`"server": true` faz a pesquisa exigir um servidor ligado à bancada. `x` e `y` são a posição na árvore. O mod usa `x` de 0 a 14 e `y` de -1 a 2. `tier` é o tipo de dado: 0 Mecatrônica (sem armadura), 1 Armaduras Motorizadas (MK1), 2 Automação (MK2), 3 Inteligência Artificial (MK3 em diante). A planta da armadura aparece na tela da bancada quando a pesquisa `<armadura>_frame` for concluída; para usar outra, chame `.research(...)`.

Receitas e pesquisas também funcionam em datapacks comuns, sem código.

## Boas práticas

- Use só `dev.exoarmors.api`, `SuitType`, `SuitStats`, `SuitModule`, `Suit`, `Modules`, `Paint`, `ExoConfig.Suit` e `ExoSuitModel.animator`. O resto pode mudar entre versões.
- Se um addon for removido, os módulos dele somem das armaduras, mas as armaduras do ExoArmors continuam intactas.
